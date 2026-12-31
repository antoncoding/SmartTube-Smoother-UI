package com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks;

import android.content.Context;
import android.view.View;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.leanback.widget.Presenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import androidx.leanback.media.PlayerAdapter;
import androidx.leanback.widget.PlaybackControlsRow;
import androidx.leanback.widget.PlaybackRowPresenter;
import androidx.leanback.widget.RowPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.LiveStateProvider;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.SeekBarSegment;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.controller.PlayerView;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.framedrops.PlaybackBaseControlGlue;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.framedrops.PlaybackTransportControlGlue;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks.PlaybackTransportRowPresenter.TopEdgeFocusListener;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks.PlaybackTransportRowPresenter.ViewHolder;

import java.lang.ref.WeakReference;
import java.util.List;

public abstract class MaxControlsVideoPlayerGlue<T extends PlayerAdapter>
        extends PlaybackTransportControlGlue<T> implements TopEdgeFocusListener, PlayerView {
    private Video mVideo;
    private LiveStateProvider mLiveStateProvider;
    private WeakReference<PlaybackTransportRowPresenter.ViewHolder> mTransportViewHolder;

    /**
     * Constructor for the glue.
     *
     * @param context context
     * @param impl    Implementation to underlying media player.
     */
    public MaxControlsVideoPlayerGlue(Context context, T impl) {
        super(context, impl);
    }

    @Override
    protected PlaybackRowPresenter onCreateRowPresenter() {
        Presenter detailsPresenter = new Presenter() {
            @Override
            public Presenter.ViewHolder onCreateViewHolder(ViewGroup parent) {
                return new Presenter.ViewHolder(LayoutInflater.from(parent.getContext())
                        .inflate(R.layout.now_playing, parent, false));
            }

            @Override
            public void onBindViewHolder(Presenter.ViewHolder holder, Object item) {
                PlaybackBaseControlGlue<?> glue = (PlaybackBaseControlGlue<?>) item;
                TextView title = holder.view.findViewById(R.id.playing_title);
                TextView channel = holder.view.findViewById(R.id.playing_channel);
                title.setText(glue.getTitle());
                channel.setText(glue.getSubtitle());
                channel.setVisibility(channel.length() == 0 ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onUnbindViewHolder(Presenter.ViewHolder holder) {}
        };

        PlaybackTransportRowPresenter rowPresenter = new PlaybackTransportRowPresenter() {
            @Override
            protected void onBindRowViewHolder(RowPresenter.ViewHolder vh, Object item) {
                super.onBindRowViewHolder(vh, item);
                vh.setOnKeyListener(MaxControlsVideoPlayerGlue.this);

                ViewHolder viewHolder = (ViewHolder) vh;
                mTransportViewHolder = new WeakReference<>(viewHolder);

                viewHolder.setTopEdgeFocusListener(MaxControlsVideoPlayerGlue.this);
            }
            @Override
            protected void onUnbindRowViewHolder(RowPresenter.ViewHolder vh) {
                super.onUnbindRowViewHolder(vh);
                vh.setOnKeyListener(null);
            }
        };
        rowPresenter.setDescriptionPresenter(detailsPresenter);
        return rowPresenter;
    }

    @Override
    public void setVideo(Video video) {
        mVideo = video;
    }

    @Override
    public void play() {
        super.play();

        if (getTransportViewHolder() != null) {
            getTransportViewHolder().setPlay(true);
        }
    }

    @Override
    public void pause() {
        super.pause();

        if (getTransportViewHolder() != null) {
            getTransportViewHolder().setPlay(false);
        }
    }

    @Override
    protected void onUpdateControlsVisibility() {
        super.onUpdateControlsVisibility();

        if (isControlsVisible()) {
            updateLiveEndingTime();
        }
    }

    @Override
    protected void onUpdateProgress() {
        super.onUpdateProgress();

        if (isControlsVisible()) {
            updateLiveEndingTime();
        }
    }

    public void setSeekPreviewTitle(String title) {
        if (getTransportViewHolder() != null) { // the chapter title when show seeking ui
            getTransportViewHolder().setSeekPreviewTitle(title);
        }
    }

    public void setSeekBarSegments(List<SeekBarSegment> segments) {
        if (getTransportViewHolder() != null) {
            getTransportViewHolder().setSeekBarSegments(segments);
        }
    }

    public void setLiveStateProvider(LiveStateProvider provider) {
        mLiveStateProvider = provider;
    }

    @Override
    public boolean isSeekBlocked() {
        return mLiveStateProvider != null && mLiveStateProvider.isSeekBlocked();
    }

    /**
     * Show only the window that YouTube lets to watch, not the absolute stream time.
     * Blocked bar (no rewind) shows the live edge as is.
     */
    @Override
    protected long getTimelineOffsetMs() {
        return mLiveStateProvider != null && !isSeekBlocked() ? mLiveStateProvider.getLiveStartMs() : 0;
    }

    private void updateLiveEndingTime() {
        // The blocked bar has its own duration (see pinProgressToEnd)
        if (mVideo == null || isSeekBlocked()) {
            return;
        }

        long providedDurationMs = mLiveStateProvider != null ? mLiveStateProvider.getLiveDurationMs() : -1;
        boolean hasProvidedDuration = providedDurationMs > 0;
        long liveDurationMs = hasProvidedDuration
                ? Math.max(providedDurationMs - getTimelineOffsetMs(), getCurrentPosition()) : mVideo.getLiveDurationMs();

        if (liveDurationMs <= 0) {
            return;
        }

        PlaybackControlsRow controlsRow = getControlsRow();
        PlayerAdapter playerAdapter = getPlayerAdapter();

        if (controlsRow == null || playerAdapter == null) {
            return;
        }

        // Apply duration on videos with uncommon length.
        if (hasProvidedDuration || playerAdapter.getDuration() > Video.MAX_LIVE_DURATION_MS) {
            controlsRow.setDuration(
                    playerAdapter.isPrepared() ? liveDurationMs : -1);
        }
    }

    private ViewHolder getTransportViewHolder() {
        return mTransportViewHolder != null ? mTransportViewHolder.get() : null;
    }

    public abstract void onTopEdgeFocused();
}
