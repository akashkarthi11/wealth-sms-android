package com.wealth.sms;

import android.content.Context;
import android.content.SharedPreferences;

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

    static String last(Context context) {
        return prefs(context).getString("last", "");
    }

    static void setLast(Context context, String text) {
        prefs(context).edit().putString("last", text).apply();
    }

    static String queue(Context context) {
        return prefs(context).getString("queue", "[]");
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
