# Findings

Updated: 2026-11-30

## Confirmed observations

### Device and application facts supplied during the investigation

- Badge advertising name: `E05`.
- BLE address reported: `46:80:00:03:45:71`.
- Advertised firmware version: `V11.1.0.9_260713`.
- Manufacturer reported by device information: `QiXiang`.
- Generic Device Information model string: `hid_mouse`.
- Generic serial string: `000000`.
- Proprietary service UUID: `C2E6FD00-E966-1000-8000-BEF9C223DF6A`.
- ZRun app About screen: version `2.9.9`, build `2026112114`.
- APK available for analysis: `com.zijun.zrun_2.9.9.apk`, build `2026112019`, approximately 346 MiB.
- APK SHA-256: `294d88470b554d5351297777fbfde3112d160c93578d4e3ae3fed39d6f06ccf1`.

### APK OTA request — bytecode-traced

The OTA check implementation was traced in `classes5.dex`:

- Coroutine/request path: `com.zijun.zrun.ui.upgrade.a$e.invokeSuspend`.
- Request construction helper: `com.zijun.zrun.ui.upgrade.a$e.j`.
- The request body is built through `Lma/b.C`, which serializes a JSON object.
- The `Lma/b` request-builder subclass initializes its HTTP method to the `POST` enum value. Its request construction calls OkHttp's `Request.Builder.method(...)`.
- The request helper sets `Content-type: application/json`.
- The payload keys and values visible in the OTA coroutine are:
  - `model`: value supplied by the app's device/model context; the APK trace so far does not prove that it is the literal `E05`.
  - `type`: literal `OTA`.
  - `version`: current device firmware version obtained from the app's device context.
  - `appversion`: literal `2.9.9` in this APK.
- URL construction concatenates the base string `https://www.zgntec.com/hy-cloud/app/` with `/upgrade`. The resulting request path contains the double slash: `/hy-cloud/app//upgrade`.
- This is not a guessed URL or a manually introduced typo; the double slash is present in the APK's string concatenation path.
- The APK's model/firmware preflight checks read `device_serial_num`, `device_ui_version`, and `device_firmware_version`. The code has an explicit failure message indicating that upgrade information cannot be fetched when the adaptation number is missing.
- The response model contains `downloadUrl` and other upgrade metadata. A separate serializer/response model maps `download_address` as a field. The returned URL has not been obtained.

This bytecode trace confirms the request method, JSON content type, payload key names, app-version literal, and double-slash URL construction. It does **not** establish the E05-specific `model` value, all runtime headers, or the server's successful response schema.

### OTA configuration file — online copy retrieved

The APK contains an online configuration URL:

`https://share-1304639232.cos.ap-shanghai.myqcloud.com/appconfig/qxOtaConfig.json`

The app attempts to fetch this online configuration and falls back to its bundled `assets/qxOtaConfig.json` when online retrieval fails.

On 2026-11-30, the user successfully retrieved the online file from their Mac using curl:

- HTTP status: `200 OK`.
- Content-Type: `application/json`.
- Content-Length: `491` bytes.
- Server: `tencent-cos`.
- Last-Modified: `Wed, 25 Sep 2024 11:57:36 GMT`.
- ETag: `b9442a960ea138ff3dc56fbc9546cf32`.

The returned JSON contains four serial transitions:

| cur_serial | new_serial | update_mode | version |
|---|---|---|---|
| 783 | 795 | 1 | 1.7.1 |
| 790 | 796 | 1 | 2.5.0 |
| 790 | 797 | 1 | 2.5.1 |
| 780 | 798 | 1 | 1.1.3 |

The online file matches the three mappings previously extracted from the APK asset and adds one mapping: `780 → 798`, update mode `1`, version `1.1.3`.

**Interpretation boundary:** these are serial transition records. They do not identify an E05 mapping, do not establish that `780`, `783`, or `790` is the E05's current serial, and do not by themselves provide the adaptation number needed by the OTA flow. The online file's Last-Modified date is in 2024, so it is not evidence of a recently refreshed model catalog.


### Stored device serial and admin preview lookup — bytecode-traced

Further inspection of `classes5.dex` found the code that builds the admin preview request:

- Class/method: `Lan/t.P(Lan/d$a;)`.
- It reads the MMKV key `device_serial_num` through `Lzl/b0.i(String, int)`.
- The getter is an integer getter backed by `MMKV.getInt`.
- It appends that integer to `https://admin.zgntec.com/api/v1/common/file/preview?adaptNum=`.
- This code path appears in the dial-preview/cache flow (the surrounding code handles dial preview URLs), not in the OTA request coroutine itself.

This establishes that at least one app feature uses the stored integer preference `device_serial_num` as the `adaptNum` query value for the admin preview service. It does **not** yet prove that this is the exact serial/adaptation value used by the OTA check, nor identify the stored value for the user's E05. The generic BLE Device Information serial string `000000` is a separate observation and cannot be substituted for the app's integer preference without evidence.

### OTA and updater families

The APK contains OTA-related classes/strings including:

- `BleUpgradeChannel`
- `OtaConfigResolver`
- `OTACheckManager`
- `UpgradeViewModel`
- `UpgradeInfoModel`
- `OTAConfigModelItem`
- `downloadUrl`, `firmware_address`, `firmwareFileData`, `firmwareFilePath`, `otaFilePath`
- `CMD_OTA_INQUIRE_DEVICE_IF_CAN_UPDATE`
- `CMD_OTA_SEND_FIRMWARE_UPDATE_BLOCK`
- `CMD_OTA_NOTIFY_UPDATE_CONTENT_SIZE`
- `CMD_OTA_GET_DEVICE_REFRESH_FIRMWARE_STATUS`

The APK appears to have separate OTA paths for different device families, including JieLi and an older Qix updater. OTA package references include `.ufw`. These facts do not establish which updater applies to the E05.

### Adaptation number and preview endpoint

The APK contains the file preview URL:

`https://admin.zgntec.com/api/v1/common/file/preview?adaptNum=`

The server response without a parameter stated that `AdaptNum` is required. This endpoint is not established as the firmware-check endpoint. The APK OTA coroutine itself displays an error when adaptation information is missing, but the exact E05 adaptation-resolution chain remains to be traced.

### Vendor domain and HTTP behavior observed from the user's Mac

- `zgntec.com`, `www.zgntec.com`, and `admin.zgntec.com` resolved to `43.138.245.26` in DNS output supplied on 2026-11-30.
- WHOIS output supplied by the user showed DNSPod registrar and nameservers `carina.dnspod.net` and `cashews.dnspod.net`.
- These observations establish DNS resolution and server reachability from the user's Mac at that time; they do not establish that any particular API route is valid.

## HTTP test results

See [HTTP test log](../tests/http-test-log.md). The user's manual attempts produced:

- GET single-slash route: HTTP 404.
- GET single-slash route with four query parameters: HTTP 404.
- POST JSON to single-slash route: HTTP 404.
- POST JSON to double-slash route: HTTP 200 with body `非法请求：/hy-cloud/app//upgrade` (“Illegal request: /hy-cloud/app//upgrade”).

The APK trace now confirms that POST JSON to the double-slash path is the app's constructed request shape. The server's response still rejects it. An HTTP 200 with an explicit illegal-request body is not a successful API response.

### ZRun media transfer and OTA capabilities — APK string/class evidence

Additional inspection of the retained ZRun 2.9.9 APK identifies application and SDK symbols associated with media transfer:

- App-side method names include `sendDialFile`, `sendFileWithPreflight`, `sendImage`, `sendMapFile`, `sendPhotoFile`, and `sendVideoFile`.
- The APK contains a `sendQueryImageInfo: 0x71 0x0E` diagnostic string and an `ImagePushTask(jpegPath=...)` task string.
- JieLi RCSP SDK command names include `CMD_SMALL_FILE_TRANSFER`, `CMD_START_FILE_TRANSFER`, `CMD_START_LARGE_FILE_TRANSFER`, `CMD_LARGE_FILE_TRANSFER_OP`, `CMD_STOP_FILE_TRANSFER`, `CMD_READ_FILE_FROM_DEVICE`, `CMD_FILE_BROWSE_DELETE`, and related file-transfer commands.
- OTA command names include `CMD_OTA_INQUIRE_DEVICE_IF_CAN_UPDATE`, `CMD_OTA_NOTIFY_UPDATE_CONTENT_SIZE`, `CMD_OTA_SEND_FIRMWARE_UPDATE_BLOCK`, `CMD_OTA_GET_DEVICE_UPDATE_FILE_INFO_OFFSET`, `CMD_OTA_GET_DEVICE_REFRESH_FIRMWARE_STATUS`, `CMD_OTA_ENTER_UPDATE_MODE`, and `CMD_OTA_EXIT_UPDATE_MODE`.
- The APK contains app-side classes named `BleUpgradeChannel`, `OTACheckManager`, `OtaConfigResolver`, and `UpgradeViewModel`.

These are names recovered from DEX strings/class metadata. They establish that the app bundles media/file-transfer and OTA client code, but do not yet prove which specific commands are used by the E05, their parameter encoding, sequencing, chunk size, checksums, or whether the media path uses the same transport as the USB-visible FAT volume. The exact E05 runtime transaction still needs to be captured/reconstructed.

### Diagnostic app traffic capture

The clean diagnostic app now includes an in-memory traffic recorder for app-owned BLE GATT operations. It records connection state, service discovery, characteristic read requests/responses, notifications/indications, descriptor writes, and characteristic write payloads/status when future transfer code uses the instrumented write wrapper. It exports timestamped JSON with payload hex and Base64.

The recorder also exposes HTTP request/response recording methods for the OTA check/download client to use when that client is implemented. Those methods are not yet connected to a live OTA request. The app does not passively inspect traffic from the separate ZRun application, and it does not capture raw over-the-air radio frames outside the app's Android GATT callbacks.

This capture foundation is intended to preserve each app-generated transaction while media upload and OTA operations are ported. Do not interpret a JSON capture as a complete BLE link-layer trace.

## Unresolved questions

1. What exact value does `model` contain for the E05? The BLE advertising name `E05` and generic model `hid_mouse` are not proof of the server model code.
2. What is the E05 adaptation number, and how does the app resolve it before OTA check? The online Qix config file has only the four serial transitions listed above and does not identify an E05 mapping.
3. Are authentication, app/device headers, signatures, or additional fields required at runtime?
4. Does the server expect a different host, route version, or app-side configuration for this model?
5. Does the response expose `download_address` / `downloadUrl` for the E05 OTA type?
6. Does the OTA file use `.ufw` for this device family, or another format?

## Corrections to earlier working assumptions

- The APK's OTA request is POST with JSON, not GET.
- The APK constructs the double-slash route. The previous single-slash POST test did not reproduce the APK's URL.
- The user's double-slash POST test used the correct route shape but received an explicit illegal-request response. Do not repeat it unchanged.
- `E05` was used as a provisional model value in manual tests; it is not confirmed as the vendor's model/adaptation identifier.
- The preview endpoint's `adaptNum` requirement does not by itself prove that `adaptNum` is a field in the OTA check JSON.
- The newer installed build `2026112114` has not been obtained or analyzed. Continue with the supplied APK; obtaining another app build is not a prerequisite imposed on the user.

## Definition of success

A successful acquisition requires all of the following:

1. A vendor response that is semantically a successful upgrade-check response.
2. A returned firmware download URL attributable to the E05 and the target firmware version.
3. Successful retrieval of the binary.
4. Recorded file size, SHA-256, and file identification.
5. Evidence that the file is the OTA firmware rather than UI resources or an unrelated package.

Firmware is not considered acquired until these criteria are met.


### Correction: `device_serial_num` preview usage is not OTA evidence

The relevant DEX call sites containing `device_serial_num` are in the dial/watch-face path:

- `Lan/h0$j.invokeSuspend` logs “请求网络表盘预览” (“request network dial preview”) and supplies the stored integer to the dial-preview request.
- `Lan/h0$n.invokeSuspend` logs “同步海量表盘详情” (“sync detailed dial information”) and uses the same stored integer while querying the dial database.
- `Lan/h0.M0(Theme)` uses the value to form the local `dial_preview_urls_<serial>` cache key.
- `Lan/t.P` is also in the dial/theme detail flow.

Therefore the preview endpoint's `adaptNum` parameter is associated with dial/watch-face adaptation in the inspected call sites. It is **not established as the OTA firmware adaptation identifier**. The earlier inference that this might be the missing OTA serial was too broad and is withdrawn.

The firmware-check path must be traced independently through `UpgradeViewModel.fetchOTAInfo`, `OTACheckManager.checkOTAVersion`, and `OtaConfigResolver`. No E05-specific adaptation value or successful firmware response has yet been established.


### OTA preflight and request construction — DEX method trace

Inspected `classes5.dex`, class `com.zijun.zrun.ui.upgrade.a` (obfuscated class name; source metadata identifies it as the upgrade ViewModel), coroutine `a$e.invokeSuspend`:

- OTA preflight reads MMKV `device_serial_num` via `Lzl/b0.i`. If unavailable, it reports `设备信息不完整` and `固件信息获取失败！适配号缺失` and exits before the HTTP request.
- It separately reads `device_ui_version` and `device_firmware_version`; empty UI version blocks the UI-upgrade check.
- Firmware version is split on literal dots and passed through a serial/version mapping comparison before request construction.
- The request body is assembled with JSON keys `model`, `type`, `version`, and `appversion`; `type` is `OTA`, and this APK hardcodes `appversion` as `2.9.9`.
- URL construction concatenates `https://www.zgntec.com/hy-cloud/app/` and `/upgrade`, yielding a double slash in the literal constructed path. The user's direct POST to that double-slash path was rejected by the server as an illegal request; the single-slash path returned 404. No successful API response or firmware URL has been observed.

The method's `model` value is supplied through another helper and is not proven to be the BLE advertising name `E05`. The stored integer `device_serial_num` is a hard precondition for OTA lookup. The generic BLE serial `000000` has not been shown to populate that preference.

### Old-device / serial mapping check

The upgrade ViewModel's `Y0` method reads `device_serial_num` and `device_firmware_version`, splits the version, and compares the result against a list loaded into the app. This appears to be a legacy-device classification path. It is not yet evidence that the bundled `qxOtaConfig.json` entries apply to E05; that relationship remains unverified.


### OTA resolver behavior — further trace

The obfuscated class `Lql/s0;` is the app's `OtaConfigResolver` (confirmed by its log tags and source metadata):

- Its online-fetch coroutine requests `https://share-1304639232.cos.ap-shanghai.myqcloud.com/appconfig/qxOtaConfig.json`.
- On online-fetch failure it logs that it falls back to the bundled `assets/qxOtaConfig.json`.
- The asset fallback opens `qxOtaConfig.json` and deserializes it as a list of `OTAConfigModelItem`.
- Its remapping method takes an integer serial and firmware-version string, scans the mapping entries, and logs a hit as `serial 重映射命中：old + version → new`.
- The OTA preflight calls this resolver before assembling the `model` JSON field. Thus the outgoing model is based on the app's stored serial and firmware version / resolver mapping, not the BLE advertised name alone.

### APK payload inventory check

The supplied 2.9.9 APK (SHA-256 `294d88470b554d5351297777fbfde3112d160c93578d4e3ae3fed39d6f06ccf1`) contains no firmware package with a `.ufw`, `.fw`, or firmware-like `.bin` extension. Its large embedded files are application libraries, maps, fonts, and speech assets. No E05 firmware image is bundled in this APK.

### Remaining acquisition blocker

The app's OTA check requires the stored integer `device_serial_num` and the device firmware version. The APK code reads that preference but the inspected call sites do not establish how the E05-specific value is initially populated. The OTA API endpoint tests so far have produced 404 (single slash) or an explicit illegal-request response (double slash); none returned an OTA record or `download_address`. No firmware has been downloaded.


### Critical OTA input source identified: 0x61 BindResponse

A full DEX cross-reference found the app's actual source for the OTA preflight preferences. In `Lvl/b.onBindConfirmed(BindResponse)`, which is reached after the proprietary 0x61 bind-confirmation response, the app persists:

- `device_mac` from `BluetoothDevice.getAddress()`
- `device_firmware_version` from `BindResponse.getFirmwaVersion()`
- `device_serial_num` from `BindResponse.getSerialNumber()` (boxed as an Integer)
- `device_ui_version` from `BindResponse.getUiVersion()`
- `function_bytes` from `BindResponse.getFunctionBytes()`

This is the source of the OTA preflight serial/version values. The standard GATT Device Information serial `000000` is not the source used here.

The Qix library's `com.qix.library.command.ReceiveCommandParse.bindResponseParse(byte[])` constructs this `BindResponse`. Its DEX call sequence parses fields from the received command payload and calls setters for firmware version, serial number, platform, function config fields, and UI version. The response model exposes these as typed properties. The bind-confirmation handler logs the serial value and commits it to MMKV.

This is static APK analysis only. No connection to the badge was made and no BLE command was sent. The actual E05 0x61 payload and its parsed serial value are not present in the supplied APK, so the device-specific integer is still unknown.

### Why this matters for firmware retrieval

The OTA endpoint's `model` value is derived from the integer stored as `device_serial_num`, with the OTA resolver applying the version/serial mapping. Therefore, using the advertising name `E05` or the generic Device Information serial `000000` in the manual HTTP request cannot reproduce the app's request accurately. The next code trace is the exact 0x61 payload field layout and the OTA request's HTTP wrapper/headers, so the missing value and server rejection can be addressed with evidence rather than guessed values.


### Bind-response packet parser and request-wrapper details

The supplied APK's Qix parser implementation is `com.qix.library.command.ReceiveCommandParse.bindResponseParse(byte[])` (classes3.dex). It checks the incoming payload length before constructing the `BindResponse`; the minimum-length check is 23 bytes. The user-supplied 20-byte value from characteristic `C2E6FD03` is therefore not sufficient to be treated as a complete input to this parser. It must not be decoded as the OTA serial without further evidence.

The parser then extracts protocol/version and device fields and populates `BindResponse`, which is committed by the app's bind-confirmation callback. The exact integer serial calculation still needs a clean instruction-level trace; no serial value is inferred from the 20-byte characteristic sample.

The OTA HTTP helper `com.zijun.zrun.ui.upgrade.a$e.j` adds the request header `Content-type: application/json` and passes a JSON object to the request builder. The inspected request body contains the four keys `model`, `type`, `version`, and `appversion`; this method does not add a separate API token or authorization header. This does not rule out global OkHttp interceptors, which are a separate layer.

The URL construction in this APK still concatenates the base `https://www.zgntec.com/hy-cloud/app/` with `/upgrade`, creating `/hy-cloud/app//upgrade`. Direct requests to that path have been rejected by the server as an illegal request; the normalized single-slash path returned 404. The provided APK's OTA check is therefore not yet demonstrated to be a working route against the current server.


### Protocol version explains OTA serial numbers — instruction-level trace

The DEX method `ReceiveCommandParse.getPactValue(String)` is confirmed to:
1. Return 0 for an empty string.
2. Remove literal dots with `replaceAll("\\.", "")`.
3. Parse the remaining digits with `Integer.valueOf(...).intValue()`.

For example, `7.8.0` becomes integer `780`. In `bindResponseParse(byte[])`, the parser obtains this numeric pact-version value, reads a byte from the response at offset 15 (unsigned), and uses that value in the version-dependent serial calculation before calling `BindResponse.setSerialNumber(int)`.

This explains why the bundled `qxOtaConfig.json` serial keys are in the 780/783/790 range: they are consistent with protocol-version encodings such as `7.8.0`, `7.8.3`, and `7.9.0`. This is a strong structural explanation, not proof that the E05 uses one of those exact pact versions. The exact E05 serial still requires its actual proprietary bind-response payload.

The user's previously supplied `C2E6FD03` value is 20 bytes; `bindResponseParse` rejects inputs shorter than 23 bytes. It is not a valid complete payload for extracting the OTA serial.


### E05 firmware ownership and update responsibility — public-source confirmation

The E05's FCC equipment authorization identifies the product as model `E05`, FCC ID `2BTHH-E05`, with applicant/manufacturer Shenzhen Leyouzhichuang Technology Co., Ltd. Public FCC record: https://fccid.io/2BTHH-E05

ZRun's own privacy statement (updated 2026-10-14) says that for devices manufactured by Shenzhen Zijun Technology, ZRun provides only the device-upgrade path; the device manufacturer supplies the firmware version and is responsible for version quality and upgrade results. Source: https://www.zgntec.com/Android/PrivacyPolicy_en.html (section 1.2).

The E05 FCC applicant is not the same company named in the ZRun privacy statement. This means the ZRun backend may be acting as a delivery intermediary, while the E05 manufacturer is responsible for the firmware image. The public E05 manual/FCC records located so far do not publish a firmware binary or a direct firmware download URL.

This does not replace the APK/API investigation. It establishes the likely responsibility boundary and provides a manufacturer identity for escalation if the ZRun delivery route is broken.


### Firmware download destination inside ZRun — file path traced

The OTA download path is separate from the BLE flashing path:

- The download coroutine `com.zijun.zrun.ui.upgrade.a$d$b.invokeSuspend` performs an HTTP GET through OkHttp and converts the response body to a `java.io.File`.
- On download completion, `a$d.invokeSuspend` logs `升级文件下载成功：<path>` (“upgrade file download succeeded”) and passes the resulting File to `UpgradeViewModel.n1(File)`.
- The OTA staging directory helper `Lzl/m0.d()` uses `Context.getFilesDir()`, appends the directory name `upgrade`, and creates it if missing.
- The staging helper selects `bracelet_ota.ufw` or `bracelet_ui.ufw` inside that directory.
- Therefore the app-private staging targets are:
  - `/data/user/0/com.zijun.zrun/files/upgrade/bracelet_ota.ufw`
  - `/data/user/0/com.zijun.zrun/files/upgrade/bracelet_ui.ufw`

This is a static path trace from the supplied APK, not evidence that either file currently exists on the user's phone. The download coroutine calls the OTA handoff after download completion, so the app may proceed to flashing immediately. The staged file should remain the most direct extraction target if the app's own check/download flow returns an E05 firmware package. Whether `adb shell run-as com.zijun.zrun` can read it depends on the installed app's debuggable flag; that has not been verified.


### Extraction constraints from APK manifest

The analyzed APK declares `allowBackup=true` but has no `android:debuggable` application attribute (therefore the default is non-debuggable). Consequently, `adb shell run-as com.zijun.zrun` is not expected to work on this build. The firmware staging directory is app-private internal storage, not the public Downloads directory. A backup-based extraction may be possible depending on the app's backup rules and Android version, but is not yet verified.

The OTA check itself logs the new-version download URL in the app's logger as `发现新版本（type=...），下载地址：...` (“new version found … download address …”). The bind callback also logs the proprietary serial. Capturing the app's existing logs is therefore the lowest-impact way to obtain both the actual E05 request identity and the returned firmware URL without manually reproducing the API request.


### Non-root extraction path: Android app backup rules

The supplied APK manifest has `android:allowBackup=true`. Its referenced full-backup and Android 12+ data-extraction XML resources are empty root elements with no explicit excludes. This indicates the app's eligible private files (including `files/logs/` and `files/upgrade/`) are not explicitly excluded by the APK's backup rules.

Because the package is non-debuggable, `run-as` is not expected to work. ADB app backup is a potential non-root alternative:

```sh
adb backup -f zrun.ab -noapk com.zijun.zrun
```

If the phone's Android build still permits legacy ADB backup, the resulting archive can contain the app's MMKV preferences and private files. That could provide the already-stored `device_serial_num`, firmware/UI versions, and bind logs without a new BLE session. It could also provide the downloaded `.ufw` after a successful app download. This route is **not yet tested** on the user's Samsung device / Android version.


### New lead: built-in ZRun log export screen — APK static evidence

A fresh inspection of the retained APK (SHA-256 verified against the evidence inventory) found:

- Route: `/app/LogSettingActivity`
- Class: `com.zijun.zrun.ui.mine.log.LogSettingActivity`
- DEX: `classes5.dex`
- Kotlin metadata: `LogSettingActivity.kt`

Generated coroutine/lambda class names within this activity identify operations named:
- `loadLogFiles`
- `shareAllLogFiles`
- `clearAllLogFiles`
- `createNewLogFileOnEnable`

Related strings include `logPath`, `logFileCount=`, `logSwitch:`, and `logs/`. This is direct static evidence that the app has a log-settings activity with a share-all-log-files operation and log-file management. It does not yet prove the exact UI labels, export archive format, or which log categories are included.

This is a better acquisition route than relying on legacy `adb backup`. The next practical step is to use the installed ZRun app's own log settings/share function and inspect the exported files for:
- the bind-confirmation log containing the parsed proprietary serial;
- the OTA check log containing the returned firmware download URL;
- HTTP status/body and request metadata around the OTA check.

Do not select `clearAllLogFiles`. Preserve any exported original archive unchanged and record its SHA-256 before analysis. No app logs or firmware binary have yet been extracted in this session.


### APK teardown follow-up: Log Settings route, manifest reachability, and export semantics

The retained APK was re-hashed in the analysis session; it matches the recorded SHA-256 exactly:
`294d88470b554d5351297777fbfde3112d160c93578d4e3ae3fed39d6f06ccf1`.

Inspected all six DEX files and the packaged `assets/therouter/routeMap.json`. The route map registers:
- `/app/LogSettingActivity` → `com.zijun.zrun.ui.mine.log.LogSettingActivity`
- `/app/UpgradeActivity` → `com.zijun.zrun.ui.upgrade.UpgradeActivity`

The binary Android manifest declares both activities. Neither declaration contains an `android:exported` attribute and neither has an intent filter in the manifest. Their effective exported state is therefore false. The Log Settings screen is not a public Android entry point. The route-map registration alone does not prove that a normal user can reach it from the three visible tabs.

A DEX cross-reference scan found no call from another application class into `LogSettingActivity`; references outside the class are its generated callbacks/lambdas and the route-map registration. The user's screenshots are consistent with the absence of a visible Log Settings entry. The previous instruction to find Log Settings in the app's menus is withdrawn.

The Log Settings activity itself has these code-level behaviors:
- It creates a RecyclerView log-file list and a log-file adapter.
- It reads/writes preference `log_to_file_enabled`.
- Its switch callback enables/disables a `fileLogTree` and logs “日志已关闭” when disabled.
- It has a separate `test_mode` preference.
- A single-file share path creates a FileProvider URI and launches Android's `ACTION_SEND` chooser with MIME `*/*`.
- A separate asynchronous export path invokes `WeChatHelper.exportLogs` and reports `导出 SDK 日志异常` on failure. This is specifically described as SDK-log export in the app's own error string; do not assume it exports the ZRun app's OTA/bind log files.
- A clear-all-log-files operation exists. Do not invoke it.

Manifest analysis confirms LogSettingActivity is non-exported. A normal ADB shell process (uid 2000) generally cannot start non-exported activities; do not recommend `adb shell am start -n ...LogSettingActivity` as a guaranteed method. Root or an in-app navigation call would be required. No root access is assumed.

### Firmware Upgrade screen is the visible, supported entry point

The user's Settings screenshot visibly exposes **Firmware Upgrade**. The APK route map registers `/app/UpgradeActivity`, and the manifest declares `com.zijun.zrun.ui.upgrade.UpgradeActivity`. Its initialization reads:
- MMKV `device_mac`
- MMKV `device_firmware_version`

It then obtains the upgrade ViewModel and initializes the OTA state. It also reads optional intent extras `auto_upgrade_url`, `auto_ota_type`, and `auto_continue_rescue`. The default OTA type string used in this activity is `OTA`.

This confirms that the visible Firmware Upgrade row is the appropriate user-facing entry point to exercise the OTA check. It does not prove that a firmware download is currently available or that the backend will return a usable URL. If the user opens Firmware Upgrade and initiates a check, preserve the screen/result and app logs; do not proceed to a firmware write/flash operation.

### Package inventory recheck

The APK archive was enumerated for OTA/firmware-like filenames. It contains `assets/qxOtaConfig.json`, `libjl_ota_auth.so`, and other vendor libraries, but no `.ufw`, `.fw`, or firmware image file. The bundled OTA JSON is a serial-remapping configuration, not the firmware binary.


### Correction to log-upload interpretation after cross-reference

The string `uploadLogFile` is not a ZRun OTA-log uploader. Its method owner is `com.baidu.navisdk.debug.SDKDebugFileUtil` in `classes2.dex`, with signature `uploadLogFile(int, boolean, boolean, long)`. It belongs to the embedded Baidu navigation SDK. Do not use this symbol as evidence that ZRun can upload OTA logs to its server.

The hidden Log Settings activity does have app log-file list/share functionality, but its all-log export coroutine calls `WeChatHelper.exportLogs` and labels failures as SDK-log export (`导出 SDK 日志异常`). This means the bulk export path is not yet proven to include ZRun's own OTA/bind log tree. The activity's single-file sharing code uses FileProvider and could be useful if its file list contains the app's fileLogTree output, but its reachability is unresolved because the activity is non-exported and has no visible navigation reference.

The prior statement that the app's uploadLogFile routine was a promising way to retrieve the OTA URL is withdrawn.


### Live E05 updater screen confirmed — user screenshot, 2026-11-30

The user opened Settings → Firmware Upgrade in the installed ZRun app and supplied a screenshot of the live screen. It displays:
- Current version: `11.1.0.9`
- MAC address: `46:80:00:03:45:71`
- Action button: `Check for new versions`

The MAC exactly matches the badge address recorded above. This confirms the visible Firmware Upgrade activity is bound to the expected E05 device and has loaded its current firmware version. The screen is idle before the OTA check; no server response or download URL has yet been observed.

Next controlled step: user taps **Check for new versions** only, then captures the resulting screen. This is an OTA version check, not approval to install. Do not proceed with any installation or BLE firmware-write operation. Capture any displayed response/error exactly.


### Live OTA check result — user screenshot, 2026-11-30

After tapping **Check for new versions** on the confirmed E05 Firmware Upgrade screen, the app displayed a modal titled `Tips` with the exact message:

`Already the latest version`

The underlying screen still identifies current firmware `11.1.0.9` and MAC `46:80:00:03:45:71`.

This establishes that the user-triggered check completed far enough for the app to display its no-update result. It is stronger evidence than the earlier idle screen, but it does **not by itself** prove:
- the exact HTTP request URL or response body;
- whether the server returned an explicit no-update status versus the app deciding locally from returned metadata;
- whether a different firmware channel/model identifier exists for this hardware;
- whether an older/current firmware package is available through another endpoint.

No download URL or firmware binary was displayed. Do not describe this as firmware acquired or as proof that the backend has no E05 firmware at all.

Next static-analysis target: trace the exact branch that emits `Already the latest version` in the OTA response handler, identify its response fields/status conditions, and map the response model to the request parameters. Then identify a way to capture the live request/response from the user's app (e.g. app logging, Android network capture where TLS pinning permits, or a controlled proxy test) without changing firmware or starting an update.


### Android runtime test-environment feasibility check — 2026-11-30

User requested a working Android environment, installation of the supplied ZRun APK, and runtime testing rather than further repeated phone screenshots.

The current analysis container was checked directly:
- Host: Debian GNU/Linux 13, x86_64.
- Supplied APK exists at `/mnt/data/com.zijun.zrun_2.9.9.apk`.
- APK SHA-256 verified: `294d88470b554d5351297777fbfde3112d160c93578d4e3ae3fed39d6f06ccf1`.
- APK size: 345.77 MiB.
- Contains six DEX files and a binary Android manifest.
- No `adb`, Android emulator, `sdkmanager`, `avdmanager`, `aapt`, `apkanalyzer`, Docker, Podman, or QEMU binary is installed.
- No Android SDK environment variables are configured.
- Attempt to reach Google's Android SDK repository failed at DNS resolution (`Could not resolve host: dl.google.com`).

Conclusion: this execution container currently cannot install or launch an Android emulator, and cannot fetch Android SDK/emulator packages because outbound DNS/network access is unavailable. No APK installation or runtime test has been performed. Do not claim otherwise.

Next viable execution environment must be a Linux VM/host with internet access and hardware virtualization (KVM) or a hosted Android device/emulator service. Install Android command-line tools, platform-tools, an emulator image matching the phone's Android API level, and use `adb install -r` to install this exact APK. The app's BLE-dependent E05 screens may require a physical Android device with BLE; an emulator can test app startup, navigation, OTA HTTP request construction, response handling, and TLS behavior only if its networking/security environment permits. Do not connect or flash firmware during these tests.

The immediate test target is to instrument the OTA check request/response and identify the exact branch that displays `Already the latest version`. A runtime emulator alone does not provide the badge's proprietary bind response or real device serial; those values must be supplied from the app state or captured on a physical device.


### Cloud Android test bench assessment — 2026-11-30

The conversation execution container was checked for `adb`, `emulator`, `sdkmanager`, `avdmanager`, Docker, Podman, `apktool`, `jadx`, and Android SDK environment variables. None of the Android runtime/SDK/container tools are installed. Java is present. The container has no configured Android SDK.

The exact retained APK remains present at `/mnt/data/com.zijun.zrun_2.9.9.apk` in the analysis session and was re-hashed:
- Size: 345.77 MiB
- SHA-256: `294d88470b554d5351297777fbfde3112d160c93578d4e3ae3fed39d6f06ccf1`
- DEX inventory: `classes.dex` through `classes6.dex`

A cloud runner route was assessed: GitHub Actions Linux hosted runners can be used to provision an Android SDK/emulator workflow. However, the exact APK must be made available to the runner. The GitHub connector available in this session can create/update repository text files and inspect workflow runs/artifacts, but exposes no release-asset upload or workflow-dispatch action. The APK is not committed to the repository due to its size, and the current conversation container has no direct network access for pushing the binary to an external upload endpoint.

Public web lookup found a third-party page listing ZRun 2.9.9 dated 2026-11-29 with a listed package size of 319.58 MB, but its Android download link is struck through / unavailable in the page content. This is not a verified direct binary source and cannot be substituted for the user's exact APK. The supplied APK size differs from that listing, so do not assume they are byte-identical.

**Conclusion:** A GitHub Actions emulator is a viable cloud runtime architecture, but no Android emulator has yet been provisioned or APK installed. The remaining blocker is securely transferring the exact 345.77 MiB APK to the cloud runner (or locating a direct public URL whose downloaded file SHA-256 matches the recorded hash). Do not claim the cloud runtime is running. Do not ask the user to create a local VM.

### GitHub Android emulator — runtime workflow upgraded — 2026-11-30

The GitHub Actions workflow `.github/workflows/android-ota-investigation.yml` has been extended after successful Run #8:

- It now launches the installed ZRun package through its launcher intent.
- It waits 45 seconds for startup and captures the post-launch activity/window state.
- It captures a screenshot and Android UI hierarchy XML.
- It captures logcat from a clean buffer after launch.
- It records whether Android `run-as` can access the package (without modifying app data).
- It inventories externally accessible app/download files and filters candidate firmware/upgrade filenames.
- All collected evidence is uploaded with the existing workflow artifact.

The change is committed as `27afeeffbd457bd65e1315cc4155e1a4483873d4`.

**Status boundary:** this is a workflow change only. It has not yet been dispatched or executed. It does not yet capture the E05-specific BLE bind response, and it does not initiate the Firmware Upgrade check. The emulator has no connected E05. It must not be described as having retrieved firmware or proven the vendor's live OTA response.

### What the emulator can establish about the manufacturer OTA service

The emulator can run the exact ZRun APK and record app-side logs and visible behavior. If the app performs an OTA check with sufficient device state, the run may expose the request/response behavior or a logged download URL. Without the E05's proprietary bind-confirmation values, however, the app's OTA preflight may stop before sending the request: the APK requires the stored integer `device_serial_num`, firmware version, and UI version populated from the proprietary 0x61 bind response.

The existing static trace already establishes the request skeleton:
- POST to the APK-constructed `https://www.zgntec.com/hy-cloud/app//upgrade` path.
- JSON keys: `model`, `type`, `version`, `appversion`.
- `type=OTA`; `appversion=2.9.9`.
- `model` is derived from the stored serial and OTA resolver, not necessarily the literal BLE name `E05`.
- The response model includes `downloadUrl` / `download_address` fields.
- The download path uses HTTP GET and stages the result as `bracelet_ota.ufw` or `bracelet_ui.ufw` under the app-private `files/upgrade` directory.

The direct HTTP tests previously performed were rejected by the server. They must not be repeated unchanged. The next useful evidence is the app's own runtime request and response, including any global OkHttp interceptor headers and the exact server response fields that lead to the UI message `Already the latest version`.

No firmware URL or firmware binary has been obtained. The emulator run is intended to reduce uncertainty about app startup and runtime logging; it cannot substitute for the actual E05 bind values.


### GitHub Actions emulator Run #9 — 2026-11-30

Run #9 (46526886217, commit 5db69d00af9b02690a80500d486e44ed596ed053) completed with a failed job after the Android 15 emulator reported sys.boot_completed=1.

Verified step results:
- SDK preparation and Android 15 x86_64 system-image installation: passed.
- Exact ZRun APK download and SHA-256 verification: passed.
- Android emulator creation and boot: passed. The runner had no KVM access and used QEMU TCG software emulation.
- ZRun APK installation: failed.
- ZRun launch/runtime capture: skipped because installation failed.
- Artifact upload: passed.

The exact install error was:

```text
Performing Streamed Install
adb: failed to install artifacts/zrun.apk:
cmd: Failure calling service package: Broken pipe (32)
```

The APK in the artifact is 362,567,428 bytes and is the exact retained binary. The uploaded artifact is e05-android-emulator-results, artifact ID 15429678388, SHA-256 a1e448eee539fee31d90c1001ba63babcaec34bc413f1028a89db0288a563089. Its contents are the APK plus three empty external-storage inventory files. No ZRun runtime logs, screenshot, app-private files, or firmware binary were captured. The empty inventory files are not evidence that no firmware exists in app-private storage.

Run #9 therefore establishes that the emulator can boot and the APK can be delivered to the runner, but it does not establish that ZRun installs, launches, or reaches its OTA check. No firmware URL or firmware image was acquired.

### Run #9 installation failure — recovery change

The install error occurred after boot, at the Android PackageManager service boundary. The run did not capture enough guest-side diagnostics to determine whether PackageManager had crashed, the guest was resource constrained, or streamed installation failed for another reason. Do not state a definitive root cause.

The workflow was updated in commit 9c13966c251cbffb4ed2ea89b613f6b1b9a0a458 to:
- record PackageManager service status, Android version, and /data free space before installation;
- wait 45 seconds after the slow TCG boot;
- attempt installation using adb install --no-streaming -r;
- if that fails, preserve PackageManager/service/storage/logcat/emulator diagnostics, reboot Android, wait for full boot, and retry once;
- record the installed package version if successful.

This is a targeted recovery for the observed PackageManager broken-pipe failure. The new run must confirm whether it resolves the install issue. It still does not connect to the E05 or trigger a firmware update.


### GitHub Actions Android emulator Run #10 — installation and startup capture — 2026-11-30

Run #10 (46529097485), commit `9c13966c251cbffb4ed2ea89b613f6b1b9a0a458`, completed with job conclusion `success`.

Verified:
- Android 15 x86_64 emulator booted successfully under QEMU TCG software emulation.
- Exact retained ZRun APK was pushed and installed successfully using non-streamed ADB installation.
- Installed package reports `com.zijun.zrun`, versionName `2.9.9`, versionCode `2026112019`; APK size 362,567,428 bytes.
- The launcher intent started ZRun far enough to display its initial welcome/consent screen.
- The captured screenshot and UI hierarchy show an Android system dialog: `Digital Wellbeing isn't responding`. The ZRun welcome screen is visible behind the dialog, with the consent text and Cancel/Agree controls. The automated run did not dismiss the dialog or accept consent.
- The logcat includes ZRun Bluetooth initialization messages indicating no GATT connection / Bluetooth not connected. No E05 was connected to this emulator.
- The emulator reported no active network connection in the captured app-start window. No OTA check was initiated.
- `run-as com.zijun.zrun` returned `package not debuggable`; app-private internal storage remains inaccessible through this route.
- External app storage and Downloads inventories were empty; no OTA candidate files were found there. This says nothing about private internal app storage.
- Artifact `e05-android-emulator-results`, ID `15433311982`, uploaded successfully. ZIP SHA-256: `1321bd755ede06e1573b0a138b125f23a56db3ffdc76fe4a9832fd112d8498b3`. Artifact expires 2026-12-14.

### Run #10 interpretation and next step

Run #10 proves that the exact APK installs and reaches its first-run consent screen in the emulator. It does not prove the app can complete startup in this slow TCG environment, reach its normal tabs, bind to the E05, perform an OTA check, or download firmware. The Digital Wellbeing ANR dialog is a guest-emulator/system responsiveness issue observed during this run; it is not evidence that ZRun itself crashed.

The APK was also re-enumerated directly from the Run #10 artifact:
- 7,331 ZIP entries.
- 404,074,271 bytes total uncompressed entry data.
- Largest entries are native application libraries for video/audio processing, Baidu navigation/maps, and SparkChain, plus fonts, speech assets, DEX files, and map resources.
- No archive entry has a firmware package filename/extension such as `.ufw`, `.fw`, or a firmware image `.bin`. The known `assets/qxOtaConfig.json` is a small serial-remapping configuration, and `libjl_ota_auth.so` is a native library, not a standalone firmware image.
- This inventory provides a concrete explanation for much of the APK's large size. It does not mathematically exclude opaque firmware bytes embedded inside a native library or resource blob, but no such payload has been identified.

Next execution target is the user's Ubuntu desktop with KVM acceleration, where ZRun can be launched without the extreme TCG slowdown. The emulator should be given working network access and the first-run consent handled. This can advance static/runtime OTA investigation, but a real E05 BLE bind response still requires the physical badge. No firmware URL or firmware binary was obtained in Run #10.


## USB storage and existing Bluetooth snoop (2026-11-30)

The existing `/tmp/e05-bind.snoop` was decoded offline. It shows E05 advertising, connection and GATT discovery, including discovery of the proprietary FD00 service, but no app-level bind exchange, proprietary command/data payload, OTA exchange, or firmware readback. The capture is mixed host traffic and is not a complete OTA session; its original file was not committed because it contains Bluetooth bonding/security material.

USB enumeration exposed a Jieli composite device with mass-storage, USB Audio 1.0, and HID interfaces. The SCSI disk identifies as `BR35 UDISK`, 1.51 MiB, FAT. The host mounted it read-only and removed the mount when the USB device disconnected 7–9 seconds after enumeration. The user observed the drive disappearing when the screen sleeps and staying accessible while tapping the bottom button to keep the screen awake; sleep is the likely trigger, though the exact device mechanism is not confirmed. Some connect attempts also logged USB descriptor error `-71`.

A read-only file-level copy contained six user-uploaded 368 × 368 JPEG/Motion-JPEG AVI display assets (1,415,007 bytes total). These are user media, not firmware. No raw disk image was obtained because `/dev/sdk` was not accessible in the analysis environment. See [USB observations](usb-storage-observations.md). Firmware remains unobtained.


## 2026-11-30 Android 17 Bluetooth capture — decoded btsnooz evidence

See [full capture analysis](ble-capture-analysis-2026-11-30.md). The key correction is that the uploaded Android bug report did contain a `BTSNOOP_LOG_SUMMARY` block. It was embedded in `dumpstate.txt` as btsnooz v2 rather than supplied as a standalone snoop file. It has now been extracted into standard btsnoop format.

Confirmed from the report and decoded capture:

- Phone: `SM-S938U`, Android 17 / SDK 37, build `CP2A.260605.016.S938USQSEDZK6`.
- Bluetooth properties: `persist.bluetooth.btsnooplogmode=full` and `persist.bluetooth.btsnoopsocket.enabled=true`.
- HCI capture: 6,990 records (2,631 commands, 4,303 events, 56 ACL packets).
- Four successful LE Enhanced Connection Complete events; three target the previously recorded E05 BLE address `46:80:00:03:45:71`.
- All 56 ACL packets use L2CAP CID `0x0006` (SMP); no ATT packets / CID `0x0004` were present. This capture therefore does not contain the GATT characteristic traffic needed to identify the proprietary application protocol.
- The kernel registers an E05 Bluetooth HID v1.01 input device with HID identity `05AC:022C` and Bluetooth address `8c:c5:d0:69:9f:b3`. This address differs from the BLE scan address; their relationship is not yet proven.
- Nobita's local socket connection to `127.0.0.1:8872` returned `ECONNREFUSED` even though the bug report records the snoop socket property as enabled. The reason for the missing listener is unresolved.

The report ZIP and decoded capture are not committed because Bluetooth captures may contain pairing/security material. Their hashes and provenance are in the capture-analysis document. Earlier statements that no HCI capture was present in the report are superseded by this extraction.


## 2026-12-01 — ZRun media transfer paths recovered from the retained APK

The retained ZRun 2.9.9 APK was inspected at the DEX method/code level. These are E05-app findings, not inferences from the E87 badge.

### Photo path

- ZRun's photo manager method hm/k.R creates a TransferTask through ql/f0.q.
- ql/f0.q obtains the active RcspOpImpl through the app's WatchManager, selects the current target SDCardBean from FileBrowseManager.getOnlineDev() / DeviceChoseUtil.getTargetDev(), and sets TransferTask.Param.devHandler.
- The APK's TransferTask.Param defaults are appHasCrc16=true, useFlash=false, and outputDirPath=null. The photo manager sets the storage handler and passes the local file path to the task.
- The embedded task sends a DeviceExtendParamCmd.FileTransferParam query, computes CRC16, starts the large-file transfer, handles device name and offset/buffer requests, returns data chunks, and completes or cancels the transfer. The DEX directly references StartLargeFileTransferCmd, LargeFileTransferGetNameCmd, LargeFileTransferOpCmd, StopLargeFileTransferCmd, and CancelLargeFileTransferCmd.
- This establishes the photo upload protocol family and task sequence. It does not by itself prove that the newer public JieLi SDK binary is wire-compatible with the older SDK embedded in ZRun.

### GIF / video-dial path

- ZRun's video-dial coroutine calls DialTool.sendVideoFile and then starts the Qix UpdateManager transfer flow. This is distinct from the JieLi TransferTask photo path.
- The device media recovered from the USB volume consists of 368 × 368 MJPEG AVI files (12 fps for animated files; one slideshow file at 1 fps). The ZRun APK contains GIF/video conversion and video-dial handling code; the observed USB AVI format is consistent with that output.
- The Qix BTCommandManager constants in the E05 APK include the frame marker 0x9E, set-send-file-type command 0xDC, video-dial query 0x49, picture-size query 0xDA, and OTA/update command IDs 0xC0 through 0xC5.
- The E05 APK's ConstantsUUID class defines service c2e6fd00-e966-1000-8000-bef9c223df6a, notify characteristic c2e6fd01-e966-1000-8000-bef9c223df6a, write characteristic c2e6fd02-e966-1000-8000-bef9c223df6a, control-point characteristic c2e6fd03-e966-1000-8000-bef9c223df6a, and camera fast-write/notify characteristics FD04/FD05. The previously captured FD03 read was not the ordinary bulk-data write channel.

### Clean-app implementation added

- The build fetches pinned official JieLi RCSP SDK V4.2.0, its decryption AAR, and the official `jl_bt_ota` AAR from the JieLi repository at commit `6293873b641ffd8d461773873ecedef1a9d9038d`.
- Still-photo upload is implemented through `FileOpImpl.createBigFile`, with the image normalized to 368 × 368 JPEG. It is not yet hardware-verified on E05.
- GIF conversion and Qix A2D transfer are implemented. GIF frames are rendered to 368 × 368 JPEG at 12 fps, muxed into MJPEG AVI, prefixed with the 8-byte `0V` video header, and wrapped in the 27-byte Qix file header. The file-length field at bytes 13–16 is little-endian; CRC16-Modbus is stored at bytes 25–26.
- The Qix A2D transfer implementation reproduces the recovered `0xC0` start, `0xC2` data, `0xC4` cancel commands and `0xC5` window, `0xC3` offset acknowledgement, and `0xC1` result responses. Outgoing frames are split into sequential 20-byte BLE writes and reassembled from notifications.
- The retained APK's `assets/qxOtaConfig.json` is included as a fallback. The app attempts the original public config URL first, resolves `cur_serial` + `update_mode=1` to the last matching `new_serial`, and reproduces the ZRun 2.9.9 POST fields (`model`, `type=OTA`, `version`, `appversion=2.9.9`) at the original update endpoint.
- A Qix bind request (`0x60`) and `0x61` response parser were added. The parser now uses DEX-derived fields: firmware ASCII bytes 4–13, platform byte 14, serial bytes 15–16 little-endian for pact >=26, function-config-2 bytes 25–32, and UI-version ASCII bytes 29–32 for pact >=29. The bit-37 interpretation still needs comparison with a real E05 response.
- Firmware download and export are implemented. The HTTP recorder stores the config fetch, OTA check request/response, firmware URL, response metadata, byte count and SHA-256; it does not duplicate the binary firmware body into the JSON log.
- An earlier draft exposed confirmation-gated flashing and incorrectly reused the Qix C0–C5 video-dial transfer manager for one firmware branch. DEX inspection showed C0–C5 is media transfer only; that firmware path was removed and the flash button is now disabled. The original E05 updater uses Qix `OTAManager` over JieLi `BluetoothOTAManager`; the clean transport bridge remains unverified.
- These paths compile, but hardware operation remains unverified. Confirm bind-response parsing, OTA model resolution, firmware package format, media upload results, and actual update completion on the physical E05 before treating the app as a proven replacement for ZRun.
- Traffic capture records this app's GATT writes and notifications plus OTA HTTP transactions. It does not capture the separate ZRun app's traffic or raw Bluetooth link-layer frames.


## 2026-12-01 implementation correction — DEX-level protocol details

This section supersedes earlier provisional descriptions where the current implementation has since been corrected.

### Qix video-dial transfer (GIF/media only)

The original Qix `UpdateManager` methods in the retained ZRun DEX establish these details:

- `getFlagStatus(boolean)` sets the 4-bit sequence in bits 3–6, the single-frame marker in bit 7, and fixed low bits `0x03`. The clean app now emits `(sequence << 3) | (singlePacket ? 0x80 : 0) | 0x03`.
- The 27-byte update header stores the data length at bytes 13–16. ZRun's `TypeConversion.bytes2Int` is little-endian; the clean app now writes this field little-endian.
- C5 / `responseUpdateRequest` requires a 9-byte payload: result byte `1`, then 32-bit little-endian send window and offset.
- C3 / `responseUpdateData` requires a 5-byte payload: result byte `0`, then 32-bit little-endian acknowledged offset.
- C1 / `responseUpdateResult` requires a one-byte payload; result `0` means completion.
- C2 data payloads contain 32-bit little-endian chunk length, 32-bit little-endian offset, and the data bytes. C4 is the cancel command.

The clean app's GIF transfer state machine was corrected to these response sizes, result values, endianness, and flags. This sequence is the Qix video-dial media-transfer protocol. It is **not** evidence of a firmware-flashing protocol.

### Qix bind response and OTA model resolution

The bind parser in the original APK establishes these offsets for the newer pact layouts:

- byte 0: bind state;
- bytes 1–3: pact version ASCII;
- bytes 4–13: firmware version ASCII;
- byte 14: platform;
- bytes 15–16: serial number, little-endian for pact values >=26;
- bytes 25–32: function-config-2 field;
- bytes 29–32: UI-version ASCII for pact values >=29.

The clean app now uses those DEX-derived offsets. Its bit-37 display is interpreted as bit 37 of the eight-byte function-config-2 field (byte index 4, bit 5, under the little-endian interpretation). This still requires comparison with a real E05 0x61 response before it can be used to select any firmware transport.

The model remapping data class in the APK has the fields `curSerial`, `newSerial`, `updateMode`, and `version`. The resolver method used for OTA model selection matches `curSerial` against the device serial and `updateMode` against `"1"`, then returns `newSerial` (last matching item wins). The bundled JSON represents these fields as `cur_serial`, `new_serial`, `update_mode`, and `version`. The `version` field is not the second argument to this model resolver.

### OTA check/download and flashing boundary

- The clean app uses the bundled `qxOtaConfig.json` as fallback, maps the serial using `cur_serial + update_mode=1 -> new_serial`, and reproduces the observed POST body keys `model`, `type=OTA`, `version`, and `appversion=2.9.9` at the original ZRun endpoint.
- HTTP config fetch, OTA check request/response, firmware download URL, final redirect URL, response headers/status, file size, and SHA-256 are recorded. The downloaded binary can be exported separately from the JSON traffic log.
- The current app intentionally disables firmware flashing. The retained APK contains a separate JieLi OTA command/transport family (`CMD_OTA_*`, `BleUpgradeChannel`, and the OTA manager), but the clean app's JieLi transport bridge and firmware package compatibility have not been verified on the physical E05.
- The Qix C0–C5 transfer manager is retained only for video-dial media upload. It must not be selected as a firmware update transport.

No live E05 bind response, successful OTA server response, firmware URL, firmware binary, or firmware flash has yet been verified. CI success only proves that the APK compiles and passes the configured static permission checks.


### Qix OTA manager bridge correction

Further DEX inspection established that the E05 updater uses `com.qix.library.ota.OTAManager`, which subclasses JieLi `BluetoothOTAManager`. Its constructor configures priority 0, reconnect disabled, authentication enabled, MTU 20, no MTU renegotiation, no JL-server mode, and a 5-second RCSP authentication timeout. It routes OTA bytes through Qix `BluetoothHelper.writeDataToDevice`.

The clean app's `E05JieliOtaManager` now mirrors the recovered configuration. Its transport adapter routes data through `RCSPController.sendDataToDevice` instead of the original Qix helper; that equivalence has not been tested on the physical E05. The old `startQixFirmwareUpdate` implementation that reused the video-dial C0–C5 media protocol for firmware has been removed. Firmware flashing remains disabled.
