package com.liskovsoft.smartyoutubetv2.tv.ui.widgets;

import android.content.Context;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import com.liskovsoft.smartyoutubetv2.tv.R;

/** The same bounds for every settings page, even as the sidebar expands. */
public final class SettingsPanel extends FrameLayout {
    public SettingsPanel(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected boolean onRequestFocusInDescendants(int direction, Rect from) {
        // Start at the top instead of finding the row nearest the sidebar's Settings icon.
        ViewGroup list = findViewById(R.id.settings_list);
        if (list != null && list.getChildCount() > 0 && !hasFocus()) {
            return list.getChildAt(0).requestFocus();
        }
        return super.onRequestFocusInDescendants(direction, from);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        LayoutParams params = (LayoutParams) getLayoutParams();
        if (params.gravity == Gravity.CENTER) {
            int width = Math.min(getResources().getDimensionPixelSize(R.dimen.settings_panel_width),
                    Math.round(MeasureSpec.getSize(widthSpec) * .9f));
            int height = Math.round(MeasureSpec.getSize(heightSpec) * .86f);
            widthSpec = MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY);
            heightSpec = MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY);
        }
        super.onMeasure(widthSpec, heightSpec);
    }
}
