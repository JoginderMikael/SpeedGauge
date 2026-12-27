package com.speedgauge.app.util;

import android.content.Context;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class OverspeedManager {

    public interface OnOverspeedListener {
        void onOverspeedChanged(boolean isOverspeeding, double currentSpeedMps, double limitSpeedMps);
    }

    private double limitSpeedMps = 0.0; // 0 means disabled
    private boolean isOverspeeding = false;
    private long lastHapticTimestamp = 0;
    private static final long HAPTIC_INTERVAL_MS = 2500; // Vibrate pulse every 2.5s

    @Nullable
    private Vibrator vibrator;
    @Nullable
    private OnOverspeedListener listener;

    public OverspeedManager(@Nullable Context context) {
        if (context != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibratorManager vm = (VibratorManager) context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                if (vm != null) {
                    this.vibrator = vm.getDefaultVibrator();
                }
            } else {
                this.vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
            }
        }
    }

    public void setListener(@Nullable OnOverspeedListener listener) {
        this.listener = listener;
    }

    public void setLimitSpeedMps(double limitSpeedMps) {
        this.limitSpeedMps = Math.max(0, limitSpeedMps);
        if (this.limitSpeedMps <= 0 && isOverspeeding) {
            isOverspeeding = false;
            if (listener != null) {
                listener.onOverspeedChanged(false, 0, 0);
            }
        }
    }

    public double getLimitSpeedMps() {
        return limitSpeedMps;
    }

    public boolean isLimitEnabled() {
        return limitSpeedMps > 0;
    }

    public boolean isOverspeeding() {
        return isOverspeeding;
    }

    public boolean checkSpeed(double currentSpeedMps, boolean triggerHaptic) {
        if (limitSpeedMps <= 0) {
            if (isOverspeeding) {
                isOverspeeding = false;
                if (listener != null) {
                    listener.onOverspeedChanged(false, currentSpeedMps, limitSpeedMps);
                }
            }
            return false;
        }

        boolean over = currentSpeedMps > limitSpeedMps;
        if (over != isOverspeeding) {
            isOverspeeding = over;
            if (listener != null) {
                listener.onOverspeedChanged(isOverspeeding, currentSpeedMps, limitSpeedMps);
            }
        }

        if (isOverspeeding && triggerHaptic) {
            triggerHapticFeedback();
        }

        return isOverspeeding;
    }

    private void triggerHapticFeedback() {
        if (vibrator == null || !vibrator.hasVibrator()) {
            return;
        }

        long now = System.currentTimeMillis();
        if (now - lastHapticTimestamp >= HAPTIC_INTERVAL_MS) {
            lastHapticTimestamp = now;
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    long[] timings = new long[]{0, 150, 100, 150};
                    int[] amplitudes = new int[]{0, 200, 0, 200};
                    vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1));
                } else {
                    vibrator.vibrate(new long[]{0, 150, 100, 150}, -1);
                }
            } catch (Exception ignored) {
            }
        }
    }
}
