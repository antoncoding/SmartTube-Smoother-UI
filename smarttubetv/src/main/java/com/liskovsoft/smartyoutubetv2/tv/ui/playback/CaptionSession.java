package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.icu.text.Transliterator;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.Log;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo;
import com.liskovsoft.mediaserviceinterfaces.data.MediaSubtitle;
import com.liskovsoft.smartyoutubetv2.tv.R;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONArray;

final class CaptionSession {
    private static final int BATCH = 8; // dialogue cards per on-demand request
    private final PlaybackFragment player;
    private final TextView label, originalLabel, status;
    private final LinearLayout captions;
    private final View nativeCaptions;
    private final Context context;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Runnable tick = this::render;
    private final Runnable hideStatus = () -> clearStatus();
    private String videoId;
    private int generation, oldVisibility;
    private boolean enabled, localChinese, convertChinese, koreanAsr, busy;
    private MediaItemFormatInfo availableInfo;
    // Created and used only on the caption worker.
    private Transliterator converter;
    private List<CaptionTranslate.Cue> cues = Collections.emptyList();
    private List<CaptionTranslate.Cue> chineseCues = Collections.emptyList();
    private Future<?> pending;
    private boolean dual, drawnDual;
    private CaptionTranslate.Cue drawnCue;
    private String drawnText;
    private final FrameLayout root;
    private PopupWindow modeMenu;

    CaptionSession(PlaybackFragment player, FrameLayout root, View nativeCaptions) {
        this.player = player;
        this.root = root;
        dual = root.getContext().getSharedPreferences("caption_style", Context.MODE_PRIVATE).getBoolean("dual", false);
        this.nativeCaptions = nativeCaptions;
        context = root.getContext();
        captions = new LinearLayout(context);
        captions.setOrientation(LinearLayout.VERTICAL);
        captions.setGravity(Gravity.CENTER_HORIZONTAL);
        originalLabel = captionLine();
        label = captionLine();
        originalLabel.setVisibility(View.GONE);
        LinearLayout.LayoutParams originalParams = new LinearLayout.LayoutParams(-2, -2);
        originalParams.bottomMargin = dp(1);
        captions.addView(originalLabel, originalParams);
        captions.addView(label, new LinearLayout.LayoutParams(-2, -2));
        FrameLayout.LayoutParams subtitles = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        subtitles.bottomMargin = dp(38);
        captions.setVisibility(View.GONE);
        // Keep both lines above the transport controls' dimming layer.
        root.addView(captions, subtitles);

        status = new TextView(context);
        status.setTextColor(Color.WHITE);
        status.setTextSize(17);
        status.setPadding(dp(15),dp(8),dp(15),dp(8));
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        GradientDrawable background = new GradientDrawable();
        background.setColor(0xe3232529);
        background.setCornerRadius(dp(24));
        status.setBackground(background);
        FrameLayout.LayoutParams placement = new FrameLayout.LayoutParams(-2,-2,Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        placement.topMargin = dp(32);
        status.setVisibility(View.GONE);
        root.addView(status, placement);
    }

    private TextView captionLine() {
        TextView line = new TextView(context);
        line.setTextColor(Color.WHITE);
        line.setGravity(Gravity.CENTER);
        line.setIncludeFontPadding(false);
        line.setPadding(dp(7), dp(2), dp(7), dp(2));
        line.setShadowLayer(2, 1, 1, Color.BLACK);
        line.setMaxWidth((int)(context.getResources().getDisplayMetrics().widthPixels * .88));
        GradientDrawable plate = new GradientDrawable();
        plate.setColor(0xe6000000);
        plate.setCornerRadius(dp(5));
        line.setBackground(plate);
        return line;
    }
    private int dp(int value) { return Math.round(value * context.getResources().getDisplayMetrics().density); }
    private void clearStatus() { status.setVisibility(View.GONE); }
    private void message(String text) {
        ui.removeCallbacks(hideStatus);
        status.setText(text);
        status.setVisibility(View.VISIBLE);
        ui.postDelayed(hideStatus, 2600);
    }
    void reset(String id) {
        if (Objects.equals(id, videoId)) return;
        stop();
        if (modeMenu != null) modeMenu.dismiss();
        drawnCue = null;
        drawnText = null;
        videoId = id;
        availableInfo = null;
        cues = Collections.emptyList();
        chineseCues = Collections.emptyList();
        clearStatus();
    }
    void stopWhenHidden() {
        if (modeMenu != null) modeMenu.dismiss();
        if (enabled) stop();
        clearStatus();
    }
    void close() {
        if (modeMenu != null) modeMenu.dismiss();
        stop();
        worker.shutdownNow();
        ui.removeCallbacksAndMessages(null);
    }
    void offer(MediaItemFormatInfo info) {
        String id = info.getVideoId();
        if (id == null || player.getVideo() == null || !id.equals(player.getVideo().videoId)) return;
        reset(id);
        if (!cues.isEmpty()) return;
        availableInfo = info;
        if (enabled && pending == null) load();
    }
    void toggle() {
        if (enabled) {
            stop();
            message("字幕翻譯已關閉");
            return;
        }
        enabled = true;
        oldVisibility = nativeCaptions.getVisibility();
        player.setButtonState(R.id.action_translate_captions, 1);
        if (availableInfo != null || !cues.isEmpty()) load();
        else message("正在尋找字幕…");
    }
    boolean isChoosingCaptions() {
        return modeMenu != null && modeMenu.isShowing();
    }

    void showModeMenu() {
        if (isChoosingCaptions()) return;
        LinearLayout options = captionSheet("翻譯字幕");
        PopupWindow menu = modeMenu;
        for (int i = 0; i < 2; i++) {
            boolean both = i == 1;
            TextView choice = addChoice(options, both ? "雙字幕" : "單字幕", both == dual);
            choice.setContentDescription(both ? "雙字幕，原文和繁體中文" : "單字幕，繁體中文");
            choice.setOnClickListener(v -> {
                dual = both;
                context.getSharedPreferences("caption_style", Context.MODE_PRIVATE).edit().putBoolean("dual", both).apply();
                menu.dismiss();
                if (!enabled) toggle();
                else refreshPosition();
            });
        }
        showSheet(options, dual ? 1 : 0);
    }

    private LinearLayout captionSheet(String title) {
        View panel = LayoutInflater.from(context).inflate(R.layout.tv_caption_sheet, root, false);
        ((TextView) panel.findViewById(R.id.sheet_title)).setText(title);
        modeMenu = new PopupWindow(panel, Math.min(dp(232), root.getWidth() - dp(40)), -2, true);
        modeMenu.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        modeMenu.setOutsideTouchable(true);
        modeMenu.setOnDismissListener(() -> modeMenu = null);
        return panel.findViewById(R.id.sheet_choices);
    }

    private TextView addChoice(LinearLayout parent, String label, boolean checked) {
        TextView row = (TextView) LayoutInflater.from(context).inflate(R.layout.tv_caption_choice, parent, false);
        row.setText(label);
        if (checked) row.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.tv_check, 0);
        parent.addView(row);
        return row;
    }

    private void showSheet(LinearLayout choices, int index) {
        if (player.isOverlayShown()) player.showOverlay(false);
        // Measure real labels and font scale, including wrapped language names.
        int maxHeight = root.getHeight() - dp(64);
        View panel = modeMenu.getContentView();
        panel.measure(View.MeasureSpec.makeMeasureSpec(modeMenu.getWidth(), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(maxHeight, View.MeasureSpec.AT_MOST));
        modeMenu.setHeight(panel.getMeasuredHeight());
        modeMenu.showAtLocation(root, Gravity.END | Gravity.CENTER_VERTICAL, dp(24), 0);
        choices.getChildAt(index).requestFocus();
    }

    private void drawCue(CaptionTranslate.Cue cue, String text) {
        if (cue == drawnCue && dual == drawnDual && Objects.equals(text,drawnText)) return;
        boolean hasTranslation = text != null && !text.isEmpty();
        boolean showOriginal = dual && cue != null && !cue.text.equals(text);
        int size = dual ? 21 : 24;
        if (drawnDual != dual || drawnText == null) {
            label.setTextSize(size);
            originalLabel.setTextSize(size);
        }
        originalLabel.setVisibility(showOriginal ? View.VISIBLE : View.GONE);
        label.setVisibility(hasTranslation ? View.VISIBLE : View.GONE);
        if (showOriginal && (cue != drawnCue || !drawnDual ||
                !cue.text.contentEquals(originalLabel.getText()))) originalLabel.setText(cue.text.replace('\n',' ').trim());
        if (hasTranslation && !Objects.equals(text,drawnText)) label.setText(text);
        drawnCue = cue;
        drawnDual = dual;
        drawnText = text;
    }

    private void stop() {
        generation++;
        ui.removeCallbacks(tick);
        if (pending != null) pending.cancel(true);
        if (enabled) {
            nativeCaptions.setVisibility(oldVisibility);
            player.setButtonState(R.id.action_translate_captions, 0);
        }
        pending = null;
        busy = false;
        enabled = false;
        captions.setVisibility(View.GONE);
    }
    private void load() {
        if (!cues.isEmpty()) { render(); return; }
        final MediaItemFormatInfo info = availableInfo;
        message("正在準備字幕…");
        final int version = generation;
        pending = worker.submit(() -> {
            try {
                CaptionTranslate.SourceChoice choice = CaptionTranslate.chooseSource(info);
                CaptionTranslate.resolveTitleAmbiguity(choice,info.getVideoId());
                Log.i("TVSubtitles", "Language choice: " + choice.expected + " via " + choice.evidence +
                        "; native tracks=" + choice.tracks.keySet());
                if (choice.selected == null) {
                    if (!choice.expected.isEmpty()) {
                        String name=Locale.forLanguageTag(choice.expected).getDisplayLanguage(Locale.TAIWAN);
                        fail(version,"這部影片沒有"+name+"原文字幕");
                    } else if (choice.tracks.isEmpty()) fail(version,"這部影片沒有可用字幕");
                    else ui.post(() -> { if (version==generation) chooseLanguage(choice,version); });
                } else {

                    readCues(choice.selected,version);
                }
            } catch (Exception e) { fail(version,"暫時無法讀取字幕"); }
        });
    }

    private void chooseLanguage(CaptionTranslate.SourceChoice choice, int version) {
        clearStatus();
        if (modeMenu != null) modeMenu.dismiss();
        LinearLayout options = captionSheet("選擇原文字幕");
        PopupWindow menu = modeMenu;
        boolean[] picked={false};
        menu.setOnDismissListener(()->{modeMenu=null;if (!picked[0] && generation==version) stop();});
        for (Map.Entry<String,MediaSubtitle> item : choice.tracks.entrySet()) {
            String name = Locale.forLanguageTag(item.getKey()).getDisplayName(Locale.TAIWAN);
            TextView option = addChoice(options, name, false);
            option.setOnClickListener(v->{
                picked[0]=true;menu.dismiss();message("正在準備字幕…");
                pending=worker.submit(()->readCues(item.getValue(),version));
            });
        }
        showSheet(options, 0);
    }

    private void readCues(MediaSubtitle selected, int version) {
        try {
            String lang = selected.getLanguageCode().toLowerCase(Locale.ROOT);
            boolean automatic = CaptionTranslate.isAsr(selected.getVssId(),android.net.Uri.parse(selected.getBaseUrl()));
            Log.i("TVSubtitles","Source "+lang+" selected ("+(automatic ? "ASR" : "authored")+")");
            boolean chinese = lang.equals("zh") || lang.startsWith("zh-") || lang.equals("yue") || lang.startsWith("yue-");
            List<CaptionTranslate.Cue> source = CaptionTranslate.fetch(selected);
            if (source.isEmpty()) throw new IOException("Empty captions");
            List<CaptionTranslate.Cue> target = chinese ? source : CaptionPhrases.build(source);
            if (target.isEmpty()) throw new IOException("Empty speech units");
            if (!chinese) Log.i("TVSubtitles", "Phrase timing: "+source.size()+" source cues, "+target.size()+" speech units");
            ui.post(() -> {
                if (version != generation) return;
                cues = source;
                chineseCues = target;
                availableInfo = null;
                localChinese = chinese;
                koreanAsr = automatic && "ko".equals(Locale.forLanguageTag(lang).getLanguage());
                convertChinese = chinese && !CaptionTranslate.traditional(lang);
                Log.i("TVSubtitles", localChinese ? "Local Chinese captions" : "Source captions ready");
                render();
            });
        } catch (Exception e) { fail(version,"暫時無法讀取字幕"); }
    }
    private void fail(int version, String message) {
        Log.i("TVSubtitles", "Unavailable: " + message);
        ui.post(() -> { if (version == generation) { stop(); message(message); } });
    }
    static String displayText(CaptionTranslate.Cue phrase, CaptionTranslate.Cue original) {
        // A joined phrase may span two distinct source cues. Follow the original clock
        // while waiting for a translation or if both attempts missed this ID.
        if (phrase == null || phrase.translated == null || phrase.missingTranslation)
            return original == null ? null : original.text;
        return phrase.translated.isEmpty() ? null : phrase.translated; // deliberate ASR omission
    }

    private void render() {
        if (!enabled || !player.isAdded() || chineseCues.isEmpty()) return;
        long time = player.getPositionMs();
        int originalIndex = CaptionPhrases.indexAt(cues,time);
        long originalEnd = CaptionPhrases.endAt(cues,originalIndex);
        CaptionTranslate.Cue original = time < originalEnd ? cues.get(originalIndex) : null;

        int index = CaptionPhrases.indexAt(chineseCues,time);
        long chineseEnd = CaptionPhrases.endAt(chineseCues,index);
        CaptionTranslate.Cue phrase = time < chineseEnd ? chineseCues.get(index) : null;
        String text = displayText(phrase, original);
        boolean visible = text != null || (dual && original != null);
        if (visible) {
            if (text != null && status.getVisibility() == View.VISIBLE) {
                ui.removeCallbacks(hideStatus);
                clearStatus();
            }
            FrameLayout.LayoutParams layout = (FrameLayout.LayoutParams) captions.getLayoutParams();
            boolean controlsVisible = player.isOverlayShown();
            int gravity = (controlsVisible ? Gravity.TOP : Gravity.BOTTOM) | Gravity.CENTER_HORIZONTAL;
            if (layout.gravity != gravity) {
                layout.gravity = gravity;
                layout.topMargin = controlsVisible ? dp(66) : 0;
                captions.setLayoutParams(layout);
            }
            nativeCaptions.setVisibility(View.INVISIBLE);
            drawCue(original, text);
        }
        captions.setVisibility(visible ? View.VISIBLE : View.GONE);
        if ((!localChinese || convertChinese) && !busy) {
            int target = index < 0 ? 0 : time >= chineseEnd ? index + 1 : index;
            if (target < chineseCues.size() && chineseCues.get(target).translated != null) {
                target = player.getPlayWhenReady() ? (target / BATCH + 1) * BATCH : chineseCues.size();
            }
            if (target < chineseCues.size() && chineseCues.get(target).translated == null &&
                    chineseCues.get(target).start <= time + 3500) translateBatch(target / BATCH * BATCH);
        }
        long nextBoundary = index + 1 < chineseCues.size() ? chineseCues.get(index+1).start : Long.MAX_VALUE;
        if (chineseEnd > time) nextBoundary = Math.min(nextBoundary,chineseEnd);
        if (originalIndex + 1 < cues.size()) nextBoundary = Math.min(nextBoundary,cues.get(originalIndex+1).start);
        if (originalEnd > time) nextBoundary = Math.min(nextBoundary,originalEnd);
        long delayMs = 450;
        if (player.isPlaying() && nextBoundary != Long.MAX_VALUE) {
            double speed = Math.max(0.1, player.getSpeed());
            delayMs = Math.max(32, Math.min(delayMs, (long) Math.ceil((nextBoundary - time) / speed)));
        }
        ui.postDelayed(tick, delayMs);
    }
    void refreshPosition() {
        if (!enabled || cues.isEmpty()) return;
        ui.removeCallbacks(tick);
        render();
    }
    private File cacheFor(List<CaptionTranslate.Cue> source, int first, int last, boolean automaticKorean) throws Exception {
        String input = CaptionTranslate.requestData(source,first,last,null).toString();
        String version = automaticKorean ? "tw-ko-asr-v3" : "tw-dialogue-pairs-v1";
        byte[] hash = MessageDigest.getInstance("SHA-256").digest((version+input).getBytes(StandardCharsets.UTF_8));
        return new File(context.getCacheDir(),"tw-"+Base64.encodeToString(hash, Base64.URL_SAFE | Base64.NO_WRAP));
    }
    private List<String> cached(File file, int count) {
        if (!file.isFile()) return null;
        try {
            JSONArray array = new JSONArray(new String(Files.readAllBytes(file.toPath()),StandardCharsets.UTF_8));
            if (array.length() != count) return null;
            List<String> result = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                if (!(array.opt(i) instanceof String)) return null;
                result.add(array.getString(i));
            }
            return Collections.frequency(result, "") == count ? null : result;
        } catch (Exception e) { return null; }
    }
    private void translateBatch(int first) {
        final int version = generation;
        final List<CaptionTranslate.Cue> source = chineseCues;
        final int last = Math.min(source.size(), first+BATCH);
        final boolean local = convertChinese;
        final boolean automaticKorean = koreanAsr;
        busy = true;
        pending = worker.submit(() -> {
            try {
                List<String> lines;
                String origin;
                if (local) {
                    if (converter == null) converter = Transliterator.getInstance("Simplified-Traditional");
                    lines = new ArrayList<>(last - first);
                    for (int i = first; i < last; i++) lines.add(converter.transliterate(source.get(i).text));
                    origin = "Local";
                } else {
                    File file = cacheFor(source,first,last,automaticKorean);
                    lines = cached(file,last-first);
                    origin = lines == null ? "API" : "Cache";
                    if (lines == null) {
                        if (Thread.currentThread().isInterrupted()) return;
                        lines = CaptionTranslate.translate(source, first, last, automaticKorean,
                                (prompt, input) -> CaptionTranslate.requestLines(context, prompt, input),
                                partial -> publish(version, first, partial, false));
                        if (!lines.contains(null)) {
                            try { Files.write(file.toPath(), new JSONArray(lines).toString().getBytes(StandardCharsets.UTF_8)); }
                            catch (IOException ignored) {}
                        }
                    }
                }
                Log.i("TVSubtitles", origin + " batch at " + source.get(first).start);
                publish(version, first, lines, true);
            } catch (Exception e) {
                String detail = e.getMessage() == null ? "" : e.getMessage();
                String reason;
                if (e instanceof FileNotFoundException) reason = "尚未設定翻譯金鑰";
                else if (e instanceof java.security.GeneralSecurityException) reason = "無法解鎖這台電視的翻譯金鑰";
                else if (detail.equals("HTTP 401") || detail.equals("HTTP 403")) reason = "翻譯金鑰未獲授權";
                else if (detail.equals("HTTP 402")) reason = "翻譯額度不足";
                else if (detail.equals("HTTP 429")) reason = "翻譯服務繁忙，請稍後重試";
                else if (detail.matches("HTTP [0-9]{3}")) reason = "翻譯服務回應 " + detail;
                else if (e instanceof java.net.SocketTimeoutException) reason = "翻譯連線逾時";
                else if (e instanceof java.net.UnknownHostException || e instanceof java.net.ConnectException) reason = "無法連上翻譯服務";
                else if (e instanceof javax.net.ssl.SSLException) reason = "無法建立安全的翻譯連線";
                else reason = "無法取得翻譯，請重新開啟翻譯";
                Log.w("TVSubtitles","Translation failed: " + e.getClass().getSimpleName() +
                        (detail.matches("HTTP [0-9]{3}") ? " " + detail : ""));
                fail(version,reason);
            }
        });
    }

    private void publish(int version, int first, List<String> lines, boolean complete) {
        ui.post(() -> {
            if (version != generation) return;
            for (int i = 0; i < lines.size(); i++) {
                CaptionTranslate.Cue cue = chineseCues.get(first + i);
                String line = lines.get(i);
                if (!complete && line == null) continue;
                cue.missingTranslation = line == null;
                cue.translated = line == null ? "" : line;
            }
            if (complete) busy = false;
            refreshPosition();
        });
    }
}
