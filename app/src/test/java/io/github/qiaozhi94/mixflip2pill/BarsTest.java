package io.github.qiaozhi94.mixflip2pill;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class BarsTest {
    private final float[] span = new float[2];

    @Test
    public void scaleRunsLeftToRightAndIsSymmetric() {
        for (int pos = 1; pos < Bars.COUNT; pos++) assertTrue(Bars.x(pos) > Bars.x(pos - 1));
        for (int pos = 0; pos < Bars.COUNT; pos++) {
            float mirrored = 2 * CoverGeometry.AXIS_X - Bars.x(Bars.COUNT - 1 - pos);
            assertEquals(Bars.x(pos), mirrored, 0.001f);
        }
    }

    /** 竖条（含圆头）不能伸进镜头开孔外 12 px 的边界圆。 */
    @Test
    public void barsStayClearOfLenses() {
        float r = CoverGeometry.BAR_BOUND_RADIUS;
        for (int pos = 0; pos < Bars.COUNT; pos++) {
            float x = Bars.x(pos);
            Bars.span(x, span);
            float cap = CoverGeometry.BAR_WIDTH / 2;
            float dx = Math.abs(x - CoverGeometry.AXIS_X);
            float top = (float) Math.hypot(dx, span[0] - cap - CoverGeometry.TOP_LENS_Y);
            float bottom = (float) Math.hypot(dx, CoverGeometry.BOTTOM_LENS_Y - span[1] - cap);
            assertTrue("bar " + pos + " top", top >= r - 0.5f);
            assertTrue("bar " + pos + " bottom", bottom >= r - 0.5f);
            assertTrue(span[1] >= span[0]);
        }
    }

    @Test
    public void innermostBarIsADotAndOutermostIsTallest() {
        Bars.span(Bars.x(Bars.COUNT / 2), span);
        assertEquals(0f, span[1] - span[0], 0.001f);
        Bars.span(Bars.x(Bars.COUNT - 1), span);
        assertTrue(span[1] - span[0] > 100f);
    }

    @Test
    public void litFillsFromTheLeft() {
        // 82% × 16 根 = 13.12：前 13 根全亮，第 14 根亮 0.12，其余不亮
        for (int pos = 0; pos < 13; pos++) assertEquals(1f, Bars.lit(0.82f, pos), 1e-4f);
        assertEquals(0.12f, Bars.lit(0.82f, 13), 1e-3f);
        assertEquals(0f, Bars.lit(0.82f, 14), 0f);
        assertEquals(0f, Bars.lit(0f, 0), 0f);
        assertEquals(1f, Bars.lit(1f, Bars.COUNT - 1), 0f);
    }
}
