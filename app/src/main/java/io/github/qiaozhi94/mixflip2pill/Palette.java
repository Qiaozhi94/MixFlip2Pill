package io.github.qiaozhi94.mixflip2pill;

/** 深色壁纸下的默认配色（与 docs/prototype 一致）。浅色壁纸与自定义颜色在设置页完成后接入。 */
final class Palette {
    static final int INK = 0xFFFFFFFF;
    static final int TIME = 0xFFFFFFFF;
    static final int DATE = 0xFFFFFFFF;
    static final int BATTERY_NORMAL = 0xFF4CD38A;
    static final int BATTERY_LOW = 0xFFFFB340;
    static final int BATTERY_CHARGING = 0xFF30D158;
    static final int BATTERY_CRITICAL = 0xFFFF453A;
    /** 进度线小点的底色（深色壁纸）。 */
    static final int MARK = 0xFF0C1322;

    /** 淡轨道、淡线、竖条底槽的不透明度。 */
    static final float TRACK_ALPHA = 0.22f;
    static final float FAINT_ALPHA = 0.18f;
    static final float BAR_TRACK_ALPHA = 0.16f;

    private Palette() {}

    /** 电量颜色：充电时用充电色；否则 ≤10% 危险、≤20% 低电量、其余正常。 */
    static int battery(float level, boolean plugged) {
        if (plugged) return BATTERY_CHARGING;
        int pct = Math.round(level * 100);
        if (pct <= 10) return BATTERY_CRITICAL;
        if (pct <= 20) return BATTERY_LOW;
        return BATTERY_NORMAL;
    }

    static int withAlpha(int color, float alpha) {
        return (Math.round(alpha * 255) << 24) | (color & 0x00FFFFFF);
    }
}
