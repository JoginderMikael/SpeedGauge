package com.speedgauge.app.model;

import androidx.annotation.NonNull;

public enum SpeedUnit {
    KMH("km/h", "km", 3.6, 1000.0),
    MPH("mph", "mi", 2.236936292, 1609.344);

    @NonNull
    private final String speedSymbol;
    @NonNull
    private final String distanceSymbol;
    private final double speedMultiplierFromMps;
    private final double distanceDivisorFromMeters;

    SpeedUnit(@NonNull String speedSymbol, @NonNull String distanceSymbol, double speedMultiplierFromMps, double distanceDivisorFromMeters) {
        this.speedSymbol = speedSymbol;
        this.distanceSymbol = distanceSymbol;
        this.speedMultiplierFromMps = speedMultiplierFromMps;
        this.distanceDivisorFromMeters = distanceDivisorFromMeters;
    }

    @NonNull
    public String getSpeedSymbol() {
        return speedSymbol;
    }

    @NonNull
    public String getDistanceSymbol() {
        return distanceSymbol;
    }

    public double getSpeedMultiplierFromMps() {
        return speedMultiplierFromMps;
    }

    public double getDistanceDivisorFromMeters() {
        return distanceDivisorFromMeters;
    }
}
