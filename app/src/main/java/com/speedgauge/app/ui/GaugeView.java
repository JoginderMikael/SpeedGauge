package com.speedgauge.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import com.speedgauge.app.R;
import java.util.Locale;

public class GaugeView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcRect = new RectF();

    private float value = 0f;
    private boolean valid = false;
    private boolean overspeeding = false;
    private boolean hudMode = false;
    private boolean autoScale = false;
    private float maxSpeed = 220f;
    private float limitSpeed = 0f;
    @NonNull
    private String unit = "km/h";

    private int colorTrack;
    private int colorAccent;
    private int colorAlert;
    private int colorText;
    private int colorMuted;

    private final Typeface lightTypeface = Typeface.create("sans-serif-light", Typeface.NORMAL);
    private final Typeface mediumTypeface = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    public GaugeView(@NonNull Context context) {
        super(context);
        init(context);
    }

    public GaugeView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public GaugeView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(@NonNull Context context) {
        colorTrack = ContextCompat.getColor(context, R.color.panel);
        colorAccent = ContextCompat.getColor(context, R.color.accent);
        colorAlert = ContextCompat.getColor(context, R.color.alert);
        colorText = ContextCompat.getColor(context, R.color.text_primary);
        colorMuted = ContextCompat.getColor(context, R.color.text_muted);
        updateContentDescription();
    }

    private int dp(float n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }

    public void updateData(float speedValue, boolean isValid, @NonNull String speedUnit, boolean isOverspeed) {
        this.value = Math.max(0, speedValue);
        this.valid = isValid;
        this.unit = speedUnit != null ? speedUnit : "km/h";
        this.overspeeding = isOverspeed;

        if (autoScale && valid) {
            float baseDefault = "mph".equalsIgnoreCase(unit) ? 140f : 220f;
            float target = baseDefault;
            if (value > 300) target = 400;
            else if (value > 220) target = 320;
            else if (value > 140 && "mph".equalsIgnoreCase(unit)) target = 200;
            else if (value > 50 && maxSpeed <= 50) target = baseDefault;
            this.maxSpeed = target;
        }

        updateContentDescription();
        invalidate();
    }

    public void setMaxSpeed(float maxSpeed) {
        this.maxSpeed = Math.max(10f, maxSpeed);
        invalidate();
    }

    public float getMaxSpeed() {
        return maxSpeed;
    }

    public void setAutoScale(boolean autoScale) {
        this.autoScale = autoScale;
        invalidate();
    }

    public boolean isAutoScale() {
        return autoScale;
    }

    public void setLimitSpeed(float limitSpeed) {
        this.limitSpeed = Math.max(0, limitSpeed);
        invalidate();
    }

    public void setHudMode(boolean hudMode) {
        this.hudMode = hudMode;
        invalidate();
    }

    public boolean isHudMode() {
        return hudMode;
    }

    private void updateContentDescription() {
        String speedStr = valid ? String.format(Locale.getDefault(), "%.0f", value) : "unknown";
        setContentDescription(getContext().getString(R.string.acc_gauge_description, speedStr, unit));
    }

    private void drawArc(Canvas c, float cx, float cy, float r, float start, float sweep, int color, float width) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(color);
        arcRect.set(cx - r, cy - r, cx + r, cy + r);
        c.drawArc(arcRect, start, sweep, false, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);

        float w = getWidth();
        float h = getHeight();
        float cx = w / 2f;
        float cy = h * 0.52f;
        float r = Math.min(w * 0.40f, h * 0.40f);

        canvas.save();
        if (hudMode) {
            // Mirror horizontally across center x for windshield reflection
            canvas.scale(-1f, 1f, cx, cy);
        }

        float effectiveMax = maxSpeed > 0 ? maxSpeed : ("mph".equalsIgnoreCase(unit) ? 140f : 220f);
        float fraction = Math.min(1.0f, value / effectiveMax);

        // Background track arc
        drawArc(canvas, cx, cy, r, 145f, 250f, colorTrack, dp(12));

        // Active speed arc
        if (valid && fraction > 0) {
            int activeColor = overspeeding ? colorAlert : colorAccent;
            drawArc(canvas, cx, cy, r, 145f, 250f * fraction, activeColor, dp(12));
        }

        // Limit marker on arc if limit is set
        if (limitSpeed > 0 && limitSpeed <= effectiveMax) {
            float limitFraction = limitSpeed / effectiveMax;
            double limitAngleRad = Math.toRadians(145 + 250 * limitFraction);
            float lx = (float) Math.cos(limitAngleRad);
            float ly = (float) Math.sin(limitAngleRad);
            paint.setColor(colorAlert);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(3));
            canvas.drawLine(cx + lx * (r - dp(10)), cy + ly * (r - dp(10)), cx + lx * (r + dp(10)), cy + ly * (r + dp(10)), paint);
            paint.setStyle(Paint.Style.FILL);
        }

        // Tick marks
        for (int i = 0; i <= 10; i++) {
            double a = Math.toRadians(145 + 25 * i);
            float x = (float) Math.cos(a);
            float y = (float) Math.sin(a);
            paint.setColor(colorMuted);
            paint.setStrokeWidth(dp(1.4f));
            paint.setStyle(Paint.Style.STROKE);
            canvas.drawLine(cx + x * (r - dp(13)), cy + y * (r - dp(13)), cx + x * (r - dp(19)), cy + y * (r - dp(19)), paint);
        }
        paint.setStyle(Paint.Style.FILL);

        // Center speed text
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setColor(overspeeding ? colorAlert : colorText);
        paint.setTypeface(lightTypeface);
        paint.setTextSize(Math.min(dp(72), r * 0.70f));
        String speedText = valid ? String.format(Locale.getDefault(), "%.0f", value) : "—";
        canvas.drawText(speedText, cx, cy + dp(12), paint);

        // Unit text
        paint.setColor(overspeeding ? colorAlert : colorAccent);
        paint.setTypeface(mediumTypeface);
        paint.setTextSize(dp(19));
        canvas.drawText(unit, cx, cy + dp(38), paint);

        // 0 and max labels
        paint.setColor(colorMuted);
        paint.setTextSize(dp(12));
        paint.setTypeface(Typeface.DEFAULT);
        canvas.drawText("0", cx - r * 0.84f, cy + r * 0.68f, paint);
        canvas.drawText(String.valueOf((int) effectiveMax), cx + r * 0.84f, cy + r * 0.68f, paint);

        canvas.restore();
    }
}
