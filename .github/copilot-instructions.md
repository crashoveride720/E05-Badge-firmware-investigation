# E05 project instructions

## Mission and scope
This repository documents an evidence-led investigation of the ZRun E05 electronic badge and develops the separate E05 Utility Android application. The immediate investigation objective is to identify and obtain the badge firmware for inspection. The badge itself must not be modified during this investigation.

## Non-negotiable safety and change boundaries
- Do not issue BLE GATT writes, HID/vendor write commands, OTA transfers, firmware flashing, erase/reset commands, or any other operation that writes to or changes the badge.
- Do not instruct the user to perform a device-writing operation as part of this investigation.
- Do not send test requests to manufacturer services unless the user explicitly authorizes that specific test. Never invent endpoints, request values, or firmware URLs.
- Keep the reference repository https://github.com/crashoveride720/Zrun-Strip-down read-only. Do not create branches, commits, issues, or pull requests there and do not propose changes to it.
- Keep development changes in this repository, preferably under e05-clean-tool/ or relevant documentation/tests. Use a feature branch and pull request; never push directly to main.
- Do not overwrite, delete, or rewrite original evidence. Preserve original captures and binaries; record hashes and provenance. Do not commit large APKs, firmware images, private data, credentials, tokens, or personal information.
- Do not change unrelated files or workflows.

## Evidence discipline
- Separate **Observed**, **Inferred**, **Hypothesis**, and **Unknown**.
- Every technical conclusion must cite a repository path and, where possible, a class/method, line, log timestamp, packet/record number, hash, or exact request/response.
- A string literal is not proof of runtime behavior. Trace callers, data flow, conditions, and serialization before asserting behavior.
- Never label an HTTP 200 response successful without validating the response body and schema.
- Never claim a firmware URL exists unless it was actually returned by an observed server response or found in authenticated source evidence.
- Record exact method, URL, headers, body, timestamp, and response for HTTP observations. Redact secrets.
- Do not repeat failed capture approaches without explaining what changed and why the new attempt can produce additional evidence.

## Current established context
- The retained ZRun 2.9.9 APK is the baseline; see README.md and evidence/README.md for provenance and SHA-256.
- Current documented OTA trace: POST to the concatenated path https://www.zgntec.com/hy-cloud/app//upgrade, with JSON keys model, type, version, and appversion; type is OTA and appversion is 2.9.9. The E05-specific model/adaptation value remains unresolved.
- A test of the double-slash route received an illegal-request response. No firmware URL has been returned.
- The 2026-11-30 Android btsnooz capture has 6,990 records but no ATT/GATT packets; see docs/ble-capture-analysis-2026-11-30.md.
- USB exposes a 1.51 MiB Jieli BR35 UDISK media volume; read-only inspection found user-uploaded display media, not firmware.
- Read README.md, docs/findings.md, docs/timeline.md, and relevant evidence documentation before proposing a new investigation step.

## Development and review
- Make the smallest focused change that satisfies the task.
- Explain assumptions and list files changed.
- Run available tests/build checks; report exact commands and results. If a test cannot be run, say so.
- Do not claim device compatibility based only on compilation or emulator tests.
- Do not merge pull requests or release builds without the user's explicit approval.
