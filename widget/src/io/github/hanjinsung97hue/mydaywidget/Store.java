package io.github.hanjinsung97hue.mydaywidget;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** 기기 안 저장소. 로그인 정보와 일정은 휴대폰의 보안 키(Android Keystore)로 암호화해서 저장해요. */
final class Store {
    private static final String KEY = "myday";
    static final Object LOCK = new Object();
    private final SharedPreferences p;

    Store(Context c) { p = c.getSharedPreferences("widget", Context.MODE_PRIVATE); }

    // 암호화해서 저장하는 값
    String token() { return dec(p.getString("token", null)); }
    String email() { return dec(p.getString("email", null)); }
    String uid() { return dec(p.getString("uid", null)); }
    /** 오늘 화면을 그릴 때 쓰는 데이터 (timetable + planner) */
    String data() { return dec(p.getString("data", null)); }

    void setToken(String v) { p.edit().putString("token", enc(v)).commit(); }
    void setData(String v, long at) { p.edit().putString("data", enc(v)).putLong("syncedAt", at).putString("error", "").commit(); }

    void link(String token, String uid, String email, boolean owner, String browser) {
        synchronized (LOCK) {
            p.edit().putString("token", enc(token)).putString("uid", enc(uid)).putString("email", enc(email))
                .putBoolean("owner", owner).putString("browser", browser)
                .remove("data").remove("syncedAt").putString("error", "").commit();
        }
    }

    void unlink() {
        synchronized (LOCK) {
            p.edit().remove("token").remove("uid").remove("email").remove("owner")
                .remove("data").remove("syncedAt").remove("error").commit();
        }
    }

    boolean linked() { return p.contains("token"); }
    boolean owner() { return p.getBoolean("owner", false); }
    void setOwner(boolean v) { p.edit().putBoolean("owner", v).commit(); }
    /** 위젯을 연결할 때 로그인돼 있던 브라우저. 본앱도 여기서 열어야 로그인이 이어져요 */
    String browser() { return p.getString("browser", null); }
    long syncedAt() { return p.getLong("syncedAt", 0); }
    String error() { return p.getString("error", ""); }
    void setError(String v) { p.edit().putString("error", v).commit(); }
    boolean masked() { return p.getBoolean("masked", false); }
    void setMasked(boolean v) { p.edit().putBoolean("masked", v).commit(); }
    int newCode() { return p.getInt("newCode", 0); }
    String newName() { return p.getString("newName", ""); }
    long updateCheckedAt() { return p.getLong("updAt", 0); }
    void setUpdate(int code, String name) { p.edit().putInt("newCode", code).putString("newName", name).putLong("updAt", System.currentTimeMillis()).commit(); }
    boolean hasUpdate() { return newCode() > Config.VERSION_CODE; }

    private static SecretKey key() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        SecretKey k = (SecretKey) ks.getKey(KEY, null);
        if (k != null) return k;
        KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(KEY, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256).build());
        return g.generateKey();
    }

    private static synchronized String enc(String v) {
        if (v == null) return null;
        try {
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, key());
            byte[] iv = c.getIV(), body = c.doFinal(v.getBytes(StandardCharsets.UTF_8));
            byte[] out = Arrays.copyOf(iv, iv.length + body.length); // 앞 12바이트가 iv
            System.arraycopy(body, 0, out, iv.length, body.length);
            return Base64.encodeToString(out, Base64.NO_WRAP);
        } catch (Exception e) {
            throw new IllegalStateException("암호화 실패", e); // 평문으로는 절대 저장하지 않아요
        }
    }

    private static synchronized String dec(String v) {
        if (v == null) return null;
        try {
            byte[] in = Base64.decode(v, Base64.NO_WRAP);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, in, 0, 12));
            return new String(c.doFinal(in, 12, in.length - 12), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null; // 키가 바뀌었으면 다시 연결하면 돼요
        }
    }
}
