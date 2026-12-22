package io.github.hanjinsung97hue.mydaywidget;

import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** 위젯 목록의 각 줄 */
public final class ListService extends RemoteViewsService {
    @Override public RemoteViewsFactory onGetViewFactory(Intent i) { return new Factory(getApplicationContext()); }

    static final class Factory implements RemoteViewsFactory {
        private final Context c;
        private List<Lines.Line> lines = new ArrayList<>();
        Factory(Context c) { this.c = c; }

        @Override public void onDataSetChanged() {
            Store st = new Store(c);
            String d = st.linked() && !"auth".equals(st.error()) ? st.data() : null;
            lines = d == null ? new ArrayList<Lines.Line>() : Lines.build(d, LocalDate.now(), st.owner(), st.masked());
        }

        @Override public int getCount() { return lines.size(); }

        @Override public RemoteViews getViewAt(int i) {
            if (i < 0 || i >= lines.size()) return null;
            Lines.Line l = lines.get(i);
            RemoteViews v = new RemoteViews(c.getPackageName(), l.section ? R.layout.section : R.layout.row);
            Intent fill = new Intent();
            if (l.section) {
                v.setTextViewText(R.id.section, l.title);
                v.setOnClickFillInIntent(R.id.section, fill);
                return v;
            }
            v.setViewVisibility(R.id.bar, l.color == 0 ? View.GONE : View.VISIBLE);
            if (l.color != 0) v.setInt(R.id.bar, "setColorFilter", l.color);
            v.setTextViewText(R.id.time, l.time);
            v.setTextViewText(R.id.title, l.title);
            v.setTextColor(R.id.title, c.getColor(l.done ? R.color.muted : R.color.ink));
            v.setInt(R.id.title, "setPaintFlags", l.done ? android.graphics.Paint.STRIKE_THRU_TEXT_FLAG | 1 : 1);
            v.setOnClickFillInIntent(R.id.row, fill);
            return v;
        }

        @Override public RemoteViews getLoadingView() { return null; }
        @Override public int getViewTypeCount() { return 2; }
        @Override public long getItemId(int i) { return i; }
        @Override public boolean hasStableIds() { return false; }
        @Override public void onCreate() {}
        @Override public void onDestroy() {}
    }
}
