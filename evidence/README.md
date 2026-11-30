# Evidence inventory

## Available evidence

| Artifact | Location / identifier | Notes |
|---|---|---|
| ZRun APK | User-uploaded `com.zijun.zrun_2.9.9.apk`; mounted at `/mnt/data/com.zijun.zrun_2.9.9.apk` | Version 2.9.9, build 2026112019, approx. 346 MiB. SHA-256: `294d88470b554d5351297777fbfde3112d160c93578d4e3ae3fed39d6f06ccf1`. Binary intentionally not committed to ordinary Git history. |
| Extracted DEX | Re-extracted during this pass to `/tmp/e05apk/classes.dex` through `classes6.dex` | Temporary analysis workspace; not included in this repository. |
| APK assets | `assets/qxOtaConfig.json`, `assets/supplierconfig.json` | Extracted and inspected; contents summarized below. |
| Browser screenshot | User supplied screenshot of double-slash illegal-request response | Screenshot showed `非法请求：/hy-cloud/app//upgrade`. |
| Terminal transcripts | User messages dated 2026-11-30 | Transcribed into `tests/http-test-log.md`. |
| BLE device information | User-supplied scan and characteristic output | Summarized in `docs/device-and-app-inventory.md`. |

## Newly recorded APK asset contents

`assets/qxOtaConfig.json` contains these serial transitions:

| cur_serial | new_serial | update_mode | version |
|---|---|---|---|
| 783 | 795 | 1 | 1.7.1 |
| 790 | 796 | 1 | 2.5.0 |
| 790 | 797 | 1 | 2.5.1 |

These entries are not evidence that any mapping applies to the E05. Do not use them as the E05 adaptation number without tracing the resolver.

`assets/supplierconfig.json` contains supplier app-ID configuration for vivo, Xiaomi, Huawei, and Oppo; Huawei has app ID `103256863`, while the other shown entries are empty. This is not currently tied to the E05 firmware lookup.

## Evidence handling

- Keep original binaries immutable.
- Record SHA-256 before/after copying.
- Never commit private tokens, session cookies, personal identifiers, or device secrets.
- Avoid storing the full BLE address in publicly visible issues if privacy is a concern; it is retained in the inventory because it was already supplied and may help local correlation.
- Any future server response should be saved as raw evidence with secrets redacted in a separate shareable copy.
- A claimed firmware image must be accompanied by source URL provenance, response status, byte size, SHA-256, and file identification.

## Remaining evidence gaps

- Exact DEX class/method/annotation locations for the final request are not yet documented.
- No successful upgrade-check response exists.
- No firmware URL or downloaded firmware file exists.
