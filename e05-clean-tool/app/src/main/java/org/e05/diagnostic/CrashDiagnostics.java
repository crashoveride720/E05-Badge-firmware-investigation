package org.e05.diagnostic;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.net.Uri;
import android.os.Build;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Small, app-private persistent diagnostic log. No network or analytics. */
public final class CrashDiagnostics {
    private static final String FILE_NAME = "e05-diagnostics.log";
    private static final long MAX_BYTES = 768 * 1024L;
    private static volatile Context appContext;
    private static Thread.UncaughtExceptionHandler previousHandler;

    private CrashDiagnostics() { }

    public static synchronized void install(Context context) {
        appContext = context.getApplicationContext();
        if (previousHandler != null) return;
        previousHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            log("UNCAUGHT", "Uncaught exception on " + thread.getName(), error);
            if (previousHandler != null) previousHandler.uncaughtException(thread, error);
        });
        log("LIFECYCLE", "Crash diagnostics installed; app=" + appContext.getPackageName()
                + ", sdk=" + Build.VERSION.SDK_INT + ", device=" + Build.MANUFACTURER + " " + Build.MODEL, null);
        recordPreviousExits(appContext);
    }

    private static void recordPreviousExits(Context context) {
        if (Build.VERSION.SDK_INT < 30) return;
        try {
            ActivityManager manager = context.getSystemService(ActivityManager.class);
            if (manager == null) return;
            List<ApplicationExitInfo> exits = manager.getHistoricalProcessExitReasons(context.getPackageName(), 0, 10);
            for (ApplicationExitInfo exit : exits) {
                boolean traceAvailable = false;
                try {
                    java.io.InputStream trace = exit.getTraceInputStream();
                    if (trace != null) {
                        traceAvailable = true;
                        trace.close();
                    }
                } catch (Exception ignored) { }
                log("PREVIOUS_PROCESS_EXIT", "timestamp=" + exit.getTimestamp()
                        + ", pid=" + exit.getPid()
                        + ", reason=" + exit.getReason()
                        + ", status=" + exit.getStatus()
                        + ", importance=" + exit.getImportance()
                        + ", pss=" + exit.getPss()
                        + ", rss=" + exit.getRss()
                        + ", description=" + exit.getDescription()
                        + ", traceAvailable=" + traceAvailable);
            }
        } catch (RuntimeException e) {
            log("PREVIOUS_PROCESS_EXIT", "Could not query Android process-exit history", e);
        }
    }

    public static void log(String category, String message) {
        log(category, message, null);
    }

    public static synchronized void log(String category, String message, Throwable error) {
        Context context = appContext;
        if (context == null) return;
        File file = new File(context.getFilesDir(), FILE_NAME);
        try {
            if (file.exists() && file.length() > MAX_BYTES) {
                File old = new File(context.getFilesDir(), FILE_NAME + ".1");
                if (old.exists()) old.delete();
                if (!file.renameTo(old)) file.delete();
            }
            String stamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.US).format(new Date());
            StringBuilder line = new StringBuilder()
                    .append(stamp).append(" [").append(category).append("] ")
                    .append(message == null ? "" : message).append('\n');
            if (error != null) {
                StringWriter sw = new StringWriter();
                error.printStackTrace(new PrintWriter(sw));
                line.append(sw).append('\n');
            }
            try (FileOutputStream out = new FileOutputStream(file, true)) {
                out.write(line.toString().getBytes(StandardCharsets.UTF_8));
                out.flush();
                out.getFD().sync();
            }
        } catch (Throwable ignored) {
            // Diagnostics must never become a second failure path.
        }
    }

    public static void copyTo(Context context, Uri destination) throws Exception {
        File file = new File(context.getFilesDir(), FILE_NAME);
        if (!file.isFile()) throw new IllegalStateException("No diagnostic log has been written yet.");
        try (FileInputStream in = new FileInputStream(file);
             OutputStream out = context.getContentResolver().openOutputStream(destination)) {
            if (out == null) throw new IllegalStateException("Could not open export destination.");
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            out.flush();
        }
    }
}
