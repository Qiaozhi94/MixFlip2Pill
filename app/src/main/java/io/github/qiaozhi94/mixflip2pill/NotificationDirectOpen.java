package io.github.qiaozhi94.mixflip2pill;

import android.util.Log;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * 系统界面里「外屏点通知弹在内屏查看」的白名单绕过（经小米推送 xmsf 送达的通知走这条路径；
 * 普通应用的通知由系统服务端 isInterceptActivity 决定，见 {@link SystemServerEntry}）。
 *
 * <p>系统界面点通知时检查 {@code NotificationSettingsManager.sINSTANCE.mContinuityPackagesWhiteList.contains(pkg)}。
 * 这里把这个列表换成开关打开时对任何包都返回「包含」的包装；列表会在构造和云端配置更新时被重新赋值，
 * 所以在这两处之后都重新包装一次。
 */
final class NotificationDirectOpen {
    private static final String TAG = "MF2P.Notif";
    private static final String MANAGER = "com.miui.systemui.notification.NotificationSettingsManager";

    private NotificationDirectOpen() {}

    /** 开关打开时 contains 恒为真的白名单。 */
    static final class Whitelist extends ArrayList<String> {
        private final BooleanSupplier enabled;

        Whitelist(Collection<String> original, BooleanSupplier enabled) {
            super(original);
            this.enabled = enabled;
        }

        @Override
        public boolean contains(Object o) {
            return enabled.getAsBoolean() || super.contains(o);
        }
    }

    static void install(XposedInterface xposed, ClassLoader loader, BooleanSupplier enabled) {
        try {
            Class<?> manager = loader.loadClass(MANAGER);
            Field list = manager.getDeclaredField("mContinuityPackagesWhiteList");
            list.setAccessible(true);
            Field instance = manager.getDeclaredField("sINSTANCE");
            instance.setAccessible(true);
            int hooks = 0;
            for (Constructor<?> c : manager.getDeclaredConstructors()) {
                xposed.hook(c).intercept(chain -> {
                    Object r = chain.proceed();
                    wrap(chain.getThisObject(), list, enabled);
                    return r;
                });
                hooks++;
            }
            for (Method m : manager.getDeclaredMethods()) {
                if (m.getName().equals("onCloudDataUpdated") || m.getName().equals("onLocalDataUsed")) {
                    xposed.hook(m).intercept(chain -> {
                        Object r = chain.proceed();
                        wrap(chain.getThisObject(), list, enabled);
                        return r;
                    });
                    hooks++;
                }
            }
            wrap(instance.get(null), list, enabled);
            Log.i(TAG, "notification whitelist bypass installed (" + hooks + " hooks)");
        } catch (Throwable t) {
            Log.e(TAG, "notification whitelist bypass failed", t);
        }
    }

    @SuppressWarnings("unchecked")
    private static void wrap(Object manager, Field list, BooleanSupplier enabled) {
        if (manager == null) return;
        try {
            Object current = list.get(manager);
            if (current instanceof Whitelist) return;
            List<String> original = current instanceof Collection<?> c ? new ArrayList<>((Collection<String>) c) : List.of();
            list.set(manager, new Whitelist(original, enabled));
        } catch (Throwable t) {
            Log.w(TAG, "wrap whitelist failed", t);
        }
    }
}
