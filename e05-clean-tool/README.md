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

## Traffic capture

The recorder captures this app's own BLE GATT writes and their status callbacks, incoming notifications, connection/discovery events, and OTA HTTP request/response details. The event limit is sized to retain a full 20-byte-fragmented media transfer. Firmware downloads are recorded by URL, status, headers, size and SHA-256; the binary file itself is saved separately and can be exported.

The recorder does not passively sniff a separate ZRun process or raw Bluetooth link-layer packets. Treat exported logs and firmware packages as private because they may contain device identifiers and application payloads.

## Media upload and firmware update

The clean app now contains these workflows:

- **Still photos:** normalizes a selected image to 368 × 368 JPEG and sends it through the JieLi RCSP `FileOpImpl.createBigFile` path. This remains hardware-unverified against E05 because the clean app's pinned JieLi SDK V4.2.0 differs from the older SDK embedded in ZRun.
- **Animated GIFs:** decodes GIF frames, converts them to 368 × 368 MJPEG AVI at 12 fps, builds the Qix video-dial file header, and transfers it with the recovered Qix A2D UpdateManager sequence. Conversion is limited to 30 seconds and 1.45 MB.
- **OTA discovery:** sends the ZRun-compatible Qix bind request, reads the bind response, resolves the OTA model through `qxOtaConfig.json`, and POSTs the original OTA check fields to the ZRun update endpoint.
- **Firmware download:** downloads the returned firmware URL, records HTTP metadata, file size and SHA-256, and permits exporting the package.
- **Firmware update:** exposes a confirmation-gated Qix A2D or JieLi OTA path, selected using the E05 function-byte bit used by ZRun. The JieLi OTA SDK is fetched from the official JieLi V4.2.0 repository. Qix packages are checked for the `BC AF` header before transfer.

The firmware-update and media-transfer code compiles, but none of these transfers has yet been validated on the physical E05. In particular, the bind-response field offsets/function-byte interpretation, resolved OTA model, server response, firmware package format, and both flashing paths must be confirmed against the badge before relying on an update. Do not disconnect or power off the badge during a firmware update.

## Traffic capture

The recorder captures this app's own BLE GATT writes and their status callbacks, incoming notifications, connection/discovery events, and OTA HTTP request/response details. The event limit is sized to retain a full 20-byte-fragmented media transfer. Firmware downloads are recorded by URL, status, headers, size and SHA-256; the binary file itself is saved separately and can be exported.

The recorder does not passively sniff a separate ZRun process or raw Bluetooth link-layer packets. Treat exported logs and firmware packages as private because they may contain device identifiers and application payloads.

## Build
The GitHub Actions workflow `.github/workflows/build-e05-clean-tool.yml` builds and signs the APK.

## Direct Android USB storage inspection

The app also supports Android USB Host mode. Connect the E05 to the Android phone using a USB-OTG adapter, keep the badge display awake, grant the Android USB permission prompt, and select **Inspect E05 USB storage**.

The USB reader locates a USB Mass Storage Bulk-Only Transport interface, reads the media using SCSI TEST UNIT READY, READ CAPACITY(10), and READ(10), then parses FAT12/FAT16/FAT32 directories. It lists files with sizes and SHA-256 hashes and can export a ZIP containing the files and a manifest.

This is a **read-only file-level export**. The reader contains no SCSI WRITE command, filesystem mutation, delete, format, or firmware-flashing operation. It is not a raw disk image and does not imply that firmware is stored on the volume. The previously observed E05 volume contained user-uploaded display media.

USB Host access depends on the phone, OTG adapter, E05 staying awake, and Android granting access to the mass-storage interface. USB hardware behavior must be validated on the actual E05 and phone.
