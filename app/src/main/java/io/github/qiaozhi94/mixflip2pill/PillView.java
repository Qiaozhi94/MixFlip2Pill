package io.github.qiaozhi94.mixflip2pill;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * 最小验证版：画一条静态药丸线，并在镜头开孔边缘外 2 px 画一组青色细虚线圆，
 * 用来在真机上目测实测数据是否准确（虚线应当完整、均匀地贴着开孔一圈）。
 */
final class PillView extends View {
    /** 细圆离开孔边缘的距离。 */
    private static final float GUIDE_OFFSET = 2f;
    /** 标定模式：在镜头四周画刻度尺，配合实拍照片换算坐标（见 docs/measurements.md）。 */
    private static final boolean SHOW_RULERS = false;

    private final Paint pillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint guidePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arc = new RectF();
    private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    PillView(Context context) {
        super(context);
        pillPaint.setStyle(Paint.Style.STROKE);
        pillPaint.setStrokeWidth(CoverGeometry.PILL_STROKE);
        pillPaint.setStrokeCap(Paint.Cap.ROUND);
        pillPaint.setColor(0xFF4CD38A);

        guidePaint.setStyle(Paint.Style.STROKE);
        guidePaint.setStrokeWidth(2f);
        guidePaint.setColor(0xFF5EE0FF);
        guidePaint.setPathEffect(new DashPathEffect(new float[]{6f, 6f}, 0f));

        tickPaint.setStyle(Paint.Style.STROKE);
        tickPaint.setStrokeWidth(2f);
        tickPaint.setColor(0xFFFFFFFF);
        labelPaint.setColor(0xFFFFD166);
        labelPaint.setTextSize(20f);
        labelPaint.setTextAlign(Paint.Align.CENTER);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        // 窗口左上角在屏幕坐标 (WINDOW_LEFT, WINDOW_TOP)，这里把画布平移回屏幕坐标再画
        canvas.save();
        canvas.translate(-CoverGeometry.WINDOW_LEFT, -CoverGeometry.WINDOW_TOP);
        drawPill(canvas);
        drawGuide(canvas, CoverGeometry.TOP_LENS_X, CoverGeometry.TOP_LENS_Y);
        drawGuide(canvas, CoverGeometry.BOTTOM_LENS_X, CoverGeometry.BOTTOM_LENS_Y);
        if (SHOW_RULERS) drawRulers(canvas);
        canvas.restore();
    }

    /** 刻度尺画在两颗镜头的左右两侧和中心线上下，照片里能同时看到刻度和开孔边缘。 */
    private void drawRulers(Canvas canvas) {
        for (float cy : new float[]{CoverGeometry.TOP_LENS_Y, CoverGeometry.BOTTOM_LENS_Y}) {
            hRuler(canvas, cy, 815, 885);
            hRuler(canvas, cy, 1140, 1205);
        }
        vRuler(canvas, CoverGeometry.AXIS_X, 625, 705);
        vRuler(canvas, CoverGeometry.AXIS_X, 965, 1060);
        vRuler(canvas, CoverGeometry.AXIS_X, 1320, 1390);
    }

    /** 胶囊：上半圆绕上镜头、下半圆绕下镜头，两侧直边连接。 */
    private void drawPill(Canvas canvas) {
        float r = CoverGeometry.PILL_RADIUS;
        float x = CoverGeometry.AXIS_X;
        arc.set(x - r, CoverGeometry.TOP_LENS_Y - r, x + r, CoverGeometry.BOTTOM_LENS_Y + r);
        canvas.drawRoundRect(arc, r, r, pillPaint);
    }

    /** 水平刻度尺：每 5 px 一格，每 10 px 中刻度，每 20 px 长刻度并标数字。 */
    private void hRuler(Canvas canvas, float cy, int x0, int x1) {
        for (int x = (x0 + 4) / 5 * 5; x <= x1; x += 5) {
            float h = x % 20 == 0 ? 22f : x % 10 == 0 ? 14f : 7f;
            canvas.drawLine(x, cy - h, x, cy + h, tickPaint);
            if (x % 20 == 0) canvas.drawText(String.valueOf(x), x, cy - 30f, labelPaint);
        }
    }

    /** 竖直刻度尺，数字标在右侧。 */
    private void vRuler(Canvas canvas, float cx, int y0, int y1) {
        for (int y = (y0 + 4) / 5 * 5; y <= y1; y += 5) {
            float w = y % 20 == 0 ? 22f : y % 10 == 0 ? 14f : 7f;
            canvas.drawLine(cx - w, y, cx + w, y, tickPaint);
            if (y % 20 == 0) canvas.drawText(String.valueOf(y), cx + 50f, y + 7f, labelPaint);
        }
    }

    private void drawGuide(Canvas canvas, float cx, float cy) {
        canvas.drawCircle(cx, cy, CoverGeometry.LENS_RADIUS + GUIDE_OFFSET, guidePaint);
    }
}
