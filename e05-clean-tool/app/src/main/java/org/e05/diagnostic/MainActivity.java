package org.e05.diagnostic;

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
import android.bluetooth.BluetoothStatusCodes;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Intent;
import android.content.Context;
import android.content.BroadcastReceiver;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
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
    private final TrafficRecorder trafficRecorder = new TrafficRecorder();
    private boolean usbReceiverRegistered;
    private BluetoothLeScanner scanner;
    private BluetoothGatt gatt;
    private BluetoothDevice selected;
    private TextView status;
    private TextView output;
    private Button scanButton, connectButton, readButton, dumpButton, firmwareButton;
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
        buildUi();
        BluetoothManager manager = (BluetoothManager) getSystemService(BLUETOOTH_SERVICE);
        adapter = manager == null ? null : manager.getAdapter();
        usbManager = (UsbManager) getSystemService(USB_SERVICE);
        IntentFilter usbFilter = new IntentFilter(ACTION_USB_PERMISSION);
        usbFilter.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(usbReceiver, usbFilter, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(usbReceiver, usbFilter);
        usbReceiverRegistered = true;
        setStatus("Ready. This build contains no advertising or analytics SDKs.");
        append("Firmware export is a raw capture of bytes the badge exposes. A complete firmware image is not yet verified.");
        refreshButtons();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(20, 18, 20, 18);
        TextView heading = new TextView(this);
        heading.setText("E05 DIAGNOSTIC");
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
        trafficToggleButton = addButton(root, "8. Stop traffic capture");
        trafficSaveButton = addButton(root, "9. Save traffic capture (.json)");
        scanButton.setOnClickListener(v -> startScan());
        connectButton.setOnClickListener(v -> connectSelected());
        readButton.setOnClickListener(v -> readDeviceInformation());
        dumpButton.setOnClickListener(v -> saveDump());
        firmwareButton.setOnClickListener(v -> saveFirmwareCapture());
        usbInspectButton.setOnClickListener(v -> inspectUsbStorage());
        usbExportButton.setOnClickListener(v -> saveUsbExport());
        trafficToggleButton.setOnClickListener(v -> toggleTrafficCapture());
        trafficSaveButton.setOnClickListener(v -> saveTrafficCapture());
        ScrollView scroll = new ScrollView(this);
        output = new TextView(this);
        output.setTextSize(13);
        output.setTextIsSelectable(true);
        output.setPadding(0, 14, 0, 0);
        scroll.addView(output);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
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
        scanButton.setEnabled(adapter != null && !scanning && !connected);
        connectButton.setEnabled(selected != null && !connected);
        connectButton.setText(connected ? "Connected" : "2. Connect");
        readButton.setEnabled(connected && gatt != null);
        dumpButton.setEnabled(!values.isEmpty());
        firmwareButton.setEnabled(proprietaryCapture.size() > 0);
        usbInspectButton.setEnabled(usbManager != null);
        usbExportButton.setEnabled(usbResult != null && !usbResult.files.isEmpty());
        trafficToggleButton.setText(trafficRecorder.isEnabled() ? "8. Stop traffic capture" : "8. Start traffic capture");
        trafficSaveButton.setEnabled(trafficRecorder.size() > 0);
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
                List<BluetoothGattService> services = bluetoothGatt.getServices();
                trafficRecorder.record("BLE", "BADGE_TO_PHONE", "SERVICE_DISCOVERY_COMPLETE", null, null, null, statusCode, "service_count=" + services.size());
                append("Discovered " + services.size() + " service(s):");
                for (BluetoothGattService service : services) {
                    append("SERVICE " + service.getUuid());
                    for (BluetoothGattCharacteristic ch : service.getCharacteristics()) {
                        append("  CHAR " + characteristicLabel(ch.getUuid()) + " [" + ch.getUuid() + "] " + propertyNames(ch.getProperties()));
                        if ((ch.getProperties() & BluetoothGattCharacteristic.PROPERTY_READ) != 0) {
                            readQueue.add(ch);
                        }
                        if ((ch.getProperties() & (BluetoothGattCharacteristic.PROPERTY_NOTIFY | BluetoothGattCharacteristic.PROPERTY_INDICATE)) != 0) {
                            BluetoothGattDescriptor d = ch.getDescriptor(CCCD);
                            if (d != null) descriptorQueue.add(d);
                        }
                    }
                }
                setStatus("Services discovered. Enabling notifications and reading available characteristics.");
                readIndex = 0;
                initialReadsStarted = false;
                writeNextDescriptor();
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
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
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
        root.put("tool", "E05 Diagnostic");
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

    @Override protected void onDestroy() {
        super.onDestroy();
        try { if (scanner != null && scanning) scanner.stopScan(scanCallback); } catch (Exception ignored) {}
        try { if (gatt != null) gatt.close(); } catch (Exception ignored) {}
        if (usbReceiverRegistered) { try { unregisterReceiver(usbReceiver); } catch (Exception ignored) {} usbReceiverRegistered = false; }
    }
}
