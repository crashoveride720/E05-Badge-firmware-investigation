#!/usr/bin/env python3
"""Give the E05 diagnostic APK its own Android application ID."""
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

manifest = Path(sys.argv[1])
tree = ET.parse(manifest)
root = tree.getroot()

old = root.attrib.get("package")
if old != "com.zijun.zrun":
    raise SystemExit(f"Unexpected baseline package: {old!r}")

new = "com.zijun.zrun.e05diag"
root.set("package", new)

android = "{http://schemas.android.com/apk/res/android}"
changed = []
for element in root.iter():
    for attr, value in list(element.attrib.items()):
        if attr == android + "authorities" and old in value:
            replacement = value.replace(old, new)
            element.set(attr, replacement)
            changed.append((value, replacement))

tree.write(manifest, encoding="utf-8", xml_declaration=True)

print(f"Application ID: {old} -> {new}")
for before, after in changed:
    print(f"Provider authority: {before} -> {after}")
