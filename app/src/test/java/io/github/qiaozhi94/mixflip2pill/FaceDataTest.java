package io.github.qiaozhi94.mixflip2pill;

import static org.junit.Assert.assertEquals;

import java.util.Calendar;
import java.util.Locale;
import org.junit.Test;

public class FaceDataTest {
    private static Calendar at(int year, int month, int day, int hour, int minute) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(year, month, day, hour, minute);
        return c;
    }

    @Test
    public void formatsTimeDateAndWeekday() {
        // 2026-11-29 是周日
        FaceData d = FaceDataSource.snapshot(at(2026, Calendar.NOVEMBER, 29, 9, 41), true, Locale.CHINA, 0.82f, false);
        assertEquals("09:41", d.time);
        assertEquals((9 * 60 + 41) / 1440f, d.dayFraction, 1e-6f);
        assertEquals("周日 29", d.date);
        assertEquals(7, d.dayOfWeek);
        assertEquals("82%", d.batteryText());
    }

    @Test
    public void mondayIsFirstDayAnd12HourDropsLeadingZero() {
        FaceData d = FaceDataSource.snapshot(at(2026, Calendar.NOVEMBER, 30, 21, 5), false, Locale.CHINA, 1f, true);
        assertEquals(1, d.dayOfWeek);
        assertEquals("9:05", d.time);
        assertEquals("100%", d.batteryText());
    }

    @Test
    public void batteryStateFollowsLevelAndPlug() {
        assertEquals(PillConfig.Role.BATTERY_CHARGING, Palette.battery(0.05f, true));
        assertEquals(PillConfig.Role.BATTERY_CRITICAL, Palette.battery(0.10f, false));
        assertEquals(PillConfig.Role.BATTERY_LOW, Palette.battery(0.20f, false));
        assertEquals(PillConfig.Role.BATTERY_NORMAL, Palette.battery(0.21f, false));
    }

    @Test
    public void withAlphaKeepsRgb() {
        assertEquals(0x80FFFFFF, Palette.withAlpha(0xFFFFFFFF, 0.5f));
        assertEquals(0x00123456, Palette.withAlpha(0xFF123456, 0f));
    }
}
