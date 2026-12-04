package io.github.qiaozhi94.mixflip2pill;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DesktopFiveRowsTest {
    @Test
    public void fiveRowsFitTheCoverWithEqualTopAndBottom() {
        int rows = DesktopFiveRows.ROWS * DesktopFiveRows.ROW_HEIGHT + (DesktopFiveRows.ROWS - 1) * DesktopFiveRows.ROW_GAP;
        int top = DesktopFiveRows.firstRowTop();
        int bottom = CoverGeometry.HEIGHT - top - rows;
        assertTrue("bottom gap " + bottom, bottom >= 0);
        assertTrue("first row hidden under the desktop top edge 50: " + top, top >= 50);
        assertTrue("top " + top + " vs bottom " + bottom, Math.abs(top - bottom) <= 1);
    }

    @Test
    public void iconAndTitleFitInARow() {
        // 名称 51 px，和图标之间 13 px（原生实测）
        assertTrue(DesktopFiveRows.ICON_TOP + DesktopFiveRows.ICON_SIZE + 13 + 51 <= DesktopFiveRows.ROW_HEIGHT);
    }

    @Test
    public void headerNeverNegative() {
        assertEquals(1, DesktopFiveRows.headerHeight(1000));
    }
}
