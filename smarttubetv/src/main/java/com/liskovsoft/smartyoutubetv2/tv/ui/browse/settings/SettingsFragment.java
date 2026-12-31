package com.liskovsoft.smartyoutubetv2.tv.ui.browse.settings;

import android.content.Context;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.fragment.app.Fragment;
import androidx.leanback.app.BrowseSupportFragment;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsItem;
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData;
import com.liskovsoft.smartyoutubetv2.common.utils.SimpleEditDialog;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.interfaces.SettingsSection;

/** A short, single-column list. The browse shell still owns sidebar navigation. */
public final class SettingsFragment extends Fragment implements SettingsSection, BrowseSupportFragment.MainFragmentAdapterProvider {
    private final BrowseSupportFragment.MainFragmentAdapter<SettingsFragment> adapter =
            new BrowseSupportFragment.MainFragmentAdapter<SettingsFragment>(this) {
                @Override
                public void setExpand(boolean expanded) {
                    // BrowseRowsFrameLayout moves its full-width content by the sidebar width.
                    View page = getView();
                    if (page == null) return;
                    int inset = expanded ? 0 : getResources().getDimensionPixelSize(R.dimen.lb_browse_rows_margin_start);
                    page.setPaddingRelative(0, 0, inset, 0);
                }
            };
    private SettingsGroup group;

    @Override
    public BrowseSupportFragment.MainFragmentAdapter<SettingsFragment> getMainFragmentAdapter() {
        return adapter;
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle state) {
        return inflater.inflate(R.layout.settings_home, container, false);
    }

    @Override
    public void onViewCreated(View view, Bundle state) {
        if (getParentFragment() instanceof BrowseSupportFragment) {
            adapter.setExpand(!((BrowseSupportFragment) getParentFragment()).isShowingHeaders());
        }
        bind(view);
        View panel = view.findViewById(R.id.settings_panel);
        panel.setAlpha(0f);
        panel.setScaleX(.97f);
        panel.setScaleY(.97f);
        panel.animate().alpha(1).scaleX(1).scaleY(1).setDuration(190);
        if (adapter.getFragmentHost() != null) {
            adapter.getFragmentHost().notifyViewCreated(adapter);
            adapter.getFragmentHost().showTitleView(false);
            adapter.getFragmentHost().notifyDataReady(adapter);
        }
    }

    @Override
    public void update(SettingsGroup settings) {
        group = settings;
        if (getView() != null) bind(getView());
    }

    @Override
    public void clear() {
        update(null);
    }

    @Override
    public boolean isEmpty() {
        return group == null || group.isEmpty();
    }

    private void bind(View view) {
        LinearLayout list = view.findViewById(R.id.settings_list);
        list.removeAllViews();
        if (isEmpty()) return;

        LayoutInflater inflater = LayoutInflater.from(view.getContext());
        for (SettingsItem item : group.getItems()) {
            View row = inflater.inflate(R.layout.settings_link, list, false);
            ((ImageView) row.findViewById(android.R.id.icon)).setImageResource(item.imageResId);
            ((TextView) row.findViewById(android.R.id.title)).setText(item.title);
            row.setOnClickListener(v -> open(v.getContext(), item));
            row.setOnKeyListener((v, key, event) -> {
                if (key != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                    v.performClick();
                }
                return true;
            });
            list.addView(row);
        }
    }

    private void open(Context context, SettingsItem item) {
        String password = GeneralData.instance(context).getSettingsPassword();
        if (password == null) {
            item.onClick.run();
            return;
        }
        SimpleEditDialog.showPassword(context, context.getString(R.string.enter_settings_password),
                null, value -> {
                    if (!Utils.passwordMatch(password, value)) return false;
                    item.onClick.run();
                    return true;
                });
    }
}
