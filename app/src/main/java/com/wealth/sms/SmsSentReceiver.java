package com.wealth.sms;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

// The radio's answer for one part of a reminder SMS the app sent; it is passed to Outbox, which tells Wealth.
public class SmsSentReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        String id = intent.getStringExtra("id");
        String to = intent.getStringExtra("to");
        if (id == null) {
            return;
        }
        int code = getResultCode();
        PendingResult pending = goAsync();
        Context app = context.getApplicationContext();
        new Thread(() -> {
            try {
                Outbox.partResult(app, id, to == null ? "**" : to, code == Activity.RESULT_OK, code == Activity.RESULT_OK ? null : Outbox.reasonOf(code));
            } finally {
                pending.finish();
            }
        }).start();
    }
}
