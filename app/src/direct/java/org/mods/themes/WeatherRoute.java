package org.mods.themes;

import com.calendarmods.BuildConfig;

import java.net.HttpURLConnection;

/** Only compiled with -Pqweather.direct=true. */
final class WeatherRoute {
    static final String HOST = BuildConfig.QWEATHER_API_HOST;
    static final String FALLBACK_HOST = null; // Never forward signed requests to a proxy.

    static boolean isConfigured() {
        return StudioWeather.isApiHost(HOST)
                && valid(BuildConfig.QWEATHER_CREDENTIAL_ID)
                && valid(BuildConfig.QWEATHER_DEVELOPER_ID)
                && valid(BuildConfig.QWEATHER_PROJECT_ID)
                && valid(BuildConfig.QWEATHER_PRIVATE_KEY_BASE64);
    }

    private static boolean valid(String value) {
        return !value.trim().isEmpty() && !value.startsWith("replace-");
    }

    static void authorize(HttpURLConnection connection) throws Exception {
        if (!isConfigured() || !"https".equalsIgnoreCase(connection.getURL().getProtocol())
                || !HOST.equalsIgnoreCase(connection.getURL().getHost())) {
            throw new IllegalStateException("Invalid QWeather signing destination");
        }
        connection.setRequestProperty("Authorization", "Bearer " + QWeatherSigner.token(
                BuildConfig.QWEATHER_CREDENTIAL_ID, BuildConfig.QWEATHER_DEVELOPER_ID,
                BuildConfig.QWEATHER_PROJECT_ID, BuildConfig.QWEATHER_PRIVATE_KEY_BASE64,
                System.currentTimeMillis() / 1000L));
    }
}
