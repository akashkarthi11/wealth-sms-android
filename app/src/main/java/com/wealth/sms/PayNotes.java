package com.wealth.sms;

import android.app.Notification;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import org.json.JSONArray;
import org.json.JSONObject;

// Sample capture for PhonePe, Google Pay and Paytm notifications. Off by default; when on, the text stays on this phone and is never sent.
public class PayNotes extends NotificationListenerService {

    private static final String FILE = "wealth_paynotes";
    private static final int KEEP = 30;

    private static final String[][] APPS = {
            {"com.phonepe.app", "PhonePe"},
            {"com.google.android.apps.nbu.paisa.user", "Google Pay"},
            {"net.one97.paytm", "Paytm"}
    };

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || !captureOn(this)) {
            return;
        }
        String app = appName(sbn.getPackageName());
        Notification note = sbn.getNotification();
        if (app == null || note == null || note.extras == null) {
            return;
        }
        Bundle extras = note.extras;
        JSONObject item = new JSONObject();
        try {
            item.put("app", app);
            item.put("at", sbn.getPostTime());
            item.put("title", String.valueOf(extras.getCharSequence(Notification.EXTRA_TITLE, "")));
            item.put("text", String.valueOf(extras.getCharSequence(Notification.EXTRA_TEXT, "")));
            item.put("big", String.valueOf(extras.getCharSequence(Notification.EXTRA_BIG_TEXT, "")));
            item.put("sub", String.valueOf(extras.getCharSequence(Notification.EXTRA_SUB_TEXT, "")));
        } catch (Exception e) {
            return;
        }
        add(this, item);
    }

    private static String appName(String pkg) {
        for (String[] app : APPS) {
            if (app[0].equals(pkg)) {
                return app[1];
            }
        }
        return null;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    static boolean captureOn(Context context) {
        return prefs(context).getBoolean("on", false);
    }

    static void setCapture(Context context, boolean on) {
        prefs(context).edit().putBoolean("on", on).apply();
    }

    // Whether the phone's "Notification access" setting lists this app.
    static boolean hasAccess(Context context) {
        String enabled = Settings.Secure.getString(context.getContentResolver(), "enabled_notification_listeners");
        return enabled != null && enabled.contains(new ComponentName(context, PayNotes.class).flattenToString());
    }

    private static synchronized void add(Context context, JSONObject item) {
        JSONArray all = list(context);
        JSONArray next = new JSONArray();
        int from = Math.max(0, all.length() - KEEP + 1);
        for (int i = from; i < all.length(); i++) {
            next.put(all.opt(i));
        }
        next.put(item);
        prefs(context).edit().putString("items", next.toString()).apply();
    }

    static synchronized JSONArray list(Context context) {
        try {
            return new JSONArray(prefs(context).getString("items", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    static synchronized void clear(Context context) {
        prefs(context).edit().remove("items").apply();
    }

    // The saved samples as plain text for the owner to copy and share by hand.
    static String export(Context context) {
        JSONArray all = list(context);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < all.length(); i++) {
            JSONObject item = all.optJSONObject(i);
            if (item == null) {
                continue;
            }
            out.append(item.optString("app")).append(" | ")
                    .append(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.ROOT).format(new java.util.Date(item.optLong("at")))).append('\n')
                    .append("title: ").append(item.optString("title")).append('\n')
                    .append("text: ").append(item.optString("text")).append('\n');
            String big = item.optString("big");
            if (!big.isEmpty() && !big.equals("null") && !big.equals(item.optString("text"))) {
                out.append("big: ").append(big).append('\n');
            }
            String sub = item.optString("sub");
            if (!sub.isEmpty() && !sub.equals("null")) {
                out.append("sub: ").append(sub).append('\n');
            }
            out.append('\n');
        }
        return out.toString();
    }
}
