package io.github.hanjinsung97hue.mydaywidget;

import android.content.Context;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Firebase에서 로그인 확인과 데이터 읽기 (읽기만 하고 쓰지 않아요) */
final class Api {
    /** 로그인이 만료됐거나 취소돼서 다시 연결해야 하는 경우 */
    static final class AuthException extends Exception { AuthException(String m) { super(m); } }

    static final class Session { String idToken, refreshToken, uid, email; boolean owner; }

    static Session login(String refreshToken) throws IOException, JSONException, AuthException {
        String body = "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(refreshToken, "UTF-8");
        Res r = http("https://securetoken.googleapis.com/v1/token?key=" + Config.API_KEY, null, body);
        if (r.code == 400 || r.code == 401 || r.code == 403) throw new AuthException("HTTP " + r.code);
        if (r.code != 200) throw new IOException("HTTP " + r.code);
        JSONObject o = new JSONObject(r.body);
        Session s = new Session();
        s.idToken = o.getString("id_token");
        s.refreshToken = o.getString("refresh_token");
        // 이메일은 웹앱이 넘겨준 값이 아니라 구글이 발급한 토큰에서 읽어요
        String[] part = s.idToken.split("\\.");
        JSONObject claims = new JSONObject(new String(Base64.decode(part[1], Base64.URL_SAFE), StandardCharsets.UTF_8));
        s.uid = claims.getString("sub");
        s.email = claims.optString("email", "");
        s.owner = isOwner(s.email, claims.optBoolean("email_verified", false));
        return s;
    }

    static boolean isOwner(String email, boolean verified) {
        return verified && !Config.OWNER_EMAIL.isEmpty() && Config.OWNER_EMAIL.equalsIgnoreCase(email.trim());
    }

    /** 최신 데이터를 받아 저장해요. 성공하면 true */
    static boolean sync(Context c) {
        Store st = new Store(c);
        String token, uid;
        synchronized (Store.LOCK) { token = st.token(); uid = st.uid(); }
        if (!st.linked()) return false;
        if (token == null || uid == null) { st.setError("auth"); return false; }
        try {
            Session s = login(token);
            LocalDate d = LocalDate.now();
            String base = "https://firestore.googleapis.com/v1/projects/" + Config.PROJECT_ID
                + "/databases/(default)/documents/users/" + s.uid + "/data/";
            JSONObject out = new JSONObject();
            // 자산·고정지출·잠금번호는 받아오지 않아요
            out.put("tt", doc(base + "timetable?mask.fieldPaths=tasks&mask.fieldPaths=events&mask.fieldPaths=hideNba", s.idToken));
            out.put("plan", doc(base + "planner-" + d.toString().substring(0, 7) + "?mask.fieldPaths=days", s.idToken));
            synchronized (Store.LOCK) {
                if (!uid.equals(st.uid())) return false; // 받는 사이에 연결이 해제되거나 계정이 바뀜
                st.setToken(s.refreshToken);
                st.setOwner(s.owner);
                st.setData(out.toString(), System.currentTimeMillis());
            }
            return true;
        } catch (AuthException e) {
            fail(st, uid, "auth");
        } catch (IOException e) {
            fail(st, uid, "net");
        } catch (JSONException e) {
            fail(st, uid, "data");
        }
        return false;
    }

    private static void fail(Store st, String uid, String error) {
        synchronized (Store.LOCK) { if (uid.equals(st.uid())) st.setError(error); }
    }

    private static JSONObject doc(String url, String idToken) throws IOException, JSONException, AuthException {
        Res r = http(url, idToken, null);
        if (r.code == 404) return new JSONObject(); // 아직 쓴 적 없는 달
        if (r.code == 401 || r.code == 403) throw new AuthException("HTTP " + r.code);
        if (r.code != 200) throw new IOException("HTTP " + r.code);
        JSONObject f = new JSONObject(r.body).optJSONObject("fields");
        return f == null ? new JSONObject() : fields(f);
    }

    /** Firestore 응답({"stringValue": …})을 보통 JSON으로 바꿔요 */
    static JSONObject fields(JSONObject f) throws JSONException {
        JSONObject o = new JSONObject();
        for (Iterator<String> it = f.keys(); it.hasNext();) { String k = it.next(); o.put(k, value(f.getJSONObject(k))); }
        return o;
    }

    private static Object value(JSONObject v) throws JSONException {
        if (v.has("mapValue")) { JSONObject f = v.getJSONObject("mapValue").optJSONObject("fields"); return f == null ? new JSONObject() : fields(f); }
        if (v.has("arrayValue")) {
            JSONArray in = v.getJSONObject("arrayValue").optJSONArray("values"), out = new JSONArray();
            for (int i = 0; in != null && i < in.length(); i++) out.put(value(in.getJSONObject(i)));
            return out;
        }
        if (v.has("integerValue")) return Long.parseLong(v.getString("integerValue"));
        if (v.has("doubleValue")) return v.getDouble("doubleValue");
        if (v.has("booleanValue")) return v.getBoolean("booleanValue");
        if (v.has("stringValue")) return v.getString("stringValue");
        return JSONObject.NULL;
    }

    static final class Res { int code; String body; }

    private static Res http(String url, String bearer, String form) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        try {
            h.setConnectTimeout(8000); h.setReadTimeout(10000); h.setUseCaches(false);
            if (bearer != null) h.setRequestProperty("Authorization", "Bearer " + bearer);
            if (form != null) {
                h.setDoOutput(true);
                h.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
                try (OutputStream o = h.getOutputStream()) { o.write(form.getBytes(StandardCharsets.UTF_8)); }
            }
            Res r = new Res();
            r.code = h.getResponseCode();
            InputStream in = r.code < 400 ? h.getInputStream() : h.getErrorStream();
            r.body = in == null ? "" : new String(readAll(in, 8 << 20), StandardCharsets.UTF_8);
            return r;
        } finally { h.disconnect(); }
    }

    static byte[] readAll(InputStream in, int max) throws IOException {
        try (InputStream i = in) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            for (int n; (n = i.read(buf)) > 0;) { b.write(buf, 0, n); if (b.size() > max) throw new IOException("너무 큰 응답"); }
            return b.toByteArray();
        }
    }

    private Api() {}
}
