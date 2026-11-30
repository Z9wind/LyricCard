package com.dsh.lyriccard;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

/**
 * 把卡片背景画成位图（颜色 + 透明度 + 圆角 + 描边全部烘焙进去）。
 *
 * AppWidget 不能运行时改 drawable 圆角，而 View.setAlpha 又会丢圆角，
 * 所以背景统一走 setImageViewBitmap。
 */
public final class BgRenderer {
    private BgRenderer() {}

    /**
     * @param hue     色相 0..360
     * @param sat     饱和度 0..1
     * @param val     明度 0..1
     * @param alphaPct 0..100
     * @param cornerDp 圆角 dp
     * @param light   浅色主题时描边更柔和
     */
    public static Bitmap render(Context ctx, int w, int h, float hue, float sat, float val,
                                int alphaPct, float cornerDp, float strokeDp, int borderAlphaPct, int strokeStyle) {
        if (w <= 0 || h <= 0) return null;
        try {
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            // 位图按卡片半分辨率渲染，尺寸要同步折算，否则会被放大一倍
            float density = ctx.getResources().getDisplayMetrics().density;
            float radius = Math.max(0f, Math.min(cornerDp * density, Math.min(w, h) * 0.5f));
            int alpha = Math.max(0, Math.min(255, Math.round(alphaPct * 255f / 100f)));

            int color = android.graphics.Color.HSVToColor(
                    new float[]{hue, Math.max(0f, Math.min(1f, sat)), Math.max(0f, Math.min(1f, val))});
            float pad = Math.max(1f, density); // 1dp 透明安全边，避免圆角处被系统裁剪削到描边
            Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
            fill.setColor(color);
            fill.setAlpha(alpha);
            RectF r = new RectF(pad, pad, w - pad, h - pad);
            float innerRadius = Math.max(0f, radius - pad);
            c.drawRoundRect(r, innerRadius, innerRadius, fill);

            if (strokeDp <= 0f) return bmp;
            Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(Math.max(1.5f, strokeDp * density));
            // 描边样式：0 浅色、1 深色、2 封面浅色、3 封面深色（都沿用封面色相）
            float sh, ss, sv;
            switch (strokeStyle) {
                case 1:  sh = hue; ss = 0.30f; sv = 0.14f; break;
                case 2:  sh = hue; ss = 0.55f; sv = 0.95f; break;
                case 3:  sh = hue; ss = 0.65f; sv = 0.28f; break;
                default: sh = hue; ss = 0.06f; sv = 1.00f; break;
            }
            int strokeColor = android.graphics.Color.HSVToColor(new float[]{sh, ss, sv});
            // 描边透明度跟随背景透明度一起变淡
            stroke.setColor(strokeColor);
            stroke.setAlpha(Math.max(0, Math.round(borderAlphaPct * 255f / 100f)));
            // 描边沿着内缩后的填充边界画，外侧留 1dp 透明安全边
            float inset = pad + stroke.getStrokeWidth() / 2f;
            RectF edge = new RectF(inset, inset, w - inset, h - inset);
            float sr = Math.max(0f, radius - inset);
            c.drawRoundRect(edge, sr, sr, stroke);
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }
}
