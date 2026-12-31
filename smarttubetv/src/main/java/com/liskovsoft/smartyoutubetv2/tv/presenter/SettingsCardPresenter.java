package com.liskovsoft.smartyoutubetv2.tv.presenter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.core.content.ContextCompat;
import androidx.leanback.widget.Presenter;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsItem;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

public class SettingsCardPresenter extends Presenter {
    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent) {
        View row = LayoutInflater.from(parent.getContext()).inflate(R.layout.settings_card, parent, false);
        TextView title = row.findViewById(R.id.settings_title);
        ViewUtil.setTextScrollSpeed(title, MainUIData.instance(parent.getContext()).getCardTextScrollSpeed());
        row.setOnFocusChangeListener((view, focused) -> {
            title.setTextColor(ContextCompat.getColor(view.getContext(), focused ? R.color.tv_ink : R.color.tv_white));
            if (focused) ViewUtil.enableMarquee(title);
            else ViewUtil.disableMarquee(title);
        });
        return new ViewHolder(row);
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, Object item) {
        SettingsItem setting = (SettingsItem) item;
        ((TextView) holder.view.findViewById(R.id.settings_title)).setText(setting.title);
        ImageView icon = holder.view.findViewById(R.id.settings_image);
        icon.setImageResource(setting.imageResId > 0 ? setting.imageResId : 0);
    }

    @Override
    public void onUnbindViewHolder(ViewHolder holder) {}
}
