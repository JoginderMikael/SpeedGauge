# Speed Gauge - Project Review & Recommended Improvements

## Overview
Speed Gauge is a native Android GPS speedometer with zero external dependencies, written in Java. It features a custom Canvas-based gauge, exponential speed smoothing, and trip metrics tracking.

---

## 1. GPS Tracking & Accuracy
- **Distance Calculation via Coordinates (`Location.distanceTo`)**:
  - *Current behavior*: Distance is computed by integrating speed over time (`meters += (previousSpeed + raw) * 0.5 * dt`).
  - *Improvement*: Speed integration accumulates error when GPS fixes drop or jitter. Calculate distance using `Location.distanceTo(previousLocation)` between filtered, high-accuracy GPS fixes for a more accurate odometer.
- **Location Provider Strategy**:
  - *Improvement*: Support Google Play Services `FusedLocationProviderClient` when available for faster fix acquisition and improved battery efficiency, while keeping `LocationManager.GPS_PROVIDER` as a fallback for de-Googled devices.

---

## 2. Background Trip Tracking
- **Foreground Service for Background Tracking**:
  - *Current behavior*: Trip tracking stops whenever the app is minimized or the screen is turned off (`onPause`).
  - *Improvement*: Introduce an optional Foreground Service with a persistent notification (showing current speed/distance) so users can track trips while using navigation apps or with the screen off.

---

## 3. Architecture & Code Structure
- **Decouple Monolithic `MainActivity`**:
  - Separate UI rendering, GPS tracking/smoothing calculations, and state management into distinct classes or a `ViewModel`.
  - Move the custom `Gauge` view into its own file (`GaugeView.java` or `GaugeView.kt`).
- **Migrate to Kotlin**:
  - Modernize codebase to Kotlin for null-safety, coroutines, and cleaner syntax.
- **Modern Permission API**:
  - Replace legacy `requestPermissions()` and `onRequestPermissionsResult()` with `registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions(), ...)`.
- **Resource Management**:
  - Move hardcoded strings, dimensions, and colors to `res/values/strings.xml`, `dimens.xml`, and `colors.xml` to support localization and theme customization.

---

## 4. UI & UX Enhancements
- **HUD Mode (Head-Up Display)**:
  - Add a mirror-flip display mode so the device can be placed on a car dashboard to project the speedometer onto the windshield at night.
- **Configurable / Dynamic Gauge Limits**:
  - Support configurable maximum gauge values (e.g., Bicycle: 50 km/h, Car: 220 km/h, High-Speed: 300+ km/h) or dynamic auto-scaling.
- **Overspeed Alert / Speed Limit Warning**:
  - Allow setting a target maximum speed with visual and haptic warnings when exceeded.
- **Accessibility**:
  - Add content descriptions and periodic accessibility announcements for screen reader (TalkBack) support.

---

## 5. Testing & CI/CD
- **Unit Testing**:
  - Add test coverage for speed conversion formulas, exponential smoothing filter calculations, time formatting, and distance aggregation.
- **Automated CI**:
  - Set up a GitHub Actions workflow to build the debug APK and run lint checks on commits and pull requests.
