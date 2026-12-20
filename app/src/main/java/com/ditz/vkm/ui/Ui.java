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

    public static GradientDrawable pill(Context c, int strokeColor, int fillColor) {
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(c, 20));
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
        v.setRadius(dp(c, 18));
        v.setCardBackgroundColor(color(c, R.attr.vkm_surface));
        v.setStrokeColor(color(c, R.attr.vkm_outline));
        v.setStrokeWidth(Math.max(1, dp(c, 1)));
        v.setCardElevation(0f);
        return v;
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
