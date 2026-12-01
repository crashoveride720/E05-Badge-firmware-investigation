# Investigation timeline

All times below are local timestamps or dates as recorded in the user's pasted terminal output. Where no exact time was supplied, only the date/order is recorded.

## 2026-11-30 — APK and endpoint investigation

1. Inspected available ZRun APK build `2026112019` (version 2.9.9, approximately 346 MiB).
2. Identified OTA-related classes, command strings, firmware path strings, and response-model references.
3. Identified base URL string `https://www.zgntec.com/hy-cloud/app/`, path string `/upgrade`, and a separate admin file-preview URL requiring `adaptNum`.
4. User supplied WHOIS and DNS results. Vendor hostnames resolved to `43.138.245.26`.
5. User tested HEAD requests against single-slash upgrade and preview URLs; both returned HTTP 404.
6. User tested GET against `https://www.zgntec.com/hy-cloud/app/upgrade`; response was HTTP 404 with JSON path `/hy-cloud/app/upgrade`.
7. User tested GET against the base path `https://www.zgntec.com/hy-cloud/app/`; response was HTTP 404.
8. User tested GET with query parameters:
   - `model=E05`
   - `type=OTA`
   - `version=V11.1.0.9_260713`
   - `appversion=2.9.9`
   Response: HTTP 404.
9. User tested POST JSON with the same four fields against the single-slash URL. Response: HTTP 404.
10. User tested POST JSON against the double-slash URL `https://www.zgntec.com/hy-cloud/app//upgrade`. Response: HTTP 200, body `非法请求：/hy-cloud/app//upgrade` (“Illegal request”).
11. Browser screenshot showed the same illegal-request response for the double-slash path.
12. No request returned a firmware address; no firmware file has been obtained.

## 2026-11-30 — USB and existing capture inspection

1. Decoded the existing `/tmp/e05-bind.snoop` offline. It showed E05 GATT discovery and routine attributes, but no application bind exchange, OTA payload, or firmware readback. The original snoop was not committed because it contains bonding/security material.
2. Read host kernel and udisks logs for the Jieli USB device. The device exposed a `BR35 UDISK` FAT volume of 3,088 × 512-byte sectors (1.51 MiB), plus USB Audio 1.0 and HID interfaces. The host mounted it read-only and cleaned up the mount after each USB disconnect.
3. The user observed that the drive disappears when the display sleeps and remains accessible while tapping the bottom button. This timing correlates with the disconnects; sleep is the likely trigger. Some enumeration attempts also logged descriptor error `-71`.
4. Copied six files from the read-only mounted volume: two 368 × 368 JPEGs and four 368 × 368 Motion-JPEG AVI clips (1,415,007 bytes total). The user confirmed these are uploaded display media. No firmware was present among these files.
5. A raw sector image was not obtained because `/dev/sdk` was inaccessible from the analysis environment. No filesystem repair, USB write, BLE write, OTA transfer, or flash operation was performed.

## Current next step

Trace the available APK's final request builder and model/adaptation resolver at bytecode level. Document every conclusion with the exact class/method and evidence. Do not ask the user for another app build or repeat already-failed requests.


## 2026-11-30 — Android 17 BLE/HCI capture recovery

1. User supplied Android bug report `bugreport-pa3qsqw-CP2A.260605.016-2026-11-30-21-49-29.zip` from an `SM-S938U`, Android 17, build `CP2A.260605.016.S938USQSEDZK6`.
2. Inspected the report and found the embedded `BTSNOOP_LOG_SUMMARY` block in `dumpstate.txt`; it is Android btsnooz v2, not a standalone `btsnoop_hci.log` entry.
3. Extracted and decoded the embedded stream into a standard btsnoop/HCI capture. The result contains 6,990 records: 2,631 HCI commands, 4,303 HCI events, and 56 ACL packets.
4. Confirmed the report properties `persist.bluetooth.btsnooplogmode=full` and `persist.bluetooth.btsnoopsocket.enabled=true`.
5. Decoded capture shows four successful LE Enhanced Connection Complete events, three to the already-recorded E05 BLE address `46:80:00:03:45:71`.
6. All 56 ACL packets use L2CAP CID `0x0006` (SMP); no ATT/GATT packets are present. This explains why this capture does not expose the proprietary GATT payload.
7. Kernel logs identify a Bluetooth HID v1.01 input device named E05 using HID identity `05AC:022C` and address `8c:c5:d0:69:9f:b3`. The address differs from the BLE scan address; the mapping is unresolved.
8. Nobita still fails to connect to `127.0.0.1:8872` with `ECONNREFUSED`, despite the snoop socket property being enabled and the user toggling Bluetooth.
9. Added `scripts/extract-btsnooz.py`; verified its output byte-for-byte against the independently decoded 316,350-byte capture.
10. Original bug report and decoded capture were not committed because they may contain Bluetooth pairing/security material. Hashes and analysis are documented in [BLE capture analysis](ble-capture-analysis-2026-11-30.md).

## Corrected capture status

The bug report **does contain** a usable HCI capture, and extraction is solved. The remaining problem is that this particular capture contains SMP/security-channel traffic but no ATT/GATT application data. Do not repeat the same Nobita socket test or treat this capture as a GATT payload capture.


## 2026-12-01 — E05 Utility 1.3.3 physical RCSP and file-transfer validation

1. E05 Utility 1.3.2 diagnostics showed JieLi connection startup failing because `androidx.core.app.ActivityCompat` was missing at runtime. The failure occurred in the SDK permission-check path; it was not evidence of an E05 radio fault.
2. Added explicit `androidx.core:core:1.15.0`, bumped the app to 1.3.3 (versionCode 8), and completed a successful GitHub Actions build. The APK inspection confirmed the ActivityCompat class in compiled DEX.
3. The subsequent physical E05 session reached `rcspConnected=true`; JieLi SDK traffic reported `isDeviceAuthPass : true`.
4. The capture showed a successful badge-to-phone large-file read, including a resolved JPEG filename and a successful transfer-stop callback (approximately 9.466 seconds).
5. The capture showed a successful phone-to-badge JPEG upload: 28,969 bytes to `SD Card 1`, storage index 2, negotiated transfer MTU 490, package CRC16 enabled, and successful completion (approximately 5.064 seconds).
6. The separate SDK traffic capture contained approximately 5,927 events. It is evidence for the RCSP session and transfer operations; the Android bug report is not a substitute for this traffic capture.
7. Inspected `E05-bugreport(3).zip` (dumpstate 2026-12-01 15:30:04). Android records PID 21316 exiting at 15:19:31.580 with `EXIT_SELF`, status 0, description `stop org.e05.diagnostic due to SPEG`. The SPEG section records a successful event for the package at 15:19:31.597. This is not a Java exception or proof of an RCSP crash.
8. Updated README and implementation roadmap. The immediate engineering priority is the RCSP file browser and robust read/export workflow. JPEG upload is proven for one sample; GIF/video compatibility and OTA remain unverified. Firmware flashing remains disabled.
