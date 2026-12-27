package com.speedgauge.app.tracker;

import android.location.Location;
import com.speedgauge.app.model.TripData;
import com.speedgauge.app.util.OverspeedManager;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

public class TripTrackerTest {

    private TripTracker tripTracker;
    private OverspeedManager overspeedManager;
    private static final double DELTA = 1e-4;

    @Before
    public void setUp() {
        overspeedManager = new OverspeedManager(null);
        tripTracker = new TripTracker(overspeedManager);
    }

    @Test
    public void testInitialState() {
        TripData data = tripTracker.getTripData();
        assertEquals(0.0, data.getCurrentSpeedMps(), DELTA);
        assertEquals(0.0, data.getSmoothSpeedMps(), DELTA);
        assertEquals(0.0, data.getMaxSpeedMps(), DELTA);
        assertEquals(0.0, data.getDistanceMeters(), DELTA);
        assertTrue(data.isRunning());
    }

    @Test
    public void testPauseResumeAndReset() {
        tripTracker.setRunning(false);
        assertFalse(tripTracker.isRunning());

        tripTracker.setRunning(true);
        assertTrue(tripTracker.isRunning());

        tripTracker.restoreState(1500.0, 30.0, 60000L, true);
        TripData restored = tripTracker.getTripData();
        assertEquals(1500.0, restored.getDistanceMeters(), DELTA);
        assertEquals(30.0, restored.getMaxSpeedMps(), DELTA);

        tripTracker.reset();
        TripData resetData = tripTracker.getTripData();
        assertEquals(0.0, resetData.getDistanceMeters(), DELTA);
        assertEquals(0.0, resetData.getMaxSpeedMps(), DELTA);
    }

    @Test
    public void testAverageSpeedCalculation() {
        tripTracker.restoreState(3600.0, 20.0, 100_000L, true); // 3600m in 100s = 36 m/s
        TripData data = tripTracker.getTripData();
        assertEquals(36.0, data.getAverageSpeedMps(), DELTA);
    }

    @Test
    public void testTogglePauseResume() {
        assertTrue(tripTracker.isRunning());
        tripTracker.togglePauseResume();
        assertFalse(tripTracker.isRunning());
        tripTracker.togglePauseResume();
        assertTrue(tripTracker.isRunning());
    }

    @Test
    public void testGpsSignalLost() {
        tripTracker.onGpsSignalLost();
        TripData data = tripTracker.getTripData();
        assertEquals(0.0, data.getSmoothSpeedMps(), DELTA);
        assertFalse(data.isGpsConnected());
    }

    @Test
    public void testOverspeedIntegration() {
        overspeedManager.setLimitSpeedMps(25.0);
        tripTracker.getOverspeedManager().checkSpeed(30.0, false);
        assertTrue(tripTracker.getOverspeedManager().isOverspeeding());
    }
}
