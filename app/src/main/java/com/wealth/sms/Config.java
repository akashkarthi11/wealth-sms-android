package com.wealth.sms;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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

    // The banks the owner has in Wealth, as last fetched (names only).
    static List<String> wealthBanks(Context context) {
        List<String> list = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs(context).getString("wealthBanks", "[]"));
            for (int i = 0; i < array.length(); i++) {
                list.add(array.getString(i));
            }
        } catch (JSONException e) {
            list.clear();
        }
        return list;
    }

    static void setWealthBanks(Context context, List<String> banks) {
        prefs(context).edit().putString("wealthBanks", new JSONArray(banks).toString()).apply();
    }

    // Which SMS sender name(s) to read for each Wealth bank, as the user decided; a bank not decided yet gets a guess from its name.
    static String sender(Context context, String bank) {
        try {
            JSONObject map = new JSONObject(prefs(context).getString("senders", "{}"));
            if (map.has(bank)) {
                return map.getString(bank);
            }
        } catch (JSONException e) {
            // fall through to the guess
        }
        return guessSender(bank);
    }

    // Saves the sender names per bank and makes the read filter from them (every name, once). Returns the filter.
    static String setSenders(Context context, Map<String, String> senders) {
        JSONObject map = new JSONObject();
        LinkedHashSet<String> names = new LinkedHashSet<>();
        try {
            for (Map.Entry<String, String> entry : senders.entrySet()) {
                String value = entry.getValue() == null ? "" : entry.getValue().trim();
                map.put(entry.getKey(), value);
                for (String part : value.split(",")) {
                    String name = part.trim().toUpperCase(Locale.ROOT);
                    if (!name.isEmpty()) {
                        names.add(name);
                    }
                }
            }
        } catch (JSONException e) {
            return banks(context);
        }
        String filter = String.join(",", names);
        prefs(context).edit().putString("senders", map.toString()).putString("banks", filter).apply();
        return filter;
    }

    // "HDFC Bank" -> "HDFC", "Slice" -> "SLICE": the first word, which is what most bank sender ids contain.
    static String guessSender(String bank) {
        String first = bank == null ? "" : bank.trim().split("[\\s,./-]+")[0];
        return first.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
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
