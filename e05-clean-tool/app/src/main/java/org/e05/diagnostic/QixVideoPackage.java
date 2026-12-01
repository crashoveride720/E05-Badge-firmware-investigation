package org.e05.diagnostic;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;

/** Builds the 27-byte Qix video-dial header plus the E05 video payload. */
public final class QixVideoPackage {
    public static final int FILE_HEADER_LENGTH = 27;
    public static final int VIDEO_HEADER_LENGTH = 8;

    private QixVideoPackage() { }

    public static byte[] build(File aviFile, int width, int height, int backgroundSupportFlag) throws IOException {
        if (aviFile == null || !aviFile.isFile()) throw new IOException("AVI file is missing.");
        if (width <= 0 || width > 65535 || height <= 0 || height > 65535) {
            throw new IllegalArgumentException("Invalid display dimensions.");
        }
        byte[] avi = Files.readAllBytes(aviFile.toPath());
        byte[] videoHeader = new byte[] {
                0x30, 0x56,
                (byte) (width & 0xFF), (byte) ((width >>> 8) & 0xFF),
                (byte) (height & 0xFF), (byte) ((height >>> 8) & 0xFF),
                0x10, (byte) 0x80
        };
        byte[] updateData = new byte[videoHeader.length + avi.length];
        System.arraycopy(videoHeader, 0, updateData, 0, videoHeader.length);
        System.arraycopy(avi, 0, updateData, videoHeader.length, avi.length);

        byte[] header = new byte[FILE_HEADER_LENGTH];
        header[0] = (byte) 0xBC;
        header[1] = (byte) 0xAF;
        int normalizedBackgroundFlag = backgroundSupportFlag == 0
                ? 0 : Integer.numberOfTrailingZeros(backgroundSupportFlag);
        header[2] = (byte) (normalizedBackgroundFlag & 0xFF);
        // Bytes 3 and 4 are the false video-dial mode flag used by ZRun's sendVideoFile path.
        putIntLittleEndian(header, 13, updateData.length);
        int crc = crc16Modbus(updateData);
        header[25] = (byte) (crc & 0xFF);
        header[26] = (byte) ((crc >>> 8) & 0xFF);

        byte[] result = new byte[header.length + updateData.length];
        System.arraycopy(header, 0, result, 0, header.length);
        System.arraycopy(updateData, 0, result, header.length, updateData.length);
        return result;
    }

    private static void putIntLittleEndian(byte[] target, int offset, int value) {
        target[offset] = (byte) (value & 0xFF);
        target[offset + 1] = (byte) ((value >>> 8) & 0xFF);
        target[offset + 2] = (byte) ((value >>> 16) & 0xFF);
        target[offset + 3] = (byte) ((value >>> 24) & 0xFF);
    }

    private static int crc16Modbus(byte[] data) {
        int crc = 0xFFFF;
        for (byte item : data) {
            crc ^= item & 0xFF;
            for (int bit = 0; bit < 8; bit++) {
                if ((crc & 1) != 0) crc = (crc >>> 1) ^ 0xA001;
                else crc >>>= 1;
            }
        }
        return crc & 0xFFFF;
    }
}
