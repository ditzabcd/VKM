package com.ditz.vkm;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.util.TypedValue;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Shows the last uncaught exception instead of a silent force close. */
public final class CrashActivity extends Activity {

    public static final String EXTRA_TRACE = "trace";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String trace = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_TRACE);
        if (trace == null || trace.isEmpty()) {
            trace = "No crash information captured.";
        }
        int pad = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 16,
                getResources().getDisplayMetrics()));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF000000);
        root.setPadding(pad, pad, pad, pad);

        TextView body = new TextView(this);
        body.setText(trace);
        body.setTextSize(11f);
        body.setTextColor(0xFFF1F2F4);
        body.setTypeface(android.graphics.Typeface.MONOSPACE);
        body.setTextIsSelectable(true);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        Button copy = new Button(this);
        copy.setText("Copy");
        copy.setOnClickListener(v -> {
            android.content.ClipboardManager clipboard =
                    (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (clipboard != null) {
                clipboard.setPrimaryClip(
                        android.content.ClipData.newPlainText("VKM crash", body.getText()));
            }
        });
        root.addView(copy);

        setContentView(root);
        com.ditz.vkm.ui.Ui.applyInsets(root);
    }

    @Override
    public void onBackPressed() {
        finish();
        super.onBackPressed();
    }

    public static Intent intentFor(android.content.Context context, String trace) {
        Intent intent = new Intent(context, CrashActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.putExtra(EXTRA_TRACE, trace);
        return intent;
    }
}
