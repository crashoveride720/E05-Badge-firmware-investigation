# E05 Utility privacy and security review

Updated: 2026-12-01

## Purpose and scope

E05 Utility is a standalone Android application for the user's E05 badge. It is not a repackaged ZRun application. It does not include ZRun's six DEX files, map/navigation stack, advertising SDKs, analytics SDKs, SMS/contact features, or social features.

The original ZRun 2.9.9 APK is retained only as reverse-engineering reference material. Its SHA-256 is:

`294d88470b554d5351297777fbfde3112d160c93578d4e3ae3fed39d6f06ccf1`

## Application components

- Android native Java application, package `org.e05.diagnostic`.
- Android platform APIs for BLE, USB Host, image/video selection and local file export.
- Pinned JieLi RCSP SDK and JieLi OTA SDK AARs fetched from the official Jieli-Tech repository at commit `6293873b641ffd8d461773873ecedef1a9d9038d`.
- Gson and AndroidX Collection/Annotation.
- No original ZRun DEX code is copied into the app.

The build records SHA-256 hashes for the fetched AAR files.

## Permission review

The intended manifest permission surface is:

- `INTERNET`: used only when the user explicitly invokes OTA configuration, firmware check, or firmware download.
- `BLUETOOTH_SCAN` and `BLUETOOTH_CONNECT`: BLE discovery and badge communication on Android 12+.
- `BLUETOOTH` and `BLUETOOTH_ADMIN` capped at API 30, plus coarse/fine location capped at API 30 for compatibility with older Android releases.

The app uses Android's Storage Access Framework for media selection and export. It does not need broad storage permissions.

It does not request SMS, contacts, call logs, phone state, camera, microphone, overlay, advertising ID, background location, or external-storage read/write permissions.

Manifest hardening:
- `allowBackup=false`
- `usesCleartextTraffic=false`
- Only the launcher activity is exported.
- USB Host is optional.

## Network behavior

The source contains these fixed OTA endpoints:

- `https://share-1304639232.cos.ap-shanghai.myqcloud.com/appconfig/qxOtaConfig.json` — OTA model configuration.
- `https://www.zgntec.com/hy-cloud/app//upgrade` — firmware update check.

The OTA configuration fetch occurs only as part of the user-triggered firmware-check action. Firmware packages are downloaded only after the user requests a download and the OTA response supplies a URL. Firmware download URLs must use HTTPS and must not embed URL credentials.

No analytics, advertising, attribution, telemetry upload, or diagnostic-log upload endpoint is implemented. The app does not upload selected pictures, GIFs, videos, or exported logs to the app developer.

## Local diagnostic logging

- Recording is disabled by default.
- The user must explicitly start capture.
- Captures are kept in app memory and are exported only through the Android document picker when the user requests it.
- Events include app-owned BLE/RCSP activity, Qix transfer state, OTA HTTP request/response metadata, and SDK log callbacks.
- Authorization/cookie/token-like HTTP headers are redacted by the recorder.
- BLE payloads and badge identifiers may still appear in exported captures. Treat these files as private.

This is an app-level recorder, not a passive sniffer of other apps or raw Bluetooth radio traffic.

## Media features

- One or multiple still images: normalized to 368 × 368 JPEG and uploaded sequentially through JieLi RCSP.
- Animated GIF: converted to 368 × 368 MJPEG AVI at 12 fps and transferred through the Qix A2D video-dial state machine.
- Video file: Android-readable video is sampled at 12 fps and converted to the same MJPEG AVI video-dial format. Audio is omitted.
- GIF/video conversion is limited to 30 seconds and 1.45 MB.
- Physical E05 testing is still required to confirm that the badge accepts and displays each upload correctly.

## Firmware update status

- E05 identity/bind response parsing is implemented from the retained ZRun DEX trace, but its byte offsets still require comparison with a live E05 response.
- OTA configuration resolution, firmware-check request, HTTPS download, package hashing, and manual export are implemented.
- Firmware flashing remains disabled. The original Qix OTA manager transport has not yet been proven equivalent to the clean app's JieLi RCSP transport on the physical E05. Do not enable flashing until device-specific transport and package compatibility are validated.

## CI checks

The build workflow:
- Builds the standalone app.
- Verifies APK signing and alignment.
- Dumps package permissions.
- Scans every DEX file for known AdMob, Umeng, ByteDance OpenAds, DoubleClick, AppsFlyer, Adjust, Firebase Analytics, Facebook App Events, and OAID signatures.
- Fails if unrelated sensitive permissions or debuggable mode are present.
- Records APK and SDK hashes.

The CI build uses the Android debug signing identity with debuggable mode disabled. This is suitable for a private test installation, but a persistent personal release-signing key should be established before distributing repeat updates. The private signing key must not be committed to the repository.

## Remaining verification

Static review and CI checks cannot prove that an APK is malware-free or guarantee a Play Protect verdict. Before treating the app as production-trusted:

1. Complete the CI build and inspect its full logs/artifacts.
2. Independently scan the resulting APK.
3. Inspect its certificate and permission list on the phone.
4. Monitor its network activity during normal use and OTA check.
5. Test single/multiple photo, GIF, and video transfers on the physical E05.
6. Keep firmware flashing disabled until the update path is independently validated.
