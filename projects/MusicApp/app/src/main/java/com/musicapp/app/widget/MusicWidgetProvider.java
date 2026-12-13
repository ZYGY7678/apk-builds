package com.musicapp.app.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.widget.RemoteViews;

import com.musicapp.app.MainActivity;
import com.musicapp.app.R;
import com.musicapp.app.models.Song;
import com.musicapp.app.service.MusicService;

/**
 * ווידג'ט המציג את השיר הנוכחי (עם תמונת אלבום גדולה) ואת רשימת
 * השירים הבאים בתור. מתעדכן בכל שינוי מצב נגינה שמגיע מ-MusicService
 * דרך WidgetState, ולא לפי טיימר.
 */
public class MusicWidgetProvider extends AppWidgetProvider {

    public static void updateAllWidgets(Context context) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        ComponentName comp = new ComponentName(context, MusicWidgetProvider.class);
        int[] ids = mgr.getAppWidgetIds(comp);
        if (ids == null || ids.length == 0) return;
        for (int id : ids) {
            updateWidget(context, mgr, id);
        }
        mgr.notifyAppWidgetViewDataChanged(ids, R.id.widget_queue_list);
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int id : appWidgetIds) updateWidget(context, appWidgetManager, id);
    }

    private static void updateWidget(Context context, AppWidgetManager mgr, int widgetId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_music);

        Song current = WidgetState.getCurrentSong();
        boolean playing = WidgetState.isPlaying();

        if (current != null) {
            views.setTextViewText(R.id.widget_song_title, current.getTitle());
            views.setTextViewText(R.id.widget_song_artist, current.getArtist());
        } else {
            views.setTextViewText(R.id.widget_song_title, "לא מתנגן שיר");
            views.setTextViewText(R.id.widget_song_artist, "");
        }

        views.setImageViewResource(R.id.widget_btn_play_pause,
                playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play);

        Bitmap art = current != null ? loadAlbumArtSafely(current.getPath(), 512) : null;
        if (art != null) {
            views.setImageViewBitmap(R.id.widget_album_art, art);
        } else {
            views.setImageViewResource(R.id.widget_album_art, R.drawable.default_album_art);
        }

        // כפתורי שליטה - פועלים דרך MusicService
        views.setOnClickPendingIntent(R.id.widget_btn_prev,
                actionPendingIntent(context, MusicService.ACTION_PREV, widgetId));
        views.setOnClickPendingIntent(R.id.widget_btn_play_pause,
                actionPendingIntent(context, MusicService.ACTION_PLAY_PAUSE, widgetId));
        views.setOnClickPendingIntent(R.id.widget_btn_next,
                actionPendingIntent(context, MusicService.ACTION_NEXT, widgetId));

        // פתיחת האפליקציה בלחיצה על תמונת האלבום/כותרת
        Intent openApp = new Intent(context, MainActivity.class);
        PendingIntent openAppPi = PendingIntent.getActivity(context, 0, openApp,
                PendingIntent.FLAG_UPDATE_CURRENT | pendingIntentImmutableFlag());
        views.setOnClickPendingIntent(R.id.widget_album_art, openAppPi);
        views.setOnClickPendingIntent(R.id.widget_song_title, openAppPi);

        // רשימת השירים הבאים - collection widget עם RemoteViewsService
        Intent listIntent = new Intent(context, QueueRemoteViewsService.class);
        listIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        listIntent.setData(Uri.parse(listIntent.toUri(Intent.URI_INTENT_SCHEME)));
        views.setRemoteAdapter(R.id.widget_queue_list, listIntent);

        Intent itemClickIntent = new Intent(context, MainActivity.class);
        PendingIntent itemClickPi = PendingIntent.getActivity(context, 1, itemClickIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | pendingIntentImmutableFlag());
        views.setPendingIntentTemplate(R.id.widget_queue_list, itemClickPi);

        mgr.updateAppWidget(widgetId, views);
    }

    private static int pendingIntentImmutableFlag() {
        return android.os.Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;
    }

    private static PendingIntent actionPendingIntent(Context context, String action, int requestCode) {
        Intent intent = new Intent(context, MusicService.class);
        intent.setAction(action);
        return PendingIntent.getService(context, requestCode + action.hashCode(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT | pendingIntentImmutableFlag());
    }

    /** מחלץ תמונת אלבום עם הקטנה בטוחה, כדי לא לגרום ל-OutOfMemoryError בווידג'ט */
    static Bitmap loadAlbumArtSafely(String path, int targetSize) {
        MediaMetadataRetriever retriever = null;
        try {
            retriever = new MediaMetadataRetriever();
            retriever.setDataSource(path);
            byte[] art = retriever.getEmbeddedPicture();
            if (art == null || art.length == 0) return null;

            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(art, 0, art.length, bounds);

            int sample = 1;
            while ((bounds.outWidth / sample) > targetSize || (bounds.outHeight / sample) > targetSize) {
                sample *= 2;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            return BitmapFactory.decodeByteArray(art, 0, art.length, opts);
        } catch (Throwable t) {
            return null;
        } finally {
            if (retriever != null) {
                try { retriever.release(); } catch (Throwable ignored) { }
            }
        }
    }
}
