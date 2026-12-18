package com.jarvis.ai;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

/**
 * Subtle animated neural grid + drifting ambient particles for the flagship HUD backdrop.
 */
public class CyberGridView extends View {

    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float phase = 0f;
    private final float[][] dots = new float[18][3];

    public CyberGridView(Context ctx) {
        super(ctx);
        gridPaint.setColor(Color.parseColor("#0D1B33"));
        gridPaint.setStrokeWidth(1.2f);
        dotPaint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < dots.length; i++) {
            dots[i][0] = (float) Math.random();
            dots[i][1] = (float) Math.random();
            dots[i][2] = 0.4f + (float) Math.random() * 0.8f;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        float step = 76f;
        float shift = (phase * 18f) % step;
        for (float x = 0; x < w; x += step) {
            canvas.drawLine(x, 0, x, h, gridPaint);
        }
        for (float y = shift - step; y < h; y += step) {
            canvas.drawLine(0, y, w, y, gridPaint);
        }

        for (int i = 0; i < dots.length; i++) {
            float px = dots[i][0] * w;
            float py = ((dots[i][1] + phase * 0.04f * dots[i][2]) % 1.0f) * h;
            dotPaint.setColor(i % 2 == 0 ? Color.parseColor("#2600E5FF") : Color.parseColor("#22818CF8"));
            canvas.drawCircle(px, py, 2.2f + dots[i][2] * 1.5f, dotPaint);
        }

        phase += 0.016f;
        postInvalidateOnAnimation();
    }
}
