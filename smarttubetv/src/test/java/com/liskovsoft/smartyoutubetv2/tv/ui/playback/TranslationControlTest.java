package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import com.liskovsoft.smartyoutubetv2.common.exoplayer.other.CaptionText;

import android.app.Application;
import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.leanback.widget.Action;
import androidx.leanback.widget.PlaybackControlsRow;
import android.graphics.drawable.Drawable;
import com.liskovsoft.mediaserviceinterfaces.data.SponsorSegment;
import com.liskovsoft.smartyoutubetv2.common.prefs.SponsorBlockData;
import org.robolectric.util.ReflectionHelpers;
import androidx.leanback.widget.Presenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tooltips.ControlButtonPresenterSelector;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=29, qualifiers="zh-rTW-w960dp-h540dp-land-television-xhdpi", application=Application.class)
public class TranslationControlTest {
    private static com.liskovsoft.mediaserviceinterfaces.data.MediaSubtitle fixtureTrack(String lang, String kind, String extra) {
        return new com.liskovsoft.mediaserviceinterfaces.data.MediaSubtitle() {
            public String getBaseUrl(){return "https://www.youtube.com/api/timedtext?lang="+lang+extra;}
            public String getVssId(){return "."+lang;}
            public String getLanguageCode(){return lang;}
            public String getType(){return kind;}
            public String getName(){return lang;}
            public String getMimeType(){return "text/vtt";}
            public String getCodecs(){return null;}
            public boolean isTranslatable(){return true;}
        };
    }
    private static CaptionTranslate.SourceChoice pickTracks(String title, com.liskovsoft.mediaserviceinterfaces.data.MediaSubtitle... tracks) {
        Class<com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo> type=com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo.class;
        return CaptionTranslate.chooseSource(type.cast(java.lang.reflect.Proxy.newProxyInstance(type.getClassLoader(),new Class<?>[]{type},
                (p,m,a)->{
                    if (m.getName().equals("getSubtitles")) return java.util.Arrays.asList(tracks);
                    if (m.getName().equals("getAdaptiveFormats")) return java.util.Collections.emptyList();
                    if (m.getName().equals("getTitle")) return title;
                    throw new AssertionError(m.getName());
                })));
    }
    @Test public void koreanVlogUsesKoreanManualTrackEvenWhenIndonesianIsListedFirstAndDuplicatedAsAsr() {
        com.liskovsoft.mediaserviceinterfaces.data.MediaSubtitle id=fixtureTrack("id",null,"");
        com.liskovsoft.mediaserviceinterfaces.data.MediaSubtitle ko=fixtureTrack("ko",null,"");
        com.liskovsoft.mediaserviceinterfaces.data.MediaSubtitle pseudo=fixtureTrack("id","asr","");
        String title="🇯🇵가마쿠라 당일치기 사진 여행 Vlog";
        assertSame(ko,pickTracks(title,id,pseudo,fixtureTrack("ko","asr","&tlang=ko"),ko).selected);
        assertNull(pickTracks(title,id,pseudo).selected);
        assertNull(pickTracks("Travel Vlog",id,ko,pseudo).selected);
    }

    @Test public void removesSpeakerPrefixesAndSoundDescriptionsBeforeTranslation() {
        java.util.List<String> raw=java.util.Arrays.asList(">> [Music]", ">> Hello [Applause] there!", "[間奏]", "［音樂］你好", "【掌聲】再見",
                "one [quiet", "music] two", ">> first\n>> second", "Hello[Music]world", "x >> 2", "[unclosed", null);
        assertEquals(java.util.Arrays.asList("", "Hello there!", "", "你好", "再見", "one", "two", "first second", "Hello world", "x >> 2", "[unclosed", null),
                CaptionText.clean(raw));
    }

    private static CaptionTranslate.Cue timed(long start,long end,String text) {
        return new CaptionTranslate.Cue(start,end,text);
    }

    @Test public void trailingObjectSharesItsChinesePhraseButKeepsItsOriginalTimestamp() {
        java.util.List<CaptionTranslate.Cue> source=java.util.Arrays.asList(
                timed(1000,3500,"let is why somebody is still ignoring"),timed(3500,4150,"it."),
                timed(4200,6200,"A new sentence."),timed(9000,11000,"After a pause"));
        java.util.List<CaptionTranslate.Cue> zh=CaptionPhrases.build(source);
        assertEquals(3,zh.size());
        assertEquals("let is why somebody is still ignoring it.",zh.get(0).text);
        assertEquals(0,CaptionPhrases.indexAt(source,3499));
        assertEquals(1,CaptionPhrases.indexAt(source,3500));
        assertEquals(0,CaptionPhrases.indexAt(zh,3500));
        assertEquals(4150,CaptionPhrases.endAt(source,1));
        assertEquals(4150,CaptionPhrases.endAt(zh,0));
        assertEquals(6200,CaptionPhrases.endAt(zh,1));
        assertEquals(-1,CaptionPhrases.indexAt(zh,500));
    }

    @Test public void friendsStyleRepliesKeepTheirOwnAudioBoundaries() {
        java.util.List<CaptionTranslate.Cue> source=java.util.Arrays.asList(
                timed(0,1050,"I know."),timed(1050,1700,"You do?"),timed(1700,3300,"I was talking to"),
                new CaptionTranslate.Cue(3300,3950,"you.",true),timed(3950,5100,"I keep ignoring"),
                timed(5500,5900,"it."),timed(8000,9000,"on the"),timed(9000,9800,"table."));
        java.util.List<CaptionTranslate.Cue> target=CaptionPhrases.build(source);
        assertEquals(7,target.size());
        for (int i=0; i<6; i++) {
            assertEquals(source.get(i).start,target.get(i).start);
            assertEquals(source.get(i).end,target.get(i).end);
        }
        assertEquals("on the table.",target.get(6).text);
        assertEquals(9800,CaptionPhrases.endAt(target,6));
        assertTrue(CaptionPhrases.startsTurn(">> You."));
        assertTrue(CaptionPhrases.startsTurn("[Music] >> Ross: hi"));
        assertEquals(1050,CaptionPhrases.endAt(target,0));
        assertEquals(1,CaptionPhrases.indexAt(target,1050));
    }

    @Test public void koreanAsrPhotoDirectionIsOneCardAndStopsAtMusic() {
        java.util.List<CaptionTranslate.Cue> speech=CaptionTranslate.speechCues(java.util.Arrays.asList(
                timed(1180919,1185470,"한이 가만 있어 봐이 분들을 가운데"),
                timed(1183480,1189990,"쓰게"),timed(1185470,1192730,"[음악]"),
                timed(1189990,1197640,"[웃음]"),timed(1197640,1201679,"해야지 n")));
        java.util.List<CaptionTranslate.Cue> cards=CaptionPhrases.build(speech);
        assertEquals(3,speech.size());
        assertEquals(2,cards.size());
        assertEquals("한이 가만 있어 봐이 분들을 가운데 쓰게",cards.get(0).text);
        assertEquals(1180919,cards.get(0).start);
        assertEquals(1185470,cards.get(0).end);
        assertEquals(1185470,speech.get(1).end);
        assertTrue(speech.get(2).newSpeaker);
        CaptionTranslate.applyVerifiedTranscript("other-video",speech);
        assertEquals("쓰게",speech.get(1).text);
        CaptionTranslate.applyVerifiedTranscript("j5JzbcivCcw",speech);
        assertEquals("여성 분들을 가운데 서게 해야지~",speech.get(1).text);
        assertEquals(speech.get(0).end,speech.get(1).start);
        assertEquals(1185470,speech.get(1).end);
        speech.set(0,timed(1180919,1183480,"한이 가만 있어 봐이 분들을 가운데"));
        speech.set(1,timed(1183480,1185470,"updated source"));
        CaptionTranslate.applyVerifiedTranscript("j5JzbcivCcw",speech);
        assertEquals("updated source",speech.get(1).text);
    }

    @Test public void koreanPairsRespectSpeakerChangesPausesAndIndependentReplies() {
        java.util.List<CaptionTranslate.Cue> cues=java.util.Arrays.asList(
                timed(0,1300,"바꿀 수"),timed(1300,2800,"있거든요"),
                timed(2800,4200,"무대 가운데"),new CaptionTranslate.Cue(4200,4800,"서게",true),
                timed(4800,5500,"무대 가운데"),timed(5900,7000,"서게"),
                timed(7000,8500,"그곳에"),timed(8500,9100,"갈게"));
        assertEquals(7,CaptionPhrases.build(cues).size());
    }

    @Test public void musicAtTheSameStartAsSpeechKeepsTheSpokenLine() {
        java.util.List<CaptionTranslate.Cue> cues=CaptionTranslate.speechCues(java.util.Arrays.asList(
                timed(0,3000,"Still talking."),timed(0,2000,"[Music]"),timed(2500,4000,"[Applause]")));
        assertEquals(1,cues.size());
        assertEquals(2500,cues.get(0).end);
    }

    @Test public void explicitAsrOmissionSurvivesRepairAndMissingKeysAreRetried() throws Exception {
        java.util.List<String> lines=new java.util.ArrayList<>(java.util.Arrays.asList(null,null,null));
        org.json.JSONObject reply=new org.json.JSONObject().put("p0",org.json.JSONObject.NULL).put("p2","嗯");
        CaptionTranslate.applyLines(reply,lines,true);
        assertEquals(java.util.Arrays.asList("",null,"嗯"),lines);
        CaptionTranslate.applyLines(new org.json.JSONObject("{p0:'亂補',p1:'好'}"),lines,true);
        assertEquals(java.util.Arrays.asList("","好","嗯"),lines);
        lines.set(0,null);
        CaptionTranslate.applyLines(reply,lines,false);
        assertNull(lines.get(0));
    }

    @Test public void dialogueRepairOnlyRequestsMissingCardsAndNeverMovesOtherReplies() throws Exception {
        java.util.List<CaptionTranslate.Cue> units=java.util.Arrays.asList(timed(0,800,"before"),timed(900,2000,"a"),timed(2000,3100,"b"),timed(3100,4000,"after"));
        java.util.List<String> output=new java.util.ArrayList<>(java.util.Arrays.asList(null,null));
        CaptionTranslate.applyLines(new org.json.JSONObject("{p1:'乙'}"),output,false);
        org.json.JSONObject request=CaptionTranslate.requestData(units,1,3,output);
        assertEquals(1,request.getJSONObject("cards").length());
        assertEquals("a",request.getJSONObject("cards").getString("p0"));
        assertEquals("before",request.getJSONObject("contextOnly").getString("before"));
        assertEquals("after",request.getJSONObject("contextOnly").getString("after"));
        CaptionTranslate.applyLines(new org.json.JSONObject("{p1:'不應覆蓋',p0:'甲'}"),output,false);
        assertEquals(java.util.Arrays.asList("甲","乙"),output);
    }

    @Test public void customFormKeepsKeyboardActionsAndPasswordField() {
        Context ctx = new ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.App_Theme_DarkGrey_Preferences);
        com.liskovsoft.smartyoutubetv2.common.utils.TvFormDialog dialog =
                new com.liskovsoft.smartyoutubetv2.common.utils.TvFormDialog(ctx, "設定", R.layout.web_proxy_dialog);
        assertNotNull(dialog.findViewById(R.id.proxy_password));
        assertTrue(dialog.findViewById(android.R.id.button1).isFocusable());
        assertTrue(dialog.findViewById(android.R.id.button2).isFocusable());
        assertEquals(View.GONE, dialog.findViewById(android.R.id.button3).getVisibility());
    }

    @Test public void darkTvPlaybackResolvesBothProgressColors() {
        Context ctx = new ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.App_Theme_DarkGrey_Player);
        Presenter renderer = new com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks.PlaybackTransportRowPresenter();
        Presenter.ViewHolder holder = renderer.onCreateViewHolder(new FrameLayout(ctx));
        assertNotNull(holder.view.findViewById(R.id.playback_progress));
    }

    @Test public void settingsAndCaptionChoicesShareRemoteFocusAndContrast() {
        Context ctx = new ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.App_Theme_DarkGrey_Preferences);
        FrameLayout host = new FrameLayout(ctx);
        android.view.LayoutInflater inflater = android.view.LayoutInflater.from(ctx);
        View pane = inflater.inflate(R.layout.leanback_settings_fragment, host, false)
                .findViewById(R.id.settings_preference_fragment_container);
        assertNotNull(pane.getBackground());
        for (int id : new int[]{R.layout.tv_caption_choice, R.layout.leanback_preference,
                R.layout.leanback_list_preference_item_single, R.layout.leanback_list_preference_item_multi}) {
            View row = inflater.inflate(id, host, false);
            assertTrue(row.isFocusable());
            TextView label = row instanceof TextView ? (TextView)row : row.findViewById(android.R.id.title);
            int[] focus = {android.R.attr.state_enabled, android.R.attr.state_focused};
            assertEquals(ctx.getColor(R.color.tv_ink), label.getTextColors().getColorForState(focus, 0));
        }
    }

    @Test public void actualPlaybackRowHasAnIconOnlyFocusableTranslationToggle() {
        Context ctx = new ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.App_Theme_Leanback_Player);
        ControlButtonPresenterSelector selector = new ControlButtonPresenterSelector(true);
        androidx.leanback.widget.ArrayObjectAdapter primary = new androidx.leanback.widget.ArrayObjectAdapter(selector);
        PlaybackControlsRow.MultiAction translate = new PlaybackControlsRow.MultiAction(R.id.action_translate_captions) {};
        translate.setDrawables(new Drawable[]{ctx.getDrawable(R.drawable.translate_captions), ctx.getDrawable(R.drawable.translate_captions_on)});
        translate.setLabels(new String[]{ctx.getString(R.string.caption_translate_enable), ctx.getString(R.string.caption_translate_disable)});
        primary.add(translate);
        PlaybackControlsRow row = new PlaybackControlsRow();
        row.setPrimaryActionsAdapter(primary);
        row.setSecondaryActionsAdapter(new androidx.leanback.widget.ArrayObjectAdapter(selector));
        Presenter renderer = new com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks.PlaybackTransportRowPresenter();
        Presenter.ViewHolder holder = renderer.onCreateViewHolder(new FrameLayout(ctx));
        renderer.onBindViewHolder(holder, row);
        View button = holder.view.findViewById(androidx.leanback.R.id.button);
        assertNotNull(holder.view.findViewById(androidx.leanback.R.id.icon));
        assertTrue(button.isFocusable());
        assertEquals(ctx.getString(R.string.caption_translate_enable), button.getContentDescription());
        translate.setIndex(1);
        primary.notifyArrayItemRangeChanged(0,1);
        renderer.onBindViewHolder(holder,row);
        button = holder.view.findViewById(androidx.leanback.R.id.button);
        assertEquals(ctx.getString(R.string.caption_translate_disable), button.getContentDescription());
        renderer.onUnbindViewHolder(holder);
    }

    @Test public void dualModeUsesEqualTypeAndIndependentLineWidthsWithoutDuplicateText() {
        Context ctx = RuntimeEnvironment.getApplication();
        ctx.getSharedPreferences("caption_style", Context.MODE_PRIVATE).edit().putBoolean("dual",true).commit();
        FrameLayout root = new FrameLayout(ctx);
        View nativeText = new View(ctx);
        root.addView(nativeText);
        View shade = new View(ctx);
        root.addView(shade);
        CaptionSession session = new CaptionSession(new PlaybackFragment(),root,nativeText);
        try {
            TextView label=ReflectionHelpers.getField(session,"label");
            TextView original=ReflectionHelpers.getField(session,"originalLabel");
            android.widget.LinearLayout captions=ReflectionHelpers.getField(session,"captions");
            assertTrue(root.indexOfChild(captions)>root.indexOfChild(shade));
            CaptionTranslate.Cue cue = new CaptionTranslate.Cue(0,3000,"Hello\nworld");
            ReflectionHelpers.callInstanceMethod(session,"drawCue",ReflectionHelpers.ClassParameter.from(CaptionTranslate.Cue.class,cue),
                    ReflectionHelpers.ClassParameter.from(String.class,"你好，世界"));
            assertEquals("Hello world",original.getText().toString());
            assertEquals("你好，世界",label.getText().toString());
            assertEquals(original.getTextSize(),label.getTextSize(),0f);
            assertEquals(-2, original.getLayoutParams().width);
            assertEquals(-2, label.getLayoutParams().width);
            CaptionTranslate.Cue tail = new CaptionTranslate.Cue(3000,3500,"it");
            ReflectionHelpers.callInstanceMethod(session,"drawCue",ReflectionHelpers.ClassParameter.from(CaptionTranslate.Cue.class,tail),
                    ReflectionHelpers.ClassParameter.from(String.class,"你好，世界"));
            assertEquals("it",original.getText().toString());
            assertEquals("你好，世界",label.getText().toString());
            ReflectionHelpers.callInstanceMethod(session,"drawCue",ReflectionHelpers.ClassParameter.from(CaptionTranslate.Cue.class,null),
                    ReflectionHelpers.ClassParameter.from(String.class,"你好，世界"));
            assertEquals(View.GONE,original.getVisibility());
            assertEquals(View.VISIBLE,label.getVisibility());
            cue = new CaptionTranslate.Cue(0,3000,"原文");
            ReflectionHelpers.callInstanceMethod(session,"drawCue",ReflectionHelpers.ClassParameter.from(CaptionTranslate.Cue.class,cue),
                    ReflectionHelpers.ClassParameter.from(String.class,"原文"));
            assertEquals("原文",label.getText().toString());
            assertEquals(View.GONE,original.getVisibility());
        } finally {
            session.close();ctx.getSharedPreferences("caption_style", Context.MODE_PRIVATE).edit().remove("dual").commit();
        }
    }

    @Test public void sponsorChoiceAndMasterSwitchSurvivePreferenceReload() {
        Context ctx = RuntimeEnvironment.getApplication();
        SponsorBlockData prefs = SponsorBlockData.instance(ctx);
        prefs.setAction(SponsorSegment.CATEGORY_SPONSOR, SponsorBlockData.ACTION_SHOW_DIALOG);
        prefs.setSponsorBlockEnabled(false);
        SponsorBlockData reloaded = ReflectionHelpers.callConstructor(SponsorBlockData.class,
                ReflectionHelpers.ClassParameter.from(Context.class, ctx));
        assertFalse(reloaded.isSponsorBlockEnabled());
        assertEquals(SponsorBlockData.ACTION_SHOW_DIALOG, reloaded.getAction(SponsorSegment.CATEGORY_SPONSOR));
        prefs.setSponsorBlockEnabled(true);
        prefs.setAction(SponsorSegment.CATEGORY_SPONSOR, SponsorBlockData.ACTION_SKIP_WITH_TOAST);
        SponsorBlockData restored = ReflectionHelpers.callConstructor(SponsorBlockData.class,
                ReflectionHelpers.ClassParameter.from(Context.class, ctx));
        assertTrue(restored.isSponsorBlockEnabled());
        assertEquals(SponsorBlockData.ACTION_SKIP_WITH_TOAST, restored.getAction(SponsorSegment.CATEGORY_SPONSOR));
    }

    @Test public void changingVideoOrLeavingPlaybackTurnsTranslationOffWithoutRedrawingAnIdleControl() {
        Context ctx = RuntimeEnvironment.getApplication();
        FrameLayout root = new FrameLayout(ctx);
        View nativeText = new View(ctx);
        root.addView(nativeText);
        java.util.List<Integer> transitions = new java.util.ArrayList<>();
        PlaybackFragment player = new PlaybackFragment() {
            @Override public void setButtonState(int id, int state) {
                assertEquals(R.id.action_translate_captions, id);
                transitions.add(state);
            }
        };
        CaptionSession captions = new CaptionSession(player, root, nativeText);
        try {
            captions.reset("first");
            assertTrue(transitions.isEmpty());
            captions.toggle();
            captions.toggle();
            captions.toggle();
            captions.reset("second");
            captions.toggle();
            captions.stopWhenHidden();
            captions.reset("third");
            assertEquals(java.util.Arrays.asList(1, 0, 1, 0, 1, 0), transitions);
            assertEquals(View.VISIBLE, nativeText.getVisibility());
        } finally {
            captions.close();
        }
    }

    @Test @org.robolectric.annotation.LooperMode(org.robolectric.annotation.LooperMode.Mode.PAUSED)
    public void videoWithNoTrackDoesNoStartupWorkAndOneClickReturnsToOff() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        FrameLayout root = new FrameLayout(ctx);
        View nativeText = new View(ctx);
        nativeText.setId(R.id.leanback_subtitles);
        root.addView(nativeText);
        com.liskovsoft.smartyoutubetv2.common.app.models.data.Video video =
                com.liskovsoft.smartyoutubetv2.common.app.models.data.Video.from("no-captions");
        java.util.List<Integer> transitions = new java.util.ArrayList<>();
        PlaybackFragment fragment = new PlaybackFragment() {
            @Override public View getView() { return root; }
            @Override public com.liskovsoft.smartyoutubetv2.common.app.models.data.Video getVideo() { return video; }
            @Override public void setButtonState(int id, int state) { transitions.add(state); }
        };
        Class<com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo> type =
                com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo.class;
        java.util.concurrent.atomic.AtomicInteger reads = new java.util.concurrent.atomic.AtomicInteger();
        fragment.offerCaptions(type.cast(java.lang.reflect.Proxy.newProxyInstance(type.getClassLoader(),
                new Class<?>[]{type}, (proxy, method, args) -> {
                    if (method.getName().equals("getVideoId")) return video.videoId;
                    if (method.getName().equals("getSubtitles")) {
                        reads.incrementAndGet();
                        return null;
                    }
                    throw new AssertionError(method.getName());
                })));
        assertEquals(1, root.getChildCount());
        assertEquals(0, reads.get());
        assertTrue(transitions.isEmpty());
        ReflectionHelpers.callInstanceMethod(fragment, "toggleTranslation");
        CaptionSession session = ReflectionHelpers.getField(fragment, "captionSession");
        try {
            long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(4);
            while (transitions.size() < 2 && System.nanoTime() < deadline) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
                Thread.sleep(5);
            }
            assertEquals(java.util.Arrays.asList(1,0), transitions);
            assertEquals(1, reads.get());
            assertEquals("這部影片沒有可用字幕", ((TextView)root.getChildAt(root.getChildCount()-1)).getText().toString());
            assertEquals(View.VISIBLE, nativeText.getVisibility());
        } finally { session.close(); }
    }

    @Test public void sponsorSkippingIsEasyToFindAndAutomaticByDefault() {
        Context ctx = RuntimeEnvironment.getApplication();
        assertEquals("略過贊助片段",
                com.liskovsoft.smartyoutubetv2.common.misc.AppDataSourceManager.instance().getSettingItems(ctx).get(0).title);
        com.liskovsoft.smartyoutubetv2.common.prefs.SponsorBlockData prefs =
                com.liskovsoft.smartyoutubetv2.common.prefs.SponsorBlockData.instance(ctx);
        assertTrue(prefs.isSponsorBlockEnabled());
        assertEquals(com.liskovsoft.smartyoutubetv2.common.prefs.SponsorBlockData.ACTION_SKIP_WITH_TOAST,
                prefs.getAction(com.liskovsoft.mediaserviceinterfaces.data.SponsorSegment.CATEGORY_SPONSOR));
    }
}
