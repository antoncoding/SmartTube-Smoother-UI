package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.app.Application;
import android.view.View;
import android.widget.FrameLayout;

import com.liskovsoft.smartyoutubetv2.tv.ui.playback.CaptionTranslate.Cue;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;
import org.robolectric.util.ReflectionHelpers;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;
import static org.robolectric.util.ReflectionHelpers.ClassParameter.from;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=29, application=Application.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class CaptionRecoveryTest {
    private final List<Cue> source = Arrays.asList(new Cue(0, 900, "I know."),
            new Cue(900, 1800, "You do?"), new Cue(1800, 2700, "Of course."));

    @Test public void fencedWrappedOutOfOrderNeedsNoRepair() throws Exception {
        List<String> lines = CaptionTranslate.translate(source, 0, 3, false, (prompt, input) -> {
            assertFalse(input.has("draft"));
            return "```json\n{\"translations\":{\"p2\":\"當然。\",\"p0\":\"我知道。\",\"p1\":\"真的？\"}}\n```";
        }, partial -> fail());
        assertEquals(Arrays.asList("我知道。", "真的？", "當然。"), lines);
    }

    @Test public void truncatedReplyIsPublishedBeforeRepairWhichCannotOverwriteIt() throws Exception {
        List<List<String>> partial = new ArrayList<>();
        String broken = "{\"p2\":\"當然。\",\"p0\":\"我知道。\",\"p1\":\"真";
        List<String> lines = CaptionTranslate.translate(source, 0, 3, false, (prompt, input) -> {
            if (!input.has("draft")) return broken;
            assertEquals(1, partial.size());
            assertEquals(broken, input.getString("draft"));
            JSONObject cards = input.getJSONObject("cards");
            assertEquals(1, cards.length());
            assertEquals("You do?", cards.getString("p1"));
            assertEquals("Of course.", input.getJSONObject("contextOnly").getString("p2"));
            return "{\"p0\":\"覆蓋\",\"p1\":\"真的？\"}";
        }, partial::add);
        assertEquals(Arrays.asList("我知道。", null, "當然。"), partial.get(0));
        assertEquals(Arrays.asList("我知道。", "真的？", "當然。"), lines);
    }

    @Test public void ambiguousRowsAreNeverAssignedByPosition() throws Exception {
        for (String draft : Arrays.asList("[\"我知道。\",\"當然。\"]", "{\"p1\":\"我知道。\",\"p2\":\"真的？\",\"p3\":\"當然。\"}")) {
            List<String> lines = CaptionTranslate.translate(source, 0, 3, false, (prompt, input) -> {
                if (!input.has("draft")) return draft;
                assertEquals(3, input.getJSONObject("cards").length());
                assertTrue(prompt.contains("by meaning"));
                return "{\"p2\":\"當然。\", \"p0\":\"我知道。\"}";
            }, partial -> fail());
            assertEquals(Arrays.asList("我知道。", null, "當然。"), lines);
        }
    }

    @Test public void duplicateIdsAndWrongTypesAreRepairedWithoutShiftingOtherLines() throws Exception {
        List<String> lines = CaptionTranslate.translate(source, 0, 3, false, (prompt, input) -> {
            if (!input.has("draft")) return "{\"p0\":\"一\",\"p0\":\"二\",\"p1\":42,\"p2\":\"當然。\"}";
            assertEquals(2, input.getJSONObject("cards").length());
            throw new IOException("timeout");
        }, partial -> assertEquals(Arrays.asList(null, null, "當然。"), partial));
        assertEquals(Arrays.asList(null, null, "當然。"), lines);
    }

    @Test public void unusableBatchIsBoundedAndNextBatchStillTranslates() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        List<String> lines = CaptionTranslate.translate(source, 0, 2, false, (prompt, input) -> {
            calls.incrementAndGet();
            return "not JSON";
        }, partial -> fail());
        assertEquals(2, calls.get());
        assertEquals(Arrays.asList(null, null), lines);
        assertEquals(Arrays.asList("當然。"), CaptionTranslate.translate(source, 2, 3, false,
                (prompt, input) -> "{\"p0\":\"當然。\"}", partial -> fail()));
    }

    @Test public void entirelyBlankAsrIsRetriedButAnIndividualOmissionIsKept() throws Exception {
        List<String> lines = CaptionTranslate.translate(source, 0, 3, true, (prompt, input) ->
                input.has("draft") ? "{\"p0\":\"我知道。\",\"p1\":null,\"p2\":\"當然。\"}"
                        : "{\"p0\":null,\"p1\":null,\"p2\":null}", partial -> fail());
        assertEquals(Arrays.asList("我知道。", "", "當然。"), lines);
    }

    @Test public void failedBatchUsesCurrentOriginalAndLeavesSessionActive() {
        FrameLayout host = new FrameLayout(RuntimeEnvironment.getApplication());
        CaptionSession session = new CaptionSession(new PlaybackFragment() {
            @Override public void setButtonState(int id, int state) {}
        }, host, new View(host.getContext()));
        try {
            Cue joined = new Cue(0, 1800, "I know. You do?");
            assertEquals("I know.", CaptionSession.displayText(joined, source.get(0)));
            session.toggle();
            ReflectionHelpers.setField(session, "chineseCues", Arrays.asList(joined));
            ReflectionHelpers.setField(session, "busy", true);
            ReflectionHelpers.callInstanceMethod(session, "publish", from(int.class, 0), from(int.class, 0),
                    from(List.class, Arrays.asList((String)null)), from(boolean.class, true));
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            assertTrue((boolean)ReflectionHelpers.getField(session, "enabled"));
            assertFalse((boolean)ReflectionHelpers.getField(session, "busy"));
            assertTrue(joined.missingTranslation);
            assertNotNull(joined.translated);
            assertEquals("You do?", CaptionSession.displayText(joined, source.get(1)));
            assertNull(CaptionSession.displayText(joined, null));
            joined.missingTranslation = false; // intentional omission rather than a failed ID
            assertNull(CaptionSession.displayText(joined, source.get(1)));
        } finally {
            session.close();
        }
    }

    @Test(expected=IOException.class) public void authenticationFailureDoesNotTriggerPaidRepair() throws Exception {
        CaptionTranslate.translate(source, 0, 3, false, (prompt, input) -> {
            assertFalse(input.has("draft"));
            throw new IOException("HTTP 401");
        }, partial -> fail());
    }
}
