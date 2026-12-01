#!/usr/bin/env python3
"""Inject a narrowly scoped E05 bind-response diagnostic into the ZRun APK.

The patch logs the exact byte[] passed to ReceiveCommandParse.bindResponseParse.
It does not alter the packet, parser result, BLE writes, OTA behavior, or firmware.
"""
from pathlib import Path
import re
import sys

root = Path(sys.argv[1])
matches = list(root.rglob("ReceiveCommandParse.smali"))
if len(matches) != 1:
    raise SystemExit(f"Expected exactly one ReceiveCommandParse.smali; found {len(matches)}: {matches}")
path = matches[0]
text = path.read_text(encoding="utf-8")

method = re.search(
    r"(?m)^\.method\s+[^\n]*\bbindResponseParse\(\[B\)[^\n]*\n",
    text,
)
if not method:
    raise SystemExit("bindResponseParse([B) method not found; refusing to patch an unverified target")

end = text.find(".end method", method.end())
if end < 0:
    raise SystemExit("Could not locate end of bindResponseParse method")
body = text[method.end():end]
if "E05DIAG_BIND_RX" in body:
    print("Diagnostic hook already present; no change made.")
    raise SystemExit(0)

directive = re.search(r"(?m)^\s*\.(locals|registers)\s+(\d+)\s*$", body)
if not directive:
    raise SystemExit("Could not find .locals/.registers directive; refusing unsafe register allocation")

kind, count = directive.group(1), int(directive.group(2))
if kind == "locals" and count < 3:
    raise SystemExit("Method has fewer than three local registers; refusing unsafe scratch-register use")

# Use the method's existing v0/v1 scratch registers before its original instructions.
# Do not increase .locals/.registers: this preserves parameter aliases and avoids
# shifting high register operands in the original method.
hook = (
    '\n    const-string v0, "E05DIAG_BIND_RX"\n'
    '    move-object/from16 v2, p0\n'
    '    invoke-static {v2}, Ljava/util/Arrays;->toString([B)Ljava/lang/String;\n'
    '    move-result-object v1\n'
    '    invoke-static {v0, v1}, Landroid/util/Log;->i(Ljava/lang/String;Ljava/lang/String;)I\n'
    '    move-result v0\n'
)
# Insert immediately after the unchanged register declaration and before the first instruction.
insert_at = directive.end()
body = body[:insert_at] + hook + body[insert_at:]
text = text[:method.end()] + body + text[end:]
path.write_text(text, encoding="utf-8")
print(f"Patched {path}: logs raw bindResponseParse byte[] to logcat tag E05DIAG_BIND_RX")
