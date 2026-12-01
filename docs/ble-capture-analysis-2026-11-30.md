# Android 17 Bluetooth capture analysis — 2026-11-30

## Executive result

The Android bug report **does contain a Bluetooth HCI capture**. It is embedded as an Android `BTSNOOP_LOG_SUMMARY` (btsnooz v2) block inside `dumpstate.txt`, not as a standalone `btsnoop_hci.log` file. The block was extracted and decoded successfully using the Android btsnooz v2 record format.

This corrects the earlier working conclusion that the bug report contained no usable HCI capture. The capture is real and decodable, but its contents do **not** include the E05's ATT/GATT application payloads needed to identify its proprietary protocol.

## Source artifact and device build

- User-provided source: `bugreport-pa3qsqw-CP2A.260605.016-2026-11-30-21-49-29.zip`
- Source ZIP size: 32,741,586 bytes.
- Source ZIP SHA-256: `faed712dde28ba915a0fffc83187a1d93b41617544b5512e5f22c3103bf975bf`
- Bug report timestamp: 2026-11-30 21:49:29 (device local time shown in dumpstate).
- Device model: `SM-S938U`.
- Android release: 17; SDK 37.
- Build fingerprint: `samsung/pa3qsqw/pa3q:17/CP2A.260605.016/S938USQSEDZK6_OYNEDZK6:user/release-keys`.
- Build ID: `CP2A.260605.016.S938USQSEDZK6`.
- The public report does not need the handset serial number; it is intentionally omitted here.

## Bluetooth logging configuration confirmed in dumpstate

The report records these system properties:

```
persist.bluetooth.btsnooplogmode = full
persist.bluetooth.btsnoopsocket.enabled = true
```

The user's Developer Options screenshot independently showed:
- Enable Bluetooth stack log: Verbose.
- Enable Bluetooth HCI snoop log: Enabled.
- Enable Bluetooth HCI snoop log socket: Enabled.

Therefore, the HCI log was configured for full capture and the socket setting was enabled. This does not prove that a listener was actually accepting connections on TCP port 8872.

## Nobita socket result

Nobita reported:

```
btsnoop_net unavailable: failed to connect to
/127.0.0.1 (port 8872) ... ECONNREFUSED
```

The user toggled Bluetooth off/on while leaving the snoop and socket settings enabled, then retried Nobita. The same connection-refused error remained.

**Interpretation:** the local TCP listener expected by Nobita was not accepting a connection at the time of the test. The available evidence does not establish why Samsung did not expose the listener. Do not claim that a compile-time firmware flag is definitively the cause without additional proof.

## Extracted HCI capture

The compressed Base64 block was decoded from `dumpstate.txt` and converted into standard btsnoop/HCI format.

- Embedded btsnooz version: 2.
- Compressed btsnooz payload: 41,992 bytes.
- Decompressed btsnooz record stream: 204,494 bytes.
- HCI records: 6,990.
- Decoded btsnoop output: 316,350 bytes.
- Decoded btsnoop SHA-256: `23467dc6631e755e58a9d16fa4ca19e155a4d9567037a9ae509f32ec6201c4f0`.
- HCI packet records: 2,631 commands, 4,303 events, 56 ACL packets.

The extraction utility added in `scripts/extract-btsnooz.py` was run against the supplied ZIP. Its output was byte-for-byte identical to the independently decoded capture used for analysis.

## E05-related observations

### BLE LE connections

The decoded capture contains four successful LE Enhanced Connection Complete events:
- Three connections to peer address `46:80:00:03:45:71`, matching the E05 BLE scan address already recorded in the inventory.
- One connection to peer address `46:82:00:03:45:fe`; its relationship to the E05 identity is not established.

The capture contains 56 ACL packets. All 56 use L2CAP CID `0x0006` (the Security Manager Protocol channel). There are **zero ATT packets** (L2CAP CID `0x0004`) in this decoded capture.

Consequently, this capture does not show GATT service discovery, characteristic reads/writes, notifications, indications, or proprietary application payloads. It does show BLE connection/security activity, but not the data exchange needed to reverse-engineer the E05 GATT protocol.

### Bluetooth HID identity

The same bug report's kernel log identifies an input device named `E05` as:

- Bluetooth HID version 1.01.
- Linux HID identity `0005:05AC:022C` (Apple vendor/product identifiers).
- Bluetooth address `8c:c5:d0:69:9f:b3`.
- Driver message: `Fn key not found (Apple Wireless Keyboard clone?)`.

The kernel created three HID instances for the named E05 during the report:
- `0005:05AC:022C.0011` at monotonic time 78121.966 s.
- `0005:05AC:022C.0012` at monotonic time 78163.330 s.
- `0005:05AC:022C.0013` at monotonic time 78190.816 s.

Android Quick Settings and Bluetooth status also show the device name E05 as connected.

The HID address (`8c:c5:d0:69:9f:b3`) differs from the BLE scan address (`46:80:00:03:45:71`). They may represent separate Bluetooth interfaces/identities of the badge, but the capture does not prove that mapping. Keep the addresses distinct in future analysis.

## What this establishes — and what it does not

**Established**
1. The bug report contains an extractable, valid btsnooz v2 HCI capture.
2. Full HCI logging and the snoop-socket setting were enabled in the captured Android configuration.
3. Nobita's expected local port 8872 refused the connection even with the socket setting enabled.
4. Android recognized a connected E05 Bluetooth HID v1.01 device using Apple-compatible HID identifiers.
5. The HCI capture contains LE connection/security activity for the previously observed BLE address.
6. The extracted capture contains no ATT/GATT packets and therefore no proprietary E05 GATT payloads.

**Not established**
1. The cause of Samsung's port 8872 refusal.
2. Whether the E05's proprietary data is carried over BLE GATT, classic HID, another channel, or a combination.
3. Whether the HID and BLE addresses are two interfaces of the same physical badge.
4. Any proprietary command, characteristic UUID, firmware transfer, firmware image, or firmware readback.

## Evidence handling

The original bug report ZIP and decoded HCI capture are **not committed** to the public repository. HCI captures can contain pairing/security material and other device metadata. Their filenames, sizes, hashes, and analysis results are recorded here for provenance. The decoded PCAP was retained in the private analysis workspace for this investigation.

To extract a future Android bug report:

```bash
python3 scripts/extract-btsnooz.py bugreport.zip -o btsnoop_hci.log
```

Open the resulting file in Wireshark. Protect the output as sensitive evidence; do not publish it without reviewing its contents.

## Corrected next technical direction

Do not repeat the Nobita port-8872 test or assume this HCI capture contains GATT traffic. The immediate gap is not extraction: extraction now works. The gap is capturing the actual application data channel.

Before another capture attempt, determine from the ZRun APK's E05 bind/transport implementation whether the relevant E05 exchange is carried by classic Bluetooth HID, BLE GATT, or a vendor-specific path. Then choose a capture method that can observe that exact transport. The current HCI capture is a useful negative result: it records LE security traffic but no ATT exchange.
