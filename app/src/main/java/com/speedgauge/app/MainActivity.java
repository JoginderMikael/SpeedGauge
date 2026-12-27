package com.speedgauge.app;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.location.*;
import android.os.Bundle;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import java.util.Locale;

public class MainActivity extends Activity implements LocationListener {
    static final int BG=0xff101820, PANEL=0xff192630, TEXT=0xfff1f6f7, MUTED=0xffa6bac4, ACC=0xff49e0bd, WARN=0xffffbd69;
    LocationManager lm;
    Handler handler=new Handler(Looper.getMainLooper());
    Gauge gauge;
    TextView status, detail, distanceView, maxView, avgView, timeView, unitButton, pauseButton;
    boolean mph, running=true, visible=false, listening=false;
    double meters=0, maxSpeed=0, smooth=0, previousSpeed=0;
    long elapsed=0, clockStart=0, lastFixNs=0, lastReceived=0;
    final Runnable tick=new Runnable() {
        public void run() {
            render();
            if(visible) handler.postDelayed(this,500);
        }
    };
    int dp(float n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        lm=(LocationManager)getSystemService(LOCATION_SERVICE);
        mph=getPreferences(0).getBoolean("mph",false);
        if(state!=null) {
            meters=state.getDouble("meters"); maxSpeed=state.getDouble("max");
            elapsed=state.getLong("elapsed"); running=state.getBoolean("running",true);
        }
        createUi();
    }
    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putDouble("meters",meters); b.putDouble("max",maxSpeed);
        b.putLong("elapsed",tripTime()); b.putBoolean("running",running);
    }
    TextView label(String s,int size,int color,boolean bold) {
        TextView v=new TextView(this); v.setText(s); v.setTextSize(size); v.setTextColor(color);
        if(bold) v.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        return v;
    }
    GradientDrawable shape(int color,int radius) {
        GradientDrawable g=new GradientDrawable(); g.setColor(color); g.setCornerRadius(dp(radius)); return g;
    }
    LinearLayout vertical() { LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    void createUi() {
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(BG);
        LinearLayout root=vertical(); root.setPadding(dp(18),dp(14),dp(18),dp(18));
        scroll.addView(root); setContentView(scroll);
        if (Build.VERSION.SDK_INT >= 35) {
            scroll.setOnApplyWindowInsetsListener((v,insets)->{
                android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(bars.left,bars.top,bars.right,bars.bottom);
                return insets;
            });
            scroll.requestApplyInsets();
        }
        TextView title=label("Speed Gauge",26,TEXT,true); root.addView(title);
        status=label("Waiting for GPS",15,ACC,true); status.setPadding(0,dp(5),0,0); root.addView(status);
        detail=label("Location permission required",13,MUTED,false); root.addView(detail);
        gauge=new Gauge(this); root.addView(gauge,new LinearLayout.LayoutParams(-1,dp(260)));
        LinearLayout row=new LinearLayout(this); root.addView(row);
        distanceView=metric(row,"Distance"); maxView=metric(row,"Maximum");
        LinearLayout row2=new LinearLayout(this); root.addView(row2);
        avgView=metric(row2,"Average"); timeView=metric(row2,"Trip time");
        LinearLayout controls=new LinearLayout(this); controls.setPadding(0,dp(12),0,0); root.addView(controls);
        unitButton=button(controls,"km/h",()->{
            mph=!mph; getPreferences(0).edit().putBoolean("mph",mph).apply(); render();
        });
        pauseButton=button(controls,"Pause",()->{
            if(running) { elapsed=tripTime(); clockStart=0; running=false; }
            else { running=true; if(visible) clockStart=SystemClock.elapsedRealtime(); }
            render();
        });
        button(controls,"Reset",()->{
            meters=0; maxSpeed=0; elapsed=0; lastFixNs=0;
            clockStart=running&&visible?SystemClock.elapsedRealtime():0; render();
        });
        TextView note=label("Trip tracking runs while this screen is open. GPS works best outdoors with a clear sky.",13,MUTED,false);
        note.setPadding(0,dp(15),0,0); root.addView(note);
        render();
    }
    TextView metric(LinearLayout row,String name) {
        LinearLayout box=vertical(); box.setPadding(dp(14),dp(10),dp(10),dp(10));
        box.setBackground(shape(PANEL,15));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1); p.setMargins(dp(3),dp(4),dp(3),dp(4)); row.addView(box,p);
        box.addView(label(name,13,MUTED,false));
        TextView value=label("—",22,TEXT,true); box.addView(value); return value;
    }
    TextView button(LinearLayout row,String name,Runnable action) {
        TextView v=label(name,16,TEXT,true); v.setGravity(Gravity.CENTER); v.setBackground(shape(PANEL,14));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(48),1); p.setMargins(dp(3),0,dp(3),0);
        row.addView(v,p); v.setOnClickListener(w->action.run()); return v;
    }
    long tripTime() { return elapsed+(running&&clockStart>0?SystemClock.elapsedRealtime()-clockStart:0); }
    @Override protected void onResume() {
        super.onResume(); visible=true;
        if(running) clockStart=SystemClock.elapsedRealtime();
        startGps(); handler.post(tick);
    }
    @Override protected void onPause() {
        elapsed=tripTime(); clockStart=0; visible=false;
        handler.removeCallbacks(tick);
        if(listening) { lm.removeUpdates(this); listening=false; }
        lastFixNs=0; lastReceived=0;
        super.onPause();
    }
    void startGps() {
        if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED) {
            status.setText("Precise location needed"); status.setTextColor(WARN);
            detail.setText("Allow precise location to measure speed.");
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},10);
            return;
        }
        if(!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            status.setText("GPS disabled"); detail.setText("Enable location in Android settings."); return;
        }
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,500,0,this);
            listening=true; status.setText("Acquiring GPS"); detail.setText("Move outdoors for a clear view of the sky.");
        } catch(SecurityException e) { status.setText("Location unavailable"); }
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(request,permissions,results);
        if(request==10 && visible) {
            if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED) startGps();
            else { status.setText("Precise location denied"); detail.setText("Enable precise location in app settings."); }
        }
    }
    @Override public void onLocationChanged(Location loc) {
        long now=SystemClock.elapsedRealtime();
        long age=now-loc.getElapsedRealtimeNanos()/1000000L;
        if(age>5000 || !loc.hasSpeed() || !Float.isFinite(loc.getSpeed())) return;
        if(Build.VERSION.SDK_INT>=26 && loc.hasSpeedAccuracy() && loc.getSpeedAccuracyMetersPerSecond()>3.0f) {
            status.setText("Weak speed signal"); status.setTextColor(WARN); lastReceived=0; lastFixNs=0; render(); return;
        }
        double raw=Math.max(0,loc.getSpeed());
        if(raw<0.6) raw=0;
        long ns=loc.getElapsedRealtimeNanos();
        double dt=lastFixNs==0?0:(ns-lastFixNs)/1e9;
        if(dt<=0 || dt>5) smooth=raw;
        else smooth+= (raw-smooth)*(1-Math.exp(-dt/0.7));
        if(raw==0 && smooth<0.6) smooth=0;
        if(running) {
            if(dt>0 && dt<=5) meters+=(previousSpeed+raw)*0.5*dt;
            maxSpeed=Math.max(maxSpeed,smooth);
        }
        previousSpeed=raw; lastFixNs=ns; lastReceived=now;
        status.setText("GPS connected"); status.setTextColor(ACC);
        String accuracy=loc.hasAccuracy()?String.format(Locale.getDefault(),"Position ±%.0f m",loc.getAccuracy()):"Position accuracy unavailable";
        if(Build.VERSION.SDK_INT>=26 && loc.hasSpeedAccuracy())
            accuracy+=String.format(Locale.getDefault(),"  ·  Speed ±%.1f km/h",loc.getSpeedAccuracyMetersPerSecond()*3.6);
        detail.setText(accuracy); render();
    }
    @Override public void onProviderDisabled(String provider) {
        lastReceived=0; lastFixNs=0; status.setText("GPS disabled"); status.setTextColor(WARN);
        detail.setText("Enable location in Android settings."); render();
    }
    @Override public void onProviderEnabled(String provider) {
        status.setText("Acquiring GPS"); status.setTextColor(WARN);
    }
    @Override public void onStatusChanged(String provider,int status,Bundle extras) {}
    double speedUnits(double mps) { return mps*(mph?2.236936292:3.6); }
    String format(double n,int digits) { return String.format(Locale.getDefault(),"%."+digits+"f",n); }
    void render() {
        if(gauge==null) return;
        boolean fresh=lastReceived>0 && SystemClock.elapsedRealtime()-lastReceived<5000;
        if(!fresh && lastReceived>0) {
            lastFixNs=0; status.setText("GPS signal lost"); status.setTextColor(WARN);
            detail.setText("Waiting for a fresh speed measurement.");
        }
        gauge.value=fresh?(float)speedUnits(smooth):0f; gauge.valid=fresh; gauge.unit=mph?"mph":"km/h"; gauge.invalidate();
        distanceView.setText(format(meters/(mph?1609.344:1000),2)+(mph?" mi":" km"));
        maxView.setText(format(speedUnits(maxSpeed),1)+(mph?" mph":" km/h"));
        long t=tripTime();
        avgView.setText(format(speedUnits(t>0?meters/(t/1000.0):0),1)+(mph?" mph":" km/h"));
        long sec=t/1000;
        timeView.setText(String.format(Locale.getDefault(),"%02d:%02d:%02d",sec/3600,(sec/60)%60,sec%60));
        unitButton.setText(mph?"mph":"km/h"); pauseButton.setText(running?"Pause":"Resume");
    }
    class Gauge extends View {
        Paint p=new Paint(1); float value=0; boolean valid=false; String unit="km/h";
        Gauge(Context c) { super(c); }
        void arc(Canvas c,float cx,float cy,float r,float start,float sweep,int color,float width) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(width); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(color);
            c.drawArc(cx-r,cy-r,cx+r,cy+r,start,sweep,false,p); p.setStyle(Paint.Style.FILL);
        }
        @Override protected void onDraw(Canvas c) {
            float w=getWidth(), h=getHeight(), cx=w/2, cy=h*0.52f;
            float r=Math.min(w*0.40f,h*0.40f);
            float max=unit.equals("mph")?140:220;
            float fraction=Math.min(1,value/max);
            arc(c,cx,cy,r,145,250,PANEL,dp(12));
            if(valid && fraction>0) arc(c,cx,cy,r,145,250*fraction,ACC,dp(12));
            for(int i=0;i<=10;i++) {
                double a=Math.toRadians(145+25*i);
                float x=(float)Math.cos(a), y=(float)Math.sin(a);
                p.setColor(MUTED); p.setStrokeWidth(dp(1.4f));
                c.drawLine(cx+x*(r-dp(13)),cy+y*(r-dp(13)),cx+x*(r-dp(19)),cy+y*(r-dp(19)),p);
            }
            p.setTextAlign(Paint.Align.CENTER); p.setColor(TEXT); p.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));
            p.setTextSize(Math.min(dp(72),r*0.70f));
            c.drawText(valid?format(value,0):"—",cx,cy+dp(12),p);
            p.setColor(ACC); p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL)); p.setTextSize(dp(19));
            c.drawText(unit,cx,cy+dp(38),p);
            p.setColor(MUTED); p.setTextSize(dp(12)); p.setTypeface(Typeface.DEFAULT);
            c.drawText("0",cx-r*0.84f,cy+r*0.68f,p);
            c.drawText(String.valueOf((int)max),cx+r*0.84f,cy+r*0.68f,p);
        }
    }
}

