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

    @Override
    public void onPackageReady(PackageReadyParam param) {
        if (!param.isFirstPackage() || !SYSTEMUI.equals(param.getPackageName())) return;
        if (!"bixi".equals(Build.DEVICE)) {
            Log.w(TAG, "unsupported device " + Build.DEVICE + ", no hooks installed");
            return;
        }
        // 系统界面在应用分身用户（u999）下还有一个进程，只在主用户里工作
        if (Process.myUid() / 100000 != 0) return;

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
            overlay = new PillOverlay(app, remotePreferences());
            overlay.start();
        } catch (Throwable t) {
            Log.e(TAG, "overlay start failed", t);
        }
    }
}
