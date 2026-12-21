package com.naufalfarma.pos;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import androidx.activity.result.ActivityResult;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

@CapacitorPlugin(name = "DatabaseBackup")
public class DatabaseBackupPlugin extends Plugin {
    private static final long MAX_BYTES = 50L * 1024L * 1024L;
    private File exportFile() { return new File(getContext().getCacheDir(), "naufal-backup.db"); }

    // Stage the potentially large snapshot before launching Android's document picker.
    // This keeps the payload out of Capacitor's saved ActivityResult PluginCall/Bundle.
    @PluginMethod
    public void prepareDatabase(PluginCall call) {
        String payload = call.getString("payload");
        if (payload == null || payload.trim().isEmpty()) { call.reject("Data aplikasi kosong; backup ditolak."); return; }
        File file = exportFile();
        SQLiteDatabase db = null;
        try {
            if (payload.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAX_BYTES) throw new Exception("Data backup melebihi batas 50 MB");
            if (file.exists() && !file.delete()) throw new Exception("File backup sementara lama tidak dapat dibersihkan");
            db = SQLiteDatabase.openOrCreateDatabase(file, null);
            db.setVersion(1);
            db.execSQL("CREATE TABLE app_state (id INTEGER PRIMARY KEY, schema_version INTEGER NOT NULL, payload TEXT NOT NULL)");
            android.content.ContentValues values = new android.content.ContentValues();
            values.put("id", 1); values.put("schema_version", 1); values.put("payload", payload);
            db.insertOrThrow("app_state", null, values);
            db.close(); db = null;

            SQLiteDatabase check = SQLiteDatabase.openDatabase(file.getAbsolutePath(), null, SQLiteDatabase.OPEN_READONLY);
            boolean valid;
            try (Cursor integrity = check.rawQuery("PRAGMA integrity_check", null)) {
                valid = integrity.moveToFirst() && "ok".equalsIgnoreCase(integrity.getString(0));
            }
            try (Cursor row = check.rawQuery("SELECT COUNT(*) FROM app_state WHERE id=1 AND schema_version=1 AND length(payload)>0", null)) {
                valid = valid && row.moveToFirst() && row.getInt(0) == 1;
            }
            check.close();
            if (!valid || !file.isFile() || file.length() <= 0 || file.length() > MAX_BYTES) throw new Exception("Validasi database backup gagal");
            JSObject response = new JSObject();
            response.put("prepared", true);
            response.put("bytes", file.length());
            call.resolve(response);
        } catch (Exception e) {
            if (db != null) db.close();
            if (file.exists()) file.delete();
            call.reject("Gagal menyiapkan database backup: " + e.getMessage(), e);
        }
    }

    @PluginMethod
    public void exportPreparedDatabase(PluginCall call) {
        File file = exportFile();
        try {
            if (!file.isFile() || file.length() <= 0 || file.length() > MAX_BYTES) throw new Exception("Database backup sementara tidak tersedia atau tidak valid");
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/vnd.sqlite3");
            intent.putExtra(Intent.EXTRA_TITLE, "Apotek-Naufal-Farma-" + System.currentTimeMillis() + ".db");
            startActivityForResult(call, intent, "handleExport");
        } catch (Exception e) {
            if (file.exists()) file.delete();
            call.reject("Gagal membuka penyimpanan database: " + e.getMessage(), e);
        }
    }

    @ActivityCallback
    private void handleExport(PluginCall call, ActivityResult result) {
        if (call == null) return;
        File file = exportFile();
        try {
            if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null) throw new Exception("Penyimpanan dibatalkan");
            if (!file.isFile() || file.length() <= 0 || file.length() > MAX_BYTES) throw new Exception("File database sementara kosong atau melebihi 50 MB");
            Uri uri = result.getData().getData();
            long total = 0;
            try (InputStream in = new FileInputStream(file);
                 OutputStream out = getContext().getContentResolver().openOutputStream(uri, "w")) {
                if (out == null) throw new Exception("Lokasi tujuan tidak dapat dibuka");
                byte[] buffer = new byte[8192]; int n;
                while ((n = in.read(buffer)) != -1) { total += n; if (total > MAX_BYTES) throw new Exception("Database melebihi batas 50 MB"); out.write(buffer, 0, n); }
                out.flush();
            }
            if (total <= 0) throw new Exception("Tidak ada byte yang berhasil ditulis");
            JSObject response = new JSObject(); response.put("saved", true); response.put("bytes", total); response.put("uri", uri.toString());
            call.resolve(response);
        } catch (Exception e) { call.reject("Backup database gagal: " + e.getMessage(), e); }
        finally { if (file.exists()) file.delete(); }
    }

    @PluginMethod
    public void importDatabase(PluginCall call) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE); intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/vnd.sqlite3", "application/x-sqlite3", "application/octet-stream"});
        startActivityForResult(call, intent, "handleImport");
    }

    @ActivityCallback
    private void handleImport(PluginCall call, ActivityResult result) {
        if (call == null) return;
        File file = new File(getContext().getCacheDir(), "naufal-restore-" + System.currentTimeMillis() + ".db");
        try {
            if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null) throw new Exception("Pemilihan database dibatalkan");
            Uri uri = result.getData().getData(); long total = 0;
            try (InputStream in = getContext().getContentResolver().openInputStream(uri);
                 OutputStream out = new FileOutputStream(file)) {
                if (in == null) throw new Exception("File database tidak dapat dibuka");
                byte[] buffer = new byte[8192]; int n;
                while ((n = in.read(buffer)) != -1) { total += n; if (total > MAX_BYTES) throw new Exception("Database melebihi batas 50 MB"); out.write(buffer, 0, n); }
                out.flush();
            }
            if (total <= 0) throw new Exception("Database kosong");
            String payload;
            try (SQLiteDatabase db = SQLiteDatabase.openDatabase(file.getAbsolutePath(), null, SQLiteDatabase.OPEN_READONLY)) {
                try (Cursor integrity = db.rawQuery("PRAGMA integrity_check", null)) {
                    if (!integrity.moveToFirst() || !"ok".equalsIgnoreCase(integrity.getString(0))) throw new Exception("Integritas database tidak valid");
                }
                try (Cursor row = db.rawQuery("SELECT schema_version, payload FROM app_state WHERE id=1 LIMIT 1", null)) {
                    if (!row.moveToFirst() || row.getInt(0) != 1) throw new Exception("Versi skema database tidak dikenal");
                    payload = row.getString(1);
                }
            }
            if (payload == null || payload.trim().isEmpty()) throw new Exception("Data aplikasi dalam database kosong");
            JSObject response = new JSObject(); response.put("payload", payload); response.put("bytes", total); call.resolve(response);
        } catch (Exception e) { call.reject("Restore database ditolak: " + e.getMessage(), e); }
        finally { if (file.exists()) file.delete(); }
    }
}