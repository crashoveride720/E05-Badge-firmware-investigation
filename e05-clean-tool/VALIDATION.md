# Validation plan

## Automated build checks
- Compile the standalone Android app with JDK 17 and Android SDK 35.
- Verify APK signature and ZIP/native-library alignment.
- Inspect declared permissions and fail if advertising identifiers, SMS, contacts, call logs, phone state, or overlay permissions appear.
- Inspect the compiled DEX for known AdMob, Umeng, ByteDance OpenAds, and advertising endpoint signatures.

## Device checks required
1. Install on Android 17.
2. Grant Bluetooth Scan and Connect when prompted.
3. Scan while the E05 badge is awake and select its BLE advertisement.
4. Connect and verify GATT service enumeration, including the known proprietary service UUID.
5. Read all readable characteristics and compare standard Device Information values with the badge's reported manufacturer/model/firmware information.
6. Confirm notification/indication capture and JSON export.
7. Export raw proprietary-service bytes and verify file size and SHA-256.

## Firmware-backup acceptance criteria
A raw GATT capture is not a firmware backup. A complete firmware backup is accepted only after the E05 firmware-transfer protocol is identified, a full image is received without gaps, and image size, file structure, and SHA-256 are recorded. The current app deliberately does not send an unknown command or claim that a partial capture is firmware.
