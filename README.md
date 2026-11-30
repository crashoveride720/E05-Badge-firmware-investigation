# E05 Badge firmware investigation

A documented, evidence-led investigation to identify and obtain the firmware image for the ZRun E05 electronic badge.

**Current objective:** obtain a copy of the E05 firmware for inspection. This project does not authorize flashing, writing to, or otherwise modifying the badge.

## Current status

- Firmware image: **not yet obtained**.
- The vendor hosts resolve from the user's Mac and respond to HTTP requests.
- Several manually reconstructed requests to the suspected upgrade route were rejected.
- The APK contains OTA-related code and a firmware-download response field named `download_address`.
- The exact server request contract and E05 model/adaptation identifier remain unresolved.

## Repository layout

- `docs/device-and-app-inventory.md` — device, app, and source inventory.
- `docs/findings.md` — confirmed findings, hypotheses, and unknowns.
- `docs/timeline.md` — chronological investigation history.
- `tests/http-test-log.md` — requests actually run and observed responses.
- `tests/test-matrix.md` — next tests, with prerequisites and expected interpretation.
- `evidence/README.md` — evidence provenance and artifact handling.
- `scripts/record-apk-hash.sh` — calculate a local SHA-256 for an APK.

## Evidence rules

1. Keep observed output separate from interpretation.
2. Record exact request method, URL, headers, body, timestamp, and response.
3. Do not infer a server contract from a string literal alone.
4. Do not call an HTTP 200 response successful unless its body and schema show success.
5. Do not guess a firmware URL or label an unrelated binary as E05 firmware.
6. Keep original APKs and firmware binaries out of ordinary Git history; record hashes and store large artifacts separately.
7. No BLE write commands, OTA transfer, or flashing during this firmware-acquisition investigation.

## Next priority

Inspect the available ZRun APK bytecode around:
- the OTA request builder and URL normalization;
- the request payload serialization;
- model/adaptation resolution;
- the response model that maps the firmware URL.

Then reproduce that exact request and preserve the raw response. If the response supplies `download_address`, download the file and record its SHA-256, size, and file identification.

## Device summary

See [device and app inventory](docs/device-and-app-inventory.md).
