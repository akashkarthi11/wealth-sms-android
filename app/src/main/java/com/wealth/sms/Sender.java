package com.wealth.sms;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

// Sends bank SMS to Wealth (at most 50 at a time). A message that could not be sent because Wealth could not be reached waits on the phone and goes with the next one.
final class Sender {

    private static final int BATCH = 50;
    private static final int QUEUE_MAX = 200;

    private Sender() {
    }

    static final class Result {
        boolean ok;
        boolean unlinked;
        boolean retry;
        String text = "";
    }

    // Sends the new messages together with any that were waiting. Returns the last batch's result (or the first failure).
    static synchronized Result sendOrQueue(Context context, List<Msg> fresh) {
        List<Msg> all = loadQueue(context);
        all.addAll(fresh);
        Result outcome = new Result();
        outcome.ok = true;
        outcome.text = "Nothing to send.";
        int sentOk = 0;
        int index = 0;
        while (index < all.size()) {
            List<Msg> batch = new ArrayList<>(all.subList(index, Math.min(index + BATCH, all.size())));
            Result result = push(context, batch);
            if (result.ok) {
                sentOk += batch.size();
                Config.markSent(context, batch);
                outcome = result;
                index += batch.size();
                continue;
            }
            if (result.unlinked) {
                saveQueue(context, new ArrayList<Msg>());
                return result;
            }
            if (result.retry) {
                saveQueue(context, all.subList(index, all.size()));
                result.text = result.text + " " + (all.size() - index) + " waiting to send; retried as soon as the network is back.";
                SyncJob.retrySoon(context);
                return result;
            }
            // Wealth refused this batch for good (a bad message): drop it and go on.
            outcome = result;
            index += batch.size();
        }
        saveQueue(context, new ArrayList<Msg>());
        if (sentOk > 0 && outcome.ok) {
            outcome.text = outcome.text + (all.size() > BATCH ? " (" + sentOk + " messages sent)" : "");
        }
        return outcome;
    }

    private static Result push(Context context, List<Msg> messages) {
        Result result = new Result();
        String server = Config.server(context);
        String token = Config.token(context);
        if (server.isEmpty() || token.isEmpty()) {
            result.unlinked = true;
            result.text = "This phone is not linked.";
            return result;
        }
        HttpURLConnection connection = null;
        try {
            JSONArray array = new JSONArray();
            for (Msg message : messages) {
                array.put(message.toJson());
            }
            JSONObject body = new JSONObject();
            body.put("token", token);
            body.put("messages", array);
            body.put("status", Config.status(context));
            byte[] data = body.toString().getBytes(StandardCharsets.UTF_8);

            connection = (HttpURLConnection) new URL(server + "/api/sms-ingest/push").openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(65000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setFixedLengthStreamingMode(data.length);
            try (OutputStream out = connection.getOutputStream()) {
                out.write(data);
            }
            int code = connection.getResponseCode();
            InputStream stream = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String text = stream == null ? "" : read(stream);
            JSONObject json = text.isEmpty() ? new JSONObject() : new JSONObject(text);
            if (code == 200 && json.optBoolean("ok")) {
                JSONObject counts = json.optJSONObject("result");
                result.ok = true;
                result.text = counts == null ? "Sent." : "Read " + counts.optInt("read") + ": " + counts.optInt("saved") + " saved, " + counts.optInt("review") + " to review, "
                        + counts.optInt("duplicates") + " already had, " + counts.optInt("skipped") + " not bank messages."
                        + (counts.optInt("bills") > 0 ? " " + counts.optInt("bills") + " due notices noted for Bills." : "");
                return result;
            }
            String errorCode = json.optString("errorCode");
            result.unlinked = "6077".equals(errorCode);
            result.retry = code >= 500 || "6079".equals(errorCode);
            result.text = json.optString("error", "Wealth answered with error " + code + ".");
            return result;
        } catch (Exception e) {
            result.retry = true;
            result.text = "Could not reach Wealth.";
            return result;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    // Asks Wealth which banks this phone's owner has there, each with the shared sender names. Returns the JSON array of {bank, senders, pending}, or null with the reason in error[0].
    static JSONArray fetchBanks(Context context, String[] error) {
        JSONObject json = call(context, "/api/sms-ingest/banks", new JSONObject(), error);
        return json == null ? null : json.optJSONArray("banks");
    }

    // Suggests a sender name for one of the owner's banks. Returns that bank's {bank, senders, pending}, or null with the reason in error[0].
    static JSONObject suggest(Context context, String bank, String sender, String[] error) {
        JSONObject body = new JSONObject();
        try {
            body.put("bank", bank);
            body.put("sender", sender);
        } catch (Exception e) {
            error[0] = "Bad name.";
            return null;
        }
        JSONObject json = call(context, "/api/sms-ingest/suggest", body, error);
        return json == null ? null : json.optJSONObject("bank");
    }

    // One call to Wealth with this phone's token added to the body. Returns the answer when it says ok, else null with the reason in error[0].
    private static JSONObject call(Context context, String path, JSONObject body, String[] error) {
        String server = Config.server(context);
        String token = Config.token(context);
        if (server.isEmpty() || token.isEmpty()) {
            error[0] = "This phone is not linked.";
            return null;
        }
        HttpURLConnection connection = null;
        try {
            body.put("token", token);
            body.put("status", Config.status(context));
            byte[] data = body.toString().getBytes(StandardCharsets.UTF_8);
            connection = (HttpURLConnection) new URL(server + path).openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(65000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setFixedLengthStreamingMode(data.length);
            try (OutputStream out = connection.getOutputStream()) {
                out.write(data);
            }
            int code = connection.getResponseCode();
            InputStream stream = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String text = stream == null ? "" : read(stream);
            JSONObject json = text.isEmpty() ? new JSONObject() : new JSONObject(text);
            if (code == 200 && json.optBoolean("ok")) {
                return json;
            }
            error[0] = json.optString("error", "Wealth answered with error " + code + ".");
            return null;
        } catch (Exception e) {
            error[0] = "Could not reach Wealth.";
            return null;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static String read(InputStream stream) throws java.io.IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[2048];
        int count;
        while ((count = stream.read(buffer)) > 0) {
            bytes.write(buffer, 0, count);
        }
        return bytes.toString("UTF-8");
    }

    private static List<Msg> loadQueue(Context context) {
        List<Msg> list = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(Config.queue(context));
            for (int i = 0; i < array.length(); i++) {
                list.add(Msg.fromJson(array.getJSONObject(i)));
            }
        } catch (Exception e) {
            list.clear();
        }
        return list;
    }

    private static void saveQueue(Context context, List<Msg> messages) {
        JSONArray array = new JSONArray();
        int from = Math.max(0, messages.size() - QUEUE_MAX);
        try {
            for (int i = from; i < messages.size(); i++) {
                array.put(messages.get(i).toJson());
            }
        } catch (Exception e) {
            array = new JSONArray();
        }
        Config.setQueue(context, array.toString());
    }
}
