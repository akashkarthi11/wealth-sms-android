package com.wealth.sms;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;

// A short notification each time bank SMS reach Wealth, so the phone shows the app is working without being opened. Never the SMS text.
final class Notify {

    private static final String CHANNEL = "sent";
    private static final int ID = 21;

    private Notify() {
    }

    static boolean allowed(Context context) {
        if (android.os.Build.VERSION.SDK_INT < 33) {
            return true;
        }
        return context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    static void sent(Context context, String text) {
        show(context, ID, "Sent to Wealth", text);
    }

    // A new sender whose SMS look like bank alerts: one tap opens the app to add it to a bank.
    static void found(Context context, String name, String hint) {
        show(context, ID + 1, "New bank sender found", "SMS from " + name + (hint.isEmpty() ? "" : " (" + hint + ")") + " look like bank alerts. Open Wealth SMS to add it.");
    }

    private static void show(Context context, int id, String title, String text) {
        if (!allowed(context) || !Config.notify(context)) {
            return;
        }
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL, "Bank SMS sent to Wealth", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("One line each time bank SMS are sent to Wealth.");
            manager.createNotificationChannel(channel);
        }
        Intent open = new Intent(context, MainActivity.class);
        PendingIntent tap = PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder = android.os.Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(context, CHANNEL) : new Notification.Builder(context);
        Notification notification = builder
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(tap)
                .setAutoCancel(true)
                .build();
        manager.notify(id, notification);
    }
}
