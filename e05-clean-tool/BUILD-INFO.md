# E05 Utility build

This build packages the existing standalone E05 Utility Android application (version 1.3.0).

Included:
- E05 BLE discovery and connection
- JieLi RCSP connection
- Still-image upload
- GIF/video-dial conversion and transfer
- E05 bind/identity request and OTA metadata check/download
- Optional traffic capture and device/USB inspection exports

Excluded:
- ZRun application code and vendor advertising/analytics SDKs
- SMS, contacts, call logs, camera, microphone and phone-notification features
- Firmware flashing (intentionally disabled pending physical protocol validation)

The APK is a test build. Media-transfer and OTA workflows require validation against the physical E05. Firmware flashing is not implemented as an enabled operation.
