package org.mods.themes;

import java.net.HttpURLConnection;

/** The Worker owns upstream credentials. Never fall back to client signing. */
final class WeatherRoute {
    static final String HOST = "weather.greenlandshadow.me";
    static final String FALLBACK_HOST = "clockmods-weather.ibristlecone.workers.dev";

    static boolean isConfigured() { return true; }

    static void authorize(HttpURLConnection connection) {
        // Public HTTPS request, no bearer token.
    }
}
