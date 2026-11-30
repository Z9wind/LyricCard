package com.dsh.lyriccard;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

/** 画一条随音乐律动的音频线（模拟波形）。 */
public final class AudioLineRenderer {
    private AudioLineRenderer() {}

    public static Bitmap render(int width, int height, float thickness, int color,
                                float[] amps, int lengthPct, int align, float maxAmp) {
        if (width <= 0 || height <= 0 || thickness <= 0 || amps == null || amps.length == 0) {
            return null;
        }
        try {
            Bitmap bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(color);
            p.setStrokeWidth(thickness);
            p.setStrokeCap(Paint.Cap.ROUND);

            float mid = height / 2f;
            float limit = maxAmp > 0 ? maxAmp / 2f : mid;
            float maxHalf = Math.max(1f, Math.min(mid - thickness * 0.6f, limit));
            int bars = amps.length;
            float drawW = width * Math.max(5, Math.min(100, lengthPct)) / 100f;
            float startX = align == 0 ? 0f : align == 2 ? width - drawW : (width - drawW) / 2f;
            for (int i = 0; i < bars; i++) {
                float x = startX + (i + 0.5f) * drawW / bars;
                float half = maxHalf * (0.12f + 0.88f * amps[i]);
                c.drawLine(x, mid - half, x, mid + half, p);
            }
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }
}
