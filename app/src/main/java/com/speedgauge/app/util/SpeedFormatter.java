package com.speedgauge.app.util;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.speedgauge.app.model.SpeedUnit;
import java.util.Locale;

public final class SpeedFormatter {

    private SpeedFormatter() {
        // Prevent instantiation
    }

    @NonNull
    public static String formatNumber(double number, int decimals) {
        if (!Double.isFinite(number)) {
            return "—";
        }
        return String.format(Locale.getDefault(), "%." + Math.max(0, decimals) + "f", number);
    }

    @NonNull
    public static String formatSpeed(double speedMps, @NonNull SpeedUnit unit, int decimals) {
        double converted = UnitConverter.convertSpeed(speedMps, unit);
        return formatNumber(converted, decimals) + " " + unit.getSpeedSymbol();
    }

    @NonNull
    public static String formatDistance(double distanceMeters, @NonNull SpeedUnit unit, int decimals) {
        double converted = UnitConverter.convertDistance(distanceMeters, unit);
        return formatNumber(converted, decimals) + " " + unit.getDistanceSymbol();
    }

    @NonNull
    public static String formatTripTime(long elapsedMillis) {
        long totalSeconds = Math.max(0, elapsedMillis / 1000);
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        return String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, seconds);
    }

    @NonNull
    public static String formatPositionAccuracy(float accuracyMeters) {
        if (accuracyMeters <= 0 || !Float.isFinite(accuracyMeters)) {
            return "Position accuracy unavailable";
        }
        return String.format(Locale.getDefault(), "Position ±%.0f m", accuracyMeters);
    }

    @NonNull
    public static String formatSpeedAccuracy(float speedAccuracyMps, @NonNull SpeedUnit unit) {
        if (speedAccuracyMps <= 0 || !Float.isFinite(speedAccuracyMps)) {
            return "";
        }
        double accuracyInUnit = speedAccuracyMps * unit.getSpeedMultiplierFromMps();
        return String.format(Locale.getDefault(), "  ·  Speed ±%.1f %s", accuracyInUnit, unit.getSpeedSymbol());
    }
}
