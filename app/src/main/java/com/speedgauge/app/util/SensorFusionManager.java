package com.speedgauge.app.util;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import androidx.annotation.Nullable;

public class SensorFusionManager implements SensorEventListener {
    private final SensorManager sensorManager;
    private final Sensor pressureSensor;
    private final Sensor linearAccelSensor;

    private float currentPressureHpa = 0.0f;
    private double currentAltitudeMeters = 0.0;
    private float lastForwardAccelMps2 = 0.0f;
    private boolean hasBarometer = false;

    public interface AltitudeProvider {
        double getAltitudeMeters();
    }

    public interface ForwardAccelerationProvider {
        float getForwardAccelerationMps2();
    }

    public SensorFusionManager(Context context) {
        this(context, null);
    }

    public SensorFusionManager(Context context, @Nullable SensorManager customSensorManager) {
        if (customSensorManager != null) {
            sensorManager = customSensorManager;
        } else if (context != null) {
            sensorManager = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);
        } else {
            sensorManager = null;
        }
        if (sensorManager != null) {
            pressureSensor = sensorManager.getDefaultSensor(Sensor.TYPE_PRESSURE);
            linearAccelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION);
            hasBarometer = (pressureSensor != null);
        } else {
            pressureSensor = null;
            linearAccelSensor = null;
        }
    }

    public void start() {
        if (sensorManager != null) {
            if (pressureSensor != null) {
                sensorManager.registerListener(this, pressureSensor, SensorManager.SENSOR_DELAY_NORMAL);
            }
            if (linearAccelSensor != null) {
                sensorManager.registerListener(this, linearAccelSensor, SensorManager.SENSOR_DELAY_GAME);
            }
        }
    }

    public void stop() {
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_PRESSURE) {
            currentPressureHpa = event.values[0];
            currentAltitudeMeters = SensorManager.getAltitude(SensorManager.PRESSURE_STANDARD_ATMOSPHERE, currentPressureHpa);
        } else if (event.sensor.getType() == Sensor.TYPE_LINEAR_ACCELERATION) {
            lastForwardAccelMps2 = (float) Math.sqrt(
                event.values[0] * event.values[0] +
                event.values[1] * event.values[1] +
                event.values[2] * event.values[2]
            );
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    public double getCurrentAltitudeMeters() {
        return currentAltitudeMeters;
    }

    public float getLastForwardAccelMps2() {
        return lastForwardAccelMps2;
    }

    public boolean hasBarometer() {
        return hasBarometer;
    }
}
