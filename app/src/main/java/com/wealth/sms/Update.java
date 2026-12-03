package com.wealth.sms;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Asks GitHub for the newest build of this app (the public release "latest"). Nothing about the phone is sent: it is a plain read of the release notes.
final class Update {

    static final String APK_URL = "https://github.com/akashkarthi11/wealth-sms-android/releases/download/latest/wealth-sms.apk";
    private static final String RELEASE_API = "https://api.github.com/repos/akashkarthi11/wealth-sms-android/releases/tags/latest";
    private static final Pattern BUILD = Pattern.compile("Build (\\d+) from");
    static final long CHECK_EVERY = 24L * 60 * 60 * 1000;

    private Update() {
    }

    // The newest build number, or 0 when GitHub could not be read.
    static int latestBuild() {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(RELEASE_API).openConnection();
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            connection.setRequestProperty("User-Agent", "wealth-sms");
            if (connection.getResponseCode() != 200) {
                return 0;
            }
            try (InputStream stream = connection.getInputStream()) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                byte[] buffer = new byte[2048];
                int count;
                while ((count = stream.read(buffer)) > 0) {
                    bytes.write(buffer, 0, count);
                }
                Matcher matcher = BUILD.matcher(bytes.toString("UTF-8"));
                return matcher.find() ? Integer.parseInt(matcher.group(1)) : 0;
            }
        } catch (Exception e) {
            return 0;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }
}
