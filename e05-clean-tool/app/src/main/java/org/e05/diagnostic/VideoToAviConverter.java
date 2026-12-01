package org.e05.diagnostic;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.media.MediaMetadataRetriever;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Converts a local Android-readable video into the E05 MJPEG AVI video-dial container.
 * Audio is intentionally omitted because the E05 video-dial format is a silent display asset.
 */
public final class VideoToAviConverter {
    private static final int FPS = 12;
    private static final int JPEG_QUALITY = 76;
    private static final int MAX_FRAMES = 360;
    private static final int MAX_AVI_BYTES = 1_450_000;

    private VideoToAviConverter() { }

    public static File convert(Context context, Uri sourceUri, File output, int width, int height) throws IOException {
        if (context == null || sourceUri == null || output == null) {
            throw new IllegalArgumentException("Missing video input/output.");
        }
        if (width <= 0 || height <= 0 || width > 1024 || height > 1024) {
            throw new IllegalArgumentException("Unsupported E05 display dimensions: " + width + "x" + height);
        }

        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        List<byte[]> frames = new ArrayList<>();
        long encodedBytes = 0;
        try {
            retriever.setDataSource(context, sourceUri);
            String durationValue = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            long durationMs;
            try {
                durationMs = durationValue == null ? 0 : Long.parseLong(durationValue);
            } catch (NumberFormatException ignored) {
                durationMs = 0;
            }
            if (durationMs <= 0) throw new IOException("Android could not determine the video duration.");
            if (durationMs > 30_000) {
                throw new IOException("Video is longer than 30 seconds. Trim it before uploading.");
            }

            int frameCount = Math.max(1, (int) Math.ceil(durationMs * FPS / 1000.0));
            if (frameCount > MAX_FRAMES) throw new IOException("Video exceeds the E05 frame limit.");

            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            for (int i = 0; i < frameCount; i++) {
                long timeUs = Math.min(Math.max(0L, durationMs * 1000L - 1L),
                        (long) i * 1_000_000L / FPS);
                Bitmap decoded = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST);
                if (decoded == null) throw new IOException("Could not decode video frame " + (i + 1) + ".");
                Bitmap frameBitmap = renderFrame(decoded, width, height, paint);
                if (frameBitmap != decoded) decoded.recycle();

                ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
                boolean ok = frameBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, jpeg);
                frameBitmap.recycle();
                if (!ok) throw new IOException("JPEG frame encoding failed.");
                byte[] frame = jpeg.toByteArray();
                frames.add(frame);
                encodedBytes += frame.length;
                if (encodedBytes > MAX_AVI_BYTES) {
                    throw new IOException("Converted video exceeds the E05 1.45 MB media limit. Shorten or lower the video quality.");
                }
            }
        } finally {
            try { retriever.release(); } catch (Exception ignored) { }
        }

        byte[] avi = buildAvi(frames, width, height, FPS);
        if (avi.length > MAX_AVI_BYTES) {
            throw new IOException("Converted AVI exceeds the E05 1.45 MB media limit. Shorten or lower the video quality.");
        }
        File parent = output.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("Cannot create temporary output directory.");
        }
        try (FileOutputStream stream = new FileOutputStream(output)) {
            stream.write(avi);
            stream.flush();
        }
        return output;
    }

    private static Bitmap renderFrame(Bitmap source, int width, int height, Paint paint) {
        int side = Math.min(source.getWidth(), source.getHeight());
        Bitmap cropped = Bitmap.createBitmap(source, (source.getWidth() - side) / 2,
                (source.getHeight() - side) / 2, side, side);
        Bitmap scaled = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(scaled);
        canvas.drawColor(Color.BLACK);
        canvas.drawBitmap(cropped, null, new android.graphics.Rect(0, 0, width, height), paint);
        if (cropped != source) cropped.recycle();
        return scaled;
    }

    private static byte[] buildAvi(List<byte[]> frames, int width, int height, int fps) throws IOException {
        int frameCount = frames.size();
        int maxFrameSize = 0;
        for (byte[] frame : frames) maxFrameSize = Math.max(maxFrameSize, frame.length);

        ByteArrayOutputStream avih = new ByteArrayOutputStream(56);
        writeIntLE(avih, 1_000_000 / fps);
        writeIntLE(avih, maxFrameSize * fps);
        writeIntLE(avih, 0);
        writeIntLE(avih, 0x10);
        writeIntLE(avih, frameCount);
        writeIntLE(avih, 0);
        writeIntLE(avih, 1);
        writeIntLE(avih, maxFrameSize);
        writeIntLE(avih, width);
        writeIntLE(avih, height);
        for (int i = 0; i < 4; i++) writeIntLE(avih, 0);

        ByteArrayOutputStream strh = new ByteArrayOutputStream(56);
        writeFourCC(strh, "vids");
        writeFourCC(strh, "MJPG");
        writeIntLE(strh, 0);
        writeShortLE(strh, 0);
        writeShortLE(strh, 0);
        writeIntLE(strh, 0);
        writeIntLE(strh, 1);
        writeIntLE(strh, fps);
        writeIntLE(strh, 0);
        writeIntLE(strh, frameCount);
        writeIntLE(strh, maxFrameSize);
        writeIntLE(strh, 0xFFFFFFFFL);
        writeIntLE(strh, 0);
        writeShortLE(strh, 0);
        writeShortLE(strh, 0);
        writeShortLE(strh, width);
        writeShortLE(strh, height);

        ByteArrayOutputStream strf = new ByteArrayOutputStream(40);
        writeIntLE(strf, 40);
        writeIntLE(strf, width);
        writeIntLE(strf, height);
        writeShortLE(strf, 1);
        writeShortLE(strf, 24);
        writeFourCC(strf, "MJPG");
        writeIntLE(strf, maxFrameSize);
        writeIntLE(strf, 0);
        writeIntLE(strf, 0);
        writeIntLE(strf, 0);
        writeIntLE(strf, 0);

        ByteArrayOutputStream strl = new ByteArrayOutputStream();
        writeChunk(strl, "strh", strh.toByteArray());
        writeChunk(strl, "strf", strf.toByteArray());

        ByteArrayOutputStream hdrl = new ByteArrayOutputStream();
        writeChunk(hdrl, "avih", avih.toByteArray());
        writeList(hdrl, "strl", strl.toByteArray());

        ByteArrayOutputStream movi = new ByteArrayOutputStream();
        ByteArrayOutputStream index = new ByteArrayOutputStream();
        int offset = 4;
        for (byte[] frame : frames) {
            writeFourCC(index, "00dc");
            writeIntLE(index, 0x10);
            writeIntLE(index, offset);
            writeIntLE(index, frame.length);
            writeChunk(movi, "00dc", frame);
            offset += 8 + frame.length + (frame.length & 1);
        }

        ByteArrayOutputStream body = new ByteArrayOutputStream();
        writeFourCC(body, "AVI ");
        writeList(body, "hdrl", hdrl.toByteArray());
        writeList(body, "movi", movi.toByteArray());
        writeChunk(body, "idx1", index.toByteArray());

        ByteArrayOutputStream result = new ByteArrayOutputStream();
        writeFourCC(result, "RIFF");
        writeIntLE(result, body.size());
        result.write(body.toByteArray());
        return result.toByteArray();
    }

    private static void writeChunk(ByteArrayOutputStream out, String tag, byte[] data) throws IOException {
        writeFourCC(out, tag);
        writeIntLE(out, data.length);
        out.write(data);
        if ((data.length & 1) != 0) out.write(0);
    }

    private static void writeList(ByteArrayOutputStream out, String type, byte[] data) throws IOException {
        writeFourCC(out, "LIST");
        writeIntLE(out, data.length + 4);
        writeFourCC(out, type);
        out.write(data);
    }

    private static void writeFourCC(ByteArrayOutputStream out, String value) throws IOException {
        out.write(value.getBytes(StandardCharsets.US_ASCII));
    }

    private static void writeIntLE(ByteArrayOutputStream out, long value) {
        out.write((int) value & 0xFF);
        out.write((int) (value >>> 8) & 0xFF);
        out.write((int) (value >>> 16) & 0xFF);
        out.write((int) (value >>> 24) & 0xFF);
    }

    private static void writeShortLE(ByteArrayOutputStream out, int value) {
        out.write(value & 0xFF);
        out.write((value >>> 8) & 0xFF);
    }
}
