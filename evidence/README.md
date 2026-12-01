# Evidence inventory

## Available evidence

| Artifact | Location / identifier | Notes |
|---|---|---|
| ZRun APK | [Download from the repository's `zrun-2.9.9-baseline` release](https://github.com/crashoveride720/E05-Badge-firmware-investigation/releases/download/zrun-2.9.9-baseline/com.zijun.zrun_2.9.9.apk) | Exact tested binary `com.zijun.zrun_2.9.9.apk`; version 2.9.9, versionCode 2026112019, 362,567,428 bytes (345.77 MiB). SHA-256: `294d88470b554d5351297777fbfde3112d160c93578d4e3ae3fed39d6f06ccf1`. GitHub release asset ID `814473076`; GitHub reports the same SHA-256 digest. Installed successfully in Android emulator Run #10 and launched to the first-run consent screen. This is the APK under continued investigation. |
| Extracted DEX | Re-extracted during this pass to `/tmp/e05apk/classes.dex` through `classes6.dex` | Temporary analysis workspace; not included in this repository. |
| APK assets | `assets/qxOtaConfig.json`, `assets/supplierconfig.json` | Extracted and inspected; contents summarized below. |
| Online OTA config | `https://share-1304639232.cos.ap-shanghai.myqcloud.com/appconfig/qxOtaConfig.json` | User retrieved via curl on 2026-11-30. HTTP 200, JSON, 491 bytes; ETag `b9442a960ea138ff3dc56fbc9546cf32`; Last-Modified 2024-09-25 11:57:36 GMT. The raw file is on the user's Mac and has not been committed here. |
| Browser screenshot | User supplied screenshot of double-slash illegal-request response | Screenshot showed `非法请求：/hy-cloud/app//upgrade`. |
| Terminal transcripts | User messages dated 2026-11-30 | Transcribed into `tests/http-test-log.md`. |
| BLE device information | User-supplied scan and characteristic output | Summarized in `docs/device-and-app-inventory.md`. |

## Bundled OTA configuration asset

`assets/qxOtaConfig.json` contains these serial transitions:

| cur_serial | new_serial | update_mode | version |
|---|---|---|---|
| 783 | 795 | 1 | 1.7.1 |
| 790 | 796 | 1 | 2.5.0 |
| 790 | 797 | 1 | 2.5.1 |

These entries are not evidence that any mapping applies to the E05. Do not use them as the E05 adaptation number without tracing the resolver.

## Online OTA configuration contents

The online file was retrieved successfully from the APK's configured COS URL. Its four entries are:

| cur_serial | new_serial | update_mode | version |
|---|---|---|---|
| 783 | 795 | 1 | 1.7.1 |
| 790 | 796 | 1 | 2.5.0 |
| 790 | 797 | 1 | 2.5.1 |
| 780 | 798 | 1 | 1.1.3 |

The online file matches the bundled three entries and adds `780 → 798` (mode 1, version 1.1.3). It is not an E05-specific model table based on the evidence currently available. Server metadata reports Last-Modified 2024-09-25.

## Other APK asset

`assets/supplierconfig.json` contains supplier app-ID configuration for vivo, Xiaomi, Huawei, and Oppo; Huawei has app ID `103256863`, while the other shown entries are empty. This is not currently tied to the E05 firmware lookup.

## What the APK contains

The APK is the **Android application package for ZRun**, not a firmware image for the E05 badge. The package inventory was performed against the exact retained APK and independently re-enumerated from the Run #10 workflow artifact.

The archive contains 7,331 ZIP entries with 404,074,271 bytes of uncompressed entry data. Its size is largely explained by bundled application code and supporting libraries/assets, including:

- **Android application code:** six DEX bytecode files (`classes.dex` through `classes6.dex`) containing the app's Java/Kotlin-side implementation.
- **Native libraries:** compiled native components for video/audio processing and other app functions, including libraries associated with SparkChain and JieLi OTA support.
- **Maps and navigation resources:** substantial Baidu navigation/map components and associated map data/resources.
- **Speech and media assets:** fonts, speech assets, audio/video-related resources, and other user-interface/application resources.
- **Configuration files:** including `assets/qxOtaConfig.json` (serial-transition configuration) and `assets/supplierconfig.json` (supplier/app-ID configuration).
- **OTA implementation code:** classes and strings associated with OTA checking and transfer, including `BleUpgradeChannel`, `OtaConfigResolver`, `OTACheckManager`, `UpgradeViewModel`, and OTA command identifiers. These are application-side mechanisms; their presence does not mean the badge firmware itself is bundled.

### What the APK does not contain, based on the completed inventory

No archive entry was identified as a standalone firmware package using expected names/extensions such as `.ufw`, `.fw`, or a firmware-image `.bin`. The known `qxOtaConfig.json` file is a small configuration file, not firmware. Likewise, `libjl_ota_auth.so` is a native shared library, not a standalone firmware image.

**Conclusion:** the APK contains the ZRun app, its code, native dependencies, maps/media/resources, configuration, and OTA client implementation. The completed filename/extension inventory did not identify an E05 firmware image inside it. This does not mathematically rule out opaque firmware bytes embedded inside an unrelated binary/resource blob, but no such embedded payload has been identified. The APK is therefore evidence of the software used to communicate with and request updates for the badge—not a copy of the badge's firmware.
## APK provenance and test status

The binary is attached to this repository as a GitHub Release asset rather than checked into the Git tree. Its 362,567,428-byte size exceeds GitHub's 100 MB ordinary Git file limit. The release asset is the canonical downloadable copy; the SHA-256 above is the identity check before any future test. The same digest was independently recomputed from the retained local APK and matches GitHub's release-asset digest.

Run #10 verified installation of this exact APK (`com.zijun.zrun`, versionName `2.9.9`, versionCode `2026112019`) and launch to the initial welcome/consent screen. It did not complete consent, connect to an E05, run an OTA check, or download firmware. See [findings](../docs/findings.md#github-actions-android-emulator-run-10--installation-and-startup-capture--2026-11-30) for the full test boundary.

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


## Android HCI extraction

The 2026-11-30 Android bug report contains btsnooz v2 data even though it does not contain a standalone `btsnoop_hci.log` file. Use `python3 scripts/extract-btsnooz.py bugreport.zip -o btsnoop_hci.log` to reconstruct a Wireshark-readable capture. The extractor is intentionally limited to btsnooz v2 and fails explicitly on unsupported versions. Keep the resulting capture private until its pairing/security contents have been reviewed.
