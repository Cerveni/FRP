# Android Recovery Toolkit

Rootless Kotlin Android app for device overview, USB/OTG attachment diagnostics, connectivity status, Bluetooth status, and official FRP recovery links.

## Build

1. Install Android Studio (Ladybug or newer) and Android SDK Platform 35.
2. Open this folder in Android Studio.
3. Allow Gradle sync to download Android Gradle Plugin 8.7.3 and Kotlin plugin 2.0.21.
4. Connect an Android phone, enable Developer options and USB debugging if you want to test ADB-related device workflows.
5. Select **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

The debug APK is normally written to `app/build/outputs/apk/debug/app-debug.apk`.

## Scope and platform limits

- This app does not bypass or remove Factory Reset Protection (FRP). It links to Google's account recovery and Android help resources, and Samsung support.
- An ordinary unprivileged Android app cannot take control of system ADB, inspect arbitrary Wi-Fi credentials, or silently scan all nearby wireless devices. Android permissions and user consent apply.
- USB device access beyond enumeration requires a user-granted USB permission for each attached device and a protocol-specific implementation.
- Built for API 26+ and target API 35. OEM behavior and permission availability vary by Android version.
