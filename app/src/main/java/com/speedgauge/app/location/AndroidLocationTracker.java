package com.speedgauge.app.location;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

public class AndroidLocationTracker implements LocationTracker, LocationListener {

    private static final String PROVIDER_TAG = "GPS";
    private final Context context;
    private final LocationManager locationManager;
    private boolean tracking = false;
    @Nullable
    private Callback callback;

    public AndroidLocationTracker(@NonNull Context context) {
        this.context = context.getApplicationContext();
        this.locationManager = (LocationManager) this.context.getSystemService(Context.LOCATION_SERVICE);
    }

    @Override
    public void startTracking(@NonNull Callback callback) {
        this.callback = callback;
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            callback.onError("Location permission not granted");
            return;
        }

        if (locationManager == null) {
            callback.onError("Location manager unavailable");
            return;
        }

        if (!locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            callback.onProviderStatusChanged(false, "GPS provider disabled");
            return;
        }

        try {
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 500, 0, this);
            tracking = true;
            callback.onProviderStatusChanged(true, "Acquiring GPS");
        } catch (SecurityException e) {
            tracking = false;
            callback.onError("SecurityException: " + e.getMessage());
        } catch (Exception e) {
            tracking = false;
            callback.onError("Failed to start GPS: " + e.getMessage());
        }
    }

    @Override
    public void stopTracking() {
        tracking = false;
        if (locationManager != null) {
            try {
                locationManager.removeUpdates(this);
            } catch (Exception ignored) {
            }
        }
        callback = null;
    }

    @Override
    public boolean isTracking() {
        return tracking;
    }

    @NonNull
    @Override
    public String getProviderName() {
        return PROVIDER_TAG;
    }

    @Override
    public void onLocationChanged(@NonNull Location location) {
        if (callback != null && location != null) {
            callback.onLocationReceived(location, PROVIDER_TAG);
        }
    }

    @Override
    public void onProviderDisabled(@NonNull String provider) {
        if (LocationManager.GPS_PROVIDER.equals(provider) && callback != null) {
            callback.onProviderStatusChanged(false, "GPS disabled in settings");
        }
    }

    @Override
    public void onProviderEnabled(@NonNull String provider) {
        if (LocationManager.GPS_PROVIDER.equals(provider) && callback != null) {
            callback.onProviderStatusChanged(true, "Acquiring GPS");
        }
    }

    @Override
    public void onStatusChanged(String provider, int status, Bundle extras) {
        // Deprecated in API 29
    }
}
