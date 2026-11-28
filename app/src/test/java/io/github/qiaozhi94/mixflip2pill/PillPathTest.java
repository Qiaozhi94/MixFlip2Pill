package io.github.qiaozhi94.mixflip2pill;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PillPathTest {
    private static final float EPS = 0.01f;
    private final float[] p = new float[2];

    @Test
    public void startsAtTopCenter() {
        PillPath.point(0, p);
        assertEquals(CoverGeometry.AXIS_X, p[0], EPS);
        assertEquals(CoverGeometry.TOP_LENS_Y - CoverGeometry.PILL_RADIUS, p[1], EPS);
    }

    @Test
    public void middlesSitOnStraightSides() {
        PillPath.point(PillPath.RIGHT_MIDDLE, p);
        assertEquals(CoverGeometry.AXIS_X + CoverGeometry.PILL_RADIUS, p[0], EPS);
        assertEquals(CoverGeometry.WAIST_Y, p[1], EPS);
        PillPath.point(PillPath.LEFT_MIDDLE, p);
        assertEquals(CoverGeometry.AXIS_X - CoverGeometry.PILL_RADIUS, p[0], EPS);
        assertEquals(CoverGeometry.WAIST_Y, p[1], EPS);
    }

    /** 相邻采样点的距离不超过步长：各段衔接处没有跳变。 */
    @Test
    public void isContinuousAndArcLengthParameterized() {
        float[] prev = new float[2];
        PillPath.point(0, prev);
        for (float s = 0.5f; s <= PillPath.LENGTH + 0.5f; s += 0.5f) {
            PillPath.point(s, p);
            float d = (float) Math.hypot(p[0] - prev[0], p[1] - prev[1]);
            assertTrue("jump at s=" + s + ": " + d, d <= 0.5f + EPS);
            prev[0] = p[0];
            prev[1] = p[1];
        }
    }

    @Test
    public void cornerAnglesMapToLensDiagonals() {
        float r = CoverGeometry.PILL_RADIUS;
        float c = (float) (r / Math.sqrt(2));
        PillPath.point(PillPath.topLeftArc(315), p);
        assertEquals(CoverGeometry.AXIS_X - c, p[0], EPS);
        assertEquals(CoverGeometry.TOP_LENS_Y - c, p[1], EPS);
        PillPath.point(PillPath.bottomLeftArc(225), p);
        assertEquals(CoverGeometry.AXIS_X - c, p[0], EPS);
        assertEquals(CoverGeometry.BOTTOM_LENS_Y + c, p[1], EPS);
    }
}
