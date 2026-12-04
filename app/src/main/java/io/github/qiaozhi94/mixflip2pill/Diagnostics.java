package io.github.qiaozhi94.mixflip2pill;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 设置页「查看与导出诊断信息」的报告正文。环境信息由设置页收集后传进来，这里只负责排版和脱敏：
 * 配置里会出现用户个人选择的条目（固定应用的包名）只写数量。
 */
final class Diagnostics {
    /** 内容属于个人选择、报告里只写数量的配置键。 */
    static final List<String> COUNT_ONLY = List.of(Features.PINNED_APPS);

    private Diagnostics() {}

    static String report(Map<String, String> environment, List<String> scope, List<String> requiredScope,
                         Map<String, ?> prefs) {
        StringBuilder b = new StringBuilder();
        b.append("MixFlip2Pill 诊断信息\n\n");
        b.append("【环境】\n");
        for (Map.Entry<String, String> e : environment.entrySet()) {
            b.append(e.getKey()).append(": ").append(e.getValue()).append('\n');
        }
        b.append("\n【作用域】\n");
        b.append(scope.isEmpty() ? "（未连接或未启用）" : String.join(", ", scope)).append('\n');
        List<String> missing = new ArrayList<>(requiredScope);
        missing.removeAll(scope);
        if (!missing.isEmpty()) b.append("缺少核心作用域: ").append(String.join(", ", missing)).append('\n');
        b.append("\n【配置】\n");
        for (Map.Entry<String, ?> e : new TreeMap<>(prefs).entrySet()) {
            b.append(e.getKey()).append(" = ").append(redact(e.getKey(), e.getValue())).append('\n');
        }
        b.append("\n【日志】\n");
        b.append("运行日志在 LSPosed 管理器「日志」页（标签以 MF2P 开头）；或电脑上运行：\n");
        b.append("adb logcat -d | grep MF2P\n");
        b.append("排查前可先打开「详细日志」，复现问题后再取。\n");
        return b.toString();
    }

    static String redact(String key, Object value) {
        if (!COUNT_ONLY.contains(key)) return String.valueOf(value);
        String s = value == null ? "" : value.toString().trim();
        int n = s.isEmpty() ? 0 : s.split(",").length;
        return "（" + n + " 项，已省略）";
    }
}
