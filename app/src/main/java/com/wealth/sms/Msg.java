package com.wealth.sms;

import org.json.JSONException;
import org.json.JSONObject;

// One SMS: its id on the phone, the sender name, the text and when it arrived (epoch milliseconds).
final class Msg {

    final String id;
    final String sender;
    final String body;
    final long at;

    Msg(String id, String sender, String body, long at) {
        this.id = id;
        this.sender = sender;
        this.body = body;
        this.at = at;
    }

    JSONObject toJson() throws JSONException {
        JSONObject json = new JSONObject();
        json.put("id", id);
        json.put("sender", sender);
        json.put("body", body);
        json.put("at", at);
        return json;
    }

    static Msg fromJson(JSONObject json) {
        return new Msg(json.optString("id"), json.optString("sender"), json.optString("body"), json.optLong("at"));
    }
}
