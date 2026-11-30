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
> READ_SMS is requested only when the user taps "Send the last 30 days", for a one-time import of older bank SMS. RECEIVE_SMS is used for new messages. The app is open source at the link above, signed with a fixed release key, and shows a consent notice with the privacy policy before any permission is requested.
>
> We ask that this signing certificate be reviewed so that users installing it from our site do not see the "App blocked" warning.

## After the appeal

Google answers by email, usually within a few weeks. If accepted, the warning drops to the normal "unknown source" prompt for every build signed with the same key. Keep the keystore safe: a new key is a new app to Google.
