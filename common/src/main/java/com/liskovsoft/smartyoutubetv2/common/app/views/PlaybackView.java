package com.liskovsoft.smartyoutubetv2.common.app.views;

import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerManager;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.listener.PlayerEventListener;

public interface PlaybackView extends PlayerManager {
    default void offerCaptions(com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo info) {}
    void showProgressBar(boolean show);
}
