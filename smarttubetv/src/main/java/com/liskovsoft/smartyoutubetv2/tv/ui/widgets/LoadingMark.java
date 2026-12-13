package com.liskovsoft.smartyoutubetv2.tv.ui.widgets;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;
import androidx.core.content.ContextCompat;
import com.liskovsoft.smartyoutubetv2.tv.R;

/** A compact indeterminate indicator. It redraws only while the loader is visible. */
public final class LoadingMark extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Drawable mark;
    private final float unit;
    public LoadingMark(Context context) { this(context, null); }
    public LoadingMark(Context context, AttributeSet attrs) {
        super(context, attrs);
        unit = getResources().getDisplayMetrics().density;
        mark = ContextCompat.getDrawable(context, R.mipmap.app_logo);
        setContentDescription(context.getString(R.string.caption_player_loading));
        setFocusable(false);
    }
    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(resolveSize(Math.round(72 * unit),widthSpec),resolveSize(Math.round(60 * unit),heightSpec));
    }
    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.save();
        canvas.translate(getWidth() / 2f, getHeight() / 2f);
        canvas.scale(unit,unit);
        paint.setColor(0xdc14242d);
        canvas.drawRoundRect(-36,-30,36,30,15,15,paint);
        if (mark != null) { mark.setBounds(-19,-24,19,14); mark.draw(canvas); }
        paint.setColor(0xff41575b);
        canvas.drawRoundRect(-20,18,20,20.5f,1.25f,1.25f,paint);
        boolean animate = Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled();
        float phase = animate ? (float)(0.5-0.5*Math.cos((SystemClock.uptimeMillis()%1600L)*Math.PI/800.0)) : 0.5f;
        float x = -20+26*phase;
        paint.setColor(0xff71e7c5);
        canvas.drawRoundRect(x,18,x+14,20.5f,1.25f,1.25f,paint);
        canvas.restore();
        if (animate && isShown() && getWindowVisibility()==VISIBLE) postInvalidateDelayed(50);
    }
}
