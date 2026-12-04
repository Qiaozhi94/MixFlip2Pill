package io.github.qiaozhi94.mixflip2pill;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;
import io.github.libxposed.service.XposedService;
import java.util.ArrayList;
import java.util.List;

/**
 * 模块设置页。四个标签（首页 / 界面 / 功能 / 兼容）沿用 MixFlip2Cover 的结构；
 * 尚未实现的功能也列出来，变淡并标注批次（见 docs/roadmap.md）。
 */
public final class MainActivity extends Activity {
    private static final String SYSTEMUI = "com.android.systemui";
    /** LSPosed 里系统框架（system_server）的作用域名。 */
    private static final String SYSTEM = "system";
    private static final String FLIPHOME = "com.miui.fliphome";
    private static final List<String> REQUIRED_SCOPE = List.of(SYSTEMUI, SYSTEM, FLIPHOME);
    private static final String GITHUB = "https://github.com/Qiaozhi94/MixFlip2Pill";
    private static final String B1 = "第一批", B2 = "第二批", B3 = "第三批", B4 = "第四批";
    private static final String[] TAB_NAMES = {"首页", "界面", "功能", "兼容"};
    private static final Icons.Kind[] TAB_ICONS = {Icons.Kind.HOME, Icons.Kind.PILL, Icons.Kind.SPARKLE, Icons.Kind.SHIELD};

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable serviceChanged = () -> main.post(this::render);
    private final List<PillView> previews = new ArrayList<>();
    private final OnBackInvokedCallback backFromSubpage = () -> {
        subpage = false;
        render();
    };

    private Ui ui;
    private ScrollView scroll;
    private LinearLayout nav;
    private int tab;
    private boolean subpage;
    private boolean backRegistered;
    private Boolean previewLight;
    private FaceDataSource dataSource;
    private FaceData face;

    @Override
    protected void onCreate(Bundle state) {
        ui = new Ui(this);
        setTheme(ui.dark ? android.R.style.Theme_Material_NoActionBar : android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(state);
        if (state != null) {
            tab = state.getInt("tab");
            subpage = state.getBoolean("subpage");
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(ui.bg);
        scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        nav = new LinearLayout(this);
        nav.setBackgroundColor(ui.card);
        nav.setPadding(0, ui.dp(8), 0, ui.dp(8));
        root.addView(nav, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        // 目标 SDK 36 强制全面屏：内容画在系统栏下面，这里按系统栏高度留边
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, 0);
            nav.setPadding(0, ui.dp(8), 0, ui.dp(8) + bars.bottom);
            return WindowInsets.CONSUMED;
        });
        setContentView(root);
        WindowInsetsController c = getWindow().getInsetsController();
        if (c != null && !ui.dark) {
            int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            c.setSystemBarsAppearance(light, light);
        }

        dataSource = new FaceDataSource(this, main, data -> {
            face = data;
            for (PillView p : previews) p.setData(data);
        });
        App.addListener(serviceChanged);
        render();
    }

    @Override
    protected void onStart() {
        super.onStart();
        dataSource.start();
    }

    @Override
    protected void onStop() {
        dataSource.stop();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        App.removeListener(serviceChanged);
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
        out.putBoolean("subpage", subpage);
    }

    // ---------------------------------------------------------------- 状态

    private XposedService service() {
        return App.service();
    }

    /** 设置存在 LSPosed 远程配置里；框架未连接时退回本地存储，只影响预览。 */
    private SharedPreferences prefs() {
        XposedService s = service();
        if (s != null) {
            try {
                return s.getRemotePreferences(PillConfig.GROUP);
            } catch (RuntimeException ignored) {
                // 服务刚断开，下面退回本地
            }
        }
        return getSharedPreferences("pill_local", MODE_PRIVATE);
    }

    private PillConfig config() {
        return PillConfig.fromMap(prefs().getAll());
    }

    private List<String> scope() {
        XposedService s = service();
        if (s == null) return List.of();
        try {
            return new ArrayList<>(s.getScope());
        } catch (RuntimeException e) {
            return List.of();
        }
    }

    private String badge() {
        return service() != null ? "框架就绪" : "未连接";
    }

    private String versionName() {
        try {
            var info = getPackageManager().getPackageInfo(getPackageName(), 0);
            return info.versionName + " (" + info.getLongVersionCode() + ")";
        } catch (Exception e) {
            return "?";
        }
    }

    private void requestScope() {
        XposedService s = service();
        if (s == null) {
            toast("请先在 LSPosed 里启用本模块");
            return;
        }
        try {
            List<String> missing = new ArrayList<>(REQUIRED_SCOPE);
            missing.removeAll(scope());
            if (missing.isEmpty()) missing = REQUIRED_SCOPE;
            s.requestScope(missing, new XposedService.OnScopeEventListener() {
                @Override
                public void onScopeRequestApproved(List<String> approved) {
                    main.post(() -> {
                        toast("已加入作用域，重启手机后生效");
                        render();
                    });
                }

                @Override
                public void onScopeRequestFailed(String message) {
                    main.post(() -> toast("请求失败：" + message));
                }
            });
        } catch (RuntimeException e) {
            toast("请求失败：" + e.getMessage());
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    // ---------------------------------------------------------------- 页面

    private void render() {
        int y = scroll.getScrollY();
        previews.clear();
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(0, 0, 0, ui.dp(24));
        if (subpage) {
            buildPillPage(page);
        } else {
            switch (tab) {
                case 0 -> buildHome(page);
                case 1 -> buildAppearance(page);
                case 2 -> buildFeatures(page);
                default -> buildCompat(page);
            }
        }
        scroll.removeAllViews();
        scroll.addView(page);
        scroll.post(() -> scroll.scrollTo(0, y));
        buildNav();
        updateBack();
        if (face != null) for (PillView p : previews) p.setData(face);
    }

    private void open(int newTab, boolean pill) {
        boolean changed = newTab != tab || pill != subpage;
        tab = newTab;
        subpage = pill;
        render();
        if (changed) scroll.post(() -> scroll.scrollTo(0, 0));
    }

    private void updateBack() {
        OnBackInvokedDispatcher d = getOnBackInvokedDispatcher();
        if (subpage && !backRegistered) {
            d.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, backFromSubpage);
            backRegistered = true;
        } else if (!subpage && backRegistered) {
            d.unregisterOnBackInvokedCallback(backFromSubpage);
            backRegistered = false;
        }
    }

    private void buildNav() {
        nav.removeAllViews();
        for (int i = 0; i < TAB_NAMES.length; i++) {
            final int idx = i;
            boolean on = i == tab;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            ImageView icon = new ImageView(this);
            icon.setImageDrawable(new Icons(TAB_ICONS[i], on ? ui.onBubble : ui.sub));
            icon.setPadding(ui.dp(20), ui.dp(4), ui.dp(20), ui.dp(4));
            if (on) icon.setBackground(Ui.round(ui.bubble, ui.dp(16)));
            item.addView(icon, new LinearLayout.LayoutParams(ui.dp(64), ui.dp(32)));
            TextView label = ui.text(TAB_NAMES[i], 12.5f, on ? ui.title : ui.sub, on);
            label.setPadding(0, ui.dp(4), 0, 0);
            label.setGravity(Gravity.CENTER_HORIZONTAL);
            item.addView(label);
            item.setOnClickListener(v -> open(idx, false));
            nav.addView(item, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
    }

    private PillView preview(boolean light) {
        PillView p = new PillView(this);
        p.setPreview(true);
        p.setConfig(config(), light);
        previews.add(p);
        return p;
    }

    private boolean defaultPreviewLight(PillConfig c) {
        return c.wallpaper == PillConfig.Wallpaper.LIGHT;
    }

    private String pillSummary(PillConfig c) {
        return "左上 " + Catalog.label(Catalog.CORNERS, c.topLeft.name())
                + " · 左中 " + Catalog.label(Catalog.MIDDLES, c.middleLeft.name())
                + " · 左下 " + Catalog.label(Catalog.CORNERS, c.bottomLeft.name());
    }

    // ---- 首页

    private void buildHome(LinearLayout page) {
        page.addView(ui.header("MixFlip2Pill", "小米 MIX Flip 2 · HyperOS 外屏增强", badge()));
        XposedService s = service();
        List<String> scope = scope();
        boolean scoped = scope.containsAll(REQUIRED_SCOPE);
        PillConfig c = config();

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setBackground(Ui.round(ui.hero, ui.dp(28)));
        hero.setPadding(ui.dp(20), ui.dp(20), ui.dp(20), ui.dp(20));
        LinearLayout top = new LinearLayout(this);
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        String status = s == null ? "框架未连接" : scoped ? "运行正常" : "缺少作用域";
        info.addView(ui.text(status, 26, s != null && scoped ? ui.title : ui.warn, true));
        String meta = "v" + versionName() + " · "
                + (s == null ? "LSPosed 未启用本模块" : s.getFrameworkName() + " " + s.getFrameworkVersion())
                + " · " + scope.size() + " 个作用域";
        TextView metaView = ui.text(meta, 14, ui.sub, false);
        metaView.setPadding(0, ui.dp(6), 0, 0);
        info.addView(metaView);
        String desc = s == null ? "在 LSPosed 管理器里启用本模块，并勾选「系统界面」「系统框架」「外屏桌面」作用域。"
                : scoped ? "外屏药丸已生效，改设置后外屏立即刷新。"
                : "需要「系统界面」「系统框架」「外屏桌面」三个作用域。";
        TextView descView = ui.text(desc, 14, ui.sub, false);
        descView.setPadding(0, ui.dp(10), ui.dp(8), 0);
        info.addView(descView);
        top.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        FrameLayout pv = new FrameLayout(this);
        pv.setBackground(Ui.round(ui.card, ui.dp(14)));
        pv.setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4));
        pv.addView(preview(defaultPreviewLight(c)), new FrameLayout.LayoutParams(ui.dp(64), ViewGroup.LayoutParams.WRAP_CONTENT));
        top.addView(pv);
        hero.addView(top);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setPadding(0, ui.dp(18), 0, 0);
        TextView fullscreen = ui.primaryButton("✦ 一键全屏", v -> enableFullscreenSet());
        buttons.addView(fullscreen, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView fix = ui.text(scoped ? "作用域已齐全" : "补齐作用域", 15, ui.onBubble, true);
        fix.setBackground(Ui.round(ui.card, ui.dp(26)));
        fix.setGravity(Gravity.CENTER);
        fix.setPadding(ui.dp(16), ui.dp(13), ui.dp(16), ui.dp(13));
        fix.setOnClickListener(v -> {
            if (scoped) toast("「系统界面」「系统框架」「外屏桌面」都已在作用域内");
            else requestScope();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        lp.leftMargin = ui.dp(10);
        buttons.addView(fix, lp);
        hero.addView(buttons);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.setMargins(ui.dp(14), ui.dp(4), ui.dp(14), 0);
        page.addView(hero, hlp);

        page.addView(ui.section("模块状态总览"));
        LinearLayout g = ui.group();
        g.addView(ui.row(Icons.Kind.PILL, "药丸与文字", pillSummary(c), null, ui.pillButton("前往", v -> open(1, true))));
        g.addView(ui.row(Icons.Kind.FULLSCREEN, "全屏与功能增强", "全屏去留白 · 应用与通知直开 · 合盖续屏", null,
                ui.pillButton("前往", v -> open(2, false))));
        g.addView(ui.row(Icons.Kind.KEYBOARD, "输入法", "正握避开镜头 · 倒置铺满镜头下方 · 按键大小微调", null,
                ui.pillButton("前往", v -> open(2, false))));
        g.addView(ui.row(Icons.Kind.GRID, "卡片固定常用应用", "外屏卡片「最近任务」改为固定应用，最多 4 个", null,
                ui.pillButton("选择", v -> pickPinnedApps())));
        g.addView(ui.row(Icons.Kind.SHIELD, "作用域与系统维护", "当前共启用 " + scope.size() + " 个作用域", null,
                ui.pillButton("管理", v -> open(3, false))));
        ui.finishGroup(g);
        page.addView(g);
    }

    // ---- 界面

    private void buildAppearance(LinearLayout page) {
        page.addView(ui.header("界面", "药丸、卡片与桌面样式", badge()));
        PillConfig c = config();

        page.addView(ui.section("药丸"));
        LinearLayout g = ui.group();
        g.addView(ui.row(Icons.Kind.PILL, "药丸与文字", pillSummary(c), null, ui.pillButton("前往", v -> open(1, true))));
        g.addView(ui.row(Icons.Kind.SPARKLE, "长按药丸打开设置", "在外屏长按药丸线条处打开本设置页；其余位置的触摸照常穿透", null,
                featureToggle(Features.PILL_LONG_PRESS, Features.PILL_LONG_PRESS_DEFAULT)));
        g.addView(ui.row(Icons.Kind.ROTATE, "防烧屏微移", "药丸整体每 3 分钟移动 1 px，在 3 × 3 的范围里循环", null,
                featureToggle(Features.BURN_IN_SHIFT, Features.BURN_IN_SHIFT_DEFAULT)));
        ui.finishGroup(g);
        page.addView(g);

        page.addView(ui.section("卡片与桌面"));
        g = ui.group();
        g.addView(ui.row(Icons.Kind.CARD, "卡片高度", "填满 545 · 方形 356；只改高度，不动卡片内容", B2, ui.pillButton("选择", null)));
        g.addView(ui.row(Icons.Kind.GRID, "隐藏桌面应用名称", "外屏桌面只显示图标，图标位置不变", null,
                featureToggle(Features.HIDE_DESKTOP_LABELS, Features.HIDE_DESKTOP_LABELS_DEFAULT)));
        g.addView(ui.row(Icons.Kind.LAYERS, "解锁外屏桌面全部应用", "外屏桌面编辑页可添加系统挡掉的应用（如联系人、文件、Google、AI 扫描）", null,
                featureToggle(Features.LAUNCHER_ALL_APPS, Features.LAUNCHER_ALL_APPS_DEFAULT)));
        g.addView(ui.row(Icons.Kind.LOCK, "外屏空白处双击锁屏", "在外屏桌面空白处双击，立即息屏锁屏；图标、文件夹、卡片上的双击不受影响", null,
                featureToggle(Features.DOUBLE_TAP_LOCK, Features.DOUBLE_TAP_LOCK_DEFAULT)));
        g.addView(ui.row(Icons.Kind.GRID, "桌面图标五排", "外屏桌面一屏正好五排、上下留白相等，图标略缩小", null,
                featureToggle(Features.DESKTOP_FIVE_ROWS, Features.DESKTOP_FIVE_ROWS_DEFAULT)));
        ui.finishGroup(g);
        page.addView(g);

        page.addView(ui.section("小组件"));
        g = ui.group();
        g.addView(ui.row(Icons.Kind.GRID, "卡片固定常用应用", "外屏卡片里的「最近任务」改为显示下面选的应用；没选时仍是最近任务", null,
                featureToggle(Features.PINNED_APPS_CARD, Features.PINNED_APPS_CARD_DEFAULT)));
        g.addView(ui.row(Icons.Kind.SPARKLE, "选择固定应用（最多 4 个）", pinnedSummary(), null,
                ui.pillButton("选择", v -> pickPinnedApps())));
        g.addView(ui.row(Icons.Kind.GRID, "四宫格快捷按键组件", "2×2 外屏组件：主页键、任务键、锁屏键、返回键及自定义快捷功能", B4, ui.toggle(false)));
        g.addView(ui.row(Icons.Kind.SPARKLE, "自定义四宫格功能", "主页键 · 任务键 · 锁屏键 · 返回键", B4, ui.pillButton("选择", null)));
        ui.finishGroup(g);
        page.addView(g);

        page.addView(ui.section("手势与握持"));
        g = ui.group();
        g.addView(ui.row(Icons.Kind.GESTURE, "下拉分区", "从卡片顶边也能下拉；正握倒置都是右侧 2/3 控制中心、左侧 1/3 通知栏；需「外屏桌面」作用域", null,
                featureToggle(Features.PULL_DOWN_ZONES, Features.PULL_DOWN_ZONES_DEFAULT)));
        g.addView(ui.row(Icons.Kind.FULLSCREEN, "去掉通知栏顶部留白", "外屏通知栏和控制中心整体上移 65 px，顶部不再空一条", null,
                featureToggle(Features.SHADE_TOP_TRIM, Features.SHADE_TOP_TRIM_DEFAULT)));
        g.addView(ui.row(Icons.Kind.ROTATE, "倒置握持时整体跟随旋转", "药丸、卡片、下拉手势随屏幕转 180°", B2, ui.toggle(false)));
        g.addView(ui.row(Icons.Kind.PILL, "围着镜头设计的页面上隐藏药丸", "如网易云音乐外屏播放页：页面自己在镜头周围画了内容，药丸让开", null,
                featureToggle(Features.HIDE_FOR_LENS_AWARE_APPS, Features.HIDE_FOR_LENS_AWARE_APPS_DEFAULT)));
        g.addView(ui.row(Icons.Kind.CAMERA, "相机使用中隐藏药丸", "外屏用后置镜头取景时药丸不压在画面上，用完恢复", null,
                featureToggle(Features.CAMERA_HIDE_PILL, Features.CAMERA_HIDE_PILL_DEFAULT)));
        ui.finishGroup(g);
        page.addView(g);
    }

    // ---- 功能

    private void buildFeatures(LinearLayout page) {
        page.addView(ui.header("功能", "全屏显示、限制解除与输入法适配", badge()));

        page.addView(ui.section("全屏与去留白"));
        LinearLayout g = ui.group();
        g.addView(ui.row(Icons.Kind.FULLSCREEN, "外屏应用全屏", "合上时外屏应用不显示状态栏，展开内屏自动恢复；已打开的应用需重开", null,
                featureToggle(Features.COVER_FULLSCREEN, Features.COVER_FULLSCREEN_DEFAULT)));
        g.addView(ui.row(Icons.Kind.SPARKLE, "应用顶栏去留白", "外屏应用顶部留白统一为 30 px（需同时开全屏）；原生适配外屏的页面不改", null,
                featureToggle(Features.COVER_TOP_GAP, Features.COVER_TOP_GAP_DEFAULT)));
        g.addView(ui.row(Icons.Kind.PALETTE, "镜头栏跟随应用底色", "应用缩在左侧时，右边镜头那一栏用应用的底色填充，而不是黑色", null,
                featureToggle(Features.LETTERBOX_APP_COLOR, Features.LETTERBOX_APP_COLOR_DEFAULT)));
        g.addView(ui.row(Icons.Kind.SPARKLE, "一键开启全屏去留白", "同时开启外屏全屏、顶栏去留白与外屏打开所有应用", null,
                ui.pillButton("开启", v -> enableFullscreenSet())));
        ui.finishGroup(g);
        page.addView(g);

        page.addView(ui.section("应用与通知限制解除"));
        g = ui.group();
        g.addView(ui.row(Icons.Kind.GRID, "外屏打开所有应用", "解除「展开到内屏继续操作」限制，设置等应用可直接在外屏打开；需「系统框架」作用域",
                null, featureToggle(Features.ALLOW_ALL_COVER_APPS, Features.ALLOW_ALL_COVER_APPS_DEFAULT)));
        g.addView(ui.row(Icons.Kind.DOC, "外屏通知直接打开", "点击通知不再弹「在内屏查看」，直接在外屏打开；普通应用的通知随上一项一起放行",
                null, featureToggle(Features.DIRECT_OPEN_NOTIFICATIONS, Features.DIRECT_OPEN_NOTIFICATIONS_DEFAULT)));
        ui.finishGroup(g);
        page.addView(g);

        page.addView(ui.section("合盖无缝续屏"));
        g = ui.group();
        g.addView(ui.row(Icons.Kind.LAYERS, "合盖继续使用的应用", "系统自带：在系统设置里勾选合上后继续在外屏显示的应用", null,
                ui.pillButton("打开", v -> openContinuitySettings())));
        g.addView(ui.row(Icons.Kind.SHIELD, "合盖口袋防误触保护", "合盖续屏后 5 秒内检测背面接近传感器，放进口袋或被遮挡就息屏锁屏", null,
                featureToggle(Features.FOLD_POCKET_GUARD, Features.FOLD_POCKET_GUARD_DEFAULT)));
        ui.finishGroup(g);
        page.addView(g);

        page.addView(ui.section("输入法"));
        g = ui.group();
        g.addView(ui.row(Icons.Kind.KEYBOARD, "正握时避开右下镜头", "键盘只占镜头左侧 810 px 宽；下次弹出键盘或转屏时生效", null,
                featureToggle(Features.IME_AVOID_LENS, Features.IME_AVOID_LENS_DEFAULT)));
        g.addView(ui.row(Icons.Kind.ROTATE, "倒置时铺满镜头下方", "倒置握持时键盘铺满镜头下方 1208 × 664 的横向区域", null,
                featureToggle(Features.IME_FILL_BAND, Features.IME_FILL_BAND_DEFAULT)));
        g.addView(imeSegment("正握按键大小", "键盘在镜头左侧时的按键大小", Features.IME_PORTRAIT_DPI,
                Features.IME_PORTRAIT_DPIS, CoverImeArea.PORTRAIT_DPI));
        g.addView(imeSegment("倒置按键大小", "键盘铺在镜头下方时的按键大小", Features.IME_BAND_DPI,
                Features.IME_BAND_DPIS, CoverImeArea.BAND_DPI));
        g.addView(segmentRow(Icons.Kind.KEYBOARD, "倒置键盘高度", "标准即顶边贴住镜头下沿，再高会压到镜头；转屏或开合后生效",
                new String[]{"标准", "矮一点", "再矮些"}, indexOf(Features.IME_BAND_AREA_TOPS,
                        prefs().getInt(Features.IME_BAND_AREA_TOP, CoverImeArea.BAND_AREA_TOP)),
                i -> prefs().edit().putInt(Features.IME_BAND_AREA_TOP, Features.IME_BAND_AREA_TOPS[i]).apply()));
        g.addView(ui.row(Icons.Kind.CARD, "键盘与卡片", "正握时键盘在镜头左侧、不碰卡片；倒置时键盘盖在卡片上方并接收触摸，无需单独隐藏", null, null));
        g.addView(ui.row(Icons.Kind.KEYBOARD, "第三方输入法适配", "合上时不再强制切回系统搜狗，外屏继续用你选的输入法（如谷歌键盘）", null,
                featureToggle(Features.COVER_IME_KEEP, Features.COVER_IME_KEEP_DEFAULT)));
        ui.finishGroup(g);
        page.addView(g);
    }

    // ---- 兼容

    private void buildCompat(LinearLayout page) {
        page.addView(ui.header("兼容", "作用域维护、系统恢复与关于", badge()));
        List<String> scope = scope();
        boolean scoped = scope.containsAll(REQUIRED_SCOPE);

        page.addView(ui.section("分应用外屏规则"));
        LinearLayout g = ui.group();
        g.addView(ui.row(Icons.Kind.GRID, "单应用覆盖规则", "为任意应用单独设置留白、宽度与缩放", B3, ui.pillButton("管理", null)));
        g.addView(ui.row(Icons.Kind.LINK, "规则 JSON 分享与导入", "导出、复制、分享或粘贴导入分应用规则", B3, ui.pillButton("选择", null)));
        ui.finishGroup(g);
        page.addView(g);

        page.addView(ui.section("作用域维护"));
        g = ui.group();
        String scopeText = service() == null ? "框架未连接" : scope.isEmpty() ? "未启用任何作用域" : String.join("、", scope);
        g.addView(ui.row(Icons.Kind.SHIELD, "当前作用域", scopeText, null,
                scoped ? null : ui.pillButton("补齐", v -> requestScope())));
        g.addView(ui.row(Icons.Kind.SPARKLE, "深度兼容应用", "微信、QQ、美团等专项适配，按需加入作用域", B3, ui.pillButton("筛选", null)));
        g.addView(ui.row(Icons.Kind.LAYERS, "扩展应用作用域", "按需勾选需深度适配的应用加入 LSPosed 作用域", B3, ui.pillButton("管理", null)));
        g.addView(ui.row(Icons.Kind.RESTORE, "重置核心作用域", "移除额外加入的应用，只保留系统界面、系统框架、外屏桌面", null,
                ui.pillButton("重置", v -> resetScope())));
        ui.finishGroup(g);
        page.addView(g);

        page.addView(ui.section("高级"));
        g = ui.group();
        g.addView(ui.row(Icons.Kind.DOC, "详细日志", "各功能在关键判断处多输出日志（标签 MF2P），仅在排查问题时开启", null,
                featureToggle(Features.VERBOSE_LOG, Features.VERBOSE_LOG_DEFAULT)));
        g.addView(ui.row(Icons.Kind.DOC, "查看与导出诊断信息", "汇总机型、版本、作用域与各项开关，个人选择只记数量", null,
                ui.pillButton("查看", v -> showDiagnostics())));
        g.addView(ui.row(Icons.Kind.RESTORE, "重置本模块设置", "清除本模块的全部设置，药丸样式和功能开关回到默认", null,
                ui.pillButton("恢复", v -> confirm("重置本模块设置？", "药丸的内容、颜色、字号、壁纸深浅和各项功能开关都会回到默认。", this::resetAll))));
        g.addView(ui.row(Icons.Kind.RESTORE, "恢复系统默认", "关掉全部系统增强，即时生效，药丸保留", null,
                ui.pillButton("恢复", v -> confirm("恢复系统默认？", restoreSystemMessage(), this::restoreSystem))));
        g.addView(ui.row(Icons.Kind.SHIELD, "安全卸载", "卸载前的检查与步骤", null,
                ui.pillButton("查看", v -> showUninstallGuide())));
        g.addView(ui.row(Icons.Kind.TERMINAL, "手动恢复命令", "模块停用后外屏没有键盘时，用 adb 恢复系统输入法", null,
                ui.pillButton("查看", v -> showRecoveryCommands())));
        ui.finishGroup(g);
        page.addView(g);

        page.addView(ui.section("关于"));
        g = ui.group();
        g.addView(ui.row(Icons.Kind.SHIELD, "适配机型与系统", "小米 MIX Flip 2 (bixi) · Android " + Build.VERSION.RELEASE, null, null));
        g.addView(ui.row(Icons.Kind.INFO, "版本", versionName(), null, null));
        g.addView(ui.row(Icons.Kind.LINK, "GitHub", GITHUB, null, ui.pillButton("打开", v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB)));
            } catch (RuntimeException e) {
                toast("没有可以打开链接的应用");
            }
        })));
        g.addView(ui.row(Icons.Kind.DOC, "开源许可", "GNU General Public License v3.0 (GPL-3.0)", null, null));
        ui.finishGroup(g);
        page.addView(g);
    }

    /** 绑定到远程配置的开关：改动立即写入，系统服务端监听后生效。 */
    private android.widget.Switch featureToggle(String key, boolean def) {
        android.widget.Switch s = ui.toggle(prefs().getBoolean(key, def));
        if (service() == null) {
            // 没连上框架时写进去的只是本地存储，系统端收不到；不让改，免得看起来生效了
            s.setEnabled(false);
            s.setAlpha(0.45f);
            s.setOnClickListener(null);
            return s;
        }
        s.setOnCheckedChangeListener((v, on) -> prefs().edit().putBoolean(key, on).apply());
        return s;
    }

    private void enableFullscreenSet() {
        if (service() == null) {
            toast("框架未连接，设置不会生效");
            return;
        }
        prefs().edit()
                .putBoolean(Features.COVER_FULLSCREEN, true)
                .putBoolean(Features.COVER_TOP_GAP, true)
                .putBoolean(Features.ALLOW_ALL_COVER_APPS, true)
                .apply();
        toast("已开启；已打开的外屏应用需重开生效");
        render();
    }

    private void resetAll() {
        prefs().edit().clear().apply();
        previewLight = null;
        toast("已重置本模块设置");
        render();
    }

    private View imeSegment(String title, String desc, String key, int[] values, int def) {
        return segmentRow(Icons.Kind.KEYBOARD, title, desc + "；转屏或开合后生效",
                new String[]{"较小", "标准", "较大"}, indexOf(values, prefs().getInt(key, def)),
                i -> prefs().edit().putInt(key, values[i]).apply());
    }

    private String pinnedSummary() {
        List<String> pkgs = PinnedAppsCard.parse(prefs().getString(Features.PINNED_APPS, ""));
        if (pkgs.isEmpty()) return "未设置，卡片显示最近任务";
        List<String> names = new ArrayList<>();
        for (String p : pkgs) names.add(appLabel(p));
        return String.join(" · ", names);
    }

    private String appLabel(String pkg) {
        try {
            return getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0)).toString();
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    /** 列出桌面上的应用，按勾选顺序存最多 4 个。 */
    private void pickPinnedApps() {
        if (service() == null) {
            toast("框架未连接，设置不会生效");
            return;
        }
        android.content.pm.PackageManager pm = getPackageManager();
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<String> pkgs = new ArrayList<>();
        for (android.content.pm.ResolveInfo ri : pm.queryIntentActivities(launcher, 0)) {
            String p = ri.activityInfo.packageName;
            if (!pkgs.contains(p) && !p.equals(getPackageName())) pkgs.add(p);
        }
        java.text.Collator collator = java.text.Collator.getInstance(java.util.Locale.CHINA);
        pkgs.sort((a, b) -> collator.compare(appLabel(a), appLabel(b)));
        List<String> chosen = new ArrayList<>(PinnedAppsCard.parse(prefs().getString(Features.PINNED_APPS, "")));
        chosen.retainAll(pkgs);
        String[] labels = new String[pkgs.size()];
        boolean[] checked = new boolean[pkgs.size()];
        for (int i = 0; i < pkgs.size(); i++) {
            labels[i] = appLabel(pkgs.get(i));
            checked[i] = chosen.contains(pkgs.get(i));
        }
        AlertDialog d = new AlertDialog.Builder(this, ui.dark ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
                .setTitle("选择固定应用（最多 " + PinnedAppsCard.MAX_APPS + " 个）")
                .setMultiChoiceItems(labels, checked, null)
                .setNegativeButton("取消", null)
                .setNeutralButton("清空", (dd, w) -> {
                    prefs().edit().putString(Features.PINNED_APPS, "").apply();
                    render();
                })
                .setPositiveButton("确定", (dd, w) -> {
                    prefs().edit().putString(Features.PINNED_APPS, String.join(",", chosen)).apply();
                    render();
                })
                .create();
        d.setOnShowListener(x -> d.getListView().setOnItemClickListener((parent, view, pos, id) -> {
            String p = pkgs.get(pos);
            boolean on = d.getListView().isItemChecked(pos);
            if (on && chosen.size() >= PinnedAppsCard.MAX_APPS) {
                d.getListView().setItemChecked(pos, false);
                toast("最多 " + PinnedAppsCard.MAX_APPS + " 个");
                return;
            }
            if (on) {
                if (!chosen.contains(p)) chosen.add(p);
            } else {
                chosen.remove(p);
            }
        }));
        d.show();
    }

    /** 作用域里除核心三项以外的应用，确认后移除。 */
    private void resetScope() {
        XposedService s = service();
        if (s == null) {
            toast("框架未连接");
            return;
        }
        List<String> extra = new ArrayList<>(scope());
        extra.removeAll(REQUIRED_SCOPE);
        if (extra.isEmpty()) {
            toast("当前只有核心作用域，无需重置");
            return;
        }
        List<String> names = new ArrayList<>();
        for (String p : extra) names.add(appLabel(p));
        confirm("移除 " + extra.size() + " 个额外作用域？", String.join("、", names) + "\n\n重启手机后完全生效。", () -> {
            try {
                s.removeScope(extra);
                toast("已移除，重启手机后生效");
            } catch (RuntimeException e) {
                toast("移除失败：" + e.getMessage());
            }
            render();
        });
    }

    private void showDiagnostics() {
        java.util.Map<String, String> env = new java.util.LinkedHashMap<>();
        env.put("时间", java.text.DateFormat.getDateTimeInstance().format(new java.util.Date()));
        env.put("机型", Build.MANUFACTURER + " " + Build.MODEL + " (" + Build.DEVICE + ")");
        env.put("系统", "Android " + Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ") · " + Build.DISPLAY);
        env.put("HyperOS", systemProperty("ro.mi.os.version.name") + " " + systemProperty("ro.mi.os.version.incremental"));
        env.put("模块", versionName());
        XposedService s = service();
        env.put("框架", s == null ? "未连接" : s.getFrameworkName() + " " + s.getFrameworkVersion()
                + " (API " + s.getApiVersion() + ")");
        String ime = android.provider.Settings.Secure.getString(getContentResolver(),
                android.provider.Settings.Secure.DEFAULT_INPUT_METHOD);
        env.put("默认输入法", ime == null ? "?" : ime);
        env.put("系统外屏输入法（搜狗）", stockCoverImeDisabled() ? "已停用" : "未停用");
        String report = Diagnostics.report(env, scope(), REQUIRED_SCOPE, prefs().getAll());
        TextView text = new TextView(this);
        text.setText(report);
        text.setTextIsSelectable(true);
        text.setTextSize(12);
        text.setTextColor(ui.title);
        text.setPadding(ui.dp(20), ui.dp(8), ui.dp(20), ui.dp(8));
        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(text);
        new AlertDialog.Builder(this, ui.dark ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
                .setTitle("诊断信息")
                .setView(scrollView)
                .setNegativeButton("关闭", null)
                .setNeutralButton("分享", (d, w) -> {
                    Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_SUBJECT, "MixFlip2Pill 诊断信息").putExtra(Intent.EXTRA_TEXT, report);
                    try {
                        startActivity(Intent.createChooser(send, "分享诊断信息"));
                    } catch (RuntimeException e) {
                        toast("没有可以分享的应用");
                    }
                })
                .setPositiveButton("复制", (d, w) -> {
                    android.content.ClipboardManager cm = getSystemService(android.content.ClipboardManager.class);
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("MixFlip2Pill 诊断信息", report));
                    toast("已复制");
                })
                .show();
    }

    private static String systemProperty(String key) {
        try {
            Object v = Class.forName("android.os.SystemProperties").getMethod("get", String.class).invoke(null, key);
            return v == null || v.toString().isEmpty() ? "?" : v.toString();
        } catch (ReflectiveOperationException e) {
            return "?";
        }
    }

    private void openContinuitySettings() {
        try {
            startActivity(new Intent("com.android.settings.CONTINUITY_SETTINGS"));
        } catch (RuntimeException e) {
            toast("打不开系统的合盖续屏设置");
        }
    }

    /** 找不到时返回 1（标准）。 */
    private static int indexOf(int[] values, int v) {
        for (int i = 0; i < values.length; i++) if (values[i] == v) return i;
        return 1;
    }

    // ---------------------------------------------------------------- 恢复与卸载

    /** 系统自带的外屏输入法被停用了（停用后合上时外屏会没有键盘）。查不到时按未停用处理。 */
    private boolean stockCoverImeDisabled() {
        try {
            int s = getPackageManager().getApplicationEnabledSetting(Features.STOCK_COVER_IME_PACKAGE);
            return s == android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    || s == android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static final String ENABLE_STOCK_IME_CMD = "adb shell pm enable " + Features.STOCK_COVER_IME_PACKAGE;

    private String stockImeWarning() {
        return stockCoverImeDisabled()
                ? "\n\n⚠ 系统外屏输入法（搜狗小米版）已被停用。关掉「第三方输入法适配」后，合上时系统会切回它，外屏将没有键盘。"
                        + "先在电脑上运行：\n" + ENABLE_STOCK_IME_CMD
                : "";
    }

    private String restoreSystemMessage() {
        return "外屏全屏、应用打开限制、通知直开、输入法区域、镜头列底色、下拉分区、通知栏留白都会回到系统原样，"
                + "立即生效（已打开的外屏应用重开后完全恢复）。药丸和它的设置不变。" + stockImeWarning();
    }

    private void restoreSystem() {
        if (service() == null) {
            toast("框架未连接，设置不会生效");
            return;
        }
        SharedPreferences.Editor e = prefs().edit();
        for (String key : Features.SYSTEM_KEYS) e.putBoolean(key, false);
        e.apply();
        toast("已恢复系统默认");
        render();
    }

    private void showUninstallGuide() {
        String msg = "本模块不写入任何系统设置，所有改动都在内存里，停用模块并重启后完全消失。\n\n"
                + (stockCoverImeDisabled()
                        ? "0. 系统外屏输入法（搜狗小米版）已被停用，先在电脑上运行下面这条，否则合上后外屏没有键盘：\n"
                                + ENABLE_STOCK_IME_CMD + "\n"
                        : "")
                + "1. 点「恢复系统默认」，确认外屏一切正常\n"
                + "2. 在 LSPosed 里停用本模块\n"
                + "3. 重启手机\n"
                + "4. 卸载本应用";
        new AlertDialog.Builder(this, ui.dark ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
                .setTitle("安全卸载")
                .setMessage(msg)
                .setPositiveButton("知道了", null)
                .show();
    }

    private void showRecoveryCommands() {
        String cmds = "# 重新启用系统外屏输入法（搜狗小米版）\n"
                + ENABLE_STOCK_IME_CMD + "\n\n"
                + "# 查看可用输入法，再把其中一个设为默认\n"
                + "adb shell ime list -s\n"
                + "adb shell ime set <上一条列出的输入法>\n\n"
                + "# 清掉本模块的调试属性（重启后也会自动消失）\n"
                + "adb shell setprop debug.mf2p.ime_band \"\"\n"
                + "adb shell setprop debug.mf2p.shade_trim \"\"";
        new AlertDialog.Builder(this, ui.dark ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
                .setTitle("手动恢复命令")
                .setMessage(cmds)
                .setNegativeButton("关闭", null)
                .setPositiveButton("复制", (d, w) -> {
                    android.content.ClipboardManager cm = getSystemService(android.content.ClipboardManager.class);
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("MixFlip2Pill 恢复命令", cmds));
                    toast("已复制");
                })
                .show();
    }

    /** 只清药丸自己的设置（内容、颜色、字号、壁纸深浅），功能开关和键盘微调保留。 */
    private void resetPill() {
        SharedPreferences p = prefs();
        SharedPreferences.Editor e = p.edit();
        for (String key : p.getAll().keySet()) if (!Features.isFeatureKey(key)) e.remove(key);
        e.apply();
        previewLight = null;
        toast("已恢复药丸默认");
        render();
    }

    private void confirm(String title, String message, Runnable onOk) {
        new AlertDialog.Builder(this, ui.dark ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton("取消", null)
                .setPositiveButton("确定", (d, w) -> onOk.run())
                .show();
    }

    // ---------------------------------------------------------------- 药丸子页

    private void buildPillPage(LinearLayout page) {
        PillConfig c = config();
        boolean light = previewLight != null ? previewLight : defaultPreviewLight(c);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(ui.dp(8), ui.dp(12), ui.dp(20), ui.dp(4));
        ImageView back = new ImageView(this);
        back.setImageDrawable(new Icons(Icons.Kind.BACK, ui.title));
        back.setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12));
        back.setOnClickListener(v -> open(tab, false));
        bar.addView(back, new LinearLayout.LayoutParams(ui.dp(48), ui.dp(48)));
        bar.addView(ui.text("药丸与文字", 24, ui.title, true));
        page.addView(bar);

        // 预览：左边是右列等比缩小，右边切换深 / 浅壁纸
        LinearLayout card = new LinearLayout(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(Ui.round(ui.card, ui.dp(24)));
        card.setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16));
        FrameLayout frame = new FrameLayout(this);
        frame.setBackground(Ui.round(0xFF000000, ui.dp(12)));
        frame.setPadding(ui.dp(3), ui.dp(3), ui.dp(3), ui.dp(3));
        frame.addView(preview(light), new FrameLayout.LayoutParams(ui.dp(140), ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(frame);
        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setPadding(ui.dp(16), 0, 0, 0);
        side.addView(ui.text("预览", 17, ui.title, true));
        TextView hint = ui.text(service() == null ? "框架未连接：这里的修改只影响预览，不会同步到外屏。"
                : "实时数据；外屏上的药丸同步刷新。", 13, service() == null ? ui.warn : ui.sub, false);
        hint.setPadding(0, ui.dp(4), 0, ui.dp(12));
        side.addView(hint);
        side.addView(ui.segmented(new String[]{"深色壁纸", "浅色壁纸"}, light ? 1 : 0, i -> {
            previewLight = i == 1;
            render();
        }));
        card.addView(side, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.setMargins(ui.dp(14), ui.dp(8), ui.dp(14), 0);
        page.addView(card, clp);

        page.addView(ui.section("内容"));
        LinearLayout g = ui.group();
        g.addView(contentRow("左上", "沿上镜头左上的弧排，字头朝外；线从字往右上绕到右中",
                PillConfig.KEY_TOP_LEFT, Catalog.CORNERS, c.topLeft.name()));
        g.addView(contentRow("左中", "竖排在左直边，对应两镜头之间的竖条三角",
                PillConfig.KEY_MIDDLE_LEFT, Catalog.MIDDLES, c.middleLeft.name()));
        g.addView(contentRow("左下", "沿下镜头左下的弧排，字头朝镜头；线从字往下绕到右中",
                PillConfig.KEY_BOTTOM_LEFT, Catalog.CORNERS, c.bottomLeft.name()));
        ui.finishGroup(g);
        page.addView(g);

        page.addView(ui.section("颜色"));
        g = ui.group();
        for (PillConfig.Role role : usedRoles(c)) g.addView(colorRow(c, role));
        if (g.getChildCount() == 0) {
            g.addView(ui.row(Icons.Kind.PALETTE, "没有需要配色的内容", "三处都设为「空」", null, null));
        }
        ui.finishGroup(g);
        page.addView(g);

        page.addView(ui.section("显示"));
        g = ui.group();
        int fontIdx = 0;
        for (int i = 0; i < PillConfig.FONT_LEVELS.length; i++) if (PillConfig.FONT_LEVELS[i] == c.fontLevel) fontIdx = i;
        g.addView(segmentRow(Icons.Kind.TEXT, "字号", "以 Apple Watch 表盘角落文字为基准",
                new String[]{"等同", "小一号", "小两号"}, fontIdx,
                i -> prefs().edit().putInt(PillConfig.KEY_FONT_LEVEL, PillConfig.FONT_LEVELS[i]).apply()));
        g.addView(segmentRow(Icons.Kind.PALETTE, "壁纸深浅", "决定用深色还是浅色那一套颜色",
                new String[]{"自动", "深色", "浅色"}, c.wallpaper.ordinal(), i -> {
                    prefs().edit().putString(PillConfig.KEY_WALLPAPER,
                            PillConfig.Wallpaper.values()[i].name().toLowerCase(java.util.Locale.ROOT)).apply();
                    previewLight = i == 0 ? null : i == 2;
                }));
        g.addView(ui.row(Icons.Kind.RESTORE, "恢复药丸默认", "内容、颜色、字号、壁纸深浅全部回到默认", null,
                ui.pillButton("恢复", v -> confirm("恢复药丸默认？", "当前的药丸设置会被清除，功能开关和键盘微调不变。", this::resetPill))));
        ui.finishGroup(g);
        page.addView(g);
    }

    private View contentRow(String position, String note, String key, Catalog.Option[] options, String value) {
        TextView button = ui.pillButton(Catalog.label(options, value) + "  ›",
                v -> pickContent(position, key, options, value));
        return ui.row(null, position, note, null, button);
    }

    private View segmentRow(Icons.Kind icon, String title, String note, String[] labels, int selected,
            java.util.function.IntConsumer onPick) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout head = ui.row(icon, title, note, null, null);
        head.setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(8));
        box.addView(head);
        LinearLayout seg = ui.segmented(labels, selected, i -> {
            onPick.accept(i);
            render();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(ui.dp(16), 0, ui.dp(16), ui.dp(16));
        box.addView(seg, lp);
        return box;
    }

    /** 当前三处内容实际用到的颜色角色。 */
    private static List<PillConfig.Role> usedRoles(PillConfig c) {
        boolean time = c.topLeft == PillConfig.Corner.TIME || c.bottomLeft == PillConfig.Corner.TIME
                || c.middleLeft == PillConfig.Middle.DAY;
        boolean date = c.topLeft == PillConfig.Corner.DATE || c.bottomLeft == PillConfig.Corner.DATE;
        boolean battery = c.topLeft == PillConfig.Corner.BATTERY || c.bottomLeft == PillConfig.Corner.BATTERY
                || c.middleLeft == PillConfig.Middle.BATTERY;
        List<PillConfig.Role> roles = new ArrayList<>();
        if (time) roles.add(PillConfig.Role.TIME);
        if (date) roles.add(PillConfig.Role.DATE);
        if (battery) {
            roles.add(PillConfig.Role.BATTERY_NORMAL);
            roles.add(PillConfig.Role.BATTERY_LOW);
            roles.add(PillConfig.Role.BATTERY_CHARGING);
            roles.add(PillConfig.Role.BATTERY_CRITICAL);
        }
        return roles;
    }

    private View colorRow(PillConfig c, PillConfig.Role role) {
        LinearLayout pair = new LinearLayout(this);
        View darkSwatch = ui.swatch(c.color(role, false), "深");
        View lightSwatch = ui.swatch(c.color(role, true), "浅");
        darkSwatch.setOnClickListener(v -> pickColor(role, false));
        lightSwatch.setOnClickListener(v -> pickColor(role, true));
        pair.addView(darkSwatch, new LinearLayout.LayoutParams(ui.dp(40), ui.dp(48)));
        pair.addView(lightSwatch, new LinearLayout.LayoutParams(ui.dp(40), ui.dp(48)));
        return ui.row(null, Catalog.roleName(role), "点色块修改深色 / 浅色壁纸下的颜色", null, pair);
    }

    // ---- 弹窗

    private Dialog sheet(View content) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        FrameLayout wrap = new FrameLayout(this);
        content.setBackground(Ui.round(ui.card, ui.dp(28)));
        wrap.addView(content);
        d.setContentView(wrap);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            d.getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.9f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        return d;
    }

    private void pickContent(String position, String key, Catalog.Option[] options, String current) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(ui.dp(8), ui.dp(20), ui.dp(8), ui.dp(12));
        TextView t = ui.text(position + "显示", 20, ui.title, true);
        t.setPadding(ui.dp(16), 0, ui.dp(16), ui.dp(12));
        box.addView(t);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(this);
        sv.addView(list);
        box.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                Math.min(ui.dp(520), (int) (getResources().getDisplayMetrics().heightPixels * 0.6f))));
        Dialog d = sheet(box);
        for (Catalog.Option o : options) {
            boolean on = o.available() && o.value().equalsIgnoreCase(current);
            LinearLayout row = ui.row(null, (on ? "● " : "") + o.label(), o.note(), o.batch(), null);
            row.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12));
            if (on) row.setBackground(Ui.round(ui.bubble, ui.dp(16)));
            if (o.available()) {
                row.setOnClickListener(v -> {
                    prefs().edit().putString(key, o.value()).apply();
                    d.dismiss();
                    render();
                });
            }
            list.addView(row);
        }
        d.show();
    }

    /** 调色板：10 色相 × 4 明度 + 10 级灰（交互参考 HyperDuo）。 */
    static int[] palette() {
        float[] hues = {0, 28, 45, 60, 100, 145, 185, 210, 240, 285};
        float[] lights = {0.80f, 0.66f, 0.52f, 0.38f};
        int[] out = new int[hues.length * lights.length + 10];
        int k = 0;
        for (float l : lights) for (float h : hues) out[k++] = hsl(h, 0.85f, l);
        for (int i = 0; i < 10; i++) {
            int v = Math.round(255 - i * (255 - 21) / 9f);
            out[k++] = Color.rgb(v, v, v);
        }
        return out;
    }

    private static int hsl(float h, float s, float l) {
        float a = s * Math.min(l, 1 - l);
        float[] rgb = new float[3];
        int[] ns = {0, 8, 4};
        for (int i = 0; i < 3; i++) {
            float kk = (ns[i] + h / 30f) % 12;
            rgb[i] = l - a * Math.max(-1, Math.min(Math.min(kk - 3, 9 - kk), 1));
        }
        return Color.rgb(Math.round(rgb[0] * 255), Math.round(rgb[1] * 255), Math.round(rgb[2] * 255));
    }

    private void pickColor(PillConfig.Role role, boolean light) {
        PillConfig c = config();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(ui.dp(20), ui.dp(20), ui.dp(20), ui.dp(16));
        Dialog[] holder = new Dialog[1];
        box.addView(ui.text(Catalog.roleName(role) + " 颜色", 20, ui.title, true));
        TextView which = ui.text(light ? "浅色壁纸下" : "深色壁纸下", 13, ui.sub, false);
        which.setPadding(0, ui.dp(4), 0, ui.dp(12));
        box.addView(which);
        LinearLayout seg = ui.segmented(new String[]{"深色壁纸", "浅色壁纸"}, light ? 1 : 0, i -> {
            holder[0].dismiss();
            pickColor(role, i == 1);
        });
        box.addView(seg);

        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(10);
        int[] colors = palette();
        int current = c.color(role, light);
        int cell = (int) ((getResources().getDisplayMetrics().widthPixels * 0.9f - ui.dp(40)) / 10);
        for (int color : colors) {
            View dot = new View(this);
            android.graphics.drawable.GradientDrawable dr = Ui.round(color, cell / 2f);
            if (color == current) dr.setStroke(ui.dp(3), ui.primary);
            else dr.setStroke(ui.dp(1), ui.dark ? 0x40FFFFFF : 0x22000000);
            dot.setBackground(dr);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = cell - ui.dp(6);
            lp.height = cell - ui.dp(6);
            lp.setMargins(ui.dp(3), ui.dp(3), ui.dp(3), ui.dp(3));
            dot.setOnClickListener(v -> {
                prefs().edit().putInt(role.key(light), color).apply();
                holder[0].dismiss();
                render();
            });
            grid.addView(dot, lp);
        }
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        glp.topMargin = ui.dp(16);
        box.addView(grid, glp);

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.END);
        actions.setPadding(0, ui.dp(16), 0, 0);
        actions.addView(ui.pillButton("恢复默认", v -> confirm("恢复默认颜色？",
                Catalog.roleName(role) + "在" + (light ? "浅色" : "深色") + "壁纸下的颜色会回到默认。", () -> {
                    prefs().edit().remove(role.key(light)).apply();
                    holder[0].dismiss();
                    render();
                })));
        TextView done = ui.primaryButton("完成", v -> holder[0].dismiss());
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.leftMargin = ui.dp(10);
        actions.addView(done, dlp);
        box.addView(actions);
        holder[0] = sheet(box);
        holder[0].show();
    }
}
