package com.ditz.vkm.ui;

import android.content.Context;
import android.graphics.Color;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.ditz.vkm.R;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;

/** One consistent setting row: title, status chip, description, value and control. */
public class RowView extends LinearLayout {
    public interface TextCallback {
        void onValue(String value);
    }

    private final TextView titleView;
    private final TextView descView;
    private final TextView valueView;
    private final TextView statusView;
    private final FrameLayout controlHost;
    private MaterialSwitch sw;
    private AutoCompleteTextView dropdown;
    private Slider slider;
    private MaterialButton button;
    private LinearLayout buttonRow;
    private String[] sliderValues = new String[0];
    private boolean silent;
    private boolean trackingSlider;

    public RowView(Context c, String title, String desc) {
        super(c);
        setOrientation(VERTICAL);
        setPadding(0, Ui.dp(c, 14), 0, Ui.dp(c, 14));

        LinearLayout head = new LinearLayout(c);
        head.setOrientation(HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        titleView = Ui.medium(c, title, 15f, R.attr.vkm_text);
        head.addView(titleView, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        statusView = Ui.text(c, "", 10f, R.attr.vkm_text2);
        statusView.setPadding(Ui.dp(c, 8), Ui.dp(c, 3), Ui.dp(c, 8), Ui.dp(c, 3));
        statusView.setLetterSpacing(0.03f);
        statusView.setVisibility(GONE);
        head.addView(statusView);
        addView(head);

        descView = Ui.text(c, desc == null ? "" : desc, 12.5f, R.attr.vkm_text2);
        descView.setVisibility(desc == null || desc.isEmpty() ? GONE : VISIBLE);
        LayoutParams dlp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = Ui.dp(c, 4);
        addView(descView, dlp);

        valueView = Ui.medium(c, "—", 18f, R.attr.vkm_text);
        valueView.setFontFeatureSettings("tnum");
        valueView.setTextIsSelectable(true);
        LayoutParams vlp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.topMargin = Ui.dp(c, 6);
        addView(valueView, vlp);

        controlHost = new FrameLayout(c);
        controlHost.setVisibility(GONE);
        LayoutParams clp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(c, 8);
        addView(controlHost, clp);
    }

    public void setValue(String v) {
        valueView.setVisibility(v != null && v.isEmpty() ? GONE : VISIBLE);
        String text = v == null || v.trim().isEmpty() ? "—" : v;
        Ui.updateText(valueView, text);
    }

    public void setStatus(String label, int colorAttr) {
        int color = Ui.color(getContext(), colorAttr);
        statusView.setText(label == null ? "" : label);
        if (label == null || label.isEmpty()) {
            statusView.setVisibility(GONE);
            return;
        }
        statusView.setVisibility(VISIBLE);
        statusView.setTextColor(color);
        statusView.setBackground(Ui.pill(getContext(),
                androidx.core.graphics.ColorUtils.setAlphaComponent(color, 60),
                androidx.core.graphics.ColorUtils.setAlphaComponent(color, 16)));
    }

    private void addControl(View v) {
        controlHost.removeAllViews();
        controlHost.setVisibility(VISIBLE);
        controlHost.addView(v, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    public void attachSwitch(TextCallback cb) {
        sw = new MaterialSwitch(getContext());
        sw.setContentDescription(titleView.getText());
        sw.setOnCheckedChangeListener((b, checked) -> {
            if (!silent) {
                cb.onValue(checked ? "1" : "0");
            }
        });
        addControl(sw);
    }

    public void setSwitch(boolean checked) {
        if (sw == null || sw.isPressed() || sw.isChecked() == checked) {
            return;
        }
        silent = true;
        sw.setChecked(checked);
        silent = false;
    }

    public void attachDropdown(String[] options, TextCallback cb) {
        dropdown = new MaterialAutoCompleteTextView(getContext());
        dropdown.setContentDescription(titleView.getText());
        dropdown.setMinHeight(Ui.dp(getContext(), 48));
        dropdown.setTextSize(15);
        dropdown.setTextColor(Ui.color(getContext(), R.attr.vkm_text));
        dropdown.setPadding(Ui.dp(getContext(), 14), Ui.dp(getContext(), 10),
                Ui.dp(getContext(), 14), Ui.dp(getContext(), 10));
        dropdown.setBackground(Ui.pill(getContext(), Ui.color(getContext(), R.attr.vkm_outline),
                Ui.color(getContext(), R.attr.vkm_surface2)));
        dropdown.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_expand_more, 0);
        dropdown.setAdapter(new ArrayAdapter<>(getContext(), android.R.layout.simple_list_item_1, options));
        dropdown.setThreshold(0);
        dropdown.setKeyListener(null);
        dropdown.setCursorVisible(false);
        dropdown.setOnClickListener(v -> dropdown.showDropDown());
        dropdown.setOnItemClickListener((parent, view, position, id) -> {
            if (silent) {
                return;
            }
            Object item = parent.getItemAtPosition(position);
            if (item != null) {
                cb.onValue(String.valueOf(item));
            }
        });
        addControl(dropdown);
    }

    public void setDropdown(String value) {
        if (dropdown == null || value == null || dropdown.isPopupShowing()
                || TextUtils.equals(dropdown.getText(), value)) {
            return;
        }
        silent = true;
        dropdown.setText(value, false);
        silent = false;
    }

    public void attachSlider(String[] labels, String[] values, TextCallback cb) {
        sliderValues = values;
        slider = new Slider(getContext());
        slider.setContentDescription(titleView.getText());
        slider.setValueFrom(0f);
        float max = Math.max(1, labels.length - 1);
        slider.setValueTo(max);
        slider.setStepSize(1f);
        slider.setValue(0f);
        slider.setTickVisible(labels.length > 1 && labels.length <= 12);
        slider.setLabelFormatter(v -> {
            int i = Math.round(v);
            return i >= 0 && i < labels.length ? labels[i] : "";
        });
        if (labels.length <= 1) {
            slider.setEnabled(false);
        }
        slider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override
            public void onStartTrackingTouch(Slider s) {
                trackingSlider = true;
            }

            @Override
            public void onStopTrackingTouch(Slider s) {
                trackingSlider = false;
                if (silent) {
                    return;
                }
                int i = Math.round(s.getValue());
                if (i >= 0 && i < sliderValues.length) {
                    cb.onValue(sliderValues[i]);
                }
            }
        });
        slider.addOnChangeListener((s, value, fromUser) -> {
            int index = Math.round(value);
            if (fromUser && !silent && !trackingSlider && index >= 0 && index < sliderValues.length) {
                cb.onValue(sliderValues[index]);
            }
        });
        addControl(slider);
    }

    public void setSliderIndex(int idx) {
        if (slider == null || sliderValues.length == 0 || trackingSlider) {
            return;
        }
        silent = true;
        slider.setValue(Math.max(0f, Math.min(sliderValues.length - 1, idx)));
        silent = false;
    }

    public void setControlsEnabled(boolean enabled) {
        if (sw != null) sw.setEnabled(enabled);
        if (dropdown != null) dropdown.setEnabled(enabled);
        if (slider != null) slider.setEnabled(enabled && sliderValues.length > 1);
    }

    public void setControlAvailability(String reason) {
        setControlsEnabled(reason == null);
        setStatus(reason == null ? "READY" : "READ-ONLY",
                reason == null ? R.attr.vkm_accent : R.attr.vkm_text2);
        if (reason != null) {
            descView.setText(descView.getText() + "\n" + reason);
            descView.setVisibility(VISIBLE);
        }
    }

    public void attachButton(String label, Runnable onClick, Runnable onLongClick) {
        button = new MaterialButton(getContext());
        button.setText(label);
        button.setAllCaps(false);
        button.setOnClickListener(v -> onClick.run());
        if (onLongClick != null) {
            button.setOnLongClickListener(v -> {
                onLongClick.run();
                return true;
            });
        }
        addControl(button);
    }

    public void setButtonEnabled(boolean enabled) {
        if (button != null) {
            button.setEnabled(enabled);
        }
    }

    public MaterialButton addActionButton(String label, Runnable onClick) {
        if (buttonRow == null) {
            buttonRow = new LinearLayout(getContext());
            buttonRow.setOrientation(HORIZONTAL);
            controlHost.removeAllViews();
            controlHost.setVisibility(VISIBLE);
            controlHost.addView(buttonRow, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        MaterialButton b = new MaterialButton(getContext());
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(v -> onClick.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = Ui.dp(getContext(), 8);
        buttonRow.addView(b, lp);
        return b;
    }

    public void setOnRowClick(Runnable r) {
        titleView.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_chevron_right, 0);
        setClickable(true);
        setFocusable(true);
        android.util.TypedValue tv = new android.util.TypedValue();
        if (getContext().getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true)
                && tv.resourceId != 0) {
            setBackgroundResource(tv.resourceId);
        }
        setOnClickListener(v -> r.run());
    }
}
