# Speed Gauge - Project Review & Recommended Improvements

## Overview

Speed Gauge is a native Android GPS speedometer written in Java. The project has already implemented much of the original improvement plan, including coordinate-based distance tracking, fused-location support with fallback, foreground/background trip tracking, a separated trip tracker and tracking service, configurable gauge scales, HUD mirroring, overspeed warnings, modern permission handling, unit tests, and CI.

This document now distinguishes implemented work from the improvements that remain worthwhile.

---

## 1. GPS Tracking & Accuracy

### Implemented

- **Distance is calculated between GPS fixes**: `TripTracker` uses `previousLocation.distanceTo(loc)` rather than integrating elapsed time with speed alone.
- **Outlier protection**: A step is ignored unless movement is indicated and the measured step is under `MAX_SINGLE_STEP_DISTANCE_METERS` (500 m).
- **Fused-location support**: `LocationTrackerFactory` uses Google Fused Location when Play Services is available, with `LocationManager` fallback through `AndroidLocationTracker`.
- **Speed smoothing**: Location updates are filtered by `ExponentialSmoothingFilter` and rejected when they are stale or have excessive speed accuracy.
- **GPS quality information**: Position and speed accuracy are tracked and exposed in the UI.

### Remaining improvements

- Improve the distance filter by considering location accuracy, fix age, movement direction, and minimum/maximum realistic step speeds rather than only `raw > 0` and a 500 m maximum.
- Reset or isolate coordinate history after a GPS signal gap or significant provider switch so stale fixes do not affect the next trip segment.
- Add test coverage for long pauses, duplicate fixes, GPS drift, teleport/outlier fixes, provider transitions, and distance restoration.
- Consider implementing Kalman filtering or a configurable location quality threshold for noisy locations.
- Keep an explicit provider fallback test path for de-Googled devices and verify behavior with `LocationManager` on low-end devices.

---

## 2. Background Trip Tracking

### Implemented

- Optional foreground trip tracking is available through `TripTrackingService`.
- The service creates a persistent low-priority notification containing speed, distance, and elapsed trip time.
- The notification opens `MainActivity` and the Android foreground service declares the location service type.
- Pausing the app via `onPause` no longer necessarily stops the trip clock because background tracking is configurable.
- The location client and trip tracker continue to run in the service while the UI is not visible.

### Remaining improvements

- The `onDestroy()` behavior may stop the foreground service even when background tracking is intended. Verify lifecycle behavior when the activity is removed, recreated, or cleared by the system and make service ownership explicit.
- Persist and restore active trip state when Android process recreation or service restart occurs.
- Add Android 13+ notification permission handling beyond the initial launcher request, including a clear disabled-state explanation.
- Add foreground-service recovery and error reporting for restrictions imposed by OEM battery managers.
- Add instrumentation tests for start, bind, unbind, background, pause, resume, reset, and service restart scenarios.

---

## 3. Architecture & Code Structure

### Implemented

- `GaugeView` has been moved into `com.speedgauge.app.ui`.
- `TripTracker` now separates trip calculations and state from the activity.
- `TripTrackingService` separates location tracking and foreground notification work from UI rendering.
- `LocationTracker`, `FusedLocationTracker`, and `AndroidLocationTracker` separate provider implementations.
- Unit conversion, speed formatting, smoothing, and overspeed behavior are implemented in dedicated utility/model classes.

### Remaining improvements

- Continue decoupling `MainActivity`, which still owns UI construction, preferences, permission launch, service binding, gauge configuration, and trip rendering.
- Introduce a `ViewModel` or a small controller/trip repository to hold UI state and survive activity recreation while keeping Android lifecycle behavior in the activity.
- Replace direct service access in UI code with a defined observer/binder interface to reduce coupling.
- Separate preference keys and configuration constants into a dedicated settings/configuration class.
- Keep Java; Kotlin migration is not required and is not a recommended prerequisite for these improvements.
- Add repository or manager abstractions only where they provide real testability or reuse.

---

## 4. UI & UX Enhancements

### Implemented

- **HUD mode**: The gauge supports horizontal mirror rendering for windshield reflection.
- **Configurable gauge scales**: Bicycle (50 km/h / 30 mph), car (220 km/h / 140 mph), high-speed (320 km/h / 200 mph), and auto-scale modes are available.
- **Speed-limit warning**: Preset limits can be enabled for km/h or mph; overspeed changes the gauge and status color and triggers periodic haptic pulses.
- **Unit and preference support**: km/h/mph, HUD, background tracking, gauge scale, and limit selections are persisted.
- **Partial accessibility support**: The gauge and trip metric views use content descriptions and localized text resources.
- **Resources**: Strings, colors, and many dimensions already exist in `res/values`.

### Remaining improvements

- Finish resource migration: some UI text, labels, units, and layout sizes remain hardcoded in `MainActivity.java` and `GaugeView.java`.
- Add localized strings for HUD button text and unit suffixes instead of constructing labels with `"mph"`, `"km/h"`, or abbreviated limits.
- Ensure full TalkBack coverage, including meaningful announcements for limit changes, unit changes, pause/reset actions, and overspeed state changes.
- Add a minimum-speed/overspeed debounce and an accessibility announcement when threshold state changes.
- Make haptic behavior configurable or removable for accessibility and battery-sensitive users.
- Improve small-screen and landscape layouts. The app currently uses an `unspecified` orientation and a programmatic scroll layout.
- Consider a custom fixed limit entry or automatic limit lookup, while keeping preset limits as the offline-friendly default.
- Improve HUD ergonomics: allow brightness control, clock-free full-screen presentation, and a clear exit or setup path.
- Increase touch targets and add semantic button descriptions to all controls.

---

## 5. Permissions & Platform Compatibility

### Implemented

- Location and notification permissions use `registerForActivityResult` with `ActivityResultContracts.RequestMultiplePermissions()`.
- The app targets Android 12+ APIs and declares fine/coarse location, notifications, location foreground service, and vibration permissions.
- The project already uses compile SDK 36 and supports API 26+.

### Remaining improvements

- Handle partial permission grants explicitly. Notification denial should not prevent location tracking, and background-location support should be clearly described before another permission request if it is ever added.
- Add rationale UI for first or repeated location permission denial rather than only changing status text.
- Check device location provider availability and settings separately from runtime permissions.
- Add a direct action to Android app settings for permanent denial.
- Review foreground service and notification behavior on Android 14+ and older supported API levels.

---

## 6. Testing & CI/CD

### Implemented

- Unit tests cover unit conversion, formatting, smoothing, overspeed behavior, and basic trip tracker behavior.
- `.github/workflows/ci.yml` runs unit tests, Android lint, and a debug APK build on pushes and pull requests.
- The workflow uploads the resulting debug APK as an artifact.
- JUnit and Mockito dependencies are configured.

### Remaining improvements

- Increase `TripTracker` coverage around coordinate-based distance, stale fixes, accuracy rejection, reset/pause state, and GPS loss.
- Move Android-independent calculation logic into pure Java helpers where possible to make tests fast and reliable.
- Add Espresso or Robolectric coverage for permission flows, preference restoration, and activity/service lifecycle behavior.
- Cache Gradle dependencies and add test/lint reports or annotations to CI while keeping the build fast.
- Upload lint and test reports as artifacts and fail on newly introduced lint issues once the report is stabilized.
- Add release/build signing configuration as CI secrets if automated release artifacts are desired.
- Add versioned release notes and an explicit minimum supported Android/device matrix.

---

## Recommended Priority

1. Strengthen distance calculation and GPS-fix filtering with direct unit tests.
2. Harden foreground-service and process-recovery lifecycle behavior.
3. Finish permission rationale/settings handling and accessibility coverage.
4. Continue moving UI/state orchestration out of `MainActivity`.
5. Expand CI with lifecycle and UI tests, while preserving the existing Java implementation.
