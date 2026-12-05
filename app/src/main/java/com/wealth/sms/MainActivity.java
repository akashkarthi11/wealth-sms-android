package com.wealth.sms;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.database.Cursor;
import android.os.Bundle;
import android.provider.Telephony;
import android.view.Gravity;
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

// The one screen, as cards: connection, automatic sending, banks in Wealth, catch up. Nothing here shows or stores the SMS text.
public class MainActivity extends Activity {

    private static final int PERMISSION_CODE = 7;
    private static final long RECENT_DAYS = 30L;

    private View statusDot;
    private TextView statusTitle;
    private TextView statusSub;
    private Button disconnect;
    private LinearLayout setupCard;
    private EditText code;
    private LinearLayout autoCard;
    private TextView autoChip;
    private TextView autoText;
    private LinearLayout waitingRow;
    private TextView waitingText;
    private Button sendWaiting;
    private LinearLayout updateRow;
    private TextView updateText;
    private TextView seenValue;
    private TextView syncValue;
    private TextView intervalTitle;
    private Button intervalButton;
    private Button allowSms;
    private Button allowBackground;
    private Button notifyToggle;
    private LinearLayout banksCard;
    private LinearLayout foundRows;
    private String shownBanks = "";
    private LinearLayout bankRows;
    private Button refreshBanks;
    private LinearLayout fallback;
    private EditText banks;
    private LinearLayout catchCard;
    private LinearLayout remindCard;
    private TextView remindChip;
    private TextView remindText;
    private TextView remindLog;
    private Button allowSend;
    private LinearLayout payCard;
    private TextView payText;
    private Button payAccess;
    private Button payToggle;
    private Button payCopy;
    private Button payClear;
    private Button sendRecent;
    private TextView last;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.GROUND);
        int pad = dp(20);
        root.setPadding(pad, dp(24), pad, dp(32));

        root.addView(Ui.text(this, "Wealth SMS", 24, Ui.TEXT, true));
        TextView intro = Ui.text(this, "Bank SMS on this phone become transactions in Wealth. Only SMS from your banks' sender names are read, and the text is never stored.", 14, Ui.BODY, false);
        intro.setPadding(0, dp(6), 0, 0);
        root.addView(intro);

        root.addView(statusCard());
        root.addView(setupCard());
        root.addView(autoCard());
        root.addView(banksCard());
        root.addView(remindersCard());
        root.addView(catchCard());
        root.addView(payCard());

        last = Ui.text(this, "", 13, Ui.BODY, false);
        last.setPadding(0, dp(14), 0, 0);
        root.addView(last);

        updateRow = Ui.row(this);
        updateRow.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams updateParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        updateParams.topMargin = dp(14);
        updateRow.setLayoutParams(updateParams);
        updateRow.setBackground(Ui.rounded(Ui.AMBER_SOFT, Ui.AMBER, 12, this));
        updateText = Ui.text(this, "", 13, Ui.TEXT, false);
        updateText.setLayoutParams(Ui.grow());
        updateRow.addView(updateText);
        Button install = Ui.small(this, "Install");
        install.setOnClickListener(v -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Update.APK_URL))));
        updateRow.addView(install);
        updateRow.setVisibility(View.GONE);
        root.addView(updateRow);

        TextView about = Ui.text(this, "Wealth SMS " + BuildConfig.VERSION_NAME + " · Privacy policy: " + privacyUrl() + " · Tap to check for an update", 12, Ui.MUTED, false);
        about.setGravity(Gravity.CENTER_HORIZONTAL);
        about.setPadding(0, dp(20), 0, 0);
        about.setOnClickListener(v -> checkUpdate(true));
        root.addView(about);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.GROUND);
        scroll.addView(root);
        setContentView(scroll);
        getWindow().setStatusBarColor(Ui.GROUND);
        getWindow().setNavigationBarColor(Ui.GROUND);
        refresh(null);
        if (Config.consented(this)) {
            handleLink(getIntent());
        } else {
            askConsent(getIntent());
        }
    }

    // Connected / Not connected, the address, and Disconnect.
    private View statusCard() {
        LinearLayout card = Ui.card(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        statusDot = Ui.dot(this, Ui.GREY);
        card.addView(statusDot);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setLayoutParams(Ui.grow());
        statusTitle = Ui.text(this, "", 14, Ui.TEXT, true);
        statusSub = Ui.text(this, "", 12, Ui.MUTED, false);
        statusSub.setSingleLine(true);
        statusSub.setEllipsize(android.text.TextUtils.TruncateAt.END);
        column.addView(statusTitle);
        column.addView(statusSub);
        card.addView(column);
        disconnect = Ui.danger(this, "Disconnect");
        disconnect.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Disconnect this phone?")
                .setMessage("The app stops sending SMS. Also disconnect the phone in Wealth > Connections.")
                .setPositiveButton("Disconnect", (dialog, which) -> {
                    Config.unlink(this);
                    SyncJob.schedule(this);
                    refresh("Disconnected.");
                })
                .setNegativeButton("Keep", null)
                .show());
        card.addView(disconnect);
        return card;
    }

    // Shown only while not connected: how to get the link, and where to paste it.
    private View setupCard() {
        setupCard = Ui.card(this);
        setupCard.addView(Ui.title(this, "Connect this phone"));
        setupCard.addView(Ui.body(this, "1. In Wealth open Connections, then SMS.\n2. Tap Link a phone and copy the link.\n3. Paste it here, or open it on this phone."));
        TextView label = Ui.text(this, "Link from Wealth", 13, Ui.TEXT, true);
        label.setPadding(0, dp(12), 0, dp(6));
        setupCard.addView(label);
        code = Ui.field(this, "https://…/sms-link#…");
        setupCard.addView(code);
        Button connect = Ui.primary(this, "Connect");
        connect.setOnClickListener(v -> connectNow());
        setupCard.addView(connect);
        return setupCard;
    }

    // Whether new bank SMS reach Wealth on their own, the last SMS seen, the catch-up interval, and the buttons that fix what blocks it.
    private View autoCard() {
        autoCard = Ui.card(this);
        LinearLayout head = Ui.row(this);
        TextView title = Ui.title(this, "Automatic sending");
        title.setLayoutParams(Ui.grow());
        head.addView(title);
        autoChip = Ui.chip(this, "", Ui.GREEN_SOFT, Ui.GREEN);
        head.addView(autoChip);
        autoCard.addView(head);
        autoText = Ui.body(this, "");
        autoCard.addView(autoText);

        LinearLayout facts = new LinearLayout(this);
        facts.setOrientation(LinearLayout.VERTICAL);
        facts.setPadding(dp(12), dp(10), dp(12), dp(10));
        facts.setBackground(Ui.rounded(Ui.FIELD, 0, 12, this));
        LinearLayout.LayoutParams factsParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        factsParams.topMargin = dp(12);
        facts.setLayoutParams(factsParams);
        seenValue = fact(facts, "Last SMS seen");
        seenValue.setOnClickListener(v -> showSeenLog());
        syncValue = fact(facts, "Last catch-up");
        autoCard.addView(facts);

        // Shown only while SMS wait after a failed push: how many, and a button to push them by hand.
        waitingRow = Ui.row(this);
        waitingRow.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams waitingParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        waitingParams.topMargin = dp(10);
        waitingRow.setLayoutParams(waitingParams);
        waitingRow.setBackground(Ui.rounded(Ui.AMBER_SOFT, Ui.AMBER, 12, this));
        waitingText = Ui.text(this, "", 13, Ui.TEXT, false);
        waitingText.setLayoutParams(Ui.grow());
        waitingRow.addView(waitingText);
        sendWaiting = Ui.small(this, "Send now");
        sendWaiting.setOnClickListener(v -> sendWaitingNow());
        waitingRow.addView(sendWaiting);
        autoCard.addView(waitingRow);

        LinearLayout intervalRow = Ui.row(this);
        intervalRow.setPadding(0, dp(12), 0, 0);
        LinearLayout intervalText = new LinearLayout(this);
        intervalText.setOrientation(LinearLayout.VERTICAL);
        intervalText.setLayoutParams(Ui.grow());
        intervalTitle = Ui.text(this, "", 14, Ui.TEXT, false);
        intervalText.addView(intervalTitle);
        intervalText.addView(Ui.text(this, "Reads the inbox for SMS the phone did not wake the app for", 12, Ui.MUTED, false));
        intervalRow.addView(intervalText);
        intervalButton = Ui.small(this, "Change");
        intervalButton.setOnClickListener(v -> cycleInterval());
        intervalRow.addView(intervalButton);
        autoCard.addView(intervalRow);

        allowSms = Ui.primary(this, "Allow SMS access");
        allowSms.setOnClickListener(v -> askReceive());
        autoCard.addView(allowSms);
        allowBackground = Ui.primary(this, "Allow running in the background");
        allowBackground.setOnClickListener(v -> openBatterySettings());
        autoCard.addView(allowBackground);
        notifyToggle = Ui.secondary(this, "");
        notifyToggle.setOnClickListener(v -> {
            boolean on = !Config.notify(this);
            Config.setNotify(this, on);
            if (on && !Notify.allowed(this)) {
                requestPermissions(new String[] { Manifest.permission.POST_NOTIFICATIONS }, PERMISSION_CODE);
            }
            refresh(on ? "A notification is shown each time bank SMS are sent." : "Notifications are off.");
        });
        autoCard.addView(notifyToggle);
        return autoCard;
    }

    // One "label ... value" line inside the grey facts box; returns the value view.
    private TextView fact(LinearLayout into, String label) {
        LinearLayout line = Ui.row(this);
        line.setPadding(0, dp(3), 0, dp(3));
        TextView key = Ui.text(this, label, 13, Ui.MUTED, false);
        key.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        line.addView(key);
        TextView value = Ui.text(this, "", 13, Ui.TEXT, false);
        value.setGravity(Gravity.END);
        LinearLayout.LayoutParams params = Ui.grow();
        params.leftMargin = dp(12);
        value.setLayoutParams(params);
        line.addView(value);
        into.addView(line);
        return value;
    }

    // Each bank in Wealth with its sender names as chips, a field to add one; or the plain list while Wealth gave no banks.
    private View banksCard() {
        banksCard = Ui.card(this);
        LinearLayout head = Ui.row(this);
        TextView title = Ui.title(this, "Banks in Wealth");
        title.setLayoutParams(Ui.grow());
        head.addView(title);
        refreshBanks = Ui.small(this, "Refresh");
        refreshBanks.setOnClickListener(v -> fetchBanksNow());
        head.addView(refreshBanks);
        banksCard.addView(head);
        banksCard.addView(Ui.body(this, "The sender names read for each bank are shared by Wealth. Add one if your bank sends under another id: it works on this phone at once and for everyone once approved. A new sender whose SMS look like bank alerts is found by itself and offered here."));
        foundRows = new LinearLayout(this);
        foundRows.setOrientation(LinearLayout.VERTICAL);
        banksCard.addView(foundRows);
        bankRows = new LinearLayout(this);
        bankRows.setOrientation(LinearLayout.VERTICAL);
        banksCard.addView(bankRows);

        fallback = new LinearLayout(this);
        fallback.setOrientation(LinearLayout.VERTICAL);
        fallback.addView(Ui.divider(this));
        fallback.addView(Ui.body(this, "No banks from Wealth yet. Until then these sender names are read (comma separated):"));
        banks = Ui.field(this, "HDFC,SLICE");
        banks.setText(Config.banks(this));
        LinearLayout.LayoutParams fieldParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        fieldParams.topMargin = dp(8);
        banks.setLayoutParams(fieldParams);
        fallback.addView(banks);
        Button save = Ui.secondary(this, "Save sender names");
        save.setOnClickListener(v -> {
            Config.setBanks(this, banks.getText().toString().trim());
            refresh("Sender names saved.");
        });
        fallback.addView(save);
        banksCard.addView(fallback);
        return banksCard;
    }

    // Reminder SMS: whether this phone may send the ones queued in Wealth, how many went today, and the last five results.
    private View remindersCard() {
        remindCard = Ui.card(this);
        LinearLayout head = Ui.row(this);
        TextView title = Ui.title(this, "SMS reminders");
        title.setLayoutParams(Ui.grow());
        head.addView(title);
        remindChip = Ui.chip(this, "", Ui.GREEN_SOFT, Ui.GREEN);
        head.addView(remindChip);
        remindCard.addView(head);
        remindText = Ui.body(this, "");
        remindCard.addView(remindText);
        remindLog = Ui.text(this, "", 13, Ui.MUTED, false);
        remindLog.setPadding(0, dp(8), 0, 0);
        remindCard.addView(remindLog);
        allowSend = Ui.primary(this, "Allow sending SMS reminders");
        allowSend.setOnClickListener(v -> requestPermissions(new String[] { Manifest.permission.SEND_SMS }, PERMISSION_CODE));
        remindCard.addView(allowSend);
        return remindCard;
    }

    private View catchCard() {
        catchCard = Ui.card(this);
        catchCard.addView(Ui.title(this, "Catch up"));
        catchCard.addView(Ui.body(this, "Sends the bank SMS of the last 30 days. Wealth skips any it already has."));
        sendRecent = Ui.secondary(this, "Send the last 30 days");
        sendRecent.setOnClickListener(v -> sendRecentNow());
        catchCard.addView(sendRecent);
        return catchCard;
    }

    // Optional, off by default: keeps PhonePe, Google Pay and Paytm notification text on this phone so real samples can be shared by hand. Never sent anywhere.
    private View payCard() {
        payCard = Ui.card(this);
        payCard.addView(Ui.title(this, "Payment app samples"));
        payCard.addView(Ui.body(this, "Saves the last 30 PhonePe, Google Pay and Paytm notifications on this phone only, so their wording can be checked. Nothing is sent to Wealth or anyone else. Turn it off and clear it when done."));
        payText = Ui.body(this, "");
        payCard.addView(payText);
        payAccess = Ui.primary(this, "Allow notification access");
        payAccess.setOnClickListener(v -> startActivity(new Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        payCard.addView(payAccess);
        payToggle = Ui.secondary(this, "");
        payToggle.setOnClickListener(v -> {
            PayNotes.setCapture(this, !PayNotes.captureOn(this));
            refresh(null);
        });
        payCard.addView(payToggle);
        payCopy = Ui.secondary(this, "Copy the saved samples");
        payCopy.setOnClickListener(v -> {
            android.content.ClipboardManager clip = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            clip.setPrimaryClip(android.content.ClipData.newPlainText("samples", PayNotes.export(this)));
            refresh("Samples copied. Hide any names or account numbers before sharing them.");
        });
        payCard.addView(payCopy);
        payClear = Ui.danger(this, "Clear the saved samples");
        payClear.setOnClickListener(v -> {
            PayNotes.clear(this);
            refresh("Samples cleared.");
        });
        payCard.addView(payClear);
        return payCard;
    }

    // First run: say what the app does and ask to go on before any permission is requested. Declining closes the app.
    private void askConsent(android.content.Intent pending) {
        new AlertDialog.Builder(this)
                .setTitle("Before you start")
                .setMessage("Wealth SMS reads SMS on this phone only from the bank names you choose, and sends each bank SMS to your own Wealth, where it becomes a transaction.\n\n"
                        + "An SMS from an unknown bank-style sender is checked on the phone for bank-alert wording; only its sender id is kept and offered to you. "
                        + "The SMS text is not stored by the app or by Wealth. If you allow Send SMS, the app also sends the SMS reminders you queue yourself in Wealth, to the number you saved for that person, from your SIM. An optional card can keep PhonePe, Google Pay and Paytm notification text on this phone only, if you switch it on. Nothing is shared with anyone else. You can disconnect at any time.\n\n"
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

    // Asks for SMS receiving and, on Android 13+, for notifications, in one prompt.
    private void askReceive() {
        List<String> wanted = new ArrayList<>();
        if (checkSelfPermission(Manifest.permission.RECEIVE_SMS) != PackageManager.PERMISSION_GRANTED) {
            wanted.add(Manifest.permission.RECEIVE_SMS);
        }
        if (!Notify.allowed(this)) {
            wanted.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (!wanted.isEmpty()) {
            requestPermissions(wanted.toArray(new String[0]), PERMISSION_CODE);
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
        checkUpdate(false);
        if (Config.linked(this) && Config.banksStale(this)) {
            fetchBanksNow();
        }
        // Anything waiting from a failed push is tried again the moment the app is opened.
        if (Config.linked(this) && !"[]".equals(Config.queue(this))) {
            new Thread(() -> {
                boolean clear = SyncJob.flushQueue(this);
                runOnUiThread(() -> refresh(clear ? "Waiting SMS sent to Wealth." : "Some SMS still wait: Wealth could not be reached. They go as soon as it answers."));
            }).start();
        }
    }

    private void connectNow() {
        String[] parsed = Config.parseCode(code.getText().toString());
        if (parsed == null) {
            refresh("That is not a Wealth link. In Wealth open Connections > SMS, tap Link a phone and copy the link.");
            return;
        }
        Config.link(this, parsed[0], parsed[1]);
        SyncJob.schedule(this);
        code.setText("");
        askReceive();
        refresh("Linked. Allow SMS access when asked.");
        fetchBanksNow();
    }

    // Asks Wealth for the owner's banks and shows one block per bank. Without any bank the plain sender list stays in use.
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
                refresh(fetched.length() == 0 ? "No bank accounts in Wealth yet. Add them on Banks, then refresh here." : fetched.length() + " banks read from Wealth.");
            });
        }).start();
    }

    // One amber tile per sender found by the receiver: its name and the bank word from the text, with Add (choose the bank) and Not a bank.
    private void showFoundRows() {
        foundRows.removeAllViews();
        JSONArray found = Config.foundSenders(this);
        for (int i = 0; i < found.length(); i++) {
            JSONObject item = found.optJSONObject(i);
            if (item == null) {
                continue;
            }
            String name = item.optString("sender");
            String hint = item.optString("hint");
            LinearLayout tile = new LinearLayout(this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setPadding(dp(12), dp(12), dp(12), dp(12));
            tile.setBackground(Ui.rounded(Ui.AMBER_SOFT, Ui.AMBER, 12, this));
            LinearLayout.LayoutParams tileParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            tileParams.topMargin = dp(10);
            tile.setLayoutParams(tileParams);
            tile.addView(Ui.text(this, "New sender found: " + name, 14, Ui.TEXT, true));
            tile.addView(Ui.body(this, (hint.isEmpty() ? "Its SMS look like bank alerts." : "Its SMS look like alerts from " + hint + ".") + " Add it to a bank to read them from now on."));
            LinearLayout actions = Ui.row(this);
            actions.setPadding(0, dp(10), 0, 0);
            Button add = Ui.small(this, "Add to a bank");
            add.setOnClickListener(v -> chooseBankFor(name, hint));
            actions.addView(add);
            Button ignore = Ui.danger(this, "Not a bank");
            LinearLayout.LayoutParams ignoreParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            ignoreParams.leftMargin = dp(8);
            ignore.setLayoutParams(ignoreParams);
            ignore.setOnClickListener(v -> {
                Config.ignoreSender(this, name);
                refresh(name + " will not be offered again.");
            });
            actions.addView(ignore);
            tile.addView(actions);
            foundRows.addView(tile);
        }
    }

    // Which of the user's banks a found sender belongs to; the bank whose name shares a word with the text's bank word is listed first.
    private void chooseBankFor(String name, String hint) {
        JSONArray banksNow = Config.wealthBanks(this);
        java.util.List<String> names = new java.util.ArrayList<>();
        for (int i = 0; i < banksNow.length(); i++) {
            JSONObject item = banksNow.optJSONObject(i);
            String bank = item == null ? "" : item.optString("bank");
            if (!bank.isEmpty()) {
                String first = hint.isEmpty() ? "" : hint.split(" ")[0].toLowerCase(java.util.Locale.ROOT);
                if (!first.isEmpty() && bank.toLowerCase(java.util.Locale.ROOT).contains(first)) {
                    names.add(0, bank);
                } else {
                    names.add(bank);
                }
            }
        }
        if (names.isEmpty()) {
            refresh("Wealth gave no banks yet. Tap Refresh, or add the bank in Wealth first.");
            return;
        }
        String[] items = names.toArray(new String[0]);
        new AlertDialog.Builder(this)
                .setTitle("Add " + name + " to which bank?")
                .setItems(items, (dialog, which) -> {
                    Config.removeFound(this, name);
                    suggestNow(items[which], name);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // One tile per bank: an initial badge, the name, the sender names as wrapped chips (own suggestions marked waiting) and an "+ Add" chip that opens a dialog.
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
            int count = senders == null ? 0 : senders.length();

            LinearLayout tile = new LinearLayout(this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setPadding(dp(12), dp(12), dp(12), dp(12));
            tile.setBackground(Ui.rounded(Ui.FIELD, Ui.LINE, 12, this));
            LinearLayout.LayoutParams tileParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            tileParams.topMargin = dp(10);
            tile.setLayoutParams(tileParams);

            LinearLayout head = Ui.row(this);
            TextView badge = Ui.text(this, bank.isEmpty() ? "?" : bank.substring(0, 1).toUpperCase(java.util.Locale.ROOT), 14, Ui.BLUE, true);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(Ui.rounded(Ui.BLUE_SOFT, 0, 999, this));
            LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(dp(34), dp(34));
            badgeParams.rightMargin = dp(10);
            badge.setLayoutParams(badgeParams);
            head.addView(badge);
            LinearLayout names = new LinearLayout(this);
            names.setOrientation(LinearLayout.VERTICAL);
            names.setLayoutParams(Ui.grow());
            names.addView(Ui.text(this, bank, 14, Ui.TEXT, true));
            names.addView(Ui.text(this, count == 0 ? "No sender name yet" : count == 1 ? "1 sender name" : count + " sender names", 12, Ui.MUTED, false));
            head.addView(names);
            tile.addView(head);

            FlowLayout chips = new FlowLayout(this);
            chips.setPadding(0, dp(6), 0, 0);
            for (int j = 0; j < count; j++) {
                String sender = senders.optString(j);
                boolean waiting = false;
                for (int k = 0; pending != null && k < pending.length(); k++) {
                    waiting |= sender.equals(pending.optString(k));
                }
                chips.addView(waiting ? Ui.chip(this, sender + " · waiting", Ui.AMBER_SOFT, Ui.AMBER) : Ui.chip(this, sender, Ui.CHIP, Ui.CHIP_TEXT));
            }
            TextView add = Ui.chip(this, "+ Add", android.graphics.Color.TRANSPARENT, Ui.BLUE);
            add.setBackground(Ui.rounded(android.graphics.Color.TRANSPARENT, Ui.LINE_STRONG, 999, this));
            add.setMinHeight(dp(32));
            add.setGravity(Gravity.CENTER);
            add.setOnClickListener(v -> askSender(bank));
            chips.addView(add);
            tile.addView(chips);
            bankRows.addView(tile);
        }
        banks.setText(Config.banks(this));
    }

    // A dialog to type a sender name for one bank; the name is read on this phone at once and shared once an admin approves it.
    private void askSender(String bank) {
        EditText input = Ui.field(this, "Sender id part, e.g. HDFCBK");
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        android.widget.FrameLayout holder = new android.widget.FrameLayout(this);
        holder.setPadding(dp(20), dp(8), dp(20), 0);
        holder.addView(input);
        new AlertDialog.Builder(this)
                .setTitle("Add a sender name for " + bank)
                .setMessage("The part of the sender id the bank's SMS come from, for example HDFCBK in VM-HDFCBK-S. 2 to 20 letters, digits or dashes.")
                .setView(holder)
                .setPositiveButton("Add", (dialog, which) -> suggestNow(bank, input.getText().toString()))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void suggestNow(String bank, String sender) {
        String name = sender.trim().toUpperCase(java.util.Locale.ROOT);
        if (name.isEmpty()) {
            refresh("Type the sender name first (the part of the sender id, for example HDFCBK).");
            return;
        }
        refresh("Adding " + name + " for " + bank + "…");
        new Thread(() -> {
            String[] error = new String[1];
            JSONObject updated = Sender.suggest(this, bank, name, error);
            runOnUiThread(() -> {
                if (updated == null) {
                    refresh("Could not add " + name + ": " + error[0]);
                    return;
                }
                Config.updateWealthBank(this, updated);
                refresh(name + " added for " + bank + ". It is read on this phone now and shared with everyone once approved.");
            });
        }).start();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        boolean readAsked = permissions.length > 0 && Manifest.permission.READ_SMS.equals(permissions[0]);
        if (permissions.length > 0 && Manifest.permission.SEND_SMS.equals(permissions[0])) {
            refresh(Config.canSend(this) ? "SMS reminders can be sent from this phone now. Wealth is told on the next check-in." : "Sending SMS was not allowed, so reminders cannot go out from this phone.");
        } else if (readAsked) {
            refresh(hasReadAccess() ? "Older SMS can be read now. The timed catch-up and Send the last 30 days can use them." : "Reading older SMS was not allowed. New bank SMS are still sent as they arrive; the timed catch-up cannot run.");
        } else if (permissions.length > 0 && Manifest.permission.POST_NOTIFICATIONS.equals(permissions[0])) {
            refresh(null);
        } else {
            refresh(hasReceiveAccess() ? "SMS access allowed. New bank SMS will be sent as they arrive." : "SMS access was not allowed, so nothing can be read.");
        }
    }

    // Pushes the waiting SMS by hand and reports Wealth's answer.
    // Shows "Build N is available" when GitHub knows a newer build; asked at most once a day unless forced from the version line.
    private void checkUpdate(boolean force) {
        long now = System.currentTimeMillis();
        if (!force && now - Config.updateCheckedAt(this) < Update.CHECK_EVERY) {
            showUpdate(Config.latestBuild(this), false);
            return;
        }
        new Thread(() -> {
            int latest = Update.latestBuild();
            if (latest > 0) {
                Config.setLatestBuild(this, latest, now);
            }
            runOnUiThread(() -> showUpdate(latest > 0 ? latest : Config.latestBuild(this), force));
        }).start();
    }

    private void showUpdate(int latest, boolean tell) {
        boolean newer = latest > BuildConfig.VERSION_CODE;
        updateText.setText("Build " + latest + " is available (this phone has build " + BuildConfig.VERSION_CODE + "). Installing keeps the link and settings. If Play Protect blocks the install (India fraud protection, because this app reads SMS): Play Store > profile > Play Protect > settings, switch off Scan apps, open the APK from Downloads, then switch it back on.");
        updateRow.setVisibility(newer ? View.VISIBLE : View.GONE);
        if (tell) {
            refresh(latest == 0 ? "GitHub could not be reached to check for an update." : newer ? "A newer build is available, see above." : "This is the newest build (" + latest + ").");
        }
    }

    private void sendWaitingNow() {
        sendWaiting.setEnabled(false);
        refresh("Sending the waiting SMS…");
        new Thread(() -> {
            Sender.Result result = Sender.sendOrQueue(this, new java.util.ArrayList<>());
            runOnUiThread(() -> {
                sendWaiting.setEnabled(true);
                refresh(result.ok ? "Sent. " + result.text : "Still waiting: " + result.text);
            });
        }).start();
    }

    private static int queued(android.content.Context context) {
        try {
            return new JSONArray(Config.queue(context)).length();
        } catch (org.json.JSONException e) {
            return 0;
        }
    }

    // Asks for the interval in minutes: 0 turns the catch-up off, 1 to 14 runs the Watcher timer (with its ongoing notification), 15 to 1440 a periodic job. The catch-up needs to read older SMS, asked for once.
    private void cycleInterval() {
        EditText input = Ui.field(this, "Minutes, 1 to 1440 (0 = off)");
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        long current = Config.syncMinutes(this);
        input.setText(current == 0 ? "" : String.valueOf(current));
        android.widget.FrameLayout holder = new android.widget.FrameLayout(this);
        holder.setPadding(dp(20), dp(8), dp(20), 0);
        holder.addView(input);
        new AlertDialog.Builder(this)
                .setTitle("Catch-up interval")
                .setMessage("How often the app reads the inbox for bank SMS the phone did not wake it for. 1 to 1440 minutes; 0 turns it off. Under 15 minutes the app keeps a small ongoing notification so the phone lets it run.")
                .setView(holder)
                .setPositiveButton("Save", (dialog, which) -> {
                    String typed = input.getText().toString().trim();
                    long next;
                    try {
                        next = typed.isEmpty() ? 0 : Long.parseLong(typed);
                    } catch (NumberFormatException e) {
                        refresh("Type a number of minutes.");
                        return;
                    }
                    if (next < 0 || next > 1440) {
                        refresh("The interval is 1 to 1440 minutes, or 0 to turn the catch-up off.");
                        return;
                    }
                    Config.setSyncMinutes(this, next);
                    SyncJob.schedule(this);
                    if (next > 0 && !hasReadAccess()) {
                        requestPermissions(new String[] { Manifest.permission.READ_SMS }, PERMISSION_CODE);
                    }
                    refresh(next == 0 ? "Timed catch-up is off." : "Timed catch-up every " + intervalText(next) + ".");
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // The last eight SMS the app saw, newest first, with what became of each: tap "Last SMS seen" to open it.
    private void showSeenLog() {
        String log = Config.seenLog(this);
        new AlertDialog.Builder(this)
                .setTitle("Recent SMS seen")
                .setMessage(log.isEmpty() ? "No SMS seen yet." : log.replace("Last SMS seen at ", "").replace("\n", "\n\n"))
                .setPositiveButton("Close", null)
                .show();
    }

    private static String intervalText(long minutes) {
        return minutes % 60 == 0 && minutes >= 60 ? (minutes / 60) + (minutes == 60 ? " hour" : " hours") : minutes + " minutes";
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

    // Asked only for the catch-ups, never at connect time.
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
        statusDot.setBackground(Ui.rounded(linked ? Ui.GREEN : Ui.GREY, 0, 999, this));
        statusTitle.setText(linked ? "Connected" : "Not connected");
        statusSub.setText(linked ? Config.server(this).replaceFirst("^https?://", "") : "Link this phone to your Wealth below.");
        disconnect.setVisibility(linked ? View.VISIBLE : View.GONE);
        setupCard.setVisibility(linked ? View.GONE : View.VISIBLE);
        autoCard.setVisibility(linked ? View.VISIBLE : View.GONE);
        banksCard.setVisibility(linked ? View.VISIBLE : View.GONE);
        catchCard.setVisibility(linked ? View.VISIBLE : View.GONE);
        remindCard.setVisibility(linked ? View.VISIBLE : View.GONE);
        boolean canSend = Config.canSend(this);
        chip(remindChip, canSend ? "On" : "Off", canSend ? Ui.GREEN_SOFT : Ui.RED_SOFT, canSend ? Ui.GREEN : Ui.RED);
        remindText.setText(canSend ? "When you queue an SMS reminder in Wealth, this phone sends it from its own SIM on its next check-in (never more than " + Outbox.PER_TICK + " at a time or " + Outbox.PER_DAY + " a day). Sent today: " + Config.outToday(this) + "."
                : "Not allowed. Allow sending to let Wealth's Remind by SMS use this phone. Nothing is sent unless you queue it in Wealth. If Android blocks the choice, open the app info, tap the three dots and choose Allow restricted settings.");
        allowSend.setVisibility(linked && !canSend ? View.VISIBLE : View.GONE);
        StringBuilder log = new StringBuilder();
        org.json.JSONArray entries = Config.outLog(this);
        for (int i = 0; i < entries.length(); i++) {
            org.json.JSONObject entry = entries.optJSONObject(i);
            if (entry != null) {
                log.append(java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(new java.util.Date(entry.optLong("at")))).append("  ").append(entry.optString("to")).append("  ")
                        .append(entry.optBoolean("ok") ? "sent" : "failed: " + entry.optString("reason")).append("\n");
            }
        }
        remindLog.setText(log.toString().trim());
        remindLog.setVisibility(log.length() > 0 ? View.VISIBLE : View.GONE);
        boolean payAllowed = PayNotes.hasAccess(this);
        boolean payOn = PayNotes.captureOn(this);
        int payCount = PayNotes.list(this).length();
        payCard.setVisibility(linked ? View.VISIBLE : View.GONE);
        payText.setText((payAllowed ? "Notification access is allowed. " : "Notification access is not allowed yet. ") + (payOn ? "Saving is on. " : "Saving is off. ") + payCount + " saved.");
        payAccess.setVisibility(payAllowed ? View.GONE : View.VISIBLE);
        payToggle.setText(payOn ? "Saving: on (tap to turn off)" : "Saving: off (tap to turn on)");
        payToggle.setVisibility(payAllowed ? View.VISIBLE : View.GONE);
        payCopy.setVisibility(payCount > 0 ? View.VISIBLE : View.GONE);
        payClear.setVisibility(payCount > 0 ? View.VISIBLE : View.GONE);

        String banksJson = Config.wealthBanks(this).toString();
        String foundJson = Config.foundSenders(this).toString();
        boolean rows = linked && !"[]".equals(banksJson);
        bankRows.setVisibility(rows ? View.VISIBLE : View.GONE);
        foundRows.setVisibility(linked && !"[]".equals(foundJson) ? View.VISIBLE : View.GONE);
        fallback.setVisibility(rows ? View.GONE : View.VISIBLE);
        // The tiles are rebuilt only when the bank list or the found senders changed, not on every refresh.
        String key = banksJson + "|" + foundJson;
        if (!key.equals(shownBanks)) {
            shownBanks = key;
            showFoundRows();
            if (rows) {
                showBankRows();
            }
        }

        boolean sms = linked && hasReceiveAccess();
        boolean background = linked && runsInBackground();
        if (sms && background) {
            chip(autoChip, "On", Ui.GREEN_SOFT, Ui.GREEN);
            autoText.setText("New bank SMS go to Wealth as they arrive.");
        } else if (!sms) {
            chip(autoChip, "Off", Ui.RED_SOFT, Ui.RED);
            autoText.setText("SMS access is not allowed, so new bank SMS are not seen.");
        } else {
            chip(autoChip, "May stop", Ui.AMBER_SOFT, Ui.AMBER);
            autoText.setText("The phone limits this app in the background. Allow it below; on OnePlus, Oppo and Xiaomi also turn on Auto-launch in the app info.");
        }
        String seen = Config.lastSeen(this);
        seenValue.setText(seen.isEmpty() ? "None yet" : seen.replaceFirst("^Last SMS seen at ", ""));
        String sync = Config.lastSync(this);
        syncValue.setText(sync.isEmpty() ? "Not run yet" : sync.replaceFirst("^Catch-up at ", ""));
        long minutes = Config.syncMinutes(this);
        intervalTitle.setText(minutes == 0 ? "Catch-up is off" : "Catch-up every " + intervalText(minutes));
        int waiting = linked ? queued(this) : 0;
        waitingRow.setVisibility(waiting > 0 ? View.VISIBLE : View.GONE);
        waitingText.setText(waiting == 1 ? "1 bank SMS is waiting to send." : waiting + " bank SMS are waiting to send.");
        allowSms.setVisibility(linked && !sms ? View.VISIBLE : View.GONE);
        allowBackground.setVisibility(linked && sms && !background ? View.VISIBLE : View.GONE);
        notifyToggle.setText(Config.notify(this) ? "Notifications: on (tap to turn off)" : "Notifications: off (tap to turn on)");

        if (message != null) {
            Config.setLast(this, message);
        }
        last.setText(Config.last(this));
        last.setVisibility(Config.last(this).isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void chip(TextView view, String label, int fill, int color) {
        view.setText(label);
        view.setTextColor(color);
        view.setBackground(Ui.rounded(fill, 0, 999, this));
    }

    private int dp(int value) {
        return Ui.dp(this, value);
    }
}
