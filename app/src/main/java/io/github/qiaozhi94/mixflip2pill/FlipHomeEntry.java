package io.github.qiaozhi94.mixflip2pill;

import android.content.SharedPreferences;
import android.os.Build;
import android.os.Process;
import android.util.Log;
import android.view.MotionEvent;
import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam;
import java.lang.reflect.Method;

/**
 * 外屏桌面（com.miui.fliphome）入口：下拉分区、双击空白处锁屏（{@link DoubleTapLock}）、
 * 卡片固定常用应用（{@link PinnedAppsCard}）、隐藏桌面应用名称（{@link DesktopLabels}）、
 * 可添加任意应用（{@link LauncherAppsUnlock}）、一屏五排（{@link DesktopFiveRows}）。
 *
 * <p>系统本来就把外屏下拉分好了区：左侧 1/3 通知栏，右侧 2/3 控制中心。但右上角的原生卡片窗口
 * 用输入监听（{@code WatchOverlayWindow.onInputMonitorEvent}）把「按在卡片顶部状态栏条里」的手势抢走，
 * 转给卡片翻页，于是从卡片顶边往下拉什么也不出来。功能开启时让它不抢，手势回到系统的分区下拉。
 */
public final class FlipHomeEntry extends XposedModule {
    private static final String TAG = "MF2P.Pull";
    private static final String FLIPHOME = "com.miui.fliphome";

    private boolean hooked;
    private SharedPreferences prefs;
    private PinnedAppsCard pinnedCard;
    private DesktopLabels labels;
    private LauncherAppsUnlock appsUnlock;
    private DesktopFiveRows fiveRows;
    // 远程配置只持有监听器的弱引用
    private final SharedPreferences.OnSharedPreferenceChangeListener prefsListener = (sp, key) -> {
        Verbose.update(sp);
        if (pinnedCard != null) pinnedCard.refreshAll();
        if (labels != null) labels.refreshAll();
        if (fiveRows != null) fiveRows.refreshAll();
        if (appsUnlock != null && Features.LAUNCHER_ALL_APPS.equals(key)) appsUnlock.reloadApps();
    };

    @Override
    public void onPackageReady(PackageReadyParam param) {
        if (!param.isFirstPackage() || !FLIPHOME.equals(param.getPackageName())) return;
        if (!"bixi".equals(Build.DEVICE) || Process.myUid() / 100000 != 0 || hooked) return;
        hooked = true;
        try {
            prefs = getRemotePreferences(PillConfig.GROUP);
            Verbose.update(prefs);
        } catch (Throwable t) {
            Log.w(TAG, "remote preferences unavailable, using defaults", t);
        }
        try {
            Method m = param.getClassLoader().loadClass("com.miui.fliphome.widget.WatchOverlayWindow")
                    .getDeclaredMethod("onInputMonitorEvent", MotionEvent.class);
            hook(m).intercept(chain -> Features.pullDownZones(prefs) ? Boolean.FALSE : chain.proceed());
            Log.i(TAG, "pull-down zone hook installed");
        } catch (Throwable t) {
            Log.e(TAG, "pull-down zone hook failed", t);
        }
        DoubleTapLock.install(this, param.getClassLoader(), () -> Features.doubleTapLock(prefs));
        pinnedCard = PinnedAppsCard.install(this, param.getClassLoader(), () -> Features.pinnedApps(prefs));
        labels = DesktopLabels.install(this, param.getClassLoader(), () -> Features.hideDesktopLabels(prefs));
        fiveRows = DesktopFiveRows.install(this, param.getClassLoader(), () -> Features.desktopFiveRows(prefs));
        appsUnlock = LauncherAppsUnlock.install(this, param.getClassLoader(), () -> Features.launcherAllApps(prefs));
        if (prefs != null) prefs.registerOnSharedPreferenceChangeListener(prefsListener);
    }
}
