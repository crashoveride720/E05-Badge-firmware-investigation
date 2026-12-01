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
