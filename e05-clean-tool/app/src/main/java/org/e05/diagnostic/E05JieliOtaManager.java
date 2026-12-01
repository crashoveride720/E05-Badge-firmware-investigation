package org.e05.diagnostic;

import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.content.Context;

import com.jieli.bluetooth.impl.rcsp.RCSPController;
import com.jieli.bluetooth.interfaces.bluetooth.BluetoothCallbackImpl;
import com.jieli.bluetooth.utils.BluetoothUtil;
import com.jieli.jl_bt_ota.impl.BluetoothOTAManager;
import com.jieli.jl_bt_ota.impl.RcspAuth;
import com.jieli.jl_bt_ota.interfaces.IUpgradeCallback;
import com.jieli.jl_bt_ota.model.BluetoothOTAConfigure;
import com.jieli.jl_bt_ota.model.base.BaseError;

import java.io.File;

/**
 * E05 OTA adapter based on ZRun's com.qix.library.ota.OTAManager.
 * That manager subclasses JieLi BluetoothOTAManager and routes OTA bytes through
 * Qix BluetoothHelper; this clean implementation routes through RCSPController instead.
 * The transport equivalence remains hardware-unverified, so the UI keeps flashing disabled.
 */
public final class E05JieliOtaManager extends BluetoothOTAManager {
    public interface Listener {
        void onStart();
        void onNeedReconnect(String sourceAddress, boolean needReconnect);
        void onProgress(int percent, float speed);
        void onComplete();
        void onCancelled();
        void onError(String message);
    }

    private final RCSPController controller = RCSPController.getInstance();
    private final Listener listener;
    private BluetoothDevice targetDevice;
    private boolean started;

    private final BluetoothCallbackImpl bluetoothCallback = new BluetoothCallbackImpl() {
        @Override
        public void onConnection(BluetoothDevice device, int status) {
            if (status == com.jieli.jl_bt_ota.constant.StateCode.CONNECTION_OK) {
                if (targetDevice == null) setTargetDevice(device);
                if (controller.getBtOperation().isConnectedBLEDevice(device)) {
                    int mtu = controller.getBtOperation().getBleMtu(device);
                    BluetoothGatt gatt = controller.getBtOperation().getDeviceGatt(device);
                    if (gatt != null) onMtuChanged(gatt, mtu + 3, BluetoothGatt.GATT_SUCCESS);
                }
            }
            if (targetDevice == null || BluetoothUtil.deviceEquals(device, targetDevice)) {
                onBtDeviceConnection(device, status);
                if (status == com.jieli.jl_bt_ota.constant.StateCode.CONNECTION_FAILED
                        || status == com.jieli.jl_bt_ota.constant.StateCode.CONNECTION_DISCONNECT) {
                    if (BluetoothUtil.deviceEquals(device, targetDevice)) setTargetDevice(null);
                }
            }
        }

        @Override
        public void onBleDataBlockChanged(BluetoothDevice device, int block, int status) {
            onMtuChanged(controller.getBtOperation().getDeviceGatt(device), block + 3, status);
        }

        @Override
        public void onBleDataNotification(BluetoothDevice device, java.util.UUID service,
                                          java.util.UUID characteristic, byte[] data) {
            if (targetDevice == null || BluetoothUtil.deviceEquals(device, targetDevice)) {
                onReceiveDeviceData(device, data);
            }
        }

        @Override
        public void onSppDataNotification(BluetoothDevice device, byte[] data) {
            if (targetDevice == null || BluetoothUtil.deviceEquals(device, targetDevice)) {
                onReceiveDeviceData(device, data);
            }
        }
    };

    public E05JieliOtaManager(Context context, BluetoothDevice device,
                              String firmwareFilePath, Listener listener) {
        super(context);
        if (device == null) throw new IllegalArgumentException("No connected E05 device.");
        if (firmwareFilePath == null || !new File(firmwareFilePath).isFile()) {
            throw new IllegalArgumentException("Downloaded firmware file is missing.");
        }
        this.listener = listener;
        setTargetDevice(device);
        controller.getBtOperation().registerBluetoothCallback(bluetoothCallback);

        // Match the retained ZRun Qix OTAManager constructor:
        // priority=0, no reconnect, authenticated OTA, MTU=20, no MTU renegotiation,
        // and no JL server mode. The original manager also sets the RCSP auth timeout.
        BluetoothOTAConfigure configure = new BluetoothOTAConfigure();
        configure.setPriority(0)
                .setMtu(20)
                .setUseReconnect(false)
                .setUseAuthDevice(true)
                .setFirmwareFilePath(firmwareFilePath);
        // The original bundled SDK exposes these options; the pinned public SDK may not.
        setOptionalBoolean(configure, "setNeedChangeMtu", false);
        setOptionalBoolean(configure, "setUseJLServer", false);
        RcspAuth.setAuthTimeout(5000L);
        configure(configure);

        if (controller.isDeviceConnected()) {
            BluetoothDevice connected = controller.getUsingDevice();
            setTargetDevice(connected);
            onBtDeviceConnection(connected, com.jieli.jl_bt_ota.constant.StateCode.CONNECTION_OK);
            if (controller.getBtOperation().isConnectedBLEDevice(connected)) {
                BluetoothGatt gatt = controller.getBtOperation().getDeviceGatt(connected);
                int mtu = controller.getBtOperation().getBleMtu(connected);
                if (gatt != null) onMtuChanged(gatt, mtu + 3, BluetoothGatt.GATT_SUCCESS);
            }
        }
    }

    private static void setOptionalBoolean(Object target, String methodName, boolean value) {
        try {
            java.lang.reflect.Method method = target.getClass().getMethod(methodName, boolean.class);
            method.invoke(target, value);
        } catch (Exception ignored) {
            // Optional configuration method is absent from some published SDK versions.
        }
    }

    public void start() {
        setTargetDevice(controller.getUsingDevice());
        super.startOTA(new IUpgradeCallback() {
            @Override public void onStartOTA() {
                started = true;
                if (listener != null) listener.onStart();
            }

            @Override public void onNeedReconnect(String address, boolean needReconnect) {
                if (listener != null) listener.onNeedReconnect(address, needReconnect);
            }

            @Override public void onProgress(int percent, float speed) {
                if (listener != null) listener.onProgress(percent, speed);
            }

            @Override public void onStopOTA() {
                if (listener != null && started) listener.onComplete();
                started = false;
            }

            @Override public void onCancelOTA() {
                if (listener != null) listener.onCancelled();
                started = false;
            }

            @Override public void onError(BaseError error) {
                if (listener != null) listener.onError(error == null ? "Unknown JieLi OTA error." : error.toString());
                started = false;
            }
        });
    }

    @Override
    public BluetoothDevice getConnectedDevice() {
        return targetDevice;
    }

    @Override
    public BluetoothGatt getConnectedBluetoothGatt() {
        return controller.getBtOperation().getConnectedBluetoothGatt();
    }

    @Override
    public void connectBluetoothDevice(BluetoothDevice device) {
        if (device != null) {
            controller.connectDevice(device, com.jieli.bluetooth.constant.BluetoothConstant.PROTOCOL_TYPE_BLE);
        }
    }

    @Override
    public void disconnectBluetoothDevice(BluetoothDevice device) {
        if (device != null) controller.disconnectDevice(device);
    }

    @Override
    public boolean sendDataToDevice(BluetoothDevice device, byte[] data) {
        return controller.sendDataToDevice(device, data);
    }

    @Override
    public void errorEventCallback(BaseError error) {
        if (listener != null) listener.onError(error == null ? "Unknown JieLi OTA transport error." : error.toString());
    }

    @Override
    public void release() {
        super.release();
        controller.getBtOperation().unregisterBluetoothCallback(bluetoothCallback);
    }

    private void setTargetDevice(BluetoothDevice device) {
        targetDevice = device;
        if (device != null && BluetoothUtil.deviceEquals(device, controller.getUsingDevice())) {
            controller.switchUsingDevice(device);
        }
    }
}
