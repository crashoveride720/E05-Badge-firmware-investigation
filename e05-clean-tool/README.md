# E05 Diagnostic — clean native Android utility

This is a standalone Android application. It does not reuse the ZRun APK's DEX code or bundle its advertising, analytics, navigation, social, SMS, or contact features.

## Functions
1. Scan for nearby BLE devices and select the E05.
2. Connect over BLE and enumerate every advertised GATT service and characteristic.
3. Display characteristic properties and read all characteristics marked readable.
4. Subscribe to characteristics that expose notifications or indications.
5. Export collected device information as JSON.
6. Export raw bytes observed on the known E05 proprietary service as a binary capture.

The known proprietary service UUID is `C2E6FD00-E966-1000-8000-BEF9C223DF6A`.

## Firmware-backup qualification
The documented evidence does not yet identify a firmware-read command or prove that the badge exposes a complete firmware image over GATT. The binary export is therefore named **firmware capture**, not a verified firmware backup. It saves only bytes actually delivered by readable characteristics or notifications; it does not invent or transmit an unknown firmware command.

## Build
The GitHub Actions workflow `.github/workflows/build-e05-clean-tool.yml` builds and signs the APK.
