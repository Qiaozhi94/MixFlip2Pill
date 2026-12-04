package io.github.qiaozhi94.mixflip2pill;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 可触摸那一圈不能伸进桌面第三列（右缘 x 799）太多，也不能越出窗口。 */
public class PillTouchTest {
    @Test
    public void ringStaysClearOfTheDesktopColumn() {
        float outerLeft = CoverGeometry.AXIS_X - CoverGeometry.PILL_RADIUS - PillTouch.BAND;
        assertTrue("ring reaches x " + outerLeft, outerLeft >= 795);
    }

    @Test
    public void ringFitsInsideTheWindowVertically() {
        float top = CoverGeometry.TOP_LENS_Y - CoverGeometry.PILL_RADIUS - PillTouch.BAND;
        float bottom = CoverGeometry.BOTTOM_LENS_Y + CoverGeometry.PILL_RADIUS + PillTouch.BAND;
        assertTrue(top >= CoverGeometry.WINDOW_TOP);
        assertTrue(bottom <= CoverGeometry.WINDOW_BOTTOM + PillTouch.BAND);
    }
}
