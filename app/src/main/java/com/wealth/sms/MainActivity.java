package com.wealth.sms;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.os.Bundle;
import android.provider.Telephony;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

// The one screen: paste the link code from Wealth (Connections > SMS), allow SMS access, and see what was last sent. Nothing here shows or stores the SMS text.
public class MainActivity extends Activity {

    private static final int PERMISSION_CODE = 7;
    private static final long RECENT_DAYS = 30L;

    private TextView status;
    private TextView last;
    private EditText code;
    private EditText banks;
    private TextView banksLabel;
    private Button saveBanks;
    private TextView bankTitle;
    private TextView bankHint;
    private LinearLayout bankRows;
    private Button refreshBanks;
    private Button connect;
    private Button sendRecent;
    private Button disconnect;
    private TextView autoStatus;
    private Button allowSms;
    private Button allowBackground;
    private Button syncInterval;
    private TextView syncStatus;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        root.setPadding(pad, pad, pad, pad);

        root.addView(text("Wealth SMS", 22, true));
        root.addView(text("Sends your bank SMS to Wealth so they become transactions. Only SMS from the bank names below are read.", 14, false));

        status = text("", 16, true);
        status.setPadding(0, dp(16), 0, dp(4));
        root.addView(status);

        code = new EditText(this);
        code.setHint("Paste the link from Wealth");
        code.setSingleLine(true);
        root.addView(code);

        connect = button("Connect");
        connect.setOnClickListener(v -> connectNow());
        root.addView(connect);

        bankTitle = text("Banks in Wealth", 16, true);
        root.addView(bankTitle);
        bankHint = text("The SMS sender names read for each bank are shared by Wealth. If a bank shows none, or your bank sends under another id, add it: it works on this phone at once and for everyone once the administrator approves it.", 13, false);
        root.addView(bankHint);
        bankRows = new LinearLayout(this);
        bankRows.setOrientation(LinearLayout.VERTICAL);
        root.addView(bankRows);
        refreshBanks = button("Refresh banks from Wealth");
        refreshBanks.setOnClickListener(v -> fetchBanksNow());
        root.addView(refreshBanks);

        banksLabel = text("Sender names to read (comma separated)", 13, false);
        root.addView(banksLabel);
        banks = new EditText(this);
        banks.setSingleLine(true);
        banks.setText(Config.banks(this));
        root.addView(banks);
        saveBanks = button("Save sender names");
        saveBanks.setOnClickListener(v -> {
            Config.setBanks(this, banks.getText().toString().trim());
            refresh("Sender names saved.");
        });
        root.addView(saveBanks);

        autoStatus = text("", 14, false);
        autoStatus.setPadding(0, dp(16), 0, dp(4));
        root.addView(autoStatus);
        allowSms = button("Allow SMS access");
        allowSms.setOnClickListener(v -> askReceive());
        root.addView(allowSms);
        allowBackground = button("Allow running in the background");
        allowBackground.setOnClickListener(v -> openBatterySettings());
        root.addView(allowBackground);

        syncInterval = button("");
        syncInterval.setOnClickListener(v -> cycleInterval());
        root.addView(syncInterval);
        syncStatus = text("", 13, false);
        root.addView(syncStatus);

        sendRecent = button("Send the last 30 days of bank SMS");
        sendRecent.setOnClickListener(v -> sendRecentNow());
        root.addView(sendRecent);

        disconnect = button("Disconnect this phone");
        disconnect.setOnClickListener(v -> {
            Config.unlink(this);
            SyncJob.schedule(this);
            refresh("Disconnected. Also disconnect the phone in Wealth > Connections.");
        });
        root.addView(disconnect);

        last = text("", 14, false);
        last.setPadding(0, dp(16), 0, 0);
        root.addView(last);

        TextView about = text("Wealth SMS " + BuildConfig.VERSION_NAME + " · Reads only SMS from the bank names you choose; the text is never stored. Privacy policy: " + privacyUrl(), 12, false);
        about.setPadding(0, dp(24), 0, 0);
        root.addView(about);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
        refresh(null);
        if (Config.consented(this)) {
            handleLink(getIntent());
        } else {
            askConsent(getIntent());
        }
    }

    // First run: say what the app does and ask to go on before any permission is requested. Declining closes the app.
    private void askConsent(android.content.Intent pending) {
        new AlertDialog.Builder(this)
                .setTitle("Before you start")
                .setMessage("Wealth SMS reads SMS on this phone only from the bank names you choose, and sends each bank SMS to your own Wealth, where it becomes a transaction.\n\n"
                        + "The SMS text is not stored by the app or by Wealth. Nothing is shared with anyone else. You can disconnect at any time.\n\n"
                        + "Privacy policy: " + privacyUrl())
                .setCancelable(false)
                .setPositiveButton("I agree", (dialog, which) -> {
                    Config.setConsented(this);
                    handleLink(pending);
                })
                .setNegativeButton("Not now", (dialog, which) -> finish())
                .show();
    }

    private String privacyUrl() {
        String server = Config.server(this);
        return (server.isEmpty() ? "https://wealthapp-pro.vercel.app" : server) + "/privacy";
    }

    private void askReceive() {
        if (checkSelfPermission(Manifest.permission.RECEIVE_SMS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] { Manifest.permission.RECEIVE_SMS }, PERMISSION_CODE);
        }
    }

    @Override
    protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleLink(intent);
    }

    // Opened from Wealth's link page (wealthsms://connect?address=...&token=...): link this phone and ask for SMS access.
    private void handleLink(android.content.Intent intent) {
        android.net.Uri data = intent == null ? null : intent.getData();
        if (data == null || !"wealthsms".equals(data.getScheme())) {
            return;
        }
        String[] parsed = Config.parseCode(data.getQueryParameter("address") + "|" + data.getQueryParameter("token"));
        if (parsed == null) {
            refresh("That link is not valid. Make a new one in Wealth > Connections > SMS.");
            return;
        }
        Config.link(this, parsed[0], parsed[1]);
        SyncJob.schedule(this);
        askReceive();
        fetchBanksNow();
        refresh("Linked. Allow SMS access when asked.");
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh(null);
        SyncJob.schedule(this);
        if (Config.linked(this) && Config.banksStale(this)) {
            fetchBanksNow();
        }
    }

    private void connectNow() {
        String[] parsed = Config.parseCode(code.getText().toString());
        if (parsed == null) {
            refresh("That is not a Wealth link. In Wealth open Connections > SMS, tap Connect a phone and copy the link.");
            return;
        }
        Config.link(this, parsed[0], parsed[1]);
        SyncJob.schedule(this);
        code.setText("");
        askReceive();
        refresh("Linked. Allow SMS access when asked.");
        fetchBanksNow();
    }

    // Asks Wealth for the owner's banks and shows one row per bank. Without any bank the plain sender list stays in use.
    private void fetchBanksNow() {
        if (!Config.linked(this)) {
            return;
        }
        refreshBanks.setEnabled(false);
        new Thread(() -> {
            String[] error = new String[1];
            JSONArray fetched = Sender.fetchBanks(this, error);
            runOnUiThread(() -> {
                refreshBanks.setEnabled(true);
                if (fetched == null) {
                    refresh("Banks could not be read from Wealth: " + error[0]);
                    return;
                }
                Config.setWealthBanks(this, fetched);
                showBankRows();
                refresh(fetched.length() == 0 ? "No bank accounts in Wealth yet. Add them on Banks, then refresh here." : fetched.length() + " banks read from Wealth. Reading SMS from: " + Config.banks(this));
            });
        }).start();
    }

    // One block per bank: its sender names (own suggestions marked "waiting for approval"), and a field to add one.
    private void showBankRows() {
        bankRows.removeAllViews();
        JSONArray banksNow = Config.wealthBanks(this);
        for (int i = 0; i < banksNow.length(); i++) {
            JSONObject item = banksNow.optJSONObject(i);
            if (item == null) {
                continue;
            }
            String bank = item.optString("bank");
            JSONArray senders = item.optJSONArray("senders");
            JSONArray pending = item.optJSONArray("pending");
            StringBuilder names = new StringBuilder();
            for (int j = 0; senders != null && j < senders.length(); j++) {
                String name = senders.optString(j);
                boolean waiting = false;
                for (int k = 0; pending != null && k < pending.length(); k++) {
                    waiting |= name.equals(pending.optString(k));
                }
                names.append(j == 0 ? "" : ", ").append(name).append(waiting ? " (waiting for approval)" : "");
            }
            bankRows.addView(text(bank, 14, true));
            bankRows.addView(text(names.length() == 0 ? "No sender name yet. Add the id your bank's SMS come from." : "Reads SMS from: " + names, 13, false));
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            EditText field = new EditText(this);
            field.setSingleLine(true);
            field.setHint("Add a sender name, e.g. HDFCBK");
            field.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            line.addView(field);
            Button add = button("Add");
            add.setOnClickListener(v -> suggestNow(bank, field.getText().toString(), add));
            line.addView(add);
            bankRows.addView(line);
        }
        banks.setText(Config.banks(this));
    }

    private void suggestNow(String bank, String sender, Button add) {
        String name = sender.trim().toUpperCase(java.util.Locale.ROOT);
        if (name.isEmpty()) {
            refresh("Type the sender name first (the part of the sender id, for example HDFCBK).");
            return;
        }
        add.setEnabled(false);
        new Thread(() -> {
            String[] error = new String[1];
            JSONObject updated = Sender.suggest(this, bank, name, error);
            runOnUiThread(() -> {
                add.setEnabled(true);
                if (updated == null) {
                    refresh("Could not add " + name + ": " + error[0]);
                    return;
                }
                Config.updateWealthBank(this, updated);
                showBankRows();
                refresh(name + " added for " + bank + ". It is read on this phone now and shared with everyone once approved.");
            });
        }).start();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        boolean readAsked = permissions.length > 0 && Manifest.permission.READ_SMS.equals(permissions[0]);
        if (readAsked) {
            refresh(hasReadAccess() ? "Older SMS can be read now. The timed catch-up and Send the last 30 days can use them." : "Reading older SMS was not allowed. New bank SMS are still sent as they arrive; the timed catch-up cannot run.");
        } else {
            refresh(hasReceiveAccess() ? "SMS access allowed. New bank SMS will be sent as they arrive." : "SMS access was not allowed, so nothing can be read.");
        }
    }

    // Off, 15 min, 30 min, 1 hour, 3 hours, then off again. The catch-up needs to read older SMS, asked for once.
    private void cycleInterval() {
        long[] steps = { 0, 15, 30, 60, 180 };
        long current = Config.syncMinutes(this);
        long next = steps[0];
        for (int i = 0; i < steps.length; i++) {
            if (steps[i] == current) {
                next = steps[(i + 1) % steps.length];
            }
        }
        Config.setSyncMinutes(this, next);
        SyncJob.schedule(this);
        if (next > 0 && !hasReadAccess()) {
            requestPermissions(new String[] { Manifest.permission.READ_SMS }, PERMISSION_CODE);
        }
        refresh(next == 0 ? "Timed catch-up is off." : "Timed catch-up every " + intervalText(next) + ".");
    }

    private static String intervalText(long minutes) {
        return minutes >= 60 ? (minutes / 60) + (minutes == 60 ? " hour" : " hours") : minutes + " minutes";
    }

    // True when the phone lets this app run while it is not on screen; otherwise bank SMS may arrive without the app being woken.
    private boolean runsInBackground() {
        android.os.PowerManager power = (android.os.PowerManager) getSystemService(POWER_SERVICE);
        return power != null && power.isIgnoringBatteryOptimizations(getPackageName());
    }

    // Asks the phone to exempt this app from battery limits; falls back to the app info page.
    private void openBatterySettings() {
        try {
            android.content.Intent intent = new android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            intent.setData(android.net.Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception e) {
            android.content.Intent intent = new android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(android.net.Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        }
    }

    private boolean hasReceiveAccess() {
        return checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED;
    }

    // Asked only for the 30-day catch-up, never at connect time.
    private boolean hasReadAccess() {
        return checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED;
    }

    // Reads the inbox for bank SMS of the last 30 days and sends them; Wealth skips any it already has, so this is safe to repeat.
    private void sendRecentNow() {
        if (!Config.linked(this)) {
            refresh("Connect this phone first.");
            return;
        }
        if (!hasReadAccess()) {
            requestPermissions(new String[] { Manifest.permission.READ_SMS }, PERMISSION_CODE);
            return;
        }
        sendRecent.setEnabled(false);
        refresh("Sending…");
        new Thread(() -> {
            List<Msg> found = new ArrayList<>();
            long since = System.currentTimeMillis() - RECENT_DAYS * 24L * 3600L * 1000L;
            try (Cursor cursor = getContentResolver().query(Telephony.Sms.Inbox.CONTENT_URI, new String[] { "address", "body", "date" }, "date > ?",
                    new String[] { String.valueOf(since) }, "date ASC")) {
                while (cursor != null && cursor.moveToNext()) {
                    String sender = cursor.getString(0);
                    if (Config.isBank(this, sender)) {
                        long at = cursor.getLong(2);
                        found.add(new Msg(String.valueOf(at), sender, cursor.getString(1), at));
                    }
                }
            } catch (Exception e) {
                runOnUiThread(() -> {
                    sendRecent.setEnabled(true);
                    refresh("The messages could not be read.");
                });
                return;
            }
            String count = found.size() + " bank SMS found. ";
            Sender.Result result = Sender.sendOrQueue(this, found);
            Config.setLast(this, count + result.text);
            runOnUiThread(() -> {
                sendRecent.setEnabled(true);
                refresh(null);
            });
        }).start();
    }

    private void refresh(String message) {
        boolean linked = Config.linked(this);
        status.setText(linked ? "Connected to " + Config.server(this) : "Not connected");
        connect.setVisibility(linked ? View.GONE : View.VISIBLE);
        code.setVisibility(linked ? View.GONE : View.VISIBLE);
        sendRecent.setVisibility(linked ? View.VISIBLE : View.GONE);
        disconnect.setVisibility(linked ? View.VISIBLE : View.GONE);
        // Per-bank rows when Wealth gave banks; otherwise the plain sender list.
        boolean rows = linked && Config.wealthBanks(this).length() > 0;
        int rowsShown = rows ? View.VISIBLE : View.GONE;
        bankTitle.setVisibility(linked ? View.VISIBLE : View.GONE);
        bankHint.setVisibility(rowsShown);
        bankRows.setVisibility(rowsShown);
        refreshBanks.setVisibility(linked ? View.VISIBLE : View.GONE);
        banksLabel.setVisibility(rows ? View.GONE : View.VISIBLE);
        banks.setVisibility(rows ? View.GONE : View.VISIBLE);
        saveBanks.setVisibility(rows ? View.GONE : View.VISIBLE);
        boolean sms = linked && hasReceiveAccess();
        boolean background = linked && runsInBackground();
        String auto;
        if (!linked) {
            auto = "";
        } else if (sms && background) {
            auto = "Automatic sending: on. New bank SMS go to Wealth as they arrive.";
        } else if (!sms) {
            auto = "Automatic sending: off. SMS access is not allowed, so new bank SMS are not seen.";
        } else {
            auto = "Automatic sending: may stop. The phone limits this app in the background. Allow it below; on OnePlus, Oppo and Xiaomi also turn on Auto-launch in the app info.";
        }
        String seen = Config.lastSeen(this);
        autoStatus.setText(seen.isEmpty() ? auto : auto + "\n" + seen);
        autoStatus.setVisibility(linked ? View.VISIBLE : View.GONE);
        allowSms.setVisibility(linked && !sms ? View.VISIBLE : View.GONE);
        allowBackground.setVisibility(linked && sms && !background ? View.VISIBLE : View.GONE);
        long minutes = Config.syncMinutes(this);
        syncInterval.setText(minutes == 0 ? "Timed catch-up: off (tap to turn on)" : "Timed catch-up: every " + intervalText(minutes) + " (tap to change)");
        syncInterval.setVisibility(linked ? View.VISIBLE : View.GONE);
        String sync = Config.lastSync(this);
        syncStatus.setText(sync);
        syncStatus.setVisibility(linked && !sync.isEmpty() ? View.VISIBLE : View.GONE);
        if (message != null) {
            Config.setLast(this, message);
        }
        last.setText(Config.last(this));
    }

    private TextView text(String value, int size, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        if (bold) {
            view.setTypeface(view.getTypeface(), android.graphics.Typeface.BOLD);
        }
        view.setPadding(0, dp(6), 0, dp(6));
        return view;
    }

    private Button button(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        return button;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
