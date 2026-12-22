package io.github.hanjinsung97hue.mydaywidget;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;
import android.widget.Toast;

/**
 * 본앱(웹앱)을 주소창 없이 전체 화면으로 열어요 (Trusted Web Activity).
 * 구글 로그인은 앱 안의 웹 화면(WebView)에서 막혀 있어서 브라우저가 화면을 그려요.
 * 주소창이 안 보이려면 웹의 /.well-known/assetlinks.json에 이 앱의 서명이 적혀 있어야 해요.
 */
public final class MainActivity extends Activity {
    private static final String TABS = "android.support.customtabs.ICustomTabsService";
    private static final String CALLBACK = "android.support.customtabs.ICustomTabsCallback";
    private static final int NEW_SESSION = IBinder.FIRST_CALL_TRANSACTION + 2, NAVIGATION_EVENT = IBinder.FIRST_CALL_TRANSACTION + 1, TAB_HIDDEN = 6;
    private boolean opened, bound;

    /** 홈 화면 아이콘과 똑같은 인텐트. 이미 열려 있으면 새로 열지 않고 그 화면으로 돌아가요 */
    static Intent launcher(Context c) {
        return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClass(c, MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (b != null && b.getBoolean("opened")) { finish(); return; }
        final Context app = getApplicationContext();
        new Thread() { @Override public void run() { Updater.check(app, false); } }.start();
        final String browser = Browser.pick(this);
        if (browser != null) bound = bindService(new Intent(Browser.SERVICE).setPackage(browser), tabs, BIND_AUTO_CREATE);
        // 브라우저가 답하지 않아도 화면은 열리게 해요
        new Handler(getMainLooper()).postDelayed(new Runnable() { @Override public void run() { open(browser, null); } }, bound ? 4000 : 0);
    }

    // 이 화면은 본앱 아래에 남아 있다가, 뒤로 가기로 돌아오면 함께 닫혀요
    @Override protected void onRestart() { super.onRestart(); if (opened) { SyncJob.now(this); finish(); } }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putBoolean("opened", opened); }
    @Override protected void onDestroy() { if (bound) unbindService(tabs); super.onDestroy(); }

    private final ServiceConnection tabs = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName n, IBinder service) {
            final Context app = getApplicationContext();
            IBinder session = new Binder() {
                @Override protected boolean onTransact(int code, Parcel in, Parcel out, int flags) throws RemoteException {
                    if (code < FIRST_CALL_TRANSACTION || code > LAST_CALL_TRANSACTION) return super.onTransact(code, in, out, flags);
                    if (code == NAVIGATION_EVENT) {
                        in.enforceInterface(CALLBACK);
                        if (in.readInt() == TAB_HIDDEN) SyncJob.now(app); // 본앱을 잠깐 쓰고 나가면 위젯을 새로 고쳐요 (오래 쓰면 안드로이드가 이 앱을 재워서 못 받을 수 있어요)
                    }
                    if (out != null) { out.writeNoException(); out.writeInt(0); }
                    return true;
                }
            };
            Parcel in = Parcel.obtain(), out = Parcel.obtain();
            boolean ok = false;
            try {
                in.writeInterfaceToken(TABS);
                in.writeStrongBinder(session);
                ok = service.transact(NEW_SESSION, in, out, 0);
                out.readException();
                ok = ok && out.readInt() != 0;
            } catch (RemoteException | RuntimeException e) { ok = false; } finally { in.recycle(); out.recycle(); }
            open(n.getPackageName(), ok ? session : null);
        }
        @Override public void onServiceDisconnected(ComponentName n) {}
    };

    private void open(String browser, IBinder session) {
        if (opened || isFinishing() || isDestroyed()) return;
        opened = true;
        Store st = new Store(this);
        Uri.Builder u = Uri.parse(Config.APP_URL).buildUpon().appendQueryParameter("app", String.valueOf(Config.VERSION_CODE));
        if (st.hasUpdate()) u.appendQueryParameter("upd", st.newName());
        Intent i = new Intent(Intent.ACTION_VIEW, u.build());
        if (browser != null) i.setPackage(browser);
        Bundle x = new Bundle();
        x.putBinder("android.support.customtabs.extra.SESSION", session);
        i.putExtras(x);
        i.putExtra("android.support.customtabs.extra.LAUNCH_AS_TRUSTED_WEB_ACTIVITY", session != null);
        i.putExtra("android.support.customtabs.extra.TOOLBAR_COLOR", getColor(R.color.bg));
        i.putExtra("androidx.browser.customtabs.extra.NAVIGATION_BAR_COLOR", getColor(R.color.bg));
        try { startActivity(i); }
        catch (ActivityNotFoundException e) { Toast.makeText(this, "크롬 브라우저를 설치해 주세요", Toast.LENGTH_LONG).show(); finish(); }
    }
}
