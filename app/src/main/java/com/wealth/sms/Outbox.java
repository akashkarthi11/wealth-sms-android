package com.wealth.sms;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.telephony.SmsManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.regex.Pattern;

// SMS reminders Wealth queued for this phone: each check-in takes at most 5, sends each as an ordinary SMS from the default SIM, and tells Wealth what happened.
// Nothing is sent on its own: only a message the owner queued in Wealth, to the number saved there. The text and the number are never stored here; the log keeps a masked number.
final class Outbox {

    static final int PER_TICK = 5;
    static final int PER_DAY = 20;
    private static final int KEEP_STATE = 60;
    private static final int KEEP_REPORTS = 50;
    private static final int REPORT_BATCH = 10;
    private static final Pattern NUMBER = Pattern.compile("^\\+?[0-9]{8,15}$");
    private static final Pattern ID = Pattern.compile("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");

    private Outbox() {
    }

    // One check-in: report what is still unreported, ask Wealth for queued messages (this also tells Wealth whether the phone can send), then send them.
    static synchronized void run(Context context) {
        if (!Config.linked(context)) {
            return;
        }
        flushReports(context);
        JSONObject json = Sender.call(context, "/api/sms-ingest/outbox", new JSONObject(), new String[1]);
        if (json == null || !Config.canSend(context)) {
            return;
        }
        JSONArray items = json.optJSONArray("items");
        int sentNow = 0;
        for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            String id = item == null ? "" : item.optString("id");
            String to = item == null ? "" : item.optString("to");
            String body = item == null ? "" : item.optString("body");
            if (!ID.matcher(id).matches()) {
                continue;
            }
            String known = stateOf(context, id);
            if ("sending".equals(known)) {
                continue;
            }
            if (known != null) {
                // Taken again after the result was lost on the way: say what happened, never send twice.
                queueReport(context, id, "ok".equals(known), "ok".equals(known) ? null : known);
                continue;
            }
            if (!NUMBER.matcher(to).matches() || body.isEmpty() || body.length() > 300) {
                queueReport(context, id, false, "Wealth sent a message this phone will not send");
                continue;
            }
            if (sentNow >= PER_TICK || Config.outToday(context) >= PER_DAY) {
                queueReport(context, id, false, "Limit on the phone: " + PER_TICK + " at a time, " + PER_DAY + " a day");
                continue;
            }
            sentNow++;
            send(context, id, to, body);
        }
        flushReports(context);
    }

    private static void send(Context context, String id, String to, String body) {
        Config.countOut(context);
        setState(context, id, 0, 0, "sending");
        try {
            SmsManager manager = Build.VERSION.SDK_INT >= 31 ? context.getSystemService(SmsManager.class) : SmsManager.getDefault();
            ArrayList<String> parts = manager.divideMessage(body);
            setState(context, id, parts.size(), 0, "sending");
            ArrayList<PendingIntent> sent = new ArrayList<>();
            for (int i = 0; i < parts.size(); i++) {
                Intent intent = new Intent(context, SmsSentReceiver.class);
                intent.setAction("com.wealth.sms.SENT");
                intent.putExtra("id", id);
                intent.putExtra("to", mask(to));
                sent.add(PendingIntent.getBroadcast(context, (id.hashCode() * 31) + i, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            }
            if (parts.size() == 1) {
                manager.sendTextMessage(to, null, parts.get(0), sent.get(0), null);
            } else {
                manager.sendMultipartTextMessage(to, null, parts, sent, null);
            }
        } catch (Exception e) {
            finish(context, id, mask(to), false, "The phone could not start the send (" + e.getClass().getSimpleName() + ")");
        }
    }

    // The radio's answer for one part. A failed part fails the message at once; it is sent when every part went.
    static synchronized void partResult(Context context, String id, String masked, boolean ok, String reason) {
        JSONArray state = state(context);
        for (int i = 0; i < state.length(); i++) {
            JSONObject entry = state.optJSONObject(i);
            if (entry == null || !id.equals(entry.optString("id")) || !"sending".equals(entry.optString("state"))) {
                continue;
            }
            if (!ok) {
                finish(context, id, masked, false, reason);
                return;
            }
            int done = entry.optInt("ok") + 1;
            if (done >= Math.max(1, entry.optInt("parts"))) {
                finish(context, id, masked, true, null);
            } else {
                setState(context, id, entry.optInt("parts"), done, "sending");
            }
            return;
        }
    }

    private static void finish(Context context, String id, String masked, boolean ok, String reason) {
        setState(context, id, 0, 0, ok ? "ok" : reason == null ? "failed" : reason);
        Config.logOut(context, masked, ok, reason);
        queueReport(context, id, ok, reason);
        flushReports(context);
    }

    static String reasonOf(int code) {
        switch (code) {
            case SmsManager.RESULT_ERROR_RADIO_OFF:
                return "Phone radio is off (airplane mode?)";
            case SmsManager.RESULT_ERROR_NO_SERVICE:
                return "No mobile service";
            case SmsManager.RESULT_ERROR_NULL_PDU:
                return "The phone refused the message";
            case SmsManager.RESULT_ERROR_GENERIC_FAILURE:
                return "The phone could not send it";
            default:
                return "The phone could not send it (code " + code + ")";
        }
    }

    // The unreported results, kept on the phone until Wealth takes them.
    private static void queueReport(Context context, String id, boolean ok, String reason) {
        JSONArray list = reports(context);
        try {
            JSONObject one = new JSONObject();
            one.put("id", id);
            one.put("ok", ok);
            if (reason != null) {
                one.put("error", reason.length() > 200 ? reason.substring(0, 200) : reason);
            }
            list.put(one);
        } catch (Exception e) {
            return;
        }
        saveReports(context, list);
    }

    static synchronized void flushReports(Context context) {
        JSONArray list = reports(context);
        if (list.length() == 0) {
            return;
        }
        int count = Math.min(list.length(), REPORT_BATCH);
        JSONArray batch = new JSONArray();
        for (int i = 0; i < count; i++) {
            batch.put(list.opt(i));
        }
        try {
            JSONObject body = new JSONObject();
            body.put("results", batch);
            if (Sender.call(context, "/api/sms-ingest/sent", body, new String[1]) == null) {
                return;
            }
        } catch (Exception e) {
            return;
        }
        JSONArray rest = new JSONArray();
        for (int i = count; i < list.length(); i++) {
            rest.put(list.opt(i));
        }
        saveReports(context, rest);
    }

    private static JSONArray reports(Context context) {
        try {
            return new JSONArray(Config.outReports(context));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private static void saveReports(Context context, JSONArray list) {
        JSONArray kept = new JSONArray();
        for (int i = Math.max(0, list.length() - KEEP_REPORTS); i < list.length(); i++) {
            kept.put(list.opt(i));
        }
        Config.setOutReports(context, kept.toString());
    }

    private static JSONArray state(Context context) {
        try {
            return new JSONArray(Config.outState(context));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private static String stateOf(Context context, String id) {
        JSONArray state = state(context);
        for (int i = 0; i < state.length(); i++) {
            JSONObject entry = state.optJSONObject(i);
            if (entry != null && id.equals(entry.optString("id"))) {
                return entry.optString("state");
            }
        }
        return null;
    }

    private static void setState(Context context, String id, int parts, int ok, String value) {
        JSONArray state = state(context);
        JSONArray next = new JSONArray();
        for (int i = 0; i < state.length(); i++) {
            JSONObject entry = state.optJSONObject(i);
            if (entry != null && !id.equals(entry.optString("id"))) {
                next.put(entry);
            }
        }
        try {
            JSONObject entry = new JSONObject();
            entry.put("id", id);
            entry.put("parts", parts);
            entry.put("ok", ok);
            entry.put("state", value);
            next.put(entry);
        } catch (Exception e) {
            return;
        }
        JSONArray kept = new JSONArray();
        for (int i = Math.max(0, next.length() - KEEP_STATE); i < next.length(); i++) {
            kept.put(next.opt(i));
        }
        Config.setOutState(context, kept.toString());
    }

    // All but the last two digits hidden, so the screen and the log never hold a third party's number.
    static String mask(String number) {
        String digits = number.replaceAll("[^0-9]", "");
        return digits.length() < 3 ? "**" : "******" + digits.substring(digits.length() - 2);
    }
}
