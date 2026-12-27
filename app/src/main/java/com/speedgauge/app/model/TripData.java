package com.speedgauge.app.model;

import androidx.annotation.NonNull;

public class TripData {
    private final double currentSpeedMps;
    private final double smoothSpeedMps;
    private final double maxSpeedMps;
    private final double distanceMeters;
    private final long elapsedMillis;
    private final boolean running;
    private final boolean gpsConnected;
    private final boolean overspeeding;
    private final float locationAccuracyMeters;
    private final float speedAccuracyMps;
    @NonNull
    private final String providerTag;

    public TripData(double currentSpeedMps,
                    double smoothSpeedMps,
                    double maxSpeedMps,
                    double distanceMeters,
                    long elapsedMillis,
                    boolean running,
                    boolean gpsConnected,
                    boolean overspeeding,
                    float locationAccuracyMeters,
                    float speedAccuracyMps,
                    @NonNull String providerTag) {
        this.currentSpeedMps = Math.max(0, currentSpeedMps);
        this.smoothSpeedMps = Math.max(0, smoothSpeedMps);
        this.maxSpeedMps = Math.max(0, maxSpeedMps);
        this.distanceMeters = Math.max(0, distanceMeters);
        this.elapsedMillis = Math.max(0, elapsedMillis);
        this.running = running;
        this.gpsConnected = gpsConnected;
        this.overspeeding = overspeeding;
        this.locationAccuracyMeters = locationAccuracyMeters;
        this.speedAccuracyMps = speedAccuracyMps;
        this.providerTag = providerTag != null ? providerTag : "";
    }

    public double getCurrentSpeedMps() {
        return currentSpeedMps;
    }

    public double getSmoothSpeedMps() {
        return smoothSpeedMps;
    }

    public double getMaxSpeedMps() {
        return maxSpeedMps;
    }

    public double getDistanceMeters() {
        return distanceMeters;
    }

    public long getElapsedMillis() {
        return elapsedMillis;
    }

    public double getAverageSpeedMps() {
        if (elapsedMillis <= 0) {
            return 0.0;
        }
        return distanceMeters / (elapsedMillis / 1000.0);
    }

    public boolean isRunning() {
        return running;
    }

    public boolean isGpsConnected() {
        return gpsConnected;
    }

    public boolean isOverspeeding() {
        return overspeeding;
    }

    public float getLocationAccuracyMeters() {
        return locationAccuracyMeters;
    }

    public float getSpeedAccuracyMps() {
        return speedAccuracyMps;
    }

    @NonNull
    public String getProviderTag() {
        return providerTag;
    }
}
