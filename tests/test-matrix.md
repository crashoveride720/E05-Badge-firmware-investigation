# Test matrix and next actions

## Priority 1 — Reconstruct the APK request exactly

| Check | Required evidence | Status |
|---|---|---|
| Identify class/method containing `/upgrade` | DEX method + class identity | Partial |
| Identify base URL assembly | Exact statements and resulting URL behavior | Partial |
| Identify HTTP method | Request builder or helper call | Reported POST; verify helper path |
| Identify payload serialization | Exact JSON shape and field values | Not verified |
| Identify all request headers | Header construction code | Not verified |
| Identify auth/signature requirements | Interceptors and helper methods | Not verified |
| Identify final on-wire path | URL builder normalization behavior | Not verified |

## Priority 2 — Model/adaptation resolver

Trace:
- source of `device_serial_num`;
- source of `device_mac`;
- device model mapping;
- adaptation-number lookup and cache;
- OTA versus UI version source;
- whether `adaptNum` is sent to the upgrade service, the admin preview service, or both.

Do not infer a mapping from unrelated numeric configuration entries.

## Priority 3 — Reproduce server exchange

Only after priorities 1 and 2 are complete:
1. Construct the request exactly as app code does.
2. Capture status, response headers, and raw body.
3. Determine success from the response schema, not HTTP status alone.
4. If successful, extract `download_address` and verify host/path before download.

## Priority 4 — Acquire and verify firmware

For a returned download URL:
- download without altering the file;
- record final URL after redirects (redact secrets);
- record HTTP status and response headers;
- record byte size and SHA-256;
- identify file type using magic bytes/file inspection;
- preserve original filename and response metadata;
- determine whether the image corresponds to OTA or UI firmware and whether it matches E05/version.

No flashing or BLE writes are part of this workflow.

## Media transfer and OTA workflows — implemented; hardware verification pending

### Still-photo upload
1. Connect the physical E05 through the clean app's JieLi RCSP path.
2. Confirm the internal flash storage target is online.
3. Upload a 368 × 368 still image.
4. Verify the new BAG/f_*.jpg file on the E05 USB volume and confirm it displays.
5. Compare filename, size and SHA-256; export the traffic JSON.

### GIF/video-dial upload
1. Query video-dial capabilities and confirm the reported display dimensions.
2. Select a short animated GIF (initial test: 1–2 seconds).
3. Verify conversion to 368 × 368 MJPEG AVI at 12 fps.
4. Transfer using Qix A2D; capture every outgoing 20-byte fragment and incoming response. Verify C5 response length 9/status 1/window+offset little-endian, C3 response length 5/status 0/acknowledged offset little-endian, and C1 response length 1/status 0 for completion.
5. Verify the uploaded AVI appears on the E05 and plays correctly.
6. Compare the exported file with the locally generated AVI and retain the traffic JSON.

### OTA identity, check and download
1. Send the Qix bind request and capture the raw 0x61 response.
2. Compare the clean-app 0x61 parser with ZRun. For pact values >=29, verify serial bytes 15–16 little-endian, firmware ASCII bytes 4–13, UI-version ASCII bytes 29–32, and function-config-2 bytes 25–32. Record bit 37, but do not infer firmware transport from it until confirmed.
3. Verify the resolved model uses qxOtaConfig's cur_serial + update_mode=1 -> new_serial mapping (last matching entry wins).
4. Check the update endpoint request fields and response against ZRun 2.9.9.
5. If a firmware URL is returned, download the package and record the final URL, HTTP status, content type, byte count and SHA-256.
6. Export the firmware package and inspect its format before flashing.

### Firmware flashing — intentionally blocked
- The clean app can perform the OTA check, capture the HTTP exchange, download a returned package, and export it with its SHA-256.
- The firmware-flash button is disabled in this build.
- The recovered Qix C0–C5 protocol is the video-dial media-transfer path and must not be used to flash firmware.
- The original E05 updater uses Qix `OTAManager`, a subclass of JieLi `BluetoothOTAManager`; the clean adapter matches its recovered configuration but uses `RCSPController` instead of Qix `BluetoothHelper`. The transport bridge and package compatibility remain unvalidated on the physical E05.
- Do not enable flashing until the original ZRun OTA transaction is captured against the E05, the correct transport is proven, and the downloaded package is identified as compatible with the device serial/model and target version.

Do not count CI compilation as hardware validation. Do not claim a successful photo/GIF upload or firmware update until the physical E05 completes the corresponding test.

## Previously failed tests

Do not repeat unchanged:
- GET single slash, no parameters;
- GET single slash with the four fields as query parameters;
- POST JSON single slash with `model=E05`;
- POST JSON double slash with `model=E05`.

These tests did not produce a firmware URL.


## Completed 2026-11-30 — Android HCI extraction

| Test | Result | Interpretation |
|---|---|---|
| Extract `BTSNOOP_LOG_SUMMARY` from supplied Android bug report | PASS | Embedded btsnooz v2 decoded successfully to 316,350-byte btsnoop file with 6,990 HCI records. |
| Re-run extraction using repository script | PASS | `scripts/extract-btsnooz.py` output matched the independently decoded capture byte-for-byte. |
| Inspect ACL/L2CAP traffic for ATT | NEGATIVE RESULT | 56 ACL packets, all CID `0x0006` (SMP); zero ATT CID `0x0004` packets. No GATT payload to decode in this capture. |
| Nobita local snoop socket at `127.0.0.1:8872` | FAIL / unresolved | `ECONNREFUSED` persisted although Android dumpstate says snoop mode is full and socket property is true. Cause not established. |

Do not repeat the same Nobita port test or treat the extracted HCI capture as a GATT application-data capture. See [BLE capture analysis](../docs/ble-capture-analysis-2026-11-30.md).
