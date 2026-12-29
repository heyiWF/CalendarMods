package org.mods.themes;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.net.URL;

/** Retry a failed public GET once. Both hosts share the same upstream quota. */
final class WeatherRequest {
    private WeatherRequest() {}

    interface Exchange {
        JSONObject fetch(URL url) throws Exception;
    }

    static JSONObject get(String path, Exchange exchange) throws Exception {
        if (!path.startsWith("/")) throw new IllegalArgumentException("Invalid weather path");
        try {
            return exchange.fetch(new URL("https://" + WeatherRoute.HOST + path));
        } catch (RejectedResponse error) {
            throw error;
        } catch (IOException | JSONException unavailable) {
            if (WeatherRoute.FALLBACK_HOST == null || Thread.currentThread().isInterrupted()) {
                throw unavailable;
            }
            return exchange.fetch(new URL("https://" + WeatherRoute.FALLBACK_HOST + path));
        }
    }

    // Decide before parsing the body. A non-JSON 429 must not trigger a retry.
    static void checkStatus(int status) throws IOException {
        if (status >= 200 && status < 300) return;
        if (status == -1 || status == 408 || (status >= 500 && status < 600)) {
            throw new IOException("Weather service unavailable: " + status);
        }
        throw new RejectedResponse(status);
    }

    private static final class RejectedResponse extends IOException {
        RejectedResponse(int status) {
            super("QWeather error: " + status);
        }
    }
}
