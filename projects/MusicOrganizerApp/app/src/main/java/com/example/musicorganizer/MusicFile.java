package com.example.musicorganizer;

public class MusicFile {
    private String title;
    private String artist;
    private String filePath;
    private String album;

    public MusicFile(String title, String artist, String filePath, String album) {
        this.title = title;
        this.artist = artist;
        this.filePath = filePath;
        this.album = album;
    }

    public String getTitle() {
        return title;
    }

    public String getArtist() {
        return artist;
    }

    public String getFilePath() {
        return filePath;
    }

    public String getAlbum() {
        return album;
    }

    public String getStorageType() {
        // בדיקה האם בזיכרון פנימי או כרטיס זיכרון
        String path = filePath.toLowerCase();
        if (path.contains("/mnt/") || path.contains("external") || path.contains("sdcard")) {
            if (path.contains("0/") || path.contains("primary")) {
                return "זיכרון פנימי";
            } else {
                return "כרטיס זיכרון";
            }
        }
        return "זיכרון פנימי";
    }

    @Override
    public String toString() {
        return title + " - " + artist + " (" + filePath + ")";
    }
}
