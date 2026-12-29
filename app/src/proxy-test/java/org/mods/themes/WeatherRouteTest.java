package org.mods.themes;

import org.junit.Test;
import org.json.JSONObject;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.net.HttpURLConnection;
import java.net.URL;

import static org.junit.Assert.*;

public class WeatherRouteTest {
    @Test public void usesOnlyPublicProxies() throws Exception {
        assertTrue(WeatherRoute.isConfigured());
        assertEquals("weather.greenlandshadow.me", WeatherRoute.HOST);
        assertEquals("clockmods-weather.ibristlecone.workers.dev", WeatherRoute.FALLBACK_HOST);
        for (String host : Arrays.asList(WeatherRoute.HOST, WeatherRoute.FALLBACK_HOST)) {
            HttpURLConnection request = (HttpURLConnection) new URL("https://" + host).openConnection();
            WeatherRoute.authorize(request);
            assertNull(request.getRequestProperty("Authorization"));
        }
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

    @Test public void retriesTheSamePathOnceThenPrefersPrimaryAgain() throws Exception {
        String path = "/geo/v2/city/lookup?location=%E5%8C%97%E4%BA%AC&lang=zh";
        List<String> hits = new ArrayList<>();
        JSONObject result = new JSONObject();
        WeatherRequest.Exchange request = url -> {
            hits.add(url.toString());
            if (hits.size() == 1) throw new SocketTimeoutException();
            return result;
        };
        assertSame(result, WeatherRequest.get(path, request));
        assertSame(result, WeatherRequest.get(path, request));
        String first = "https://" + WeatherRoute.HOST + path;
        assertEquals(Arrays.asList(first, "https://" + WeatherRoute.FALLBACK_HOST + path, first), hits);
    }

    @Test public void rejectsQuotaAndOtherClientErrorsWithoutRetry() throws Exception {
        for (int status : new int[]{302, 400, 401, 403, 404, 408, 429, 502, 503}) {
            List<String> hits = new ArrayList<>();
            try {
                WeatherRequest.get("/weather/v1/current/1/2", url -> {
                    hits.add(url.getHost());
                    WeatherRequest.checkStatus(status);
                    return new JSONObject();
                });
                fail("Expected HTTP error");
            } catch (IOException expected) {
                assertTrue(expected.getMessage().contains(String.valueOf(status)));
            }
            assertEquals(status == 408 || status >= 500
                    ? Arrays.asList(WeatherRoute.HOST, WeatherRoute.FALLBACK_HOST)
                    : Arrays.asList(WeatherRoute.HOST), hits);
        }
    }

    @Test public void retriesInvalidJson() throws Exception {
        JSONObject result = WeatherRequest.get("/weather/v1/current/1/2", url ->
                new JSONObject(url.getHost().equals(WeatherRoute.HOST) ? "<html>" : "{}"));
        assertNotNull(result);
    }
}
