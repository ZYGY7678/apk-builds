package com.example.musicorganizer;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.os.Environment;
import android.provider.MediaStore;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class MusicScanner {
    private Context context;
    private static final String[] AUDIO_PROJECTION = {
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.ALBUM
    };

    public MusicScanner(Context context) {
        this.context = context;
    }

    public List<MusicFile> scanAllMusic() {
        List<MusicFile> musicFiles = new ArrayList<>();
        ContentResolver contentResolver = context.getContentResolver();

        // סריקה מ-MediaStore
        Cursor cursor = contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                AUDIO_PROJECTION,
                MediaStore.Audio.Media.IS_MUSIC + " != 0",
                null,
                null
        );

        if (cursor != null && cursor.moveToFirst()) {
            do {
                int titleIndex = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE);
                int artistIndex = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST);
                int dataIndex = cursor.getColumnIndex(MediaStore.Audio.Media.DATA);
                int albumIndex = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM);

                String title = cursor.getString(titleIndex);
                String artist = cursor.getString(artistIndex);
                String filePath = cursor.getString(dataIndex);
                String album = cursor.getString(albumIndex);

                // ניקוי שם האומן
                if (artist == null || artist.isEmpty() || artist.equals("<unknown>")) {
                    artist = "בלי אומן";
                }

                MusicFile musicFile = new MusicFile(title, artist, filePath, album);
                musicFiles.add(musicFile);

            } while (cursor.moveToNext());
            cursor.close();
        }

        return musicFiles;
    }

    // סריקה ידנית אם צריך (כדי להכיל קבצים שלא ב-MediaStore)
    public List<MusicFile> scanManuallyWithMediaStore(List<MusicFile> mediaStoreFiles) {
        List<MusicFile> allFiles = new ArrayList<>(mediaStoreFiles);
        File externalStorage = Environment.getExternalStorageDirectory();
        File[] storages = new File[]{externalStorage};

        // בדיקה לכרטיס זיכרון
        File sdCard = getSDCardPath();
        if (sdCard != null && sdCard.exists()) {
            storages = new File[]{externalStorage, sdCard};
        }

        for (File storage : storages) {
            scanDirectory(storage, allFiles);
        }

        return allFiles;
    }

    private void scanDirectory(File directory, List<MusicFile> files) {
        if (!directory.isDirectory()) return;

        File[] listFiles = directory.listFiles();
        if (listFiles == null) return;

        for (File file : listFiles) {
            if (file.isDirectory()) {
                scanDirectory(file, files);
            } else if (isAudioFile(file)) {
                // בדיקה שלא קיים כבר
                boolean exists = false;
                for (MusicFile mf : files) {
                    if (mf.getFilePath().equals(file.getAbsolutePath())) {
                        exists = true;
                        break;
                    }
                }
                if (!exists) {
                    String title = file.getName();
                    String artist = extractArtistFromPath(file.getParent());
                    files.add(new MusicFile(title, artist, file.getAbsolutePath(), ""));
                }
            }
        }
    }

    private boolean isAudioFile(File file) {
        String name = file.getName().toLowerCase();
        return name.endsWith(".mp3") || name.endsWith(".flac") || name.endsWith(".wav") ||
                name.endsWith(".ogg") || name.endsWith(".m4a") || name.endsWith(".aac") ||
                name.endsWith(".wma") || name.endsWith(".opus");
    }

    private String extractArtistFromPath(String path) {
        if (path == null) return "בלי אומן";
        File parent = new File(path);
        String parentName = parent.getName();
        if (parentName != null && !parentName.isEmpty()) {
            return parentName;
        }
        return "בלי אומן";
    }

    private File getSDCardPath() {
        String externalStoragePath = System.getenv("EXTERNAL_STORAGE");
        if (externalStoragePath != null) {
            return new File(externalStoragePath);
        }
        return null;
    }
}
