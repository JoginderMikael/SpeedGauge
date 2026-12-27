package com.speedgauge.app.location;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Looper;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

public class FusedLocationTracker implements LocationTracker {

    private static final String PROVIDER_TAG = "Fused";
    private final Context context;
    private final FusedLocationProviderClient fusedLocationClient;
    private boolean tracking = false;
    @Nullable
    private Callback trackerCallback;
    @Nullable
    private LocationCallback locationCallback;

    public FusedLocationTracker(@NonNull Context context) {
        this.context = context.getApplicationContext();
        this.fusedLocationClient = LocationServices.getFusedLocationProviderClient(this.context);
    }

    @Override
    public void startTracking(@NonNull Callback callback) {
        this.trackerCallback = callback;
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            callback.onError("Location permission not granted");
            return;
        }

        try {
            LocationRequest request = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 500)
                    .setMinUpdateIntervalMillis(250)
                    .setMinUpdateDistanceMeters(0)
                    .build();

            this.locationCallback = new LocationCallback() {
                @Override
                public void onLocationResult(@NonNull LocationResult locationResult) {
                    if (trackerCallback == null || locationResult == null) {
                        return;
                    }
                    Location lastLocation = locationResult.getLastLocation();
                    if (lastLocation != null) {
                        trackerCallback.onLocationReceived(lastLocation, PROVIDER_TAG);
                    }
                }
            };

            fusedLocationClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper());
            tracking = true;
            callback.onProviderStatusChanged(true, "Acquiring Fused GPS");
        } catch (SecurityException e) {
            tracking = false;
            callback.onError("SecurityException in Fused Location: " + e.getMessage());
        } catch (Exception e) {
            tracking = false;
            callback.onError("Failed to start Fused Location: " + e.getMessage());
        }
    }

    @Override
    public void stopTracking() {
        tracking = false;
        if (locationCallback != null) {
            try {
                fusedLocationClient.removeLocationUpdates(locationCallback);
            } catch (Exception ignored) {
            }
            locationCallback = null;
        }
        trackerCallback = null;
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
}
