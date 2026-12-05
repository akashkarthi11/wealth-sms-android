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

    // The newest build GitHub reported and when it was asked (at most once a day).
    static int latestBuild(Context context) {
        return prefs(context).getInt("latestBuild", 0);
    }

    static long updateCheckedAt(Context context) {
        return prefs(context).getLong("updateCheckedAt", 0);
    }

    static void setLatestBuild(Context context, int build, long at) {
        prefs(context).edit().putInt("latestBuild", build).putLong("updateCheckedAt", at).apply();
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
            status.put("canSend", canSend(context));
        } catch (JSONException e) {
            return new JSONObject();
        }
        return status;
    }

    // True when the owner allowed sending SMS and the phone has a telephony radio.
    static boolean canSend(Context context) {
        return context.checkSelfPermission(android.Manifest.permission.SEND_SMS) == android.content.pm.PackageManager.PERMISSION_GRANTED
                && context.getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_TELEPHONY);
    }

    private static String today() {
        return new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new java.util.Date());
    }

    // Reminder SMS this phone started sending today (the phone's own day), against the limit of 20.
    static int outToday(Context context) {
        return today().equals(prefs(context).getString("outDay", "")) ? prefs(context).getInt("outCount", 0) : 0;
    }

    static void countOut(Context context) {
        prefs(context).edit().putString("outDay", today()).putInt("outCount", outToday(context) + 1).apply();
    }

    // The last five reminder results, newest first: time, masked number, sent or the reason. Never the text or the full number.
    static JSONArray outLog(Context context) {
        try {
            return new JSONArray(prefs(context).getString("outLog", "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    static void logOut(Context context, String masked, boolean ok, String reason) {
        JSONArray next = new JSONArray();
        try {
            JSONObject one = new JSONObject();
            one.put("at", System.currentTimeMillis());
            one.put("to", masked);
            one.put("ok", ok);
            one.put("reason", reason == null ? "" : reason);
            next.put(one);
            JSONArray old = outLog(context);
            for (int i = 0; i < old.length() && next.length() < 5; i++) {
                next.put(old.get(i));
            }
        } catch (JSONException e) {
            return;
        }
        prefs(context).edit().putString("outLog", next.toString()).apply();
    }

    // Results not yet told to Wealth, and the state of recent reminders (so a message taken twice is never sent twice).
    static String outReports(Context context) {
        return prefs(context).getString("outReports", "[]");
    }

    static void setOutReports(Context context, String json) {
        prefs(context).edit().putString("outReports", json).apply();
    }

    static String outState(Context context) {
        return prefs(context).getString("outState", "[]");
    }

    static void setOutState(Context context, String json) {
        prefs(context).edit().putString("outState", json).apply();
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

    private static final java.util.regex.Pattern DLT_SENDER = java.util.regex.Pattern.compile("^(?:[A-Z]{2}-)?([A-Z0-9]{6})(?:-[A-Z])?$");
    private static final java.util.regex.Pattern BANK_TEXT = java.util.regex.Pattern.compile("(?i)(?:rs\\.?|inr|₹)\\s*[\\d,]+(?:\\.\\d{1,2})?.*?(?:debited|credited|spent|withdrawn|received|deposited|a/c|acct|account)|(?:debited|credited|spent|withdrawn|received|deposited|a/c|acct|account).*?(?:rs\\.?|inr|₹)\\s*[\\d,]+");
    private static final java.util.regex.Pattern BANK_WORD = java.util.regex.Pattern.compile("\\b(Bank of [A-Z][a-z]+|[A-Z][A-Za-z]+ (?:Bank|SFB))\\b");

    // The six-letter name in a bank-style sender id (UNTBNK in JM-UNTBNK-S), or null for a phone number or anything else.
    static String senderName(String sender) {
        if (sender == null) {
            return null;
        }
        java.util.regex.Matcher matcher = DLT_SENDER.matcher(sender.trim().toUpperCase(Locale.ROOT));
        return matcher.matches() && !matcher.group(1).chars().allMatch(Character::isDigit) ? matcher.group(1) : null;
    }

    // Whether an SMS text reads like a bank transaction: an amount next to debited, credited, received or an account word.
    static boolean looksLikeBank(String body) {
        return body != null && BANK_TEXT.matcher(body.replaceAll("\\s+", " ")).find();
    }

    // A bank name written in the text ("Unity Bank", "Bank of India", "Unity SFB"), or "".
    static String bankWord(String body) {
        if (body == null) {
            return "";
        }
        java.util.regex.Matcher matcher = BANK_WORD.matcher(body);
        return matcher.find() ? matcher.group(1) : "";
    }

    // Unknown senders whose SMS looked like bank alerts, newest first (at most 20): the sender name, the bank word from the text and when. Never the text.
    static JSONArray foundSenders(Context context) {
        try {
            return new JSONArray(prefs(context).getString("found", "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    // Records a found sender; false when it was already listed or was marked not a bank.
    static boolean addFound(Context context, String name, String hint) {
        if (isIgnored(context, name)) {
            return false;
        }
        JSONArray now = foundSenders(context);
        for (int i = 0; i < now.length(); i++) {
            JSONObject item = now.optJSONObject(i);
            if (item != null && name.equals(item.optString("sender"))) {
                return false;
            }
        }
        JSONArray next = new JSONArray();
        try {
            next.put(new JSONObject().put("sender", name).put("hint", hint).put("at", System.currentTimeMillis()));
        } catch (JSONException e) {
            return false;
        }
        for (int i = 0; i < now.length() && next.length() < 20; i++) {
            next.put(now.opt(i));
        }
        prefs(context).edit().putString("found", next.toString()).apply();
        return true;
    }

    static void removeFound(Context context, String name) {
        JSONArray now = foundSenders(context);
        JSONArray next = new JSONArray();
        for (int i = 0; i < now.length(); i++) {
            JSONObject item = now.optJSONObject(i);
            if (item != null && !name.equals(item.optString("sender"))) {
                next.put(item);
            }
        }
        prefs(context).edit().putString("found", next.toString()).apply();
    }

    // A sender the user said is not a bank is never offered again.
    static void ignoreSender(Context context, String name) {
        removeFound(context, name);
        String ignored = prefs(context).getString("ignored", "");
        prefs(context).edit().putString("ignored", ignored.isEmpty() ? name : ignored + "," + name).apply();
    }

    static boolean isIgnored(Context context, String name) {
        String ignored = prefs(context).getString("ignored", "");
        return !ignored.isEmpty() && ("," + ignored + ",").contains("," + name + ",");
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
