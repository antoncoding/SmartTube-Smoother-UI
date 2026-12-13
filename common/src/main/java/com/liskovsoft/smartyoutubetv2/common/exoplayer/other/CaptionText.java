package com.liskovsoft.smartyoutubetv2.common.exoplayer.other;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.regex.Pattern;

public final class CaptionText {
    private static final Pattern SPEAKER = Pattern.compile("(?im)^[\\p{Zs}\\t]*(?:(?:>{2,}|＞{2,}|(?:&gt;){2,})[\\p{Zs}\\t]*)+");
    private static final Pattern SPACE = Pattern.compile("[\\p{Zs}\\s]+");
    private static final Pattern BEFORE_PUNCTUATION = Pattern.compile(" +(?=[,.;:!?，。！？；：、])");

    private CaptionText() {}

    // Some caption files split [sound descriptions] across two timed cues. Keep their
    // original indices, and remove only spans that actually have a closing bracket.
    public static List<String> clean(List<String> cues) {
        BitSet hidden = new BitSet();
        ArrayDeque<Integer> open = new ArrayDeque<>();
        int offset = 0;
        for (String cue : cues) {
            if (cue == null) continue;
            for (int i = 0; i < cue.length(); i++) {
                char ch = cue.charAt(i);
                if (ch == '[' || ch == '［' || ch == '【') open.push(offset + i);
                else if ((ch == ']' || ch == '］' || ch == '】') && !open.isEmpty())
                    hidden.set(open.pop(), offset + i + 1);
            }
            offset += cue.length();
        }
        List<String> output = new ArrayList<>(cues.size());
        offset = 0;
        for (String cue : cues) {
            if (cue == null) { output.add(null); continue; }
            String text = cue;
            int first = hidden.nextSetBit(offset);
            if (first >= offset && first < offset + cue.length()) {
                StringBuilder kept = new StringBuilder(cue.length());
                for (int i = 0; i < cue.length(); i++) {
                    if (hidden.get(offset + i)) continue;
                    char ch = cue.charAt(i);
                    if (i > 0 && hidden.get(offset+i-1) && kept.length()>0 && asciiWord(ch)
                            && asciiWord(kept.charAt(kept.length()-1))) kept.append(' ');
                    kept.append(ch);
                }
                text = kept.toString();
            }
            offset += cue.length();
            text = SPEAKER.matcher(text).replaceAll("");
            text = SPACE.matcher(text).replaceAll(" ").trim();
            output.add(BEFORE_PUNCTUATION.matcher(text).replaceAll(""));
        }
        return output;
    }
    private static boolean asciiWord(char ch) {
        return ch < 128 && Character.isLetterOrDigit(ch);
    }
}
