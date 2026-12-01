# E05 Utility — current engineering status

**Status date:** 2026-12-01  
**Working branch:** `e05-clean-diagnostic`  
**Application:** E05 Utility, package `org.e05.diagnostic`  
**Latest tested build:** 1.3.3 (versionCode 8)

This document records the current state based on the 1.3.3 build, the exported E05 Utility/JieLi traffic and diagnostic logs supplied after testing, and Android bug report `E05-bugreport(3).zip`. It separates observed results from work that remains unverified.

## Executive status

The 1.3.3 build resolves the missing AndroidX Core runtime dependency that prevented JieLi RCSP from starting a connection. The physical E05 then connected, passed JieLi authentication, and completed file operations in both directions: a badge-to-phone file read and a phone-to-badge JPEG upload. This is the first confirmed end-to-end physical-device proof that the clean app can use the E05's JieLi RCSP file-transfer path.

The project is now ready to move from connection diagnostics into a proper in-app file browser and managed media transfer workflow. GIF support and firmware update discovery/download/update are not yet physically verified.

## Build and runtime fix

### 1.3.2 failure

The earlier app log showed JieLi's connection path failing with `NoClassDefFoundError` / `ClassNotFoundException` for:

`androidx.core.app.ActivityCompat`

The failure occurred when the JieLi SDK invoked its permission check from `connectDevice()`. RCSP initialization had been reached; this was an app packaging/dependency failure, not evidence of a badge or radio fault.

### 1.3.3 correction

- Added explicit Gradle dependency `androidx.core:core:1.15.0`.
- Bumped app version to 1.3.3 / versionCode 8.
- Built successfully in GitHub Actions.
- Inspected the resulting APK and confirmed the ActivityCompat class was included in compiled DEX.

**Physical-device result:** the subsequent capture shows the SDK connection and authenticated command exchange succeeding. The dependency fix is therefore confirmed on the target phone, not merely at compile time.

## Physical E05 test results

The supplied JieLi SDK capture contains approximately 5,927 events. Relevant observed operations include:

### Connection and authentication — VERIFIED

- E05 is identified in the SDK log as device name `E05`.
- The connection state in the app diagnostic log reached `rcspConnected=true`, `rcspConnecting=false`.
- JieLi reports `isDeviceAuthPass : true` on received device data.
- Traffic uses JieLi RCSP service `0xAE00`, with notification characteristic `0xAE02` and write characteristic `0xAE01` in the captured exchange.

### Read a file from the badge — VERIFIED

- The SDK receives `LargeFileTransferOpCmd` read-data operations (opcode `0x1D`) with offsets and buffer sizes.
- The capture shows a file name being resolved as `f_1796164040_1796164040075.jpg`.
- The SDK reports `Transfer of large file is complete` and a successful stop callback.
- The observed transfer duration was approximately 9.466 seconds.

This confirms the badge-to-phone file-read path is operating through RCSP. The capture does not by itself establish that a polished, general-purpose file browser is implemented in the app.

### Upload a JPEG to the badge — VERIFIED

- The SDK creates a local transfer task from a cached JPEG of 28,969 bytes.
- The destination storage is reported as `SD Card 1`, storage index 2, online.
- The SDK prepares the large-file environment, reports package CRC16 support, and starts a large-file transfer (opcode `0x1B`) with negotiated transfer MTU 490.
- The transfer ends with `Transfer of large file is complete` and `callbackStop Success`.
- Observed transfer duration was approximately 5.064 seconds.

This confirms a phone-to-badge JPEG transfer completed at the protocol/SDK level. It does not yet prove every image size/type, destination behavior, or that the uploaded file was selected/displayed correctly on the badge after transfer.

## Latest Android bug report

Source: user-provided `E05-bugreport(3).zip`, dumpstate timestamp 2026-12-01 15:30:04.

Package-specific process history records:

- `org.e05.diagnostic` process PID 21316 exited at 2026-12-01 15:19:31.580.
- Android reports reason `1 (EXIT_SELF)`, status 0, importance 400, and description `stop org.e05.diagnostic due to SPEG`.
- The same dumpstate's SPEG section records `Success org.e05.diagnostic took 2142 ms` at 15:19:31.597.
- A process-start record also shows E05 Utility launched as PID 21504 and present in the captured kernel/system diagnostics.

Interpretation: this report records a Samsung SPEG-associated process stop, not a Java exception or a demonstrated RCSP crash. The bug report does not include the JieLi SDK traffic capture, so it is not the evidence for the successful connection and file transfers; those are established by the separate app/JieLi logs. No claim is made about the internal meaning or policy of Samsung's SPEG mechanism.

## Feature verification matrix

| Capability | Current status | Evidence / limitation |
|---|---|---|
| CI build and APK packaging | **Verified** | 1.3.3 workflow succeeded; ActivityCompat found in compiled DEX |
| BLE discovery | **Working** | E05 selected in app test |
| JieLi RCSP connection | **Verified on physical E05** | Connected state and SDK traffic |
| JieLi authentication | **Verified on physical E05** | `isDeviceAuthPass : true` |
| Read file from badge | **Verified on physical E05** | Large-file read and successful completion |
| Upload JPEG to badge | **Verified on physical E05** | 28,969-byte JPEG; successful completion |
| General-purpose file browser UI | **Not yet verified / next implementation task** | Protocol proof exists; usable browser workflow still to implement/validate |
| GIF upload | **Not verified** | Converter/source code is not proof of badge compatibility |
| Video upload | **Not verified** | Existing source path requires physical validation |
| OTA configuration/model resolution | **Unresolved** | E05-specific vendor model/serial mapping remains unproven |
| Firmware check/download | **Not verified** | No validated E05 firmware response/download |
| Firmware OTA transfer/update | **Not verified; keep disabled** | Correct update engine and end-to-end behavior not established |

## Where development stands

The original 1.3.3 connection blocker is resolved. We should not spend more time repeating the ActivityCompat fix or treating RCSP as unproven. The immediate next development phase is:

1. Inspect the current app implementation and identify which JieLi file-operation calls are already wired to the UI.
2. Build a proper storage/file-browser screen using the demonstrated RCSP read/list operations.
3. Show storage name, online state, file names, sizes, and transfer progress where the SDK exposes them.
4. Add safe file read/export to phone storage, with cancellation and disconnect handling.
5. Preserve the proven JPEG upload path and expose it as a normal media-upload workflow.
6. Add operation-level protocol logging and export so the app records command, response, result, and timing for each file operation.
7. Test representative files and confirm the uploaded image appears/works on the physical E05.
8. Investigate GIF conversion/packaging only after the normal image workflow is stable.
9. Resume OTA discovery separately; keep firmware flashing disabled until the E05-specific update route, image, and transfer engine are proven.

## Evidence discipline and remaining unknowns

- SDK callback success is evidence that the transfer task completed; it is not by itself proof that the E05 rendered or activated the file.
- The 28,969-byte JPEG upload is one successful sample, not a universal format/size compatibility result.
- The file-read capture proves one successful read operation, not complete directory traversal or a finished file manager.
- GIF and video support remain unverified on the badge.
- Firmware model mapping, firmware download URL, firmware image integrity, OTA engine selection, and update/reboot behavior remain unresolved.
- Do not enable firmware flashing or claim firmware-update capability until those conditions are tested and documented.

## Related records

- [Implementation roadmap](e05-utility-implementation-roadmap.md)
- [BLE capture analysis](ble-capture-analysis-2026-11-30.md)
- [USB storage observations](usb-storage-observations.md)
- [General findings](findings.md)
- [Investigation timeline](timeline.md)
