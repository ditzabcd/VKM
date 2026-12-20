package com.ditz.vkm.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

import com.ditz.vkm.R;

import java.util.ArrayList;
import java.util.List;

/** Small line chart for monitoring history while a page is visible. */
public class SparkView extends View {
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Float> values = new ArrayList<>();
    private final int maxPoints;

    public SparkView(Context c, int maxPoints) {
        super(c);
        this.maxPoints = maxPoints;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Ui.dp(c, 2));
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setColor(Ui.color(c, R.attr.vkm_accent));
        grid.setStyle(Paint.Style.STROKE);
        grid.setStrokeWidth(Math.max(1, Ui.dp(c, 1)));
        grid.setColor(Ui.color(c, R.attr.vkm_outline));
    }

    public void push(float v) {
        values.add(v);
        while (values.size() > maxPoints) {
            values.remove(0);
        }
        invalidate();
    }

    public void clear() {
        values.clear();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        int pad = Ui.dp(getContext(), 6);
        canvas.drawRect(pad, pad, w - pad, h - pad, grid);
        if (values.size() < 2) {
            return;
        }
        float max = 1f;
        float min = Float.MAX_VALUE;
        for (float v : values) {
            max = Math.max(max, v);
            min = Math.min(min, v);
        }
        if (max - min < 1f) {
            max = min + 1f;
        }
        android.graphics.Path path = new android.graphics.Path();
        for (int i = 0; i < values.size(); i++) {
            float x = pad + (w - 2 * pad) * i / (float) (maxPoints - 1);
            float y = h - pad - (h - 2 * pad) * (values.get(i) - min) / (max - min);
            if (i == 0) {
                path.moveTo(x, y);
            } else {
                path.lineTo(x, y);
            }
        }
        canvas.drawPath(path, line);
    }
}
