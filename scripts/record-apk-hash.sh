#!/usr/bin/env bash
set -euo pipefail

if [[ $# -ne 1 ]]; then
  echo "Usage: $0 /path/to/com.zijun.zrun_2.9.9.apk" >&2
  exit 2
fi

apk_path="$1"
if [[ ! -f "$apk_path" ]]; then
  echo "APK not found: $apk_path" >&2
  exit 1
fi

if command -v sha256sum >/dev/null 2>&1; then
  sha256sum "$apk_path"
elif command -v shasum >/dev/null 2>&1; then
  shasum -a 256 "$apk_path"
else
  echo "Neither sha256sum nor shasum is available." >&2
  exit 1
fi
