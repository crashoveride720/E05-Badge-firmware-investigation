package org.e05.diagnostic;

import androidx.core.widget.NestedScrollView;
import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;
import android.text.format.DateFormat;
import android.bluetooth.BluetoothStatusCodes;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Intent;
import android.content.ClipData;
import android.content.Context;
import android.content.BroadcastReceiver;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.jieli.bluetooth.bean.BluetoothOption;
import com.jieli.bluetooth.bean.file.op.CreateFileParam;
import com.jieli.bluetooth.constant.BluetoothConstant;
import com.jieli.bluetooth.constant.StateCode;
import com.jieli.bluetooth.impl.rcsp.RCSPController;
import com.jieli.bluetooth.impl.rcsp.file.FileOpImpl;
import com.jieli.bluetooth.interfaces.bluetooth.BluetoothCallbackImpl;
import com.jieli.bluetooth.interfaces.rcsp.callback.BTRcspEventCallback;
import com.jieli.bluetooth.interfaces.rcsp.callback.OnTaskStateListener;
import com.jieli.bluetooth.utils.JL_Log;
import com.jieli.filebrowse.bean.SDCardBean;
import com.jieli.filebrowse.bean.FileStruct;
import com.jieli.filebrowse.bean.Folder;
import com.jieli.filebrowse.FileBrowseManager;
import com.jieli.filebrowse.interfaces.FileObserver;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;

public class MainActivity extends Activity {
    private static final int REQ_PERMS = 40;
    private static final int REQ_SAVE_DUMP = 41;
    private static final int REQ_SAVE_FIRMWARE = 42;
    private static final int REQ_SAVE_USB = 43;
    private static final int REQ_SAVE_TRAFFIC = 44;
    private static final int REQ_PICK_PHOTO = 45;
    private static final int REQ_PICK_GIF = 46;
    private static final int REQ_EXPORT_FIRMWARE = 47;
    private static final int REQ_PICK_VIDEO = 48;
    private static final int REQ_SAVE_DIAGNOSTICS = 49;
    private static final UUID E05_SERVICE_UUID = UUID.fromString("c2e6fd00-e966-1000-8000-bef9c223df6a");
    private static final UUID E05_WRITE_UUID = UUID.fromString("c2e6fd02-e966-1000-8000-bef9c223df6a");
    private static final UUID E05_NOTIFY_UUID = UUID.fromString("c2e6fd01-e966-1000-8000-bef9c223df6a");
    private static final String ACTION_USB_PERMISSION = "org.e05.diagnostic.USB_PERMISSION";
    private static final String E05_SERVICE = "c2e6fd00-e966-1000-8000-bef9c223df6a";
    private static final UUID DEVICE_INFO_SERVICE = UUID.fromString("0000180a-0000-1000-8000-00805f9b34fb");
    private static final UUID BATTERY_SERVICE = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb");
    private static final UUID CCCD = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Map<String, BluetoothDevice> discovered = new ConcurrentHashMap<>();
    private final Map<String, String> values = new LinkedHashMap<>();
    private final List<BluetoothGattCharacteristic> readQueue = new ArrayList<>();
    private final Queue<BluetoothGattDescriptor> descriptorQueue = new ArrayDeque<>();
    private final ByteArrayOutputStream proprietaryCapture = new ByteArrayOutputStream();
    private BluetoothAdapter adapter;
    private UsbManager usbManager;
    private UsbDevice usbDevice;
    private UsbMassStorageReader.Result usbResult;
    private Button usbInspectButton, usbExportButton;
    private Button trafficToggleButton, trafficSaveButton;
    private Button rcspConnectButton, storageManagerButton, browseFilesButton, photoUploadButton, a2dProbeButton, videoInfoButton, gifUploadButton, videoUploadButton, bindButton;
    private Button otaCheckButton, firmwareDownloadButton, firmwareExportButton, firmwareUpdateButton;
    private int a2dSequence;
    private int videoDialWidth;
    private int videoDialHeight;
    private int videoDialBackgroundSupport;
    private int videoDialBackgroundState;
    private boolean gifTransferActive;
    private boolean firmwareUpdateActive;
    private E05JieliOtaManager jieliOtaManager;
    private int deviceSerialNumber;
    private int devicePlatform;
    private byte[] deviceFunctionBytes = new byte[0];
    private String deviceUiVersion = "";
    private boolean deviceFunctionBit37;
    private int deviceBindState;
    private String devicePactVersion = "";
    private String deviceFirmwareVersion = "";
    private QixA2dVideoTransfer qixVideoTransfer;
    private OtaClient.CheckResult otaCheckResult;
    private OtaClient.DownloadResult firmwareDownloadResult;
    private byte[] a2dRxPending = new byte[0];
    private final Queue<byte[]> a2dWriteQueue = new ArrayDeque<>();
    private boolean a2dWriteQueueActive;
    private RCSPController rcspController;
    private SDCardBean selectedStorage;
    private FileBrowseManager fileBrowseManager;
    private AlertDialog fileBrowserDialog;
    private ArrayAdapter<String> fileBrowserAdapter;
    private final Map<String, FileStruct> remoteFileByLabel = new LinkedHashMap<>();
    private SDCardBean browsingStorage;

    private boolean rcspConnected;
    private boolean photoTransferActive;
    private boolean photoPreparationActive;
    private final Queue<File> pendingPhotoUploads = new ArrayDeque<>();
    private int photoUploadTotal;
    private int photoUploadDone;
    private final TrafficRecorder trafficRecorder = new TrafficRecorder();
    private boolean usbReceiverRegistered;
    private BluetoothLeScanner scanner;
    private BluetoothGatt gatt;
    private BluetoothDevice selected;
    private TextView status;
    private TextView output;
    private Button scanButton, connectButton, readButton, dumpButton, firmwareButton, diagnosticsExportButton;
    private boolean rcspConnecting;
    private final Runnable rcspConnectTimeout = () -> {
        if (rcspConnecting && !rcspConnected) {
            rcspConnecting = false;
            CrashDiagnostics.log("RCSP", "Connection attempt timed out after 25 seconds; device=" + safeSelectedAddress());
            setStatus("JieLi RCSP did not report a connection within 25 seconds. Export diagnostics for analysis.");
            append("RCSP connection timeout. The app remains available; no automatic retry was started.");
            refreshButtons();
        }
    };
    private boolean scanning;
    private boolean connected;
    private int readIndex;
    private boolean initialReadsStarted;

    private final BroadcastReceiver usbReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (ACTION_USB_PERMISSION.equals(action)) {
                UsbDevice device = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE);
                boolean granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false);
                if (granted && device != null) readUsbStorage(device);
                else setStatus("USB permission was not granted.");
            } else if (UsbManager.ACTION_USB_DEVICE_DETACHED.equals(action)) {
                UsbDevice detached = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE);
                if (usbDevice != null && detached != null && usbDevice.getDeviceId() == detached.getDeviceId()) {
                    usbResult = null; usbDevice = null;
                    append("USB device disconnected. Keep the E05 display awake during storage reads.");
                    refreshButtons();
                }
            }
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        CrashDiagnostics.install(getApplicationContext());
        CrashDiagnostics.log("LIFECYCLE", "MainActivity.onCreate; savedState=" + (state != null));
        buildUi();
        BluetoothManager manager = (BluetoothManager) getSystemService(BLUETOOTH_SERVICE);
        adapter = manager == null ? null : manager.getAdapter();
        usbManager = (UsbManager) getSystemService(USB_SERVICE);
        // Keep the native diagnostic BLE path isolated from the JieLi SDK.
        // The vendor SDK is initialized only when the user explicitly selects RCSP.
        IntentFilter usbFilter = new IntentFilter(ACTION_USB_PERMISSION);
        usbFilter.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(usbReceiver, usbFilter, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(usbReceiver, usbFilter);
        usbReceiverRegistered = true;
        setStatus("Ready. This build contains no advertising or analytics SDKs.");
        append("Firmware export is a raw capture of bytes the badge exposes. A complete firmware image is not yet verified.");
        refreshButtons();
    }

    private void initializeRcsp() {
        CrashDiagnostics.log("RCSP", "Initialization requested");
        append("Initializing JieLi RCSP SDK...");
        try {
            boolean sdkAlreadyInitialized = RCSPController.isInit();
            CrashDiagnostics.log("RCSP", "SDK already initialized=" + sdkAlreadyInitialized);
            BluetoothOption option = BluetoothOption.createDefaultOption()
                    .setPriority(BluetoothOption.PREFER_BLE)
                    .setMandatoryUseBLE(true)
                    .setUseDeviceAuth(true)
                    .setMtu(BluetoothConstant.BLE_MTU_MAX)
                    .setBleScanMode(2);
            CrashDiagnostics.log("RCSP", "Bluetooth options created; BLE mandatory, device auth enabled.");
            if (!RCSPController.isInit()) {
                CrashDiagnostics.log("RCSP", "Calling RCSPController.init");
                RCSPController.init(getApplicationContext(), option);
                CrashDiagnostics.log("RCSP", "RCSPController.init returned");
            }
            rcspController = RCSPController.getInstance();
            if (rcspController == null) throw new IllegalStateException("RCSPController.getInstance() returned null");
            CrashDiagnostics.log("RCSP", "Controller acquired; registering RCSP event callback");
            rcspController.addBTRcspEventCallback(rcspEventCallback);
            if (rcspController.getBtOperation() == null) throw new IllegalStateException("JieLi Bluetooth operation is null");
            CrashDiagnostics.log("RCSP", "Registering Bluetooth callback");
            rcspController.getBtOperation().registerBluetoothCallback(rcspBluetoothCallback);
            JL_Log.setTagPrefix("E05");
            JL_Log.setLogOutput(line -> {
                String value = line == null ? "" : line;
                trafficRecorder.record("JIE LI SDK", "BIDIRECTIONAL", "SDK_LOG", null, null,
                        value.getBytes(StandardCharsets.UTF_8), null, null);
                if (!value.isEmpty()) CrashDiagnostics.log("JIELI_SDK", value.length() > 3000 ? value.substring(0, 3000) : value);
            });
            CrashDiagnostics.log("RCSP", "SDK initialization and callback registration completed");
            append("JieLi RCSP SDK initialized. Persistent diagnostics and traffic capture are active.");
        } catch (RuntimeException | LinkageError e) {
            rcspController = null;
            CrashDiagnostics.log("RCSP_INIT_FAILURE", "JieLi SDK initialization failed", e);
            append("JieLi RCSP initialization failed: " + e.getClass().getSimpleName() + ": " + e.getMessage());
            setStatus("JieLi initialization failed. Export diagnostic log (button 21).");
        }
    }

    private final BTRcspEventCallback rcspEventCallback = new BTRcspEventCallback() {
        @Override public void onConnection(BluetoothDevice device, int state) {
            trafficRecorder.record("JIE LI RCSP", "LOCAL", "CONNECTION_STATE", null, null, null, state,
                    device == null ? null : device.getAddress());
            runOnUiThread(() -> {
                rcspConnected = state == StateCode.CONNECTION_OK;
                if (rcspConnected) {
                    rcspConnecting = false;
                    handler.removeCallbacks(rcspConnectTimeout);
                }
                CrashDiagnostics.log("RCSP_CALLBACK", "onConnection state=" + state + ", connected=" + rcspConnected
                        + ", device=" + (device == null ? "unknown" : device.getAddress()));
                if (!rcspConnected) {
                    videoDialWidth = 0;
                    videoDialHeight = 0;
                    videoDialBackgroundSupport = 0;
                    videoDialBackgroundState = 0;
                    a2dRxPending = new byte[0];
                    a2dWriteQueue.clear();
                    a2dWriteQueueActive = false;
                }
                setStatus(rcspConnected ? "JieLi RCSP connected. Internal storage is available for upload."
                        : "JieLi RCSP connection state: " + state);
                append("RCSP connection state=" + state + (device == null ? "" : " device=" + device.getAddress()));
                refreshButtons();
            });
        }

    };

    private final BluetoothCallbackImpl rcspBluetoothCallback = new BluetoothCallbackImpl() {
        @Override public void onBleWriteStatus(BluetoothDevice device, UUID service, UUID characteristic,
                                               byte[] data, int status) {
            trafficRecorder.record("BLE/RCSP", "PHONE_TO_BADGE", "WRITE",
                    service == null ? null : service.toString(),
                    characteristic == null ? null : characteristic.toString(), data, status,
                    device == null ? null : device.getAddress());
            if (E05_SERVICE_UUID.equals(service) && E05_WRITE_UUID.equals(characteristic)) {
                onA2dBleWriteStatus(data, status);
            }
        }

        @Override public void onBleDataNotification(BluetoothDevice device, UUID service,
                                                     UUID characteristic, byte[] data) {
            trafficRecorder.record("BLE/RCSP", "BADGE_TO_PHONE", "NOTIFICATION",
                    service == null ? null : service.toString(),
                    characteristic == null ? null : characteristic.toString(), data, 0,
                    device == null ? null : device.getAddress());
            if (E05_SERVICE_UUID.equals(service) && E05_NOTIFY_UUID.equals(characteristic)) {
                consumeA2dNotification(data);
            }
        }

        @Override public void onSppDataNotification(BluetoothDevice device, byte[] data) {
            trafficRecorder.record("SPP/RCSP", "BADGE_TO_PHONE", "NOTIFICATION",
                    null, null, data, 0, device == null ? null : device.getAddress());
        }
    };

    private void connectRcsp() {
        CrashDiagnostics.log("RCSP", "Button 10 pressed; selected=" + safeSelectedAddress()
                + ", connected=" + rcspConnected + ", connecting=" + rcspConnecting);
        if (rcspConnecting) {
            setStatus("JieLi RCSP connection is already in progress.");
            return;
        }
        if (!hasBluetoothPermissions()) {
            requestBluetoothPermissions();
            return;
        }
        if (selected == null) {
            setStatus("Scan for the E05 first.");
            return;
        }
        if (rcspController == null) initializeRcsp();
        if (rcspController == null) {
            setStatus("JieLi RCSP initialization failed. See diagnostic output.");
            return;
        }
        try {
            if (gatt != null) {
                try { gatt.disconnect(); } catch (Exception ignored) { }
                try { gatt.close(); } catch (Exception ignored) { }
                gatt = null;
                connected = false;
            }
            rcspConnected = false;
            a2dSequence = 0;
            a2dRxPending = new byte[0];
            a2dWriteQueue.clear();
            a2dWriteQueueActive = false;
            videoDialWidth = 0;
            videoDialHeight = 0;
            videoDialBackgroundSupport = 0;
            videoDialBackgroundState = 0;
            refreshButtons();
            setStatus("Connecting through JieLi RCSP...");
            rcspConnecting = true;
            refreshButtons();
            CrashDiagnostics.log("RCSP", "Calling connectDevice; protocol=BLE; device=" + safeSelectedAddress());
            trafficRecorder.record("JIE LI RCSP", "PHONE_TO_BADGE", "CONNECT_REQUEST",
                    null, null, null, null, selected.getAddress());
            rcspController.connectDevice(selected, BluetoothConstant.PROTOCOL_TYPE_BLE);
            CrashDiagnostics.log("RCSP", "connectDevice returned without synchronous exception");
            handler.removeCallbacks(rcspConnectTimeout);
            handler.postDelayed(rcspConnectTimeout, 25000);
        } catch (RuntimeException | LinkageError e) {
            rcspConnecting = false;
            handler.removeCallbacks(rcspConnectTimeout);
            CrashDiagnostics.log("RCSP_CONNECT_FAILURE", "JieLi connectDevice failed", e);
            setStatus("RCSP connect failed: " + e.getClass().getSimpleName() + ": " + e.getMessage());
            append("Connection request failed. Diagnostic details were saved locally.");
            refreshButtons();
        }
    }

    private String safeSelectedAddress() {
        try { return selected == null ? "none" : selected.getAddress(); }
        catch (SecurityException e) { return "permission-denied"; }
    }

    private void sendBindRequest() {
        if (!rcspConnected) {
            setStatus("Connect through JieLi RCSP before requesting device identity.");
            return;
        }
        byte[] payload = new byte[13];
        // ZRun's bind request encodes non-Chinese language in bit 1 and 12-hour
        // format in bit 2. The flags are inverted from the human-readable settings.
        int languageCode = "zh".equalsIgnoreCase(Locale.getDefault().getLanguage()) ? 0 : 1;
        int hourSystem = DateFormat.is24HourFormat(this) ? 0 : 1;
        payload[0] = (byte) ((hourSystem << 2) | (languageCode << 1));
        long deviceId = buildZrunCompatibleDeviceId();
        for (int i = 0; i < 6; i++) {
            byte value = (byte) ((deviceId >>> (8 * i)) & 0xFF);
            payload[1 + i] = value;
            payload[7 + i] = value;
        }
        byte[] frame = buildA2dFrame(0x60, payload, false);
        trafficRecorder.record("QIX_A2D", "PHONE_TO_BADGE", "BIND_REQUEST",
                E05_SERVICE_UUID.toString(), E05_WRITE_UUID.toString(), frame, null,
                "device_id=" + Long.toUnsignedString(deviceId));
        boolean queued = sendA2dFrame(frame);
        setStatus(queued ? "Identity/bind request sent; waiting for E05 response."
                : "Identity/bind request could not be queued.");
    }

    private long buildZrunCompatibleDeviceId() {
        String[] properties = new String[] {
                Build.BOARD, Build.BRAND, Build.DEVICE, Build.DISPLAY, Build.HOST,
                Build.ID, Build.MANUFACTURER, Build.MODEL, Build.PRODUCT
        };
        StringBuilder value = new StringBuilder("35");
        for (String property : properties) {
            value.append((property == null ? 0 : property.length()) % 10);
        }
        return Integer.toUnsignedLong(value.toString().hashCode());
    }

    private void parseBindResponse(byte[] payload) {
        if (payload == null || payload.length < 23) {
            append("E05 bind response is incomplete: " + (payload == null ? 0 : payload.length)
                    + " bytes; vendor parser requires at least 23.");
            return;
        }
        otaCheckResult = null;
        firmwareDownloadResult = null;
        deviceBindState = payload[0] & 0xFF;
        devicePactVersion = decodePaddedAscii(payload, 1, 3);
        deviceFirmwareVersion = decodePaddedAscii(payload, 4, 10);

        int pactValue = 0;
        try {
            pactValue = Integer.parseInt(devicePactVersion.replace(".", ""));
        } catch (NumberFormatException ignored) { }

        devicePlatform = payload[14] & 0xFF;
        deviceSerialNumber = payload[15] & 0xFF;
        if (pactValue >= 26) {
            if (payload.length < 17) {
                append("E05 bind response is too short for the 16-bit serial field.");
                return;
            }
            deviceSerialNumber |= (payload[16] & 0xFF) << 8;
        }

        int uiOffset = -1;
        if (pactValue >= 29) uiOffset = 29;
        else if (pactValue >= 27) uiOffset = 25;
        else if (pactValue >= 26) uiOffset = 21;
        if (pactValue >= 29 && payload.length < 33) {
            append("E05 bind response protocol " + devicePactVersion + " requires 33 bytes; received "
                    + payload.length + ". OTA identity is incomplete.");
            return;
        }
        deviceUiVersion = uiOffset >= 0 && payload.length >= uiOffset + 4
                ? decodePaddedAscii(payload, uiOffset, 4) : "";
        deviceFunctionBytes = pactValue >= 29 && payload.length >= 33
                ? Arrays.copyOfRange(payload, 25, 33) : new byte[0];
        deviceFunctionBit37 = deviceFunctionBytes.length == 8
                && ((deviceFunctionBytes[4] >>> 5) & 0x01) != 0;

        trafficRecorder.record("QIX_A2D", "BADGE_TO_PHONE", "BIND_RESPONSE",
                E05_SERVICE_UUID.toString(), E05_NOTIFY_UUID.toString(), payload, deviceBindState,
                "serial=" + deviceSerialNumber + ", firmware=" + deviceFirmwareVersion
                        + ", ui=" + deviceUiVersion + ", pact=" + devicePactVersion
                        + ", platform=" + devicePlatform + ", function_config2=" + bytesToHex(deviceFunctionBytes)
                        + ", function_bit37=" + deviceFunctionBit37);
        runOnUiThread(() -> {
            setStatus("E05 identity received: serial " + deviceSerialNumber
                    + ", firmware " + deviceFirmwareVersion);
            append("E05 bind response: state=" + deviceBindState
                    + ", pact=" + devicePactVersion
                    + ", firmware=" + deviceFirmwareVersion
                    + ", serial=" + deviceSerialNumber
                    + ", platform=" + devicePlatform
                    + ", function_config2=" + bytesToHex(deviceFunctionBytes)
                    + ", function_bit37=" + deviceFunctionBit37
                    + ", UI_version=" + (deviceUiVersion.isEmpty() ? "(not available)" : deviceUiVersion));
            refreshButtons();
        });
    }

    private String decodePaddedAscii(byte[] data, int offset, int length) {
        int end = offset + length;
        while (end > offset && data[end - 1] == 0) end--;
        return new String(data, offset, end - offset, StandardCharsets.US_ASCII).trim();
    }

    private int readIntBigEndian(byte[] data, int offset) {
        return ((data[offset] & 0xFF) << 24)
                | ((data[offset + 1] & 0xFF) << 16)
                | ((data[offset + 2] & 0xFF) << 8)
                | (data[offset + 3] & 0xFF);
    }

    private String firmwareExtensionFromUrl(String downloadUrl) {
        try {
            String path = new java.net.URL(downloadUrl).getPath();
            int dot = path.lastIndexOf('.');
            if (dot >= 0 && dot < path.length() - 1) {
                String extension = path.substring(dot).toLowerCase(Locale.US);
                if (extension.matches("\\.(ufw|bfu|bin|fw|img)")) return extension;
            }
        } catch (Exception ignored) { }
        return ".bin";
    }

    private void confirmFirmwareUpdate() {
        // Keep the button handler explicit: this build can check/download firmware,
        // but must not flash an image until the E05 OTA transport is hardware-verified.
        startFirmwareUpdate();
    }

    private void startFirmwareUpdate() {
        firmwareUpdateActive = false;
        String reason = "Firmware flashing is disabled. The recovered Qix C0-C5 protocol is "
                + "the video-dial media-transfer path; the original ZRun Qix OTAManager/JieLi OTA "
                + "transport bridge and downloaded package compatibility are not yet verified on E05 hardware.";
        trafficRecorder.record("OTA", "LOCAL", "FIRMWARE_FLASH_BLOCKED",
                null, null, null, null, reason);
        append(reason);
        setStatus("Firmware package check/download is available. Flashing remains disabled pending E05 hardware validation.");
        refreshButtons();
    }

    private void startJieliFirmwareUpdate() {
        firmwareUpdateActive = true;
        refreshButtons();
        setStatus("Starting JieLi OTA using the downloaded firmware package...");
        try {
            jieliOtaManager = new E05JieliOtaManager(this, selected,
                    firmwareDownloadResult.file.getAbsolutePath(), new E05JieliOtaManager.Listener() {
                @Override public void onStart() {
                    trafficRecorder.record("JIELI_OTA", "PHONE_TO_BADGE", "OTA_START",
                            E05_SERVICE_UUID.toString(), E05_WRITE_UUID.toString(), null, null,
                            firmwareDownloadResult.file.getName());
                    runOnUiThread(() -> setStatus("JieLi OTA started."));
                }

                @Override public void onNeedReconnect(String sourceAddress, boolean needReconnect) {
                    trafficRecorder.record("JIELI_OTA", "LOCAL", "OTA_RECONNECT_REQUEST",
                            null, null, null, null, "source=" + sourceAddress + ", required=" + needReconnect);
                    runOnUiThread(() -> setStatus("JieLi OTA requested reconnect: " + needReconnect));
                }

                @Override public void onProgress(int percent, float speed) {
                    trafficRecorder.record("JIELI_OTA", "PHONE_TO_BADGE", "OTA_PROGRESS",
                            E05_SERVICE_UUID.toString(), E05_WRITE_UUID.toString(), null, percent,
                            "speed=" + speed);
                    runOnUiThread(() -> setStatus("JieLi firmware update: " + percent + "%"));
                }

                @Override public void onComplete() {
                    runOnUiThread(() -> {
                        firmwareUpdateActive = false;
                        releaseJieliOtaManager();
                        trafficRecorder.record("JIELI_OTA", "BADGE_TO_PHONE", "OTA_COMPLETE",
                                E05_SERVICE_UUID.toString(), E05_NOTIFY_UUID.toString(), null, 100, null);
                        setStatus("JieLi firmware update completed. Reconnect and read E05 identity again.");
                        refreshButtons();
                    });
                }

                @Override public void onCancelled() {
                    runOnUiThread(() -> {
                        firmwareUpdateActive = false;
                        releaseJieliOtaManager();
                        setStatus("JieLi firmware update cancelled.");
                        refreshButtons();
                    });
                }

                @Override public void onError(String message) {
                    runOnUiThread(() -> {
                        firmwareUpdateActive = false;
                        releaseJieliOtaManager();
                        trafficRecorder.record("JIELI_OTA", "LOCAL", "OTA_ERROR",
                                null, null, null, null, message);
                        setStatus("JieLi firmware update failed: " + message);
                        refreshButtons();
                    });
                }
            });
            jieliOtaManager.start();
        } catch (Exception e) {
            firmwareUpdateActive = false;
            releaseJieliOtaManager();
            setStatus("Cannot start JieLi OTA: " + e.getMessage());
            refreshButtons();
        }
    }

    private void releaseJieliOtaManager() {
        if (jieliOtaManager != null) {
            try { jieliOtaManager.release(); } catch (Exception ignored) { }
            jieliOtaManager = null;
        }
    }

    private void checkFirmwareUpdate() {
        if (deviceSerialNumber == 0 || deviceFirmwareVersion == null || deviceFirmwareVersion.isEmpty()) {
            setStatus("Read E05 identity first (button 15).");
            return;
        }
        otaCheckButton.setEnabled(false);
        setStatus("Resolving E05 OTA model and checking the ZRun update service...");
        final int serial = deviceSerialNumber;
        final String version = deviceFirmwareVersion;
        new Thread(() -> {
            try {
                OtaClient.CheckResult result = OtaClient.checkFirmware(
                        MainActivity.this, serial, version, trafficRecorder);
                runOnUiThread(() -> {
                    otaCheckResult = result;
                    firmwareDownloadResult = null;
                    append("OTA check request: " + result.requestJson);
                    append("OTA check response: code=" + result.responseCode + ", message=" + result.message
                            + ", model=" + result.resolvedModel
                            + ", mapping_applied=" + result.mappingApplied
                            + ", current=" + result.firmwareVersion);
                    if (result.hasDownload()) {
                        append("Firmware available: " + result.upgradeTitle
                                + ", target=" + result.upgradeVersion
                                + ", size=" + result.upgradeSize
                                + ", URL=" + result.downloadAddress);
                        setStatus("Firmware package available. Review details, then download it.");
                    } else {
                        append("OTA response body: " + result.responseJson);
                        setStatus("OTA check completed; server did not provide a firmware download URL.");
                    }
                    refreshButtons();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    setStatus("Firmware check failed: " + e.getMessage());
                    append("Firmware check failed: " + e);
                    refreshButtons();
                });
            }
        }, "E05-OTA-Check").start();
    }

    private void downloadFirmwarePackage() {
        if (otaCheckResult == null || !otaCheckResult.hasDownload()) {
            setStatus("Run the firmware check first.");
            return;
        }
        firmwareDownloadButton.setEnabled(false);
        setStatus("Downloading firmware package from the OTA server...");
        String targetVersion = otaCheckResult.upgradeVersion == null
                ? "unknown" : otaCheckResult.upgradeVersion.replaceAll("[^A-Za-z0-9._-]", "_");
        String extension = firmwareExtensionFromUrl(otaCheckResult.downloadAddress);
        File destination = new File(getCacheDir(), "e05-firmware-" + targetVersion + extension);
        String downloadUrl = otaCheckResult.downloadAddress;
        new Thread(() -> {
            try {
                OtaClient.DownloadResult result = OtaClient.downloadFirmware(
                        downloadUrl, destination, trafficRecorder);
                runOnUiThread(() -> {
                    firmwareDownloadResult = result;
                    append("Firmware package downloaded: " + result.bytes + " bytes"
                            + ", SHA-256=" + result.sha256
                            + ", content-type=" + result.contentType
                            + ", final-url=" + result.finalUrl
                            + ", cache-file=" + result.file.getAbsolutePath());
                    setStatus("Firmware package downloaded and recorded. Flashing remains locked pending package and transport validation.");
                    refreshButtons();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    setStatus("Firmware download failed: " + e.getMessage());
                    append("Firmware download failed: " + e);
                    refreshButtons();
                });
            }
        }, "E05-OTA-Download").start();
    }

    private void exportFirmwarePackage() {
        if (firmwareDownloadResult == null || firmwareDownloadResult.file == null
                || !firmwareDownloadResult.file.isFile()) {
            setStatus("Download the firmware package first.");
            return;
        }
        String version = otaCheckResult == null || otaCheckResult.upgradeVersion == null
                ? "download" : otaCheckResult.upgradeVersion.replaceAll("[^A-Za-z0-9._-]", "_");
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/octet-stream");
        intent.putExtra(Intent.EXTRA_TITLE, "e05-firmware-" + version + ".bin");
        startActivityForResult(intent, REQ_EXPORT_FIRMWARE);
    }

    private void copyFirmwareToUri(Uri destinationUri) throws Exception {
        if (firmwareDownloadResult == null || firmwareDownloadResult.file == null) {
            throw new IllegalStateException("No downloaded firmware file is available.");
        }
        try (InputStream input = new FileInputStream(firmwareDownloadResult.file);
             OutputStream output = getContentResolver().openOutputStream(destinationUri, "w")) {
            if (output == null) throw new IllegalStateException("Cannot open export destination.");
            byte[] buffer = new byte[32768];
            int read;
            while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
            output.flush();
        }
    }

    private void chooseGif() {
        if (!rcspConnected) {
            setStatus("Connect through JieLi RCSP before uploading a GIF.");
            return;
        }
        if (videoDialWidth <= 0 || videoDialHeight <= 0) {
            setStatus("Query video-dial capabilities first (button 13).");
            queryVideoDialInfo();
            return;
        }
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/gif");
        startActivityForResult(intent, REQ_PICK_GIF);
    }

    private void processGifUri(Uri uri) {
        if (!rcspConnected || videoDialWidth <= 0 || videoDialHeight <= 0) {
            setStatus("The E05 connection or video-dial capabilities are unavailable.");
            return;
        }
        if (gifTransferActive) {
            setStatus("A GIF/video-dial transfer is already active.");
            return;
        }
        gifTransferActive = true;
        refreshButtons();
        setStatus("Converting GIF to E05 MJPEG AVI...");
        new Thread(() -> {
            File aviFile = new File(getCacheDir(), "gif_" + (System.currentTimeMillis() / 1000L) + "_push.avi");
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) throw new IllegalStateException("Cannot open selected GIF.");
                GifToAviConverter.convert(in, aviFile, videoDialWidth, videoDialHeight);
                byte[] packageBytes = QixVideoPackage.build(
                        aviFile, videoDialWidth, videoDialHeight, videoDialBackgroundSupport);
                runOnUiThread(() -> {
                    append("GIF converted: AVI=" + aviFile.length() + " bytes, Qix package="
                            + packageBytes.length + " bytes, display=" + videoDialWidth + "x" + videoDialHeight
                            + ", background_support=" + videoDialBackgroundSupport);
                    startQixVideoTransfer(packageBytes);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    gifTransferActive = false;
                    setStatus("GIF conversion failed: " + e.getMessage());
                    append("GIF conversion failed: " + e);
                    refreshButtons();
                });
            }
        }, "E05-GIF-Convert").start();
    }

    private void chooseVideo() {
        if (!rcspConnected) {
            setStatus("Connect through JieLi RCSP before uploading a video.");
            return;
        }
        if (videoDialWidth <= 0 || videoDialHeight <= 0) {
            setStatus("Query video-dial capabilities first (button 13).");
            queryVideoDialInfo();
            return;
        }
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("video/*");
        startActivityForResult(intent, REQ_PICK_VIDEO);
    }

    private void processVideoUri(Uri uri) {
        if (!rcspConnected || videoDialWidth <= 0 || videoDialHeight <= 0) {
            setStatus("The E05 connection or video-dial capabilities are unavailable.");
            return;
        }
        if (gifTransferActive) {
            setStatus("A GIF/video-dial transfer is already active.");
            return;
        }
        gifTransferActive = true;
        refreshButtons();
        setStatus("Converting video to E05 MJPEG AVI (audio is not transferred)...");
        new Thread(() -> {
            File aviFile = new File(getCacheDir(), "video_" + (System.currentTimeMillis() / 1000L) + "_push.avi");
            try {
                VideoToAviConverter.convert(this, uri, aviFile, videoDialWidth, videoDialHeight);
                byte[] packageBytes = QixVideoPackage.build(
                        aviFile, videoDialWidth, videoDialHeight, videoDialBackgroundSupport);
                runOnUiThread(() -> {
                    append("Video converted: AVI=" + aviFile.length() + " bytes, Qix package="
                            + packageBytes.length + " bytes, display=" + videoDialWidth + "x" + videoDialHeight
                            + ", background_support=" + videoDialBackgroundSupport);
                    startQixVideoTransfer(packageBytes);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    gifTransferActive = false;
                    setStatus("Video conversion failed: " + e.getMessage());
                    append("Video conversion failed: " + e);
                    refreshButtons();
                });
            }
        }, "E05-Video-Convert").start();
    }

    private void startQixVideoTransfer(byte[] packageBytes) {
        qixVideoTransfer = new QixA2dVideoTransfer(this::sendA2dFrame, new QixA2dVideoTransfer.Listener() {
            @Override public void onProgress(int percent, int acknowledgedBytes, int totalBytes) {
                trafficRecorder.record("QIX_A2D_VIDEO", "PHONE_TO_BADGE", "TRANSFER_PROGRESS",
                        E05_SERVICE_UUID.toString(), E05_WRITE_UUID.toString(), null, percent,
                        acknowledgedBytes + "/" + totalBytes);
                runOnUiThread(() -> setStatus("GIF/video-dial upload: " + percent + "%"));
            }

            @Override public void onComplete() {
                runOnUiThread(() -> {
                    gifTransferActive = false;
                    qixVideoTransfer = null;
                    trafficRecorder.record("QIX_A2D_VIDEO", "BADGE_TO_PHONE", "TRANSFER_COMPLETE",
                            E05_SERVICE_UUID.toString(), E05_NOTIFY_UUID.toString(), null, 100, null);
                    setStatus("GIF/video-dial transfer completed. Verify playback on the E05.");
                    append("Qix video-dial transfer completed.");
                    refreshButtons();
                });
            }

            @Override public void onError(String message) {
                runOnUiThread(() -> {
                    gifTransferActive = false;
                    trafficRecorder.record("QIX_A2D_VIDEO", "LOCAL", "TRANSFER_ERROR",
                            null, null, null, null, message);
                    setStatus("GIF/video-dial transfer failed: " + message);
                    append("Qix video-dial transfer failed: " + message);
                    qixVideoTransfer = null;
                    refreshButtons();
                });
            }
        });
        trafficRecorder.record("QIX_A2D_VIDEO", "PHONE_TO_BADGE", "TRANSFER_START",
                E05_SERVICE_UUID.toString(), E05_WRITE_UUID.toString(), null, null,
                "package_bytes=" + packageBytes.length);
        if (!qixVideoTransfer.start(packageBytes)) {
            gifTransferActive = false;
            qixVideoTransfer = null;
            refreshButtons();
        }
    }

    private synchronized boolean sendA2dFrame(byte[] frame) {
        if (!rcspConnected || rcspController == null || selected == null || frame == null
                || a2dWriteQueueActive || !a2dWriteQueue.isEmpty()) return false;
        for (int offset = 0; offset < frame.length; offset += 20) {
            int end = Math.min(frame.length, offset + 20);
            a2dWriteQueue.add(Arrays.copyOfRange(frame, offset, end));
        }
        a2dWriteQueueActive = true;
        sendNextA2dWrite();
        return true;
    }

    private synchronized void sendNextA2dWrite() {
        byte[] fragment = a2dWriteQueue.peek();
        if (fragment == null) {
            a2dWriteQueueActive = false;
            return;
        }
        boolean accepted = rcspController.getBtOperation().writeDataToBLEDevice(
                selected, E05_SERVICE_UUID, E05_WRITE_UUID, fragment);
        if (!accepted) {
            a2dWriteQueue.clear();
            a2dWriteQueueActive = false;
            if (qixVideoTransfer != null) qixVideoTransfer.fail("BLE write characteristic rejected a data fragment.");
            else runOnUiThread(() -> setStatus("E05 A2D BLE write was rejected."));
        }
    }

    private synchronized void onA2dBleWriteStatus(byte[] data, int statusCode) {
        if (!a2dWriteQueueActive || data == null) return;
        byte[] expected = a2dWriteQueue.peek();
        if (expected == null || !Arrays.equals(expected, data)) return;
        if (statusCode != 0) {
            a2dWriteQueue.clear();
            a2dWriteQueueActive = false;
            if (qixVideoTransfer != null) qixVideoTransfer.fail("BLE write failed with status " + statusCode);
            else runOnUiThread(() -> setStatus("A2D BLE write failed: " + statusCode));
            return;
        }
        a2dWriteQueue.poll();
        if (a2dWriteQueue.isEmpty()) a2dWriteQueueActive = false;
        else sendNextA2dWrite();
    }

    private synchronized void consumeA2dNotification(byte[] fragment) {
        if (fragment == null || fragment.length == 0) return;
        byte[] joined = new byte[a2dRxPending.length + fragment.length];
        System.arraycopy(a2dRxPending, 0, joined, 0, a2dRxPending.length);
        System.arraycopy(fragment, 0, joined, a2dRxPending.length, fragment.length);
        int cursor = 0;
        while (cursor < joined.length) {
            while (cursor < joined.length && (joined[cursor] & 0xFF) != 0x9E) cursor++;
            if (joined.length - cursor < 6) break;
            int payloadLength = (joined[cursor + 4] & 0xFF) | ((joined[cursor + 5] & 0xFF) << 8);
            if (payloadLength > 65500) {
                cursor++;
                continue;
            }
            int frameLength = payloadLength + 6;
            if (joined.length - cursor < frameLength) break;
            byte[] frame = Arrays.copyOfRange(joined, cursor, cursor + frameLength);
            int checksum = 0;
            for (int i = 2; i < frame.length; i++) checksum = (checksum + (frame[i] & 0xFF)) & 0xFF;
            if (checksum != (frame[1] & 0xFF)) {
                trafficRecorder.record("QIX_A2D", "BADGE_TO_PHONE", "CHECKSUM_ERROR",
                        E05_SERVICE_UUID.toString(), E05_NOTIFY_UUID.toString(), frame, checksum,
                        "frame_checksum=" + (frame[1] & 0xFF));
                cursor++;
                continue;
            }
            cursor += frameLength;
            handleA2dFrame(frame);
        }
        a2dRxPending = Arrays.copyOfRange(joined, cursor, joined.length);
        if (a2dRxPending.length > 65536) a2dRxPending = new byte[0];
    }

    private void handleA2dFrame(byte[] frame) {
        if (frame.length < 6) return;
        int command = frame[3] & 0xFF;
        int payloadLength = (frame[4] & 0xFF) | ((frame[5] & 0xFF) << 8);
        if (frame.length != payloadLength + 6) return;
        byte[] payload = Arrays.copyOfRange(frame, 6, frame.length);
        trafficRecorder.record("QIX_A2D", "BADGE_TO_PHONE", "FRAME",
                E05_SERVICE_UUID.toString(), E05_NOTIFY_UUID.toString(), frame, null,
                String.format(Locale.US, "command=0x%02X payload_length=%d", command, payloadLength));
        if (command == 0x61) {
            parseBindResponse(payload);
        }
        if (command == 0x49 && payload.length >= 8) {
            videoDialWidth = readUInt16LE(payload, 0);
            videoDialHeight = readUInt16LE(payload, 2);
            videoDialBackgroundSupport = readUInt16LE(payload, 4);
            videoDialBackgroundState = readUInt16LE(payload, 6);
            runOnUiThread(() -> {
                setStatus("E05 video-dial mode: " + videoDialWidth + "x" + videoDialHeight
                        + ", background support " + videoDialBackgroundSupport);
                append("Video-dial info: " + videoDialWidth + "x" + videoDialHeight
                        + ", background_support=" + videoDialBackgroundSupport
                        + ", background_state=" + videoDialBackgroundState);
                refreshButtons();
            });
        }
        QixA2dVideoTransfer transfer = qixVideoTransfer;
        if (transfer != null && (command == 0xC1 || command == 0xC3 || command == 0xC5)) {
            transfer.onResponse(command, payload);
        }
    }

    private int readUInt16LE(byte[] data, int offset) {
        return (data[offset] & 0xFF) | ((data[offset + 1] & 0xFF) << 8);
    }

    private void choosePhoto() {
        if (!rcspConnected) {
            setStatus("Connect through JieLi RCSP before uploading a photo.");
            return;
        }
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(intent, REQ_PICK_PHOTO);
    }

    private File normalizePhoto(Uri uri) throws Exception {
        String mime = getContentResolver().getType(uri);
        if (mime != null && mime.equalsIgnoreCase("image/gif")) {
            throw new IllegalArgumentException("Animated GIFs use a separate video-dial transfer path; GIF upload is not enabled in this build.");
        }
        Bitmap source;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IllegalStateException("Cannot open selected image.");
            source = BitmapFactory.decodeStream(in);
        }
        if (source == null) throw new IllegalArgumentException("Selected file is not a supported bitmap image.");
        int side = Math.min(source.getWidth(), source.getHeight());
        Bitmap square = Bitmap.createBitmap(source, (source.getWidth() - side) / 2,
                (source.getHeight() - side) / 2, side, side);
        Bitmap scaled = Bitmap.createScaledBitmap(square, 368, 368, true);
        long epochSeconds = System.currentTimeMillis() / 1000L;
        File outputFile = new File(getCacheDir(), "f_" + epochSeconds + "_" + System.currentTimeMillis() + ".jpg");
        try (FileOutputStream out = new FileOutputStream(outputFile)) {
            if (!scaled.compress(Bitmap.CompressFormat.JPEG, 92, out)) {
                throw new IllegalStateException("JPEG encoding failed.");
            }
            out.flush();
        }
        if (source != square) source.recycle();
        if (scaled != square) square.recycle();
        if (scaled != source) scaled.recycle();
        trafficRecorder.record("FILE", "PHONE_LOCAL", "PHOTO_PREPARED", null, null, null, null,
                "name=" + outputFile.getName() + ", bytes=" + outputFile.length() + ", dimensions=368x368");
        runOnUiThread(() -> append("Prepared " + outputFile.getName() + " (" + outputFile.length() + " bytes, 368x368 JPEG)."));
        return outputFile;
    }

    private void prepareAndQueuePhotos(List<Uri> uris) {
        if (uris == null || uris.isEmpty()) return;
        pendingPhotoUploads.clear();
        photoUploadTotal = uris.size();
        photoUploadDone = 0;
        photoPreparationActive = true;
        refreshButtons();
        setStatus("Preparing " + photoUploadTotal + " selected image(s)...");
        new Thread(() -> {
            List<File> prepared = new ArrayList<>();
            try {
                for (Uri uri : uris) prepared.add(normalizePhoto(uri));
                runOnUiThread(() -> {
                    photoPreparationActive = false;
                    pendingPhotoUploads.addAll(prepared);
                    append("Prepared " + prepared.size() + " image(s). Uploading sequentially to avoid overlapping RCSP transfers.");
                    startNextPhotoTransfer();
                });
            } catch (Exception e) {
                for (File file : prepared) try { file.delete(); } catch (Exception ignored) { }
                runOnUiThread(() -> {
                    photoPreparationActive = false;
                    pendingPhotoUploads.clear();
                    setStatus("Photo preparation failed: " + e.getMessage());
                    append("Photo preparation failed: " + e);
                    refreshButtons();
                });
            }
        }, "E05-Photo-Prepare").start();
    }

    private void startNextPhotoTransfer() {
        File next = pendingPhotoUploads.poll();
        if (next == null) {
            photoTransferActive = false;
            photoPreparationActive = false;
            setStatus("Photo batch complete: " + photoUploadDone + "/" + photoUploadTotal + " uploaded.");
            append("Photo batch complete: " + photoUploadDone + "/" + photoUploadTotal + ".");
            refreshButtons();
            return;
        }
        setStatus("Uploading photo " + (photoUploadDone + 1) + " of " + photoUploadTotal + "...");
        startPhotoTransfer(next);
    }

    private void failPhotoQueue(String message) {
        pendingPhotoUploads.clear();
        photoTransferActive = false;
        photoPreparationActive = false;
        setStatus(message);
        append(message);
        refreshButtons();
    }


    private void showStorageManager() {
        if (!rcspConnected || rcspController == null) {
            setStatus("Connect through JieLi RCSP before viewing E05 storage.");
            return;
        }
        try {
            FileOpImpl fileOp = FileOpImpl.instance(rcspController.getRcspOp());
            List<SDCardBean> storages = fileOp.getOnlineStorage();
            if (storages == null || storages.isEmpty()) {
                setStatus("JieLi returned no storage entries.");
                append("Storage inventory: empty or unavailable.");
                trafficRecorder.record("RCSP_STORAGE", "BADGE_TO_PHONE", "STORAGE_LIST_EMPTY",
                        null, null, null, null, "getOnlineStorage returned no entries");
                return;
            }
            List<SDCardBean> available = new ArrayList<>();
            List<String> labels = new ArrayList<>();
            for (SDCardBean storage : storages) {
                if (storage == null) continue;
                available.add(storage);
                String label = storage.getName() + " | " + (storage.isOnline() ? "online" : "offline")
                        + " | " + (storage.isFlash() ? "internal flash" : "removable/other")
                        + " | handler " + storage.getDevHandler();
                labels.add(label);
                trafficRecorder.record("RCSP_STORAGE", "BADGE_TO_PHONE", "STORAGE_ENTRY",
                        null, null, null, null, label);
            }
            if (available.isEmpty()) {
                setStatus("No usable storage entries were returned.");
                return;
            }
            String[] options = labels.toArray(new String[0]);
            new AlertDialog.Builder(this)
                    .setTitle("E05 storage — select upload destination")
                    .setItems(options, (dialog, which) -> {
                        selectedStorage = available.get(which);
                        append("Selected E05 storage destination: " + options[which]);
                        trafficRecorder.record("RCSP_STORAGE", "LOCAL", "STORAGE_SELECTED",
                                null, null, null, null, options[which]);
                        setStatus("Upload destination: " + selectedStorage.getName());
                    })
                    .setNegativeButton("Close", null)
                    .show();
            append("E05 storage inventory returned " + available.size() + " entr" + (available.size() == 1 ? "y." : "ies."));
            setStatus("Storage inventory loaded. Select the destination for uploads.");
        } catch (RuntimeException | LinkageError e) {
            CrashDiagnostics.log("RCSP_STORAGE_FAILURE", "Unable to query online storage", e);
            setStatus("Storage query failed: " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }


    // Directory listing follows the pinned JieLi RCSP SDK V4.2.0 API.
    private final FileObserver e05FileObserver = new FileObserver() {
        @Override public void onFileReceiver(List<FileStruct> files) {
            runOnUiThread(() -> {
                if (files == null || fileBrowserAdapter == null) return;
                for (FileStruct file : files) {
                    if (file == null) continue;
                    String label = (file.isFile() ? "[FILE] " : "[DIR] ") + file.getName();
                    remoteFileByLabel.put(label, file);
                    fileBrowserAdapter.add(label);
                }
                append("E05 directory returned " + files.size() + " entries.");
            });
        }
        @Override public void onFileReadStop(boolean isEnd) {
            runOnUiThread(() -> setStatus(isEnd ? "Directory listing complete." : "Directory page loaded."));
        }
        @Override public void onFileReadStart() { runOnUiThread(() -> setStatus("Reading E05 directory...")); }
        @Override public void onFileReadFailed(int reason) {
            runOnUiThread(() -> { setStatus("E05 directory read failed: " + reason); append("FileBrowseManager error: " + reason); });
        }
        @Override public void onSdCardStatusChange(List<SDCardBean> cards) {
            runOnUiThread(() -> append("E05 storage status changed."));
        }
        @Override public void OnFlayCallback(boolean success) { }
    };

    private void chooseStorageForBrowsing() {
        if (!rcspConnected || rcspController == null) {
            setStatus("Connect using JieLi RCSP before browsing files.");
            return;
        }
        try {
            FileOpImpl op = FileOpImpl.instance(rcspController.getRcspOp());
            List<SDCardBean> online = op.getOnlineStorage();
            List<SDCardBean> choices = new ArrayList<>();
            List<String> labels = new ArrayList<>();
            if (online != null) for (SDCardBean card : online) {
                if (card != null && card.isOnline()) {
                    choices.add(card);
                    labels.add(card.getName() + " — handler " + card.getDevHandler());
                }
            }
            if (choices.isEmpty()) { setStatus("The E05 reported no online storage."); return; }
            new AlertDialog.Builder(this).setTitle("Select E05 storage")
                    .setItems(labels.toArray(new String[0]), (d, which) -> openRemoteBrowser(choices.get(which)))
                    .setNegativeButton("Cancel", null).show();
        } catch (Exception e) { setStatus("Cannot enumerate E05 storage: " + e.getMessage()); }
    }

    private void openRemoteBrowser(SDCardBean storage) {
        try {
            FileOpImpl op = FileOpImpl.instance(rcspController.getRcspOp());
            fileBrowseManager = FileBrowseManager.getInstance();
            browsingStorage = storage;
            remoteFileByLabel.clear();
            LinearLayout content = new LinearLayout(this);
            content.setOrientation(LinearLayout.VERTICAL);
            TextView path = new TextView(this);
            path.setPadding(16, 12, 16, 12);
            path.setText(storage.getName() + " /");
            content.addView(path);
            ListView list = new ListView(this);
            fileBrowserAdapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, new ArrayList<>());
            list.setAdapter(fileBrowserAdapter);
            content.addView(list, new LinearLayout.LayoutParams(-1, (int)(420 * getResources().getDisplayMetrics().density)));
            fileBrowserDialog = new AlertDialog.Builder(this).setTitle("E05 file browser")
                    .setView(content).setNegativeButton("Close", null)
                    .setNeutralButton("Back", (d, w) -> {
                        if (fileBrowseManager != null && browsingStorage != null) {
                            int result = fileBrowseManager.backBrowse(browsingStorage, true);
                            append("Back navigation result: " + result);
                        }
                    }).create();
            list.setOnItemClickListener((parent, view, position, id) -> {
                String label = fileBrowserAdapter.getItem(position);
                FileStruct item = remoteFileByLabel.get(label);
                if (item == null) return;
                if (!item.isFile()) {
                    int result = fileBrowseManager.appenBrowse(item, browsingStorage);
                    append("Entered folder " + item.getName() + " (result " + result + ").");
                    if (result == 0) { remoteFileByLabel.clear(); fileBrowserAdapter.clear(); }
                } else showRemoteFileDetails(item);
            });
            fileBrowseManager.addFileObserver(e05FileObserver);
            Folder current = op.getCurrentFolder(storage);
            if (current == null) {
                setStatus("The SDK has no current folder for this storage.");
                append("Browse initialization stopped: getCurrentFolder returned null.");
            } else {
                int result = fileBrowseManager.listFiles(current, 0);
                setStatus("Directory request submitted (result " + result + ").");
            }
            fileBrowserDialog.setOnDismissListener(d -> {
                if (fileBrowseManager != null) fileBrowseManager.removeFileObserver(e05FileObserver);
                fileBrowserAdapter = null;
                fileBrowserDialog = null;
            });
            fileBrowserDialog.show();
        } catch (Exception | LinkageError e) {
            setStatus("E05 file browser failed: " + e.getClass().getSimpleName() + ": " + e.getMessage());
            append("Browser error: " + e);
        }
    }

    private void showRemoteFileDetails(FileStruct file) {
        String details = "Name: " + file.getName()
                + "\nType: file"
                + "\nStorage: " + (browsingStorage == null ? "unknown" : browsingStorage.getName())
                + "\nDevice index: " + file.getDevIndex()
                + "\nCluster: " + file.getCluster()
                + "\n\nThe SDK browser returns metadata. The readBigFile method exists, but the ReadFileParam byte-output contract has not yet been confirmed for this E05 firmware. Export is intentionally not invoked until verified.";
        new AlertDialog.Builder(this).setTitle("Remote file").setMessage(details)
                .setPositiveButton("OK", null).show();
        trafficRecorder.record("RCSP_STORAGE", "LOCAL", "REMOTE_FILE_SELECTED", null, null,
                null, null, "name=" + file.getName() + ", cluster=" + file.getCluster()
                        + ", devIndex=" + file.getDevIndex());
    }

    private void startPhotoTransfer(File file) {
        if (!rcspConnected || file == null || !file.isFile()) {
            failPhotoQueue("RCSP is not connected or a prepared photo is missing.");
            return;
        }
        try {
            FileOpImpl fileOp = FileOpImpl.instance(rcspController.getRcspOp());
            List<SDCardBean> storages = fileOp.getOnlineStorage();
            SDCardBean target = selectedStorage != null && selectedStorage.isOnline() ? selectedStorage : null;
            if (storages != null) {
                for (SDCardBean storage : storages) {
                    if (storage != null && storage.isOnline() && storage.isFlash()) {
                        target = storage;
                        break;
                    }
                }
                if (target == null) {
                    for (SDCardBean storage : storages) {
                        if (storage != null && storage.isOnline()) {
                            target = storage;
                            break;
                        }
                    }
                }
            }
            if (target == null) {
                failPhotoQueue("E05 reported no online writable storage through JieLi FileOp.");
                append("Online storage list: " + (storages == null ? "null" : storages.size()));
                return;
            }
            BluetoothDevice usingDevice = rcspController.getUsingDevice();
            if (usingDevice == null) {
                failPhotoQueue("JieLi SDK has no active device selected.");
                return;
            }
            CreateFileParam param = new CreateFileParam(usingDevice, file, target);
            photoTransferActive = true;
            refreshButtons();
            trafficRecorder.record("RCSP_FILE_TRANSFER", "PHONE_TO_BADGE", "UPLOAD_START",
                    null, null, null, null, "file=" + file.getName() + ", size=" + file.length()
                            + ", internal_flash=" + target.isFlash()
                            + ", dev_handler=" + target.getDevHandler());
            append("Starting photo upload to " + (target.isFlash() ? "internal flash" : "online storage")
                    + " (handler " + target.getDevHandler() + ").");
            fileOp.createBigFile(param, new OnTaskStateListener() {
                @Override public void onStart() {
                    trafficRecorder.record("RCSP_FILE_TRANSFER", "PHONE_TO_BADGE", "UPLOAD_STARTED",
                            null, null, null, null, file.getName());
                    runOnUiThread(() -> setStatus("Uploading photo to E05..."));
                }
                @Override public void onProgress(int progress) {
                    trafficRecorder.record("RCSP_FILE_TRANSFER", "PHONE_TO_BADGE", "UPLOAD_PROGRESS",
                            null, null, null, progress, file.getName());
                    runOnUiThread(() -> setStatus("Photo upload: " + progress + "%"));
                }
                @Override public void onStop() {
                    trafficRecorder.record("RCSP_FILE_TRANSFER", "PHONE_TO_BADGE", "UPLOAD_COMPLETE",
                            null, null, null, null, file.getName());
                    runOnUiThread(() -> {
                        photoTransferActive = false;
                        photoUploadDone++;
                        append("Photo upload task completed: " + file.getName()
                                + " (" + photoUploadDone + "/" + photoUploadTotal + ").");
                        startNextPhotoTransfer();
                    });
                }
                @Override public void onCancel(int reason) {
                    trafficRecorder.record("RCSP_FILE_TRANSFER", "PHONE_TO_BADGE", "UPLOAD_CANCELLED",
                            null, null, null, reason, file.getName());
                    runOnUiThread(() -> {
                        failPhotoQueue("Photo upload cancelled: " + reason);
                    });
                }
                @Override public void onError(int code, String message) {
                    trafficRecorder.record("RCSP_FILE_TRANSFER", "PHONE_TO_BADGE", "UPLOAD_ERROR",
                            null, null, null, code, message);
                    runOnUiThread(() -> {
                        failPhotoQueue("Photo upload failed: " + code + " " + message);
                    });
                }
            });
        } catch (Exception e) {
            failPhotoQueue("Photo upload could not start: " + e.getMessage());
            append("Photo upload setup error: " + e);
        }
    }

    private void queryPictureSize() {
        if (!rcspConnected || rcspController == null || selected == null) {
            setStatus("Connect through JieLi RCSP before querying the display.");
            return;
        }
        byte[] frame = buildA2dFrame(0xDA, new byte[0], false);
        trafficRecorder.record("QIX_A2D", "PHONE_TO_BADGE", "QUERY_PICTURE_SIZE",
                E05_SERVICE_UUID.toString(), E05_WRITE_UUID.toString(), frame, null, selected.getAddress());
        boolean queued = sendA2dFrame(frame);
        append("A2D picture-size query " + (queued ? "queued" : "rejected")
                + ": " + bytesToHex(frame));
        setStatus(queued ? "Display-size query sent; waiting for E05 response."
                : "Display-size query was rejected by the BLE transport.");
    }

    private void queryVideoDialInfo() {
        if (!rcspConnected || rcspController == null || selected == null) {
            setStatus("Connect through JieLi RCSP before querying video-dial capabilities.");
            return;
        }
        byte[] frame = buildA2dFrame(0x49, new byte[0], true);
        trafficRecorder.record("QIX_A2D", "PHONE_TO_BADGE", "QUERY_VIDEO_DIAL_INFO",
                E05_SERVICE_UUID.toString(), E05_WRITE_UUID.toString(), frame, null, selected.getAddress());
        boolean queued = sendA2dFrame(frame);
        append("Video-dial capability query " + (queued ? "queued" : "rejected")
                + ": " + bytesToHex(frame));
        setStatus(queued ? "Video-dial capability query sent; waiting for E05 response."
                : "Video-dial capability query was rejected by the BLE transport.");
    }

    private byte[] buildA2dFrame(int command, byte[] payload, boolean configRequest) {
        int sequence = a2dSequence & 0x0F;
        a2dSequence = (a2dSequence + 1) & 0x0F;
        int totalFrameLength = payload.length + 6;
        boolean fitsSingleBlePacket = totalFrameLength <= 20;
        int flags = ((sequence & 0x0F) << 3)
                | (configRequest ? 0x80 : 0x00)
                | (fitsSingleBlePacket ? 0x04 : 0x00)
                | 0x02;
        byte[] body = new byte[payload.length + 4];
        body[0] = (byte) flags;
        body[1] = (byte) (command & 0xFF);
        body[2] = (byte) (payload.length & 0xFF);
        body[3] = (byte) ((payload.length >>> 8) & 0xFF);
        System.arraycopy(payload, 0, body, 4, payload.length);
        int checksum = 0;
        for (byte value : body) checksum = (checksum + (value & 0xFF)) & 0xFF;
        byte[] frame = new byte[body.length + 2];
        frame[0] = (byte) 0x9E;
        frame[1] = (byte) checksum;
        System.arraycopy(body, 0, frame, 2, body.length);
        return frame;
    }

    private String bytesToHex(byte[] bytes) {
        if (bytes == null) return "";
        StringBuilder out = new StringBuilder(bytes.length * 3);
        for (byte value : bytes) out.append(String.format(Locale.US, "%02X ", value & 0xFF));
        return out.toString().trim();
    }

    private void buildUi() {
        // The outer ScrollView must contain the heading, status, and every action
        // button. Previously only the diagnostic output was scrollable, leaving
        // the lower controls unreachable on shorter phone displays.
        ScrollView pageScroll = new ScrollView(this);
        pageScroll.setFillViewport(false);
        pageScroll.setVerticalScrollBarEnabled(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(20, 18, 20, 18);
        pageScroll.addView(root, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        TextView heading = new TextView(this);
        heading.setText("E05 UTILITY");
        heading.setTextSize(23);
        heading.setPadding(0, 0, 0, 10);
        root.addView(heading);
        status = new TextView(this);
        status.setTextSize(14);
        status.setPadding(0, 0, 0, 12);
        root.addView(status);
        scanButton = addButton(root, "1. Scan for E05");
        connectButton = addButton(root, "2. Connect");
        readButton = addButton(root, "3. Read device information");
        dumpButton = addButton(root, "4. Save device information");
        firmwareButton = addButton(root, "5. Save firmware capture (.bin)");
        usbInspectButton = addButton(root, "6. Inspect E05 USB storage (read-only)");
        usbExportButton = addButton(root, "7. Export USB files (.zip)");
        trafficToggleButton = addButton(root, "8. Start traffic capture");
        trafficSaveButton = addButton(root, "9. Save traffic capture (.json)");
        rcspConnectButton = addButton(root, "10. Connect using JieLi RCSP");
        storageManagerButton = addButton(root, "11. View E05 storage");
        browseFilesButton = addButton(root, "12. Browse E05 files");
        diagnosticsExportButton = addButton(root, "22. Export diagnostic log (.txt)");
        photoUploadButton = addButton(root, "12. Upload photo(s) to E05");
        a2dProbeButton = addButton(root, "13. Query E05 display size (A2D)");
        videoInfoButton = addButton(root, "14. Query video-dial capabilities");
        gifUploadButton = addButton(root, "15. Upload animated GIF to E05");
        videoUploadButton = addButton(root, "16. Upload video file to E05");
        bindButton = addButton(root, "17. Read E05 identity (bind request)");
        otaCheckButton = addButton(root, "18. Check for firmware update");
        firmwareDownloadButton = addButton(root, "19. Download firmware package");
        firmwareExportButton = addButton(root, "20. Export downloaded firmware package");
        firmwareUpdateButton = addButton(root, "21. Firmware flashing disabled (validation pending)");
        scanButton.setOnClickListener(v -> startScan());
        connectButton.setOnClickListener(v -> connectSelected());
        readButton.setOnClickListener(v -> readDeviceInformation());
        dumpButton.setOnClickListener(v -> saveDump());
        firmwareButton.setOnClickListener(v -> saveFirmwareCapture());
        usbInspectButton.setOnClickListener(v -> inspectUsbStorage());
        usbExportButton.setOnClickListener(v -> saveUsbExport());
        trafficToggleButton.setOnClickListener(v -> toggleTrafficCapture());
        trafficSaveButton.setOnClickListener(v -> saveTrafficCapture());
        rcspConnectButton.setOnClickListener(v -> connectRcsp());
        storageManagerButton.setOnClickListener(v -> showStorageManager());
        browseFilesButton.setOnClickListener(v -> chooseStorageForBrowsing());
        diagnosticsExportButton.setOnClickListener(v -> exportDiagnostics());
        photoUploadButton.setOnClickListener(v -> choosePhoto());
        a2dProbeButton.setOnClickListener(v -> queryPictureSize());
        videoInfoButton.setOnClickListener(v -> queryVideoDialInfo());
        gifUploadButton.setOnClickListener(v -> chooseGif());
        videoUploadButton.setOnClickListener(v -> chooseVideo());
        bindButton.setOnClickListener(v -> sendBindRequest());
        otaCheckButton.setOnClickListener(v -> checkFirmwareUpdate());
        firmwareDownloadButton.setOnClickListener(v -> downloadFirmwarePackage());
        firmwareExportButton.setOnClickListener(v -> exportFirmwarePackage());

        // Keep diagnostic text in its own bounded viewport so it cannot make
        // the action-button page unnecessarily long.
        output = new TextView(this);
        output.setTextSize(13);
        output.setTextIsSelectable(true);
        output.setPadding(0, 14, 0, 0);
        int logHeight = (int) (160 * getResources().getDisplayMetrics().density);
        root.addView(output, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, logHeight));
        setContentView(pageScroll);
    }

    private Button addButton(LinearLayout parent, String label) {
        Button b = new Button(this);
        b.setText(label);
        parent.addView(b, new LinearLayout.LayoutParams(-1, -2));
        return b;
    }

    private void setStatus(String text) {
        status.setText(text);
    }

    private void append(String text) {
        output.append(text + "\n");
    }

    private void refreshButtons() {
        if (scanButton == null) return;
        scanButton.setEnabled(adapter != null && !scanning && !connected && !rcspConnected);
        connectButton.setEnabled(selected != null && !connected && !rcspConnected);
        connectButton.setText(connected ? "Connected" : "2. Connect");
        readButton.setEnabled(connected && gatt != null);
        dumpButton.setEnabled(!values.isEmpty());
        firmwareButton.setEnabled(proprietaryCapture.size() > 0);
        usbInspectButton.setEnabled(usbManager != null);
        usbExportButton.setEnabled(usbResult != null && !usbResult.files.isEmpty());
        trafficToggleButton.setText(trafficRecorder.isEnabled() ? "8. Stop traffic capture" : "8. Start traffic capture");
        trafficSaveButton.setEnabled(trafficRecorder.size() > 0);
        if (rcspConnectButton != null) {
            rcspConnectButton.setEnabled(selected != null && !rcspConnected && !rcspConnecting && !connected);
            rcspConnectButton.setText(rcspConnected ? "10. JieLi RCSP connected"
                    : (rcspConnecting ? "10. Connecting to E05..." : "10. Connect using JieLi RCSP"));
        }
        if (diagnosticsExportButton != null) diagnosticsExportButton.setEnabled(true);
        if (storageManagerButton != null) storageManagerButton.setEnabled(rcspConnected && !photoTransferActive && !gifTransferActive);
        if (browseFilesButton != null) browseFilesButton.setEnabled(rcspConnected && !photoTransferActive && !gifTransferActive);
        if (photoUploadButton != null) photoUploadButton.setEnabled(rcspConnected && !photoTransferActive
                && !photoPreparationActive && !gifTransferActive && !firmwareUpdateActive);
        if (a2dProbeButton != null) a2dProbeButton.setEnabled(rcspConnected && !photoTransferActive && !gifTransferActive && !firmwareUpdateActive);
        if (videoInfoButton != null) videoInfoButton.setEnabled(rcspConnected && !photoTransferActive && !gifTransferActive && !firmwareUpdateActive);
        if (gifUploadButton != null) gifUploadButton.setEnabled(rcspConnected && !gifTransferActive
                && !photoTransferActive && !photoPreparationActive && !firmwareUpdateActive && videoDialWidth > 0 && videoDialHeight > 0);
        if (videoUploadButton != null) videoUploadButton.setEnabled(rcspConnected && !gifTransferActive
                && !photoTransferActive && !photoPreparationActive && !firmwareUpdateActive
                && videoDialWidth > 0 && videoDialHeight > 0);
        if (bindButton != null) bindButton.setEnabled(rcspConnected && !gifTransferActive && !photoTransferActive && !firmwareUpdateActive);
        if (otaCheckButton != null) otaCheckButton.setEnabled(rcspConnected && deviceSerialNumber != 0
                && !deviceFirmwareVersion.isEmpty() && !gifTransferActive && !photoTransferActive && !firmwareUpdateActive);
        if (firmwareDownloadButton != null) firmwareDownloadButton.setEnabled(
                otaCheckResult != null && otaCheckResult.hasDownload() && firmwareDownloadResult == null);
        if (firmwareExportButton != null) firmwareExportButton.setEnabled(
                firmwareDownloadResult != null && firmwareDownloadResult.file != null
                        && firmwareDownloadResult.file.isFile());
        if (firmwareUpdateButton != null) {
            firmwareUpdateButton.setEnabled(false);
            firmwareUpdateButton.setText("19. Firmware flashing disabled (validation pending)");
        }
    }

    private boolean hasBluetoothPermissions() {
        if (Build.VERSION.SDK_INT < 31) {
            return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        }
        return checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestBluetoothPermissions() {
        if (Build.VERSION.SDK_INT >= 31) {
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT}, REQ_PERMS);
        } else {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, REQ_PERMS);
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == REQ_PERMS) {
            boolean ok = true;
            for (int result : results) ok &= result == PackageManager.PERMISSION_GRANTED;
            if (ok) startScan();
            else setStatus("Bluetooth permission denied. Grant Scan and Connect to use the badge.");
        }
    }

    private void startScan() {
        if (!hasBluetoothPermissions()) {
            requestBluetoothPermissions();
            return;
        }
        if (adapter == null || !adapter.isEnabled()) {
            setStatus("Bluetooth is unavailable or switched off.");
            return;
        }
        try {
            scanner = adapter.getBluetoothLeScanner();
            if (scanner == null) {
                setStatus("BLE scanner unavailable.");
                return;
            }
            discovered.clear();
            scanning = true;
            append("Scanning for nearby BLE devices...");
            setStatus("Scanning for E05 (15 seconds).");
            refreshButtons();
            ScanSettings settings = new ScanSettings.Builder()
                    .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                    .build();
            scanner.startScan(null, settings, scanCallback);
            handler.postDelayed(() -> stopScan("Scan complete."), 15000);
        } catch (SecurityException e) {
            setStatus("Bluetooth permission error: " + e.getMessage());
        } catch (Exception e) {
            setStatus("Scan failed: " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private final ScanCallback scanCallback = new ScanCallback() {
        @Override public void onScanResult(int callbackType, ScanResult result) {
            BluetoothDevice device = result.getDevice();
            String address;
            String name;
            try {
                address = device.getAddress();
                name = device.getName();
            } catch (SecurityException e) { return; }
            if (address == null) return;
            String shown = (name == null || name.trim().isEmpty()) ? "(unnamed)" : name;
            discovered.put(address, device);
            runOnUiThread(() -> {
                setStatus("Found " + discovered.size() + " BLE device(s). Select E05 from the list.");
                refreshButtons();
            });
        }
    };

    private void stopScan(String message) {
        if (!scanning) return;
        try { if (scanner != null) scanner.stopScan(scanCallback); } catch (SecurityException ignored) {}
        scanning = false;
        handler.removeCallbacksAndMessages(null);
        List<BluetoothDevice> devices = new ArrayList<>(discovered.values());
        if (devices.isEmpty()) {
            setStatus("No BLE devices found. Keep the badge awake and scan again.");
            refreshButtons();
            return;
        }
        String[] labels = new String[devices.size()];
        for (int i = 0; i < devices.size(); i++) {
            BluetoothDevice d = devices.get(i);
            String name;
            String address;
            try { name = d.getName(); address = d.getAddress(); }
            catch (SecurityException e) { name = "E05"; address = "permission required"; }
            labels[i] = (name == null ? "(unnamed)" : name) + "  |  " + address;
        }
        new AlertDialog.Builder(this).setTitle("Select the E05 badge")
                .setItems(labels, (dialog, which) -> {
                    selected = devices.get(which);
                    String n;
                    String a;
                    try { n = selected.getName(); a = selected.getAddress(); }
                    catch (SecurityException e) { n = "E05"; a = "unavailable"; }
                    setStatus("Selected: " + n + " (" + a + ")");
                    append("Selected device: " + n + " / " + a);
                    refreshButtons();
                }).setOnCancelListener(d -> setStatus(message)).show();
        refreshButtons();
    }

    private void connectSelected() {
        if (selected == null) return;
        if (!hasBluetoothPermissions()) {
            requestBluetoothPermissions();
            return;
        }
        try {
            setStatus("Connecting to " + selected.getAddress() + "...");
            trafficRecorder.record("BLE", "PHONE_TO_BADGE", "CONNECT_REQUEST", null, null, null, null, selected.getAddress());
            gatt = selected.connectGatt(this, false, gattCallback, BluetoothDevice.TRANSPORT_LE);
        } catch (SecurityException e) {
            setStatus("Bluetooth permission error: " + e.getMessage());
        } catch (Exception e) {
            setStatus("Connection failed: " + e.getMessage());
        }
    }

    private final BluetoothGattCallback gattCallback = new BluetoothGattCallback() {
        @Override public void onConnectionStateChange(BluetoothGatt bluetoothGatt, int statusCode, int newState) {
            runOnUiThread(() -> {
                trafficRecorder.record("BLE", "LOCAL", "CONNECTION_STATE", null, null, null, statusCode, "new_state=" + newState);
                if (statusCode != BluetoothGatt.GATT_SUCCESS) {
                    setStatus("GATT connection error: " + statusCode);
                    connected = false;
                    refreshButtons();
                    return;
                }
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    connected = true;
                    setStatus("Connected. Discovering services...");
                    refreshButtons();
                    try { bluetoothGatt.discoverServices(); }
                    catch (SecurityException e) { setStatus("Permission error discovering services."); }
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    connected = false;
                    setStatus("Disconnected.");
                    refreshButtons();
                }
            });
        }

        @Override public void onServicesDiscovered(BluetoothGatt bluetoothGatt, int statusCode) {
            runOnUiThread(() -> {
                if (statusCode != BluetoothGatt.GATT_SUCCESS) {
                    setStatus("Service discovery failed: " + statusCode);
                    return;
                }
                // Discovery is deliberately passive. Do not subscribe to every
                // notification characteristic or read every readable attribute
                // automatically: some badge characteristics are vendor-specific,
                // and the initial bulk GATT sequence obscures connection failures.
                readQueue.clear();
                descriptorQueue.clear();
                readIndex = 0;
                initialReadsStarted = false;
                List<BluetoothGattService> services = bluetoothGatt.getServices();
                trafficRecorder.record("BLE", "BADGE_TO_PHONE", "SERVICE_DISCOVERY_COMPLETE", null, null, null, statusCode, "service_count=" + services.size());
                append("Discovered " + services.size() + " service(s):");
                for (BluetoothGattService service : services) {
                    append("SERVICE " + service.getUuid());
                    for (BluetoothGattCharacteristic ch : service.getCharacteristics()) {
                        append("  CHAR " + characteristicLabel(ch.getUuid()) + " [" + ch.getUuid() + "] " + propertyNames(ch.getProperties()));
                    }
                }
                setStatus("Connected. Services discovered. No automatic reads or notifications were started.");
            });
        }

        @Override public void onDescriptorWrite(BluetoothGatt bluetoothGatt, BluetoothGattDescriptor descriptor, int statusCode) {
            BluetoothGattCharacteristic ch = descriptor.getCharacteristic();
            trafficRecorder.record("BLE", "LOCAL", "DESCRIPTOR_WRITE_RESULT", ch.getService().getUuid().toString(), ch.getUuid().toString(), descriptor.getValue(), statusCode, "descriptor=" + descriptor.getUuid());
            runOnUiThread(() -> writeNextDescriptor());
        }

        @Override public void onCharacteristicWrite(BluetoothGatt bluetoothGatt, BluetoothGattCharacteristic characteristic, int statusCode) {
            trafficRecorder.record("BLE", "PHONE_TO_BADGE", "CHARACTERISTIC_WRITE_RESULT", characteristic.getService().getUuid().toString(), characteristic.getUuid().toString(), characteristic.getValue(), statusCode, null);
        }

        @Override public void onCharacteristicRead(BluetoothGatt bluetoothGatt, BluetoothGattCharacteristic characteristic, int statusCode) {
            byte[] value = characteristic.getValue();
            trafficRecorder.record("BLE", "BADGE_TO_PHONE", "CHARACTERISTIC_READ_RESPONSE", characteristic.getService().getUuid().toString(), characteristic.getUuid().toString(), value, statusCode, null);
            handleCharacteristicValue(characteristic, value, statusCode, true);
        }

        @Override public void onCharacteristicRead(BluetoothGatt bluetoothGatt, BluetoothGattCharacteristic characteristic, byte[] value, int statusCode) {
            trafficRecorder.record("BLE", "BADGE_TO_PHONE", "CHARACTERISTIC_READ_RESPONSE", characteristic.getService().getUuid().toString(), characteristic.getUuid().toString(), value, statusCode, null);
            handleCharacteristicValue(characteristic, value, statusCode, true);
        }

        @Override public void onCharacteristicChanged(BluetoothGatt bluetoothGatt, BluetoothGattCharacteristic characteristic) {
            byte[] value = characteristic.getValue();
            trafficRecorder.record("BLE", "BADGE_TO_PHONE", "NOTIFICATION_OR_INDICATION", characteristic.getService().getUuid().toString(), characteristic.getUuid().toString(), value, BluetoothGatt.GATT_SUCCESS, null);
            handleCharacteristicValue(characteristic, value, BluetoothGatt.GATT_SUCCESS, false);
        }

        @Override public void onCharacteristicChanged(BluetoothGatt bluetoothGatt, BluetoothGattCharacteristic characteristic, byte[] value) {
            trafficRecorder.record("BLE", "BADGE_TO_PHONE", "NOTIFICATION_OR_INDICATION", characteristic.getService().getUuid().toString(), characteristic.getUuid().toString(), value, BluetoothGatt.GATT_SUCCESS, null);
            handleCharacteristicValue(characteristic, value, BluetoothGatt.GATT_SUCCESS, false);
        }
    };

    private void writeNextDescriptor() {
        if (gatt == null) return;
        if (descriptorQueue.isEmpty()) {
            if (!initialReadsStarted) {
                initialReadsStarted = true;
                readNextCharacteristic();
            }
            return;
        }
        BluetoothGattDescriptor descriptor = descriptorQueue.poll();
        BluetoothGattCharacteristic characteristic = descriptor.getCharacteristic();
        int properties = characteristic.getProperties();
        byte[] enable = (properties & BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
                ? BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
                : BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE;
        trafficRecorder.record("BLE", "PHONE_TO_BADGE", "ENABLE_NOTIFICATION_DESCRIPTOR_WRITE", characteristic.getService().getUuid().toString(), characteristic.getUuid().toString(), enable, null, "descriptor=" + descriptor.getUuid());
        try {
            gatt.setCharacteristicNotification(characteristic, true);
            if (Build.VERSION.SDK_INT >= 33) {
                int result = gatt.writeDescriptor(descriptor, enable);
                if (result != BluetoothStatusCodes.SUCCESS) writeNextDescriptor();
            } else {
                descriptor.setValue(enable);
                if (!gatt.writeDescriptor(descriptor)) writeNextDescriptor();
            }
        } catch (SecurityException e) {
            runOnUiThread(() -> append("Notification setup denied for " + characteristic.getUuid()));
            writeNextDescriptor();
        }
    }

    // Route future file-transfer and OTA GATT writes through this method to log
    // exact outbound payload bytes before Android hands them to the Bluetooth stack.
    private boolean writeCharacteristicLogged(BluetoothGattCharacteristic characteristic, byte[] payload) {
        if (gatt == null || characteristic == null || payload == null) return false;
        trafficRecorder.record("BLE", "PHONE_TO_BADGE", "CHARACTERISTIC_WRITE_REQUEST",
                characteristic.getService().getUuid().toString(), characteristic.getUuid().toString(), payload, null, null);
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                return gatt.writeCharacteristic(characteristic, payload, characteristic.getWriteType())
                        == BluetoothStatusCodes.SUCCESS;
            }
            characteristic.setValue(payload);
            return gatt.writeCharacteristic(characteristic);
        } catch (SecurityException e) {
            trafficRecorder.record("BLE", "LOCAL", "CHARACTERISTIC_WRITE_SECURITY_EXCEPTION",
                    characteristic.getService().getUuid().toString(), characteristic.getUuid().toString(), payload, null, e.getMessage());
            return false;
        }
    }

    private void readDeviceInformation() {
        if (gatt == null || !connected) {
            setStatus("Connect to the badge first.");
            return;
        }
        values.clear();
        readQueue.clear();
        for (BluetoothGattService service : gatt.getServices()) {
            for (BluetoothGattCharacteristic characteristic : service.getCharacteristics()) {
                if ((characteristic.getProperties() & BluetoothGattCharacteristic.PROPERTY_READ) != 0) {
                    readQueue.add(characteristic);
                }
            }
        }
        readIndex = 0;
        readNextCharacteristic();
    }

    private void readNextCharacteristic() {
        if (gatt == null || readIndex >= readQueue.size()) {
            setStatus("Read complete. " + values.size() + " characteristic value(s) collected.");
            runOnUiThread(this::refreshButtons);
            return;
        }
        BluetoothGattCharacteristic characteristic = readQueue.get(readIndex++);
        trafficRecorder.record("BLE", "PHONE_TO_BADGE", "CHARACTERISTIC_READ_REQUEST", characteristic.getService().getUuid().toString(), characteristic.getUuid().toString(), null, null, null);
        try {
            boolean started = gatt.readCharacteristic(characteristic);
            if (!started) handler.postDelayed(this::readNextCharacteristic, 350);
        } catch (SecurityException e) {
            append("Read permission denied: " + characteristic.getUuid());
            handler.postDelayed(this::readNextCharacteristic, 100);
        }
    }

    private void handleCharacteristicValue(BluetoothGattCharacteristic characteristic, byte[] value, int statusCode, boolean continueReads) {
        if (value == null || statusCode != BluetoothGatt.GATT_SUCCESS) {
            if (continueReads) handler.post(this::readNextCharacteristic);
            return;
        }
        String serviceUuid = characteristic.getService().getUuid().toString();
        String charUuid = characteristic.getUuid().toString();
        String key = serviceUuid + "/" + charUuid;
        String hex = toHex(value);
        String decoded = printableAscii(value);
        if (characteristic.getUuid().toString().toLowerCase(Locale.US).endsWith("00002a19-0000-1000-8000-00805f9b34fb") && value.length > 0) {
            decoded = (value[0] & 0xff) + "%";
        }
        if (serviceUuid.equalsIgnoreCase(E05_SERVICE)) {
            synchronized (proprietaryCapture) {
                try { proprietaryCapture.write(value); } catch (Exception ignored) {}
            }
        }
        final String decodedValue = decoded;
        runOnUiThread(() -> {
            values.put(key, hex);
            append("VALUE " + characteristicLabel(characteristic.getUuid()) + " " + key);
            append("  HEX: " + hex);
            if (!decodedValue.isEmpty()) append("  VALUE: " + decodedValue);
            refreshButtons();
        });
        if (continueReads) handler.postDelayed(this::readNextCharacteristic, 150);
    }

    private String characteristicLabel(UUID uuid) {
        String id = uuid.toString().toLowerCase(Locale.US);
        if (id.endsWith("00002a29-0000-1000-8000-00805f9b34fb")) return "Manufacturer";
        if (id.endsWith("00002a24-0000-1000-8000-00805f9b34fb")) return "Model";
        if (id.endsWith("00002a25-0000-1000-8000-00805f9b34fb")) return "Serial number";
        if (id.endsWith("00002a26-0000-1000-8000-00805f9b34fb")) return "Firmware revision";
        if (id.endsWith("00002a27-0000-1000-8000-00805f9b34fb")) return "Hardware revision";
        if (id.endsWith("00002a28-0000-1000-8000-00805f9b34fb")) return "Software revision";
        if (id.endsWith("00002a50-0000-1000-8000-00805f9b34fb")) return "PnP ID";
        if (id.endsWith("00002a19-0000-1000-8000-00805f9b34fb")) return "Battery level";
        return "Characteristic";
    }

    private String propertyNames(int p) {
        List<String> names = new ArrayList<>();
        if ((p & BluetoothGattCharacteristic.PROPERTY_READ) != 0) names.add("READ");
        if ((p & BluetoothGattCharacteristic.PROPERTY_WRITE) != 0) names.add("WRITE");
        if ((p & BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) names.add("WRITE_NO_RESPONSE");
        if ((p & BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) names.add("NOTIFY");
        if ((p & BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0) names.add("INDICATE");
        return String.join("|", names);
    }

    private String toHex(byte[] bytes) {
        StringBuilder b = new StringBuilder();
        for (byte value : bytes) b.append(String.format(Locale.US, "%02X ", value & 0xff));
        return b.toString().trim();
    }

    private String printableAscii(byte[] bytes) {
        String s = new String(bytes, StandardCharsets.UTF_8).trim();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != '\n' && c != '\r' && c != '\t' && (c < 32 || c > 126)) return "";
        }
        return s;
    }


    // Read the badge's USB Mass Storage interface directly from Android USB Host.
    // UsbMassStorageReader issues read-only SCSI commands; it has no write path.
    private void inspectUsbStorage() {
        if (usbManager == null) {
            setStatus("USB Host is unavailable on this phone.");
            return;
        }
        UsbDevice candidate = null;
        for (UsbDevice device : usbManager.getDeviceList().values()) {
            if (UsbMassStorageReader.isMassStorage(device)) {
                candidate = device;
                if (device.getVendorId() == 0x0e46 && device.getProductId() == 0x4b55) break;
            }
        }
        if (candidate == null) {
            setStatus("No USB Mass Storage device found. Connect the E05 to the phone with a USB-OTG adapter and keep its display awake.");
            append("Expected E05 USB identity observed on the computer: 0e46:4b55 (Jieli BR35 UDISK).");
            return;
        }
        usbDevice = candidate;
        usbResult = null;
        refreshButtons();
        if (!usbManager.hasPermission(candidate)) {
            Intent permissionIntent = new Intent(ACTION_USB_PERMISSION);
            permissionIntent.setPackage(getPackageName());
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
            PendingIntent pending = PendingIntent.getBroadcast(this, 0, permissionIntent, flags);
            usbManager.requestPermission(candidate, pending);
            setStatus("Waiting for Android USB permission...");
        } else {
            readUsbStorage(candidate);
        }
    }

    private void readUsbStorage(UsbDevice device) {
        setStatus("Reading E05 USB storage in read-only mode...");
        append("Opening USB mass-storage interface. Keep the E05 display awake until the read completes.");
        new Thread(() -> {
            UsbDeviceConnection connection = null;
            try {
                connection = usbManager.openDevice(device);
                if (connection == null) throw new IllegalStateException("Android could not open the USB device.");
                UsbMassStorageReader.Result result = UsbMassStorageReader.read(device, connection);
                runOnUiThread(() -> {
                    usbResult = result;
                    setStatus("USB read complete: " + result.files.size() + " file(s), " + result.sectorCount + " sectors.");
                    append(result.deviceDescription + " | " + result.sectorSize + " bytes/sector | " + result.sectorCount + " sectors");
                    if (result.files.isEmpty()) append("No files found in the recognized FAT volume.");
                    for (UsbMassStorageReader.FileEntry file : result.files) {
                        append("FILE " + file.path + " | " + file.data.length + " bytes | SHA-256 " + file.sha256);
                    }
                    append("Read-only inspection complete. No delete, format, or write commands are implemented.");
                    refreshButtons();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    usbResult = null;
                    setStatus("USB inspection failed: " + e.getMessage());
                    append("Keep the E05 display awake, reconnect the OTG cable, and retry.");
                    refreshButtons();
                });
            } finally {
                if (connection != null) try { connection.close(); } catch (Exception ignored) {}
            }
        }, "E05-USB-read").start();
    }

    private void saveUsbExport() {
        if (usbResult == null || usbResult.files.isEmpty()) {
            toast("Inspect the E05 USB storage first.");
            return;
        }
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/zip");
        intent.putExtra(Intent.EXTRA_TITLE, "E05-USB-storage-export.zip");
        startActivityForResult(intent, REQ_SAVE_USB);
    }

    private void writeUsbZip(OutputStream outputStream) throws Exception {
        try (ZipOutputStream zip = new ZipOutputStream(outputStream)) {
            StringBuilder manifest = new StringBuilder();
            manifest.append("E05 USB STORAGE EXPORT\n");
            manifest.append("Read-only file-level export; not a raw disk image or firmware backup.\n");
            manifest.append("Device: ").append(usbResult.deviceDescription).append('\n');
            manifest.append("Sector size: ").append(usbResult.sectorSize).append('\n');
            manifest.append("Sector count: ").append(usbResult.sectorCount).append("\n\n");
            for (UsbMassStorageReader.FileEntry file : usbResult.files) {
                manifest.append(file.path).append("\t").append(file.data.length).append("\t").append(file.sha256).append('\n');
                zip.putNextEntry(new ZipEntry("files/" + file.path));
                zip.write(file.data);
                zip.closeEntry();
            }
            zip.putNextEntry(new ZipEntry("MANIFEST.txt"));
            zip.write(manifest.toString().getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
    }

    private void toggleTrafficCapture() {
        boolean next = !trafficRecorder.isEnabled();
        trafficRecorder.setEnabled(next);
        if (next) trafficRecorder.record("APP", "LOCAL", "CAPTURE_STARTED", null, null, null, null, "App-owned BLE and HTTP events");
        setStatus(next ? "Traffic capture started." : "Traffic capture paused.");
        refreshButtons();
    }

    private void exportDiagnostics() {
        CrashDiagnostics.log("EXPORT", "User requested diagnostic log export");
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TITLE, "E05-diagnostics.txt");
        startActivityForResult(intent, REQ_SAVE_DIAGNOSTICS);
    }

    private void saveTrafficCapture() {
        if (trafficRecorder.size() == 0) { toast("No traffic events captured yet."); return; }
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "E05-traffic-capture.json");
        startActivityForResult(intent, REQ_SAVE_TRAFFIC);
    }

    private void saveDump() {
        if (values.isEmpty()) {
            toast("No device information has been read yet.");
            return;
        }
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "E05-device-info.json");
        startActivityForResult(intent, REQ_SAVE_DUMP);
    }

    private void saveFirmwareCapture() {
        if (proprietaryCapture.size() == 0) {
            toast("No proprietary-service data captured. No firmware payload is available to save.");
            return;
        }
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/octet-stream");
        intent.putExtra(Intent.EXTRA_TITLE, "E05-firmware-capture.bin");
        startActivityForResult(intent, REQ_SAVE_FIRMWARE);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_EXPORT_FIRMWARE) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                try {
                    copyFirmwareToUri(data.getData());
                    setStatus("Firmware package exported.");
                } catch (Exception e) {
                    setStatus("Firmware export failed: " + e.getMessage());
                }
            }
            return;
        }
        if (requestCode == REQ_PICK_GIF) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) processGifUri(data.getData());
            return;
        }
        if (requestCode == REQ_PICK_PHOTO) {
            if (resultCode == RESULT_OK && data != null) {
                List<Uri> selectedUris = new ArrayList<>();
                ClipData clips = data.getClipData();
                if (clips != null && clips.getItemCount() > 0) {
                    for (int i = 0; i < clips.getItemCount(); i++) {
                        Uri itemUri = clips.getItemAt(i).getUri();
                        if (itemUri != null) selectedUris.add(itemUri);
                    }
                } else if (data.getData() != null) {
                    selectedUris.add(data.getData());
                }
                if (!selectedUris.isEmpty()) prepareAndQueuePhotos(selectedUris);
            }
            return;
        }
        if (requestCode == REQ_PICK_VIDEO) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) processVideoUri(data.getData());
            return;
        }
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == REQ_SAVE_DIAGNOSTICS) {
            try {
                CrashDiagnostics.copyTo(this, uri);
                toast("Persistent E05 diagnostic log exported.");
            } catch (Exception e) {
                toast("Diagnostic export failed: " + e.getMessage());
            }
            return;
        }
        try (OutputStream stream = getContentResolver().openOutputStream(uri)) {
            if (stream == null) throw new IllegalStateException("Could not open destination.");
            if (requestCode == REQ_SAVE_TRAFFIC) {
                stream.write(trafficRecorder.toJson().toString(2).getBytes(StandardCharsets.UTF_8));
                toast("Traffic capture saved. It contains app-owned traffic only, not other apps or encrypted radio frames.");
            } else if (requestCode == REQ_SAVE_DUMP) {
                stream.write(buildDumpJson().toString(2).getBytes(StandardCharsets.UTF_8));
                toast("Device information saved.");
            } else if (requestCode == REQ_SAVE_USB) {
                writeUsbZip(stream);
                toast("Read-only USB file export saved. This is not a raw disk image or firmware backup.");
            } else if (requestCode == REQ_SAVE_FIRMWARE) {
                synchronized (proprietaryCapture) {
                    stream.write(proprietaryCapture.toByteArray());
                }
                toast("Raw proprietary-service capture saved. This is not verified firmware.");
            }
        } catch (Exception e) {
            toast("Save failed: " + e.getMessage());
        }
    }

    private JSONObject buildDumpJson() throws Exception {
        JSONObject root = new JSONObject();
        root.put("tool", "E05 Utility");
        root.put("captured_at", new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).format(new Date()));
        root.put("device_name", selected == null ? JSONObject.NULL : selected.getName());
        root.put("device_address", selected == null ? JSONObject.NULL : selected.getAddress());
        JSONArray entries = new JSONArray();
        for (Map.Entry<String, String> entry : values.entrySet()) {
            JSONObject item = new JSONObject();
            item.put("service_and_characteristic", entry.getKey());
            item.put("hex", entry.getValue());
            entries.put(item);
        }
        root.put("characteristics", entries);
        root.put("firmware_capture_note", "Raw bytes collected from the E05 proprietary GATT service. Not verified as a complete firmware image.");
        return root;
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }

    @Override protected void onPause() {
        CrashDiagnostics.log("LIFECYCLE", "MainActivity.onPause; rcspConnected=" + rcspConnected + ", rcspConnecting=" + rcspConnecting);
        super.onPause();
    }

    @Override protected void onStop() {
        CrashDiagnostics.log("LIFECYCLE", "MainActivity.onStop; rcspConnected=" + rcspConnected + ", rcspConnecting=" + rcspConnecting);
        super.onStop();
    }

    @Override protected void onDestroy() {
        CrashDiagnostics.log("LIFECYCLE", "MainActivity.onDestroy; changingConfigurations=" + isChangingConfigurations());
        handler.removeCallbacks(rcspConnectTimeout);
        super.onDestroy();
        try { if (scanner != null && scanning) scanner.stopScan(scanCallback); } catch (Exception ignored) {}
        try { if (gatt != null) gatt.close(); } catch (Exception ignored) {}
        if (usbReceiverRegistered) { try { unregisterReceiver(usbReceiver); } catch (Exception ignored) {} usbReceiverRegistered = false; }
        if (rcspController != null) {
            try { rcspController.removeBTRcspEventCallback(rcspEventCallback); } catch (Exception ignored) {}
            try { rcspController.getBtOperation().unregisterBluetoothCallback(rcspBluetoothCallback); } catch (Exception ignored) {}
            try { if (qixVideoTransfer != null) qixVideoTransfer.cancel(); } catch (Exception ignored) {}
            releaseJieliOtaManager();
            try { if (rcspConnected && selected != null) rcspController.disconnectDevice(selected); } catch (Exception ignored) {}
        }
    }
}
