package io.github.qiaozhi94.mixflip2pill;

import static org.junit.Assert.assertEquals;

import java.util.HashMap;
import java.util.Map;
import org.junit.Test;

public class PillConfigTest {
    @Test
    public void defaultsMatchDesign() {
        PillConfig c = PillConfig.DEFAULT;
        assertEquals(PillConfig.Corner.TIME, c.topLeft);
        assertEquals(PillConfig.Middle.BATTERY, c.middleLeft);
        assertEquals(PillConfig.Corner.DATE, c.bottomLeft);
        assertEquals(PillConfig.Wallpaper.AUTO, c.wallpaper);
        assertEquals(40f, c.textSize(), 0f);
        assertEquals(0xFF4CD38A, c.color(PillConfig.Role.BATTERY_NORMAL, false));
        assertEquals(0xFF1F9D55, c.color(PillConfig.Role.BATTERY_NORMAL, true));
    }

    @Test
    public void readsUserValues() {
        Map<String, Object> m = new HashMap<>();
        m.put(PillConfig.KEY_TOP_LEFT, "battery");
        m.put(PillConfig.KEY_MIDDLE_LEFT, "DAY");
        m.put(PillConfig.KEY_BOTTOM_LEFT, "none");
        m.put(PillConfig.KEY_FONT_LEVEL, 34);
        m.put(PillConfig.KEY_WALLPAPER, "light");
        m.put(PillConfig.Role.TIME.key(true), 0xFF123456);
        PillConfig c = PillConfig.fromMap(m);
        assertEquals(PillConfig.Corner.BATTERY, c.topLeft);
        assertEquals(PillConfig.Middle.DAY, c.middleLeft);
        assertEquals(PillConfig.Corner.NONE, c.bottomLeft);
        assertEquals(44f, c.textSize(), 0f);
        assertEquals(PillConfig.Wallpaper.LIGHT, c.wallpaper);
        assertEquals(0xFF123456, c.color(PillConfig.Role.TIME, true));
        // 只改了浅色那一套，深色仍是默认
        assertEquals(0xFFFFFFFF, c.color(PillConfig.Role.TIME, false));
    }

    @Test
    public void invalidValuesFallBackToDefaults() {
        Map<String, Object> m = new HashMap<>();
        m.put(PillConfig.KEY_TOP_LEFT, "steps");
        m.put(PillConfig.KEY_MIDDLE_LEFT, 3);
        m.put(PillConfig.KEY_FONT_LEVEL, 50);
        m.put(PillConfig.Role.DATE.key(false), "red");
        PillConfig c = PillConfig.fromMap(m);
        assertEquals(PillConfig.Corner.TIME, c.topLeft);
        assertEquals(PillConfig.Middle.BATTERY, c.middleLeft);
        assertEquals(40f, c.textSize(), 0f);
        assertEquals(0xFFFFFFFF, c.color(PillConfig.Role.DATE, false));
    }
}
