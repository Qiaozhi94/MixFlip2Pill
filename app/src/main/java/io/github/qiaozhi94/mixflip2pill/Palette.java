package io.github.qiaozhi94.mixflip2pill;

/** 与内容无关的固定配色，以及电量状态的判定。各项内容的颜色见 {@link PillConfig.Role}。 */
final class Palette {
    /** 淡轨道、淡线、竖条底槽的不透明度。 */
    static final float TRACK_ALPHA = 0.22f;
    static final float FAINT_ALPHA = 0.18f;
    static final float BAR_TRACK_ALPHA = 0.16f;

    private Palette() {}

    /** 淡线与 50% 小点的颜色：深色壁纸白、浅色壁纸近黑。 */
    static int ink(boolean light) {
        return light ? 0xFF15181D : 0xFFFFFFFF;
    }

    /** 进度线上小点的底色（与壁纸同色系，让点像是线上的缺口）。 */
    static int mark(boolean light) {
        return light ? 0xFFFFFFFF : 0xFF0C1322;
    }

    /** 电量状态：插电时充电；否则 ≤10% 危险、≤20% 低电量、其余正常。 */
    static PillConfig.Role battery(float level, boolean plugged) {
        if (plugged) return PillConfig.Role.BATTERY_CHARGING;
        int pct = Math.round(level * 100);
        if (pct <= 10) return PillConfig.Role.BATTERY_CRITICAL;
        if (pct <= 20) return PillConfig.Role.BATTERY_LOW;
        return PillConfig.Role.BATTERY_NORMAL;
    }

    static int withAlpha(int color, float alpha) {
        return (Math.round(alpha * 255) << 24) | (color & 0x00FFFFFF);
    }
}
