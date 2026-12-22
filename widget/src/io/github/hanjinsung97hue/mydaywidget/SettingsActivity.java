package io.github.hanjinsung97hue.mydaywidget;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import org.json.JSONObject;

/** 위젯 연결 상태, 새로고침, 업데이트를 다루는 설정 화면 */
public final class SettingsActivity extends Activity {
    private Store st;
    private LinearLayout box;
    private boolean busy;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        st = new Store(this);
        ScrollView sv = new ScrollView(this);
        sv.setFitsSystemWindows(true); sv.setFillViewport(true);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(24), dp(20), dp(24));
        sv.addView(box);
        setContentView(sv);
        if (b == null) onNewIntent(getIntent());
        run(new Runnable() { @Override public void run() { Updater.check(SettingsActivity.this, false); } }, false);
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (i.getBooleanExtra("sync", false)) { i.removeExtra("sync"); refresh(); }
    }

    @Override protected void onResume() { super.onResume(); draw(); }

    private void draw() {
        box.removeAllViews();
        text("위젯·앱 설정", 22, R.color.ink, true, 0);
        if (!st.linked()) {
            text("오늘 일정과 플래너를 홈 화면에 보여줘요.", 15, R.color.muted, false, 4);
            text("연결 방법", 13, R.color.accent, true, 24);
            text("1. 나의 일상에서 ⚙️ 설정을 열어요\n2. '앱·위젯'의 [위젯 연결]을 눌러요\n3. 내 계정이 맞는지 보고 [연결]을 눌러요", 15, R.color.ink, false, 4);
            button("나의 일상 열기", true, new View.OnClickListener() { @Override public void onClick(View v) { openApp(); } });
        } else {
            boolean expired = "auth".equals(st.error());
            String email = st.email();
            text("연결된 계정", 13, R.color.accent, true, 24);
            text((email == null ? "알 수 없음" : email) + (st.owner() ? " (주인)" : ""), 16, R.color.ink, false, 4);
            String s = busy ? "불러오는 중…" : expired ? "로그인이 만료됐어요. 나의 일상 설정에서 [위젯 연결]을 다시 눌러 주세요."
                : "net".equals(st.error()) ? "인터넷에 연결하지 못했어요. 연결되면 자동으로 다시 받아와요."
                : !st.error().isEmpty() ? "일정을 불러오지 못했어요."
                : st.syncedAt() == 0 ? "아직 불러오지 않았어요." : "마지막 새로고침 " + new SimpleDateFormat("M월 d일 HH:mm", Locale.KOREA).format(new Date(st.syncedAt()));
            text(s, 14, R.color.muted, false, 4);
            if (expired) button("나의 일상 열기", true, new View.OnClickListener() { @Override public void onClick(View v) { openApp(); } });
            else {
                final AppWidgetManager m = getSystemService(AppWidgetManager.class);
                final ComponentName w = new ComponentName(this, Widget.class);
                if (m.getAppWidgetIds(w).length == 0) {
                    if (m.isRequestPinAppWidgetSupported()) button("홈 화면에 위젯 추가", true, new View.OnClickListener() { @Override public void onClick(View v) { m.requestPinAppWidget(w, null, null); } });
                    else text("홈 화면을 길게 눌러 위젯 목록에서 '나의 일상'을 추가해 주세요.", 15, R.color.ink, false, 12);
                }
                button("지금 새로고침", false, new View.OnClickListener() { @Override public void onClick(View v) { refresh(); } });
            }
            Switch sw = new Switch(this);
            sw.setText("위젯에서 내용 가리기\n일정 이름 대신 ••• 로 보여요");
            sw.setTextSize(15); sw.setTextColor(getColor(R.color.ink)); sw.setChecked(st.masked());
            sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() { @Override public void onCheckedChanged(CompoundButton v, boolean on) { st.setMasked(on); Widget.drawAll(SettingsActivity.this, null); } });
            add(sw, 20);
            button("연결 해제", false, new View.OnClickListener() { @Override public void onClick(View v) { unlink(); } });
        }
        text("버전 " + Config.VERSION_NAME, 13, R.color.accent, true, 28);
        if (st.hasUpdate()) {
            text("새 버전 " + st.newName() + "이 나왔어요.", 15, R.color.ink, false, 4);
            button("업데이트 설치", true, new View.OnClickListener() { @Override public void onClick(View v) { update(); } });
        } else button("업데이트 확인", false, new View.OnClickListener() { @Override public void onClick(View v) { checkUpdate(); } });
    }

    private void openApp() { startActivity(MainActivity.launcher(this)); }

    private void refresh() {
        busy = true; draw();
        run(new Runnable() { @Override public void run() { SyncJob.schedule(SettingsActivity.this); Api.sync(SettingsActivity.this); Widget.drawAll(SettingsActivity.this, null); } }, true);
    }

    private void unlink() {
        new AlertDialog.Builder(this).setMessage("위젯에서 계정 연결을 해제할까요? 이 휴대폰의 위젯에 저장된 일정도 지워요. 나의 일상의 일정은 그대로예요.")
            .setNegativeButton("취소", null)
            .setPositiveButton("해제", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int i) {
                st.unlink(); SyncJob.cancel(SettingsActivity.this); Widget.drawAll(SettingsActivity.this, null); draw();
            } }).show();
    }

    private void checkUpdate() {
        new Thread() { @Override public void run() {
            final JSONObject o = Updater.check(SettingsActivity.this, true);
            ui(new Runnable() { @Override public void run() { toast(o == null ? "확인하지 못했어요. 인터넷 연결을 확인해 주세요." : st.hasUpdate() ? "새 버전이 있어요" : "최신 버전이에요"); draw(); } });
        } }.start();
    }

    private void update() {
        if (!getPackageManager().canRequestPackageInstalls()) {
            toast("'이 출처 허용'을 켜고 돌아와서 다시 눌러 주세요");
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
            return;
        }
        toast("새 버전을 내려받고 있어요…");
        new Thread() { @Override public void run() {
            try {
                JSONObject o = Updater.check(SettingsActivity.this, true);
                if (o == null) throw new Exception("인터넷 연결을 확인해 주세요.");
                Updater.install(SettingsActivity.this, o);
            } catch (final Exception e) {
                ui(new Runnable() { @Override public void run() { toast(e.getMessage()); } });
            }
        } }.start();
    }

    private void run(final Runnable work, final boolean endsBusy) {
        new Thread() { @Override public void run() {
            work.run();
            ui(new Runnable() { @Override public void run() { if (endsBusy) busy = false; draw(); } });
        } }.start();
    }

    private void ui(final Runnable r) { runOnUiThread(new Runnable() { @Override public void run() { if (!isDestroyed()) r.run(); } }); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private void add(View v, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top); box.addView(v, p);
    }

    private void text(String s, int size, int color, boolean bold, int top) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(getColor(color)); t.setLineSpacing(0, 1.25f);
        if (bold) t.setTypeface(null, android.graphics.Typeface.BOLD);
        add(t, top);
    }

    private void button(String s, boolean primary, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s); b.setTextSize(16); b.setAllCaps(false); b.setMinHeight(dp(52)); b.setStateListAnimator(null);
        b.setTextColor(getColor(primary ? R.color.on_accent : R.color.ink));
        b.setBackgroundResource(primary ? R.drawable.button_primary : R.drawable.button);
        b.setOnClickListener(l);
        add(b, 12);
    }
}
