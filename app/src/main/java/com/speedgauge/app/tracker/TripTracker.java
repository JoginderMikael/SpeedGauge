package com.speedgauge.app.tracker;

import android.location.Location;
import android.os.Build;
import android.os.SystemClock;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.speedgauge.app.model.TripData;
import com.speedgauge.app.util.ExponentialSmoothingFilter;
import com.speedgauge.app.util.OverspeedManager;
import com.speedgauge.app.util.SensorFusionManager;

public class TripTracker {
    public static final long GPS_TIMEOUT_MS = 5000L;
    public static final float MAX_SPEED_ACCURACY_THRESHOLD_MPS = 3.0f;
    public static final float MAX_SINGLE_STEP_DISTANCE_METERS = 500.0f;

    public interface OnTripUpdateListener {
        void onTripUpdated(@NonNull TripData tripData);
    }

    public interface TimeProvider {
        long elapsedRealtime();
    }

    private final ExponentialSmoothingFilter smoothingFilter;
    private final OverspeedManager overspeedManager;
    private final TimeProvider timeProvider;
    @Nullable
    private SensorFusionManager.AltitudeProvider altitudeProvider;
    @Nullable
    private SensorFusionManager.ForwardAccelerationProvider forwardAccelerationProvider;

    private double totalDistanceMeters = 0.0;
    private double maxSpeedMps = 0.0;
    private double currentRawSpeedMps = 0.0;
    private double currentSmoothSpeedMps = 0.0;

    private long savedElapsedMillis = 0L;
    private long clockStartTimestamp = 0L;
    private boolean running = true;

    private long lastReceivedTimestamp = 0L;
    private long lastFixNs = 0L;
    private float lastLocationAccuracyMeters = -1.0f;
    private float lastSpeedAccuracyMps = -1.0f;
    @NonNull
    private String providerTag = "";

    @Nullable
    private Location previousLocation = null;
    private double previousAltitude = Double.NaN;
    private boolean previousAltitudeSet = false;
    @Nullable
    private OnTripUpdateListener listener;

    public TripTracker(@NonNull OverspeedManager overspeedManager) {
        this(overspeedManager, () -> {
            try {
                return SystemClock.elapsedRealtime();
            } catch (Throwable t) {
                return System.currentTimeMillis();
            }
        });
    }

    public TripTracker(@NonNull OverspeedManager overspeedManager, @NonNull TimeProvider timeProvider) {
        this.smoothingFilter = new ExponentialSmoothingFilter();
        this.overspeedManager = overspeedManager;
        this.timeProvider = timeProvider != null ? timeProvider : System::currentTimeMillis;
    }

    public void setAltitudeProvider(@Nullable SensorFusionManager.AltitudeProvider altitudeProvider) {
        this.altitudeProvider = altitudeProvider;
    }

    public void setForwardAccelerationProvider(@Nullable SensorFusionManager.ForwardAccelerationProvider forwardAccelerationProvider) {
        this.forwardAccelerationProvider = forwardAccelerationProvider;
    }

    public void setListener(@Nullable OnTripUpdateListener listener) {
        this.listener = listener;
    }

    public void setRunning(boolean running) {
        if (this.running == running) {
            return;
        }
        if (running) {
            this.running = true;
            this.clockStartTimestamp = timeProvider.elapsedRealtime();
        } else {
            this.savedElapsedMillis = getTripTimeMillis();
            this.clockStartTimestamp = 0L;
            this.running = false;
        }
        notifyUpdate();
    }

    public boolean isRunning() {
        return running;
    }

    public void togglePauseResume() {
        setRunning(!running);
    }

    public void reset() {
        totalDistanceMeters = 0.0;
        maxSpeedMps = 0.0;
        savedElapsedMillis = 0L;
        clockStartTimestamp = running ? timeProvider.elapsedRealtime() : 0L;
        currentRawSpeedMps = 0.0;
        currentSmoothSpeedMps = 0.0;
        lastFixNs = 0L;
        previousLocation = null;
        previousAltitude = Double.NaN;
        previousAltitudeSet = false;
        smoothingFilter.reset();
        notifyUpdate();
    }

    public void startClock() {
        if (running && clockStartTimestamp == 0L) {
            clockStartTimestamp = timeProvider.elapsedRealtime();
        }
    }

    public void stopClock() {
        if (running && clockStartTimestamp > 0L) {
            savedElapsedMillis = getTripTimeMillis();
            clockStartTimestamp = 0L;
        }
    }

    public long getTripTimeMillis() {
        return savedElapsedMillis + (running && clockStartTimestamp > 0L ? timeProvider.elapsedRealtime() - clockStartTimestamp : 0L);
    }

    public boolean isGpsFresh() {
        return lastReceivedTimestamp > 0L && (timeProvider.elapsedRealtime() - lastReceivedTimestamp) < GPS_TIMEOUT_MS;
    }

    public void onLocationReceived(@Nullable Location loc, @NonNull String providerName) {
        if (loc == null) {
            return;
        }
        this.providerTag = providerName != null ? providerName : "";

        long now = timeProvider.elapsedRealtime();
        long locElapsedNanos = loc.getElapsedRealtimeNanos();
        if (locElapsedNanos > 0L) {
            long locElapsedMs = locElapsedNanos / 1_000_000L;
            long age = now - locElapsedMs;
            if (age > GPS_TIMEOUT_MS) {
                return;
            }
        }
        long ns = (locElapsedNanos > 0L) ? locElapsedNanos : (now * 1_000_000L);

        double rawSpeed;
        if (loc.hasSpeed() && Float.isFinite(loc.getSpeed())) {
            rawSpeed = Math.max(0.0, loc.getSpeed());
        } else if (previousLocation != null && lastFixNs > 0L) {
            double dt = (ns - lastFixNs) / 1e9;
            if (dt > 0.0 && dt < 10.0) {
                float stepDist2D = previousLocation.distanceTo(loc);
                rawSpeed = stepDist2D / dt;
            } else {
                rawSpeed = 0.0;
            }
        } else {
            rawSpeed = 0.0;
        }

        double currentAlt = Double.NaN;
        boolean hasAlt = false;
        if (altitudeProvider != null) {
            double baroAlt = altitudeProvider.getAltitudeMeters();
            if (!Double.isNaN(baroAlt) && Double.isFinite(baroAlt) && baroAlt != 0.0) {
                currentAlt = baroAlt;
                hasAlt = true;
            }
        }
        if (!hasAlt && loc.hasAltitude() && Double.isFinite(loc.getAltitude())) {
            currentAlt = loc.getAltitude();
            hasAlt = true;
        }

        if ((Build.VERSION.SDK_INT >= Build.VERSION_CODES.O || Build.VERSION.SDK_INT == 0) && (loc.hasVerticalAccuracy() || altitudeProvider != null)) {
            double dt = (lastFixNs > 0L) ? ((ns - lastFixNs) / 1e9) : 0.0;
            if (dt > 0.0 && dt < 10.0 && previousAltitudeSet && hasAlt) {
                double vz = (currentAlt - previousAltitude) / dt;
                if (Math.abs(vz) < 100.0) {
                    rawSpeed = Math.sqrt(rawSpeed * rawSpeed + vz * vz);
                }
            }
        }

        double raw = rawSpeed;
        if (raw < smoothingFilter.getZeroCutoff()) {
            raw = 0.0;
        }

        double smooth = smoothingFilter.update(raw, ns);

        currentRawSpeedMps = raw;
        currentSmoothSpeedMps = smooth;
        lastLocationAccuracyMeters = loc.hasAccuracy() ? loc.getAccuracy() : -1.0f;
        lastSpeedAccuracyMps = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && loc.hasSpeedAccuracy())
                ? loc.getSpeedAccuracyMetersPerSecond() : -1.0f;

        if (running) {
            // Distance calculation via Coordinates (Location.distanceTo) and Altitude (3D Pythagorean Vectoring)
            if (previousLocation != null) {
                float stepDist2D = previousLocation.distanceTo(loc);
                double altDelta = 0.0;

                if (previousAltitudeSet && hasAlt) {
                    altDelta = currentAlt - previousAltitude;
                }

                // 3D Distance Formula
                double stepDist3D = Math.sqrt(stepDist2D * stepDist2D + altDelta * altDelta);

                // Filter out standing-still GPS drift and teleport jumps
                boolean isMoving = raw > 0.0 || smooth > 0.0;
                if (isMoving && stepDist3D > 0 && stepDist3D < MAX_SINGLE_STEP_DISTANCE_METERS) {
                    totalDistanceMeters += stepDist3D;
                }
            }
            previousLocation = loc;
            if (hasAlt) {
                previousAltitude = currentAlt;
                previousAltitudeSet = true;
            }
            maxSpeedMps = Math.max(maxSpeedMps, smooth);
        } else {
            previousLocation = loc;
            if (hasAlt) {
                previousAltitude = currentAlt;
                previousAltitudeSet = true;
            }
        }

        lastFixNs = ns;
        lastReceivedTimestamp = now;

        overspeedManager.checkSpeed(smooth, true);
        notifyUpdate();
    }

    public void onGpsSignalLost() {
        lastReceivedTimestamp = 0L;
        lastFixNs = 0L;
        currentRawSpeedMps = 0.0;
        currentSmoothSpeedMps = 0.0;
        notifyUpdate();
    }

    @NonNull
    public TripData getTripData() {
        boolean fresh = isGpsFresh();
        double speed;

        if (fresh) {
            speed = currentSmoothSpeedMps;
        } else {
            // Tunnel Extrapolation: Graceful rolling decay / dynamic accelerometer integration up to 15s instead of instant drop to 0
            if (lastReceivedTimestamp > 0L) {
                long elapsedSinceLastFix = timeProvider.elapsedRealtime() - lastReceivedTimestamp;
                if (elapsedSinceLastFix < 15000L && currentSmoothSpeedMps > 0) {
                    double dtSec = (elapsedSinceLastFix - GPS_TIMEOUT_MS) / 1000.0;
                    if (forwardAccelerationProvider != null) {
                        float forwardAccel = forwardAccelerationProvider.getForwardAccelerationMps2();
                        // Integrate forward acceleration: v(t) = v0 + a * dt
                        speed = Math.max(0.0, currentSmoothSpeedMps + (forwardAccel * dtSec));
                    } else {
                        // Apply rolling friction decay (~0.2 m/s²)
                        speed = Math.max(0.0, currentSmoothSpeedMps - (0.2 * dtSec));
                    }
                } else {
                    speed = 0.0;
                }
            } else {
                speed = 0.0;
            }
        }

        boolean overspeed = fresh && overspeedManager.isOverspeeding();

        return new TripData(
                currentRawSpeedMps,
                speed,
                maxSpeedMps,
                totalDistanceMeters,
                getTripTimeMillis(),
                running,
                fresh,
                overspeed,
                lastLocationAccuracyMeters,
                lastSpeedAccuracyMps,
                providerTag
        );
    }

    public void notifyUpdate() {
        if (listener != null) {
            listener.onTripUpdated(getTripData());
        }
    }

    public void restoreState(double distanceMeters, double maxSpeedMps, long elapsedMillis, boolean running) {
        this.totalDistanceMeters = Math.max(0, distanceMeters);
        this.maxSpeedMps = Math.max(0, maxSpeedMps);
        this.savedElapsedMillis = Math.max(0, elapsedMillis);
        this.running = running;
        this.clockStartTimestamp = (running ? timeProvider.elapsedRealtime() : 0L);
    }

    public double getTotalDistanceMeters() {
        return totalDistanceMeters;
    }

    public double getMaxSpeedMps() {
        return maxSpeedMps;
    }

    public double getCurrentSmoothSpeedMps() {
        return currentSmoothSpeedMps;
    }

    public OverspeedManager getOverspeedManager() {
        return overspeedManager;
    }
}
