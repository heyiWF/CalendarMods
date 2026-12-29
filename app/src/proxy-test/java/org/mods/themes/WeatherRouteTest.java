package org.mods.themes;

import org.junit.Test;

import java.net.HttpURLConnection;
import java.net.URL;

import static org.junit.Assert.*;

public class WeatherRouteTest {
    @Test public void usesOnlyThePublicWorker() throws Exception {
        assertTrue(WeatherRoute.isConfigured());
        assertEquals("clockmods-weather.ibristlecone.workers.dev", WeatherRoute.HOST);
        HttpURLConnection request = (HttpURLConnection) new URL("https://" + WeatherRoute.HOST).openConnection();
        WeatherRoute.authorize(request);
        assertNull(request.getRequestProperty("Authorization"));
        for (java.lang.reflect.Field field : com.calendarmods.BuildConfig.class.getDeclaredFields()) {
            assertFalse(field.getName(), field.getName().startsWith("QWEATHER_"));
        }
        try {
            Class.forName("org.mods.themes.QWeatherSigner");
            fail("Direct signing code in the proxy build");
        } catch (ClassNotFoundException expected) {
            // Direct-only source set.
        }
    }
}
