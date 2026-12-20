package com.ditz.vkm.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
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

    public RowView(Context c, String title, String desc) {
        super(c);
        setOrientation(VERTICAL);
        setPadding(0, Ui.dp(c, 11), 0, Ui.dp(c, 11));

        LinearLayout head = new LinearLayout(c);
        head.setOrientation(HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        titleView = Ui.medium(c, title, 15.5f, R.attr.vkm_text);
        head.addView(titleView, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        statusView = Ui.text(c, "", 10f, R.attr.vkm_text2);
        statusView.setPadding(Ui.dp(c, 8), Ui.dp(c, 3), Ui.dp(c, 8), Ui.dp(c, 3));
        statusView.setLetterSpacing(0.08f);
        statusView.setVisibility(GONE);
        head.addView(statusView);
        addView(head);

        descView = Ui.text(c, desc == null ? "" : desc, 12.5f, R.attr.vkm_text2);
        descView.setVisibility(desc == null || desc.isEmpty() ? GONE : VISIBLE);
        LayoutParams dlp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = Ui.dp(c, 4);
        addView(descView, dlp);

        valueView = Ui.text(c, "—", 13.5f, R.attr.vkm_accent);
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
        valueView.setText(v == null || v.trim().isEmpty() ? "—" : v);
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
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(Ui.dp(getContext(), 20));
        bg.setColor(Color.TRANSPARENT);
        bg.setStroke(Math.max(1, Ui.dp(getContext(), 1)), color);
        statusView.setBackground(bg);
    }

    private void addControl(View v) {
        controlHost.removeAllViews();
        controlHost.setVisibility(VISIBLE);
        controlHost.addView(v, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    public void attachSwitch(TextCallback cb) {
        sw = new MaterialSwitch(getContext());
        sw.setOnCheckedChangeListener((b, checked) -> {
            if (!silent) {
                cb.onValue(checked ? "1" : "0");
            }
        });
        addControl(sw);
    }

    public void setSwitch(boolean checked) {
        if (sw == null) {
            return;
        }
        silent = true;
        sw.setChecked(checked);
        silent = false;
    }

    public void attachDropdown(String[] options, TextCallback cb) {
        dropdown = new AutoCompleteTextView(getContext());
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
        if (dropdown == null || value == null) {
            return;
        }
        silent = true;
        dropdown.setText(value, false);
        dropdown.setSelection(dropdown.getText().length());
        silent = false;
    }

    public void attachSlider(String[] labels, String[] values, TextCallback cb) {
        sliderValues = values;
        slider = new Slider(getContext());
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
            }

            @Override
            public void onStopTrackingTouch(Slider s) {
                if (silent) {
                    return;
                }
                int i = Math.round(s.getValue());
                if (i >= 0 && i < sliderValues.length) {
                    cb.onValue(sliderValues[i]);
                }
            }
        });
        addControl(slider);
    }

    public void setSliderIndex(int idx) {
        if (slider == null || sliderValues.length == 0) {
            return;
        }
        silent = true;
        slider.setValue(Math.max(0f, Math.min(sliderValues.length - 1, idx)));
        silent = false;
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
