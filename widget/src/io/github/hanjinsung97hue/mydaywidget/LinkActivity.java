package io.github.hanjinsung97hue.mydaywidget;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

/** 웹앱에서 넘겨받은 로그인을 구글 서버에 확인하고, 사용자가 동의하면 연결해요 */
public final class LinkActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Uri u = getIntent().getData();
        setIntent(new Intent()); // 로그인 정보를 화면에 들고 있지 않아요
        final String token = u == null ? null : u.getQueryParameter("rt");
        final String url = safeUrl(u == null ? null : u.getQueryParameter("u"));
        if (token == null || token.isEmpty() || token.length() > 4096) { finish(); return; }
        final ProgressDialog wait = ProgressDialog.show(this, null, "계정을 확인하고 있어요…", true, false);
        new Thread() { @Override public void run() {
            Api.Session s = null; String err = null;
            try { s = Api.login(token); }
            catch (Api.AuthException e) { err = "로그인 정보가 맞지 않아요. 나의 일상에서 다시 연결을 눌러 주세요."; }
            catch (Exception e) { err = "인터넷 연결을 확인하고 다시 해 주세요."; }
            final Api.Session session = s; final String error = err;
            runOnUiThread(new Runnable() { @Override public void run() {
                if (isFinishing() || isDestroyed()) return;
                wait.dismiss();
                if (session == null) message(error); else confirm(session, url);
            } });
        } }.start();
    }

    /** 위젯이 열 주소는 "나의 일상" 주소만 받아요 */
    static String safeUrl(String s) {
        if (s != null) for (String ok : Config.APP_URLS) if (ok.equals(s)) return s;
        return Config.APP_URL;
    }

    private void confirm(final Api.Session s, final String url) {
        final Store st = new Store(this);
        String old = st.linked() ? st.email() : null;
        String msg = s.email + "\n\n이 계정의 오늘 일정과 플래너를 홈 화면 위젯에 보여줄까요?"
            + (old != null && !old.equals(s.email) ? "\n\n지금 연결된 " + old + " 계정은 해제돼요." : "")
            + "\n\n본인이 직접 누른 게 아니라면 취소하세요.";
        new AlertDialog.Builder(this).setTitle("위젯 연결").setMessage(msg)
            .setNegativeButton("취소", null)
            .setPositiveButton("연결", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int w) {
                st.link(s.refreshToken, s.uid, s.email, s.owner, url);
                startActivity(new Intent(LinkActivity.this, MainActivity.class).putExtra("sync", true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
            } })
            .setOnDismissListener(close).show();
    }

    private void message(String m) {
        new AlertDialog.Builder(this).setTitle("위젯 연결").setMessage(m).setPositiveButton("확인", null).setOnDismissListener(close).show();
    }

    private final DialogInterface.OnDismissListener close = new DialogInterface.OnDismissListener() {
        @Override public void onDismiss(DialogInterface d) { finish(); }
    };
}
