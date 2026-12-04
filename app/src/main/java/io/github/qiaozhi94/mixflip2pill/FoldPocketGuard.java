package io.github.qiaozhi94.mixflip2pill;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.BooleanSupplier;

/**
 * 合盖续屏后的口袋防误触（system_server）。
 *
 * <p>合上时 {@code MiuiFlipPolicy.shouldDeviceBeSleep()} 决定外屏怎么办：续屏应用（系统设置「合盖继续使用」里
 * 勾选的）继续显示；否则锁屏并由系统开启口袋模式；再否则息屏。续屏这条路系统不做口袋保护，合上后直接
 * 揣进口袋，外屏亮着会被误触。
 *
 * <p>这里只在续屏时介入：合上后 {@link #WATCH_MS} 内监听背面接近传感器（外屏那一面），连续被遮挡
 * {@link #NEAR_MS} 就息屏锁屏；超时或已息屏即停止监听，不常驻耗电。
 */
final class FoldPocketGuard {
    private static final String TAG = "MF2P.Pocket";
    /** 小米背面接近传感器（xiaomi.sensor.proxmity_back）。 */
    private static final int TYPE_PROXIMITY_BACK = 33171123;
    static final long WATCH_MS = 5000;
    static final long NEAR_MS = 600;

    private final XposedInterface x;
    private final BooleanSupplier enabled;
    private final Handler handler;

    private Field needContinueShowApp;
    private Field needPocketMode;

    private SensorManager sensors;
    private Sensor back;
    private PowerManager power;
    private SensorEventListener listener;
    private long nearSince;

    FoldPocketGuard(XposedInterface x, BooleanSupplier enabled) {
        this.x = x;
        this.enabled = enabled;
        HandlerThread t = new HandlerThread("MF2P-pocket");
        t.start();
        handler = new Handler(t.getLooper());
    }

    void install(ClassLoader cl) throws ReflectiveOperationException {
        Class<?> policy = cl.loadClass("com.android.server.display.MiuiFlipPolicy");
        needContinueShowApp = policy.getDeclaredField("mNeedContinueShowAPP");
        needPocketMode = policy.getDeclaredField("mNeedPocketMode");
        needContinueShowApp.setAccessible(true);
        needPocketMode.setAccessible(true);
        Method m = policy.getDeclaredMethod("shouldDeviceBeSleep");
        x.hook(m).intercept(chain -> {
            Object self = chain.getThisObject();
            Object pocketBefore = safeGet(needPocketMode, self);
            Object r = chain.proceed();
            try {
                // 续屏：不息屏、想续屏，且这次没有走「锁屏 + 系统口袋模式」那条路
                boolean sleep = Boolean.TRUE.equals(r);
                boolean continuing = !sleep && Boolean.TRUE.equals(safeGet(needContinueShowApp, self))
                        && !(Boolean.TRUE.equals(safeGet(needPocketMode, self)) && !Boolean.TRUE.equals(pocketBefore));
                if (continuing && enabled.getAsBoolean()) handler.post(this::startWatching);
            } catch (Throwable t) {
                x.log(Log.ERROR, TAG, "pocket guard check failed", t);
            }
            return r;
        });
        x.log(Log.INFO, TAG, "fold pocket guard hook installed");
    }

    private static Object safeGet(Field f, Object o) {
        try {
            return f.get(o);
        } catch (Throwable t) {
            return null;
        }
    }

    private void startWatching() {
        try {
            if (listener != null) return;
            if (sensors == null) {
                Context ctx = systemContext();
                sensors = ctx.getSystemService(SensorManager.class);
                power = ctx.getSystemService(PowerManager.class);
                back = sensors.getDefaultSensor(TYPE_PROXIMITY_BACK, true);
                if (back == null) back = sensors.getDefaultSensor(TYPE_PROXIMITY_BACK);
            }
            if (back == null) {
                x.log(Log.WARN, TAG, "no back proximity sensor, pocket guard off");
                return;
            }
            nearSince = 0;
            float max = back.getMaximumRange();
            listener = new SensorEventListener() {
                @Override
                public void onSensorChanged(SensorEvent e) {
                    boolean near = e.values.length > 0 && e.values[0] < max;
                    Verbose.log(TAG, "back proximity " + (e.values.length > 0 ? e.values[0] : -1) + " near=" + near);
                    long now = SystemClock.uptimeMillis();
                    if (!near) {
                        nearSince = 0;
                        return;
                    }
                    if (nearSince == 0) {
                        nearSince = now;
                        // 一直遮着时传感器不会再报，到点自己检查一次
                        handler.postDelayed(() -> checkStillNear(), NEAR_MS);
                    }
                }

                @Override
                public void onAccuracyChanged(Sensor s, int accuracy) { }
            };
            sensors.registerListener(listener, back, SensorManager.SENSOR_DELAY_NORMAL, handler);
            handler.postDelayed(this::stopWatching, WATCH_MS);
            x.log(Log.INFO, TAG, "fold with continuity: watching back proximity for " + WATCH_MS + " ms");
        } catch (Throwable t) {
            x.log(Log.ERROR, TAG, "pocket guard start failed", t);
            stopWatching();
        }
    }

    private void checkStillNear() {
        if (listener == null || nearSince == 0) return;
        if (SystemClock.uptimeMillis() - nearSince < NEAR_MS) return;
        try {
            if (power.isInteractive()) {
                power.getClass().getMethod("goToSleep", long.class).invoke(power, SystemClock.uptimeMillis());
                x.log(Log.INFO, TAG, "cover covered after fold, going to sleep");
            }
        } catch (Throwable t) {
            x.log(Log.ERROR, TAG, "pocket guard sleep failed", t);
        }
        stopWatching();
    }

    private void stopWatching() {
        handler.removeCallbacksAndMessages(null);
        if (listener != null && sensors != null) sensors.unregisterListener(listener);
        listener = null;
        nearSince = 0;
    }

    private static Context systemContext() throws ReflectiveOperationException {
        Class<?> at = Class.forName("android.app.ActivityThread");
        Object thread = at.getMethod("currentActivityThread").invoke(null);
        return (Context) at.getMethod("getSystemContext").invoke(thread);
    }
}
