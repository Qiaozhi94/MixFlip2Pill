package io.github.qiaozhi94.mixflip2pill;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * 药丸的用户设置。设置页写、系统界面读，两边经 LSPosed 远程配置（组名 {@link #GROUP}）同步。
 * 这里只做解析与默认值，不依赖 Android，便于单元测试。
 */
final class PillConfig {
    static final String GROUP = "pill";

    static final String KEY_TOP_LEFT = "content.topLeft";
    static final String KEY_MIDDLE_LEFT = "content.middleLeft";
    static final String KEY_BOTTOM_LEFT = "content.bottomLeft";
    static final String KEY_FONT_LEVEL = "fontLevel";
    static final String KEY_WALLPAPER = "wallpaper";
    private static final String COLOR_PREFIX = "color.";

    /** 两角可放的内容。 */
    enum Corner { NONE, TIME, DATE, BATTERY }
    /** 左中（竖条三角）可放的内容。 */
    enum Middle { NONE, BATTERY, DAY }
    /** 壁纸深浅：自动判断或手动指定。 */
    enum Wallpaper { AUTO, DARK, LIGHT }

    /** 每项内容各自的颜色角色，深 / 浅壁纸各一套。 */
    enum Role {
        TIME(0xFFFFFFFF, 0xFF15181D),
        DATE(0xFFFFFFFF, 0xFF15181D),
        BATTERY_NORMAL(0xFF4CD38A, 0xFF1F9D55),
        BATTERY_LOW(0xFFFFB340, 0xFFC47A00),
        BATTERY_CHARGING(0xFF30D158, 0xFF15803D),
        BATTERY_CRITICAL(0xFFFF453A, 0xFFD70015);

        final int dark;
        final int light;

        Role(int dark, int light) {
            this.dark = dark;
            this.light = light;
        }

        String key(boolean lightWallpaper) {
            return COLOR_PREFIX + name().toLowerCase(java.util.Locale.ROOT) + (lightWallpaper ? ".light" : ".dark");
        }
    }

    /** 字号档位（px）：等同 Apple Watch 角落字 34、小一号 31（默认）、小两号 28。三处文字 = 档位 × 1.3。 */
    static final int[] FONT_LEVELS = {34, 31, 28};
    static final int DEFAULT_FONT_LEVEL = 31;

    final Corner topLeft;
    final Middle middleLeft;
    final Corner bottomLeft;
    final int fontLevel;
    final Wallpaper wallpaper;
    private final Map<String, Integer> colors;

    static final PillConfig DEFAULT = fromMap(Collections.emptyMap());

    private PillConfig(Corner topLeft, Middle middleLeft, Corner bottomLeft, int fontLevel,
            Wallpaper wallpaper, Map<String, Integer> colors) {
        this.topLeft = topLeft;
        this.middleLeft = middleLeft;
        this.bottomLeft = bottomLeft;
        this.fontLevel = fontLevel;
        this.wallpaper = wallpaper;
        this.colors = colors;
    }

    /** 从远程配置的键值表解析；缺失或非法的值一律回到默认值。 */
    static PillConfig fromMap(Map<String, ?> m) {
        Map<String, Integer> colors = new HashMap<>();
        for (Role r : Role.values()) {
            for (boolean light : new boolean[]{false, true}) {
                Object v = m.get(r.key(light));
                if (v instanceof Integer i) colors.put(r.key(light), i);
            }
        }
        int font = DEFAULT_FONT_LEVEL;
        if (m.get(KEY_FONT_LEVEL) instanceof Integer i) {
            for (int level : FONT_LEVELS) if (level == i) font = i;
        }
        return new PillConfig(
                parse(Corner.class, m.get(KEY_TOP_LEFT), Corner.TIME),
                parse(Middle.class, m.get(KEY_MIDDLE_LEFT), Middle.BATTERY),
                // 设计默认是步数；步数接入前先放日期
                parse(Corner.class, m.get(KEY_BOTTOM_LEFT), Corner.DATE),
                font,
                parse(Wallpaper.class, m.get(KEY_WALLPAPER), Wallpaper.AUTO),
                colors);
    }

    private static <E extends Enum<E>> E parse(Class<E> type, Object v, E fallback) {
        if (!(v instanceof String s)) return fallback;
        for (E e : type.getEnumConstants()) if (e.name().equalsIgnoreCase(s)) return e;
        return fallback;
    }

    /** 某角色在深 / 浅壁纸下的颜色：用户改过的优先，否则默认。 */
    int color(Role role, boolean lightWallpaper) {
        Integer c = colors.get(role.key(lightWallpaper));
        if (c != null) return c;
        return lightWallpaper ? role.light : role.dark;
    }

    /** 三处文字的字号。 */
    float textSize() {
        return Math.round(fontLevel * 1.3f);
    }
}
