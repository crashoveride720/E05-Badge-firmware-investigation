# E05 Utility 1.3.4 — RCSP storage manager increment

**Branch:** `e05-clean-diagnostic`  
**Version:** 1.3.4 (versionCode 9)  
**Implementation commit:** `a91182873c0e10fb2c84a79d0b69bcb093b80b0e`

## Implemented in this increment

- Added a **View E05 storage** action, enabled only after JieLi RCSP is connected.
- Uses the existing `FileOpImpl.getOnlineStorage()` API already used by the working JPEG upload path.
- Displays each returned storage entry's name, online/offline state, internal-flash classification, and device handler.
- Allows the user to select an online storage entry as the preferred destination for subsequent photo uploads.
- Records storage inventory entries and destination selection in the protocol recorder.
- Retains the existing automatic fallback: if the selected storage is unavailable, upload selects online internal flash first, then another online storage.

## Scope and limitations

This is a storage inventory and upload-destination selector. It is **not yet a directory/file listing browser**. The current branch does not yet wire a verified JieLi directory-list/read-to-URI API into a user-facing navigation flow. We will identify the exact SDK API and implement that as the next increment rather than guessing method signatures or filesystem semantics.

The existing verified JPEG upload path is preserved. No delete, rename, format, or other destructive storage operation is exposed. Firmware flashing remains disabled.

## Required physical E05 validation

After CI succeeds and 1.3.4 is installed:

1. Connect to the badge with JieLi RCSP.
2. Open **View E05 storage**.
3. Confirm the inventory matches the SDK's reported storage list.
4. Select the online storage destination.
5. Upload a test JPEG and confirm the selected storage handler appears in the transfer log.
6. Export the traffic capture and diagnostic log if the inventory or upload behaves unexpectedly.

## Status

- Source change committed.
- Build/compile and APK checks: pending GitHub Actions result.
- Physical E05 storage inventory UI: pending user test.
- Directory listing and file export: next implementation target.
