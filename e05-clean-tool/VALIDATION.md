# Validation plan

## Automated build checks
- Compile the standalone Android app with JDK 17 and Android SDK 35.
- Verify APK signature and ZIP/native-library alignment.
- Inspect declared permissions and fail if advertising identifiers, SMS, contacts, call logs, phone state, or overlay permissions appear.
- Inspect the compiled DEX for known AdMob, Umeng, ByteDance OpenAds, and advertising endpoint signatures.

## Latest automated build

- Workflow: [GitHub Actions run 46696446203 (run 87)](https://github.com/crashoveride720/E05-Badge-firmware-investigation/actions/runs/46696446203)
- Commit: `0bcdbcce00cf3e43e4c0589b1df09d587a6f8cb8`
- Result: successful APK build and clean permission-surface checks.
- APK package: `org.e05.diagnostic`, version `1.1.0`.
- APK size: 1,725,313 bytes.
- APK SHA-256: `ef4e82d9772102a59ab6afb5ea075c1c899a77a770482657ad8ab8ccedd24096`.
- The APK is a debuggable build. Hardware tests are still required.
- This build contains OTA check/download and capture, but firmware flashing is intentionally disabled.

## Device checks required
1. Install on Android 17.
2. Grant Bluetooth Scan and Connect when prompted.
3. Scan while the E05 badge is awake and select its BLE advertisement.
4. Connect and verify GATT service enumeration, including the known proprietary service UUID.
5. Read all readable characteristics and compare standard Device Information values with the badge's reported manufacturer/model/firmware information.
6. Confirm notification/indication capture and JSON export.
7. Export raw proprietary-service bytes and verify file size and SHA-256.

## Media and OTA hardware validation

1. Install the latest APK on the Android phone and grant Bluetooth Scan/Connect permissions.
2. Connect to the E05 and query video-dial capabilities. Confirm the reported width and height against the actual badge.
3. Send the Qix bind request. Compare the raw 0x61 response with ZRun's parsed identity. For protocol values >=29, verify serial bytes 15–16 (little-endian), firmware ASCII bytes 4–13, UI-version ASCII bytes 29–32, and function-config-2 bytes 25–32. Record bit 37, but do not infer the firmware transport from it until the original ZRun path is confirmed.
4. Upload a small still photo. Verify the resulting BAG/f_*.jpg file and display on the E05.
5. Upload a short animated GIF. Verify 368 × 368 MJPEG AVI conversion, the 27-byte Qix header (payload size little-endian at bytes 13–16), transfer acknowledgements, resulting BAG media file and playback. The DEX-derived Qix transfer responses are C5 = 9 bytes (result 1, window and offset little-endian), C3 = 5 bytes (result 0, acknowledged offset little-endian), and C1 = 1 byte (result 0 means complete).
6. Run the OTA check. Verify the resolved serial mapping, POST body, response code, returned firmware URL and target version against ZRun 2.9.9.
7. Download the firmware package. Verify the URL, HTTP status, content type, byte count and SHA-256; export the package for inspection.
8. **Do not flash firmware from this build.** The update button is intentionally disabled. The Qix C0–C5 protocol is the media/video-dial transfer path. The original E05 updater uses Qix `OTAManager` over JieLi `BluetoothOTAManager`; the clean adapter matches its recovered configuration but uses `RCSPController` instead of Qix `BluetoothHelper`. That transport bridge and downloaded package compatibility still require direct E05 validation.
9. Once a separately validated firmware transport is implemented, perform a controlled update with stable power, record acknowledgements and errors, allow the E05 to reboot, and re-read identity to verify the firmware version changed.

CI compilation does not validate any of these hardware steps. The bind-response field offsets and firmware transport selection are provisional until checked against the physical E05.

## Firmware-backup acceptance criteria
A raw GATT capture is not a firmware backup. A complete firmware backup is accepted only after the E05 firmware-transfer protocol is identified, a full image is received without gaps, and image size, file structure, and SHA-256 are recorded. The current app deliberately does not send an unknown command or claim that a partial capture is firmware.

## Android USB Host validation (E05 hardware required)

1. Connect the E05 to an Android phone using a compatible USB-OTG adapter. Keep the E05 display awake.
2. Open E05 Diagnostic and select **Inspect E05 USB storage**.
3. Grant the Android USB permission prompt.
4. Confirm the app identifies a Mass Storage interface and reads capacity without disconnecting.
5. Confirm the file inventory matches the E05's known user-uploaded display assets, including filenames and sizes.
6. Export the ZIP and verify every exported file's SHA-256 against the in-app manifest.
7. Confirm USB detach clears the in-memory inventory and that a sleeping/disconnected badge produces a clear error rather than a partial export.
8. Inspect source/compiled code to confirm only SCSI TEST UNIT READY, READ CAPACITY(10), and READ(10) are issued; no write or format command exists.

USB functionality cannot be considered device-validated from CI compilation alone. Test on the actual E05 and Android phone before relying on it for acquisition.
