package io.github.qiaozhi94.mixflip2pill;

import android.app.Application;
import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** 设置页进程：尽早注册 LSPosed 服务监听，框架在进程启动时把服务交给本应用。 */
public final class App extends Application {
    private static volatile XposedService service;
    private static final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    @Override
    public void onCreate() {
        super.onCreate();
        XposedServiceHelper.registerListener(new XposedServiceHelper.OnServiceListener() {
            @Override
            public void onServiceBind(XposedService bound) {
                service = bound;
                listeners.forEach(Runnable::run);
            }

            @Override
            public void onServiceDied(XposedService bound) {
                if (service == bound) service = null;
                listeners.forEach(Runnable::run);
            }
        });
    }

    /** LSPosed 服务；模块未在框架里启用时为 null。 */
    static XposedService service() {
        return service;
    }

    static void addListener(Runnable r) {
        listeners.add(r);
    }

    static void removeListener(Runnable r) {
        listeners.remove(r);
    }
}
