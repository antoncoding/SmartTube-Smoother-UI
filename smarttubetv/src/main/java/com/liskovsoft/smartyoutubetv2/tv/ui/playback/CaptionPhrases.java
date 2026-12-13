package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import static com.liskovsoft.smartyoutubetv2.tv.ui.playback.CaptionTranslate.Cue;

/** Dialogue normally follows the original cue. Only attach an obvious short continuation. */
final class CaptionPhrases {
    private static final Pattern TURN = Pattern.compile("(?i)^\\s*(?:(?:\\[[^\\]]*\\]|［[^］]*］|【[^】]*】)\\s*)*(?:>{2,}|＞{2,}|(?:&gt;){2,}|[-–—]\\s+|\\p{Lu}[\\p{L} .'’-]{0,24}:\\s+)");
    private static final Pattern OBJECT = Pattern.compile("(?i)^(?:it|them|him|her|us|me|you|that|this)(?:\\s+(?:too|again|anymore|either))?[.!?,;…]*$");
    private static final Pattern OPEN_END = Pattern.compile("(?i).*\\b(?:the|an?|my|your|our|their|his|its|because|although|to|of|with|into|about)$");
    private CaptionPhrases() {}

    static boolean startsTurn(String raw) { return TURN.matcher(raw).find(); }

    static List<Cue> build(List<Cue> source) {
        List<Cue> result = new ArrayList<>(source.size());
        for (int i = 0; i < source.size(); i++) {
            Cue first = source.get(i);
            long end = endAt(source,i);
            if (end <= first.start) continue;
            if (i+1 < source.size()) {
                Cue next = source.get(i+1);
                long nextEnd = endAt(source,i+1);
                if (nextEnd > next.start && join(first,end,next,nextEnd)) {
                    result.add(new Cue(first.start,nextEnd,first.text+" "+next.text));
                    i++;
                    continue;
                }
            }
            result.add(new Cue(first.start,end,first.text));
        }
        return result;
    }

    private static boolean join(Cue first, long end, Cue next, long nextEnd) {
        if (next.newSpeaker || next.start-end > 250 || next.start-first.start > 2600 || next.text.length() > 24) return false;
        String left = first.text.trim(), right = next.text.trim();
        if (left.isEmpty() || right.isEmpty() || sentenceEnded(left)) return false;
        if (nextEnd-first.start <= 5200 && nextEnd-next.start <= 2800 && koreanContinuation(left,right)) return true;
        if (nextEnd-first.start > 4400 || nextEnd-next.start > 1700) return false;
        // A capitalized reply or question can be a different speaker even without a marker.
        if (!Character.isLowerCase(right.codePointAt(0)) || right.endsWith("?") || right.endsWith("？")) return false;
        if (OBJECT.matcher(right).matches()) return true;
        return OPEN_END.matcher(left).matches() && right.split("\\s+").length <= 3;
    }

    private static boolean koreanContinuation(String left, String right) {
        // An ability construction can break between its bound noun and auxiliary.
        if (left.endsWith(" 수")) return right.startsWith("있") || right.startsWith("없");
        // A place or object followed by a short dependent verb, e.g. a direction
        // broken immediately before the verb. Exclude promises and standalone replies.
        if (!(left.endsWith("에") || left.endsWith("에서") || left.endsWith("으로") ||
                left.endsWith("가운데") || left.endsWith("을") || left.endsWith("를"))) return false;
        if (right.length()<2 || right.length()>5 || !right.endsWith("게") ||
                right.equals("그게") || right.equals("이게") || right.equals("저게") || right.equals("그러게")) return false;
        for (int i=0;i<right.length();i++) if (right.charAt(i)<'가' || right.charAt(i)>'힣') return false;
        return (right.charAt(right.length()-2)-'가') % 28 != 8; // -ㄹ게 is a possible new turn.
    }

    private static boolean sentenceEnded(String text) {
        for (int i=text.length()-1; i>=0; i--) {
            char c=text.charAt(i);
            if (Character.isWhitespace(c) || "\"'”’」』）)".indexOf(c)>=0) continue;
            return ".!?。！？…:：".indexOf(c)>=0;
        }
        return true;
    }

    static int indexAt(List<Cue> track, long time) {
        int low=0, high=track.size();
        while (low < high) {
            int mid=(low+high)>>>1;
            if (track.get(mid).start<=time) low=mid+1;
            else high=mid;
        }
        return low-1;
    }

    static long endAt(List<Cue> track, int i) {
        if (i<0) return Long.MIN_VALUE;
        return i+1 < track.size() ? Math.min(track.get(i).end,track.get(i+1).start) : track.get(i).end;
    }
}
