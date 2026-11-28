package io.github.qiaozhi94.mixflip2pill;

/**
 * 竖条三角的几何与点亮规则。两个三角合成一条刻度：左边最外侧 = 0%，两个尖之间 = 50%，
 * 右边最外侧 = 100%。刻度位置 pos：0 … n-1 从左往右。
 */
final class Bars {
    static final int COUNT = 2 * CoverGeometry.BARS_PER_SIDE;

    private Bars() {}

    /** 第 pos 根竖条的 x。 */
    static float x(int pos) {
        int half = CoverGeometry.BARS_PER_SIDE;
        if (pos < half) {
            int i = half - 1 - pos;  // 0 = 最靠中间
            return CoverGeometry.AXIS_X - (CoverGeometry.BAR_FIRST_DX + i * CoverGeometry.BAR_SPACING);
        }
        int i = pos - half;
        return CoverGeometry.AXIS_X + CoverGeometry.BAR_FIRST_DX + i * CoverGeometry.BAR_SPACING;
    }

    /**
     * 竖条中心线的上下端（不含圆头）：边界圆内的空隙两端各收进圆头半径，再留一点余量；
     * 空隙太矮时上下端重合，画出来是一个圆点。
     */
    static void span(float x, float[] out) {
        float dx = Math.abs(x - CoverGeometry.AXIS_X);
        float r = CoverGeometry.BAR_BOUND_RADIUS;
        float h = (float) Math.sqrt(Math.max(0f, r * r - dx * dx));
        float y0 = CoverGeometry.TOP_LENS_Y + h;
        float y1 = CoverGeometry.BOTTOM_LENS_Y - h;
        float pad = Math.min(4f, (y1 - y0) / 4f);
        float a = y0 + pad + CoverGeometry.BAR_WIDTH / 2;
        float b = Math.max(a, y1 - pad - CoverGeometry.BAR_WIDTH / 2);
        float mid = (y0 + y1) / 2;
        if (a > mid) a = b = mid;
        out[0] = a;
        out[1] = b;
    }

    /** 第 pos 根点亮的比例（0–1）：value 0–1 映射到 COUNT 根，最后一根按余数部分点亮。 */
    static float lit(float value, int pos) {
        return Math.max(0f, Math.min(1f, value * COUNT - pos));
    }
}
