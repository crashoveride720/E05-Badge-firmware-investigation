package org.e05.diagnostic;

import java.util.Arrays;

/** Reimplementation of the E05 Qix UpdateManager video-dial transfer state machine. */
public final class QixA2dVideoTransfer {
    public interface Transport {
        boolean sendFrame(byte[] frame);
    }

    public interface Listener {
        void onProgress(int percent, int acknowledgedBytes, int totalBytes);
        void onComplete();
        void onError(String message);
    }

    private final Transport transport;
    private final Listener listener;
    private byte[] updateData;
    private int allowSendLength;
    private int offsetPosition;
    private int sequence;
    private boolean active;

    public QixA2dVideoTransfer(Transport transport, Listener listener) {
        if (transport == null || listener == null) throw new IllegalArgumentException("Missing transfer callbacks.");
        this.transport = transport;
        this.listener = listener;
    }

    public synchronized boolean start(byte[] packageBytes) {
        if (active) {
            listener.onError("An A2D transfer is already active.");
            return false;
        }
        if (packageBytes == null || packageBytes.length <= QixVideoPackage.FILE_HEADER_LENGTH) {
            listener.onError("A2D update package is empty or invalid.");
            return false;
        }
        byte[] header = Arrays.copyOfRange(packageBytes, 0, QixVideoPackage.FILE_HEADER_LENGTH);
        updateData = Arrays.copyOfRange(packageBytes, QixVideoPackage.FILE_HEADER_LENGTH, packageBytes.length);
        if (updateData.length < QixVideoPackage.VIDEO_HEADER_LENGTH) {
            listener.onError("A2D update payload is truncated.");
            return false;
        }
        active = true;
        allowSendLength = 0;
        offsetPosition = 0;
        sequence = 0;
        return sendCommand(0xC0, header);
    }

    public synchronized void onResponse(int command, byte[] payload) {
        if (!active || payload == null) return;
        if (command == 0xC5) { // responseUpdateRequest: status + 32-bit window + 32-bit offset.
            if (payload.length != 9) {
                fail("E05 returned a video-transfer window response of "
                        + payload.length + " bytes; the vendor parser requires 9.");
                return;
            }
            int result = payload[0] & 0xFF;
            if (result != 1) {
                fail("E05 rejected the video-transfer request (C5 result=" + result + ").");
                return;
            }
            allowSendLength = readIntLittleEndian(payload, 1);
            offsetPosition = readIntLittleEndian(payload, 5);
            if (allowSendLength <= 0 || allowSendLength > 65536
                    || offsetPosition < 0 || offsetPosition >= updateData.length) {
                fail("E05 returned invalid transfer window values: window="
                        + allowSendLength + ", offset=" + offsetPosition);
                return;
            }
            sendNextPackageData(offsetPosition);
        } else if (command == 0xC3) { // responseUpdateData: zero status + acknowledged offset.
            if (payload.length != 5) {
                fail("E05 returned a video-transfer data acknowledgement of "
                        + payload.length + " bytes; the vendor parser requires 5.");
                return;
            }
            int result = payload[0] & 0xFF;
            if (result != 0) {
                fail("E05 rejected a video-transfer data block (C3 result=" + result + ").");
                return;
            }
            offsetPosition = readIntLittleEndian(payload, 1);
            if (offsetPosition < 0 || offsetPosition > updateData.length) {
                fail("E05 returned an invalid acknowledged offset: " + offsetPosition);
                return;
            }
            reportProgress(offsetPosition);
            if (offsetPosition < updateData.length) sendNextPackageData(offsetPosition);
        } else if (command == 0xC1) { // responseUpdateResult: zero means completed.
            if (payload.length != 1) {
                fail("E05 returned a final video-transfer result of "
                        + payload.length + " bytes; the vendor parser requires 1.");
                return;
            }
            if ((payload[0] & 0xFF) == 0) {
                reportProgress(updateData.length);
                active = false;
                listener.onComplete();
            } else {
                fail("E05 rejected the video-dial update (C1 result=" + (payload[0] & 0xFF) + ").");
            }
        }
    }

    public synchronized void cancel() {
        if (!active) return;
        sendCommand(0xC4, new byte[] { 0x03 });
        active = false;
        updateData = null;
    }

    public synchronized void fail(String message) {
        if (!active) return;
        active = false;
        updateData = null;
        listener.onError(message == null ? "Video-dial transfer failed." : message);
    }

    public synchronized boolean isActive() {
        return active;
    }

    private void sendNextPackageData(int offset) {
        if (!active || offset < 0 || offset >= updateData.length) return;
        int chunkLength = Math.min(allowSendLength, updateData.length - offset);
        if (chunkLength <= 0) {
            fail("E05 requested a zero-length A2D transfer window.");
            return;
        }
        byte[] payload = new byte[8 + chunkLength];
        putIntLittleEndian(payload, 0, chunkLength);
        putIntLittleEndian(payload, 4, offset);
        System.arraycopy(updateData, offset, payload, 8, chunkLength);
        sendCommand(0xC2, payload);
    }

    private boolean sendCommand(int command, byte[] payload) {
        if (!active) return false;
        int currentSequence = sequence & 0x0F;
        sequence = (sequence + 1) & 0x0F;
        boolean fitsSinglePacket = payload.length + 6 <= 20;
        // UpdateManager.getFlagStatus(boolean): sequence in bits 3-6,
        // single-packet marker in bit 7, fixed low bits 0b11.
        int flags = (currentSequence << 3) | (fitsSinglePacket ? 0x80 : 0x00) | 0x03;
        byte[] body = new byte[payload.length + 4];
        body[0] = (byte) flags;
        body[1] = (byte) command;
        body[2] = (byte) (payload.length & 0xFF);
        body[3] = (byte) ((payload.length >>> 8) & 0xFF);
        System.arraycopy(payload, 0, body, 4, payload.length);
        int checksum = 0;
        for (byte value : body) checksum = (checksum + (value & 0xFF)) & 0xFF;
        byte[] frame = new byte[body.length + 2];
        frame[0] = (byte) 0x9E;
        frame[1] = (byte) checksum;
        System.arraycopy(body, 0, frame, 2, body.length);
        if (!transport.sendFrame(frame)) {
            fail("BLE transport rejected Qix A2D command 0x" + Integer.toHexString(command));
            return false;
        }
        return true;
    }

    private void reportProgress(int acknowledged) {
        int percent = updateData == null || updateData.length == 0
                ? 0 : Math.min(99, (int) ((acknowledged * 100L) / updateData.length));
        listener.onProgress(percent, acknowledged, updateData == null ? 0 : updateData.length);
    }

    private static int readIntLittleEndian(byte[] data, int offset) {
        return (data[offset] & 0xFF)
                | ((data[offset + 1] & 0xFF) << 8)
                | ((data[offset + 2] & 0xFF) << 16)
                | ((data[offset + 3] & 0xFF) << 24);
    }

    private static void putIntLittleEndian(byte[] target, int offset, int value) {
        target[offset] = (byte) (value & 0xFF);
        target[offset + 1] = (byte) ((value >>> 8) & 0xFF);
        target[offset + 2] = (byte) ((value >>> 16) & 0xFF);
        target[offset + 3] = (byte) ((value >>> 24) & 0xFF);
    }
}
