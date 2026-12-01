# E05 USB and existing snoop observations

Updated: 2026-11-30

## Summary

No E05 firmware image was obtained. USB exposes a small FAT storage volume containing user-uploaded display media. The user observed that it disconnects when the badge screen sleeps and stays accessible while the bottom button is tapped to keep the screen awake. This is consistent with the device disabling its USB storage interface during sleep, though the logs do not prove the firmware mechanism.

## Existing Bluetooth snoop

The existing `/tmp/e05-bind.snoop` was inspected offline with BlueZ `btmon`:

- BTSnoop version 1, Linux Bluetooth monitor datalink, 74,377 bytes, 1,285 records.
- The capture includes E05 advertising, LE connection/encryption setup, GATT discovery, routine Device Information reads, and notification configuration.
- It discovers the proprietary `C2E6FD00-E966-1000-8000-BEF9C223DF6A` service, but shows no application-level bind exchange, OTA command/data exchange, proprietary characteristic payload, firmware notifications, or firmware readback.
- This is a mixed Bluetooth host capture, not a complete OTA session. It does not establish that firmware readback is impossible.
- The original capture was not added to the repository because it contains Bluetooth bonding/security material. Only these findings are recorded.

## USB enumeration and disconnect behavior

Kernel and udisks logs show the device as:

- VID:PID `0e46:4b55` (kernel decimal vendor ID 3654, product ID 0x4b55).
- Manufacturer/product: Jieli Technology, “USB Composite Device”.
- Interfaces: USB mass storage, USB Audio 1.0 playback/capture, and HID.
- SCSI identity: `BR35 UDISK`, 1.00.
- Capacity: 3,088 sectors × 512 bytes = 1,581,056 bytes (about 1.51 MiB), formatted as FAT.

The host enumerated the same USB identity multiple times, created `/dev/sdk`, and udisks mounted it at `/media/cyrus/5CED-8325`. On observed copies the mount was read-only. Kernel logs then recorded USB disconnects roughly 7–9 seconds after enumeration; udisks removed the mount because the block device no longer existed. Several enumerations also reported descriptor read error `-71`. The available logs cannot distinguish a device reset from a USB signaling/contact issue. Audio URB errors occurred after disconnect and are consequences of the device disappearing, not evidence of an audio-setting change.

The user observed that the drive disappeared when the screen turned off and remained accessible while tapping the bottom button to keep the screen awake. This correlates with the logged disconnects and points to device sleep behavior as the likely trigger. This remains an inference from timing and user observation.

## Read-only volume contents

A read-only file-level copy was made from the mounted FAT volume to the temporary path `/tmp/e05-br35-udisk-files`. It contains six user-uploaded display assets, not firmware:

| File | Size | Identification |
|---|---:|---|
| `BAG/f_1796020165.jpg` | 29,734 bytes | JPEG, 368 × 368 |
| `BAG/f_1796020388.jpg` | 20,007 bytes | JPEG, 368 × 368 |
| `BAG/gif_1796017694_push.avi` | 393,160 bytes | AVI, Motion JPEG, 368 × 368, 12 fps |
| `BAG/gif_1796018783_push.avi` | 545,158 bytes | AVI, Motion JPEG, 368 × 368, 12 fps |
| `BAG/gif_1796019703_push.avi` | 332,934 bytes | AVI, Motion JPEG, 368 × 368, 12 fps |
| `BAG/slideshow_1796020221_push.avi` | 94,014 bytes | AVI, Motion JPEG, 368 × 368, 1 fps |

Total file data: 1,415,007 bytes. The user confirmed these are media they uploaded to display. They are not firmware and were not committed to the repository.

A raw sector image was not obtained: the analysis environment could observe the host mount and read its files, but `/dev/sdk` was not accessible inside the execution environment. The file-level copy therefore must not be described as a complete disk image.

## Acquisition implications

- USB mass storage is a user-media path, not evidence of firmware readback.
- Keep the display awake during any future read-only examination to avoid the observed sleep-related disconnect.
- No USB writes, filesystem repair, BLE writes, OTA transfer, or flashing were performed during this pass.
- Firmware remains unobtained. Continue tracing the E05 OTA/model-adaptation resolver and pursue a legitimate firmware download or a separately verified readback path.
