package com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions;

import android.content.Context;
import androidx.core.content.ContextCompat;
import androidx.leanback.widget.Action;
import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * Opens playback quality settings.
 */
public class HighQualityAction extends Action {
    public HighQualityAction(Context context) {
        super(R.id.lb_control_high_quality);
        setIcon(ContextCompat.getDrawable(context, R.drawable.transport_quality));
        setLabel1(context.getString(
                R.string.playback_settings));
    }
}
