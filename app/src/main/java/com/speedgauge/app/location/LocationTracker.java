package com.speedgauge.app.location;

import android.location.Location;
import androidx.annotation.NonNull;

public interface LocationTracker {

    interface Callback {
        void onLocationReceived(@NonNull Location location, @NonNull String providerTag);
        void onProviderStatusChanged(boolean enabled, @NonNull String statusMessage);
        void onError(@NonNull String errorMessage);
    }

    void startTracking(@NonNull Callback callback);

    void stopTracking();

    boolean isTracking();

    @NonNull
    String getProviderName();
}
