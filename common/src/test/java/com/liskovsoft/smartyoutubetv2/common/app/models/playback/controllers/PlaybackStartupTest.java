package com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers;

import android.app.Application;
import android.content.Context;

import com.google.android.exoplayer2.DefaultLoadControl;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.service.VideoStateService;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.other.ExoPlayerInitializer;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import static org.junit.Assert.*;
import static org.robolectric.util.ReflectionHelpers.ClassParameter.from;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class)
public class PlaybackStartupTest {
    @Test public void startupUsesPlayoutDurationAndStallsKeepFullBuffer() {
        Context context = RuntimeEnvironment.getApplication();
        ExoPlayerInitializer initializer = new ExoPlayerInitializer(context);
        PlayerData data = PlayerData.instance(context);
        int previous = data.getVideoBufferType();
        try {
            for (int mode : new int[] {PlayerData.BUFFER_LOW, PlayerData.BUFFER_MEDIUM,
                    PlayerData.BUFFER_HIGH, PlayerData.BUFFER_HIGHEST}) {
                data.setVideoBufferType(mode);
                DefaultLoadControl control = ReflectionHelpers.callInstanceMethod(initializer, "createLoadControl");
                assertFalse(control.shouldStartPlayback(499_000, 1f, false));
                assertTrue(control.shouldStartPlayback(500_000, 1f, false));
                assertFalse(control.shouldStartPlayback(500_000, 2f, false));
                assertFalse(control.shouldStartPlayback(4_999_000, 1f, true));
                assertTrue(control.shouldStartPlayback(5_000_000, 1f, true));
            }
        } finally {
            data.setVideoBufferType(previous);
        }
    }

    @Test public void explicitTimeTakesPriorityOverSavedProgressBeforePreparation() {
        Context context = RuntimeEnvironment.getApplication();
        VideoStateController controller = new VideoStateController() {
            @Override public Context getContext() { return context; }
        };
        Video item = Video.from("resume-test");
        VideoStateService states = VideoStateService.instance(context);
        states.save(new VideoStateService.State(item, 14_000, 900_000));
        try {
            assertEquals(14_000L, start(controller, item));
            item.pendingPosMs = 246_000;
            assertEquals(246_000L, start(controller, item));
        } finally {
            states.removeByVideoId(item.videoId);
        }
    }

    private long start(VideoStateController controller, Video item) {
        return ReflectionHelpers.callInstanceMethod(controller, "startPositionMs",
                from(Video.class, item), from(long.class, 900_000L));
    }
}
