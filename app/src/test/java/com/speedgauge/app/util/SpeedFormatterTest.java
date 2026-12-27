package com.speedgauge.app.util;

import com.speedgauge.app.model.SpeedUnit;
import org.junit.Test;
import static org.junit.Assert.*;

public class SpeedFormatterTest {

    @Test
    public void testFormatNumber() {
        assertEquals("12.3", SpeedFormatter.formatNumber(12.345, 1));
        assertEquals("12.35", SpeedFormatter.formatNumber(12.345, 2));
        assertEquals("0", SpeedFormatter.formatNumber(0.0, 0));
        assertEquals("—", SpeedFormatter.formatNumber(Double.NaN, 1));
        assertEquals("—", SpeedFormatter.formatNumber(Double.POSITIVE_INFINITY, 1));
    }

    @Test
    public void testFormatSpeed() {
        // 10 m/s = 36.0 km/h
        assertEquals("36.0 km/h", SpeedFormatter.formatSpeed(10.0, SpeedUnit.KMH, 1));
        // 10 m/s = 22.4 mph
        assertEquals("22.4 mph", SpeedFormatter.formatSpeed(10.0, SpeedUnit.MPH, 1));
    }

    @Test
    public void testFormatDistance() {
        assertEquals("1.00 km", SpeedFormatter.formatDistance(1000.0, SpeedUnit.KMH, 2));
        assertEquals("2.50 km", SpeedFormatter.formatDistance(2500.0, SpeedUnit.KMH, 2));
        assertEquals("1.00 mi", SpeedFormatter.formatDistance(1609.344, SpeedUnit.MPH, 2));
    }

    @Test
    public void testFormatTripTime() {
        assertEquals("00:00:00", SpeedFormatter.formatTripTime(0));
        assertEquals("00:00:45", SpeedFormatter.formatTripTime(45_000));
        assertEquals("00:01:05", SpeedFormatter.formatTripTime(65_000));
        assertEquals("01:15:30", SpeedFormatter.formatTripTime((1 * 3600 + 15 * 60 + 30) * 1000L));
        assertEquals("10:00:00", SpeedFormatter.formatTripTime(10 * 3600 * 1000L));
    }

    @Test
    public void testFormatAccuracy() {
        assertEquals("Position ±5 m", SpeedFormatter.formatPositionAccuracy(5.2f));
        assertEquals("Position accuracy unavailable", SpeedFormatter.formatPositionAccuracy(-1.0f));
        assertEquals("Position accuracy unavailable", SpeedFormatter.formatPositionAccuracy(Float.NaN));

        assertEquals("  ·  Speed ±3.6 km/h", SpeedFormatter.formatSpeedAccuracy(1.0f, SpeedUnit.KMH));
        assertEquals("", SpeedFormatter.formatSpeedAccuracy(-1.0f, SpeedUnit.KMH));
    }
}
