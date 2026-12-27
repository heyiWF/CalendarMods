package org.mods.themes;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class StudioWeatherTest {
    @Test public void weatherRequiresADedicatedHost() {
        assertTrue(StudioWeather.isApiHost("example.xy.qweatherapi.com"));
        assertFalse(StudioWeather.isApiHost(""));
        assertFalse(StudioWeather.isApiHost("devapi.qweather.com"));
        assertFalse(StudioWeather.isApiHost("https://example.xy.qweatherapi.com"));
        assertFalse(StudioWeather.isApiHost("example.xy.qweatherapi.com/path"));
        assertFalse(StudioWeather.isApiHost("example.xy.qweatherapi.com.invalid"));
    }
}
