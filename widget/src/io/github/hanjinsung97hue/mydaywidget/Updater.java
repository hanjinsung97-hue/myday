package io.github.hanjinsung97hue.mydaywidget;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageInfo;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import org.json.JSONObject;

/**
 * 새 버전 확인과 설치. 파일은 이 앱의 저장소 주소에서만 받고, 받은 파일이 안내된 값(sha256)과 같은지 확인해요.
 * 서명이 다른 파일은 안드로이드가 업데이트로 설치해 주지 않아요.
 */
final class Updater {
    /** 새 버전 정보를 확인해요. force가 아니면 하루에 한 번만. 실패하면 null */
    static JSONObject check(Context c, boolean force) {
        Store st = new Store(c);
        if (!force && System.currentTimeMillis() - st.updateCheckedAt() < 24 * 3600 * 1000L) return null;
        try {
            JSONObject o = new JSONObject(new String(get(Config.UPDATE_URL + "latest.json", 64 << 10), "UTF-8"));
            st.setUpdate(o.getInt("versionCode"), o.getString("versionName"));
            return o;
        } catch (Exception e) { return null; }
    }

    static void install(Context c, JSONObject info) throws Exception {
        byte[] apk = get(Config.UPDATE_URL + "myday-widget.apk", 20 << 20);
        StringBuilder hex = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(apk)) hex.append(String.format("%02x", b));
        if (!hex.toString().equals(info.getString("sha256"))) throw new IOException("파일이 아직 준비되지 않았어요. 5분쯤 뒤에 다시 해 주세요.");
        File f = new File(c.getCacheDir(), "update.apk");
        try {
            try (FileOutputStream o = new FileOutputStream(f)) { o.write(apk); }
            PackageInfo p = c.getPackageManager().getPackageArchiveInfo(f.getPath(), 0);
            if (p == null || !c.getPackageName().equals(p.packageName) || p.versionCode <= Config.VERSION_CODE)
                throw new IOException("설치 파일이 올바르지 않아요.");
        } finally { f.delete(); }
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams sp = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        sp.setAppPackageName(c.getPackageName());
        int id = pi.createSession(sp);
        try (PackageInstaller.Session s = pi.openSession(id)) {
            try (OutputStream o = s.openWrite("apk", 0, apk.length)) { o.write(apk); s.fsync(o); }
            // 결과 정보를 시스템이 채워 넣어야 해서 변경 가능. 우리 앱의 비공개 수신기로 고정돼 있어요
            int mutable = android.os.Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0;
            s.commit(PendingIntent.getBroadcast(c, id, new Intent(c, InstallReceiver.class), mutable | PendingIntent.FLAG_UPDATE_CURRENT).getIntentSender());
        }
    }

    private static byte[] get(String url, int max) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        try {
            h.setConnectTimeout(8000); h.setReadTimeout(20000); h.setUseCaches(false);
            if (h.getResponseCode() != 200) throw new IOException("내려받지 못했어요 (" + h.getResponseCode() + ")");
            return Api.readAll(h.getInputStream(), max);
        } finally { h.disconnect(); }
    }

    private Updater() {}
}
