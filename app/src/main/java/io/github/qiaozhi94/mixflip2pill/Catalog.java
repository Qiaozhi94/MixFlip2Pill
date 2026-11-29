package io.github.qiaozhi94.mixflip2pill;

/** 设置页里可选的内容：已实现的可选，其余按设计目录列出并标注批次。 */
final class Catalog {
    /** 一个选项：value 为写进配置的值（未实现的为 null），batch 为未实现时的批次标签。 */
    record Option(String value, String label, String note, String batch) {
        boolean available() {
            return value != null;
        }
    }

    private static final String LATER = "后续版本";

    static final Option[] CORNERS = {
            new Option("none", "空", "不放字，线画成淡线", null),
            new Option("time", "时间", "线 = 今日已过，6 / 12 / 18 点有小点", null),
            new Option("date", "日期", "线 = 本周第几天（7 格）", null),
            new Option("battery", "电量 %", "线 = 电量，按状态变色", null),
            new Option(null, "电量 % + 剩余时长", "线 = 电量", LATER),
            new Option(null, "剩余时长", "每格 1 小时的倒计时", LATER),
            new Option(null, "信号 + Wi-Fi", "线 = 当前连接强度", LATER),
            new Option(null, "网速", "淡线", LATER),
            new Option(null, "勿扰 / 静音", "淡线", LATER),
            new Option(null, "当前天气", "今日温度区间 + 当前点", LATER),
            new Option(null, "空气质量", "AQI 色阶 + 当前点", LATER),
            new Option(null, "日出日落", "日照色阶 + 太阳位置", LATER),
            new Option(null, "步数", "步数 / 目标", LATER),
            new Option(null, "下一个闹钟", "每格 1 小时的倒计时", LATER),
            new Option(null, "下一个日程", "每格 1 小时的倒计时", LATER),
            new Option(null, "正在播放", "播放进度", LATER),
            new Option(null, "屏幕使用", "使用 / 限额", LATER),
            new Option(null, "计时器", "剩余比例", LATER),
            new Option(null, "耳机电量", "两只耳机中较低的电量", LATER),
    };

    static final Option[] MIDDLES = {
            new Option("none", "空", "不画竖条三角", null),
            new Option("battery", "电量", "16 根竖条合成 0–100%，按状态变色", null),
            new Option("day", "今日已过", "字显示时间，竖条表示 0–24 点", null),
            new Option(null, "步数目标", null, LATER),
            new Option(null, "闹钟倒计时", "每根 1 小时，最多 16 小时", LATER),
            new Option(null, "日程倒计时", "每根 1 小时，最多 16 小时", LATER),
            new Option(null, "屏幕使用 / 限额", null, LATER),
            new Option(null, "计时器剩余", null, LATER),
            new Option(null, "信号强度", null, LATER),
            new Option(null, "耳机电量", null, LATER),
            new Option(null, "温度区间", "色阶", LATER),
            new Option(null, "空气质量", "色阶", LATER),
    };

    private Catalog() {}

    static String label(Option[] options, String value) {
        for (Option o : options) if (value.equalsIgnoreCase(String.valueOf(o.value()))) return o.label();
        return value;
    }

    static String roleName(PillConfig.Role r) {
        return switch (r) {
            case TIME -> "时间";
            case DATE -> "日期";
            case BATTERY_NORMAL -> "电量 · 正常";
            case BATTERY_LOW -> "电量 · 低电量 ≤20%";
            case BATTERY_CHARGING -> "电量 · 充电";
            case BATTERY_CRITICAL -> "电量 · 危险 ≤10%";
        };
    }
}
