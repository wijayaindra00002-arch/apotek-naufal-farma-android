package com.naufalfarma.pos;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.util.Base64;
import androidx.activity.result.ActivityResult;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.util.Arrays;
import org.json.JSONObject;
import org.json.JSONTokener;

@CapacitorPlugin(name = "BackupJson")
public class BackupJsonPlugin extends Plugin {
    private void recordDiagnostic(String message) {
        String line = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", java.util.Locale.US)
                .format(new java.util.Date()) + " | " + message + "\n";
        android.util.Log.i("NaufalBackup", message);
        try (FileOutputStream out = new FileOutputStream(new File(getContext().getFilesDir(), "backup-diagnostics.log"), true)) {
            out.write(line.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            out.flush();
        } catch (Exception ignored) { android.util.Log.e("NaufalBackup", "Could not persist diagnostics", ignored); }
    }

    @PluginMethod
    public void logEvent(PluginCall call) {
        String message = call.getString("message", "event kosong");
        if (message.length() > 2000) message = message.substring(0, 2000);
        recordDiagnostic("WEBVIEW " + message);
        JSObject result = new JSObject();
        result.put("logged", true);
        call.resolve(result);
    }

    @PluginMethod
    public void getDiagnostics(PluginCall call) {
        File file = new File(getContext().getFilesDir(), "backup-diagnostics.log");
        if (!file.exists()) { JSObject result = new JSObject(); result.put("text", "Belum ada catatan proses backup."); call.resolve(result); return; }
        try (InputStream in = new FileInputStream(file); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[2048]; int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            JSObject result = new JSObject();
            result.put("text", new String(out.toByteArray(), java.nio.charset.StandardCharsets.UTF_8));
            call.resolve(result);
        } catch (Exception e) { call.reject("Gagal membaca diagnostik backup: " + e.getMessage(), e); }
    }
    private byte[] decodeAndValidate(String encoded) throws Exception {
        if (encoded == null || encoded.trim().isEmpty()) throw new Exception("Data backup kosong (0 byte)");
        byte[] bytes = Base64.decode(encoded, Base64.DEFAULT);
        if (bytes.length == 0) throw new Exception("Data backup kosong (0 byte)");
        if (bytes.length > 25 * 1024 * 1024) throw new Exception("Ukuran backup melebihi batas 25 MB");
        Object parsed = new JSONTokener(new String(bytes, java.nio.charset.StandardCharsets.UTF_8)).nextValue();
        if (!(parsed instanceof JSONObject)) throw new Exception("Struktur backup JSON tidak valid");
        return bytes;
    }

    @PluginMethod
    public void saveJson(PluginCall call) {
        try {
            byte[] payload = decodeAndValidate(call.getString("base64"));
            recordDiagnostic("EXPORT_REQUEST bytes=" + payload.length);
            String filename = call.getString("filename", "backup-naufal-farma.json");
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/json");
            intent.putExtra(Intent.EXTRA_TITLE, filename);
            recordDiagnostic("OPEN_DOCUMENT_PICKER");
            startActivityForResult(call, intent, "handleSaveJson");
        } catch (Exception e) {
            recordDiagnostic("EXPORT_REQUEST_ERROR " + e.getClass().getSimpleName() + ": " + e.getMessage());
            call.reject("Backup JSON ditolak: " + e.getMessage(), e);
        }
    }

    @ActivityCallback
    private void handleSaveJson(PluginCall call, ActivityResult result) {
        if (call == null) { recordDiagnostic("SAVE_CALLBACK call=null (activity/process may have been recreated)"); return; }
        recordDiagnostic("SAVE_CALLBACK resultCode=" + result.getResultCode());
        if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null || result.getData().getData() == null) {
            call.reject("Penyimpanan backup dibatalkan");
            return;
        }
        Uri uri = result.getData().getData();
        recordDiagnostic("SAVE_URI_RECEIVED");
        try {
            byte[] expected = decodeAndValidate(call.getString("base64"));

            // Use the Storage Access Framework output stream contract consistently.
            // Keep one owner for the SAF output stream and close it before read-back verification.
            try (OutputStream out = getContext().getContentResolver().openOutputStream(uri, "wt")) {
                if (out == null) throw new Exception("Lokasi penyimpanan tidak dapat dibuka");
                out.write(expected);
                out.flush();
            }
            recordDiagnostic("WRITE_CLOSED bytes=" + expected.length);

            // Read back the actual document bytes after the output stream has closed.
            ByteArrayOutputStream verify = new ByteArrayOutputStream();
            try (InputStream in = getContext().getContentResolver().openInputStream(uri)) {
                if (in == null) throw new Exception("File tersimpan tetapi tidak dapat dibaca ulang");
                byte[] buffer = new byte[8192];
                int count;
                while ((count = in.read(buffer)) != -1) {
                    verify.write(buffer, 0, count);
                    if (verify.size() > 25 * 1024 * 1024) throw new Exception("Hasil file melebihi batas 25 MB");
                }
            }
            byte[] persisted = verify.toByteArray();
            recordDiagnostic("READBACK bytes=" + persisted.length);
            if (persisted.length == 0) throw new Exception("Verifikasi gagal: isi file yang dibaca ulang 0 byte");
            if (persisted.length != expected.length || !Arrays.equals(
                    MessageDigest.getInstance("SHA-256").digest(persisted),
                    MessageDigest.getInstance("SHA-256").digest(expected))) {
                throw new Exception("Verifikasi gagal: isi file berbeda dari data yang akan disimpan");
            }

            // Also inspect the document-provider metadata shown by Android file pickers/managers.
            long providerSize = -1;
            try (Cursor cursor = getContext().getContentResolver().query(uri,
                    new String[]{OpenableColumns.SIZE}, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int sizeColumn = cursor.getColumnIndex(OpenableColumns.SIZE);
                    if (sizeColumn >= 0 && !cursor.isNull(sizeColumn)) providerSize = cursor.getLong(sizeColumn);
                }
            }
            if (providerSize <= 0) throw new Exception("Backup ditolak: Android tidak memberikan ukuran file yang valid (0/tidak diketahui). Pilih folder Penyimpanan internal yang melaporkan ukuran file.");
            if (providerSize != persisted.length) {
                throw new Exception("Ukuran metadata Android (" + providerSize + " byte) berbeda dari isi file (" + persisted.length + " byte)");
            }

            JSObject response = new JSObject();
            response.put("saved", true);
            response.put("uri", uri.toString());
            response.put("bytes", persisted.length);
            response.put("providerSize", providerSize);
            response.put("verified", true);
            response.put("writeMethod", "saf-output-stream");
            recordDiagnostic("EXPORT_VERIFIED bytes=" + persisted.length + " providerSize=" + providerSize);
            call.resolve(response);
        } catch (Exception e) {
            recordDiagnostic("EXPORT_ERROR " + e.getClass().getSimpleName() + ": " + e.getMessage());
            call.reject("Gagal menyimpan backup JSON: " + e.getMessage(), e);
        }
    }

    @PluginMethod
    public void readJson(PluginCall call) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/json", "text/json", "application/octet-stream"});
        startActivityForResult(call, intent, "handleReadJson");
    }

    @ActivityCallback
    private void handleReadJson(PluginCall call, ActivityResult result) {
        if (call == null) return;
        if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null || result.getData().getData() == null) {
            call.reject("Pemilihan file backup dibatalkan");
            return;
        }
        Uri uri = result.getData().getData();
        recordDiagnostic("IMPORT_URI_RECEIVED");
        try (InputStream in = getContext().getContentResolver().openInputStream(uri);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            if (in == null) throw new Exception("File tidak dapat dibuka");
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) {
                if (out.size() + count > 25 * 1024 * 1024) throw new Exception("Ukuran backup melebihi batas 25 MB");
                out.write(buffer, 0, count);
            }
            byte[] fileBytes = out.toByteArray();
            recordDiagnostic("IMPORT_READ bytes=" + fileBytes.length);
            if (fileBytes.length == 0) throw new Exception("File backup kosong (0 byte)");
            Object parsed = new JSONTokener(new String(fileBytes, java.nio.charset.StandardCharsets.UTF_8)).nextValue();
            if (!(parsed instanceof JSONObject)) throw new Exception("Isi file bukan JSON backup yang valid");
            JSObject response = new JSObject();
            response.put("base64", Base64.encodeToString(fileBytes, Base64.NO_WRAP));
            response.put("filename", uri.getLastPathSegment());
            response.put("bytes", fileBytes.length);
            call.resolve(response);
        } catch (Exception e) {
            recordDiagnostic("IMPORT_ERROR " + e.getClass().getSimpleName() + ": " + e.getMessage());
            call.reject("Gagal membaca backup JSON: " + e.getMessage(), e);
        }
    }
}
