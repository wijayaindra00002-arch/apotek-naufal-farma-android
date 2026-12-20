package com.naufalfarma.pos;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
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
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

@CapacitorPlugin(name = "DatabaseBackup")
public class DatabaseBackupPlugin extends Plugin {
    private static final int MAX_BYTES = 50 * 1024 * 1024;

    @PluginMethod
    public void exportDatabase(PluginCall call) {
        String payload = call.getString("payload");
        if (payload == null || payload.trim().isEmpty()) {
            call.reject("Data aplikasi kosong; backup database ditolak.");
            return;
        }
        File dbFile = new File(getContext().getCacheDir(), "naufal-backup-" + System.currentTimeMillis() + ".db");
        try {
            SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(dbFile, null);
            db.execSQL("CREATE TABLE app_state (id INTEGER PRIMARY KEY CHECK(id=1), schema_version INTEGER NOT NULL, payload TEXT NOT NULL)");
            android.content.ContentValues values = new android.content.ContentValues();
            values.put("id", 1);
            values.put("schema_version", 1);
            values.put("payload", payload);
            db.insertOrThrow("app_state", null, values);
            db.execSQL("PRAGMA wal_checkpoint(FULL)");
            db.close();
            SQLiteDatabase check = SQLiteDatabase.openDatabase(dbFile.getAbsolutePath(), null, SQLiteDatabase.OPEN_READONLY);
            Cursor integrity = check.rawQuery("PRAGMA integrity_check", null);
            boolean valid = integrity.moveToFirst() && "ok".equalsIgnoreCase(integrity.getString(0));
            integrity.close();
            check.close();
            if (!valid || dbFile.length() <= 0) throw new Exception("Validasi database hasil backup gagal");
            call.getData().put("databasePath", dbFile.getAbsolutePath());
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/vnd.sqlite3");
            intent.putExtra(Intent.EXTRA_TITLE, "Apotek-Naufal-Farma-" + System.currentTimeMillis() + ".db");
            startActivityForResult(call, intent, "handleExport");
        } catch (Exception e) {
            dbFile.delete();
            call.reject("Gagal membuat database backup: " + e.getMessage(), e);
        }
    }

    @ActivityCallback
    private void handleExport(PluginCall call, ActivityResult result) {
        if (call == null) return;
        String path = call.getString("databasePath");
        File dbFile = path == null ? null : new File(path);
        try {
            if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null)
                throw new Exception("Penyimpanan database dibatalkan");
            if (dbFile == null || !dbFile.isFile() || dbFile.length() <= 0)
                throw new Exception("File database backup tidak ditemukan atau kosong");
            Uri uri = result.getData().getData();
            try (InputStream in = new java.io.FileInputStream(dbFile);
                 OutputStream out = getContext().getContentResolver().openOutputStream(uri, "wt")) {
                if (out == null) throw new Exception("Lokasi tujuan tidak dapat dibuka");
                byte[] buffer = new byte[8192]; int n; long total = 0;
                while ((n = in.read(buffer)) != -1) { total += n; if (total > MAX_BYTES) throw new Exception("Database melebihi batas 50 MB"); out.write(buffer, 0, n); }
                out.flush();
                JSObject response = new JSObject(); response.put("saved", true); response.put("bytes", total); response.put("uri", uri.toString()); call.resolve(response);
            }
        } catch (Exception e) { call.reject("Backup database gagal: " + e.getMessage(), e); }
        finally { if (dbFile != null) dbFile.delete(); }
    }

    @PluginMethod
    public void importDatabase(PluginCall call) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/vnd.sqlite3", "application/x-sqlite3", "application/octet-stream"});
        startActivityForResult(call, intent, "handleImport");
    }

    @ActivityCallback
    private void handleImport(PluginCall call, ActivityResult result) {
        if (call == null) return;
        File dbFile = new File(getContext().getCacheDir(), "naufal-restore-" + System.currentTimeMillis() + ".db");
        try {
            if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null)
                throw new Exception("Pemilihan database dibatalkan");
            Uri uri = result.getData().getData();
            try (InputStream in = getContext().getContentResolver().openInputStream(uri);
                 OutputStream out = new java.io.FileOutputStream(dbFile)) {
                if (in == null) throw new Exception("File database tidak dapat dibuka");
                byte[] buffer = new byte[8192]; int n; long total = 0;
                while ((n = in.read(buffer)) != -1) { total += n; if (total > MAX_BYTES) throw new Exception("Database melebihi batas 50 MB"); out.write(buffer, 0, n); }
            }
            if (dbFile.length() <= 0) throw new Exception("Database kosong; restore ditolak");
            SQLiteDatabase db = SQLiteDatabase.openDatabase(dbFile.getAbsolutePath(), null, SQLiteDatabase.OPEN_READONLY);
            Cursor integrity = db.rawQuery("PRAGMA integrity_check", null);
            boolean valid = integrity.moveToFirst() && "ok".equalsIgnoreCase(integrity.getString(0));
            integrity.close();
            if (!valid) { db.close(); throw new Exception("PRAGMA integrity_check gagal"); }
            Cursor row = db.rawQuery("SELECT schema_version, payload FROM app_state WHERE id=1 LIMIT 1", null);
            if (!row.moveToFirst() || row.getInt(0) != 1) { row.close(); db.close(); throw new Exception("Skema database tidak dikenal"); }
            String payload = row.getString(1); row.close(); db.close();
            if (payload == null || payload.trim().isEmpty()) throw new Exception("Data aplikasi di database kosong");
            JSObject response = new JSObject(); response.put("payload", payload); response.put("bytes", dbFile.length()); call.resolve(response);
        } catch (Exception e) { call.reject("Restore database ditolak: " + e.getMessage(), e); }
        finally { dbFile.delete(); }
    }
}