package com.dsh.lyriccard;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

/** 画一条随音乐律动的音频线（模拟波形）。 */
public final class AudioLineRenderer {
    private AudioLineRenderer() {}

    private static final class RenderObjects {
        final Canvas canvas = new Canvas();
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    }

    private static final ThreadLocal<RenderObjects> RENDER_OBJECTS =
            new ThreadLocal<RenderObjects>() {
                @Override protected RenderObjects initialValue() {
                    return new RenderObjects();
                }
            };

    public static void clearThreadCache() {
        RENDER_OBJECTS.remove();
    }

    public static Bitmap render(int width, int height, float thickness, int color,
                                float[] amps, int lengthPct, int align, float maxAmp,
                                float gap, int cornerPct) {
        if (width <= 0 || height <= 0 || thickness <= 0 || amps == null) {
            return null;
        }
        RenderObjects objects = RENDER_OBJECTS.get();
        Canvas c = objects.canvas;
        Paint p = objects.paint;
        try {
            Bitmap bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            c.setBitmap(bmp);
            p.reset();
            p.setAntiAlias(true);
            p.setColor(color);

            float mid = height / 2f;
            float limit = maxAmp > 0 ? maxAmp / 2f : mid;
            float maxHalf = Math.max(1f, Math.min(mid - thickness * 0.6f, limit));

            float drawW = width * Math.max(5, Math.min(100, lengthPct)) / 100f;
            float pitch = thickness + gap;
            int bars = Math.min(amps.length,
                    Math.max(0, (int) Math.floor((drawW + gap) / pitch)));
            if (bars == 0) return bmp;

            float usedW = bars * thickness + (bars - 1) * gap;
            float startX = align == 0 ? 0f
                    : align == 2 ? width - usedW
                    : (width - usedW) / 2f;

            boolean rounded = cornerPct >= 100;
            if (rounded) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(thickness);
                p.setStrokeCap(Paint.Cap.ROUND);
            } else {
                p.setStyle(Paint.Style.FILL);
            }

            for (int i = 0; i < bars; i++) {
                float x = startX + thickness / 2f + i * pitch;
                float half = maxHalf * (0.12f + 0.88f * amps[i]);
                if (rounded) {
                    c.drawLine(x, mid - half, x, mid + half, p);
                } else {
                    float left = x - thickness / 2f;
                    float right = x + thickness / 2f;
                    float top = mid - half - thickness / 2f;
                    float bottom = mid + half + thickness / 2f;
                    float radius = Math.min(thickness, bottom - top)
                            * 0.5f * Math.max(0, cornerPct) / 100f;
                    c.drawRoundRect(left, top, right, bottom, radius, radius, p);
                }
            }
            return bmp;
        } catch (Throwable t) {
            return null;
        } finally {
            c.setBitmap(null);
        }
    }
}
