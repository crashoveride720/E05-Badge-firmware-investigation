# E05 Utility implementation roadmap

**Target branch:** `e05-clean-diagnostic`  
**Application:** E05 Utility (`org.e05.diagnostic`)  
**Purpose:** Continue the existing clean diagnostic APK and turn the verified parts of the original ZRun workflow into usable E05 device-management features, while recording enough protocol evidence to complete the unknowns.

This plan applies to the **E05 Utility diagnostic app only**. The decompiled ZRun application and the separate ZRun reference repository are research references; do not modify them as part of this work.

## Product objective

Deliver one Android APK that can connect to the E05 badge, identify it, inspect and manage its user media, transfer supported pictures/GIFs/files, check for firmware updates, download firmware, and perform an update when the E05-specific OTA protocol is proven. All app-originated BLE and HTTP activity for these workflows should be recorded in an exportable diagnostic log.

The app should remove unrelated ZRun features (calculator, SMS/message reading, countdown, business cards, camera triggers, advertising, analytics, and unrelated services) without removing the underlying badge-management functions we are trying to retain.

## Current code inventory (branch inspection)

The branch already contains meaningful implementation work:

| Area | Existing source | Current assessment |
|---|---|---|
| Main app and feature wiring | `MainActivity.java` | Present; inspect and validate individual actions before treating them as complete |
| BLE/JieLi OTA | `E05JieliOtaManager.java` | Present; E05 compatibility and full physical-device OTA remain to be proven |
| OTA HTTP/config client | `OtaClient.java`, `assets/qxOtaConfig.json` | Present; E05 model/serial mapping and real server response need validation |
| Traffic capture | `TrafficRecorder.java` | Present; confirm complete BLE + HTTP coverage and export format |
| GIF conversion | `GifToAviConverter.java` | Present; validate output compatibility on the badge |
| Video conversion/packaging | `VideoToAviConverter.java`, `QixVideoPackage.java` | Present; validate accepted formats and device behavior |
| Video transfer | `QixA2dVideoTransfer.java` | Present; verify protocol and physical transfer |
| USB mass-storage reader | `UsbMassStorageReader.java` | Present; user has now reported a successful read of the drive contents |
| CI build | `.github/workflows/build-e05-clean-tool.yml` | Present; builds and checks APK, with artifact upload |

**Important:** source files existing is not the same as a feature being integrated, reliable, or tested against the physical badge. The roadmap below defines the acceptance evidence for each feature.

## Implementation phases

### Phase 0 — Baseline and reproducible build

**Steps**
1. Record the current branch head, APK version/application ID, source inventory, and current CI result.
2. Build the current branch without changing feature behavior.
3. Verify package name, manifest permissions, signature, alignment, privacy checks, and APK SHA-256.
4. Preserve the current APK as a known-good baseline artifact.

**Expected outcome**
- A reproducible baseline APK and build record.
- A clear list of current app functions, permissions, and known defects.
- A rollback point before feature integration changes.

**Acceptance**
- GitHub Actions build completes successfully.
- APK installs on the target Android phone.
- Version, package ID, hash, and artifact are recorded.

### Phase 1 — Device connection and identity

**Steps**
1. Implement/verify BLE scan, connect, disconnect, reconnect, and connection-state reporting.
2. Discover services and characteristics and record the badge's actual GATT layout.
3. Read available device identity/version/capability data using supported read operations.
4. Determine which OTA engine applies to this E05 (legacy Qix path or JieLi path) from observed capability data, not guesswork.
5. Record MTU, bonding/security state, advertised name/manufacturer data, services, and characteristic properties.

**Expected outcome**
- The app reliably recognizes the E05 and displays a device profile.
- The active protocol family and relevant capabilities are evidence-backed.
- Connection failures are diagnosable from the app log.

**Acceptance**
- Repeated connect/disconnect cycles succeed without requiring app reinstall or USB timing tricks.
- Device identity and service inventory are saved to an exportable session record.
- No unsupported BLE writes are used during discovery.

### Phase 2 — Protocol recorder and evidence export

**Steps**
1. Centralize app-originated BLE operations through an instrumented transport layer.
2. Record outgoing writes/commands and incoming notifications/responses, including timestamp, direction, service/characteristic UUID, payload length, payload bytes (hex/base64), and operation label.
3. Instrument HTTP requests and responses: method, full URL, headers with secrets redacted, JSON body, status, response headers, and response body.
4. Correlate actions across BLE and HTTP with a session/action ID.
5. Add export of a timestamped JSON (and optionally human-readable text) capture bundle.
6. Ensure recorder failures never crash or silently block device operations; expose capture status and storage location.

**Expected outcome**
- A self-contained evidence bundle for every media or OTA operation.
- We can reconstruct the app's request/response sequence and payloads without relying on external Bluetooth sniffers.
- Sensitive tokens or credentials are redacted in exported logs.

**Acceptance**
- Test sessions show both TX and RX BLE records for a known operation.
- HTTP request and response records match a controlled test.
- Exported files parse as valid JSON and include device/session metadata.
- A recorder-off mode still permits basic device operations.

### Phase 3 — Device file browsing and storage access

**Steps**
1. Preserve and stabilize the existing USB mass-storage reader.
2. Add a normal in-app device-storage workflow where supported by the badge's actual connection mode; do not assume USB mass storage is continuously mounted.
3. Enumerate files/directories and capture names, sizes, timestamps (when available), and file signatures.
4. Support safe read/copy/export of user media with progress, cancellation, and clear disconnect handling.
5. Keep device reads non-destructive. Do not delete, overwrite, or format files as part of the investigation.
6. Handle the badge disconnecting or unmounting when the display sleeps, without requiring the user to time a manual command.

**Expected outcome**
- The user can browse and read the badge's existing storage from the app when the device exposes it.
- Media can be copied off the badge and logged.
- Temporary USB unmounts produce a recoverable state rather than a failed or corrupted operation.

**Acceptance**
- Read a directory and copy representative files successfully.
- Verify copied-file sizes and hashes against source reads where possible.
- Interrupt/reconnect tests do not corrupt exported files.
- No write/delete/format operation is exposed in this phase.

### Phase 4 — Picture, GIF, and file upload

**Steps**
1. Trace and implement the original file-transfer readiness handshake, file-type selection, task creation, progress, acknowledgement, completion, and cancellation.
2. Verify the E05-specific transport path and whether it uses JieLi file operations or the legacy Qix transfer path.
3. Implement picture selection and any required dimension/format conversion.
4. Implement GIF ingestion, frame extraction, timing handling, and conversion/packaging in the format the badge actually accepts. The existing GIF-to-AVI converter is a candidate implementation, not proof of compatibility.
5. Preserve supported generic file upload where the device protocol permits it.
6. Record every command, acknowledgement, payload boundary, error, and completion result in the traffic recorder.
7. Validate naming, destination path, file activation/display behavior, and limits on file size/dimensions.

**Expected outcome**
- The user can select and upload supported images and GIFs from the phone.
- Transfers display reliable progress and completion/failure status.
- The uploaded content appears and behaves correctly on the E05.
- All transfer traffic is saved for continued protocol analysis.

**Acceptance**
- Picture upload passes repeated physical-device tests.
- GIF upload passes repeated physical-device tests with correct animation/frame behavior.
- A supported generic file transfers intact.
- Cancel, disconnect, and retry paths work without leaving the app in a false-success state.
- Source and destination hashes match for unmodified file transfers, or conversion output is validated by format and visible device behavior.

### Phase 5 — Firmware update discovery and download

**Steps**
1. Validate the E05-specific serial/model resolver and capability information.
2. Confirm the OTA configuration mapping used for this exact badge; do not assume the provisional `E05` model string is the vendor's expected model.
3. Verify the vendor OTA endpoint and environment selection (production/test).
4. Capture the exact generated request URL, headers, and JSON body.
5. Parse and validate the vendor response schema, including update version, size, title, and dynamic download address.
6. Download the firmware to app-private storage with progress, cancellation, HTTP error handling, and integrity checks where a checksum is supplied.
7. Record request/response and download metadata. Do not fabricate a download URL or treat a generic HTTP 200 as proof of a valid firmware image.
8. Keep update installation disabled until Phase 6 acceptance conditions are met.

**Expected outcome**
- The app can accurately report whether an update exists for the connected E05.
- When available, it downloads the vendor-provided firmware file and records its URL, size, hash, and metadata.
- If the server rejects the request, the app displays the actual error and preserves the diagnostic request/response.

**Acceptance**
- Request fields match the E05's verified identity and observed original-app behavior.
- Response schema is validated.
- Downloaded file size/hash is recorded and file signature/container is checked.
- Negative responses and missing/invalid URLs are handled safely.
- No guessed endpoint, serial mapping, or hardcoded firmware binary is used.

### Phase 6 — Firmware transfer/update

**Steps**
1. Confirm which OTA engine the physical E05 uses and the exact supported update mode.
2. Trace the full transfer state machine: enter update mode, authentication/handshake if applicable, chunk sizing, offsets, acknowledgement, retries, progress, resume behavior, completion, and reboot/reconnect.
3. Implement the selected OTA engine behind a narrow interface; avoid attempting both engines blindly.
4. Add explicit preflight checks: target identity, firmware compatibility, file integrity, battery/power requirements if exposed, and connection stability.
5. Provide user-visible confirmation with device model, current version, target version, and file size before starting.
6. Record the full OTA session without storing credentials or secrets in cleartext.
7. Test with a known-good vendor-supplied image and a controlled recovery path before enabling routine use.

**Expected outcome**
- Firmware update can be performed from E05 Utility using the correct device-specific protocol.
- The user sees meaningful progress, errors, and final device version.
- The app can distinguish transfer completion from a successful device boot/version change.

**Acceptance**
- A known-good update completes on the physical E05.
- The badge reconnects and reports the expected firmware version.
- Failure/cancel/retry behavior is validated and documented.
- No firmware update is marked successful merely because the final BLE write returned success.

### Phase 7 — App cleanup, UX, and release hardening

**Steps**
1. Keep only the desired functions: Device, File Manager, Media Upload, Firmware, and Protocol Recorder.
2. Remove unrelated ZRun application features and unused permissions/dependencies.
3. Keep advertising, analytics, message/SMS reading, unrelated contacts/call access, camera-trigger features, and unrelated background behavior out of the APK.
4. Improve device state, transfer progress, error reporting, and capture export UX.
5. Add automated tests for parsers, request construction, file conversion, and capture serialization.
6. Run the existing CI privacy/security checks and review the final manifest and dependency inventory.
7. Produce a versioned APK, SHA-256, build metadata, and test report.

**Expected outcome**
- A focused E05 Utility APK with the required badge-management capabilities and no unrelated ZRun bloat.
- Reproducible builds and traceable releases.

**Acceptance**
- CI build and privacy checks pass.
- App installs and runs on the target phone.
- End-to-end test matrix is green for every feature claimed as supported.
- Release notes list verified features and known limitations.

## Dependency order

The phases are intentionally ordered:

1. Baseline build.
2. Reliable connection and device identity.
3. Protocol recording.
4. Read-only device storage.
5. Media upload.
6. OTA check and firmware download.
7. OTA transfer/update.
8. Final cleanup and release.

The recorder and identity work must precede media/OTA implementation so the missing protocol details are captured from real E05 transactions rather than guessed.

## Known evidence vs. remaining proof

**Already supported by investigation and current branch**
- E05 Utility has its own application ID and build pipeline.
- BLE, OTA, traffic-recorder, USB-reader, GIF/video conversion, and transfer-related source files are present.
- The ZRun research identified vendor OTA request construction and possible OTA engines.
- USB storage was successfully read in a recent user test.

**Still requiring physical E05 validation**
- Exact OTA serial/model mapping and capability selection.
- Which BLE transfer/OTA path this E05 actually uses.
- Full BLE payload/acknowledgement behavior for media.
- Actual picture/GIF file format and display constraints.
- Successful firmware download from the vendor response.
- Successful firmware update, reboot, and post-update version verification.

## Working rules

- Make changes only on `e05-clean-diagnostic` unless a separate feature branch is explicitly created.
- Keep the ZRun decompiled project and the separate ZRun reference repository unchanged.
- Do not reintroduce removed ZRun features merely to reuse a code path.
- Treat source-code presence, emulator behavior, server responses, and physical-device success as separate evidence levels.
- Label every feature as **implemented**, **built**, **tested in emulator**, or **verified on physical E05** as appropriate.
- Do not claim a feature is complete until its acceptance criteria pass.
- Preserve existing working functionality when refactoring; keep changes incremental and build after each phase.
- Never claim firmware transfer/update success without confirming the badge rebooted and reports the expected version.

## Definition of done

E05 Utility is complete when a user can connect to the physical E05, identify it, browse/read its storage, upload supported pictures and animated GIFs, check/download a compatible firmware update, execute a verified OTA update, and export complete diagnostic records for these operations—while unrelated ZRun features remain absent and the APK passes reproducible CI/security checks.


## Live status update — 2026-12-01

The 1.3.3 build has now been tested against the physical E05. The explicit AndroidX Core dependency fixed the prior `ActivityCompat` class-loading failure. The app reached JieLi RCSP, authenticated successfully, read a JPEG from the badge, and uploaded a 28,969-byte JPEG to the badge's `SD Card 1`; the SDK reported successful completion for both transfers.

This advances Phase 1 (connection/authentication) to **verified on physical E05** for the tested session and demonstrates the core transport needed by Phases 3 and 4. It does not mean the file-browser UI, general file handling, GIF conversion, or complete media workflow has passed acceptance.

| Phase | Updated status |
|---|---|
| 0 — Baseline/build | **Built and CI verified** through E05 Utility 1.3.3 |
| 1 — Connection/identity | **Physical RCSP connection and authentication verified**; full identity/capability inventory still incomplete |
| 2 — Protocol recorder | **Useful real-device evidence captured**; complete centralized BLE + HTTP recorder acceptance still open |
| 3 — Storage/file browser | **Single-file read from badge verified**; general listing/browser/export UI remains to implement or validate |
| 4 — Media upload | **One JPEG upload verified**; broader image compatibility and GIF/video workflows remain open |
| 5 — OTA discovery/download | **Unverified**; E05 model mapping and real vendor response remain unresolved |
| 6 — Firmware OTA | **Unverified and disabled** |
| 7 — Cleanup/release | **In progress**; current diagnostic build is not yet the finished feature-complete app |

The latest Android bug report records an `EXIT_SELF` event described as `stop org.e05.diagnostic due to SPEG`, alongside a successful SPEG event. This is not evidence of a Java crash or an RCSP failure. See [the current engineering status report](e05-utility-current-status-2026-12-01.md) for exact observations and limitations.

**Next implementation priority:** build the in-app RCSP storage browser and robust file read/export flow, preserving the proven JPEG upload path. Do not restart connection troubleshooting unless a new log demonstrates a regression. Keep firmware flashing disabled until the E05-specific OTA path and complete update/reboot verification are established.
