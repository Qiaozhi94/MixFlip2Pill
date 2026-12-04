package io.github.qiaozhi94.mixflip2pill;

import android.content.pm.LauncherActivityInfo;
import android.os.UserHandle;
import android.util.Log;
import io.github.libxposed.api.XposedInterface;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * 外屏桌面可以添加任意应用（外屏桌面 com.miui.fliphome 进程）。
 *
 * <p>外屏桌面的应用列表由 {@code DefaultLauncherApps.addValidAppsToAllAppList} 生成：先排除黑名单
 * （{@code mBlackActivitySet}/{@code mBlackPackageSet}），再只留续屏白名单里的。白名单已因「外屏打开所有应用」
 * 放开，2026-12-04 实测只剩黑名单挡住 4 个系统应用（AI 扫描、Google、文件、联系人）。
 *
 * <p>开关打开时，生成列表那一刻临时清空两个黑名单、生成完立即恢复（别处用到黑名单的逻辑不受影响），并让
 * {@code isPackageCanAddOuterScreen} 对已安装的桌面应用放行。开关变化后在后台重新加载一次应用列表。
 */
final class LauncherAppsUnlock {
    private static final String TAG = "MF2P.Apps";
    private static final String APPS = "com.miui.fliphome.model.DefaultLauncherApps";

    private final BooleanSupplier enabled;
    private Field blackActivities;
    private Field blackPackages;
    private Field installApps;
    private Method reload;
    private volatile WeakReference<Object> instance = new WeakReference<>(null);

    private LauncherAppsUnlock(BooleanSupplier enabled) {
        this.enabled = enabled;
    }

    static LauncherAppsUnlock install(XposedInterface x, ClassLoader cl, BooleanSupplier enabled) {
        LauncherAppsUnlock u = new LauncherAppsUnlock(enabled);
        try {
            Class<?> c = cl.loadClass(APPS);
            u.blackActivities = field(c, "mBlackActivitySet");
            u.blackPackages = field(c, "mBlackPackageSet");
            u.installApps = field(c, "mAllInstallApps");
            u.reload = c.getDeclaredMethod("loadAllInstallApps");
            u.reload.setAccessible(true);
            x.hook(c.getDeclaredMethod("addValidAppsToAllAppList", List.class, UserHandle.class)).intercept(chain -> {
                Object self = chain.getThisObject();
                u.instance = new WeakReference<>(self);
                if (!enabled.getAsBoolean()) return chain.proceed();
                Set<?> acts = (Set<?>) u.blackActivities.get(self);
                Set<?> pkgs = (Set<?>) u.blackPackages.get(self);
                Set<Object> savedActs = new HashSet<>(acts);
                Set<Object> savedPkgs = new HashSet<>(pkgs);
                acts.clear();
                pkgs.clear();
                try {
                    return chain.proceed();
                } finally {
                    restore(acts, savedActs);
                    restore(pkgs, savedPkgs);
                }
            });
            x.hook(c.getDeclaredMethod("isPackageCanAddOuterScreen", String.class, UserHandle.class)).intercept(chain -> {
                Object r = chain.proceed();
                if (Boolean.TRUE.equals(r) || !enabled.getAsBoolean()) return r;
                return u.isInstalled(chain.getThisObject(), (String) chain.getArg(0));
            });
            Log.i(TAG, "launcher apps unlock hook installed");
            return u;
        } catch (Throwable t) {
            Log.e(TAG, "launcher apps unlock hook failed", t);
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static void restore(Set<?> set, Set<Object> saved) {
        ((Set<Object>) set).addAll(saved);
    }

    private boolean isInstalled(Object self, String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        try {
            for (Object v : ((Map<?, ?>) installApps.get(self)).values()) {
                if (v instanceof LauncherActivityInfo i && pkg.equals(i.getComponentName().getPackageName())) return true;
            }
        } catch (Throwable t) {
            Log.w(TAG, "installed check failed", t);
        }
        return false;
    }

    /** 开关变化后重建应用列表（后台线程，桌面下次打开编辑页时生效）。 */
    void reloadApps() {
        Object self = instance.get();
        if (self == null) return;
        new Thread(() -> {
            try {
                reload.invoke(self);
                Log.i(TAG, "cover launcher apps reloaded, unlock=" + enabled.getAsBoolean());
            } catch (Throwable t) {
                Log.e(TAG, "reload cover launcher apps failed", t);
            }
        }, "MF2P-apps").start();
    }

    private static Field field(Class<?> c, String name) throws NoSuchFieldException {
        Field f = c.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }
}
