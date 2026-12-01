package io.github.qiaozhi94.mixflip2pill;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/**
 * 外屏右列：药丸线、左侧三处文字、竖条三角。规格见 docs/design.md 第 3–5 节。
 * 三处放什么、颜色、字号由 {@link PillConfig} 决定。外屏上按 1:1 像素画；设置页里作为预览时
 * 等比缩放，并画出壁纸底色和两颗镜头。
 */
final class PillView extends View {
    /** 调试：在镜头开孔外 2 px 画青色虚线圈，目测几何是否对齐。 */
    private static final boolean SHOW_GUIDES = false;
    private static final float GUIDE_OFFSET = 2f;
    /** 标定模式：在镜头四周画刻度尺，配合实拍照片换算坐标（见 docs/measurements.md）。 */
    private static final boolean SHOW_RULERS = false;

    /** 左上、左下文字在镜头上的中心角（从正上方顺时针）。 */
    private static final float TOP_LEFT_DEG = 315f;
    private static final float BOTTOM_LEFT_DEG = 225f;
    /** 线在文字两头各让出的距离、两条长线在右中会合处的半个断口、左中文字两头的让位。 */
    private static final float TEXT_GAP = 10f;
    private static final float MEET_GAP = 8f;
    private static final float MIDDLE_GAP = 13f;
    /** 今日已过进度线上的小点：6 / 12 / 18 点。 */
    private static final float[] DAY_MARKS = {0.25f, 0.5f, 0.75f};
    private static final float[] NO_MARKS = {};
    /** 沿线采样步长（px）。 */
    private static final float STEP = 2f;

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint guidePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF oval = new RectF();
    private final float[] pt = new float[2];

    private FaceData data;
    private PillConfig config = PillConfig.DEFAULT;
    private boolean light;
    private boolean preview;
    /** 倒置握持：几何左右镜像并上移，文字仍正着排在靠屏幕内侧（右侧）。 */
    private boolean inverted;
    /** 防烧屏微移的偏移量（px）。 */
    private int shiftX;
    private int shiftY;

    PillView(Context context) {
        super(context);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(CoverGeometry.PILL_STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        fill.setStyle(Paint.Style.FILL);
        text.setTypeface(Typeface.create(Typeface.DEFAULT, 600, false));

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

    void setData(FaceData next) {
        data = next;
        invalidate();
    }

    void setConfig(PillConfig next, boolean lightWallpaper) {
        config = next;
        light = lightWallpaper;
        invalidate();
    }

    void setShift(int dx, int dy) {
        if (dx == shiftX && dy == shiftY) return;
        shiftX = dx;
        shiftY = dy;
        invalidate();
    }

    void setInverted(boolean on) {
        inverted = on;
        invalidate();
    }

    /** 设置页预览：按控件宽度等比缩放整块右列，并画壁纸底色和镜头。 */
    void setPreview(boolean on) {
        preview = on;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        if (!preview) {
            super.onMeasure(widthSpec, heightSpec);
            return;
        }
        int w = MeasureSpec.getSize(widthSpec);
        float k = w / (float) (CoverGeometry.WINDOW_RIGHT - CoverGeometry.WINDOW_LEFT);
        setMeasuredDimension(w, Math.round((CoverGeometry.WINDOW_BOTTOM - CoverGeometry.WINDOW_TOP) * k));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        // 窗口左上角在屏幕坐标 (WINDOW_LEFT, WINDOW_TOP)，这里把画布平移回屏幕坐标再画
        canvas.save();
        if (preview) {
            canvas.scale(getWidth() / (float) (CoverGeometry.WINDOW_RIGHT - CoverGeometry.WINDOW_LEFT),
                    getWidth() / (float) (CoverGeometry.WINDOW_RIGHT - CoverGeometry.WINDOW_LEFT));
        }
        if (inverted) {
            canvas.translate(-CoverGeometry.INVERTED_WINDOW_LEFT, -CoverGeometry.INVERTED_WINDOW_TOP);
        } else {
            canvas.translate(-CoverGeometry.WINDOW_LEFT, -CoverGeometry.WINDOW_TOP);
        }
        if (preview) drawPreviewBackground(canvas);
        else canvas.translate(shiftX, shiftY);
        if (data != null) drawFace(canvas, data);
        if (SHOW_GUIDES) {
            drawGuide(canvas, CoverGeometry.TOP_LENS_X, CoverGeometry.TOP_LENS_Y);
            drawGuide(canvas, CoverGeometry.BOTTOM_LENS_X, CoverGeometry.BOTTOM_LENS_Y);
        }
        if (SHOW_RULERS) drawRulers(canvas);
        canvas.restore();
    }

    private void drawPreviewBackground(Canvas canvas) {
        canvas.drawColor(light ? 0xFFDDE3EC : 0xFF18213A);
        fill.setColor(0xFF000000);
        canvas.drawCircle(CoverGeometry.TOP_LENS_X, CoverGeometry.TOP_LENS_Y, CoverGeometry.LENS_RADIUS, fill);
        canvas.drawCircle(CoverGeometry.BOTTOM_LENS_X, CoverGeometry.BOTTOM_LENS_Y, CoverGeometry.LENS_RADIUS, fill);
        line.setStrokeWidth(10f);
        line.setColor(0xFFC9C2CC);
        canvas.drawCircle(CoverGeometry.TOP_LENS_X, CoverGeometry.TOP_LENS_Y, 159f, line);
        canvas.drawCircle(CoverGeometry.BOTTOM_LENS_X, CoverGeometry.BOTTOM_LENS_Y, 159f, line);
        line.setStrokeWidth(CoverGeometry.PILL_STROKE);
    }

    private void drawFace(Canvas canvas, FaceData d) {
        PillConfig.Role battery = Palette.battery(d.battery, d.plugged);
        String top = cornerText(config.topLeft, d);
        String bottom = cornerText(config.bottomLeft, d);
        String middle = switch (config.middleLeft) {
            case BATTERY -> d.batteryText();
            case DAY -> d.time;
            case NONE -> null;
        };
        int middleColor = config.middleLeft == PillConfig.Middle.DAY
                ? config.color(PillConfig.Role.TIME, light) : config.color(battery, light);

        float topW = fitTextSize(top, CoverGeometry.TOP_LEFT_MAX_WIDTH);
        float topSize = text.getTextSize();
        float bottomW = fitTextSize(bottom, CoverGeometry.BOTTOM_LEFT_MAX_WIDTH);
        float bottomSize = text.getTextSize();
        float middleW = fitTextSize(middle, CoverGeometry.MIDDLE_LEFT_MAX_WIDTH);
        float middleSize = text.getTextSize();

        // 字在线上让出的长度：字宽按线半径折算 + 两头各 TEXT_GAP；没有字就不断开
        float k = PillPath.R / CoverGeometry.TEXT_RADIUS;
        float sTop = PillPath.topLeftArc(TOP_LEFT_DEG);
        float sBottom = PillPath.bottomLeftArc(BOTTOM_LEFT_DEG);
        float hTop = top == null ? 0 : topW * k / 2 + TEXT_GAP;
        float hBottom = bottom == null ? 0 : bottomW * k / 2 + TEXT_GAP;
        float hMiddle = middle == null ? 0 : middleW / 2 + MIDDLE_GAP;

        // 线条与竖条按正握坐标画；倒置时整体镜像到左上
        canvas.save();
        if (inverted) {
            canvas.translate(CoverGeometry.WIDTH, -CoverGeometry.INVERT_DY);
            canvas.scale(-1f, 1f);
        }
        // 上方长线：从左上字的右端出发，顺时针越过顶部到右中
        drawCornerLine(canvas, config.topLeft, d, battery, sTop + hTop,
                PillPath.LENGTH + PillPath.RIGHT_MIDDLE - MEET_GAP);
        // 下方长线：从左下字的下端出发，逆时针绕过底部到右中
        drawCornerLine(canvas, config.bottomLeft, d, battery, sBottom - hBottom,
                PillPath.RIGHT_MIDDLE + MEET_GAP);
        // 左直边：左下字 → 左中字 → 左上字之间只画淡线
        int faint = Palette.withAlpha(Palette.ink(light), Palette.FAINT_ALPHA);
        stroke(canvas, sBottom + hBottom, PillPath.LEFT_MIDDLE - hMiddle, faint);
        stroke(canvas, PillPath.LEFT_MIDDLE + hMiddle, sTop - hTop, faint);

        switch (config.middleLeft) {
            case BATTERY -> drawBars(canvas, d.battery, middleColor);
            case DAY -> drawBars(canvas, d.dayFraction, middleColor);
            case NONE -> { }
        }
        canvas.restore();

        // 文字不镜像：倒置时排在右侧（上镜头右上、下镜头右下、右直边），仍正着读
        float cx = inverted ? CoverGeometry.WIDTH - CoverGeometry.AXIS_X : CoverGeometry.AXIS_X;
        float dy = inverted ? CoverGeometry.INVERT_DY : 0f;

        if (top != null) {
            text.setTextSize(topSize);
            drawArcText(canvas, top, cx, CoverGeometry.TOP_LENS_Y - dy, inverted ? 360 - TOP_LEFT_DEG : TOP_LEFT_DEG, true,
                    cornerColor(config.topLeft, battery));
        }
        if (bottom != null) {
            text.setTextSize(bottomSize);
            drawArcText(canvas, bottom, cx, CoverGeometry.BOTTOM_LENS_Y - dy,
                    inverted ? 360 - BOTTOM_LEFT_DEG : BOTTOM_LEFT_DEG, false,
                    cornerColor(config.bottomLeft, battery));
        }
        if (middle != null) {
            text.setTextSize(middleSize);
            drawSideText(canvas, middle, middleColor, cx, dy);
        }
    }

    private static String cornerText(PillConfig.Corner c, FaceData d) {
        return switch (c) {
            case TIME -> d.time;
            case DATE -> d.date;
            case BATTERY -> d.batteryText();
            case NONE -> null;
        };
    }

    private int cornerColor(PillConfig.Corner c, PillConfig.Role battery) {
        return switch (c) {
            case TIME -> config.color(PillConfig.Role.TIME, light);
            case DATE -> config.color(PillConfig.Role.DATE, light);
            case BATTERY -> config.color(battery, light);
            case NONE -> Palette.ink(light);
        };
    }

    /** 一角对应的长线：时间 = 今日已过，日期 = 本周 7 格，电量 = 电量进度，空 = 淡线。 */
    private void drawCornerLine(Canvas canvas, PillConfig.Corner c, FaceData d, PillConfig.Role battery,
            float near, float far) {
        int color = cornerColor(c, battery);
        switch (c) {
            case TIME -> drawProgress(canvas, near, far, d.dayFraction, color, DAY_MARKS);
            case DATE -> drawPips(canvas, near, far, 7, d.dayOfWeek, color);
            case BATTERY -> drawProgress(canvas, near, far, d.battery, color, NO_MARKS);
            case NONE -> stroke(canvas, near, far, Palette.withAlpha(Palette.ink(light), Palette.FAINT_ALPHA));
        }
    }

    /** 按设置的字号量宽度，超过 max 时等比缩小字号；返回最终字宽，字号留在 text 上。s 为 null 时宽 0。 */
    private float fitTextSize(String s, float max) {
        text.setTextSize(config.textSize());
        if (s == null) return 0;
        float w = text.measureText(s);
        if (w > max) {
            text.setTextSize(config.textSize() * max / w);
            w = max;
        }
        return w;
    }

    /** 沿药丸线从 a 画到 b（a、b 顺序不限），圆头。 */
    private void stroke(Canvas canvas, float a, float b, int color) {
        float lo = Math.min(a, b);
        float hi = Math.max(a, b);
        if (hi - lo < 0.5f) return;
        path.rewind();
        PillPath.point(lo, pt);
        path.moveTo(pt[0], pt[1]);
        for (float s = lo + STEP; s < hi; s += STEP) {
            PillPath.point(s, pt);
            path.lineTo(pt[0], pt[1]);
        }
        PillPath.point(hi, pt);
        path.lineTo(pt[0], pt[1]);
        line.setColor(color);
        canvas.drawPath(path, line);
    }

    /** 进度：淡轨道 + 从文字（near）往外长的亮段；marks 处画小点。 */
    private void drawProgress(Canvas canvas, float near, float far, float f, int color, float[] marks) {
        float dir = far > near ? 1 : -1;
        float len = Math.abs(far - near);
        stroke(canvas, near, far, Palette.withAlpha(color, Palette.TRACK_ALPHA));
        if (f > 0) stroke(canvas, near, near + dir * Math.max(1f, len * f), color);
        fill.setColor(Palette.withAlpha(Palette.mark(light), 0.85f));
        for (float m : marks) {
            PillPath.point(near + dir * len * m, pt);
            canvas.drawCircle(pt[0], pt[1], 2.2f, fill);
        }
    }

    /** 按格：n 格，每格两端圆角，亮 lit 格（可带小数）。 */
    private void drawPips(Canvas canvas, float near, float far, int n, float lit, int color) {
        float dir = far > near ? 1 : -1;
        float step = Math.abs(far - near) / n;
        float gap = Math.min(7f, step * 0.3f);
        int track = Palette.withAlpha(color, Palette.TRACK_ALPHA);
        for (int i = 0; i < n; i++) {
            float t0 = i * step + gap / 2;
            float t1 = (i + 1) * step - gap / 2;
            pip(canvas, near, dir, t0, t1, track);
            float l = Math.max(0f, Math.min(1f, lit - i));
            if (l > 0) pip(canvas, near, dir, t0, t0 + (t1 - t0) * l, color);
        }
    }

    /** 一格：两端各收进半个线宽，让圆头落在格子里。 */
    private void pip(Canvas canvas, float near, float dir, float t0, float t1, int color) {
        float cap = CoverGeometry.PILL_STROKE / 2;
        if (t1 - t0 > 2 * cap + 0.5f) {
            stroke(canvas, near + dir * (t0 + cap), near + dir * (t1 - cap), color);
        } else if (t1 - t0 > 0.5f) {
            float m = (t0 + t1) / 2;
            stroke(canvas, near + dir * (m - 0.25f), near + dir * (m + 0.25f), color);
        }
    }

    /** 竖条三角：每根先画底槽，再按点亮比例从中间往上下两端画亮段；中间小点标 50%。 */
    private void drawBars(Canvas canvas, float value, int color) {
        line.setStrokeWidth(CoverGeometry.BAR_WIDTH);
        int track = Palette.withAlpha(color, Palette.BAR_TRACK_ALPHA);
        for (int pos = 0; pos < Bars.COUNT; pos++) {
            float x = Bars.x(pos);
            Bars.span(x, pt);
            float a = pt[0];
            float b = pt[1];
            line.setColor(track);
            canvas.drawLine(x, a, x, b, line);
            float lit = Bars.lit(value, pos);
            if (lit > 0) {
                float mid = (a + b) / 2;
                float half = (b - a) * lit / 2;
                line.setColor(color);
                canvas.drawLine(x, mid - half, x, mid + half, line);
            }
        }
        line.setStrokeWidth(CoverGeometry.PILL_STROKE);
        fill.setColor(Palette.withAlpha(Palette.ink(light), 0.55f));
        canvas.drawCircle(CoverGeometry.AXIS_X, CoverGeometry.WAIST_Y, 3f, fill);
    }

    /**
     * 沿镜头外的圆弧排字。outward = true：顺时针排、字头朝外（上镜头左上）；
     * false：逆时针排、字头朝镜头（下镜头左下，从左往右读）。
     */
    private void drawArcText(Canvas canvas, String s, float cx, float cy, float centerDeg, boolean outward, int color) {
        float r = CoverGeometry.TEXT_RADIUS;
        float w = text.measureText(s);
        float spanDeg = (float) Math.toDegrees((w + 24) / r);
        // Android 的角度从 3 点钟方向起算，这里的角度从 12 点钟起算
        float start = outward ? centerDeg - spanDeg / 2 - 90 : centerDeg + spanDeg / 2 - 90;
        oval.set(cx - r, cy - r, cx + r, cy + r);
        path.rewind();
        path.addArc(oval, start, outward ? spanDeg : -spanDeg);
        Paint.FontMetrics fm = text.getFontMetrics();
        float arcLen = (w + 24);
        text.setColor(color);
        text.setTextAlign(Paint.Align.LEFT);
        canvas.drawTextOnPath(s, path, (arcLen - w) / 2, -(fm.ascent + fm.descent) / 2, text);
    }

    /** 内侧直边正中竖排：正握在左边、从下往上读；倒置在右边、从上往下读。字头都朝药丸外侧。 */
    private void drawSideText(Canvas canvas, String s, int color, float cx, float dy) {
        Paint.FontMetrics fm = text.getFontMetrics();
        canvas.save();
        canvas.translate(inverted ? cx + PillPath.R - CoverGeometry.MIDDLE_TEXT_INSET
                        : cx - PillPath.R + CoverGeometry.MIDDLE_TEXT_INSET, CoverGeometry.WAIST_Y - dy);
        canvas.rotate(inverted ? 90 : -90);
        text.setColor(color);
        text.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(s, 0, -(fm.ascent + fm.descent) / 2, text);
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
