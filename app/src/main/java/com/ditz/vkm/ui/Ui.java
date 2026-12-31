package com.ditz.vkm.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.View;
import android.widget.TextView;
import android.widget.LinearLayout;
import android.view.ViewGroup;

import com.ditz.vkm.R;
import com.google.android.material.card.MaterialCardView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Shared UI helpers for the Void Minimal Dark look. */
public final class Ui {
    public static final ExecutorService IO = Executors.newSingleThreadExecutor();
    public static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Ui() {
    }

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static int color(Context c, int attr) {
        TypedValue tv = new TypedValue();
        if (c.getTheme().resolveAttribute(attr, tv, true)
                && tv.type >= TypedValue.TYPE_FIRST_COLOR_INT
                && tv.type <= TypedValue.TYPE_LAST_COLOR_INT) {
            return tv.data;
        }
        return 0xFF9AA0A8;
    }

    public static TextView text(Context c, String value, float sp, int colorAttr) {
        TextView t = new TextView(c);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextColor(color(c, colorAttr));
        t.setIncludeFontPadding(false);
        return t;
    }

    public static TextView medium(Context c, String value, float sp, int colorAttr) {
        TextView t = text(c, value, sp, colorAttr);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    public static void updateText(TextView view, String value) {
        if (!android.text.TextUtils.equals(view.getText(), value)) view.setText(value);
    }

    public static GradientDrawable pill(Context c, int strokeColor, int fillColor) {
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(c, 11));
        bg.setStroke(dp(c, 1), strokeColor);
        if (fillColor != Color.TRANSPARENT) {
            bg.setColor(fillColor);
        } else {
            bg.setColor(Color.TRANSPARENT);
        }
        return bg;
    }

    public static MaterialCardView card(Context c) {
        MaterialCardView v = new MaterialCardView(c);
        v.setRadius(dp(c, 20));
        v.setCardBackgroundColor(color(c, R.attr.vkm_surface));
        v.setStrokeColor(color(c, R.attr.vkm_outline));
        v.setStrokeWidth(Math.max(1, dp(c, 1)));
        v.setCardElevation(0f);
        return v;
    }

    public static void header(LinearLayout parent, String title, String description) {
        Context c = parent.getContext();
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(c, 4), dp(c, 20), dp(c, 4), dp(c, 20));
        TextView heading = medium(c, title, 30, R.attr.vkm_text);
        androidx.core.view.ViewCompat.setAccessibilityHeading(heading, true);
        box.addView(heading);
        TextView subtitle = text(c, description, 14, R.attr.vkm_text2);
        subtitle.setPadding(0, dp(c, 8), 0, 0);
        subtitle.setLineSpacing(dp(c, 3), 1f);
        box.addView(subtitle);
        parent.addView(box, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    public static void margins(View v, int left, int top, int right, int bottom) {
        if (v.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams) {
            android.view.ViewGroup.MarginLayoutParams lp =
                    (android.view.ViewGroup.MarginLayoutParams) v.getLayoutParams();
            lp.setMargins(left, top, right, bottom);
            v.setLayoutParams(lp);
        }
    }
}
