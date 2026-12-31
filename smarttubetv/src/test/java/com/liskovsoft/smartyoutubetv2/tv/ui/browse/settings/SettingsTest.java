package com.liskovsoft.smartyoutubetv2.tv.ui.browse.settings;

import android.app.Application;
import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.preference.ListPreference;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionCategory;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.misc.AppDataSourceManager;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.AppPreferenceManager;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.preference.LeanbackListPreferenceDialogFragment.ViewHolder;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 29, qualifiers = "zh-rTW-w960dp-h540dp-land-television-xhdpi", application = Application.class)
public class SettingsTest {
    private final Context context = new ContextThemeWrapper(RuntimeEnvironment.getApplication(),
            R.style.App_Theme_DarkGrey_Preferences);

    @Test public void homeIsOneCenteredColumnWithAllCategories() {
        FrameLayout host = new FrameLayout(context);
        LayoutInflater inflater = LayoutInflater.from(context);
        View page = inflater.inflate(R.layout.settings_home, host, false);
        LinearLayout list = page.findViewById(R.id.settings_list);
        List<SettingsItem> items = AppDataSourceManager.instance().getSettingItems(context);
        Set<Integer> icons = new HashSet<>();
        assertEquals(13, items.size());
        assertEquals(LinearLayout.VERTICAL, list.getOrientation());
        for (SettingsItem item : items) {
            assertTrue(icons.add(item.imageResId));
            assertNotNull(context.getDrawable(item.imageResId));
            assertNotNull(item.onClick);
        }
        page.measure(View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY));
        page.layout(0, 0, 1920, 1080);
        View panel = ((FrameLayout) page).getChildAt(0);
        assertEquals(990, panel.getWidth());
        assertEquals(960, panel.getLeft() + panel.getWidth() / 2);
        assertTrue(panel.getHeight() < 1080);
    }

    @Test public void selectionUpdatesTheValueOnTheParentRow() {
        OptionCategory speed = OptionCategory.radioList("播放速度", Arrays.asList(
                UiOptionItem.from("正常", item -> {}, true), UiOptionItem.from("1.5×")));
        ListPreference row = (ListPreference) new AppPreferenceManager(context).createPreference(speed);
        assertEquals("正常", row.getSummary().toString());
        row.setValueIndex(1);
        assertEquals("1.5×", row.getSummary().toString());
        assertEquals(R.layout.settings_next, row.getWidgetLayoutResource());
    }

    @Test public void recycledOptionsDoNotKeepAnotherRowsDescription() {
        View row = LayoutInflater.from(context).inflate(R.layout.settings_option, new FrameLayout(context), false);
        ViewHolder holder = new ViewHolder(row, v -> {});
        TextView summary = row.findViewById(android.R.id.summary);
        holder.setLabel("字幕\n跟隨系統");
        assertEquals("跟隨系統", summary.getText().toString());
        assertEquals(View.VISIBLE, summary.getVisibility());
        holder.setLabel("自動");
        assertEquals(View.GONE, summary.getVisibility());
        assertFalse(row.findViewById(R.id.button).isFocusable());
    }
}
