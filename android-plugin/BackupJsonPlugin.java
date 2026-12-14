package com.naufalfarma.pos;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.util.Base64;
import androidx.activity.result.ActivityResult;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

@CapacitorPlugin(name = "BackupJson")
public class BackupJsonPlugin extends Plugin {
    @PluginMethod
    public void saveJson(PluginCall call) {
        String base64 = call.getString("base64");
        String filename = call.getString("filename", "backup-naufal-farma.json");
        if (base64 == null || base64.isEmpty()) {
            call.reject("Data backup JSON kosong");
            return;
        }
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, filename);
        startActivityForResult(call, intent, "handleSaveJson");
    }

    @ActivityCallback
    private void handleSaveJson(PluginCall call, ActivityResult result) {
        if (call == null) return;
        if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null) {
            call.reject("Penyimpanan backup dibatalkan");
            return;
        }
        Uri uri = result.getData().getData();
        try {
            byte[] bytes = Base64.decode(call.getString("base64"), Base64.DEFAULT);
            try (OutputStream out = getContext().getContentResolver().openOutputStream(uri)) {
                if (out == null) throw new Exception("Lokasi penyimpanan tidak dapat dibuka");
                out.write(bytes);
                out.flush();
            }
            JSObject response = new JSObject();
            response.put("saved", true);
            response.put("uri", uri.toString());
            response.put("bytes", bytes.length);
            call.resolve(response);
        } catch (Exception e) {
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
        if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null) {
            call.reject("Pemilihan file backup dibatalkan");
            return;
        }
        Uri uri = result.getData().getData();
        try (InputStream in = getContext().getContentResolver().openInputStream(uri);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            if (in == null) throw new Exception("File tidak dapat dibuka");
            byte[] buffer = new byte[8192];
            int count;
            int total = 0;
            while ((count = in.read(buffer)) != -1) {
                total += count;
                if (total > 25 * 1024 * 1024) throw new Exception("Ukuran backup melebihi batas 25 MB");
                out.write(buffer, 0, count);
            }
            JSObject response = new JSObject();
            response.put("base64", Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP));
            response.put("filename", uri.getLastPathSegment());
            response.put("bytes", total);
            call.resolve(response);
        } catch (Exception e) {
            call.reject("Gagal membaca backup JSON: " + e.getMessage(), e);
        }
    }
}
