package io.github.qiaozhi94.mixflip2pill;

import android.content.ContentResolver;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.util.Log;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Method;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * 第三方输入法适配（system_server）：合上时不再强制切回系统搜狗。
 *
 * <p>HyperOS 的两处强制：
 * <ul>
 *   <li>{@code InputMethodManagerServiceImpl.onDisplayDeviceStateChanged} 投递的回调
 *       （{@code lambda$onDisplayDeviceStateChanged$N}）在合上时把 {@code default_input_method} 改写成搜狗，
 *       展开时再从 {@code internal_screen_input_method_in_flip} 恢复。只跳过这个回调，外层方法照常维护开合状态。</li>
 *   <li>{@code SogouInputMethodSwitcher}：每次开始输入时可能切回搜狗（{@code mayChangeInputMethodLocked}），
 *       并在切换列表里过滤掉其他输入法（{@code filterMethodLocked} / {@code removeMethod} / {@code shouldHideImeSwitcherLocked}）。</li>
 * </ul>
 * 搜狗被停用时，这两处会让外屏没有可用的输入法。
 *
 * <p>兜底：system_server 往 {@code default_input_method} 写一个已停用的输入法时直接拦下（写进去输入法服务也绑定不上，
 * 只会把当前输入法解绑），并记一次调用栈。
 */
final class CoverImeKeep {
    /** 输入法 id 形如 包名/类名；包或组件被停用即视为不可用。 */
    private static boolean isDisabledIme(ContentResolver cr, String id) {
        if (id == null || id.isEmpty()) return false;
        ComponentName cn = ComponentName.unflattenFromString(id);
        if (cn == null) return false;
        try {
            Context ctx = systemContext();
            if (ctx == null) return false;
            PackageManager pm = ctx.getPackageManager();
            int app = pm.getApplicationEnabledSetting(cn.getPackageName());
            int comp = pm.getComponentEnabledSetting(cn);
            return isDisabled(app) || isDisabled(comp);
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean isDisabled(int state) {
        return state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                || state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
                || state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED;
    }

    private static Context systemContext() throws ReflectiveOperationException {
        Class<?> at = Class.forName("android.app.ActivityThread");
        Object thread = at.getMethod("currentActivityThread").invoke(null);
        return thread == null ? null : (Context) at.getMethod("getSystemContext").invoke(thread);
    }

    private static final String TAG = "MF2P.ImeKeep";

    private final XposedInterface x;
    private final BooleanSupplier enabled;

    CoverImeKeep(XposedInterface x, BooleanSupplier enabled) {
        this.x = x;
        this.enabled = enabled;
    }

    void install(ClassLoader cl) {
        int hooks = 0;
        try {
            Class<?> impl = cl.loadClass("com.android.server.inputmethod.InputMethodManagerServiceImpl");
            for (Method m : impl.getDeclaredMethods()) {
                if (m.getName().startsWith("lambda$onDisplayDeviceStateChanged$") && m.getParameterCount() == 0
                        && m.getReturnType() == void.class) {
                    x.hook(m).intercept(chain -> {
                        if (!enabled.getAsBoolean()) return chain.proceed();
                        x.log(Log.INFO, TAG, "skipped forced switch to Sogou on fold state change");
                        return null;
                    });
                    hooks++;
                }
                if (m.getName().equals("showCountdownAlertDialog") && m.getReturnType() == boolean.class) {
                    x.hook(m).intercept(chain -> enabled.getAsBoolean() ? Boolean.FALSE : chain.proceed());
                    hooks++;
                }
            }
        } catch (Throwable t) {
            x.log(Log.ERROR, TAG, "InputMethodManagerServiceImpl hooks failed", t);
        }
        try {
            Class<?> sw = cl.loadClass("com.android.server.inputmethod.SogouInputMethodSwitcher");
            for (Method m : sw.getDeclaredMethods()) {
                switch (m.getName()) {
                    case "mayChangeInputMethodLocked", "shouldHideImeSwitcherLocked" -> {
                        if (m.getReturnType() != boolean.class) continue;
                        x.hook(m).intercept(chain -> enabled.getAsBoolean() ? Boolean.FALSE : chain.proceed());
                        hooks++;
                    }
                    case "filterMethodLocked" -> {
                        if (m.getParameterCount() != 1 || m.getReturnType() != List.class) continue;
                        x.hook(m).intercept(chain -> enabled.getAsBoolean() ? chain.getArg(0) : chain.proceed());
                        hooks++;
                    }
                    case "removeMethod" -> {
                        if (m.getReturnType() != void.class) continue;
                        x.hook(m).intercept(chain -> enabled.getAsBoolean() ? null : chain.proceed());
                        hooks++;
                    }
                    default -> { }
                }
            }
        } catch (Throwable t) {
            x.log(Log.ERROR, TAG, "SogouInputMethodSwitcher hooks failed", t);
        }
        try {
            for (Method m : Settings.Secure.class.getDeclaredMethods()) {
                Class<?>[] p = m.getParameterTypes();
                if (!m.getName().equals("putStringForUser") || p.length < 4 || p[0] != ContentResolver.class
                        || p[1] != String.class || p[2] != String.class) continue;
                x.hook(m).intercept(chain -> {
                    if (enabled.getAsBoolean() && Settings.Secure.DEFAULT_INPUT_METHOD.equals(chain.getArg(1))
                            && chain.getArg(0) instanceof ContentResolver cr && isDisabledIme(cr, (String) chain.getArg(2))) {
                        x.log(Log.WARN, TAG, "blocked writing disabled IME " + chain.getArg(2) + " as default",
                                new Throwable("caller"));
                        return Boolean.FALSE;
                    }
                    return chain.proceed();
                });
                hooks++;
            }
        } catch (Throwable t) {
            x.log(Log.ERROR, TAG, "settings guard failed", t);
        }
        x.log(Log.INFO, TAG, "cover ime keep hooks installed (" + hooks + ")");
    }
}
