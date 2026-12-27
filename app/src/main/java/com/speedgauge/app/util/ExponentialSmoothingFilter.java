package com.speedgauge.app.util;

public class ExponentialSmoothingFilter {
    public static final double DEFAULT_TAU = 0.7; // seconds
    public static final double DEFAULT_ZERO_CUTOFF = 0.6; // m/s (~2.16 km/h)
    public static final double MAX_DT_SECONDS = 5.0; // max elapsed time before reset

    private double smoothSpeed = 0.0;
    private double tau = DEFAULT_TAU;
    private double zeroCutoff = DEFAULT_ZERO_CUTOFF;
    private boolean initialized = false;
    private long lastTimestampNs = 0;

    public ExponentialSmoothingFilter() {
        this(DEFAULT_TAU, DEFAULT_ZERO_CUTOFF);
    }

    public ExponentialSmoothingFilter(double tau, double zeroCutoff) {
        this.tau = tau > 0 ? tau : DEFAULT_TAU;
        this.zeroCutoff = Math.max(0, zeroCutoff);
    }

    public double filter(double rawSpeed, double dtSeconds) {
        if (rawSpeed < zeroCutoff) {
            rawSpeed = 0.0;
        }

        if (!initialized || dtSeconds <= 0 || dtSeconds > MAX_DT_SECONDS) {
            smoothSpeed = rawSpeed;
            initialized = true;
        } else {
            double alpha = 1.0 - Math.exp(-dtSeconds / tau);
            smoothSpeed += (rawSpeed - smoothSpeed) * alpha;
        }

        if (rawSpeed == 0.0 && smoothSpeed < zeroCutoff) {
            smoothSpeed = 0.0;
        }

        return smoothSpeed;
    }

    public double update(double rawSpeed, long timestampNs) {
        double dtSeconds = 0.0;
        if (lastTimestampNs > 0 && timestampNs > lastTimestampNs) {
            dtSeconds = (timestampNs - lastTimestampNs) / 1e9;
        }
        lastTimestampNs = timestampNs;
        return filter(rawSpeed, dtSeconds);
    }

    public double getSmoothSpeed() {
        return smoothSpeed;
    }

    public void reset() {
        smoothSpeed = 0.0;
        lastTimestampNs = 0;
        initialized = false;
    }

    public void setTau(double tau) {
        this.tau = tau > 0 ? tau : DEFAULT_TAU;
    }

    public double getTau() {
        return tau;
    }

    public void setZeroCutoff(double zeroCutoff) {
        this.zeroCutoff = Math.max(0, zeroCutoff);
    }

    public double getZeroCutoff() {
        return zeroCutoff;
    }
}
