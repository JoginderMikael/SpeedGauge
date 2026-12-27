package com.speedgauge.app.location;

import android.content.Context;
import androidx.annotation.NonNull;
import com.google.android.gms.common.ConnectionResult;
import com.google.android.gms.common.GoogleApiAvailability;

public final class LocationTrackerFactory {

    private LocationTrackerFactory() {
        // Prevent instantiation
    }

    @NonNull
    public static LocationTracker createLocationTracker(@NonNull Context context) {
        if (isGooglePlayServicesAvailable(context)) {
            try {
                return new FusedLocationTracker(context);
            } catch (Throwable ignored) {
                // Fallback to LocationManager if Fused fails
            }
        }
        return new AndroidLocationTracker(context);
    }

    public static boolean isGooglePlayServicesAvailable(@NonNull Context context) {
        try {
            GoogleApiAvailability apiAvailability = GoogleApiAvailability.getInstance();
            int resultCode = apiAvailability.isGooglePlayServicesAvailable(context);
            return resultCode == ConnectionResult.SUCCESS;
        } catch (Throwable t) {
            return false;
        }
    }
}
