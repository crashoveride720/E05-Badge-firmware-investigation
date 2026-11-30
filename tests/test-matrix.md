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
