package com.simplelauncher.app;

import android.content.Context;
import android.database.Cursor;
import android.provider.MediaStore;

import java.util.ArrayList;
import java.util.List;

/**
 * Scans only the device's local MediaStore for audio files.
 * No network access is used or required anywhere in this class.
 */
public class MusicScanner {

    public static class Track {
        public String title;
        public String path;
    }

    public static List<Track> scanLocalTracks(Context context) {
        List<Track> tracks = new ArrayList<>();
        String[] projection = {
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.DATA
        };
        String selection = MediaStore.Audio.Media.IS_MUSIC + " != 0";

        Cursor cursor = context.getContentResolver().query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                MediaStore.Audio.Media.TITLE + " ASC"
        );

        if (cursor != null) {
            int titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE);
            int dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA);
            while (cursor.moveToNext()) {
                Track t = new Track();
                t.title = cursor.getString(titleCol);
                t.path = cursor.getString(dataCol);
                tracks.add(t);
            }
            cursor.close();
        }
        return tracks;
    }
}
