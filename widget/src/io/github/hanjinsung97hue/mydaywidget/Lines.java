package io.github.hanjinsung97hue.mydaywidget;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** 저장된 데이터에서 위젯에 보일 줄을 만들어요. 숨기기 규칙은 index.html의 visEvents()/visTasks()와 같아요. */
final class Lines {
    static final class Line {
        boolean section, done;
        String time = "", title = "";
        int color, sort;
    }

    static List<Line> build(String data, LocalDate day, boolean owner, boolean masked) {
        List<Line> out = new ArrayList<>();
        try {
            JSONObject root = new JSONObject(data);
            JSONObject tt = root.optJSONObject("tt"), plan = root.optJSONObject("plan");
            boolean hide = owner && tt != null && tt.optBoolean("hideNba"); // 숨기기는 주인 계정에서만
            List<Line> sch = schedule(tt == null ? new JSONObject() : tt, day, owner, hide);
            out.add(section("오늘 일정" + (sch.isEmpty() ? " · 없음" : " " + sch.size())));
            out.addAll(sch);

            JSONObject days = plan == null ? null : plan.optJSONObject("days");
            JSONObject today = days == null ? null : days.optJSONObject(day.toString());
            List<Line> rows = planner(today, hide);
            int done = 0;
            for (Line l : rows) if (l.done) done++;
            out.add(section("플래너" + (rows.isEmpty() ? " · 없음" : " " + done + "/" + rows.size())));
            out.addAll(rows);

            LocalDate next = day.plusDays(1);
            List<Line> tom = schedule(tt == null ? new JSONObject() : tt, next, owner, hide);
            out.add(section("내일 일정 · " + next.getDayOfMonth() + "일(" + "월화수목금토일".charAt(next.getDayOfWeek().getValue() - 1) + ")" + (tom.isEmpty() ? " · 없음" : " " + tom.size())));
            out.addAll(tom);
        } catch (JSONException e) {
            return new ArrayList<>();
        }
        if (masked) for (Line l : out) if (!l.section) l.title = "••••••";
        return out;
    }

    private static List<Line> schedule(JSONObject tt, LocalDate day, boolean owner, boolean hide) {
        List<Line> out = new ArrayList<>();
        int wd = day.getDayOfWeek().getValue() - 1; // 월=0
        String key = day.toString(), week = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString();
        JSONArray a = tt.optJSONArray("tasks");
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject t = a.optJSONObject(i);
            if (t == null || t.optInt("day", -1) != wd || (hide ? truthy(t, "hidden") : truthy(t, "rev"))) continue;
            Line l = item(t);
            l.done = week.equals(str(t, "doneWeek"));
            out.add(l);
        }
        a = tt.optJSONArray("events");
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject e = a.optJSONObject(i);
            if (e == null || !key.equals(str(e, "date"))) continue;
            if ((hide || !owner) && str(e, "id").startsWith("mavs")) continue; // NBA 경기는 주인만
            if (hide ? truthy(e, "hidden") : truthy(e, "rev")) continue;
            out.add(item(e));
        }
        Collections.sort(out, new Comparator<Line>() {
            @Override public int compare(Line x, Line y) { return Integer.compare(x.sort, y.sort); }
        });
        return out;
    }

    private static List<Line> planner(JSONObject day, boolean hide) {
        List<Line> out = new ArrayList<>();
        JSONArray rows = day == null ? null : day.optJSONArray("rows");
        for (int i = 0; rows != null && i < rows.length(); i++) {
            JSONObject r = rows.optJSONObject(i);
            if (r == null || str(r, "t").trim().isEmpty() || (hide && truthy(r, "h"))) continue;
            Line l = new Line();
            l.title = str(r, "t").trim();
            String cat = str(r, "c").trim();
            if (!cat.isEmpty()) l.title = "[" + cat + "] " + l.title;
            l.done = truthy(r, "done");
            l.time = l.done ? "✓" : "☐";
            out.add(l);
        }
        return out;
    }

    private static Line item(JSONObject o) {
        Line l = new Line();
        l.title = str(o, "title");
        boolean all = o.isNull("start");
        l.sort = all ? -1 : o.optInt("start");
        l.time = all ? "하루 종일" : hm(l.sort) + (o.isNull("end") ? "" : "–" + hm(o.optInt("end")));
        try { l.color = android.graphics.Color.parseColor(str(o, "color")); } catch (IllegalArgumentException e) { l.color = 0xFF5B6470; }
        return l;
    }

    private static Line section(String t) { Line l = new Line(); l.section = true; l.title = t; return l; }
    private static String hm(int m) { return String.format(Locale.ROOT, "%02d:%02d", m / 60, m % 60); }
    private static String str(JSONObject o, String k) { return o.isNull(k) ? "" : o.optString(k, ""); }
    private static boolean truthy(JSONObject o, String k) { return o.optBoolean(k, false); }
    private Lines() {}
}
