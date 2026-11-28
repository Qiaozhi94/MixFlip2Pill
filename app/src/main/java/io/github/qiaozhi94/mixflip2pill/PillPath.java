package io.github.qiaozhi94.mixflip2pill;

/**
 * 药丸线的弧长坐标：s 从顶部正中出发顺时针计量，依次经过右上 1/4 弧、右直边、右下 1/4 弧、
 * 左下 1/4 弧、左直边、左上 1/4 弧，一圈长 {@link #LENGTH}。超出 [0, LENGTH) 的 s 按一圈取模。
 */
final class PillPath {
    static final float R = CoverGeometry.PILL_RADIUS;
    /** 1/4 圆弧长。 */
    static final float QUARTER = (float) (Math.PI * R / 2);
    /** 直边长 = 两镜头圆心距离。 */
    static final float SIDE = CoverGeometry.BOTTOM_LENS_Y - CoverGeometry.TOP_LENS_Y;
    static final float LENGTH = 4 * QUARTER + 2 * SIDE;

    /** 右直边正中（两条长线会合处）。 */
    static final float RIGHT_MIDDLE = QUARTER + SIDE / 2;
    /** 左直边正中（左中文字处）。 */
    static final float LEFT_MIDDLE = 3 * QUARTER + 1.5f * SIDE;

    private PillPath() {}

    /** 镜头圆心看过去的角度（从正上方顺时针，度）在上镜头所在的左上 1/4 弧上对应的 s。 */
    static float topLeftArc(float degrees) {
        return 3 * QUARTER + 2 * SIDE + R * (float) Math.toRadians(degrees - 270);
    }

    /** 同上，下镜头所在的左下 1/4 弧。 */
    static float bottomLeftArc(float degrees) {
        return 2 * QUARTER + SIDE + R * (float) Math.toRadians(degrees - 180);
    }

    /** 把 s 处的屏幕坐标写进 out[0]、out[1]。 */
    static void point(float s, float[] out) {
        float ax = CoverGeometry.AXIS_X;
        float top = CoverGeometry.TOP_LENS_Y;
        float bottom = CoverGeometry.BOTTOM_LENS_Y;
        s = ((s % LENGTH) + LENGTH) % LENGTH;
        double a;
        if (s < QUARTER) {
            a = s / R;
            set(out, ax + R * Math.sin(a), top - R * Math.cos(a));
        } else if (s < QUARTER + SIDE) {
            set(out, ax + R, top + (s - QUARTER));
        } else if (s < 2 * QUARTER + SIDE) {
            a = (s - QUARTER - SIDE) / R;
            set(out, ax + R * Math.cos(a), bottom + R * Math.sin(a));
        } else if (s < 3 * QUARTER + SIDE) {
            a = (s - 2 * QUARTER - SIDE) / R;
            set(out, ax - R * Math.sin(a), bottom + R * Math.cos(a));
        } else if (s < 3 * QUARTER + 2 * SIDE) {
            set(out, ax - R, bottom - (s - 3 * QUARTER - SIDE));
        } else {
            a = (s - 3 * QUARTER - 2 * SIDE) / R;
            set(out, ax - R * Math.cos(a), top - R * Math.sin(a));
        }
    }

    private static void set(float[] out, double x, double y) {
        out[0] = (float) x;
        out[1] = (float) y;
    }
}
