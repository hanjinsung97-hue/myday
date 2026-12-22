package io.github.hanjinsung97hue.mydaywidget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.Locale;

public final class Widget extends AppWidgetProvider {
    private static final String REFRESH = "refresh", MIDNIGHT = "midnight";
    private static final String[] DAYS = {"월", "화", "수", "목", "금", "토", "일"};

    @Override public void onReceive(final Context c, Intent i) {
        if (REFRESH.equals(i.getAction())) {
            final BroadcastReceiver.PendingResult r = goAsync();
            new Thread() { @Override public void run() {
                try { drawAll(c, "새로고침 중…"); Api.sync(c); Updater.check(c, false); drawAll(c, null); } finally { r.finish(); }
            } }.start();
        } else if (MIDNIGHT.equals(i.getAction())) drawAll(c, null);
        else super.onReceive(c, i);
    }

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { SyncJob.schedule(c); drawAll(c, null); }

    static void drawAll(Context c, String status) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, Widget.class));
        if (ids.length == 0) return;
        Store st = new Store(c);
        for (int id : ids) m.updateAppWidget(id, views(c, st, id, status));
        m.notifyAppWidgetViewDataChanged(ids, R.id.list);
        // 자정이 지나면 날짜를 바꿔요
        long next = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 5000;
        c.getSystemService(AlarmManager.class).set(AlarmManager.RTC, next, broadcast(c, MIDNIGHT));
    }

    private static PendingIntent broadcast(Context c, String action) {
        return PendingIntent.getBroadcast(c, 0, new Intent(c, Widget.class).setAction(action), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static RemoteViews views(Context c, Store st, int id, String status) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        LocalDate d = LocalDate.now();
        v.setTextViewText(R.id.date, d.getMonthValue() + "월 " + d.getDayOfMonth() + "일 (" + DAYS[d.getDayOfWeek().getValue() - 1] + ")");
        String error = st.error();
        boolean needLink = !st.linked() || "auth".equals(error);
        if (status == null) {
            if (needLink) status = "";
            else if (st.hasUpdate()) status = "새 버전 있음";
            else if ("net".equals(error)) status = "인터넷 연결 안 됨";
            else if (!error.isEmpty()) status = "불러오기 실패";
            else if (st.syncedAt() == 0) status = "불러오는 중…";
            else status = new SimpleDateFormat("HH:mm", Locale.KOREA).format(new Date(st.syncedAt())) + " 기준";
        }
        v.setTextViewText(R.id.status, status);
        v.setTextViewText(R.id.empty, !st.linked() ? "여기를 눌러 구글 계정을 연결해 주세요"
            : needLink ? "로그인이 만료됐어요\n여기를 눌러 다시 연결해 주세요" : "아직 불러온 일정이 없어요");
        // 로그인이 끊기면 일정도 보이지 않게 해요
        v.setViewVisibility(R.id.list, needLink ? View.GONE : View.VISIBLE);
        if (needLink) v.setViewVisibility(R.id.empty, View.VISIBLE);
        else {
            Intent s = new Intent(c, ListService.class);
            s.setData(Uri.parse("mydaywidget://list/" + id));
            v.setRemoteAdapter(R.id.list, s);
            v.setEmptyView(R.id.list, R.id.empty);
        }
        PendingIntent main = PendingIntent.getActivity(c, 1, new Intent(c, SettingsActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Intent open = MainActivity.launcher(c);
        // 위젯 어디를 눌러도 본앱이 열려요. 연결이 필요하거나 새 버전이 있을 때만 설정 화면으로 가요
        PendingIntent tap = needLink ? main : PendingIntent.getActivity(c, 2, open, PendingIntent.FLAG_IMMUTABLE);
        v.setOnClickPendingIntent(android.R.id.background, tap);
        v.setOnClickPendingIntent(R.id.empty, tap);
        v.setOnClickPendingIntent(R.id.status, st.hasUpdate() ? main : tap);
        v.setOnClickPendingIntent(R.id.refresh, needLink ? main : broadcast(c, REFRESH));
        // 목록 줄 누르기: 안드로이드 규칙상 변경 가능해야 하지만, 우리 앱 화면으로 고정돼 있어서 안전해요
        int mutable = android.os.Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0;
        v.setPendingIntentTemplate(R.id.list, PendingIntent.getActivity(c, 3, open, mutable));
        return v;
    }
}
