package com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks;

import android.app.Application;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=29, application=Application.class)
public class ControlBarMeasureTest {
    @Test public void measuringAStableRowDoesNotRequestAnotherChildLayout() {
        Context context = RuntimeEnvironment.getApplication();
        ControlBar bar = new ControlBar(context, null);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setChildMarginFromCenter(120);
        bar.addView(new View(context), new LinearLayout.LayoutParams(100, 48));
        int[] writes = {0};
        View second = new View(context) {
            @Override public void setLayoutParams(ViewGroup.LayoutParams params) {
                super.setLayoutParams(params);
                writes[0]++;
            }
        };
        bar.addView(second, new LinearLayout.LayoutParams(100, 48));
        int max = View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.AT_MOST);
        bar.measure(max, max);
        assertEquals(20, ((LinearLayout.LayoutParams)second.getLayoutParams()).getMarginStart());
        int before = writes[0];
        bar.forceLayout();
        bar.measure(max, max);
        assertEquals(before, writes[0]);
        bar.setChildMarginFromCenter(132);
        bar.forceLayout();
        bar.measure(max, max);
        assertEquals(32, ((LinearLayout.LayoutParams)second.getLayoutParams()).getMarginStart());
    }
}
