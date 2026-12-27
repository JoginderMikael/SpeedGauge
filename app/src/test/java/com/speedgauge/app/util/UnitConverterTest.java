package com.speedgauge.app.util;

import com.speedgauge.app.model.SpeedUnit;
import org.junit.Test;
import static org.junit.Assert.*;

public class UnitConverterTest {

    private static final double DELTA = 1e-4;

    @Test
    public void testMpsToKmh() {
        assertEquals(0.0, UnitConverter.convertSpeed(0.0, SpeedUnit.KMH), DELTA);
        assertEquals(36.0, UnitConverter.convertSpeed(10.0, SpeedUnit.KMH), DELTA);
        assertEquals(100.0, UnitConverter.convertSpeed(27.77777778, SpeedUnit.KMH), DELTA);
    }

    @Test
    public void testMpsToMph() {
        assertEquals(0.0, UnitConverter.convertSpeed(0.0, SpeedUnit.MPH), DELTA);
        assertEquals(22.3694, UnitConverter.convertSpeed(10.0, SpeedUnit.MPH), DELTA);
        assertEquals(60.0, UnitConverter.convertSpeed(26.8224, SpeedUnit.MPH), 1e-2);
    }

    @Test
    public void testDistanceConversion() {
        assertEquals(0.0, UnitConverter.convertDistance(0.0, SpeedUnit.KMH), DELTA);
        assertEquals(1.0, UnitConverter.convertDistance(1000.0, SpeedUnit.KMH), DELTA);
        assertEquals(5.5, UnitConverter.convertDistance(5500.0, SpeedUnit.KMH), DELTA);

        assertEquals(1.0, UnitConverter.convertDistance(1609.344, SpeedUnit.MPH), DELTA);
        assertEquals(10.0, UnitConverter.convertDistance(16093.44, SpeedUnit.MPH), DELTA);
    }

    @Test
    public void testKmhToMpsAndMphToMps() {
        assertEquals(10.0, UnitConverter.kmhToMps(36.0), DELTA);
        assertEquals(0.0, UnitConverter.kmhToMps(0.0), DELTA);

        assertEquals(10.0, UnitConverter.mphToMps(22.36936292), DELTA);
        assertEquals(0.0, UnitConverter.mphToMps(0.0), DELTA);
    }

    @Test
    public void testNullSafety() {
        // When null is passed, default to KMH
        assertEquals(36.0, UnitConverter.convertSpeed(10.0, null), DELTA);
        assertEquals(1.0, UnitConverter.convertDistance(1000.0, null), DELTA);
    }
}
