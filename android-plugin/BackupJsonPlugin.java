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
    private static final int MAX_BYTES = 25 * 1024 * 1024;

    private void diagnostic(String message) {
        android.util.Log.i("NaufalBackup", message);
        String line = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", java.util.Locale.US)
                .format(new java.util.Date()) + " | " + message + "\n";
        try (FileOutputStream out = new FileOutputStream(
                new File(getContext().getFilesDir(), "backup-diagnostics.log"), true)) {
            out.write(line.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            out.flush();
        } catch (Exception e) {
            android.util.Log.e("NaufalBackup", "Gagal menyimpan diagnostik", e);
        }
    }

    @PluginMethod
    public void getDiagnostics(PluginCall call) {
        File file = new File(getContext().getFilesDir(), "backup-diagnostics.log");
        if (!file.exists()) {
            JSObject result = new JSObject();
            result.put("text", "Belum ada catatan proses backup.");
            call.resolve(result);
            return;
        }
        try (InputStream in = new FileInputStream(file); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            JSObject result = new JSObject();
            result.put("text", new String(out.toByteArray(), java.nio.charset.StandardCharsets.UTF_8));
            call.resolve(result);
        } catch (Exception e) {
            call.reject("Gagal membaca diagnostik backup: " + e.getMessage(), e);
        }
    }

    private byte[] decodeAndValidate(String encoded) throws Exception {
        if (encoded == null || encoded.trim().isEmpty()) throw new Exception("Data backup kosong (0 byte)");
        byte[] bytes = Base64.decode(encoded, Base64.DEFAULT);
        if (bytes.length == 0) throw new Exception("Data backup kosong (0 byte)");
        if (bytes.length > MAX_BYTES) throw new Exception("Ukuran backup melebihi batas 25 MB");
        Object parsed = new JSONTokener(new String(bytes, java.nio.charset.StandardCharsets.UTF_8)).nextValue();
        if (!(parsed instanceof JSONObject)) throw new Exception("Struktur backup JSON tidak valid");
        return bytes;
    }

    @PluginMethod
    public void saveJson(PluginCall call) {
        try {
            byte[] payload = decodeAndValidate(call.getString("base64"));
            diagnostic("EXPORT_REQUEST bytes=" + payload.length);
            String filename = call.getString("filename", "backup-naufal-farma.json");
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/json");
            intent.putExtra(Intent.EXTRA_TITLE, filename);
            diagnostic("OPEN_DOCUMENT_PICKER");
            startActivityForResult(call, intent, "handleSaveJson");
        } catch (Exception e) {
            diagnostic("EXPORT_REQUEST_ERROR " + e.getClass().getSimpleName() + ": " + e.getMessage());
            call.reject("Backup JSON ditolak: " + e.getMessage(), e);
        }
    }

    @ActivityCallback
    private void handleSaveJson(PluginCall call, ActivityResult result) {
        if (call == null) {
            diagnostic("SAVE_CALLBACK call=null; activity/process mungkin dibuat ulang");
            return;
        }
        diagnostic("SAVE_CALLBACK resultCode=" + result.getResultCode());
        if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null
                || result.getData().getData() == null) {
            call.reject("Penyimpanan backup dibatalkan");
            return;
        }
        Uri uri = result.getData().getData();
        try {
            byte[] expected = decodeAndValidate(call.getString("base64"));
            try (OutputStream out = getContext().getContentResolver().openOutputStream(uri, "wt")) {
                if (out == null) throw new Exception("Lokasi penyimpanan tidak dapat dibuka");
                out.write(expected);
                out.flush();
            }
            diagnostic("WRITE_CLOSED bytes=" + expected.length);

            ByteArrayOutputStream verify = new ByteArrayOutputStream();
            try (InputStream in = getContext().getContentResolver().openInputStream(uri)) {
                if (in == null) throw new Exception("File tersimpan tetapi tidak dapat dibaca ulang");
                byte[] buffer = new byte[8192];
                int count;
                while ((count = in.read(buffer)) != -1) {
                    verify.write(buffer, 0, count);
                    if (verify.size() > MAX_BYTES) throw new Exception("Hasil file melebihi batas 25 MB");
                }
            }
            byte[] persisted = verify.toByteArray();
            diagnostic("READBACK bytes=" + persisted.length);
            if (persisted.length == 0) throw new Exception("Verifikasi gagal: file terbaca 0 byte");
            byte[] expectedHash = MessageDigest.getInstance("SHA-256").digest(expected);
            byte[] actualHash = MessageDigest.getInstance("SHA-256").digest(persisted);
            if (persisted.length != expected.length || !Arrays.equals(expectedHash, actualHash)) {
                throw new Exception("Verifikasi gagal: isi file berbeda dari data sumber");
            }

            long providerSize = -1;
            try (Cursor cursor = getContext().getContentResolver().query(
                    uri, new String[]{OpenableColumns.SIZE}, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int index = cursor.getColumnIndex(OpenableColumns.SIZE);
                    if (index >= 0 && !cursor.isNull(index)) providerSize = cursor.getLong(index);
                }
            }
            if (providerSize > 0 && providerSize != persisted.length) {
                throw new Exception("Ukuran metadata Android berbeda dari isi file");
            }

            JSObject response = new JSObject();
            response.put("saved", true);
            response.put("uri", uri.toString());
            response.put("bytes", persisted.length);
            response.put("providerSize", providerSize);
            response.put("verified", true);
            response.put("writeMethod", "saf-output-stream-readback-sha256");
            diagnostic("EXPORT_VERIFIED bytes=" + persisted.length + " providerSize=" + providerSize);
            call.resolve(response);
        } catch (Exception e) {
            diagnostic("EXPORT_ERROR " + e.getClass().getSimpleName() + ": " + e.getMessage());
            call.reject("Gagal menyimpan backup JSON: " + e.getMessage(), e);
        }
    }

    @PluginMethod
    public void readJson(PluginCall call) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES,
                new String[]{"application/json", "text/json", "application/octet-stream"});
        diagnostic("IMPORT_PICKER_OPEN");
        startActivityForResult(call, intent, "handleReadJson");
    }

    @ActivityCallback
    private void handleReadJson(PluginCall call, ActivityResult result) {
        if (call == null) {
            diagnostic("IMPORT_CALLBACK call=null; activity/process mungkin dibuat ulang");
            return;
        }
        if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null
                || result.getData().getData() == null) {
            call.reject("Pemilihan file backup dibatalkan");
            return;
        }
        Uri uri = result.getData().getData();
        diagnostic("IMPORT_URI_RECEIVED");
        try (InputStream in = getContext().getContentResolver().openInputStream(uri);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            if (in == null) throw new Exception("File tidak dapat dibuka");
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) {
                if (out.size() + count > MAX_BYTES) throw new Exception("Ukuran backup melebihi batas 25 MB");
                out.write(buffer, 0, count);
            }
            byte[] fileBytes = out.toByteArray();
            diagnostic("IMPORT_READ bytes=" + fileBytes.length);
            if (fileBytes.length == 0) throw new Exception("File backup kosong (0 byte)");
            Object parsed = new JSONTokener(new String(fileBytes, java.nio.charset.StandardCharsets.UTF_8)).nextValue();
            if (!(parsed instanceof JSONObject)) throw new Exception("Isi file bukan JSON backup yang valid");
            JSObject response = new JSObject();
            response.put("base64", Base64.encodeToString(fileBytes, Base64.NO_WRAP));
            response.put("filename", uri.getLastPathSegment());
            response.put("bytes", fileBytes.length);
            call.resolve(response);
        } catch (Exception e) {
            diagnostic("IMPORT_ERROR " + e.getClass().getSimpleName() + ": " + e.getMessage());
            call.reject("Gagal membaca backup JSON: " + e.getMessage(), e);
        }
    }
}
