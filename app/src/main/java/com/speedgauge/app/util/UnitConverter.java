package com.speedgauge.app.util;

import androidx.annotation.NonNull;
import com.speedgauge.app.model.SpeedUnit;

public final class UnitConverter {

    private UnitConverter() {
        // Prevent instantiation
    }

    public static double convertSpeed(double speedMps, @NonNull SpeedUnit unit) {
        if (unit == null) {
            unit = SpeedUnit.KMH;
        }
        return speedMps * unit.getSpeedMultiplierFromMps();
    }

    public static double convertDistance(double distanceMeters, @NonNull SpeedUnit unit) {
        if (unit == null) {
            unit = SpeedUnit.KMH;
        }
        return distanceMeters / unit.getDistanceDivisorFromMeters();
    }

    public static double kmhToMps(double speedKmh) {
        return speedKmh / 3.6;
    }

    public static double mphToMps(double speedMph) {
        return speedMph / 2.236936292;
    }
}
