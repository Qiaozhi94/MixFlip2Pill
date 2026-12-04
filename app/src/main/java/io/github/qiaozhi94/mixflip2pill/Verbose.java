package io.github.qiaozhi94.mixflip2pill;

import android.content.SharedPreferences;
import android.util.Log;

/**
 * 详细日志开关（{@link Features#VERBOSE_LOG}）。每个被 Hook 的进程在读配置时更新 {@link #on}，
 * 各功能在关键判断处调 {@link #log}；关着时不输出，平时不刷屏。
 */
final class Verbose {
    static volatile boolean on;

    private Verbose() {}

    static void update(SharedPreferences prefs) {
        on = Features.verboseLog(prefs);
    }

    static void log(String tag, String msg) {
        if (on) Log.i(tag, msg);
    }
}
