package io.github.qiaozhi94.mixflip2pill;

import android.content.SharedPreferences;

/** 功能开关（与药丸设置同在远程配置组 {@link PillConfig#GROUP}）。键名与默认值只在这里定义。 */
final class Features {
    /** 外屏打开所有应用：解除「展开到内屏继续操作」拦截。 */
    static final String ALLOW_ALL_COVER_APPS = "feature.allowAllCoverApps";
    static final boolean ALLOW_ALL_COVER_APPS_DEFAULT = true;

    private Features() {}

    static boolean allowAllCoverApps(SharedPreferences p) {
        return p == null ? ALLOW_ALL_COVER_APPS_DEFAULT : p.getBoolean(ALLOW_ALL_COVER_APPS, ALLOW_ALL_COVER_APPS_DEFAULT);
    }
}
