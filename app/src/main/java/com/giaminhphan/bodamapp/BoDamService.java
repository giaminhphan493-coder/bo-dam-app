package com.giaminhphan.bodamapp;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

// Dịch vụ nền: giữ bộ đàm chạy khi thu nhỏ ứng dụng, có thông báo trên thanh trạng thái
public class BoDamService extends Service {
    static final String CHANNEL = "bodam_call";
    static final int NOTE_ID = 1;

    @Override
    public void onCreate() {
        super.onCreate();
        ensureChannel(this);
    }

    static void ensureChannel(Context ctx) {
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Bộ đàm đang chạy", NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("Giữ bộ đàm hoạt động khi thu nhỏ ứng dụng");
        ((NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE)).createNotificationChannel(ch);
    }

    static Notification build(Context ctx, String text) {
        ensureChannel(ctx);
        Intent open = new Intent(ctx, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pOpen = PendingIntent.getActivity(ctx, 0, open, PendingIntent.FLAG_IMMUTABLE);
        Intent stop = new Intent(ctx, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra("stop", true);
        PendingIntent pStop = PendingIntent.getActivity(ctx, 1, stop, PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(ctx, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle("Bộ đàm")
                .setContentText(text)
                .setContentIntent(pOpen)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .addAction(0, "Thoát", pStop)
                .build();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Notification n = build(this, "Đang nối bộ đàm");
        if (Build.VERSION.SDK_INT >= 29) {
            int type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK;
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
            }
            startForeground(NOTE_ID, n, type);
        } else {
            startForeground(NOTE_ID, n);
        }
        return START_STICKY;
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        stopSelf();                                     // người dùng quẹt đóng ứng dụng thì dừng hẳn
        super.onTaskRemoved(rootIntent);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
