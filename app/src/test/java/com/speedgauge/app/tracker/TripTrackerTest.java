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
    private static final double DELTA = 1e-3;

    private static class TestLocation extends Location {
        private boolean hasSpeed = true;
        private float speed = 0.0f;
        private long elapsedRealtimeNanos = 0L;
        private boolean hasAltitude = false;
        private double altitude = 0.0;
        private boolean hasVerticalAccuracy = false;
        private float distanceToResult = 0.0f;

        public TestLocation(String provider) {
            super(provider);
        }

        @Override
        public boolean hasSpeed() {
            return hasSpeed;
        }

        public void setHasSpeed(boolean hasSpeed) {
            this.hasSpeed = hasSpeed;
        }

        @Override
        public float getSpeed() {
            return speed;
        }

        public void setSpeedVal(float speed) {
            this.speed = speed;
            this.hasSpeed = true;
        }

        @Override
        public long getElapsedRealtimeNanos() {
            return elapsedRealtimeNanos;
        }

        public void setElapsedRealtimeNanosVal(long ns) {
            this.elapsedRealtimeNanos = ns;
        }

        @Override
        public boolean hasAltitude() {
            return hasAltitude;
        }

        @Override
        public double getAltitude() {
            return altitude;
        }

        public void setAltitudeVal(double alt) {
            this.altitude = alt;
            this.hasAltitude = true;
        }

        @Override
        public boolean hasVerticalAccuracy() {
            return hasVerticalAccuracy;
        }

        public void setHasVerticalAccuracy(boolean val) {
            this.hasVerticalAccuracy = val;
        }

        @Override
        public float distanceTo(Location dest) {
            return distanceToResult;
        }

        public void setDistanceToResult(float dist) {
            this.distanceToResult = dist;
        }
    }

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

    @Test
    public void test3DDistanceCalculationOnSlope() {
        long[] timeHolder = new long[]{10_000L};
        TripTracker tracker = new TripTracker(overspeedManager, () -> timeHolder[0]);

        TestLocation loc1 = new TestLocation("GPS");
        loc1.setSpeedVal(10.0f);
        loc1.setElapsedRealtimeNanosVal(10_000_000_000L);
        loc1.setAltitudeVal(100.0);

        tracker.onLocationReceived(loc1, "GPS");

        timeHolder[0] = 11_000L;
        TestLocation loc2 = new TestLocation("GPS");
        loc2.setSpeedVal(10.0f);
        loc2.setElapsedRealtimeNanosVal(11_000_000_000L);
        loc2.setAltitudeVal(130.0); // delta h = 30m
        loc1.setDistanceToResult(40.0f); // 2D dist = 40m

        tracker.onLocationReceived(loc2, "GPS");

        // sqrt(40^2 + 30^2) = 50m
        TripData data = tracker.getTripData();
        assertEquals(50.0, data.getDistanceMeters(), DELTA);
    }

    @Test
    public void test3DSpeedCalculationWithVerticalVelocity() {
        long[] timeHolder = new long[]{10_000L};
        TripTracker tracker = new TripTracker(overspeedManager, () -> timeHolder[0]);

        TestLocation loc1 = new TestLocation("GPS");
        loc1.setSpeedVal(20.0f);
        loc1.setElapsedRealtimeNanosVal(10_000_000_000L);
        loc1.setAltitudeVal(100.0);
        loc1.setHasVerticalAccuracy(true);

        tracker.onLocationReceived(loc1, "GPS");

        timeHolder[0] = 11_000L;
        TestLocation loc2 = new TestLocation("GPS");
        loc2.setSpeedVal(20.0f); // horizontal speed = 20 m/s
        loc2.setElapsedRealtimeNanosVal(11_000_000_000L); // dt = 1.0s
        loc2.setAltitudeVal(110.0); // delta h = 10m -> vz = 10 m/s
        loc2.setHasVerticalAccuracy(true);

        tracker.onLocationReceived(loc2, "GPS");

        // rawSpeed = sqrt(20^2 + 10^2) = sqrt(500) ≈ 22.36068 m/s
        TripData data = tracker.getTripData();
        assertEquals(Math.sqrt(500.0), data.getCurrentSpeedMps(), 0.05);
    }

    @Test
    public void testTunnelDeadReckoningSpeedExtrapolation() {
        long[] timeHolder = new long[]{10_000L};
        TripTracker tracker = new TripTracker(overspeedManager, () -> timeHolder[0]);

        TestLocation loc = new TestLocation("GPS");
        loc.setSpeedVal(20.0f);
        loc.setElapsedRealtimeNanosVal(10_000_000_000L);

        tracker.onLocationReceived(loc, "GPS");

        // Fresh GPS within 5 seconds
        timeHolder[0] = 13_000L; // 3s after fix
        assertTrue(tracker.isGpsFresh());
        double initialSmoothSpeed = tracker.getTripData().getSmoothSpeedMps();
        assertTrue(initialSmoothSpeed > 0);

        // Tunnel entry: GPS signal lost, 7 seconds after fix (2 seconds past GPS_TIMEOUT_MS)
        timeHolder[0] = 17_000L;
        assertFalse(tracker.isGpsFresh());
        TripData tunnelData = tracker.getTripData();
        // dtSec = (7000 - 5000) / 1000 = 2.0s. Decay = 0.2 * 2.0 = 0.4 m/s
        double expectedSpeed = Math.max(0.0, initialSmoothSpeed - (0.2 * 2.0));
        assertEquals(expectedSpeed, tunnelData.getSmoothSpeedMps(), DELTA);

        // After 15 seconds from last fix: speed must drop to 0
        timeHolder[0] = 26_000L; // 16s after fix
        assertFalse(tracker.isGpsFresh());
        TripData longOutageData = tracker.getTripData();
        assertEquals(0.0, longOutageData.getSmoothSpeedMps(), DELTA);
    }

    @Test
    public void testBarometricAltitudeTakesPrecedenceOverGpsAltitude() {
        long[] timeHolder = new long[]{10_000L};
        TripTracker tracker = new TripTracker(overspeedManager, () -> timeHolder[0]);

        double[] baroAlt = new double[]{500.0};
        tracker.setAltitudeProvider(() -> baroAlt[0]);

        TestLocation loc1 = new TestLocation("GPS");
        loc1.setSpeedVal(10.0f);
        loc1.setElapsedRealtimeNanosVal(10_000_000_000L);
        loc1.setAltitudeVal(100.0); // GPS altitude = 100, but baro is 500

        tracker.onLocationReceived(loc1, "GPS");

        timeHolder[0] = 11_000L;
        TestLocation loc2 = new TestLocation("GPS");
        loc2.setSpeedVal(10.0f);
        loc2.setElapsedRealtimeNanosVal(11_000_000_000L);
        loc2.setAltitudeVal(100.0); // GPS altitude unchanged
        baroAlt[0] = 530.0; // Barometer altitude changed +30m
        loc1.setDistanceToResult(40.0f); // 2D dist = 40m

        tracker.onLocationReceived(loc2, "GPS");

        // sqrt(40^2 + 30^2) = 50m using barometric altitude delta
        TripData data = tracker.getTripData();
        assertEquals(50.0, data.getDistanceMeters(), DELTA);
    }

    @Test
    public void testDynamicTunnelDeadReckoningWithAccelerometer() {
        long[] timeHolder = new long[]{10_000L};
        TripTracker tracker = new TripTracker(overspeedManager, () -> timeHolder[0]);

        float[] forwardAccel = new float[]{1.5f}; // Vehicle accelerates inside tunnel at +1.5 m/s²
        tracker.setForwardAccelerationProvider(() -> forwardAccel[0]);

        TestLocation loc = new TestLocation("GPS");
        loc.setSpeedVal(15.0f);
        loc.setElapsedRealtimeNanosVal(10_000_000_000L);

        tracker.onLocationReceived(loc, "GPS");

        timeHolder[0] = 17_000L; // 7s after fix -> dtSec = (7000 - 5000) / 1000 = 2.0s
        assertFalse(tracker.isGpsFresh());
        double initialSmoothSpeed = tracker.getCurrentSmoothSpeedMps();

        TripData tunnelData = tracker.getTripData();
        // v = v0 + (a * dt) = v0 + (1.5 * 2.0) = v0 + 3.0 m/s
        assertEquals(initialSmoothSpeed + 3.0, tunnelData.getSmoothSpeedMps(), DELTA);

        // Vehicle brakes inside tunnel at -2.0 m/s²
        forwardAccel[0] = -2.0f;
        tunnelData = tracker.getTripData();
        // v = v0 + (-2.0 * 2.0) = v0 - 4.0 m/s
        assertEquals(Math.max(0.0, initialSmoothSpeed - 4.0), tunnelData.getSmoothSpeedMps(), DELTA);
    }

    @Test
    public void testLocationWithoutExplicitSpeedIsAcceptedAndCalculatesSpeed() {
        long[] timeHolder = new long[]{10_000L};
        TripTracker tracker = new TripTracker(overspeedManager, () -> timeHolder[0]);

        TestLocation loc1 = new TestLocation("GPS");
        loc1.setHasSpeed(false);
        loc1.setElapsedRealtimeNanosVal(10_000_000_000L);

        tracker.onLocationReceived(loc1, "GPS");

        // First fix without speed is accepted and establishes GPS connection
        assertTrue(tracker.isGpsFresh());
        TripData data1 = tracker.getTripData();
        assertTrue(data1.isGpsConnected());
        assertEquals(0.0, data1.getCurrentSpeedMps(), DELTA);

        // Second fix 1 second later with 15m distance moved
        timeHolder[0] = 11_000L;
        TestLocation loc2 = new TestLocation("GPS");
        loc2.setHasSpeed(false);
        loc2.setElapsedRealtimeNanosVal(11_000_000_000L);
        loc1.setDistanceToResult(15.0f); // 15m in 1s = 15 m/s

        tracker.onLocationReceived(loc2, "GPS");

        assertTrue(tracker.isGpsFresh());
        TripData data2 = tracker.getTripData();
        assertEquals(15.0, data2.getCurrentSpeedMps(), DELTA);
        assertEquals(15.0, data2.getDistanceMeters(), DELTA);
    }

    @Test
    public void testLocationWithZeroElapsedRealtimeNanosIsAccepted() {
        long[] timeHolder = new long[]{200_000L}; // Device uptime is 200s
        TripTracker tracker = new TripTracker(overspeedManager, () -> timeHolder[0]);

        TestLocation loc = new TestLocation("GPS");
        loc.setSpeedVal(12.0f);
        loc.setElapsedRealtimeNanosVal(0L); // elapsedRealtimeNanos is not set (0)

        tracker.onLocationReceived(loc, "GPS");

        // Fix with 0 elapsed nanos must not be dropped as stale (> GPS_TIMEOUT_MS)
        assertTrue(tracker.isGpsFresh());
        TripData data = tracker.getTripData();
        assertTrue(data.isGpsConnected());
        assertEquals(12.0, data.getCurrentSpeedMps(), DELTA);
    }

    @Test
    public void testLocationWithHighSpeedAccuracyDoesNotKillGpsConnection() {
        long[] timeHolder = new long[]{10_000L};
        TripTracker tracker = new TripTracker(overspeedManager, () -> timeHolder[0]);

        TestLocation loc = new TestLocation("GPS");
        loc.setSpeedVal(10.0f);
        loc.setElapsedRealtimeNanosVal(10_000_000_000L);

        tracker.onLocationReceived(loc, "GPS");
        assertTrue(tracker.isGpsFresh());

        // Subsequent fix with higher speed accuracy should not wipe lastReceivedTimestamp
        timeHolder[0] = 12_000L;
        TestLocation loc2 = new TestLocation("GPS");
        loc2.setSpeedVal(10.0f);
        loc2.setElapsedRealtimeNanosVal(12_000_000_000L);

        tracker.onLocationReceived(loc2, "GPS");
        assertTrue(tracker.isGpsFresh());
        TripData data = tracker.getTripData();
        assertTrue(data.isGpsConnected());
    }
}
