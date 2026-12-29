package com.speedgauge.app;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.Gravity;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import com.speedgauge.app.model.SpeedUnit;
import com.speedgauge.app.model.TripData;
import com.speedgauge.app.service.TripTrackingService;
import com.speedgauge.app.tracker.TripTracker;
import com.speedgauge.app.ui.GaugeView;
import com.speedgauge.app.util.OverspeedManager;
import com.speedgauge.app.util.SpeedFormatter;
import com.speedgauge.app.util.UnitConverter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class MainActivity extends AppCompatActivity implements TripTracker.OnTripUpdateListener, OverspeedManager.OnOverspeedListener {

    private static final String PREF_MPH = "pref_mph";
    private static final String PREF_HUD = "pref_hud";
    private static final String PREF_BG_TRACKING = "pref_bg_tracking";
    private static final String PREF_SPEED_LIMIT = "pref_speed_limit";
    private static final String PREF_GAUGE_SCALE = "pref_gauge_scale";

    private final Handler handler = new Handler(Looper.getMainLooper());

    private GaugeView gaugeView;
    private TextView statusView;
    private TextView detailView;
    private TextView distanceView;
    private TextView maxView;
    private TextView avgView;
    private TextView timeView;

    private TextView unitButton;
    private TextView pauseButton;
    private TextView hudButton;
    private TextView limitButton;
    private TextView scaleButton;
    private TextView bgButton;

    private boolean isMph = false;
    private boolean isHud = false;
    private boolean isBgTracking = true;
    private int speedLimitIndex = 0; // 0=Off, 1=30, 2=50, 3=80, 4=100, 5=120 (or mph equivalents)
    private int gaugeScaleIndex = 0; // 0=Default(220/140), 1=Bicycle(50/30), 2=HighSpeed(320/200), 3=Auto

    @Nullable
    private TripTrackingService trackingService;
    private boolean isBound = false;
    private boolean isVisible = false;

    private ActivityResultLauncher<String[]> permissionLauncher;

    private final ServiceConnection serviceConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            TripTrackingService.LocalBinder binder = (TripTrackingService.LocalBinder) service;
            trackingService = binder.getService();
            isBound = true;
            trackingService.setUiListener(MainActivity.this);
            trackingService.getOverspeedManager().setListener(MainActivity.this);
            trackingService.setSpeedUnit(isMph ? SpeedUnit.MPH : SpeedUnit.KMH);
            applyConfigToService();
            if (isBgTracking) {
                trackingService.startForegroundTracking();
            } else {
                trackingService.startLocationTracking();
            }
            render(trackingService.getTripTracker().getTripData());
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            trackingService = null;
            isBound = false;
        }
    };

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            if (isBound && trackingService != null) {
                render(trackingService.getTripTracker().getTripData());
            }
            if (isVisible) {
                handler.postDelayed(this, 500);
            }
        }
    };

    private int dp(float n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(ContextCompat.getColor(this, R.color.background));
        getWindow().setNavigationBarColor(ContextCompat.getColor(this, R.color.background));

        loadPreferences();
        setupPermissionLauncher();
        createUi();

        checkAndRequestPermissions();
    }

    private void loadPreferences() {
        SharedPreferences prefs = getPreferences(Context.MODE_PRIVATE);
        isMph = prefs.getBoolean(PREF_MPH, false);
        isHud = prefs.getBoolean(PREF_HUD, false);
        isBgTracking = prefs.getBoolean(PREF_BG_TRACKING, true);
        speedLimitIndex = prefs.getInt(PREF_SPEED_LIMIT, 0);
        gaugeScaleIndex = prefs.getInt(PREF_GAUGE_SCALE, 0);
    }

    private void setupPermissionLauncher() {
        permissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestMultiplePermissions(),
                this::handlePermissionResults
        );
    }

    private void checkAndRequestPermissions() {
        List<String> neededPermissions = new ArrayList<>();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            neededPermissions.add(Manifest.permission.ACCESS_FINE_LOCATION);
            neededPermissions.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                neededPermissions.add(Manifest.permission.POST_NOTIFICATIONS);
            }
        }

        if (!neededPermissions.isEmpty()) {
            permissionLauncher.launch(neededPermissions.toArray(new String[0]));
        } else {
            startTrackingService();
        }
    }

    private void handlePermissionResults(Map<String, Boolean> result) {
        Boolean fineLocation = result.get(Manifest.permission.ACCESS_FINE_LOCATION);
        if (fineLocation != null && fineLocation) {
            statusView.setText(R.string.status_acquiring);
            statusView.setTextColor(ContextCompat.getColor(this, R.color.accent));
            detailView.setText(R.string.status_acquiring_detail);
            startTrackingService();
        } else {
            statusView.setText(R.string.status_permission_denied);
            statusView.setTextColor(ContextCompat.getColor(this, R.color.warning));
            detailView.setText(R.string.status_permission_denied_detail);
        }
    }

    private void startTrackingService() {
        Intent serviceIntent = new Intent(this, TripTrackingService.class);
        if (isBgTracking) {
            ContextCompat.startForegroundService(this, serviceIntent);
        }
        bindService(serviceIntent, serviceConnection, Context.BIND_AUTO_CREATE);
    }

    private TextView label(@NonNull String text, float sizeSp, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(sizeSp);
        v.setTextColor(color);
        if (bold) {
            v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }
        return v;
    }

    private GradientDrawable shape(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private void createUi() {
        int bg = ContextCompat.getColor(this, R.color.background);
        int text = ContextCompat.getColor(this, R.color.text_primary);
        int muted = ContextCompat.getColor(this, R.color.text_muted);
        int acc = ContextCompat.getColor(this, R.color.accent);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(bg);

        LinearLayout root = vertical();
        root.setPadding(dp(18), dp(14), dp(18), dp(18));
        scroll.addView(root);
        setContentView(scroll);

        if (Build.VERSION.SDK_INT >= 35) {
            scroll.setOnApplyWindowInsetsListener((v, insets) -> {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return insets;
            });
            scroll.requestApplyInsets();
        }

        TextView title = label(getString(R.string.app_name), 26, text, true);
        root.addView(title);

        statusView = label(getString(R.string.status_waiting_gps), 15, acc, true);
        statusView.setPadding(0, dp(5), 0, 0);
        root.addView(statusView);

        detailView = label(getString(R.string.status_permission_required), 13, muted, false);
        root.addView(detailView);

        gaugeView = new GaugeView(this);
        gaugeView.setHudMode(isHud);
        root.addView(gaugeView, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(260)));

        // Metric Rows
        LinearLayout row1 = new LinearLayout(this);
        root.addView(row1);
        distanceView = metric(row1, getString(R.string.metric_distance));
        maxView = metric(row1, getString(R.string.metric_maximum));

        LinearLayout row2 = new LinearLayout(this);
        root.addView(row2);
        avgView = metric(row2, getString(R.string.metric_average));
        timeView = metric(row2, getString(R.string.metric_trip_time));

        // Controls Row 1 (Units, Pause/Resume, Reset, HUD)
        LinearLayout controls1 = new LinearLayout(this);
        controls1.setPadding(0, dp(12), 0, 0);
        root.addView(controls1);

        unitButton = button(controls1, isMph ? "mph" : "km/h", this::toggleUnits);
        pauseButton = button(controls1, getString(R.string.btn_pause), this::togglePauseResume);
        button(controls1, getString(R.string.btn_reset), this::resetTrip);
        hudButton = button(controls1, isHud ? "HUD: On" : "HUD", this::toggleHud);

        // Controls Row 2 (Limit, Scale, BG Tracking)
        LinearLayout controls2 = new LinearLayout(this);
        controls2.setPadding(0, dp(6), 0, 0);
        root.addView(controls2);

        limitButton = button(controls2, getLimitButtonText(), this::cycleSpeedLimit);
        scaleButton = button(controls2, getScaleButtonText(), this::cycleGaugeScale);
        bgButton = button(controls2, getString(R.string.btn_bg_tracking, isBgTracking ? getString(R.string.option_on) : getString(R.string.option_off)), this::toggleBgTracking);

        TextView note = label(getString(R.string.tracking_note), 13, muted, false);
        note.setPadding(0, dp(15), 0, 0);
        root.addView(note);

        updateGaugeScale();
    }

    private TextView metric(LinearLayout row, String name) {
        int panel = ContextCompat.getColor(this, R.color.panel);
        int text = ContextCompat.getColor(this, R.color.text_primary);
        int muted = ContextCompat.getColor(this, R.color.text_muted);

        LinearLayout box = vertical();
        box.setPadding(dp(14), dp(10), dp(10), dp(10));
        box.setBackground(shape(panel, 15));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        p.setMargins(dp(3), dp(4), dp(3), dp(4));
        row.addView(box, p);

        box.addView(label(name, 13, muted, false));
        TextView value = label("—", 22, text, true);
        box.addView(value);
        return value;
    }

    private TextView button(LinearLayout row, String name, Runnable action) {
        int panel = ContextCompat.getColor(this, R.color.panel);
        int text = ContextCompat.getColor(this, R.color.text_primary);

        TextView v = label(name, 14, text, true);
        v.setGravity(Gravity.CENTER);
        v.setBackground(shape(panel, 14));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(44), 1);
        p.setMargins(dp(2), 0, dp(2), 0);
        row.addView(v, p);
        v.setOnClickListener(w -> action.run());
        return v;
    }

    private void toggleUnits() {
        isMph = !isMph;
        getPreferences(Context.MODE_PRIVATE).edit().putBoolean(PREF_MPH, isMph).apply();
        if (trackingService != null) {
            trackingService.setSpeedUnit(isMph ? SpeedUnit.MPH : SpeedUnit.KMH);
        }
        unitButton.setText(isMph ? "mph" : "km/h");
        updateSpeedLimit();
        updateGaugeScale();
        if (trackingService != null) {
            render(trackingService.getTripTracker().getTripData());
        }
    }

    private void togglePauseResume() {
        if (trackingService != null) {
            trackingService.getTripTracker().togglePauseResume();
            render(trackingService.getTripTracker().getTripData());
        }
    }

    private void resetTrip() {
        if (trackingService != null) {
            trackingService.getTripTracker().reset();
            render(trackingService.getTripTracker().getTripData());
        }
    }

    private void toggleHud() {
        isHud = !isHud;
        getPreferences(Context.MODE_PRIVATE).edit().putBoolean(PREF_HUD, isHud).apply();
        gaugeView.setHudMode(isHud);
        hudButton.setText(isHud ? "HUD: On" : "HUD");
    }

    private void toggleBgTracking() {
        isBgTracking = !isBgTracking;
        getPreferences(Context.MODE_PRIVATE).edit().putBoolean(PREF_BG_TRACKING, isBgTracking).apply();
        bgButton.setText(getString(R.string.btn_bg_tracking, isBgTracking ? getString(R.string.option_on) : getString(R.string.option_off)));
        if (!isBgTracking && trackingService != null) {
            trackingService.stopForegroundTracking();
        } else if (isBgTracking && trackingService != null) {
            trackingService.startForegroundTracking();
        }
    }

    private void cycleSpeedLimit() {
        speedLimitIndex = (speedLimitIndex + 1) % 6;
        getPreferences(Context.MODE_PRIVATE).edit().putInt(PREF_SPEED_LIMIT, speedLimitIndex).apply();
        updateSpeedLimit();
        limitButton.setText(getLimitButtonText());
    }

    private void updateSpeedLimit() {
        double limitMps = 0.0;
        if (speedLimitIndex > 0) {
            if (isMph) {
                // Presets in mph: 20, 30, 50, 65, 75
                int[] mphLimits = {0, 20, 30, 50, 65, 75};
                limitMps = UnitConverter.mphToMps(mphLimits[speedLimitIndex]);
            } else {
                // Presets in km/h: 30, 50, 80, 100, 120
                int[] kmhLimits = {0, 30, 50, 80, 100, 120};
                limitMps = UnitConverter.kmhToMps(kmhLimits[speedLimitIndex]);
            }
        }
        if (trackingService != null) {
            trackingService.getOverspeedManager().setLimitSpeedMps(limitMps);
        }
        double limitInUnit = UnitConverter.convertSpeed(limitMps, isMph ? SpeedUnit.MPH : SpeedUnit.KMH);
        gaugeView.setLimitSpeed((float) limitInUnit);
    }

    private String getLimitButtonText() {
        if (speedLimitIndex == 0) {
            return getString(R.string.btn_limit, getString(R.string.option_off));
        }
        if (isMph) {
            int[] mphLimits = {0, 20, 30, 50, 65, 75};
            return getString(R.string.btn_limit, mphLimits[speedLimitIndex] + "m");
        } else {
            int[] kmhLimits = {0, 30, 50, 80, 100, 120};
            return getString(R.string.btn_limit, kmhLimits[speedLimitIndex] + "k");
        }
    }

    private void cycleGaugeScale() {
        gaugeScaleIndex = (gaugeScaleIndex + 1) % 4;
        getPreferences(Context.MODE_PRIVATE).edit().putInt(PREF_GAUGE_SCALE, gaugeScaleIndex).apply();
        updateGaugeScale();
        scaleButton.setText(getScaleButtonText());
    }

    private void updateGaugeScale() {
        switch (gaugeScaleIndex) {
            case 1: // Bicycle: 50 km/h or 30 mph
                gaugeView.setAutoScale(false);
                gaugeView.setMaxSpeed(isMph ? 30f : 50f);
                break;
            case 2: // High speed: 320 km/h or 200 mph
                gaugeView.setAutoScale(false);
                gaugeView.setMaxSpeed(isMph ? 200f : 320f);
                break;
            case 3: // Auto scale
                gaugeView.setAutoScale(true);
                break;
            case 0: // Default Car: 220 km/h or 140 mph
            default:
                gaugeView.setAutoScale(false);
                gaugeView.setMaxSpeed(isMph ? 140f : 220f);
                break;
        }
    }

    private String getScaleButtonText() {
        switch (gaugeScaleIndex) {
            case 1:
                return getString(R.string.btn_gauge_max, isMph ? "30" : "50");
            case 2:
                return getString(R.string.btn_gauge_max, isMph ? "200" : "320");
            case 3:
                return getString(R.string.btn_gauge_max, getString(R.string.option_auto));
            case 0:
            default:
                return getString(R.string.btn_gauge_max, isMph ? "140" : "220");
        }
    }

    private void applyConfigToService() {
        if (trackingService == null) {
            return;
        }
        trackingService.setSpeedUnit(isMph ? SpeedUnit.MPH : SpeedUnit.KMH);
        updateSpeedLimit();
    }

    @Override
    protected void onResume() {
        super.onResume();
        isVisible = true;
        if (trackingService != null) {
            trackingService.startLocationTracking();
            if (isBgTracking) {
                trackingService.startForegroundTracking();
            }
            trackingService.getTripTracker().startClock();
            render(trackingService.getTripTracker().getTripData());
        }
        handler.post(tickRunnable);
    }

    @Override
    protected void onPause() {
        isVisible = false;
        handler.removeCallbacks(tickRunnable);
        if (!isBgTracking && trackingService != null) {
            trackingService.getTripTracker().stopClock();
            trackingService.stopLocationTracking();
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (isBound) {
            if (trackingService != null) {
                trackingService.setUiListener(null);
            }
            unbindService(serviceConnection);
            isBound = false;
        }
        if (!isBgTracking) {
            stopService(new Intent(this, TripTrackingService.class));
        }
        super.onDestroy();
    }

    @Override
    public void onTripUpdated(@NonNull TripData tripData) {
        runOnUiThread(() -> render(tripData));
    }

    @Override
    public void onOverspeedChanged(boolean isOverspeeding, double currentSpeedMps, double limitSpeedMps) {
        runOnUiThread(() -> {
            if (isOverspeeding) {
                statusView.setText(R.string.status_overspeed_warning);
                statusView.setTextColor(ContextCompat.getColor(this, R.color.alert));
            } else if (trackingService != null && trackingService.getTripTracker().isGpsFresh()) {
                statusView.setText(R.string.status_connected);
                statusView.setTextColor(ContextCompat.getColor(this, R.color.accent));
            }
        });
    }

    private void render(@NonNull TripData tripData) {
        if (gaugeView == null) {
            return;
        }

        SpeedUnit unit = isMph ? SpeedUnit.MPH : SpeedUnit.KMH;
        boolean fresh = tripData.isGpsConnected();

        if (tripData.isOverspeeding()) {
            statusView.setText(R.string.status_overspeed_warning);
            statusView.setTextColor(ContextCompat.getColor(this, R.color.alert));
        } else if (fresh) {
            statusView.setText(getString(R.string.status_connected) + " (" + tripData.getProviderTag() + ")");
            statusView.setTextColor(ContextCompat.getColor(this, R.color.accent));
        } else {
            statusView.setText(R.string.status_signal_lost);
            statusView.setTextColor(ContextCompat.getColor(this, R.color.warning));
            detailView.setText(R.string.status_signal_lost_detail);
        }

        if (fresh) {
            String accText = SpeedFormatter.formatPositionAccuracy(tripData.getLocationAccuracyMeters());
            if (tripData.getSpeedAccuracyMps() > 0) {
                accText += SpeedFormatter.formatSpeedAccuracy(tripData.getSpeedAccuracyMps(), unit);
            }
            detailView.setText(accText);
        }

        double displaySpeed = UnitConverter.convertSpeed(tripData.getSmoothSpeedMps(), unit);
        if (!fresh && tripData.getSmoothSpeedMps() <= 0.0) {
            displaySpeed = 0.0;
        }
        boolean hasValidSpeed = fresh || tripData.getSmoothSpeedMps() > 0.0;
        gaugeView.updateData((float) displaySpeed, hasValidSpeed, unit.getSpeedSymbol(), tripData.isOverspeeding());

        distanceView.setText(SpeedFormatter.formatDistance(tripData.getDistanceMeters(), unit, 2));
        distanceView.setContentDescription(getString(R.string.acc_distance_description, distanceView.getText()));

        maxView.setText(SpeedFormatter.formatSpeed(tripData.getMaxSpeedMps(), unit, 1));
        maxView.setContentDescription(getString(R.string.acc_max_description, maxView.getText()));

        avgView.setText(SpeedFormatter.formatSpeed(tripData.getAverageSpeedMps(), unit, 1));
        avgView.setContentDescription(getString(R.string.acc_avg_description, avgView.getText()));

        timeView.setText(SpeedFormatter.formatTripTime(tripData.getElapsedMillis()));
        timeView.setContentDescription(getString(R.string.acc_time_description, timeView.getText()));

        pauseButton.setText(tripData.isRunning() ? getString(R.string.btn_pause) : getString(R.string.btn_resume));
    }
}
