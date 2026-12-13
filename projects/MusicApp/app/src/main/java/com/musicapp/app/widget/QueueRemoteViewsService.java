package com.musicapp.app.widget;

import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

import com.musicapp.app.R;
import com.musicapp.app.models.Song;

import java.util.ArrayList;
import java.util.List;

public class QueueRemoteViewsService extends RemoteViewsService {
    private String packageName;

    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        packageName = getPackageName();
        return new QueueRemoteViewsFactory(packageName);
    }

    private static class QueueRemoteViewsFactory implements RemoteViewsFactory {
        private final String packageName;
        private List<Song> items = new ArrayList<>();

        QueueRemoteViewsFactory(String packageName) {
            this.packageName = packageName;
        }

        @Override
        public void onCreate() { }

        @Override
        public void onDataSetChanged() {
            items = new ArrayList<>(WidgetState.getNextSongs());
        }

        @Override
        public void onDestroy() { items = new ArrayList<>(); }

        @Override
        public int getCount() { return items.size(); }

        @Override
        public RemoteViews getViewAt(int position) {
            RemoteViews rv = new RemoteViews(packageName, R.layout.widget_queue_item);
            if (position >= 0 && position < items.size()) {
                Song s = items.get(position);
                rv.setTextViewText(R.id.widget_item_title, s.getTitle());
                rv.setTextViewText(R.id.widget_item_artist, s.getArtist());
            }
            return rv;
        }

        @Override
        public RemoteViews getLoadingView() { return null; }

        @Override
        public int getViewTypeCount() { return 1; }

        @Override
        public long getItemId(int position) {
            return (position >= 0 && position < items.size()) ? items.get(position).getId() : position;
        }

        @Override
        public boolean hasStableIds() { return true; }
    }
}
