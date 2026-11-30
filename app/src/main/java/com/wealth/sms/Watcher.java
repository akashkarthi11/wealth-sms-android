package com.wealth.sms;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

// Runs the catch-up more often than Android's 15-minute job limit (1 to 14 minutes): a foreground service with a quiet ongoing notification keeps a timer alive, and it also keeps the app alive for incoming SMS.
public class Watcher extends Service {

    private static final String CHANNEL = "watch";
    private static final int ID = 22;
    private static final long MINUTE = 60L * 1000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::tick;
    private boolean running;

    static void start(Context context) {
        Intent intent = new Intent(context, Watcher.class);
        try {
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                context.startForegroundService(intent);
            } else {
                context.startService(intent);
            }
        } catch (RuntimeException e) {
            Config.setLastSync(context, "The catch-up timer could not be started on this phone.");
        }
    }

    static void stop(Context context) {
        context.stopService(new Intent(context, Watcher.class));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startForeground(ID, notification());
        handler.removeCallbacks(tick);
        long minutes = Config.syncMinutes(this);
        if (minutes <= 0 || minutes >= 15 || !Config.linked(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        handler.postDelayed(tick, minutes * MINUTE);
        return START_STICKY;
    }

    // One catch-up on a worker thread, then the next tick; a run that overlaps the timer is skipped, never doubled.
    private void tick() {
        long minutes = Config.syncMinutes(this);
        if (minutes <= 0 || minutes >= 15 || !Config.linked(this)) {
            stopSelf();
            return;
        }
        if (!running) {
            running = true;
            new Thread(() -> {
                try {
                    SyncJob.run(getApplicationContext());
                } finally {
                    running = false;
                }
            }).start();
        }
        handler.postDelayed(tick, minutes * MINUTE);
    }

    private Notification notification() {
        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (android.os.Build.VERSION.SDK_INT >= 26 && manager != null) {
            NotificationChannel channel = new NotificationChannel(CHANNEL, "Catch-up timer", NotificationManager.IMPORTANCE_MIN);
            channel.setDescription("Shown while the app checks for bank SMS more often than every 15 minutes.");
            manager.createNotificationChannel(channel);
        }
        PendingIntent tap = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder = android.os.Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        return builder
                .setSmallIcon(android.R.drawable.stat_notify_sync_noanim)
                .setContentTitle("Wealth SMS is watching")
                .setContentText("Bank SMS are checked every " + Config.syncMinutes(this) + " min.")
                .setContentIntent(tap)
                .setOngoing(true)
                .build();
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(tick);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
