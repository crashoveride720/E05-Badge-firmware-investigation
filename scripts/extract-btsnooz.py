#!/usr/bin/env python3
"""Extract Android btsnooz v2 data from a bug report into a btsnoop file.

Uses only the Python standard library. The resulting capture can be opened in
Wireshark. Treat captures as sensitive: they may contain Bluetooth pairing and
security material.
"""
from __future__ import annotations

import argparse
import base64
import re
import struct
import sys
import zipfile
import zlib
from pathlib import Path

BEGIN = b"--- BEGIN:BTSNOOP_LOG_SUMMARY"
END = b"--- END:BTSNOOP_LOG_SUMMARY ---"
BTSNOOP_EPOCH_DELTA = 0x00DCDDB30F2F8000


def read_report(path: Path) -> bytes:
    if zipfile.is_zipfile(path):
        with zipfile.ZipFile(path) as archive:
            candidates = [name for name in archive.namelist() if name.endswith("dumpstate.txt")]
            if not candidates:
                raise ValueError("ZIP contains no dumpstate.txt")
            name = "dumpstate.txt" if "dumpstate.txt" in candidates else candidates[0]
            return archive.read(name)
    return path.read_bytes()


def extract_snooz(report: bytes) -> bytes:
    start = report.find(BEGIN)
    if start < 0:
        raise ValueError("No BTSNOOP_LOG_SUMMARY section found")
    start = report.find(b"\n", start)
    end = report.find(END, start)
    if start < 0 or end < 0:
        raise ValueError("Incomplete BTSNOOP_LOG_SUMMARY section")
    encoded = re.sub(rb"\s+", b"", report[start:end])
    return base64.b64decode(encoded, validate=True)


def decode_v2(snooz: bytes) -> tuple[bytes, int]:
    if len(snooz) < 9:
        raise ValueError("Truncated btsnooz header")
    version, last_timestamp_ms = struct.unpack_from("<bQ", snooz, 0)
    if version != 2:
        raise ValueError(f"This script supports btsnooz v2 only; found v{version}")
    decompressed = zlib.decompress(snooz[9:])
    output = bytearray(b"btsnoop\x00" + struct.pack(">II", 1, 0x03EA))
    timestamp = last_timestamp_ms + BTSNOOP_EPOCH_DELTA
    offset = 0
    records = 0

    hci_types = {
        0x20: b"\x01",                  # HCI command
        0x11: b"\x02", 0x21: b"\x02",  # ACL
        0x12: b"\x03", 0x22: b"\x03",  # SCO
        0x10: b"\x04",                  # HCI event
        0x17: b"\x05", 0x2D: b"\x05",  # ISO
    }
    incoming_types = {0x10, 0x11, 0x12, 0x17}

    while offset < len(decompressed):
        if offset + 9 > len(decompressed):
            raise ValueError("Truncated btsnooz record header")
        length, packet_length, delta_ms, snooz_type = struct.unpack_from(
            "<HHIb", decompressed, offset
        )
        timestamp += delta_ms
        offset += 9
        payload_length = length - 1
        payload = decompressed[offset:offset + payload_length]
        if len(payload) != payload_length:
            raise ValueError("Truncated btsnooz packet payload")
        offset += payload_length
        if snooz_type not in hci_types:
            raise ValueError(f"Unknown btsnooz packet type 0x{snooz_type:02x}")

        direction = 1 if snooz_type in incoming_types else 0
        output += struct.pack(
            ">IIIIQ", packet_length, length, direction, 0, timestamp
        )
        output += hci_types[snooz_type] + payload
        records += 1

    return bytes(output), records


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("bugreport", type=Path, help="Android bugreport ZIP or dumpstate.txt")
    parser.add_argument("-o", "--output", type=Path, default=Path("btsnoop_hci.log"))
    args = parser.parse_args()
    try:
        snooz = extract_snooz(read_report(args.bugreport))
        capture, count = decode_v2(snooz)
        args.output.write_bytes(capture)
    except (OSError, ValueError, zipfile.BadZipFile, zlib.error) as exc:
        print(f"error: {exc}", file=sys.stderr)
        return 1
    print(f"Wrote {args.output} ({len(capture)} bytes; {count} HCI records)")
    print("Warning: Bluetooth captures can contain pairing/security material; protect the output.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
