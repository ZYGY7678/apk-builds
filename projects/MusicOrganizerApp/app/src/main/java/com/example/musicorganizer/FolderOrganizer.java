package com.example.musicorganizer;

import android.os.Environment;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class FolderOrganizer {

    private File organizationRoot;

    public FolderOrganizer() {
        organizationRoot = new File(Environment.getExternalStorageDirectory(), "כל השירים");
    }

    public boolean organizeMusic(List<MusicFile> musicFiles, boolean isCopy) {
        try {
            if (!organizationRoot.exists()) {
                organizationRoot.mkdirs();
            }

            Map<String, List<MusicFile>> artistMap = new HashMap<>();
            for (MusicFile file : musicFiles) {
                String artist = file.getArtist();
                if (artist == null || artist.isEmpty()) {
                    artist = "בלי אומן";
                }
                if (!artistMap.containsKey(artist)) {
                    artistMap.put(artist, new ArrayList<MusicFile>());
                }
                artistMap.get(artist).add(file);
            }

            Map<String, List<MusicFile>> singleSongs = new HashMap<>();
            Map<String, List<MusicFile>> multipleSongs = new HashMap<>();

            for (String artist : artistMap.keySet()) {
                List<MusicFile> songs = artistMap.get(artist);
                if (songs.size() == 1) {
                    singleSongs.put(artist, songs);
                } else {
                    multipleSongs.put(artist, songs);
                }
            }

            for (String artist : multipleSongs.keySet()) {
                File artistFolder = new File(organizationRoot, artist);
                if (!artistFolder.exists()) {
                    artistFolder.mkdirs();
                }
                List<MusicFile> songs = multipleSongs.get(artist);
                for (MusicFile song : songs) {
                    try {
                        String fileName = new File(song.getFilePath()).getName();
                        File destFile = new File(artistFolder, fileName);
                        copyOrMove(new File(song.getFilePath()), destFile, isCopy);
                    } catch (Exception e) {
                    }
                }
            }

            File miscFolder = new File(organizationRoot, "שונות");
            if (!miscFolder.exists()) {
                miscFolder.mkdirs();
            }

            Map<String, List<MusicFile>> miscByStorage = new HashMap<>();
            for (String artist : singleSongs.keySet()) {
                List<MusicFile> songs = singleSongs.get(artist);
                for (MusicFile song : songs) {
                    String storageType = getStorageType(song.getFilePath());
                    if (!miscByStorage.containsKey(storageType)) {
                        miscByStorage.put(storageType, new ArrayList<MusicFile>());
                    }
                    miscByStorage.get(storageType).add(song);
                }
            }

            for (String storageType : miscByStorage.keySet()) {
                File storageFolder = new File(miscFolder, "שירים שהיו ב" + storageType);
                if (!storageFolder.exists()) {
                    storageFolder.mkdirs();
                }
                List<MusicFile> songs = miscByStorage.get(storageType);
                for (MusicFile song : songs) {
                    try {
                        String fileName = new File(song.getFilePath()).getName();
                        File destFile = new File(storageFolder, fileName);
                        copyOrMove(new File(song.getFilePath()), destFile, isCopy);
                    } catch (Exception e) {
                    }
                }
            }

            return true;

        } catch (Exception e) {
            return false;
        }
    }

    private String getStorageType(String path) {
        if (path == null) return "זיכרון פנימי";
        String lower = path.toLowerCase();
        if (lower.contains("mnt") || lower.contains("external") || lower.contains("sdcard")) {
            if (lower.contains("0") || lower.contains("primary")) {
                return "זיכרון פנימי";
            }
            return "כרטיס זיכרון";
        }
        return "זיכרון פנימי";
    }

    private void copyOrMove(File source, File destination, boolean isCopy) throws Exception {
        if (!source.exists()) {
            return;
        }

        if (!destination.getParentFile().exists()) {
            destination.getParentFile().mkdirs();
        }

        FileInputStream fis = new FileInputStream(source);
        FileOutputStream fos = new FileOutputStream(destination);
        byte[] buffer = new byte[1024 * 1024];
        int length;
        while ((length = fis.read(buffer)) > 0) {
            fos.write(buffer, 0, length);
        }
        fis.close();
        fos.close();

        if (!isCopy) {
            source.delete();
        }
    }
}