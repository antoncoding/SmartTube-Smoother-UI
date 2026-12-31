package com.liskovsoft.smartyoutubetv2.tv.ui.playback.other;

import android.app.Application;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.leanback.media.PlayerAdapter;
import androidx.leanback.widget.Action;
import androidx.leanback.widget.ObjectAdapter;
import androidx.leanback.widget.PlaybackControlsRow;
import androidx.leanback.widget.Presenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.GridFragmentHelper;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 29, qualifiers = "zh-rTW-w960dp-h540dp-land-television-xhdpi", application = Application.class)
public class WatchLayoutTest {
    private final Context context = new ContextThemeWrapper(RuntimeEnvironment.getApplication(),
            R.style.App_Theme_DarkGrey_Player);

    @Test public void condensedChannelPreservesNamesButDropsTileStatistics() {
        com.liskovsoft.smartyoutubetv2.common.app.models.data.Video item =
                com.liskovsoft.smartyoutubetv2.common.app.models.data.Video.from("sample");
        item.author = "TEDx Talks  4406萬  13 年前";
        assertEquals("TEDx Talks", item.getDisplayChannel());
        item.author = "94要賺錢 • 1.6萬 • 3小時前";
        assertEquals("94要賺錢", item.getDisplayChannel());
    }

    @Test public void defaultShelfFitsThreeCovers() {
        assertEquals(3, GridFragmentHelper.getMaxColsNum(context, R.dimen.card_width));
    }

    @Test public void accountIsOneTransparentTargetWithRoomForItsFocusRing() {
        FrameLayout header = new FrameLayout(context);
        LayoutInflater.from(context).inflate(R.layout.lb_title_view, header, true);
        ImageButton profile = header.findViewById(R.id.account_orb);
        assertTrue(profile.isFocusable());
        assertTrue(profile.isClickable());
        assertEquals(profile.getLayoutParams().width, profile.getLayoutParams().height);
        assertEquals(60, profile.getLayoutParams().width - profile.getPaddingLeft() - profile.getPaddingRight());
        assertEquals(R.id.title_orb, profile.getNextFocusLeftId());
        assertEquals(R.id.account_orb, header.findViewById(R.id.title_orb).getNextFocusRightId());
        assertEquals(Color.TRANSPARENT, ((ColorDrawable) profile.getBackground().getCurrent()).getColor());
        profile.getBackground().setState(new int[] {android.R.attr.state_enabled, android.R.attr.state_focused});
        assertFalse(profile.getBackground().getCurrent() instanceof ColorDrawable);
    }

    @Test public void selectingTheRowCannotRevealAnOverlayHiddenByLeanback() {
        androidx.leanback.widget.RowPresenter presenter =
                new com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks.PlaybackTransportRowPresenter();
        Presenter.ViewHolder holder = presenter.onCreateViewHolder(new FrameLayout(context));
        ViewGroup row = (ViewGroup) presenter.getRowViewHolder(holder).view;
        row.setAlpha(0f);
        presenter.setRowViewSelected(holder, true);
        assertEquals(0f, row.getAlpha(), 0f);
        row.setAlpha(1f);
        presenter.setRowViewSelected(holder, false);
        assertEquals(1f, row.getAlpha(), 0f);
        assertEquals(0f, row.findViewById(R.id.transport_row).getAlpha(), 0f);
        presenter.setRowViewSelected(holder, true);
        assertEquals(1f, row.findViewById(R.id.transport_row).getAlpha(), 0f);
    }

    @Test public void normalPlaybackHasOneRowAndNoTechnicalLabels() {
        VideoPlayerGlue glue = new VideoPlayerGlue(context, new PlayerAdapter() {
            @Override public void play() {}
            @Override public void pause() {}
        }, null);
        PlaybackControlsRow row = new PlaybackControlsRow(glue);
        glue.setControlsRow(row);
        glue.setTitle("海邊散步");
        glue.setSubtitle("旅途");
        glue.setQualityInfo("1080/60/VP9");
        ObjectAdapter primary = row.getPrimaryActionsAdapter();
        assertEquals(5, primary.size());
        assertEquals(R.id.action_translate_captions, ((Action) primary.get(1)).getId());
        assertEquals(R.id.lb_control_closed_captioning, ((Action) primary.get(2)).getId());
        assertEquals(0, row.getSecondaryActionsAdapter().size());

        Presenter renderer = glue.onCreateRowPresenter();
        Presenter.ViewHolder holder = renderer.onCreateViewHolder(new FrameLayout(context));
        renderer.onBindViewHolder(holder, row);
        assertEquals(View.GONE, holder.view.findViewById(R.id.extra_actions).getVisibility());
        assertEquals("海邊散步", ((TextView) holder.view.findViewById(R.id.playing_title)).getText().toString());
        assertEquals("旅途", ((TextView) holder.view.findViewById(R.id.playing_channel)).getText().toString());
        assertEquals("", ((TextView) holder.view.findViewById(R.id.primary_hint)).getText().toString());
        assertTrue(holder.view.findViewById(R.id.playback_progress).isFocusable());
        ViewGroup strip = holder.view.findViewById(R.id.control_bar);
        int max = View.MeasureSpec.makeMeasureSpec(1600, View.MeasureSpec.AT_MOST);
        strip.measure(max, max);
        View translation = strip.getChildAt(1);
        assertEquals(84, translation.getMeasuredWidth());
        assertEquals(76, translation.getMeasuredHeight());
        assertEquals(38, translation.findViewById(R.id.icon).getMeasuredWidth());
        assertEquals(5 * translation.getMeasuredWidth(), strip.getMeasuredWidth());
        renderer.onUnbindViewHolder(holder);
    }
}
