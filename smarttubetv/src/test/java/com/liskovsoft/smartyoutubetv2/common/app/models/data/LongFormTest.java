package com.liskovsoft.smartyoutubetv2.common.app.models.data;

import android.app.Application;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 29, application = Application.class)
public class LongFormTest {
    private MediaGroup shelf(int type, String title) {
        return (MediaGroup) Proxy.newProxyInstance(MediaGroup.class.getClassLoader(),
                new Class<?>[]{MediaGroup.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getTitle": return title;
                        case "getType": return type;
                        default: throw new AssertionError("Hidden shelves must skip item loading");
                    }
                });
    }

    @Test public void hidesTypedAndUntaggedShortsShelvesWithoutMatchingNormalTitles() {
        assertTrue(VideoGroup.from(shelf(MediaGroup.TYPE_SHORTS, null)).isEmpty());
        assertTrue(VideoGroup.from(shelf(MediaGroup.TYPE_SEARCH, " Shorts ")).isEmpty());
        assertTrue(VideoGroup.from(shelf(MediaGroup.TYPE_HOME, "短影片")).isEmpty());
        assertFalse(VideoGroup.isShortsShelf(shelf(MediaGroup.TYPE_SEARCH, "How to sew shorts")));
        assertFalse(VideoGroup.isShortsShelf(shelf(MediaGroup.TYPE_SEARCH, null)));
    }

    @Test public void filtersMixedQueuesAndAppendsWithoutMutatingOrLosingChapters() {
        Video shortVideo = Video.from("short");
        shortVideo.isShorts = true;
        Video video = Video.from("regular");
        Video chapter = new Video();
        chapter.isChapter = true;
        List<Video> queue = Arrays.asList(shortVideo, video, chapter);
        VideoGroup displayed = VideoGroup.from(queue);
        assertEquals(Arrays.asList(video, chapter), displayed.getVideos());
        assertEquals(3, queue.size());
        assertTrue(VideoGroup.from(Collections.singletonList(shortVideo.copy())).isEmpty());
        displayed.add(Video.from(shortVideo));
        assertEquals(2, displayed.getSize());
        VideoGroup.from(displayed, shelf(MediaGroup.TYPE_SEARCH, "Shorts"));
        assertEquals(2, displayed.getSize());
    }
}
