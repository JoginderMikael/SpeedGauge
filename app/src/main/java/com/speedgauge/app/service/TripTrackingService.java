package com.speedgauge.app.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.os.Binder;
import android.os.Build;
import android.os.IBinder;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import com.speedgauge.app.MainActivity;
import com.speedgauge.app.R;
import com.speedgauge.app.location.LocationTracker;
import com.speedgauge.app.location.LocationTrackerFactory;
import com.speedgauge.app.model.SpeedUnit;
import com.speedgauge.app.model.TripData;
import com.speedgauge.app.tracker.TripTracker;
import com.speedgauge.app.util.OverspeedManager;
import com.speedgauge.app.util.SensorFusionManager;
import com.speedgauge.app.util.SpeedFormatter;

public class TripTrackingService extends Service implements LocationTracker.Callback, TripTracker.OnTripUpdateListener {

    public static final String CHANNEL_ID = "speedgauge_trip_tracking";
    public static final int NOTIFICATION_ID = 1001;

    public static final String ACTION_START = "com.speedgauge.app.action.START_TRACKING";
    public static final String ACTION_STOP = "com.speedgauge.app.action.STOP_TRACKING";

    private final IBinder binder = new LocalBinder();
    private TripTracker tripTracker;
    private LocationTracker locationTracker;
    private SensorFusionManager sensorFusionManager;
    private OverspeedManager overspeedManager;
    private SpeedUnit speedUnit = SpeedUnit.KMH;
    private NotificationManager notificationManager;
    private boolean isForeground = false;

    @Nullable
    private TripTracker.OnTripUpdateListener uiListener;

    public class LocalBinder extends Binder {
        @NonNull
        public TripTrackingService getService() {
            return TripTrackingService.this;
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        notificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        createNotificationChannel();

        overspeedManager = new OverspeedManager(this);
        tripTracker = new TripTracker(overspeedManager);
        tripTracker.setListener(this);

        sensorFusionManager = new SensorFusionManager(this);
        tripTracker.setAltitudeProvider(() -> sensorFusionManager.hasBarometer() ? sensorFusionManager.getCurrentAltitudeMeters() : Double.NaN);
        tripTracker.setForwardAccelerationProvider(() -> sensorFusionManager.getLastForwardAccelMps2());
        locationTracker = LocationTrackerFactory.createLocationTracker(this);
        startLocationTracking();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String action = intent.getAction();
            if (ACTION_STOP.equals(action)) {
                stopForegroundTracking();
                stopSelf();
                return START_NOT_STICKY;
            }
        }

        startForegroundTracking();
        return START_STICKY;
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    public void setUiListener(@Nullable TripTracker.OnTripUpdateListener listener) {
        this.uiListener = listener;
        if (uiListener != null && tripTracker != null) {
            uiListener.onTripUpdated(tripTracker.getTripData());
        }
    }

    public void setSpeedUnit(@NonNull SpeedUnit unit) {
        this.speedUnit = unit != null ? unit : SpeedUnit.KMH;
        updateNotification(tripTracker.getTripData());
    }

    @NonNull
    public SpeedUnit getSpeedUnit() {
        return speedUnit;
    }

    @NonNull
    public TripTracker getTripTracker() {
        return tripTracker;
    }

    @NonNull
    public OverspeedManager getOverspeedManager() {
        return overspeedManager;
    }

    public void startLocationTracking() {
        if (sensorFusionManager != null) {
            sensorFusionManager.start();
        }
        if (locationTracker != null && !locationTracker.isTracking()) {
            locationTracker.startTracking(this);
        }
    }

    public void stopLocationTracking() {
        if (sensorFusionManager != null) {
            sensorFusionManager.stop();
        }
        if (locationTracker != null && locationTracker.isTracking()) {
            locationTracker.stopTracking();
        }
    }

    public void startForegroundTracking() {
        startLocationTracking();

        if (!isForeground) {
            Notification notification = buildNotification(tripTracker.getTripData());
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
                } else {
                    startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
                }
            } else {
                startForeground(NOTIFICATION_ID, notification);
            }
            isForeground = true;
        }
    }

    public void stopForegroundTracking() {
        if (isForeground) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE);
            } else {
                stopForeground(true);
            }
            isForeground = false;
        }
    }

    @Override
    public void onLocationReceived(@NonNull Location location, @NonNull String providerTag) {
        if (tripTracker != null) {
            tripTracker.onLocationReceived(location, providerTag);
        }
    }

    @Override
    public void onProviderStatusChanged(boolean enabled, @NonNull String statusMessage) {
        if (!enabled && tripTracker != null) {
            tripTracker.onGpsSignalLost();
        }
    }

    @Override
    public void onError(@NonNull String errorMessage) {
        if (tripTracker != null) {
            tripTracker.onGpsSignalLost();
        }
    }

    @Override
    public void onTripUpdated(@NonNull TripData tripData) {
        if (uiListener != null) {
            uiListener.onTripUpdated(tripData);
        }
        if (isForeground) {
            updateNotification(tripData);
        }
    }

    private void updateNotification(@NonNull TripData tripData) {
        if (notificationManager != null && isForeground) {
            notificationManager.notify(NOTIFICATION_ID, buildNotification(tripData));
        }
    }

    @NonNull
    private Notification buildNotification(@NonNull TripData tripData) {
        Intent notificationIntent = new Intent(this, MainActivity.class);
        notificationIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this,
                0,
                notificationIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0)
        );

        String speedStr = SpeedFormatter.formatSpeed(tripData.getSmoothSpeedMps(), speedUnit, 1);
        String distStr = SpeedFormatter.formatDistance(tripData.getDistanceMeters(), speedUnit, 2);
        String timeStr = SpeedFormatter.formatTripTime(tripData.getElapsedMillis());

        String contentText = getString(R.string.notification_text, speedStr, distStr) + " | " + timeStr;

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle(getString(R.string.notification_title))
                .setContentText(contentText)
                .setSmallIcon(R.drawable.gauge_icon)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.notification_channel_name),
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription(getString(R.string.notification_channel_desc));
            channel.setShowBadge(false);
            if (notificationManager != null) {
                notificationManager.createNotificationChannel(channel);
            }
        }
    }

    @Override
    public void onDestroy() {
        stopForegroundTracking();
        stopLocationTracking();
        super.onDestroy();
    }
}
