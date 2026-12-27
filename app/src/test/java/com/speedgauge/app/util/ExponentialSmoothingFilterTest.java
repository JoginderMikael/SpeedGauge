package com.speedgauge.app.util;

import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

public class ExponentialSmoothingFilterTest {

    private ExponentialSmoothingFilter filter;
    private static final double DELTA = 1e-4;

    @Before
    public void setUp() {
        filter = new ExponentialSmoothingFilter(0.7, 0.6);
    }

    @Test
    public void testInitialState() {
        assertEquals(0.0, filter.getSmoothSpeed(), DELTA);
    }

    @Test
    public void testFirstSampleSnapsToRaw() {
        // First sample with dt <= 0 should immediately set smooth speed
        double result = filter.filter(15.0, 0.0);
        assertEquals(15.0, result, DELTA);
        assertEquals(15.0, filter.getSmoothSpeed(), DELTA);
    }

    @Test
    public void testExponentialSmoothingStepResponse() {
        // Initial fix
        filter.filter(10.0, 0.0);

        // Step up to 20 m/s with dt = 0.7s (tau = 0.7s)
        // alpha = 1 - exp(-0.7 / 0.7) = 1 - 1/e ≈ 0.63212
        // smooth = 10 + (20 - 10) * 0.63212 = 16.3212
        double result = filter.filter(20.0, 0.7);
        double expected = 10.0 + (20.0 - 10.0) * (1.0 - Math.exp(-1.0));
        assertEquals(expected, result, DELTA);
    }

    @Test
    public void testZeroCutoffThreshold() {
        // Values below 0.6 m/s should be treated as 0
        double result = filter.filter(0.4, 0.0);
        assertEquals(0.0, result, DELTA);

        // Slowing down to raw = 0 when smooth < 0.6 snaps to 0
        filter.filter(0.55, 0.0);
        double zeroSnap = filter.filter(0.0, 0.5);
        assertEquals(0.0, zeroSnap, DELTA);
    }

    @Test
    public void testLargeDtResetsToRaw() {
        filter.filter(10.0, 0.0);
        // dt > 5s indicates gap / signal drop, so it should reset directly to new raw speed
        double result = filter.filter(25.0, 6.0);
        assertEquals(25.0, result, DELTA);
    }

    @Test
    public void testReset() {
        filter.filter(20.0, 0.0);
        assertEquals(20.0, filter.getSmoothSpeed(), DELTA);
        filter.reset();
        assertEquals(0.0, filter.getSmoothSpeed(), DELTA);
    }

    @Test
    public void testUpdateWithTimestampNanos() {
        long t0 = 1_000_000_000L;
        double s0 = filter.update(10.0, t0);
        assertEquals(10.0, s0, DELTA);

        long t1 = t0 + 700_000_000L; // 0.7s later
        double s1 = filter.update(20.0, t1);
        double expected = 10.0 + (20.0 - 10.0) * (1.0 - Math.exp(-1.0));
        assertEquals(expected, s1, DELTA);
    }
}
