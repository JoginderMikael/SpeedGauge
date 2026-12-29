# Speed Accuracy & GPS Loss Optimization Guide (Uphill, Downhill, and Tunnels)

## Overview
This document outlines technical solutions and code patterns to improve speed accuracy when navigating steep inclines/declines (uphill/downhill) and handling GNSS signal loss (inside tunnels or urban canyons) for the **SpeedGauge** Android application.

---

## 1. Uphill & Downhill Speed Accuracy (3D Terrain Dynamics)

### The Problem
Standard 2D GPS horizontal velocity (`Location.getSpeed()`) and distance calculations (`Location.distanceTo()`) assume horizontal travel on a flat ellipsoid. On steep inclines (6%–15%+ grade), 2D speed underestimates true 3D vehicle velocity.

### The Solution: 3D Vectoring & Barometer Fusion
1. **3D Pythagorean Vectoring**:
   $$\text{True Distance } (d_{3D}) = \sqrt{(d_{2D})^2 + (\Delta h)^2}$$
   $$\text{True Speed } (v_{3D}) = \sqrt{(v_{2D})^2 + (v_z)^2}$$
   where $v_z = \frac{\Delta h}{\Delta t}$ is the vertical velocity.

2. **Barometer (`Sensor.TYPE_PRESSURE`) Integration**:
   GPS vertical altitude accuracy is typically noisy ($\pm 10\text{--}30\text{ m}$). Modern Android device barometers provide sub-meter relative accuracy (down to 10 cm).
   - Barometric Altitude Equation:
     $$h = 44330 \cdot \left( 1 - \left( \frac{P}{P_0} \right)^{\frac{1}{5.255}} \right)$$

---

## 2. Tunnel Navigation & Dead Reckoning (GPS Signal Loss)

### The Problem
Inside tunnels or under heavy overpasses, GNSS Line-of-Sight is lost. `TripTracker` currently defaults `isGpsFresh()` to false after 5 seconds (`GPS_TIMEOUT_MS = 5000L`), causing displayed speed to abruptly drop to `0.0 km/h`.

### The Solution: IMU Dead Reckoning & Speed Extrapolation
1. **Inertial Measurement Unit (IMU) Dead Reckoning**:
   Integrate forward acceleration from `Sensor.TYPE_LINEAR_ACCELERATION` ($a_{\text{forward}}$) during GNSS outages:
   $$v(t) = v_{\text{last\_gps}} + \int_{t_0}^{t} a_{\text{forward}}(\tau) \, d\tau$$

2. **Inertial Speed Extrapolation & Friction Decay**:
   Instead of an immediate drop to 0, decay speed gracefully using rolling resistance friction ($\sim 0.1\text{--}0.2\text{ m/s}^2$) up to a maximum threshold (e.g. 15 seconds), maintaining continuous user feedback inside short to medium tunnels.

3. **Google Fused Location Provider Client (FLPC)**:
   Ensure `FusedLocationProviderClient` is used with high accuracy priority so Play Services internal WiFi/Cell/Motion sensors participate in position estimation.

---

## 3. Implementation Code Blueprints

### A. Sensor Helper (`SensorFusionManager.java`)
Path: `com.speedgauge.app.util.SensorFusionManager`

```java
package com.speedgauge.app.util;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

public class SensorFusionManager implements SensorEventListener {
    private final SensorManager sensorManager;
    private final Sensor pressureSensor;
    private final Sensor linearAccelSensor;

    private float currentPressureHpa = 0.0f;
    private double currentAltitudeMeters = 0.0;
    private float lastForwardAccelMps2 = 0.0f;
    private boolean hasBarometer = false;

    public SensorFusionManager(Context context) {
        sensorManager = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);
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
```

---

### B. `TripTracker.java` Updates

#### 1. 3D Distance & Altitude Velocity Calculation
Inside `onLocationReceived(Location loc, String providerName)`:

```java
if (previousLocation != null) {
    float stepDist2D = previousLocation.distanceTo(loc);
    double altDelta = 0.0;

    if (loc.hasAltitude() && previousLocation.hasAltitude()) {
        altDelta = loc.getAltitude() - previousLocation.getAltitude();
    }

    // 3D Distance Formula
    double stepDist3D = Math.sqrt(stepDist2D * stepDist2D + altDelta * altDelta);

    boolean isMoving = raw > 0.0 || smooth > 0.0;
    if (isMoving && stepDist3D > 0 && stepDist3D < MAX_SINGLE_STEP_DISTANCE_METERS) {
        totalDistanceMeters += stepDist3D;
    }
}

double rawSpeed = loc.getSpeed();
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && loc.hasVerticalAccuracy()) {
    double dt = (ns - lastFixNs) / 1e9;
    if (dt > 0 && previousLocation != null && loc.hasAltitude() && previousLocation.hasAltitude()) {
        double vz = (loc.getAltitude() - previousLocation.getAltitude()) / dt;
        rawSpeed = Math.sqrt(rawSpeed * rawSpeed + vz * vz);
    }
}
```

#### 2. Tunnel Extrapolation Logic
Inside `getTripData()`:

```java
@NonNull
public TripData getTripData() {
    boolean fresh = isGpsFresh();
    double speed;
    
    if (fresh) {
        speed = currentSmoothSpeedMps;
    } else {
        // Tunnel Extrapolation: Graceful rolling decay up to 15s instead of instant drop to 0
        long elapsedSinceLastFix = timeProvider.elapsedRealtime() - lastReceivedTimestamp;
        if (elapsedSinceLastFix < 15000L && currentSmoothSpeedMps > 0) {
            double dtSec = (elapsedSinceLastFix - GPS_TIMEOUT_MS) / 1000.0;
            // Apply rolling friction decay (~0.2 m/s²)
            speed = Math.max(0.0, currentSmoothSpeedMps - (0.2 * dtSec));
        } else {
            speed = 0.0;
        }
    }
    
    return new TripData(...);
}
```

---

## 4. Feature Summary Checklist

- [ ] Add `SensorFusionManager` to listen for Barometer (`TYPE_PRESSURE`) and Accelerometer (`TYPE_LINEAR_ACCELERATION`).
- [ ] Wire 3D distance ($d_{3D} = \sqrt{d_{2D}^2 + \Delta h^2}$) into `TripTracker`.
- [ ] Add vertical velocity ($v_z$) calculation for 3D speed magnitude during steep hill climbs/descents.
- [ ] Implement short-term dead-reckoning extrapolation during tunnel GPS signal dropouts.
