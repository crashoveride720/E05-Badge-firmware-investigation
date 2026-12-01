package org.e05.diagnostic;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Recreates ZRun 2.9.9 Qix OTA config resolution, check request, and firmware download. */
public final class OtaClient {
    private static final long MAX_FIRMWARE_BYTES = 64L * 1024L * 1024L;
    private static final int MAX_TEXT_RESPONSE_BYTES = 4 * 1024 * 1024;

    public static final String CONFIG_URL =
            "https://share-1304639232.cos.ap-shanghai.myqcloud.com/appconfig/qxOtaConfig.json";
    public static final String OTA_CHECK_URL = "https://www.zgntec.com/hy-cloud/app//upgrade";
    public static final String APP_VERSION = "2.9.9";
    // ZRun's qxOtaConfig resolver uses update_mode="1" for the OTA model remap.
    public static final String OTA_UPDATE_MODE = "1";

    private OtaClient() { }

    public static final class CheckResult {
        public final String resolvedModel;
        public final boolean mappingApplied;
        public final String firmwareVersion;
        public final String requestJson;
        public final String responseJson;
        public final String responseCode;
        public final String message;
        public final String downloadAddress;
        public final String upgradeTitle;
        public final String upgradeVersion;
        public final String upgradeSize;
        public final String upgradeContent;

        CheckResult(String resolvedModel, boolean mappingApplied, String firmwareVersion, String requestJson,
                    String responseJson, String responseCode, String message,
                    String downloadAddress, String upgradeTitle, String upgradeVersion,
                    String upgradeSize, String upgradeContent) {
            this.resolvedModel = resolvedModel;
            this.mappingApplied = mappingApplied;
            this.firmwareVersion = firmwareVersion;
            this.requestJson = requestJson;
            this.responseJson = responseJson;
            this.responseCode = responseCode;
            this.message = message;
            this.downloadAddress = downloadAddress;
            this.upgradeTitle = upgradeTitle;
            this.upgradeVersion = upgradeVersion;
            this.upgradeSize = upgradeSize;
            this.upgradeContent = upgradeContent;
        }

        public boolean hasDownload() {
            return downloadAddress != null && !downloadAddress.trim().isEmpty();
        }
    }

    public static final class DownloadResult {
        public final File file;
        public final long bytes;
        public final String sha256;
        public final String contentType;
        public final int httpStatus;
        public final String finalUrl;

        DownloadResult(File file, long bytes, String sha256, String contentType,
                       int httpStatus, String finalUrl) {
            this.file = file;
            this.bytes = bytes;
            this.sha256 = sha256;
            this.contentType = contentType;
            this.httpStatus = httpStatus;
            this.finalUrl = finalUrl;
        }
    }

    public static CheckResult checkFirmware(Context context, int serialNumber,
                                            String currentFirmwareVersion,
                                            TrafficRecorder recorder) throws Exception {
        String normalizedVersion = normalizeVersion(currentFirmwareVersion);
        String configJson = fetchConfig(context, recorder);
        ModelResolution resolution = resolveModel(configJson, serialNumber, OTA_UPDATE_MODE);
        String resolvedModel = resolution.model;

        JSONObject request = new JSONObject();
        request.put("model", resolvedModel);
        request.put("type", "OTA");
        request.put("version", normalizedVersion);
        request.put("appversion", APP_VERSION);
        byte[] requestBytes = request.toString().getBytes(StandardCharsets.UTF_8);

        Map<String, String> headers = new HashMap<>();
        headers.put("Content-Type", "application/json; charset=UTF-8");
        headers.put("Accept", "application/json");
        if (recorder != null) recorder.recordHttpRequest("POST", OTA_CHECK_URL, headers, requestBytes);

        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(OTA_CHECK_URL).openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(20000);
            connection.setReadTimeout(30000);
            connection.setInstanceFollowRedirects(true);
            connection.setDoOutput(true);
            for (Map.Entry<String, String> header : headers.entrySet()) {
                connection.setRequestProperty(header.getKey(), header.getValue());
            }
            try (OutputStream output = connection.getOutputStream()) {
                output.write(requestBytes);
                output.flush();
            }
            int status = connection.getResponseCode();
            byte[] responseBytes = readAll(status >= 400
                    ? connection.getErrorStream() : connection.getInputStream());
            Map<String, String> responseHeaders = flattenHeaders(connection.getHeaderFields());
            if (recorder != null) recorder.recordHttpResponse("POST", OTA_CHECK_URL,
                    status, responseHeaders, responseBytes);
            String responseText = new String(responseBytes, StandardCharsets.UTF_8);
            if (status < 200 || status >= 300) {
                throw new IllegalStateException("OTA check HTTP " + status + ": " + responseText);
            }
            JSONObject root = new JSONObject(responseText);
            String code = root.optString("code", "");
            String message = root.optString("msg", root.optString("message", ""));
            JSONObject body = root.optJSONObject("body");
            if (body == null) body = root.optJSONObject("data");
            if (body == null) body = root;
            String download = body.optString("download_address",
                    body.optString("firmware_address", body.optString("downloadAddress", "")));
            String title = body.optString("upgrade_title", "");
            String version = body.optString("upgrade_version", "");
            String size = body.optString("upgrade_size", "");
            String description = body.optString("upgrade_content", body.optString("upgradeContent", ""));
            return new CheckResult(resolvedModel, resolution.mappingApplied, normalizedVersion, request.toString(),
                    responseText, code, message, download, title, version, size, description);
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    public static DownloadResult downloadFirmware(String downloadAddress, File destination,
                                                   TrafficRecorder recorder) throws Exception {
        if (downloadAddress == null || downloadAddress.trim().isEmpty()) {
            throw new IllegalArgumentException("Firmware download URL is empty.");
        }
        if (destination == null) throw new IllegalArgumentException("Firmware destination is missing.");
        URL url = new URL(downloadAddress);
        if (!"https".equalsIgnoreCase(url.getProtocol())) {
            throw new IllegalArgumentException("Firmware downloads must use HTTPS. Cleartext HTTP is not permitted.");
        }
        if (url.getUserInfo() != null) {
            throw new IllegalArgumentException("Firmware URL must not contain embedded credentials.");
        }
        Map<String, String> requestHeaders = new HashMap<>();
        requestHeaders.put("Accept", "*/*");
        if (recorder != null) recorder.recordHttpRequest("GET", url.toString(), requestHeaders, null);

        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(20000);
            connection.setReadTimeout(60000);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("Accept", "*/*");
            int status = connection.getResponseCode();
            String finalUrl = connection.getURL().toString();
            Map<String, String> responseHeaders = flattenHeaders(connection.getHeaderFields());
            if (status < 200 || status >= 300) {
                byte[] error = readAll(connection.getErrorStream());
                if (recorder != null) recorder.recordHttpResponse("GET", finalUrl,
                        status, responseHeaders, error);
                throw new IllegalStateException("Firmware download HTTP " + status + ": "
                        + new String(error, StandardCharsets.UTF_8));
            }
            long declaredLength = connection.getContentLengthLong();
            if (declaredLength > MAX_FIRMWARE_BYTES) {
                throw new IllegalStateException("Firmware package exceeds the 64 MiB safety limit: "
                        + declaredLength + " bytes.");
            }
            if (recorder != null) recorder.recordHttpResponse("GET", finalUrl,
                    status, responseHeaders, null);
            File parent = destination.getParentFile();
            if (parent != null && !parent.exists() && !parent.mkdirs()) {
                throw new IllegalStateException("Cannot create firmware cache directory.");
            }
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            long count = 0;
            try (InputStream input = connection.getInputStream();
                 FileOutputStream output = new FileOutputStream(destination)) {
                byte[] buffer = new byte[32768];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    output.write(buffer, 0, read);
                    digest.update(buffer, 0, read);
                    count += read;
                    if (count > MAX_FIRMWARE_BYTES) {
                        throw new IllegalStateException("Firmware package exceeded the 64 MiB safety limit.");
                    }
                }
                output.flush();
            } catch (Exception downloadError) {
                // Never leave a truncated package looking like a completed firmware image.
                //noinspection ResultOfMethodCallIgnored
                destination.delete();
                throw downloadError;
            }
            if (count == 0) {
                //noinspection ResultOfMethodCallIgnored
                destination.delete();
                throw new IllegalStateException("Firmware server returned an empty file.");
            }
            String sha256 = toHex(digest.digest());
            String contentType = connection.getContentType();
            if (recorder != null) recorder.record("HTTP", "SERVER_TO_PHONE", "FIRMWARE_FILE_SAVED",
                    null, null, null, status, "requested_url=" + url + ", final_url=" + finalUrl
                            + ", bytes=" + count + ", sha256=" + sha256
                            + ", content_type=" + contentType + ", cache_file=" + destination.getName());
            return new DownloadResult(destination, count, sha256, contentType, status, finalUrl);
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static String fetchConfig(Context context, TrafficRecorder recorder) throws Exception {
        HttpURLConnection connection = null;
        try {
            Map<String, String> headers = new HashMap<>();
            headers.put("Accept", "application/json");
            if (recorder != null) recorder.recordHttpRequest("GET", CONFIG_URL, headers, null);
            connection = (HttpURLConnection) new URL(CONFIG_URL).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(15000);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("Accept", "application/json");
            int status = connection.getResponseCode();
            byte[] body = readAll(status >= 400 ? connection.getErrorStream() : connection.getInputStream());
            if (recorder != null) recorder.recordHttpResponse("GET", CONFIG_URL, status,
                    flattenHeaders(connection.getHeaderFields()), body);
            if (status >= 200 && status < 300 && body.length > 0) {
                String json = new String(body, StandardCharsets.UTF_8);
                new JSONArray(json); // Validate before accepting the online configuration.
                return json;
            }
        } catch (Exception ignored) {
            // The original ZRun app falls back to its bundled qxOtaConfig.json asset.
        } finally {
            if (connection != null) connection.disconnect();
        }
        try (InputStream input = context.getAssets().open("qxOtaConfig.json")) {
            return new String(readAll(input), StandardCharsets.UTF_8);
        } catch (Exception assetError) {
            if (recorder != null) recorder.record("OTA", "LOCAL", "OTA_CONFIG_ASSET_MISSING",
                    null, null, null, null, assetError.getClass().getSimpleName() + ": " + assetError.getMessage());
            // The clean app bundles the recovered qxOtaConfig.json schema. If it is unavailable,
            // continue with the raw serial so the server response is still captured for analysis.
            return "[]";
        }
    }

    private static final class ModelResolution {
        final String model;
        final boolean mappingApplied;
        ModelResolution(String model, boolean mappingApplied) {
            this.model = model;
            this.mappingApplied = mappingApplied;
        }
    }

    private static ModelResolution resolveModel(String configJson, int serialNumber, String updateMode)
            throws Exception {
        String serial = Integer.toString(serialNumber);
        String resolved = serial;
        boolean matched = false;
        JSONArray configs = new JSONArray(configJson);
        for (int i = 0; i < configs.length(); i++) {
            JSONObject item = configs.optJSONObject(i);
            if (item == null) continue;
            String currentSerial = item.optString("cur_serial", item.optString("curSerial", ""));
            String mappedSerial = item.optString("new_serial", item.optString("newSerial", ""));
            String mappedMode = item.optString("update_mode", item.optString("updateMode", ""));
            if (serial.equals(currentSerial) && updateMode.equals(mappedMode) && !mappedSerial.isEmpty()) {
                // DEX-confirmed resolver: match curSerial + updateMode, return newSerial;
                // the original loop retains the last matching entry.
                resolved = mappedSerial;
                matched = true;
            }
        }
        return new ModelResolution(resolved, matched);
    }

    private static String normalizeVersion(String version) {
        if (version == null || version.trim().isEmpty()) {
            throw new IllegalArgumentException("Device firmware version is missing.");
        }
        // Preserve the vendor's full version string. E05 reports may contain four components.
        return version.trim();
    }

    private static byte[] readAll(InputStream input) throws Exception {
        if (input == null) return new byte[0];
        try (InputStream in = input; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[16384];
            int read;
            while ((read = in.read(buffer)) != -1) {
                if (output.size() + read > MAX_TEXT_RESPONSE_BYTES) {
                    throw new IllegalStateException("OTA text response exceeds the 4 MiB safety limit.");
                }
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        }
    }

    private static Map<String, String> flattenHeaders(Map<String, List<String>> headers) {
        Map<String, String> result = new HashMap<>();
        if (headers == null) return result;
        for (Map.Entry<String, List<String>> entry : headers.entrySet()) {
            if (entry.getKey() == null) continue;
            List<String> values = entry.getValue();
            result.put(entry.getKey(), values == null ? "" : String.join(",", values));
        }
        return result;
    }

    private static String toHex(byte[] bytes) {
        StringBuilder value = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) value.append(String.format(Locale.US, "%02x", b & 0xFF));
        return value.toString();
    }
}
