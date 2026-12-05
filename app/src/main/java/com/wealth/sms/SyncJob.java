package com.wealth.sms;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.provider.Telephony;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;

// The timed catch-up: every chosen interval, reads the inbox for bank SMS that arrived since the last run and sends them, in case the phone did not wake the receiver. Wealth skips duplicates.
public class SyncJob extends JobService {

    private static final int JOB_ID = 11;
    private static final int RETRY_ID = 12;
    private static final long FIRST_LOOKBACK = 24L * 60 * 60 * 1000;

    // After a failed push: one run as soon as the phone has a network, backing off a minute, two, four... while Wealth stays unreachable.
    static void retrySoon(Context context) {
        JobScheduler scheduler = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (scheduler == null || !Config.linked(context)) {
            return;
        }
        try {
            scheduler.schedule(new JobInfo.Builder(RETRY_ID, new ComponentName(context, SyncJob.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setBackoffCriteria(60 * 1000, JobInfo.BACKOFF_POLICY_EXPONENTIAL)
                    .build());
        } catch (RuntimeException e) {
            // Without the job the queue still goes with the next SMS, the next catch-up or the next time the app is opened.
        }
    }

    // Sends what waits in the queue, if anything. True when nothing waits any more.
    static boolean flushQueue(Context context) {
        if ("[]".equals(Config.queue(context))) {
            return true;
        }
        Sender.Result result = Sender.sendOrQueue(context, new ArrayList<>());
        return result.ok || !result.retry;
    }

    // Schedules (or cancels, for interval 0) the catch-up: 15 minutes and up is a periodic job Android keeps across reboots; 1 to 14 minutes is the Watcher timer, put back by BootReceiver.
    static void schedule(Context context) {
        JobScheduler scheduler = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (scheduler == null) {
            return;
        }
        long minutes = Config.syncMinutes(context);
        if (minutes <= 0 || !Config.linked(context)) {
            scheduler.cancel(JOB_ID);
            Watcher.stop(context);
            return;
        }
        if (minutes < 15) {
            scheduler.cancel(JOB_ID);
            Watcher.start(context);
            return;
        }
        Watcher.stop(context);
        try {
            JobInfo job = new JobInfo.Builder(JOB_ID, new ComponentName(context, SyncJob.class))
                    .setPeriodic(minutes * 60 * 1000)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPersisted(true)
                    .build();
            scheduler.schedule(job);
        } catch (RuntimeException e) {
            // A phone that refuses the job keeps the instant sending and the manual catch-up; the screen is never taken down for it.
            Config.setLastSync(context, "The timed catch-up could not be scheduled on this phone.");
        }
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        boolean retry = params.getJobId() == RETRY_ID;
        new Thread(() -> {
            boolean again = false;
            try {
                if (retry) {
                    again = !flushQueue(getApplicationContext());
                } else {
                    run(getApplicationContext());
                }
            } finally {
                jobFinished(params, again);
            }
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }

    // Sends the bank SMS received since the last run (the first run looks back a day) and refreshes the bank list when it is old.
    static void run(Context context) {
        if (!Config.linked(context)) {
            return;
        }
        try {
            Outbox.run(context);
        } catch (RuntimeException e) {
            // A reminder problem never stops the bank SMS catch-up below.
        }
        if (context.checkSelfPermission(android.Manifest.permission.READ_SMS) != PackageManager.PERMISSION_GRANTED) {
            Config.setLastSync(context, "Catch-up could not read SMS: allow reading older SMS (tap Send the last 30 days once).");
            return;
        }
        long since = Config.lastSyncAt(context);
        if (since <= 0) {
            since = System.currentTimeMillis() - FIRST_LOOKBACK;
        }
        long now = System.currentTimeMillis();
        List<Msg> found = new ArrayList<>();
        try (Cursor cursor = context.getContentResolver().query(Telephony.Sms.Inbox.CONTENT_URI, new String[] { "address", "body", "date" }, "date > ?",
                new String[] { String.valueOf(since) }, "date ASC")) {
            while (cursor != null && cursor.moveToNext()) {
                String sender = cursor.getString(0);
                long at = cursor.getLong(2);
                // Only bank SMS the receiver did not already send; Wealth would skip them anyway, but not sending them saves the data and the battery.
                if (Config.isBank(context, sender)) {
                    if (!Config.wasSent(context, String.valueOf(at))) {
                        found.add(new Msg(String.valueOf(at), sender, cursor.getString(1), at));
                    }
                } else {
                    // An unknown sender whose text reads like a bank alert is offered on the screen (sender id only).
                    String name = Config.senderName(sender);
                    String body = cursor.getString(1);
                    if (name != null && Config.looksLikeBank(body) && Config.addFound(context, name, Config.bankWord(body))) {
                        Notify.found(context, name, Config.bankWord(body));
                    }
                }
            }
        } catch (Exception e) {
            Config.setLastSync(context, "Catch-up could not read the inbox.");
            return;
        }
        String when = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(new java.util.Date(now));
        if (found.isEmpty()) {
            // Nothing new, but anything still waiting from a failed push goes now.
            boolean clear = flushQueue(context);
            Config.setLastSyncAt(context, now);
            Config.setLastSync(context, "Catch-up at " + when + ": no new bank SMS." + (clear ? "" : " Earlier SMS still waiting: Wealth could not be reached."));
        } else {
            Sender.Result result = Sender.sendOrQueue(context, found);
            if (result.ok) {
                Notify.sent(context, found.size() + " bank SMS caught up. " + result.text);
            }
            if (result.ok || !result.retry) {
                Config.setLastSyncAt(context, now);
            }
            Config.setLastSync(context, "Catch-up at " + when + ": " + found.size() + " bank SMS. " + result.text);
        }
        if (Config.banksStale(context)) {
            JSONArray banks = Sender.fetchBanks(context, new String[1]);
            if (banks != null) {
                Config.setWealthBanks(context, banks);
            }
        }
    }
}
