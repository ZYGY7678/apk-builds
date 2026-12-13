package com.keyplayer.app.service;

import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

import com.keyplayer.app.R;

/**
 * שלב 16: רשימת התור בווידג'ט התור. קוראת את הצילום ש-WidgetUpdater מעדכן בתהליכון הראשי
 * (לא נוגעת במנוע ישירות, כי ה-Factory רץ על תהליכון Binder).
 * הלחיצה על שורה שולחת ל-WidgetActionReceiver את מקום השיר בתור (extra "index").
 */
public class WidgetQueueService extends RemoteViewsService {
    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new Factory(getApplicationContext());
    }

    private static final class Factory implements RemoteViewsFactory {
        private final Context ctx;
        private WidgetUpdater.Snap data = new WidgetUpdater.Snap();

        Factory(Context ctx) { this.ctx = ctx; }

        @Override public void onCreate() {}

        @Override public void onDataSetChanged() { data = WidgetUpdater.snap; }

        @Override public void onDestroy() {}

        @Override public int getCount() { return data.text.length; }

        @Override public RemoteViews getViewAt(int pos) {
            WidgetUpdater.Snap sn = data;
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_queue_item);
            if (pos < 0 || pos >= sn.text.length) return rv;
            int abs = sn.start + pos;
            boolean cur = abs == sn.cur;
            rv.setTextViewText(R.id.qi_num, String.valueOf(abs + 1));
            rv.setTextViewText(R.id.qi_text, sn.text[pos]);
            rv.setTextColor(R.id.qi_num, cur ? sn.accent : sn.dimColor);
            rv.setTextColor(R.id.qi_text, cur ? sn.accent : sn.textColor);
            rv.setInt(R.id.qi_row, "setBackgroundColor", cur ? sn.hi : 0);
            Intent fill = new Intent();
            fill.putExtra("index", abs);
            rv.setOnClickFillInIntent(R.id.qi_row, fill);
            return rv;
        }

        @Override public RemoteViews getLoadingView() { return null; }

        @Override public int getViewTypeCount() { return 1; }

        @Override public long getItemId(int pos) { return data.start + pos; }

        @Override public boolean hasStableIds() { return false; }
    }
}