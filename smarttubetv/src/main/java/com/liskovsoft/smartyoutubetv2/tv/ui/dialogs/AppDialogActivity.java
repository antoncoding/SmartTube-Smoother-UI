package com.liskovsoft.smartyoutubetv2.tv.ui.dialogs;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.fragment.app.Fragment;

import com.liskovsoft.sharedutils.helpers.KeyHelpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.base.BasePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.common.app.views.ViewManager;
import com.liskovsoft.smartyoutubetv2.common.misc.GlobalKeyTranslator;
import com.liskovsoft.smartyoutubetv2.common.misc.PlayerKeyTranslator;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.common.misc.MotherActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.PlaybackActivity;

public class AppDialogActivity extends MotherActivity {
    private static final String TAG = AppDialogActivity.class.getSimpleName();
    private AppDialogFragment mFragment;
    private GlobalKeyTranslator mGlobalKeyTranslator;
    private View player;
    private boolean settings;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        BasePresenter<?> parent = ViewManager.instance(this).getTopPresenter();
        settings = parent instanceof BrowsePresenter && ((BrowsePresenter) parent).isSettingsSection();
        setContentView(R.layout.fragment_app_settings);
        if (settings) {
            View panel = findViewById(R.id.settings_preference_fragment_container);
            int margin = getResources().getDimensionPixelSize(R.dimen.settings_margin);
            int padding = getResources().getDimensionPixelSize(R.dimen.settings_inset);
            FrameLayout.LayoutParams bounds = new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER);
            bounds.setMargins(margin, margin, margin, margin);
            panel.setLayoutParams(bounds);
            panel.setPadding(padding, padding, padding, padding);
        }
        // Can't use getSupportFragmentManager because AppDialogFragment isn't subclass of androidx fragment
        mFragment = (AppDialogFragment) getFragmentManager().findFragmentById(R.id.app_settings_fragment);

        mGlobalKeyTranslator = new PlayerKeyTranslator(this);
        mGlobalKeyTranslator.apply();
    }

    @Override
    protected void onStart() {
        super.onStart();
        View panel = findViewById(R.id.settings_preference_fragment_container);
        if (!settings && panel != null) panel.post(() -> placePanel(panel));
    }

    private void placePanel(View panel) {
        if (!panel.isAttachedToWindow() || isFinishing() || mFragment.isOverlay()) return;
        PlaybackView playback = PlaybackPresenter.instance(this).getView();
        View video = playback instanceof Fragment ? ((Fragment) playback).getView() : null;
        if (video == null || !video.isShown() || video.getWidth() == 0 || playback.isInPIPMode()
                || ViewManager.instance(this).getTopView() != PlaybackView.class) {
            getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x99111114));
            return;
        }

        if (PlayerTweaksData.instance(this).isDontResizeVideoToFitDialogEnabled()) return;
        playback.showControls(false);
        // Measure the actual panel once. The video and both caption layers share this transform.
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) panel.getLayoutParams();
        boolean left = (Gravity.getAbsoluteGravity(lp.gravity, panel.getLayoutDirection())
                & Gravity.HORIZONTAL_GRAVITY_MASK) == Gravity.LEFT;
        int gap = lp.leftMargin;
        float offset = (panel.getWidth() + gap) / 2f;
        float scale = 1f - (panel.getWidth() + 3f * gap) / video.getWidth();
        if (scale < .35f) return;
        player = video;
        player.animate().translationX(left ? offset : -offset).scaleX(scale).scaleY(scale).setDuration(200);
    }

    @Override
    protected void onStop() {
        if (player != null) {
            player.animate().translationX(0).scaleX(1).scaleY(1).setDuration(180);
            player = null;
        }
        super.onStop();
    }

    @Override
    protected void initTheme() {
        int settingsThemeResId = MainUIData.instance(this).getColorScheme().settingsThemeResId;
        if (settingsThemeResId > 0) {
            setTheme(settingsThemeResId);
        }
    }

    boolean isSettings() {
        return settings;
    }

    public void showParentTitle(View root, CharSequence title) {
        if (!settings) return;
        TextView parent = root.findViewById(R.id.settings_parent);
        parent.setText(title == null ? getString(R.string.header_settings) : title);
        parent.setVisibility(View.VISIBLE);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (settings && KeyHelpers.isLeftRightKey(event.getKeyCode())) {
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                if (event.getKeyCode() == KeyEvent.KEYCODE_DPAD_LEFT) {
                    mFragment.goBack();
                } else {
                    View row = getCurrentFocus();
                    if (row != null && row.findViewById(R.id.settings_next) != null) row.performClick();
                }
            }
            return true;
        }
        KeyEvent newEvent = mGlobalKeyTranslator.translate(event);
        return handleNavigation(newEvent) || super.dispatchKeyEvent(newEvent);
    }
    
    private boolean handleNavigation(KeyEvent event) {
        if (event == null) {
            return false;
        }

        // Toggle dialog
        if (!mFragment.isOverlay() && (KeyHelpers.isLeftRightKey(event.getKeyCode()) || KeyHelpers.isMenuKey(event.getKeyCode()))) {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                finish();
            }
            return true;
        }

        // Notification dialog type. Imitate notification behavior.
        if (mFragment.isOverlay() && (KeyHelpers.isNavigationKey(event.getKeyCode()) || KeyHelpers.isMenuKey(event.getKeyCode()))) {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                finish();
            }
            PlaybackView view = PlaybackPresenter.instance(this).getView();
            if (view instanceof Fragment) {
                Activity activity = ((Fragment) view).getActivity();
                if (activity != null) {
                    activity.dispatchKeyEvent(event);
                }
            }
            return true;
        }

        return false;
    }

    @Override
    public void finish() {
        // NOTE: Fragment's onDestroy/onDestroyView are not reliable way to catch dialog finish
        Log.d(TAG, "Dialog finish");
        if (mFragment != null) { // fragment isn't created yet (expandable = true)
            // Fix touchscreen/mouse DPAD emulation on API 28+
            // The bug on API 28+ when using touchscreen/mouse to traverse nested dialog categories.
            // In this case the back gesture closes dialog instead of return to the previous category.
            // Cause: touchscreen/mouse input flips the view hierarchy into touch mode, which back-handling
            // treats differently than real D-pad input.
            if (isBackPressed() && mFragment.canGoBack()) {
                mFragment.goBack();
                // No additional event like onResume is fired, so we should reset the state explicitly
                resetBackState();
                return;
            }

            mFragment.onFinish();
        }

        // Destroy dialog when BACK is pressed. NoHistory isn't reliable if combined with singleInstance
        finishReally();
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();

        // Respect PIP mode
        if (ViewManager.instance(this).getTopView() == PlaybackView.class && PlaybackPresenter.instance(this).getContext() instanceof PlaybackActivity) {
            ((PlaybackActivity) PlaybackPresenter.instance(this).getContext()).onUserLeaveHint();
        }

        finish();
    }
}
