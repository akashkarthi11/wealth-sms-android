# Wealth SMS (Android)

A small app that sends your **bank SMS** to Wealth, so they are read into transactions like Gmail alerts.

- Reads only SMS whose sender name holds one of the bank names you set (default `HDFC,SLICE`).
- A due notice from a bank (a card bill, an EMI, an autopay) is sent too: Wealth notes it on its Bills screen instead of skipping it.
- Sends them to `<your Wealth address>/api/sms-ingest/push` with this phone's own secret token. The token comes from **Wealth > Connections > SMS (phone app) > Connect a phone** (shown once). Wealth keeps only its hash.
- The SMS text is never stored by the app (only a short queue of messages that could not be sent yet) or by Wealth.
- Optional **Payment app samples** card (off by default): after you allow Notification access and switch it on, the last 30 PhonePe, Google Pay and Paytm notifications are kept on the phone only so their wording can be copied and shared by hand. Never sent to Wealth.
- No outside libraries: plain Android SDK, Java 17, minSdk 24.

## Use

1. Install the APK on your Android phone (allow "install unknown apps" for your browser or file manager). If the phone says **App blocked to protect your device** with no "Install anyway", see "When Play Protect blocks the install" below.
2. In Wealth open **Connections > SMS (phone app)**, tap **Connect a phone**, copy the link (or open it on the phone and tap Open in the Wealth SMS app).
3. Open the app, paste the code, tap **Connect**, allow SMS access.
4. Optional: **Send the last 30 days of bank SMS**. Wealth skips any it already has.
5. A bank SMS that could not be sent (no network, Wealth not answering) waits on the phone and is retried by itself as soon as the phone has a network, with a growing pause while Wealth stays unreachable; it also goes with the next catch-up and whenever the app is opened.
6. A new bank is found by itself: an SMS from an unknown sender id whose text reads like a bank alert (an amount with debited, credited or an account) is noted by its sender id only, with a notification. The Banks card then offers **Add to a bank** (one tap, the bank named in the text listed first) or **Not a bank**.

To stop: tap **Disconnect** in Wealth (the code stops working at once) and in the app.

If you open Wealth as `localhost` on the PC, the phone cannot reach it. Open Wealth by the PC's address (for example `http://192.168.1.20:3000`) before you tap Connect a phone, so the link code holds an address the phone can reach.

## Build

The Android tools are not downloadable from the developer's PC, so GitHub builds it: `.github/workflows/build-apk.yml` runs `gradle assembleDebug` and uploads `app-debug.apk` as the run's artifact.
With Android Studio (or the Android SDK and Gradle 8.7) you can also run `gradle assembleDebug` yourself.

## Limits

- Android only (iPhone does not let apps read SMS).
- Debug-signed: fine for your own phone, not for the Play Store (Google restricts the SMS permission for store apps).
- Some phones stop apps in the background to save battery. The screen shows **Automatic sending** with the last SMS the app saw (tap it for the last eight, each with what Wealth answered; never the text); if it says the phone limits the app, tap **Allow running in the background** (on OnePlus, Oppo and Xiaomi also turn on Auto-launch in the app info). **Send the last 30 days** catches up anything missed.
- **Timed catch-up** (default every 30 minutes; tap Change and type the minutes, 1 to 1440, or 0 for off) reads the inbox for bank SMS received since the last run and sends them, so a missed wake-up is caught without opening the app. It needs the read-SMS permission, asked for once. Wealth skips anything it already has. From 15 minutes up it is a periodic job that Android keeps across reboots; under 15 minutes the app keeps a timer alive as a foreground service, with a quiet ongoing notification ("Wealth SMS is watching"), and a boot receiver starts it again after a restart.

## Direct download from Wealth
The build keeps `wealth-sms.apk` in the release `latest`. Set `WEALTH_SMS_APP_URL` on the Wealth UI server to that file's address (`https://github.com/<owner>/wealth-sms-android/releases/download/latest/wealth-sms.apk`, public repository) and the Install button on Connections > SMS downloads it straight to the phone. The phone then asks to allow installs from the browser once and shows its own Install prompt. Or copy `wealth-sms.apk` into `wealth-ui-dev/public/downloads/` and Wealth serves it itself.

## Signing, versions and trust

- GitHub signs every build with the project's release key (secrets set 2026-11-30) from the repository secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and `ANDROID_KEY_PASSWORD`. The keystore itself is never in git. Without the secrets the build falls back to the debug key and the run shows a warning.
- `versionCode` is the GitHub run number, so each build installs over the previous one; `versionName` is `1.1.<run>`.
- The app asks GitHub once a day for the newest build (a plain read of the public release notes, nothing about the phone is sent) and shows "Build N is available" with an Install button; tap the version line at the bottom to check at once.
- First run shows a consent notice with the privacy policy (`<your Wealth>/privacy`) before any permission is asked. `RECEIVE_SMS` is asked at connect time; `READ_SMS` only when you tap **Send the last 30 days**.
- Play Protect still warns for an SMS-reading app installed outside the Play Store. `PLAY-PROTECT-APPEAL.md` has the form and the text to send so the warning is lifted for this signing key.

## When Play Protect blocks the install

In India (and Singapore, Thailand, Brazil, Malaysia) Play Protect refuses, with no "Install anyway" button, any app that declares `RECEIVE_SMS`, `READ_SMS`, a notification listener or an accessibility service when it is installed from a browser, a messaging app or a file manager. This app needs the SMS permissions, so every build, release-signed or not, is refused that way. Nothing in the build can change it; the appeal above is about the warning, not this block. Two ways round it:

1. **Switch scanning off for the install.** Play Store > your profile picture > Play Protect > the gear icon > switch off **Scan apps with Play Protect**. Open `wealth-sms.apk` from Downloads and install it. Switch scanning back on afterwards. (The switch is greyed out during a phone call: hang up first.)
2. **Install over USB with adb** from a computer: `adb install -r wealth-sms.apk`. adb is not an internet source, so the rule does not apply.

The installed app keeps its link and settings either way; the block only stops the install, it never removes the app.

The keystore is PKCS12, so the key password is the store password (keytool ignores a separate one).
