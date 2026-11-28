package io.github.qiaozhi94.mixflip2pill;

/** 某一时刻要画的数据快照。 */
final class FaceData {
    /** 左上：当前时间文字，以及今天已过去的比例（0–1）。 */
    final String time;
    final float dayFraction;
    /** 左下：日期文字，以及本周第几天（周一 = 1 … 周日 = 7）。 */
    final String date;
    final int dayOfWeek;
    /** 左中：电量（0–1）与是否插着电源。 */
    final float battery;
    final boolean plugged;

    FaceData(String time, float dayFraction, String date, int dayOfWeek, float battery, boolean plugged) {
        this.time = time;
        this.dayFraction = dayFraction;
        this.date = date;
        this.dayOfWeek = dayOfWeek;
        this.battery = battery;
        this.plugged = plugged;
    }

    /** 电量文字，四舍五入到整数。 */
    String batteryText() {
        return Math.round(battery * 100) + "%";
    }
}
