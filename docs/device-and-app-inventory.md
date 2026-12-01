# Device and app inventory

## Badge

| Property | Value | Provenance / qualification |
|---|---|---|
| Advertising name | `E05` | User-supplied BLE scan |
| BLE address | `46:80:00:03:45:71` | User-supplied BLE scan |
| RSSI | approximately -74 dBm | User-supplied BLE scan; measurement is environment-dependent |
| Advertising interval | approximately 99 ms | User-supplied BLE scan |
| Advertised firmware | `V11.1.0.9_260713` | User-supplied device information |
| Manufacturer | QiXiang | User-supplied device information |
| Generic model | `hid_mouse` | Generic Device Information value; not necessarily vendor model |
| Generic serial | `000000` | Generic Device Information value; likely placeholder, not proven unique serial |
| Proprietary service | `C2E6FD00-E966-1000-8000-BEF9C223DF6A` | User-supplied BLE inspection |
| Characteristic response | `9E 3B F2 49 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00` | User-supplied BLE inspection; characteristic UUID should be recorded alongside in future evidence |

## ZRun application

| Property | Value |
|---|---|
| Installed version | `2.9.9` |
| Installed build identifier | `2026112114` |
| Available APK version | `2.9.9` |
| Available APK build identifier | `2026112019` |
| Available APK path at analysis time | `/mnt/data/com.zijun.zrun_2.9.9.apk` |
| Available APK size | approximately 346 MiB |

The installed app and analyzed APK are different builds. Results derived from the APK apply to build `2026112019` unless independently confirmed against the installed build.

## APK analysis environment

- Six DEX files were extracted to `/tmp/zrun_dex/classes.dex` through `classes6.dex`.
- Java was available.
- JADX, apktool, baksmali, dexdump, d8, smali, androguard, and lief were not installed in the analysis environment at the time.
- An attempt to install androguard failed because the analysis environment could not resolve external package hosts.
- Relevant DEX strings and class names were recovered with local string inspection. Full annotation/method mapping remains a work item.

## Firmware artifact status

No firmware binary has been downloaded or verified. The available APK did not contain an identified E05 firmware image.


## E05 regulatory identity (public FCC record)

- FCC ID: `2BTHH-E05`
- Product: Electronic Badge, model E05
- Applicant / manufacturer: Shenzhen Leyouzhichuang Technology Co., Ltd.
- FCC grant date: 2026-07-22
- FCC exhibits include internal photos, BLE test report, BT test reports, and user manuals.
- Public record: https://fccid.io/2BTHH-E05

This independently confirms the E05 product identity and manufacturer. It does not identify the firmware image or the OTA adaptation number.

## OTA serial provenance in ZRun APK build 2026112019

Static DEX cross-reference shows the app persists OTA preflight values after the proprietary `0x61` bind-confirmation response:

- `device_serial_num` from `BindResponse.getSerialNumber()`
- `device_firmware_version` from `BindResponse.getFirmwaVersion()`
- `device_ui_version` from `BindResponse.getUiVersion()`
- `device_mac` from the Bluetooth device address

The corresponding callback is `com.qix.library.orchestration.BindListener.onBindConfirmed`, implemented by the app's `ZrBindListener` class. The response object is constructed by `com.qix.library.command.ReceiveCommandParse.bindResponseParse(byte[])`.

The generic Device Information serial `000000` is not the value the OTA checker reads. The actual proprietary bind response payload has not been captured in the supplied evidence, so the E05 adaptation serial remains unknown.


## Android host used for the 2026-11-30 Bluetooth capture

| Property | Value |
|---|---|
| Device model | `SM-S938U` |
| Android release | 17 |
| SDK | 37 |
| Build | `CP2A.260605.016.S938USQSEDZK6` |
| Build fingerprint | `samsung/pa3qsqw/pa3q:17/CP2A.260605.016/S938USQSEDZK6_OYNEDZK6:user/release-keys` |

The handset serial number is intentionally excluded from this public inventory.

## Additional Bluetooth identities observed in the Android bug report

- BLE scan address already recorded for E05: `46:80:00:03:45:71`; the decoded HCI capture records three successful LE enhanced connections to this address.
- Additional LE peer address in one successful connection: `46:82:00:03:45:fe`; relationship to E05 is unknown.
- Android kernel HID input identity: `05AC:022C`, HID v1.01, input device name `E05`, address `8c:c5:d0:69:9f:b3`.
- The BLE and HID addresses are different. They are recorded as separate interfaces/identities until a capture or device trace proves their relationship.
- The HCI capture has no ATT/GATT packets; it cannot currently be used to infer proprietary GATT characteristic traffic.
