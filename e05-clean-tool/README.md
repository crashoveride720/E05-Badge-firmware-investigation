# E05 Utility — privacy-focused native Android badge app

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

See the [privacy and security audit](../../docs/security-audit-e05-utility.md) for the permission, network, logging, and validation record.

## Privacy and security model

- This is a standalone app; it does not load or embed ZRun DEX code.
- No advertising, analytics, attribution, or device-fingerprinting SDKs are included.
- No SMS, contacts, call-log, camera, microphone, or broad shared-storage permission is requested.
- Bluetooth permissions are used for badge discovery and communication. Legacy location permissions are capped at Android 11 for older Android releases; Android 12+ uses Bluetooth Scan/Connect with `neverForLocation`.
- INTERNET is required for the user-triggered OTA configuration/check/download workflow. Diagnostic logs and selected media are not uploaded to an analytics service.
- Network transport is HTTPS-only (`usesCleartextTraffic=false`). OTA configuration and update checks contact the vendor's ZRun update/configuration hosts.
- Traffic capture is off by default. The user must start it explicitly. Captures stay in app memory until manually exported through Android's document picker.
- USB inspection is read-only. No USB write, erase, or format path is implemented.
- Android backup is disabled.

No APK can be guaranteed malware-free or guaranteed never to trigger Play Protect. CI checks permissions, APK signature, debuggable state, and known ad/analytics SDK fingerprints. Those checks reduce risk but do not replace runtime testing or an independent malware scan.

## Traffic capture

The opt-in recorder captures this app's own BLE GATT writes and their status callbacks, incoming notifications, connection/discovery events, JieLi SDK logs, Qix media-transfer events, and OTA HTTP request/response details. The event limit is sized to retain a full 20-byte-fragmented media transfer. Firmware downloads are recorded by URL, status, headers, size and SHA-256; the binary file itself is saved separately and can be exported.

The recorder does not passively sniff a separate ZRun process or raw Bluetooth link-layer packets. Exported logs may contain badge identifiers and command payloads; keep them private.

## Media upload and OTA workflows

The clean app contains these workflows:

- **Still photos:** supports selecting one or multiple images. Each image is normalized to 368 × 368 JPEG and sent sequentially through the JieLi RCSP `FileOpImpl.createBigFile` path to avoid overlapping transfers. This needs a physical E05 upload test; the clean app uses a newer pinned JieLi SDK than the older SDK embedded in ZRun.
- **Animated GIFs:** converts selected GIF frames to 368 × 368 MJPEG AVI at 12 fps, builds the Qix video-dial package, and transfers it using the Qix A2D UpdateManager protocol. Conversion is limited to 30 seconds and 1.45 MB.
- **Video files:** accepts Android-readable video files, samples frames at 12 fps, converts them to the E05 368 × 368 MJPEG AVI format, and sends them through the same Qix video-dial transfer state machine. Audio is discarded because the E05 video-dial asset is a silent display animation. Conversion is limited to 30 seconds and 1.45 MB. The transfer state machine follows the DEX-observed C5/C3/C1 response layouts, little-endian offsets, and UpdateManager frame flags. Hardware acceptance is still pending.
- **OTA identity:** sends the Qix bind request (0x60), captures the 0x61 response, and parses the firmware identity. For protocol values at or above 29, the current DEX-derived parser reads the serial from bytes 15–16 little-endian, firmware version from bytes 4–13, UI version from bytes 29–32, and function-config-2 from bytes 25–32. These offsets still require comparison with a live E05 response.
- **OTA check:** uses the bundled `qxOtaConfig.json` mapping. The recovered resolver matches `cur_serial` plus `update_mode=1` and returns the last matching `new_serial`. It then sends the ZRun 2.9.9 request fields (`model`, `type=OTA`, `version`, `appversion=2.9.9`) to the original update endpoint. Request and response details are captured.
- **Firmware download:** downloads a server-provided URL, records the final URL after redirects, HTTP status, headers, file size and SHA-256, and allows exporting the binary package. Downloads are limited to 64 MiB.

**Firmware flashing is disabled in this build.** The recovered Qix C0–C5 sequence is the video-dial media-transfer protocol, not a firmware-flashing path. The original E05 updater uses Qix `OTAManager`, a subclass of JieLi `BluetoothOTAManager`, configured with priority 0, authentication enabled, MTU 20, and reconnect disabled. The clean app's `E05JieliOtaManager` mirrors the recovered configuration but routes data through `RCSPController` instead of the original Qix `BluetoothHelper`; that transport equivalence and package compatibility have not been validated on the physical E05. The app must not send a firmware image until both are verified.

All media and OTA workflows still require physical E05 testing. A successful APK build does not prove the badge accepted an upload, returned a valid update response, or produced a compatible firmware package.

## Build
The GitHub Actions workflow `.github/workflows/build-e05-clean-tool.yml` builds and signs an installable CI APK. CI uses the Android debug signing identity with debuggable mode disabled; a persistent personal release-signing key is a separate step before distributing long-term updates.

## Direct Android USB storage inspection

The app also supports Android USB Host mode. Connect the E05 to the Android phone using a USB-OTG adapter, keep the badge display awake, grant the Android USB permission prompt, and select **Inspect E05 USB storage**.

The USB reader locates a USB Mass Storage Bulk-Only Transport interface, reads the media using SCSI TEST UNIT READY, READ CAPACITY(10), and READ(10), then parses FAT12/FAT16/FAT32 directories. It lists files with sizes and SHA-256 hashes and can export a ZIP containing the files and a manifest.

This is a **read-only file-level export**. The reader contains no SCSI WRITE command, filesystem mutation, delete, format, or firmware-flashing operation. It is not a raw disk image and does not imply that firmware is stored on the volume. The previously observed E05 volume contained user-uploaded display media.

USB Host access depends on the phone, OTG adapter, E05 staying awake, and Android granting access to the mass-storage interface. USB hardware behavior must be validated on the actual E05 and phone.
