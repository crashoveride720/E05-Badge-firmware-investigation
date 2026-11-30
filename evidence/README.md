# Evidence inventory

## Available evidence

| Artifact | Location / identifier | Notes |
|---|---|---|
| ZRun APK | User-provided file `com.zijun.zrun_2.9.9.apk`; previously mounted at `/mnt/data/com.zijun.zrun_2.9.9.apk` | Version 2.9.9, build 2026112019, approx. 346 MiB. Do not commit binary into normal Git history. |
| Extracted DEX | Previously extracted under `/tmp/zrun_dex/classes.dex` through `classes6.dex` | Temporary analysis workspace; not included in this repository. |
| Browser screenshot | User supplied screenshot of double-slash illegal-request response | Screenshot showed `非法请求：/hy-cloud/app//upgrade`. |
| Terminal transcripts | User messages dated 2026-11-30 | Transcribed into `tests/http-test-log.md`. |
| BLE device information | User-supplied scan and characteristic output | Summarized in `docs/device-and-app-inventory.md`. |

## Evidence handling

- Keep original binaries immutable.
- Record SHA-256 before/after copying.
- Never commit private tokens, session cookies, personal identifiers, or device secrets.
- Avoid storing the full BLE address in publicly visible issues if privacy is a concern; it is retained here because it is already part of the investigation record and may be useful for local correlation.
- Any future server response should be saved as raw evidence with secrets redacted in a separate shareable copy.
- A claimed firmware image must be accompanied by source URL provenance, response status, byte size, SHA-256, and file identification.

## Missing evidence

- APK SHA-256 has not yet been recorded in this repository.
- Exact DEX class/method/annotation locations for the final request are not yet documented.
- No successful upgrade-check response exists.
- No firmware URL or downloaded firmware file exists.
