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

### APK observations recorded during analysis

The available APK contains OTA-related classes/strings including:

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

The response model was reported to contain a firmware address field named `download_address`. The precise JSON response and server contract have not yet been captured.

The APK includes a base URL string `https://www.zgntec.com/hy-cloud/app/` and a path string `/upgrade`. A previous analysis reported that the app combines these strings. The resulting double slash was tested and rejected by the server. Do not assume the literal concatenation is the final on-wire URL until the HTTP helper has been traced.

The APK also contains the file preview URL:
`https://admin.zgntec.com/api/v1/common/file/preview?adaptNum=`
The server response without a parameter stated that `AdaptNum` is required. This endpoint is not established as the firmware-check endpoint.

### Vendor domain and HTTP behavior observed from the user's Mac

- `zgntec.com`, `www.zgntec.com`, and `admin.zgntec.com` resolved to `43.138.245.26` in DNS output supplied on 2026-11-30.
- WHOIS output supplied by the user showed DNSPod registrar and nameservers `carina.dnspod.net` and `cashews.dnspod.net`.
- These observations establish DNS resolution and server reachability from the user's Mac at that time; they do not establish that any particular API route is valid.

## HTTP test results

See [HTTP test log](../tests/http-test-log.md). Observed responses:

- GET single-slash route: HTTP 404.
- GET single-slash route with four query parameters: HTTP 404.
- POST JSON to single-slash route: HTTP 404.
- POST JSON to double-slash route: HTTP 200 with body `非法请求：/hy-cloud/app//upgrade` (“Illegal request: /hy-cloud/app//upgrade”).

An HTTP 200 with an explicit illegal-request body is a rejected request, not a successful API response.

## Unresolved questions

1. What is the exact HTTP method, final URL after normalization, and body serialization used by the APK's network helper?
2. What exact value does `model` contain for the E05? The BLE advertising name `E05` is not proof that this is the server model code.
3. What is the role of the adaptation number in the E05 update flow? Is it a required input to the upgrade check, a preceding metadata lookup, or both?
4. Are authentication, app/device headers, signatures, or additional fields required?
5. Does the response schema expose `download_address` for the E05 OTA type?
6. Does the OTA file use `.ufw` for this device family, or another format?

## Important corrections to earlier working assumptions

- The single-slash route, four-field GET, four-field POST, and double-slash POST have all failed. Do not retry them unchanged.
- The four fields `model`, `type`, `version`, and `appversion` were identified in the APK, but their presence alone does not prove a complete request.
- `E05` was used as a provisional model value in manual tests; it is not confirmed as the vendor's model/adaptation identifier.
- The earlier claim that the APK's exact request was reproduced is too strong. The final network helper behavior and all required headers/fields have not been fully verified.
- The newer installed build `2026112114` has not been obtained or analyzed. The project will proceed with the existing APK; obtaining another app build is not a prerequisite imposed on the user.

## Definition of success

A successful acquisition requires all of the following:

1. A vendor response that is semantically a successful upgrade-check response.
2. A returned firmware download URL attributable to the E05 and the target firmware version.
3. Successful retrieval of the binary.
4. Recorded file size, SHA-256, and file identification.
5. Evidence that the file is the OTA firmware rather than UI resources or an unrelated package.

Firmware is not considered acquired until these criteria are met.
