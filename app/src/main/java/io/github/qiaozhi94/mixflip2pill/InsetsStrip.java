package io.github.qiaozhi94.mixflip2pill;

import android.graphics.Rect;
import android.view.WindowInsets;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * 改写 InsetsState（隐藏 API，经反射）：把顶部状态栏来源压到 topPx 高。
 *
 * <p>除 statusBars 外，贴着顶边、高度不超过 220 px 的 tappableElement / mandatorySystemGestures
 * 来源也一并压低，否则应用按这两类 Insets 仍会留出原来的状态栏高度。topPx ≤ 0 时把来源整个隐藏。
 */
final class InsetsStrip {
    private static final int STATUS = WindowInsets.Type.statusBars();
    private static final int TOP_LIKE = WindowInsets.Type.tappableElement() | WindowInsets.Type.mandatorySystemGestures();
    private static final int TOP_LIKE_MAX_PX = 220;

    private final Constructor<?> stateCopy;
    private final Method sourceSize;
    private final Method sourceAt;
    private final Method addSource;
    private final Constructor<?> sourceCopy;
    private final Method getType;
    private final Method getFrame;
    private final Method isVisible;
    private final Method setFrame;
    private final Method setVisibleFrame;
    private final Method setVisible;

    InsetsStrip() throws ReflectiveOperationException {
        Class<?> state = Class.forName("android.view.InsetsState");
        Class<?> source = Class.forName("android.view.InsetsSource");
        stateCopy = state.getDeclaredConstructor(state, boolean.class);
        sourceSize = state.getDeclaredMethod("sourceSize");
        sourceAt = state.getDeclaredMethod("sourceAt", int.class);
        addSource = state.getDeclaredMethod("addSource", source);
        sourceCopy = source.getDeclaredConstructor(source);
        getType = source.getDeclaredMethod("getType");
        getFrame = source.getDeclaredMethod("getFrame");
        isVisible = source.getDeclaredMethod("isVisible");
        setFrame = source.getDeclaredMethod("setFrame", int.class, int.class, int.class, int.class);
        setVisibleFrame = source.getDeclaredMethod("setVisibleFrame", Rect.class);
        setVisible = source.getDeclaredMethod("setVisible", boolean.class);
    }

    /** 返回改写后的副本，不动原对象（原对象可能是窗口管理内部共享的状态）。 */
    Object copyStripped(Object state, int topPx) throws ReflectiveOperationException {
        Object copy = stateCopy.newInstance(state, true);
        stripInPlace(copy, topPx);
        return copy;
    }

    /** 就地改写；来源对象先复制再替换，避免改到别的窗口共享的来源。 */
    void stripInPlace(Object state, int topPx) throws ReflectiveOperationException {
        if (state == null) return;
        int n = (int) sourceSize.invoke(state);
        List<Object> replaced = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Object src = sourceAt.invoke(state, i);
            int type = (int) getType.invoke(src);
            Rect f = (Rect) getFrame.invoke(src);
            boolean status = (type & STATUS) != 0;
            boolean topLike = (type & TOP_LIKE) != 0 && f.top == 0 && f.bottom > topPx && f.bottom <= TOP_LIKE_MAX_PX;
            if (!status && !topLike) continue;
            Object c = sourceCopy.newInstance(src);
            if (topPx <= 0) {
                setFrame.invoke(c, 0, 0, 0, 0);
                setVisibleFrame.invoke(c, (Object) null);
                setVisible.invoke(c, false);
            } else {
                setFrame.invoke(c, f.left, 0, f.right, topPx);
                boolean visible = (boolean) isVisible.invoke(src);
                setVisibleFrame.invoke(c, visible ? new Rect(f.left, 0, f.right, topPx) : null);
                setVisible.invoke(c, visible);
            }
            replaced.add(c);
        }
        for (Object c : replaced) addSource.invoke(state, c);
    }
}
