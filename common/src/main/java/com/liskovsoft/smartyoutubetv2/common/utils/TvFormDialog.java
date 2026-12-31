package com.liskovsoft.smartyoutubetv2.common.utils;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.TextView;
import com.liskovsoft.smartyoutubetv2.common.R;

/** A TV form with a scrollable body and a fixed, remote-focusable action row. */
public final class TvFormDialog extends Dialog {
    public TvFormDialog(Context context, CharSequence title, int layout) {
        super(context);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.tv_form_dialog);
        getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        getWindow().setDimAmount(.64f);
        ((TextView) findViewById(R.id.form_title)).setText(title);
        getLayoutInflater().inflate(layout, (ViewGroup) findViewById(R.id.form_content));
        findViewById(android.R.id.button2).setOnClickListener(v -> dismiss());
    }

    @Override
    protected void onStart() {
        super.onStart();
        int width = getContext().getResources().getDisplayMetrics().widthPixels;
        int height = getContext().getResources().getDisplayMetrics().heightPixels;
        View body = findViewById(R.id.form_panel);
        int panelWidth = Math.min((int) (width * .9f), (int) (424 * getContext().getResources().getDisplayMetrics().density));
        body.measure(View.MeasureSpec.makeMeasureSpec(panelWidth, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec((int) (height * .84f), View.MeasureSpec.AT_MOST));
        getWindow().setLayout(panelWidth, body.getMeasuredHeight());
    }
}
