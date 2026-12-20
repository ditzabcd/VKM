package com.ditz.vkm.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.ditz.vkm.R;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;

/** Programmatic Material 3 building blocks so screens stay small and consistent. */
public final class Ui {

    private Ui() {
    }

    public static int dp(Context context, float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                context.getResources().getDisplayMetrics()));
    }

    public static LinearLayout column(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return layout;
    }

    public static TextView text(Context context, String value, float sizeSp,
                                @Nullable Integer color, boolean monospace) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTextColor(color == null ? context.getColor(R.color.text_primary) : color);
        if (monospace) {
            view.setTypeface(Typeface.MONOSPACE);
        }
        view.setLineSpacing(dp(context, 2), 1f);
        return view;
    }

    public static void section(LinearLayout parent, String label) {
        Context context = parent.getContext();
        TextView view = text(context, label.toUpperCase(java.util.Locale.ROOT), 11f,
                context.getColor(R.color.text_tertiary), false);
        view.setLetterSpacing(0.12f);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(context, parent.getChildCount() == 0 ? 4 : 20);
        params.bottomMargin = dp(context, 8);
        params.leftMargin = dp(context, 4);
        parent.addView(view, params);
    }

    public static final class Card {
        public final MaterialCardView root;
        public final LinearLayout body;

        Card(MaterialCardView root, LinearLayout body) {
            this.root = root;
            this.body = body;
        }

        public TextView row(String label, String value) {
            return row(label, value, null);
        }

        public TextView row(String label, String value, @Nullable Runnable onClick) {
            Context context = root.getContext();
            LinearLayout line = new LinearLayout(context);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setPadding(0, dp(context, 7), 0, dp(context, 7));

            TextView name = text(context, label, 14f,
                    context.getColor(R.color.text_secondary), false);
            name.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView val = text(context, value, 14f,
                    context.getColor(R.color.text_primary), false);
            val.setGravity(Gravity.END);
            val.setSingleLine(true);
            val.setEllipsize(TextUtils.TruncateAt.END);
            val.setMaxWidth(dp(context, 200));
            LinearLayout.LayoutParams valueParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            valueParams.leftMargin = dp(context, 12);
            val.setLayoutParams(valueParams);

            line.addView(name);
            line.addView(val);
            if (onClick != null) {
                TextView chevron = text(context, "\u203a", 16f,
                        context.getColor(R.color.text_tertiary), false);
                LinearLayout.LayoutParams chevronParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                chevronParams.leftMargin = dp(context, 6);
                chevron.setLayoutParams(chevronParams);
                line.addView(chevron);
                TypedValue selectable = new TypedValue();
                context.getTheme().resolveAttribute(android.R.attr.selectableItemBackground,
                        selectable, true);
                line.setBackgroundResource(selectable.resourceId);
                line.setClickable(true);
                line.setOnClickListener(v -> onClick.run());
            }
            body.addView(line);
            return val;
        }

        /** Label row plus an animated usage bar underneath. */
        public BarRow barRow(String label, int fillColor) {
            Context context = root.getContext();
            TextView value = row(label, "—");
            BarView bar = new BarView(context, fillColor);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 5));
            params.topMargin = dp(context, 2);
            params.bottomMargin = dp(context, 8);
            body.addView(bar, params);
            return new BarRow(value, bar);
        }

        public void note(String message) {
            Context context = root.getContext();
            TextView view = text(context, message, 12f,
                    context.getColor(R.color.text_secondary), false);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.topMargin = dp(context, 6);
            body.addView(view, params);
        }

        public void divider() {
            Context context = root.getContext();
            View view = new View(context);
            view.setBackgroundColor(context.getColor(R.color.stroke));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(context, 0.5f)));
            params.topMargin = dp(context, 6);
            params.bottomMargin = dp(context, 2);
            body.addView(view, params);
        }
    }

    /** Handle for a value row with a bar underneath. */
    public static final class BarRow {
        public final TextView value;
        public final BarView bar;

        BarRow(TextView value, BarView bar) {
            this.value = value;
            this.bar = bar;
        }

        public void setPercent(double percent) {
            value.setText(com.ditz.vkm.util.Fmt.percent(percent));
            bar.setPercent(percent);
        }

        public void set(String text, double percent) {
            value.setText(text);
            bar.setPercent(percent);
        }
    }

    /** Thin rounded bar that eases to the new value instead of snapping. */
    public static final class BarView extends View {
        private final android.graphics.Paint trackPaint =
                new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint fillPaint =
                new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF rect = new android.graphics.RectF();
        private float fraction;
        private android.animation.ValueAnimator animator;

        BarView(Context context, int fillColor) {
            super(context);
            trackPaint.setColor(context.getColor(R.color.surface_high));
            fillPaint.setColor(fillColor);
        }

        public void setPercent(double percent) {
            float target = percent < 0 || Double.isNaN(percent)
                    ? 0f : (float) Math.min(100.0, percent) / 100f;
            if (animator != null) {
                animator.cancel();
            }
            animator = android.animation.ValueAnimator.ofFloat(fraction, target);
            animator.setDuration(260);
            animator.setInterpolator(new android.view.animation.DecelerateInterpolator());
            animator.addUpdateListener(animation -> {
                fraction = (float) animation.getAnimatedValue();
                invalidate();
            });
            animator.start();
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec),
                    dp(getContext(), 5));
        }

        @Override
        protected void onDraw(android.graphics.Canvas canvas) {
            float radius = getHeight() / 2f;
            rect.set(0f, 0f, getWidth(), getHeight());
            canvas.drawRoundRect(rect, radius, radius, trackPaint);
            if (fraction > 0f) {
                rect.set(0f, 0f, Math.max(getHeight(), getWidth() * fraction), getHeight());
                canvas.drawRoundRect(rect, radius, radius, fillPaint);
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            if (animator != null) {
                animator.cancel();
                animator = null;
            }
            super.onDetachedFromWindow();
        }
    }

    public static Card card(Context context, String title) {
        MaterialCardView card = new MaterialCardView(context);
        card.setCardBackgroundColor(context.getColor(R.color.surface));
        card.setRadius(dp(context, 20));
        card.setCardElevation(0);
        card.setStrokeColor(context.getColor(R.color.stroke));
        card.setStrokeWidth(Math.max(1, dp(context, 0.5f)));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(context, 12);
        card.setLayoutParams(cardParams);

        LinearLayout body = column(context);
        body.setPadding(dp(context, 16), dp(context, 14), dp(context, 16), dp(context, 14));
        card.addView(body);

        if (title != null && !title.isEmpty()) {
            TextView heading = text(context, title, 15f,
                    context.getColor(R.color.text_primary), false);
            heading.setTypeface(heading.getTypeface(), Typeface.BOLD);
            LinearLayout.LayoutParams headingParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            headingParams.bottomMargin = dp(context, 4);
            body.addView(heading, headingParams);
        }
        return new Card(card, body);
    }

    public static void addCard(LinearLayout parent, Card card) {
        parent.addView(card.root);
    }

    /** Keeps toolbars and content clear of status and navigation insets (Android 15+ edge to edge). */
    public static void applyInsets(View root) {
        final int baseLeft = root.getPaddingLeft();
        final int baseTop = root.getPaddingTop();
        final int baseRight = root.getPaddingRight();
        final int baseBottom = root.getPaddingBottom();
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(
                    androidx.core.view.WindowInsetsCompat.Type.systemBars());
            view.setPadding(baseLeft + bars.left, baseTop + bars.top,
                    baseRight + bars.right, baseBottom + bars.bottom);
            return insets;
        });
    }

    public static void confirm(Context context, String title, String message, Runnable onConfirm) {
        new MaterialAlertDialogBuilder(context)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.apply, (d, w) -> onConfirm.run())
                .show();
    }

    public static void info(Context context, String title, String message) {
        new MaterialAlertDialogBuilder(context)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(R.string.close, null)
                .show();
    }

    public static void choose(Context context, String title, List<String> labels,
                              int checkedIndex, ChoiceCallback callback) {
        String[] items = labels.toArray(new String[0]);
        new MaterialAlertDialogBuilder(context)
                .setTitle(title)
                .setSingleChoiceItems(items, checkedIndex, (dialog, which) -> {
                    dialog.dismiss();
                    callback.onChoice(which);
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    public interface ChoiceCallback {
        void onChoice(int index);
    }

    public interface ValueCallback {
        void onValue(String value);
    }

    /** Numeric input dialog clamped to the kernel reported range. */
    public static void inputNumber(Context context, String title, String current,
                                   long min, long max, ValueCallback callback) {
        android.widget.EditText edit = new android.widget.EditText(context);
        edit.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        edit.setText(current == null ? "" : current);
        edit.setSelectAllOnFocus(true);
        edit.setSingleLine(true);
        android.widget.FrameLayout wrapper = new android.widget.FrameLayout(context);
        int pad = dp(context, 20);
        wrapper.setPadding(pad, dp(context, 8), pad, 0);
        wrapper.addView(edit);

        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle(title)
                .setView(wrapper)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.apply, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(
                androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String raw = edit.getText().toString().trim();
            long parsed;
            try {
                parsed = Long.parseLong(raw);
            } catch (NumberFormatException e) {
                edit.setError("Enter a whole number");
                return;
            }
            if (parsed < min || parsed > max) {
                edit.setError("Allowed range " + min + "–" + max);
                return;
            }
            dialog.dismiss();
            callback.onValue(raw);
        }));
        dialog.show();
    }

    /** Monospace text dialog with a copy action. */
    public static void codeDialog(Context context, String title, String body) {
        TextView view = text(context, body, 12f, context.getColor(R.color.text_primary), true);
        int pad = dp(context, 20);
        view.setPadding(pad, dp(context, 8), pad, 0);
        view.setTextIsSelectable(true);
        new MaterialAlertDialogBuilder(context)
                .setTitle(title)
                .setView(view)
                .setNegativeButton(R.string.close, null)
                .setPositiveButton(R.string.copy, (d, w) -> copy(context, title, body))
                .show();
    }

    public static void copy(Context context, String label, String body) {
        android.content.ClipboardManager clipboard =
                (android.content.ClipboardManager) context.getSystemService(
                        Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText(label, body));
        }
    }
}
