package com.naufalfarma.pos;

import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

@CapacitorPlugin(name = "GithubSync")
public class GithubSyncPlugin extends Plugin {
    private static final String OWNER = "wijayaindra00002-arch";
    private static final String REPO = "apotek-naufal-farma-android";
    private static final String PATH = "data/xReport2-1.csv";
    private static final String BRANCH = "main";
    private static final String KEY_ALIAS = "naufal_github_token_key";
    private static final String PREFS = "naufal_github_secure";
    private static final String TOKEN_KEY = "encrypted_token";
    private static final String USER_KEY = "github_user";

    private SecretKey getSecretKey() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (store.containsAlias(KEY_ALIAS)) return (SecretKey) store.getKey(KEY_ALIAS, null);
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }

    private void storeToken(String token) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getSecretKey());
        byte[] encrypted = cipher.doFinal(token.getBytes(StandardCharsets.UTF_8));
        byte[] packed = new byte[cipher.getIV().length + encrypted.length];
        System.arraycopy(cipher.getIV(), 0, packed, 0, cipher.getIV().length);
        System.arraycopy(encrypted, 0, packed, cipher.getIV().length, encrypted.length);
        prefs().edit().putString(TOKEN_KEY, Base64.encodeToString(packed, Base64.NO_WRAP)).apply();
    }

    private String readToken() throws Exception {
        String value = prefs().getString(TOKEN_KEY, null);
        if (value == null) return null;
        byte[] packed = Base64.decode(value, Base64.NO_WRAP);
        if (packed.length < 13) throw new Exception("Penyimpanan token rusak. Hubungkan ulang GitHub.");
        byte[] iv = new byte[12], encrypted = new byte[packed.length - 12];
        System.arraycopy(packed, 0, iv, 0, 12);
        System.arraycopy(packed, 12, encrypted, 0, encrypted.length);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, getSecretKey(), new GCMParameterSpec(128, iv));
        return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
    }

    private SharedPreferences prefs() {
        return getContext().getSharedPreferences(PREFS, 0);
    }

    private JSONObject request(String method, String url, String token, JSONObject body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod(method);
        c.setConnectTimeout(15000);
        c.setReadTimeout(25000);
        c.setRequestProperty("Accept", "application/vnd.github+json");
        c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
        c.setRequestProperty("User-Agent", "Apotek-Naufal-Farma-Android");
        if (token != null) c.setRequestProperty("Authorization", "Bearer " + token);
        if (body != null) {
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            try (OutputStream out = c.getOutputStream()) {
                out.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
        }
        int code = c.getResponseCode();
        InputStream stream = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
        String response = "";
        if (stream != null) {
            try (InputStream in = stream; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192]; int n;
                while ((n = in.read(buffer)) != -1) {
                    if (out.size() + n > 12 * 1024 * 1024) throw new Exception("Respons GitHub terlalu besar");
                    out.write(buffer, 0, n);
                }
                response = new String(out.toByteArray(), StandardCharsets.UTF_8);
            }
        }
        c.disconnect();
        JSONObject parsed;
        try { parsed = response.isEmpty() ? new JSONObject() : new JSONObject(response); }
        catch (Exception e) { parsed = new JSONObject().put("raw", response); }
        if (code < 200 || code >= 300) {
            String message = parsed.optString("message", "HTTP " + code);
            throw new Exception("GitHub " + code + ": " + message);
        }
        return parsed;
    }

    private String api(String suffix) {
        return "https://api.github.com/repos/" + OWNER + "/" + REPO + "/" + suffix;
    }

    @PluginMethod
    public void authorize(PluginCall call) {
        String token = call.getString("token", "").trim();
        if (token.length() < 20) { call.reject("Token GitHub tidak valid atau kosong"); return; }
        new Thread(() -> {
            try {
                JSONObject user = request("GET", "https://api.github.com/user", token, null);
                request("GET", "https://api.github.com/repos/" + OWNER + "/" + REPO, token, null);
                storeToken(token);
                String login = user.optString("login", "GitHub");
                prefs().edit().putString(USER_KEY, login).apply();
                JSObject result = new JSObject();
                result.put("connected", true);
                result.put("login", login);
                result.put("message", "Akun GitHub berhasil diverifikasi. Izin tulis CSV diuji saat unggah pertama.");
                call.resolve(result);
            } catch (Exception e) {
                call.reject("Autentikasi GitHub gagal: " + e.getMessage(), e);
            }
        }).start();
    }

    @PluginMethod
    public void status(PluginCall call) {
        JSObject result = new JSObject();
        result.put("connected", prefs().contains(TOKEN_KEY));
        result.put("login", prefs().getString(USER_KEY, ""));
        call.resolve(result);
    }

    @PluginMethod
    public void disconnect(PluginCall call) {
        prefs().edit().remove(TOKEN_KEY).remove(USER_KEY).apply();
        JSObject result = new JSObject();
        result.put("connected", false);
        call.resolve(result);
    }

    @PluginMethod
    public void downloadCsv(PluginCall call) {
        new Thread(() -> {
            try {
                String token = readToken();
                if (token == null) throw new Exception("GitHub belum dihubungkan");
                JSONObject file = request("GET", api("contents/" + PATH + "?ref=" + BRANCH), token, null);
                String content = file.optString("content", "").replace("\n", "").replace("\r", "");
                if (content.isEmpty()) throw new Exception("CSV di GitHub kosong atau berukuran terlalu besar untuk Contents API");
                JSObject result = new JSObject();
                result.put("base64", content);
                result.put("sha", file.optString("sha", ""));
                result.put("path", PATH);
                result.put("branch", BRANCH);
                call.resolve(result);
            } catch (Exception e) {
                call.reject("Unduh CSV GitHub gagal: " + e.getMessage(), e);
            }
        }).start();
    }

    @PluginMethod
    public void uploadCsv(PluginCall call) {
        String base64 = call.getString("base64", "");
        if (base64.isEmpty()) { call.reject("File CSV kosong"); return; }
        if (base64.length() > 10 * 1024 * 1024) { call.reject("CSV melebihi batas aman 7,5 MB"); return; }
        new Thread(() -> {
            try {
                String token = readToken();
                if (token == null) throw new Exception("GitHub belum dihubungkan");
                JSONObject current = null;
                try { current = request("GET", api("contents/" + PATH + "?ref=" + BRANCH), token, null); }
                catch (Exception e) { if (e.getMessage() == null || !e.getMessage().contains("GitHub 404")) throw e; }
                JSONObject body = new JSONObject();
                body.put("message", "Sync CSV produk dari aplikasi Apotek Naufal Farma");
                body.put("content", base64.replaceAll("\\s", ""));
                body.put("branch", BRANCH);
                if (current != null && current.has("sha")) body.put("sha", current.getString("sha"));
                JSONObject saved = request("PUT", api("contents/" + PATH), token, body);
                JSObject result = new JSObject();
                result.put("uploaded", true);
                result.put("commit", saved.optJSONObject("commit") == null ? "" : saved.getJSONObject("commit").optString("sha", ""));
                result.put("path", PATH);
                result.put("branch", BRANCH);
                call.resolve(result);
            } catch (Exception e) {
                call.reject("Unggah CSV GitHub gagal: " + e.getMessage() + ". Pastikan token memiliki Contents: Read and write.", e);
            }
        }).start();
    }
}
