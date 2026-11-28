package io.github.qiaozhi94.mixflip2pill;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Handler;
import android.text.format.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.function.Consumer;

/** 在系统界面进程里收时间与电量广播，数据变化时在主线程回调一份新的 {@link FaceData}。 */
final class FaceDataSource {
    private final Context context;
    private final Handler main;
    private final Consumer<FaceData> sink;

    private float battery = 1f;
    private boolean plugged;
    private boolean started;

    private final BroadcastReceiver timeReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent intent) { publish(); }
    };

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent intent) {
            readBattery(intent);
            publish();
        }
    };

    FaceDataSource(Context context, Handler main, Consumer<FaceData> sink) {
        this.context = context;
        this.main = main;
        this.sink = sink;
    }

    void start() {
        if (started) return;
        started = true;
        IntentFilter time = new IntentFilter();
        time.addAction(Intent.ACTION_TIME_TICK);
        time.addAction(Intent.ACTION_TIME_CHANGED);
        time.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        time.addAction(Intent.ACTION_DATE_CHANGED);
        time.addAction(Intent.ACTION_LOCALE_CHANGED);
        context.registerReceiver(timeReceiver, time, null, main, Context.RECEIVER_NOT_EXPORTED);
        // 电量广播是粘性的，注册时就会立刻带回当前电量
        Intent sticky = context.registerReceiver(batteryReceiver,
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED), null, main, Context.RECEIVER_NOT_EXPORTED);
        if (sticky != null) readBattery(sticky);
        publish();
    }

    void stop() {
        if (!started) return;
        started = false;
        context.unregisterReceiver(timeReceiver);
        context.unregisterReceiver(batteryReceiver);
    }

    private void readBattery(Intent intent) {
        int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        if (level >= 0 && scale > 0) battery = Math.min(1f, level / (float) scale);
        plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
    }

    private void publish() {
        sink.accept(snapshot(Calendar.getInstance(), DateFormat.is24HourFormat(context),
                Locale.getDefault(), battery, plugged));
    }

    static FaceData snapshot(Calendar now, boolean is24Hour, Locale locale, float battery, boolean plugged) {
        int minutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        String time = new SimpleDateFormat(is24Hour ? "HH:mm" : "h:mm", locale).format(now.getTime());
        String date = new SimpleDateFormat("EEE d", locale).format(now.getTime());
        // Calendar 里周日 = 1；换成周一 = 1 … 周日 = 7
        int dow = (now.get(Calendar.DAY_OF_WEEK) + 5) % 7 + 1;
        return new FaceData(time, minutes / 1440f, date, dow, battery, plugged);
    }
}
