package ru.nick.ntmphysicsplus.thermal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Temperature → scanner colour mapping: grey at 0 °C, blue below, red above. */
class TemperatureColorsTest {

    @Test
    void neutralAtZero() {
        assertEquals(TemperatureColors.NEUTRAL, TemperatureColors.rgbFor(0.0));
    }

    @Test
    void blueBelowZero() {
        int cold = TemperatureColors.rgbFor(-20.0);
        int r = (cold >> 16) & 0xFF;
        int b = cold & 0xFF;
        assertTrue(b > r, "cold colours must be blue-dominant");
        assertTrue(b > ((TemperatureColors.NEUTRAL) & 0xFF), "bluer than neutral");
    }

    @Test
    void redAboveZero() {
        int hot = TemperatureColors.rgbFor(30.0);
        int r = (hot >> 16) & 0xFF;
        int b = hot & 0xFF;
        assertTrue(r > b, "hot colours must be red-dominant");
    }

    @Test
    void saturatesAtExtremes() {
        assertEquals(TemperatureColors.rgbFor(-40.0), TemperatureColors.rgbFor(-273.0));
        assertEquals(TemperatureColors.rgbFor(60.0), TemperatureColors.rgbFor(5000.0));
    }

    @Test
    void monotonicTowardSaturation() {
        int m20 = TemperatureColors.rgbFor(-20.0);
        int m40 = TemperatureColors.rgbFor(-40.0);
        int b20 = m20 & 0xFF;
        int b40 = m40 & 0xFF;
        assertTrue(b40 >= b20, "colder must be at least as blue");
    }
}
