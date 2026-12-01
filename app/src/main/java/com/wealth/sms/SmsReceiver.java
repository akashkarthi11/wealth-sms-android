package com.wealth.sms;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Telephony;
import android.telephony.SmsMessage;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;

// Called by Android for every SMS that arrives. Only a message from a chosen bank name is sent on; anything else is ignored and never stored.
public class SmsReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction()) || !Config.linked(context)) {
            return;
        }
        SmsMessage[] parts = Telephony.Sms.Intents.getMessagesFromIntent(intent);
        if (parts == null || parts.length == 0 || parts[0] == null) {
            return;
        }
        String sender = parts[0].getOriginatingAddress();
        String when = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(new java.util.Date());
        StringBuilder body = new StringBuilder();
        for (SmsMessage part : parts) {
            if (part != null && part.getMessageBody() != null) {
                body.append(part.getMessageBody());
            }
        }
        if (!Config.isBank(context, sender)) {
            // An unknown sender whose text reads like a bank alert is remembered by its sender id (never the text) and offered on the screen.
            String name = Config.senderName(sender);
            if (name != null && Config.looksLikeBank(body.toString()) && Config.addFound(context, name, Config.bankWord(body.toString()))) {
                Config.setLastSeen(context, "Last SMS seen at " + when + " from " + sender + ": looks like a bank alert from a new sender. Open the app to add it.");
                Notify.found(context, name, Config.bankWord(body.toString()));
            } else {
                Config.setLastSeen(context, "Last SMS seen at " + when + " from " + sender + ": not a bank name, ignored.");
            }
            return;
        }
        Config.setLastSeen(context, "Last SMS seen at " + when + " from " + sender + ": sent to Wealth.");
        long at = parts[0].getTimestampMillis();
        final Context app = context.getApplicationContext();
        final List<Msg> messages = new ArrayList<>();
        messages.add(new Msg(String.valueOf(at), sender, body.toString(), at));
        final PendingResult pending = goAsync();
        new Thread(() -> {
            try {
                Sender.Result result = Sender.sendOrQueue(app, messages);
                Config.setLast(app, result.text);
                Config.amendLastSeen(app, result.text);
                if (result.ok) {
                    Notify.sent(app, "Bank SMS from " + sender + ". " + result.text);
                }
                // Now and then also pick up sender names an admin approved since, without the app being opened.
                if (Config.banksStale(app)) {
                    JSONArray banks = Sender.fetchBanks(app, new String[1]);
                    if (banks != null) {
                        Config.setWealthBanks(app, banks);
                    }
                }
            } finally {
                pending.finish();
            }
        }).start();
    }
}
