package io.github.qiaozhi94.mixflip2pill;

import android.app.ActivityOptions;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/**
 * 外屏卡片固定常用应用（外屏桌面 com.miui.fliphome 进程）。
 *
 * <p>外屏卡片里原生的「最近任务」卡（{@code RecentTaskView}，2×2 图标）只能显示最近用过的应用。设了固定应用后，
 * 在这张卡上盖一层自己的 2×2 网格（图标 + 名称），并隐藏原生列表；点图标在外屏（显示 0）打开应用。
 * 没设固定应用或功能关闭时去掉这层，卡片恢复原样。
 */
final class PinnedAppsCard {
    private static final String TAG = "MF2P.Pinned";
    private static final String VIEW = "com.miui.fliphome.widget.ui.RecentTaskView";
    private static final String OVERLAY_TAG = "mf2p-pinned";
    static final int MAX_APPS = 4;
    /** 和原生「最近任务」卡里的图标差不多大（520 dpi 下约 120 px）。 */
    private static final int ICON_DP = 37;

    private final Supplier<List<String>> pinned;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<ViewGroup, Boolean> views = Collections.synchronizedMap(new WeakHashMap<>());
    private Field recycler;
    private Field noData;

    private PinnedAppsCard(Supplier<List<String>> pinned) {
        this.pinned = pinned;
    }

    /** 返回实例，配置变化时调 {@link #refreshAll()}。安装失败返回 null。 */
    static PinnedAppsCard install(XposedInterface x, ClassLoader cl, Supplier<List<String>> pinned) {
        PinnedAppsCard card = new PinnedAppsCard(pinned);
        try {
            Class<?> c = cl.loadClass(VIEW);
            card.recycler = c.getDeclaredField("mRecyclerView");
            card.noData = c.getDeclaredField("mNoDataContainer");
            card.recycler.setAccessible(true);
            card.noData.setAccessible(true);
            Method attached = c.getDeclaredMethod("onAttachedToWindow");
            Method values = c.getDeclaredMethod("checkValues", List.class);
            for (Method m : new Method[]{attached, values}) {
                x.hook(m).intercept(chain -> {
                    Object r = chain.proceed();
                    if (chain.getThisObject() instanceof ViewGroup v) card.apply(v);
                    return r;
                });
            }
            Log.i(TAG, "pinned apps card hook installed");
            return card;
        } catch (Throwable t) {
            Log.e(TAG, "pinned apps card hook failed", t);
            return null;
        }
    }

    void refreshAll() {
        main.post(() -> {
            List<ViewGroup> list;
            synchronized (views) {
                list = new ArrayList<>(views.keySet());
            }
            for (ViewGroup v : list) apply(v);
        });
    }

    private void apply(ViewGroup card) {
        try {
            views.put(card, Boolean.TRUE);
            List<String> apps = pinned.get();
            View old = card.findViewWithTag(OVERLAY_TAG);
            boolean active = !apps.isEmpty();
            setNativeVisible(card, !active);
            if (!active) {
                if (old != null) card.removeView(old);
                return;
            }
            String signature = String.join(",", apps) + "|" + nightMode(card.getContext());
            if (old != null && signature.equals(old.getContentDescription())) {
                old.bringToFront();
                return;
            }
            if (old != null) card.removeView(old);
            Verbose.log(TAG, "pinned grid built: " + apps.size() + " app(s)");
            View grid = buildGrid(card.getContext(), apps);
            grid.setTag(OVERLAY_TAG);
            grid.setContentDescription(signature);
            card.addView(grid, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
        } catch (Throwable t) {
            Log.e(TAG, "apply pinned apps failed", t);
        }
    }

    private void setNativeVisible(ViewGroup card, boolean visible) throws IllegalAccessException {
        int vis = visible ? View.VISIBLE : View.INVISIBLE;
        if (recycler.get(card) instanceof View r && (!visible || r.getVisibility() == View.INVISIBLE)) r.setVisibility(vis);
        if (noData.get(card) instanceof View n && !visible) n.setVisibility(View.INVISIBLE);
    }

    private static boolean nightMode(Context ctx) {
        return (ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    private View buildGrid(Context ctx, List<String> apps) {
        PackageManager pm = ctx.getPackageManager();
        int textColor = nightMode(ctx) ? Color.WHITE : Color.argb(0xDE, 0, 0, 0);
        GridLayout grid = new GridLayout(ctx);
        grid.setColumnCount(2);
        grid.setRowCount(2);
        // 卡片可见区域约 324 × 560 px，比这个视图小一圈，四周留足边距
        int padH = dp(ctx, 14), padV = dp(ctx, 18);
        grid.setPadding(padH, padV, padH, padV);
        for (int i = 0; i < MAX_APPS; i++) {
            LinearLayout cell = new LinearLayout(ctx);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            if (i < apps.size()) {
                String pkg = apps.get(i);
                ImageView icon = new ImageView(ctx);
                TextView label = new TextView(ctx);
                label.setTextColor(textColor);
                label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                label.setSingleLine(true);
                label.setEllipsize(TextUtils.TruncateAt.END);
                label.setGravity(Gravity.CENTER);
                try {
                    icon.setImageDrawable(pm.getApplicationIcon(pkg));
                    label.setText(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
                } catch (PackageManager.NameNotFoundException e) {
                    continue;  // 应用已卸载：空着这一格
                }
                int size = dp(ctx, ICON_DP);
                cell.addView(icon, new LinearLayout.LayoutParams(size, size));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = dp(ctx, 6);
                cell.addView(label, lp);
                cell.setOnClickListener(v -> launch(ctx, pkg));
            }
            GridLayout.LayoutParams glp = new GridLayout.LayoutParams(
                    GridLayout.spec(i / 2, 1f), GridLayout.spec(i % 2, 1f));
            glp.width = 0;
            glp.height = 0;
            grid.addView(cell, glp);
        }
        return grid;
    }

    private static void launch(Context ctx, String pkg) {
        try {
            Intent i = ctx.getPackageManager().getLaunchIntentForPackage(pkg);
            if (i == null) return;
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            ActivityOptions o = ActivityOptions.makeBasic().setLaunchDisplayId(0);
            ctx.startActivity(i, o.toBundle());
        } catch (Throwable t) {
            Log.e(TAG, "launch " + pkg + " failed", t);
        }
    }

    private static int dp(Context ctx, int v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }

    /** 设置里存成逗号分隔的包名；去重、去空、最多 {@link #MAX_APPS} 个。 */
    static List<String> parse(String s) {
        List<String> out = new ArrayList<>();
        if (s == null) return out;
        for (String p : s.split(",")) {
            String t = p.trim();
            if (!t.isEmpty() && !out.contains(t) && out.size() < MAX_APPS) out.add(t);
        }
        return out;
    }
}
