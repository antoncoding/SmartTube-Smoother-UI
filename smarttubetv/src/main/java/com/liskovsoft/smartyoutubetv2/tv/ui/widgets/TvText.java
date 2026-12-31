package com.liskovsoft.smartyoutubetv2.tv.ui.widgets;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Typeface;
import android.graphics.fonts.Font;
import android.graphics.fonts.FontFamily;
import android.os.Build;
import android.util.AttributeSet;
import android.widget.TextView;
import androidx.core.content.res.ResourcesCompat;
import com.liskovsoft.smartyoutubetv2.tv.R;
import java.io.IOException;
import java.util.Locale;

/** Jellywood UI fonts. Never applied to the subtitle tracks themselves. */
public class TvText extends TextView {
    private static Typeface latin, traditional;

    public TvText(Context context, AttributeSet attrs) {
        super(context, attrs);
        apply(this);
    }

    @androidx.annotation.RequiresApi(29)
    private static FontFamily family(Resources res, int resource) throws IOException {
        Font base = new Font.Builder(res, resource).setFontVariationSettings("'wght' 500").setWeight(500).build();
        Font heavy = new Font.Builder(base.getBuffer().duplicate()).setFontVariationSettings("'wght' 600")
                .setWeight(600).build();
        return new FontFamily.Builder(base).addFont(heavy).build();
    }

    public static void apply(TextView view) {
        Resources res = view.getResources();
        Locale locale = res.getConfiguration().locale;
        boolean useTc = !"ja".equals(locale.getLanguage()) && !"ko".equals(locale.getLanguage())
                && (!"zh".equals(locale.getLanguage()) || "Hant".equals(locale.getScript())
                || "TW".equals(locale.getCountry()) || "HK".equals(locale.getCountry()) || "MO".equals(locale.getCountry()));
        if (latin == null) latin = ResourcesCompat.getFont(view.getContext(), R.font.inter_tv);
        if (useTc && traditional == null && Build.VERSION.SDK_INT >= 29) {
            try {
                traditional = new Typeface.CustomFallbackBuilder(family(res, R.font.inter_tv))
                        .addCustomFallback(family(res, R.font.noto_sans_tc)).setSystemFallback("sans-serif").build();
            } catch (IOException | RuntimeException unsupported) {
                traditional = latin;
            }
        }
        Typeface face = useTc && traditional != null ? traditional : latin;
        boolean bold = view.getTypeface() != null && view.getTypeface().isBold();
        view.setTypeface(Build.VERSION.SDK_INT >= 28 ? Typeface.create(face, bold ? 600 : 500, false)
                : Typeface.create(face, bold ? Typeface.BOLD : Typeface.NORMAL));
    }
}
