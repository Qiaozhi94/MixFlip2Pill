package io.github.qiaozhi94.mixflip2pill;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * system_server：前台页面变化时把组件名告诉系统界面（{@link #ACTION}），用于在特定页面上隐藏药丸。
 *
 * <p>Hook {@code ActivityTaskManagerService.setLastResumedActivityUncheckLocked}；只在组件变化时发，
 * 并在后台线程发送，不在 ATMS 的锁里做 IPC。系统界面与 system_server 同为 system uid，接收方用不导出的接收器即可。
 */
final class TopActivityReporter {
    static final String ACTION = "io.github.qiaozhi94.mixflip2pill.TOP_ACTIVITY";
    static final String EXTRA_COMPONENT = "component";
    private static final String TAG = "MF2P.Top";

    private final XposedInterface x;
    private Handler worker;
    private Field activityComponent;
    private volatile String last;

    TopActivityReporter(XposedInterface x) {
        this.x = x;
    }

    void install(ClassLoader cl) {
        try {
            Class<?> atms = cl.loadClass("com.android.server.wm.ActivityTaskManagerService");
            Class<?> ar = cl.loadClass("com.android.server.wm.ActivityRecord");
            activityComponent = ar.getDeclaredField("mActivityComponent");
            activityComponent.setAccessible(true);
            Method m = atms.getDeclaredMethod("setLastResumedActivityUncheckLocked", ar, String.class);
            HandlerThread t = new HandlerThread("MF2P-top");
            t.start();
            worker = new Handler(t.getLooper());
            x.hook(m).intercept(chain -> {
                Object r = chain.proceed();
                try {
                    Object record = chain.getArg(0);
                    ComponentName cn = record == null ? null : (ComponentName) activityComponent.get(record);
                    String flat = cn == null ? "" : cn.flattenToShortString();
                    if (!flat.equals(last)) {
                        last = flat;
                        worker.post(() -> send(flat));
                    }
                } catch (Throwable ignored) {
                    // 只是通知，失败不影响系统
                }
                return r;
            });
            x.log(Log.INFO, TAG, "top activity reporter installed");
        } catch (Throwable t) {
            x.log(Log.ERROR, TAG, "top activity reporter failed", t);
        }
    }

    private static void send(String component) {
        try {
            Class<?> at = Class.forName("android.app.ActivityThread");
            Object thread = at.getMethod("currentActivityThread").invoke(null);
            Context ctx = (Context) at.getMethod("getSystemContext").invoke(thread);
            Intent i = new Intent(ACTION).setPackage("com.android.systemui").putExtra(EXTRA_COMPONENT, component);
            ctx.sendBroadcastAsUser(i, android.os.Process.myUserHandle());
        } catch (Throwable t) {
            Log.w(TAG, "send top activity failed", t);
        }
    }
}
