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

    /** 相机使用中隐藏药丸：外屏用后置镜头取景时，药丸不压在画面上。 */
    static final String CAMERA_HIDE_PILL = "feature.cameraHidePill";
    static final boolean CAMERA_HIDE_PILL_DEFAULT = true;
    /** 防烧屏微移：药丸整体每隔几分钟移动 1 px，在 3 × 3 的范围里循环。 */
    static final String BURN_IN_SHIFT = "feature.burnInShift";
    static final boolean BURN_IN_SHIFT_DEFAULT = true;

    /** 自己围着摄像头做了设计的外屏页面在前台时隐藏药丸（如网易云音乐外屏播放页）。 */
    static final String HIDE_FOR_LENS_AWARE_APPS = "feature.hideForLensAwareApps";
    static final boolean HIDE_FOR_LENS_AWARE_APPS_DEFAULT = true;
    /** 这些页面会自己在镜头周围画东西，药丸叠上去会撞在一起。组件名用 flattenToShortString 的格式。 */
    static final java.util.Set<String> LENS_AWARE_ACTIVITIES = java.util.Set.of(
            "com.netease.cloudmusic/.activity.MiMiniPlayerActivity");

    /**
     * 镜头那一栏（应用被缩进左边 810 后剩下的信箱区）跟随应用底色，而不是系统默认的黑色。
     * 对应 AOSP {@code LETTERBOX_BACKGROUND_APP_COLOR_BACKGROUND}。
     */
    static final String LETTERBOX_APP_COLOR = "feature.letterboxAppColor";
    static final boolean LETTERBOX_APP_COLOR_DEFAULT = true;

    /** 下拉分区：外屏卡片不再抢顶边下拉；倒置时分区和正握一致（右侧 2/3 控制中心，左侧 1/3 通知栏）。 */
    static final String PULL_DOWN_ZONES = "feature.pullDownZones";
    static final boolean PULL_DOWN_ZONES_DEFAULT = true;

    /** 去掉外屏通知栏、控制中心顶部留白（见 {@link ShadeTopTrim}）。 */
    static final String SHADE_TOP_TRIM = "feature.shadeTopTrim";
    static final boolean SHADE_TOP_TRIM_DEFAULT = true;

    /** 外屏桌面空白处双击锁屏（见 {@link DoubleTapLock}）。 */
    static final String DOUBLE_TAP_LOCK = "feature.doubleTapLock";
    static final boolean DOUBLE_TAP_LOCK_DEFAULT = true;

    /** 合盖续屏后的口袋防误触（见 {@link FoldPocketGuard}）。 */
    static final String FOLD_POCKET_GUARD = "feature.foldPocketGuard";
    static final boolean FOLD_POCKET_GUARD_DEFAULT = true;

    /** 隐藏外屏桌面图标下方的应用名称（见 {@link DesktopLabels}），默认关。 */
    static final String HIDE_DESKTOP_LABELS = "feature.hideDesktopLabels";
    static final boolean HIDE_DESKTOP_LABELS_DEFAULT = false;

    /** 外屏桌面可添加任意应用，包括系统黑名单里的（见 {@link LauncherAppsUnlock}），默认关。 */
    static final String LAUNCHER_ALL_APPS = "feature.launcherAllApps";
    static final boolean LAUNCHER_ALL_APPS_DEFAULT = false;

    /** 外屏桌面一屏正好五排图标（见 {@link DesktopFiveRows}），默认关。 */
    static final String DESKTOP_FIVE_ROWS = "feature.desktopFiveRows";
    static final boolean DESKTOP_FIVE_ROWS_DEFAULT = false;

    /** 详细日志：各功能在关键判断处多打日志（见 {@link Verbose}），排查问题时用，默认关。 */
    static final String VERBOSE_LOG = "feature.verboseLog";
    static final boolean VERBOSE_LOG_DEFAULT = false;

    /** 长按药丸打开本模块设置（见 {@link PillTouch}）。 */
    static final String PILL_LONG_PRESS = "feature.pillLongPress";
    static final boolean PILL_LONG_PRESS_DEFAULT = true;

    /** 外屏卡片固定常用应用（见 {@link PinnedAppsCard}）：开关 + 逗号分隔的包名，最多 4 个。 */
    static final String PINNED_APPS_CARD = "feature.pinnedAppsCard";
    static final boolean PINNED_APPS_CARD_DEFAULT = true;
    static final String PINNED_APPS = "feature.pinnedApps";

    /** 外屏键盘微调：正握按键大小（密度，越大按键越大），选项依次为较小 / 标准 / 较大。 */
    static final String IME_PORTRAIT_DPI = "ime.portraitDpi";
    static final int[] IME_PORTRAIT_DPIS = {300, CoverImeArea.PORTRAIT_DPI, 380};
    /** 外屏键盘微调：倒置按键大小。 */
    static final String IME_BAND_DPI = "ime.bandDpi";
    static final int[] IME_BAND_DPIS = {340, CoverImeArea.BAND_DPI, 420};
    /** 外屏键盘微调：倒置键盘高度，按输入法区域顶边取值；标准即键盘顶边贴镜头下沿，再高会压到镜头。 */
    static final String IME_BAND_AREA_TOP = "ime.bandAreaTop";
    static final int[] IME_BAND_AREA_TOPS = {CoverImeArea.BAND_AREA_TOP, 600, 700};

    /**
     * 改变系统行为的开关（「恢复系统默认」一次全部关掉）。只影响药丸自身显示的开关不在其中。
     * 这些改动都只在内存里，关掉即时生效，不留下任何持久的系统设置。
     */
    static final java.util.List<String> SYSTEM_KEYS = java.util.List.of(
            ALLOW_ALL_COVER_APPS, DIRECT_OPEN_NOTIFICATIONS, COVER_FULLSCREEN, COVER_TOP_GAP,
            IME_AVOID_LENS, IME_FILL_BAND, COVER_IME_KEEP, LETTERBOX_APP_COLOR, PULL_DOWN_ZONES, SHADE_TOP_TRIM,
            DOUBLE_TAP_LOCK, FOLD_POCKET_GUARD, HIDE_DESKTOP_LABELS, LAUNCHER_ALL_APPS,
            DESKTOP_FIVE_ROWS);

    /** 系统自带的外屏输入法（合上时 HyperOS 会强制切回它）。 */
    static final String STOCK_COVER_IME_PACKAGE = "com.sohu.inputmethod.sogou.xiaomi";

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

    static boolean cameraHidePill(SharedPreferences p) {
        return p == null ? CAMERA_HIDE_PILL_DEFAULT : p.getBoolean(CAMERA_HIDE_PILL, CAMERA_HIDE_PILL_DEFAULT);
    }

    static boolean burnInShift(SharedPreferences p) {
        return p == null ? BURN_IN_SHIFT_DEFAULT : p.getBoolean(BURN_IN_SHIFT, BURN_IN_SHIFT_DEFAULT);
    }

    static boolean hideForLensAwareApps(SharedPreferences p) {
        return p == null ? HIDE_FOR_LENS_AWARE_APPS_DEFAULT
                : p.getBoolean(HIDE_FOR_LENS_AWARE_APPS, HIDE_FOR_LENS_AWARE_APPS_DEFAULT);
    }

    static boolean letterboxAppColor(SharedPreferences p) {
        return p == null ? LETTERBOX_APP_COLOR_DEFAULT : p.getBoolean(LETTERBOX_APP_COLOR, LETTERBOX_APP_COLOR_DEFAULT);
    }

    static boolean pullDownZones(SharedPreferences p) {
        return p == null ? PULL_DOWN_ZONES_DEFAULT : p.getBoolean(PULL_DOWN_ZONES, PULL_DOWN_ZONES_DEFAULT);
    }

    static boolean shadeTopTrim(SharedPreferences p) {
        return p == null ? SHADE_TOP_TRIM_DEFAULT : p.getBoolean(SHADE_TOP_TRIM, SHADE_TOP_TRIM_DEFAULT);
    }

    static int imePortraitDpi(SharedPreferences p) {
        return p == null ? CoverImeArea.PORTRAIT_DPI : p.getInt(IME_PORTRAIT_DPI, CoverImeArea.PORTRAIT_DPI);
    }

    static int imeBandDpi(SharedPreferences p) {
        return p == null ? CoverImeArea.BAND_DPI : p.getInt(IME_BAND_DPI, CoverImeArea.BAND_DPI);
    }

    static int imeBandAreaTop(SharedPreferences p) {
        return p == null ? CoverImeArea.BAND_AREA_TOP : p.getInt(IME_BAND_AREA_TOP, CoverImeArea.BAND_AREA_TOP);
    }

    /** 功能开关和键盘微调的键（「恢复药丸默认」不清这些）。 */
    static boolean isFeatureKey(String key) {
        return key.startsWith("feature.") || key.startsWith("ime.");
    }

    static boolean doubleTapLock(SharedPreferences p) {
        return p == null ? DOUBLE_TAP_LOCK_DEFAULT : p.getBoolean(DOUBLE_TAP_LOCK, DOUBLE_TAP_LOCK_DEFAULT);
    }

    static boolean foldPocketGuard(SharedPreferences p) {
        return p == null ? FOLD_POCKET_GUARD_DEFAULT : p.getBoolean(FOLD_POCKET_GUARD, FOLD_POCKET_GUARD_DEFAULT);
    }

    /** 卡片上要显示的固定应用；功能关闭时为空。 */
    static java.util.List<String> pinnedApps(SharedPreferences p) {
        if (p == null || !p.getBoolean(PINNED_APPS_CARD, PINNED_APPS_CARD_DEFAULT)) return java.util.List.of();
        return PinnedAppsCard.parse(p.getString(PINNED_APPS, ""));
    }

    static boolean hideDesktopLabels(SharedPreferences p) {
        return p == null ? HIDE_DESKTOP_LABELS_DEFAULT : p.getBoolean(HIDE_DESKTOP_LABELS, HIDE_DESKTOP_LABELS_DEFAULT);
    }

    static boolean launcherAllApps(SharedPreferences p) {
        return p == null ? LAUNCHER_ALL_APPS_DEFAULT : p.getBoolean(LAUNCHER_ALL_APPS, LAUNCHER_ALL_APPS_DEFAULT);
    }

    static boolean desktopFiveRows(SharedPreferences p) {
        return p == null ? DESKTOP_FIVE_ROWS_DEFAULT : p.getBoolean(DESKTOP_FIVE_ROWS, DESKTOP_FIVE_ROWS_DEFAULT);
    }

    static boolean pillLongPress(SharedPreferences p) {
        return p == null ? PILL_LONG_PRESS_DEFAULT : p.getBoolean(PILL_LONG_PRESS, PILL_LONG_PRESS_DEFAULT);
    }

    static boolean verboseLog(SharedPreferences p) {
        return p == null ? VERBOSE_LOG_DEFAULT : p.getBoolean(VERBOSE_LOG, VERBOSE_LOG_DEFAULT);
    }

    static boolean coverImeKeep(SharedPreferences p) {
        return p == null ? COVER_IME_KEEP_DEFAULT : p.getBoolean(COVER_IME_KEEP, COVER_IME_KEEP_DEFAULT);
    }
}
