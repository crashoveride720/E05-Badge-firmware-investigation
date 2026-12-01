# ZRun 2.9.9 APK advertising, tracking, and permission audit

## Scope and provenance

Audited the exact retained baseline APK:
- Package: `com.zijun.zrun`
- Version: `2.9.9`
- Version code: `2026112019`
- SHA-256: `294d88470b554d5351297777fbfde3112d160c93578d4e3ae3fed39d6f06ccf1`
- Archive: 7,331 entries; six DEX files; 110 native libraries.

## Confirmed advertising / analytics indicators

Static DEX and package metadata inspection found:
- Google Mobile Ads / AdMob SDK classes and endpoints, including Google Ads SDK classes, AdMob adapter components, DoubleClick and Google syndication endpoints.
- ByteDance OpenAds package reference: `com.bytedance.sdk.openadsdk.stub.activity`.
- Umeng analytics and crash-reporting code: `com.umeng.analytics`, `com.umeng.commonsdk`, Umeng crash/identifier components, and Umeng reporting endpoints.
- Android advertising identifier and Ad Services permissions:
  - `com.google.android.gms.permission.AD_ID`
  - `android.permission.ACCESS_ADSERVICES_AD_ID`
  - `android.permission.ACCESS_ADSERVICES_ATTRIBUTION`
  - `android.permission.ACCESS_ADSERVICES_TOPICS`

These findings establish bundled advertising/analytics code and requested advertising-related permissions. They do not by themselves prove every SDK was initialized in every app session.

## Permissions in the original package

The original package requests Bluetooth, location, contacts, SMS, call log, phone state, camera, microphone, media/storage, network, notification, overlay, battery-optimization, and other permissions. Particularly sensitive requests include:
- `READ_CONTACTS`
- `READ_SMS` and `RECEIVE_SMS`
- `READ_CALL_LOG`
- `ANSWER_PHONE_CALLS`
- `READ_PHONE_STATE` and `READ_PHONE_NUMBERS`
- `SYSTEM_ALERT_WINDOW`
- `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`
- `CAMERA`
- `RECORD_AUDIO`

Some permissions may support unrelated watch/app functions. They are not required for the standalone E05 diagnostic tool.

## Replacement policy

The clean diagnostic tool is built independently of ZRun's DEX files and SDKs. It does not bundle AdMob, ByteDance OpenAds, Umeng, Firebase Analytics, map/navigation SDKs, social sharing, SMS/contact access, call-log access, camera, microphone, or broad storage permissions.

Its manifest requests only BLE scan/connect permissions (and legacy Bluetooth/location permissions capped at Android 11). File export uses Android's Storage Access Framework, not broad storage access.

## Firmware export limitation

The tool can export raw bytes it receives from the E05 proprietary GATT service. The currently documented evidence does not establish an E05 firmware-read command or complete firmware transfer protocol. The exported `.bin` is therefore explicitly labelled a raw capture and is not represented as a verified full firmware backup.
