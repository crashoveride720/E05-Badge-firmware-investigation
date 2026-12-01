package org.e05.diagnostic;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Movie;
import android.graphics.Paint;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Converts an animated GIF into the 368x368 MJPEG AVI format observed on E05. */
public final class GifToAviConverter {
    private static final int FPS = 12;
    private static final int JPEG_QUALITY = 78;
    private static final int MAX_FRAMES = 360;
    private static final int MAX_AVI_BYTES = 1_450_000;

    private GifToAviConverter() { }

    public static File convert(InputStream input, File output, int width, int height) throws IOException {
        if (input == null || output == null) throw new IllegalArgumentException("Missing GIF input/output.");
        if (width <= 0 || height <= 0 || width > 1024 || height > 1024) {
            throw new IllegalArgumentException("Unsupported E05 display dimensions: " + width + "x" + height);
        }
        Movie movie = Movie.decodeStream(input);
        if (movie == null || movie.width() <= 0 || movie.height() <= 0) {
            throw new IOException("Android could not decode this GIF.");
        }
        int durationMs = movie.duration();
        if (durationMs <= 0) durationMs = 1000;
        int frameCount = Math.max(1, (int) Math.ceil(durationMs * FPS / 1000.0));
        if (frameCount > MAX_FRAMES) {
            throw new IOException("GIF is longer than 30 seconds. Trim it before uploading.");
        }

        List<byte[]> frames = new ArrayList<>(frameCount);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        long jpegBytes = 0;
        for (int i = 0; i < frameCount; i++) {
            int timeMs = Math.min(Math.max(0, durationMs - 1), (i * 1000) / FPS);
            movie.setTime(timeMs);
            Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            canvas.drawColor(Color.BLACK);
            canvas.save();
            canvas.scale(width / (float) movie.width(), height / (float) movie.height());
            movie.draw(canvas, 0, 0, paint);
            canvas.restore();

            ByteArrayOutputStream encoded = new ByteArrayOutputStream();
            boolean ok = bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, encoded);
            bitmap.recycle();
            if (!ok) throw new IOException("JPEG frame encoding failed.");
            byte[] frame = encoded.toByteArray();
            frames.add(frame);
            jpegBytes += frame.length;
            if (jpegBytes > MAX_AVI_BYTES) {
                throw new IOException("Converted GIF exceeds the E05 media-size safety limit. Shorten or simplify the GIF.");
            }
        }

        byte[] avi = buildAvi(frames, width, height, FPS);
        if (avi.length > MAX_AVI_BYTES) {
            throw new IOException("Converted AVI exceeds the E05 media-size safety limit. Shorten or simplify the GIF.");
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

    private static byte[] buildAvi(List<byte[]> frames, int width, int height, int fps) throws IOException {
        int frameCount = frames.size();
        int maxFrameSize = 0;
        for (byte[] frame : frames) maxFrameSize = Math.max(maxFrameSize, frame.length);

        ByteArrayOutputStream avih = new ByteArrayOutputStream(56);
        writeIntLE(avih, 1_000_000 / fps);
        writeIntLE(avih, maxFrameSize * fps);
        writeIntLE(avih, 0);
        writeIntLE(avih, 0x10); // AVIF_HASINDEX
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
        int offset = 4; // AVI idx1 offsets are relative to the movi list data.
        for (byte[] frame : frames) {
            writeFourCC(index, "00dc");
            writeIntLE(index, 0x10); // key frame
            writeIntLE(index, offset);
            writeIntLE(index, frame.length);
            writeChunk(movi, "00dc", frame);
            offset += 8 + frame.length + (frame.length & 1);
        }

        ByteArrayOutputStream aviBody = new ByteArrayOutputStream();
        writeFourCC(aviBody, "AVI ");
        writeList(aviBody, "hdrl", hdrl.toByteArray());
        writeList(aviBody, "movi", movi.toByteArray());
        writeChunk(aviBody, "idx1", index.toByteArray());

        ByteArrayOutputStream result = new ByteArrayOutputStream();
        writeFourCC(result, "RIFF");
        writeIntLE(result, aviBody.size());
        result.write(aviBody.toByteArray());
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
