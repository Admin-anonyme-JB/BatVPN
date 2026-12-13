# BatVPN

Android app prototype built with Kotlin and Jetpack Compose.

## Build with GitHub Actions

Every push to `main`, pull request to `main`, or manual workflow dispatch runs **Android APK**. When the workflow succeeds, download the `BatVPN-debug-apk` artifact from the Actions run.

## Local build

Requires JDK 17, Android SDK 35, and Gradle 8.9:

```bash
gradle assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## Important status

The current screen is a UI prototype. The connect button only changes the displayed demo state; it does not establish a VPN tunnel yet. A production connection requires a properly implemented Android `VpnService`, a supported WireGuard/OpenVPN engine, and valid server configurations.

**Do not commit VPN configuration files or private keys.** Keep them encrypted on-device or use a secure provisioning flow. This repository intentionally ignores `.conf` and `.ovpn` files.
