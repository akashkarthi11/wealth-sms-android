package com.wealth.sms;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

// After a restart, puts the catch-up back: the periodic job survives on its own, the short-interval timer does not.
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            SyncJob.schedule(context);
        }
    }
}
