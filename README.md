# E05 Badge firmware investigation

A documented, evidence-led investigation to identify and obtain the firmware image for the ZRun E05 electronic badge.

**Current objective:** document the E05 protocol and build a clean Android companion app with verified device-management features. Firmware flashing remains disabled until the E05-specific update path is proven.

## Current status

- Firmware image: **not yet obtained**.
- The supplied ZRun 2.9.9 APK has been bytecode-traced far enough to confirm the OTA check uses POST with a JSON body.
- The APK concatenates `https://www.zgntec.com/hy-cloud/app/` with `/upgrade`, producing the double-slash path `/hy-cloud/app//upgrade`.
- The JSON keys are `model`, `type`, `version`, and `appversion`; `type` is `OTA` and this APK sends `appversion` as `2.9.9`.
- The app's actual E05 model/adaptation value is still unresolved. The manual test's `model=E05` is provisional.
- The user's test of the double-slash route received an explicit illegal-request response. No firmware URL has been returned.
- USB exposes a 1.51 MiB Jieli `BR35 UDISK` media volume. It disconnects when the screen sleeps; the read-only file copy contained user-uploaded display media, not firmware. See [USB observations](docs/usb-storage-observations.md).
- The 2026-11-30 Android 17 bug report contains an extractable btsnooz v2 HCI capture (6,990 records). It shows BLE security-channel traffic and E05 HID registration, but no ATT/GATT packets; see [BLE capture analysis](docs/ble-capture-analysis-2026-11-30.md).

## E05 Utility current status (2026-12-01)

- Latest app build: **E05 Utility 1.3.3** (`org.e05.diagnostic`, versionCode 8); GitHub Actions build succeeded.
- Fixed a runtime packaging failure by adding explicit `androidx.core:core:1.15.0`; the compiled APK contains `ActivityCompat`.
- Physical E05 test now confirms JieLi RCSP connection and authentication.
- Physical file operations now confirmed in both directions: one JPEG read from the badge and one 28,969-byte JPEG uploaded to badge storage (`SD Card 1)); SDK transfer callbacks reported success.
- The next implementation priority is a usable in-app RCSP file browser/read-export workflow, while preserving the working JPEG upload path.
- GIF/video compatibility and all firmware OTA operations remain unverified. Firmware flashing stays disabled.

See [E05 Utility current engineering status](docs/e05-utility-current-status-2026-12-01.md) for the evidence, test details, limitations, and next steps.

## Tested ZRun APK

The exact ZRun 2.9.9 APK used for static analysis and Android emulator Run #10 is preserved as a [repository release download](https://github.com/crashoveride720/E05-Badge-firmware-investigation/releases/download/zrun-2.9.9-baseline/com.zijun.zrun_2.9.9.apk). SHA-256: `294d88470b554d5351297777fbfde3112d160c93578d4e3ae3fed39d6f06ccf1`. Test identity and provenance are recorded in [`evidence/README.md`](evidence/README.md).

The APK contains the ZRun Android app, six DEX code files, native audio/video and other libraries, Baidu map/navigation resources, speech/media assets, configuration files, and OTA client code. The completed 7,331-entry inventory found no identified standalone E05 firmware package (`.ufw`, `.fw`, or firmware `.bin`). The APK is the update client, not the badge firmware. See [the APK contents and inventory explanation](evidence/README.md#what-the-apk-contains).

## E05 Utility implementation roadmap

The clean diagnostic APK development plan, chronological implementation phases, expected outcomes, acceptance tests, known evidence, and remaining physical-device validation are documented in [the E05 Utility implementation roadmap](docs/e05-utility-implementation-roadmap.md).

## Repository layout

- `docs/device-and-app-inventory.md` — device, app, and source inventory.
- `docs/findings.md` — confirmed findings, hypotheses, and unknowns.
- `docs/timeline.md` — chronological investigation history.
- `docs/usb-storage-observations.md` — USB enumeration, screen-sleep correlation, and read-only volume contents.
- `docs/ble-capture-analysis-2026-11-30.md` — extracted Android HCI capture, E05 HID/LE observations, and capture limitations.
- `tests/http-test-log.md` — requests actually run and observed responses.
- `tests/test-matrix.md` — next tests, with prerequisites and expected interpretation.
- `evidence/README.md` — evidence provenance and artifact handling.
- `scripts/record-apk-hash.sh` — calculate a local SHA-256 for an APK.
- `scripts/extract-btsnooz.py` — extract Android btsnooz v2 data from a bug report ZIP into a Wireshark-readable btsnoop file.

## Evidence rules

1. Keep observed output separate from interpretation.
2. Record exact request method, URL, headers, body, timestamp, and response.
3. Do not infer a server contract from a string literal alone.
4. Do not call an HTTP 200 response successful unless its body and schema show success.
5. Do not guess a firmware URL or label an unrelated binary as E05 firmware.
6. Keep original APKs and firmware binaries out of ordinary Git history; record hashes and store large artifacts separately.
7. No BLE write commands, OTA transfer, or flashing during this firmware-acquisition investigation.

## Next priority

Trace the E05 bind/transport implementation in the retained ZRun APK to determine whether the relevant application exchange uses BLE GATT, classic HID, or another vendor-specific path. The recovered Android HCI capture contains no ATT/GATT packets, so do not repeat the same HCI/Nobita attempt. In parallel, continue tracing the OTA model/adaptation resolver and runtime request configuration; only reproduce the OTA request once the E05-specific values are proven.

## Device summary

See [device and app inventory](docs/device-and-app-inventory.md).
