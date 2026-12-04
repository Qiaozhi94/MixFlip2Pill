package io.github.qiaozhi94.mixflip2pill;

import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;
import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam;
import io.github.libxposed.api.XposedModuleInterface.SystemServerStartingParam;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 系统服务（system_server）入口：解除外屏「展开到内屏继续操作」拦截。
 *
 * <p>HyperOS 的拦截判断在 {@code AppContinuityRouterImpl}（{@code miui-appcompat.appcontinuity.jar}，
 * 由 services.jar 运行时加载，不在启动类路径上）的 {@code isInterceptList} 与
 * {@code isAppBlockedOnFoldOuter}。系统就绪后经 {@code AppContinuityRouterStub.get()} 拿到实现类再 Hook。
 *
 * <p>日志写进 LSPosed 的模块日志（system_server 的 logcat 缓冲区很小，开机日志很快被冲掉）。
 */
public final class SystemServerEntry extends XposedModule {
    private static final String TAG = "MF2P.System";
    private static final String[] BLOCK_METHODS = {"isInterceptList", "isAppBlockedOnFoldOuter"};

    private volatile boolean allowAll = Features.ALLOW_ALL_COVER_APPS_DEFAULT;
    private volatile boolean fullscreen = Features.COVER_FULLSCREEN_DEFAULT;
    private volatile boolean topGap = Features.COVER_TOP_GAP_DEFAULT;
    private volatile boolean imeAvoidLens = Features.IME_AVOID_LENS_DEFAULT;
    private volatile boolean imeFillBand = Features.IME_FILL_BAND_DEFAULT;
    private volatile boolean imeKeep = Features.COVER_IME_KEEP_DEFAULT;
    private volatile boolean pocketGuard = Features.FOLD_POCKET_GUARD_DEFAULT;
    private volatile int imePortraitDpi = CoverImeArea.PORTRAIT_DPI;
    private volatile int imeBandDpi = CoverImeArea.BAND_DPI;
    private volatile int imeBandAreaTop = CoverImeArea.BAND_AREA_TOP;
    private SharedPreferences prefs;
    // 远程配置只持有监听器的弱引用
    private final SharedPreferences.OnSharedPreferenceChangeListener prefsListener = (sp, key) -> reload();
    private boolean continuityHooked;
    private boolean installed;
    private Object atms;
    private volatile boolean letterboxAppColor = Features.LETTERBOX_APP_COLOR_DEFAULT;
    /** 每个「方法 + 包名」只记一次放行日志，供真机核对功能是否生效。 */
    private final Set<String> loggedUnblocks = ConcurrentHashMap.newKeySet();
    private Field recordPackage;

    @Override
    public void onSystemServerStarting(SystemServerStartingParam param) {
        install(param.getClassLoader(), "onSystemServerStarting");
    }

    /** 部分框架不回调 onSystemServerStarting，而是把系统服务当作包名 android / system 回调。 */
    @Override
    public void onPackageReady(PackageReadyParam param) {
        String pkg = param.getPackageName();
        if (param.isFirstPackage() && ("android".equals(pkg) || "system".equals(pkg))
                && "system_server".equals(android.app.Application.getProcessName())) {
            install(param.getClassLoader(), "onPackageReady(" + pkg + ")");
        }
    }

    private synchronized void install(ClassLoader loader, String via) {
        if (installed) return;
        installed = true;
        log(Log.INFO, TAG, "system server entry via " + via);
        Log.i(TAG, "system server entry via " + via);
        if (!"bixi".equals(Build.DEVICE)) {
            log(Log.WARN, TAG, "unsupported device " + Build.DEVICE + ", no hooks installed");
            return;
        }
        try {
            Class<?> atms = loader.loadClass("com.android.server.wm.ActivityTaskManagerService");
            Method ready = atms.getDeclaredMethod("onSystemReady");
            hook(ready).intercept(chain -> {
                Object result = chain.proceed();
                this.atms = chain.getThisObject();
                onSystemReady(loader);
                return result;
            });
            log(Log.INFO, TAG, "waiting for system ready");
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "system ready hook failed", t);
        }
        // 全屏的 Hook 要在第一个窗口出现前装好；配置在系统就绪前先用默认值
        try {
            new CoverFullscreen(this, () -> fullscreen, () -> fullscreen && topGap).install(loader);
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "cover fullscreen hooks failed", t);
        }
        try {
            new CoverImeArea(this, () -> imeAvoidLens, () -> imeFillBand,
                    () -> imePortraitDpi, () -> imeBandDpi, () -> imeBandAreaTop).install(loader);
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "cover ime area hook failed", t);
        }
        try {
            new ImeCutoutStrip(this, () -> imeAvoidLens, () -> imeFillBand).install(loader);
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "ime cutout strip hook failed", t);
        }
        try {
            new FoldPocketGuard(this, () -> pocketGuard).install(loader);
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "fold pocket guard hook failed", t);
        }
        new CoverImeKeep(this, () -> imeKeep).install(loader);
        new TopActivityReporter(this).install(loader);
    }

    private synchronized void onSystemReady(ClassLoader loader) {
        if (continuityHooked) return;
        continuityHooked = true;
        try {
            prefs = getRemotePreferences(PillConfig.GROUP);
            prefs.registerOnSharedPreferenceChangeListener(prefsListener);
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "remote preferences unavailable, using defaults", t);
        }
        reload();
        try {
            Class<?> stub = loader.loadClass("com.android.server.wm.AppContinuityRouterStub");
            Class<?> activityRecord = loader.loadClass("com.android.server.wm.ActivityRecord");
            Object impl = stub.getMethod("get").invoke(null);
            if (impl == null) {
                log(Log.WARN, TAG, "AppContinuityRouterStub.get() returned null");
                return;
            }
            recordPackage = activityRecord.getField("packageName");
            for (String name : BLOCK_METHODS) {
                Method m = impl.getClass().getDeclaredMethod(name, activityRecord);
                hook(m).intercept(chain -> {
                    Object blocked = chain.proceed();
                    if (!allowAll || !Boolean.TRUE.equals(blocked)) return blocked;
                    noteUnblock(name, chain.getArg(0));
                    return Boolean.FALSE;
                });
            }
            log(Log.INFO, TAG, "cover app interception hooks installed on " + impl.getClass().getName());
            hookNotificationIntercept(impl.getClass().getClassLoader());
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "cover app interception hooks failed", t);
        }
    }

    /**
     * 系统界面点外屏通知前，经 continuity 服务问 {@code isInterceptActivity(ComponentName, String)}，
     * 为真就弹「在内屏查看」。应用既然已允许在外屏打开，这里一并放行。
     */
    private void hookNotificationIntercept(ClassLoader continuityLoader) {
        try {
            Class<?> service = continuityLoader.loadClass("com.android.server.wm.ContinuityManagerService");
            Method m = service.getDeclaredMethod("isInterceptActivity", android.content.ComponentName.class, String.class);
            hook(m).intercept(chain -> {
                Object blocked = chain.proceed();
                if (!allowAll || !Boolean.TRUE.equals(blocked)) return blocked;
                Object component = chain.getArg(0);
                String pkg = component instanceof android.content.ComponentName cn ? cn.getPackageName() : "?";
                if (loggedUnblocks.add("isInterceptActivity/" + pkg)) {
                    log(Log.INFO, TAG, "unblocked " + pkg + " (isInterceptActivity)");
                }
                return Boolean.FALSE;
            });
            log(Log.INFO, TAG, "notification intercept hook installed");
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "notification intercept hook failed", t);
        }
    }

    private boolean letterboxApplied;

    /**
     * 信箱区背景：开 = 跟随应用底色（1 = LETTERBOX_BACKGROUND_APP_COLOR_BACKGROUND），关 = 恢复系统默认。
     * 经 ATMS.mWindowManager 里的 AppCompatConfiguration 设置；系统就绪前 atms 为空，就绪后会再调一次。
     */
    private void applyLetterbox() {
        if (atms == null) return;
        try {
            Object wms = field(atms, "mWindowManager");
            Object config = null;
            for (Class<?> k = wms.getClass(); k != null && config == null; k = k.getSuperclass()) {
                for (Field f : k.getDeclaredFields()) {
                    if (f.getType().getName().equals("com.android.server.wm.AppCompatConfiguration")) {
                        f.setAccessible(true);
                        config = f.get(wms);
                        break;
                    }
                }
            }
            if (config == null) {
                log(Log.WARN, TAG, "AppCompatConfiguration not found");
                return;
            }
            // 这两个方法是包内可见的，要用 getDeclaredMethod
            Method m = letterboxAppColor
                    ? config.getClass().getDeclaredMethod("setLetterboxBackgroundTypeOverride", int.class)
                    : config.getClass().getDeclaredMethod("resetLetterboxBackgroundType");
            m.setAccessible(true);
            if (letterboxAppColor) m.invoke(config, 1);
            else m.invoke(config);
            letterboxApplied = true;
            log(Log.INFO, TAG, "letterbox background " + (letterboxAppColor ? "follows app color" : "reset to default"));
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "letterbox background failed", t);
        }
    }

    private static Object field(Object o, String name) throws ReflectiveOperationException {
        for (Class<?> k = o.getClass(); k != null; k = k.getSuperclass()) {
            try {
                Field f = k.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(o);
            } catch (NoSuchFieldException ignored) {
                // 往父类找
            }
        }
        throw new NoSuchFieldException(name);
    }

    private void noteUnblock(String method, Object record) {
        try {
            String pkg = String.valueOf(recordPackage.get(record));
            if (loggedUnblocks.add(method + "/" + pkg)) log(Log.INFO, TAG, "unblocked " + pkg + " (" + method + ")");
        } catch (Throwable ignored) {
            // 只是日志，取不到包名不影响放行
        }
    }

    private void reload() {
        allowAll = Features.allowAllCoverApps(prefs);
        fullscreen = Features.coverFullscreen(prefs);
        topGap = Features.coverTopGap(prefs);
        imeAvoidLens = Features.imeAvoidLens(prefs);
        imeFillBand = Features.imeFillBand(prefs);
        imeKeep = Features.coverImeKeep(prefs);
        pocketGuard = Features.foldPocketGuard(prefs);
        Verbose.update(prefs);
        imePortraitDpi = Features.imePortraitDpi(prefs);
        imeBandDpi = Features.imeBandDpi(prefs);
        imeBandAreaTop = Features.imeBandAreaTop(prefs);
        boolean lb = Features.letterboxAppColor(prefs);
        if (lb != letterboxAppColor || !letterboxApplied) {
            letterboxAppColor = lb;
            applyLetterbox();
        }
        log(Log.INFO, TAG, "allowAllCoverApps=" + allowAll + " coverFullscreen=" + fullscreen + " coverTopGap=" + topGap
                + " imeAvoidLens=" + imeAvoidLens + " imeFillBand=" + imeFillBand + " imeKeep=" + imeKeep
                + " ime=" + imePortraitDpi + "/" + imeBandDpi + "/" + imeBandAreaTop);
    }
}
