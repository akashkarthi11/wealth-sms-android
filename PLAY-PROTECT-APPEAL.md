# Play Protect appeal

Google Play Protect warns "App blocked to protect your device" for this app because it is installed outside the Play Store and asks for SMS permissions. Google has a form for developers whose app distributed outside Play is flagged. Submit it once per signing key.

Form: https://support.google.com/googleplay/android-developer/contact/protectappeals (sign in with the Google account you want to be the developer contact).

## What to fill in

- **App name:** Wealth SMS
- **Package name:** com.wealth.sms
- **SHA256 hash of the APK:** shown in the notes of the release "latest" on GitHub (https://github.com/akashkarthi11/wealth-sms-android/releases/tag/latest); every build writes its own hash there.
- **Download link:** https://github.com/akashkarthi11/wealth-sms-android/releases/download/latest/wealth-sms.apk
- **Privacy policy:** https://wealthapp-pro.vercel.app/privacy
- **Source code:** https://github.com/akashkarthi11/wealth-sms-android
- **APK:** attach the current `wealth-sms.apk` (the release-signed one; the build log says "Signed with the release key").

## Explanation to paste

> Wealth SMS is a companion app for Wealth, a personal finance tool run privately for one household. It is not distributed on the Play Store because it reads bank transaction SMS, which the Play SMS policy does not allow for expense tracking.
>
> The app reads SMS only after the user connects it to their own Wealth account and allows SMS access. It compares the sender name of each SMS with bank names the user chose in the app and reads only those messages; every other SMS is ignored and never leaves the phone. A bank SMS is sent over HTTPS to the user's own Wealth server with a per-phone secret token, where it becomes a transaction. The SMS text is not stored by the app or the server. There is no advertising, analytics or third-party SDK; the app has no dependencies beyond the Android SDK.
>
> RECEIVE_SMS is used for new messages. READ_SMS is requested for "Send the last 30 days" and for a timed catch-up the user sets (it reads the inbox for bank SMS the app was not woken for). To help the user find a bank they have not listed, an SMS from an unknown bank-style sender is checked on the phone for bank-alert wording; only the sender id is kept and offered to the user, the text is never stored or sent. POST_NOTIFICATIONS shows a one-line notice when bank SMS were sent; FOREGROUND_SERVICE (dataSync) runs the catch-up timer when the user sets it under 15 minutes, with an ongoing notification; RECEIVE_BOOT_COMPLETED restores that timer; REQUEST_IGNORE_BATTERY_OPTIMIZATIONS is asked only when the user taps "Allow running in the background". The app is open source at the link above, signed with a fixed release key, and shows a consent notice with the privacy policy before any permission is requested.
>
> We ask that this signing certificate be reviewed so that users installing it from our site do not see the "App blocked" warning.

## Keeping it current

The hash changes with every build, so fill in the hash of the build you attach (the "latest" release notes show it). The appeal is about the signing key, not one build: once accepted it covers every later build signed with the same key. The list of permissions above matches build 21 onwards; update it here and on the privacy page when a permission is added.

## After the appeal

Google answers by email, usually within a few weeks. If accepted, the warning drops to the normal "unknown source" prompt for every build signed with the same key. Keep the keystore safe: a new key is a new app to Google.
