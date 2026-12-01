package com.wealth.sms;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.LinkedHashSet;
import java.util.Locale;

// What the app keeps on the phone: the Wealth address, this phone's secret token, which bank names to read, and the last result shown on the screen.
final class Config {

    private static final String FILE = "wealth_sms";
    static final String DEFAULT_BANKS = "HDFC,SLICE";

    private Config() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    static String server(Context context) {
        return prefs(context).getString("server", "");
    }

    static String token(Context context) {
        return prefs(context).getString("token", "");
    }

    // Whether the first-run notice was agreed to; nothing is asked of the phone before that.
    static boolean consented(Context context) {
        return prefs(context).getBoolean("consented", false);
    }

    static void setConsented(Context context) {
        prefs(context).edit().putBoolean("consented", true).apply();
    }

    static boolean linked(Context context) {
        return !server(context).isEmpty() && !token(context).isEmpty();
    }

    static void link(Context context, String server, String token) {
        prefs(context).edit().putString("server", server).putString("token", token).apply();
    }

    // Unlinking forgets the token and anything still waiting to be sent.
    static void unlink(Context context) {
        prefs(context).edit().remove("server").remove("token").remove("queue").apply();
    }

    static String banks(Context context) {
        return prefs(context).getString("banks", DEFAULT_BANKS);
    }

    static void setBanks(Context context, String banks) {
        prefs(context).edit().putString("banks", banks).apply();
    }

    // The owner's banks as Wealth last gave them: a JSON array of {bank, senders[], pending[]}.
    static JSONArray wealthBanks(Context context) {
        try {
            return new JSONArray(prefs(context).getString("wealthBanks", "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    // Keeps the banks and makes the read filter from every sender name they carry (the shared ones and the owner's own pending ones).
    static void setWealthBanks(Context context, JSONArray banks) {
        LinkedHashSet<String> names = new LinkedHashSet<>();
        for (int i = 0; i < banks.length(); i++) {
            JSONArray senders = banks.optJSONObject(i) == null ? null : banks.optJSONObject(i).optJSONArray("senders");
            for (int j = 0; senders != null && j < senders.length(); j++) {
                String name = senders.optString(j, "").trim().toUpperCase(Locale.ROOT);
                if (!name.isEmpty()) {
                    names.add(name);
                }
            }
        }
        SharedPreferences.Editor edit = prefs(context).edit().putString("wealthBanks", banks.toString());
        edit.putLong("banksAt", System.currentTimeMillis());
        if (!names.isEmpty()) {
            edit.putString("banks", String.join(",", names));
        }
        edit.apply();
    }

    // True when Wealth has not been asked for the banks in the last 12 hours (or never).
    static boolean banksStale(Context context) {
        return System.currentTimeMillis() - prefs(context).getLong("banksAt", 0) > 12L * 60 * 60 * 1000;
    }

    // Replaces one bank's entry (after a suggestion) and refreshes the filter.
    static void updateWealthBank(Context context, JSONObject bank) {
        JSONArray banks = wealthBanks(context);
        JSONArray next = new JSONArray();
        boolean placed = false;
        for (int i = 0; i < banks.length(); i++) {
            JSONObject item = banks.optJSONObject(i);
            if (item != null && item.optString("bank").equalsIgnoreCase(bank.optString("bank"))) {
                next.put(bank);
                placed = true;
            } else {
                next.put(item);
            }
        }
        if (!placed) {
            next.put(bank);
        }
        setWealthBanks(context, next);
    }

    // The sender id of the last SMS the receiver saw (never the text) and what became of it, so the screen can show whether automatic sending runs.
    static String lastSeen(Context context) {
        return prefs(context).getString("lastSeen", "");
    }

    // Records a new SMS seen; the last eight lines are kept (newest first) so a missed message can be traced. Never the SMS text.
    static void setLastSeen(Context context, String text) {
        String log = prefs(context).getString("seenLog", "");
        String[] lines = log.isEmpty() ? new String[0] : log.split("\n");
        StringBuilder next = new StringBuilder(text);
        for (int i = 0; i < Math.min(lines.length, 7); i++) {
            next.append('\n').append(lines[i]);
        }
        prefs(context).edit().putString("lastSeen", text).putString("seenLog", next.toString()).apply();
    }

    // Completes the newest line with what Wealth answered.
    static void amendLastSeen(Context context, String suffix) {
        String log = prefs(context).getString("seenLog", "");
        if (log.isEmpty()) {
            return;
        }
        int end = log.indexOf('\n');
        String first = (end < 0 ? log : log.substring(0, end)) + " " + suffix;
        String rest = end < 0 ? "" : log.substring(end);
        prefs(context).edit().putString("lastSeen", first).putString("seenLog", first + rest).apply();
    }

    static String seenLog(Context context) {
        return prefs(context).getString("seenLog", "");
    }

    // How often the timed catch-up reads the inbox, in minutes (0 = off): 1 to 14 by the Watcher timer, 15 and up by a periodic job.
    static long syncMinutes(Context context) {
        return prefs(context).getLong("syncMinutes", 30);
    }

    static void setSyncMinutes(Context context, long minutes) {
        prefs(context).edit().putLong("syncMinutes", minutes).apply();
    }

    static long lastSyncAt(Context context) {
        return prefs(context).getLong("lastSyncAt", 0);
    }

    static void setLastSyncAt(Context context, long at) {
        prefs(context).edit().putLong("lastSyncAt", at).apply();
    }

    static String lastSync(Context context) {
        return prefs(context).getString("lastSync", "");
    }

    static void setLastSync(Context context, String text) {
        prefs(context).edit().putString("lastSync", text).apply();
    }

    // Whether a short notification is shown each time bank SMS are sent (on by default).
    static boolean notify(Context context) {
        return prefs(context).getBoolean("notify", true);
    }

    static void setNotify(Context context, boolean on) {
        prefs(context).edit().putBoolean("notify", on).apply();
    }

    // What this phone tells Wealth about itself with each call, so the website can show whether automatic sending runs: app version, state, interval, last SMS seen, last catch-up.
    static JSONObject status(Context context) {
        JSONObject status = new JSONObject();
        try {
            boolean sms = context.checkSelfPermission(android.Manifest.permission.RECEIVE_SMS) == android.content.pm.PackageManager.PERMISSION_GRANTED;
            android.os.PowerManager power = (android.os.PowerManager) context.getSystemService(Context.POWER_SERVICE);
            boolean background = power != null && power.isIgnoringBatteryOptimizations(context.getPackageName());
            status.put("appVersion", BuildConfig.VERSION_NAME);
            status.put("autoSending", !sms ? "off" : background ? "on" : "limited");
            status.put("syncMinutes", syncMinutes(context));
            status.put("lastSeen", lastSeen(context));
            status.put("lastSync", lastSync(context));
        } catch (JSONException e) {
            return new JSONObject();
        }
        return status;
    }

    static String last(Context context) {
        return prefs(context).getString("last", "");
    }

    static void setLast(Context context, String text) {
        prefs(context).edit().putString("last", text).apply();
    }

    static String queue(Context context) {
        return prefs(context).getString("queue", "[]");
    }

    // The ids (arrival times) of the last 200 SMS Wealth took, so the timed catch-up does not send them a second time.
    static void markSent(Context context, java.util.List<Msg> messages) {
        String[] old = prefs(context).getString("sentIds", "").split(",");
        LinkedHashSet<String> ids = new LinkedHashSet<>();
        for (Msg message : messages) {
            ids.add(message.id);
        }
        for (String id : old) {
            if (!id.isEmpty() && ids.size() < 200) {
                ids.add(id);
            }
        }
        prefs(context).edit().putString("sentIds", String.join(",", ids)).apply();
    }

    static boolean wasSent(Context context, String id) {
        String sent = prefs(context).getString("sentIds", "");
        return !sent.isEmpty() && ("," + sent + ",").contains("," + id + ",");
    }

    static void setQueue(Context context, String json) {
        prefs(context).edit().putString("queue", json).apply();
    }

    // Only SMS whose sender name holds one of the chosen bank names (letters, any case) are read or sent.
    static boolean isBank(Context context, String sender) {
        if (sender == null) {
            return false;
        }
        String upper = sender.toUpperCase(Locale.ROOT);
        for (String part : banks(context).split(",")) {
            String name = part.trim().toUpperCase(Locale.ROOT);
            if (!name.isEmpty() && upper.contains(name)) {
                return true;
            }
        }
        return false;
    }

    // What Wealth gives is a link, "https://address/sms-link#token" (the older form "address|token" works too). Returns {address, token}, or null when it is neither.
    static String[] parseCode(String code) {
        if (code == null) {
            return null;
        }
        String text = code.trim();
        String[] parts;
        int marker = text.indexOf("/sms-link#");
        if (marker > 0) {
            parts = new String[] { text.substring(0, marker), text.substring(marker + "/sms-link#".length()) };
        } else {
            parts = text.split("\\|");
        }
        if (parts.length != 2) {
            return null;
        }
        String address = parts[0].trim();
        while (address.endsWith("/")) {
            address = address.substring(0, address.length() - 1);
        }
        String token = parts[1].trim();
        boolean addressOk = address.startsWith("http://") || address.startsWith("https://");
        if (!addressOk || !token.matches("[A-Za-z0-9_-]{32,64}")) {
            return null;
        }
        return new String[] { address, token };
    }
}
