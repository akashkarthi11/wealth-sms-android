package com.wealth.sms;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Telephony;
import android.telephony.SmsMessage;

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
        if (!Config.isBank(context, sender)) {
            return;
        }
        StringBuilder body = new StringBuilder();
        for (SmsMessage part : parts) {
            if (part != null && part.getMessageBody() != null) {
                body.append(part.getMessageBody());
            }
        }
        long at = parts[0].getTimestampMillis();
        final Context app = context.getApplicationContext();
        final List<Msg> messages = new ArrayList<>();
        messages.add(new Msg(String.valueOf(at), sender, body.toString(), at));
        final PendingResult pending = goAsync();
        new Thread(() -> {
            try {
                Config.setLast(app, Sender.sendOrQueue(app, messages).text);
            } finally {
                pending.finish();
            }
        }).start();
    }
}
