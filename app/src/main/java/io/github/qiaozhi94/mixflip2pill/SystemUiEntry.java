package io.github.qiaozhi94.mixflip2pill;

import android.app.Application;
import android.app.Instrumentation;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.util.Log;
import java.lang.reflect.Method;
import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam;

/**
 * 系统界面（com.android.systemui）入口：等它的 Application 创建完成后，启动外屏药丸悬浮窗。
 * 只在 MIX Flip 2（bixi）、主用户（user 0）下生效。
 */
public final class SystemUiEntry extends XposedModule {
    private static final String TAG = "MF2P";
    private static final String SYSTEMUI = "com.android.systemui";

    private final Handler main = new Handler(Looper.getMainLooper());
    private PillOverlay overlay;
    /** 系统界面进程里 onPackageReady 会因类加载器更新再回调一次，只在第一次安装 Hook。 */
    private boolean hooked;
    private SharedPreferences prefs;
    private volatile boolean directOpen = Features.DIRECT_OPEN_NOTIFICATIONS_DEFAULT;
    private volatile boolean fullscreen = Features.COVER_FULLSCREEN_DEFAULT;
    private volatile boolean pullZones = Features.PULL_DOWN_ZONES_DEFAULT;
    private volatile boolean shadeTrim = Features.SHADE_TOP_TRIM_DEFAULT;
    private final StatusBarMask mask = new StatusBarMask(() -> fullscreen, main);
    // 远程配置只持有监听器的弱引用
    private final SharedPreferences.OnSharedPreferenceChangeListener prefsListener = (sp, key) -> {
        directOpen = Features.directOpenNotifications(sp);
        fullscreen = Features.coverFullscreen(sp);
        pullZones = Features.pullDownZones(sp);
        shadeTrim = Features.shadeTopTrim(sp);
        Verbose.update(sp);
        mask.refresh();
    };

    @Override
    public void onPackageReady(PackageReadyParam param) {
        if (!param.isFirstPackage() || !SYSTEMUI.equals(param.getPackageName())) return;
        if (!"bixi".equals(Build.DEVICE)) {
            Log.w(TAG, "unsupported device " + Build.DEVICE + ", no hooks installed");
            return;
        }
        // 系统界面在应用分身用户（u999）下还有一个进程，只在主用户里工作
        if (Process.myUid() / 100000 != 0) return;
        if (hooked) return;
        hooked = true;

        prefs = remotePreferences();
        if (prefs != null) {
            directOpen = Features.directOpenNotifications(prefs);
            fullscreen = Features.coverFullscreen(prefs);
            pullZones = Features.pullDownZones(prefs);
            shadeTrim = Features.shadeTopTrim(prefs);
            Verbose.update(prefs);
            prefs.registerOnSharedPreferenceChangeListener(prefsListener);
        }
        NotificationDirectOpen.install(this, param.getClassLoader(), () -> directOpen);
        InvertedPullSplit.install(this, param.getClassLoader(), () -> pullZones);
        ShadeTopTrim.install(this, param.getClassLoader(), () -> shadeTrim);
        try {
            mask.install(this);
        } catch (Throwable t) {
            Log.e(TAG, "status bar mask failed", t);
        }

        try {
            Method onCreate = Instrumentation.class.getDeclaredMethod("callApplicationOnCreate", Application.class);
            hook(onCreate).intercept(chain -> {
                Object result = chain.proceed();
                if (chain.getArg(0) instanceof Application app && overlay == null) {
                    main.post(() -> startOverlay(app));
                }
                return result;
            });
            Log.i(TAG, "systemui hook installed");
        } catch (Throwable t) {
            Log.e(TAG, "systemui hook failed", t);
        }
    }

    private SharedPreferences remotePreferences() {
        try {
            return getRemotePreferences(PillConfig.GROUP);
        } catch (Throwable t) {
            Log.e(TAG, "remote preferences unavailable, using defaults", t);
            return null;
        }
    }

    private void startOverlay(Application app) {
        if (overlay != null) return;
        try {
            overlay = new PillOverlay(app, prefs);
            overlay.start();
            // 外屏桌面识别到双击空白处后发来；只收持有 STATUS_BAR_SERVICE 的发送方（外屏桌面）
            app.registerReceiver(new android.content.BroadcastReceiver() {
                @Override public void onReceive(android.content.Context c, android.content.Intent i) {
                    try {
                        android.os.PowerManager pm = app.getSystemService(android.os.PowerManager.class);
                        pm.getClass().getMethod("goToSleep", long.class).invoke(pm, android.os.SystemClock.uptimeMillis());
                    } catch (Throwable t) {
                        Log.e(TAG, "double-tap lock failed", t);
                    }
                }
            }, new android.content.IntentFilter(DoubleTapLock.ACTION_LOCK), DoubleTapLock.PERMISSION, main,
                    android.content.Context.RECEIVER_EXPORTED);
            // 开合时显示 0 在内外屏之间切换，状态栏遮罩跟着重新判断
            app.getSystemService(android.hardware.display.DisplayManager.class).registerDisplayListener(
                    new android.hardware.display.DisplayManager.DisplayListener() {
                        @Override public void onDisplayAdded(int id) { mask.refresh(); }
                        @Override public void onDisplayRemoved(int id) { mask.refresh(); }
                        @Override public void onDisplayChanged(int id) { mask.refresh(); }
                    }, main);
        } catch (Throwable t) {
            Log.e(TAG, "overlay start failed", t);
        }
    }
}
