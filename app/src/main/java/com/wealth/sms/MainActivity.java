package com.wealth.sms;

import android.Manifest;
import android.app.Activity;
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
    private Button connect;
    private Button sendRecent;
    private Button disconnect;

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

        root.addView(text("Bank names to read (comma separated)", 13, false));
        banks = new EditText(this);
        banks.setSingleLine(true);
        banks.setText(Config.banks(this));
        root.addView(banks);
        Button saveBanks = button("Save bank names");
        saveBanks.setOnClickListener(v -> {
            Config.setBanks(this, banks.getText().toString().trim());
            refresh("Bank names saved.");
        });
        root.addView(saveBanks);

        sendRecent = button("Send the last 30 days of bank SMS");
        sendRecent.setOnClickListener(v -> sendRecentNow());
        root.addView(sendRecent);

        disconnect = button("Disconnect this phone");
        disconnect.setOnClickListener(v -> {
            Config.unlink(this);
            refresh("Disconnected. Also disconnect the phone in Wealth > Connections.");
        });
        root.addView(disconnect);

        last = text("", 14, false);
        last.setPadding(0, dp(16), 0, 0);
        root.addView(last);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
        refresh(null);
        handleLink(getIntent());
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
        requestPermissions(new String[] { Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS }, PERMISSION_CODE);
        refresh("Linked. Allow SMS access when asked.");
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh(null);
    }

    private void connectNow() {
        String[] parsed = Config.parseCode(code.getText().toString());
        if (parsed == null) {
            refresh("That is not a Wealth link. In Wealth open Connections > SMS, tap Connect a phone and copy the link.");
            return;
        }
        Config.link(this, parsed[0], parsed[1]);
        code.setText("");
        requestPermissions(new String[] { Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS }, PERMISSION_CODE);
        refresh("Linked. Allow SMS access when asked.");
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        refresh(hasSmsAccess() ? "SMS access allowed. New bank SMS will be sent as they arrive." : "SMS access was not allowed, so nothing can be read.");
    }

    private boolean hasSmsAccess() {
        return checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED;
    }

    // Reads the inbox for bank SMS of the last 30 days and sends them; Wealth skips any it already has, so this is safe to repeat.
    private void sendRecentNow() {
        if (!Config.linked(this)) {
            refresh("Connect this phone first.");
            return;
        }
        if (!hasSmsAccess()) {
            requestPermissions(new String[] { Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS }, PERMISSION_CODE);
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
