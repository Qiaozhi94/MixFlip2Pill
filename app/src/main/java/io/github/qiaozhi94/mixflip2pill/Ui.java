package io.github.qiaozhi94.mixflip2pill;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/**
 * 设置页的配色与控件工厂。配色取自 MixFlip2Cover 设置页实测（浅色），深色按同一色系推算；
 * 跟随系统深浅色。
 */
final class Ui {
    final Context ctx;
    final boolean dark;

    final int bg;
    final int card;
    final int bubble;
    final int onBubble;
    final int hero;
    final int primary;
    final int onPrimary;
    final int title;
    final int sub;
    final int section;
    final int switchOff;
    final int tag;
    final int onTag;
    final int warn;

    Ui(Context ctx) {
        this.ctx = ctx;
        dark = (ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        bg = dark ? 0xFF111416 : 0xFFEFF1F4;
        card = dark ? 0xFF1D2124 : 0xFFFFFFFF;
        bubble = dark ? 0xFF29394A : 0xFFD4E5F1;
        onBubble = dark ? 0xFFCFE3F3 : 0xFF0E1E26;
        hero = dark ? 0xFF1E3A4F : 0xFFC6E8FD;
        primary = dark ? 0xFFB4C4F7 : 0xFF4B5C8E;
        onPrimary = dark ? 0xFF1A2B5C : 0xFFFFFFFF;
        title = dark ? 0xFFE1E3E5 : 0xFF191C1E;
        sub = dark ? 0xFFC0C7CC : 0xFF41484C;
        section = dark ? 0xFFB4C4F7 : 0xFF4B5C8E;
        switchOff = dark ? 0xFF3A4246 : 0xFFDDE4E8;
        tag = dark ? 0xFF3B3A26 : 0xFFF3EBC8;
        onTag = dark ? 0xFFE9DFA8 : 0xFF6B5A12;
        warn = dark ? 0xFFFFB4AB : 0xFFBA1A1A;
    }

    int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics()));
    }

    static GradientDrawable round(int color, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        return d;
    }

    static GradientDrawable round(int color, float tl, float tr, float br, float bl) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadii(new float[]{tl, tl, tr, tr, br, br, bl, bl});
        return d;
    }

    TextView text(CharSequence s, float sp, int color, boolean bold) {
        TextView t = new TextView(ctx);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create(Typeface.DEFAULT, 600, false));
        return t;
    }

    /** 页头：大标题 + 副标题 + 右上角状态徽章。 */
    View header(String titleText, String subText, String badgeText) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), dp(20), dp(20), dp(12));
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(text(titleText, 30, title, true));
        TextView s = text(subText, 14, sub, false);
        s.setPadding(0, dp(4), 0, 0);
        col.addView(s);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (badgeText != null) {
            TextView b = text(badgeText, 13, onBubble, true);
            b.setBackground(round(hero, dp(16)));
            b.setPadding(dp(12), dp(6), dp(12), dp(6));
            row.addView(b);
        }
        return row;
    }

    /** 分组小标题。 */
    View section(String s) {
        TextView t = text(s, 14, section, true);
        t.setPadding(dp(24), dp(20), dp(24), dp(8));
        return t;
    }

    /** 一组卡片：组内每行单独圆角，首行上圆角大、末行下圆角大，行间 3 dp。 */
    LinearLayout group() {
        LinearLayout g = new LinearLayout(ctx);
        g.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(14), 0, dp(14), 0);
        g.setLayoutParams(lp);
        return g;
    }

    /** 把 group 里的行按位置重新设圆角（加完所有行后调用）。 */
    void finishGroup(LinearLayout g) {
        int n = g.getChildCount();
        float big = dp(24), small = dp(6);
        for (int i = 0; i < n; i++) {
            View v = g.getChildAt(i);
            float top = i == 0 ? big : small;
            float bottom = i == n - 1 ? big : small;
            v.setBackground(round(card, top, top, bottom, bottom));
            ((LinearLayout.LayoutParams) v.getLayoutParams()).topMargin = i == 0 ? 0 : dp(3);
        }
    }

    ImageView iconBubble(Icons.Kind kind) {
        ImageView iv = new ImageView(ctx);
        iv.setImageDrawable(new Icons(kind, onBubble));
        iv.setBackground(round(bubble, dp(16)));
        int pad = dp(11);
        iv.setPadding(pad, pad, pad, pad);
        return iv;
    }

    /** 一行：图标气泡 + 标题（可带批次标签）+ 说明 + 右侧控件。 */
    LinearLayout row(Icons.Kind kind, String titleText, String subText, String batch, View trailing) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(16), dp(16), dp(16));
        row.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        if (kind != null) {
            row.addView(iconBubble(kind), new LinearLayout.LayoutParams(dp(46), dp(46)));
        }
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(kind != null ? dp(14) : 0, 0, dp(10), 0);
        LinearLayout titleRow = new LinearLayout(ctx);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = text(titleText, 17, title, true);
        titleRow.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (batch != null) {
            TextView b = text(batch, 11, onTag, true);
            b.setBackground(round(tag, dp(8)));
            b.setPadding(dp(7), dp(2), dp(7), dp(2));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = dp(6);
            titleRow.addView(b, lp);
        }
        col.addView(titleRow);
        if (subText != null) {
            TextView s = text(subText, 13.5f, sub, false);
            s.setPadding(0, dp(4), 0, 0);
            s.setEllipsize(TextUtils.TruncateAt.END);
            s.setMaxLines(3);
            col.addView(s);
        }
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (trailing != null) row.addView(trailing);
        if (batch != null) {
            // 未实现的功能：整行变淡、控件不可用
            col.setAlpha(0.55f);
            if (trailing != null) {
                trailing.setEnabled(false);
                trailing.setAlpha(0.45f);
            }
        }
        return row;
    }

    /** 浅色圆角小按钮（前往 / 选择 / 管理）。 */
    TextView pillButton(String label, View.OnClickListener onClick) {
        TextView b = text(label, 14, onBubble, true);
        b.setBackground(round(bubble, dp(20)));
        b.setPadding(dp(16), dp(9), dp(16), dp(9));
        b.setGravity(Gravity.CENTER);
        if (onClick != null) b.setOnClickListener(onClick);
        return b;
    }

    /** 主色实心按钮。 */
    TextView primaryButton(String label, View.OnClickListener onClick) {
        TextView b = text(label, 15, onPrimary, true);
        b.setBackground(round(primary, dp(26)));
        b.setPadding(dp(20), dp(13), dp(20), dp(13));
        b.setGravity(Gravity.CENTER);
        if (onClick != null) b.setOnClickListener(onClick);
        return b;
    }

    Switch toggle(boolean on) {
        Switch s = new Switch(ctx);
        s.setChecked(on);
        int[][] states = {{android.R.attr.state_checked}, {}};
        s.setThumbTintList(new ColorStateList(states, new int[]{onPrimary, dark ? 0xFF8C9296 : 0xFF72787C}));
        s.setTrackTintList(new ColorStateList(states, new int[]{primary, switchOff}));
        s.setTrackTintMode(android.graphics.PorterDuff.Mode.SRC);
        return s;
    }

    /** 分段选择：选中的段用主色。onPick 收到下标。 */
    LinearLayout segmented(String[] labels, int selected, java.util.function.IntConsumer onPick) {
        LinearLayout bar = new LinearLayout(ctx);
        bar.setBackground(round(bubble, dp(20)));
        bar.setPadding(dp(3), dp(3), dp(3), dp(3));
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView t = text(labels[i], 13.5f, i == selected ? onPrimary : onBubble, true);
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(10), dp(8), dp(10), dp(8));
            if (i == selected) t.setBackground(round(primary, dp(17)));
            t.setOnClickListener(v -> onPick.accept(idx));
            bar.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        return bar;
    }

    /** 圆形色块，带细描边。 */
    View swatch(int color, String label) {
        FrameLayout f = new FrameLayout(ctx);
        View dot = new View(ctx);
        GradientDrawable d = round(color, dp(15));
        d.setStroke(dp(1), dark ? 0x55FFFFFF : 0x33000000);
        dot.setBackground(d);
        f.addView(dot, new FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER_HORIZONTAL));
        if (label != null) {
            TextView t = text(label, 11, sub, false);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL);
            lp.topMargin = dp(32);
            f.addView(t, lp);
        }
        return f;
    }

    static int blend(int a, int b, float t) {
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return 0xFF000000 | (Math.round(ar + (br - ar) * t) << 16) | (Math.round(ag + (bg - ag) * t) << 8)
                | Math.round(ab + (bb - ab) * t);
    }
}
