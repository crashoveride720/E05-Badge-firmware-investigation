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
