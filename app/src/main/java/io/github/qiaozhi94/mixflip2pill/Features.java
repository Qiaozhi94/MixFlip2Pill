package io.github.qiaozhi94.mixflip2pill;

import android.content.SharedPreferences;

/** 功能开关（与药丸设置同在远程配置组 {@link PillConfig#GROUP}）。键名与默认值只在这里定义。 */
final class Features {
    /** 外屏打开所有应用：解除「展开到内屏继续操作」拦截。 */
    static final String ALLOW_ALL_COVER_APPS = "feature.allowAllCoverApps";
    static final boolean ALLOW_ALL_COVER_APPS_DEFAULT = true;

    /** 外屏通知直接打开：不再弹「在内屏查看」。 */
    static final String DIRECT_OPEN_NOTIFICATIONS = "feature.directOpenNotifications";
    static final boolean DIRECT_OPEN_NOTIFICATIONS_DEFAULT = true;

    /** 外屏应用全屏：合上时外屏应用不显示状态栏。 */
    static final String COVER_FULLSCREEN = "feature.coverFullscreen";
    static final boolean COVER_FULLSCREEN_DEFAULT = true;
    /** 应用顶栏去留白：外屏应用顶部的状态栏留白统一为 {@link #COVER_TOP_GAP_PX}（需同时开全屏）。 */
    static final String COVER_TOP_GAP = "feature.coverTopGap";
    static final boolean COVER_TOP_GAP_DEFAULT = true;
    static final int COVER_TOP_GAP_PX = 30;

    /** 输入法：正握（镜头在右下）时键盘只占镜头左侧 810 px。 */
    static final String IME_AVOID_LENS = "feature.imeAvoidLens";
    static final boolean IME_AVOID_LENS_DEFAULT = true;
    /** 输入法：倒置（镜头在左上）时键盘铺满镜头下方 1208 × 664 的横向区域。 */
    static final String IME_FILL_BAND = "feature.imeFillBand";
    static final boolean IME_FILL_BAND_DEFAULT = true;

    /** 第三方输入法适配：合上时不再强制切回系统搜狗，保留用户选的输入法。 */
    static final String COVER_IME_KEEP = "feature.coverImeKeep";
    static final boolean COVER_IME_KEEP_DEFAULT = true;

    private Features() {}

    static boolean allowAllCoverApps(SharedPreferences p) {
        return p == null ? ALLOW_ALL_COVER_APPS_DEFAULT : p.getBoolean(ALLOW_ALL_COVER_APPS, ALLOW_ALL_COVER_APPS_DEFAULT);
    }

    static boolean directOpenNotifications(SharedPreferences p) {
        return p == null ? DIRECT_OPEN_NOTIFICATIONS_DEFAULT
                : p.getBoolean(DIRECT_OPEN_NOTIFICATIONS, DIRECT_OPEN_NOTIFICATIONS_DEFAULT);
    }

    static boolean coverFullscreen(SharedPreferences p) {
        return p == null ? COVER_FULLSCREEN_DEFAULT : p.getBoolean(COVER_FULLSCREEN, COVER_FULLSCREEN_DEFAULT);
    }

    static boolean coverTopGap(SharedPreferences p) {
        return p == null ? COVER_TOP_GAP_DEFAULT : p.getBoolean(COVER_TOP_GAP, COVER_TOP_GAP_DEFAULT);
    }

    static boolean imeAvoidLens(SharedPreferences p) {
        return p == null ? IME_AVOID_LENS_DEFAULT : p.getBoolean(IME_AVOID_LENS, IME_AVOID_LENS_DEFAULT);
    }

    static boolean imeFillBand(SharedPreferences p) {
        return p == null ? IME_FILL_BAND_DEFAULT : p.getBoolean(IME_FILL_BAND, IME_FILL_BAND_DEFAULT);
    }

    static boolean coverImeKeep(SharedPreferences p) {
        return p == null ? COVER_IME_KEEP_DEFAULT : p.getBoolean(COVER_IME_KEEP, COVER_IME_KEEP_DEFAULT);
    }
}
