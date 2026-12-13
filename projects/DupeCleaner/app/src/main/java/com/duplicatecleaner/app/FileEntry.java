package com.duplicatecleaner.app;

import java.io.File;

/**
 * Represents a single file discovered on the device, with metadata
 * used to decide which duplicate copy should be kept or deleted.
 */
public class FileEntry {

    public static final int CATEGORY_MUSIC = 0;
    public static final int CATEGORY_VIDEO = 1;
    public static final int CATEGORY_APPS = 2;
    public static final int CATEGORY_TEXT = 3;

    public String path;
    public String name;
    public long size;
    public long lastModified;
    public int category;
    public boolean hasAlbumArt;   // relevant for CATEGORY_MUSIC only
    public boolean isOnSdCard;
    public String contentHash;    // MD5 of file contents, used to detect true duplicates

    public boolean checked = true; // pre-checked by default, per requirement
    public boolean markedForDeletion = false;

    public FileEntry(String path, long size, long lastModified, int category, boolean isOnSdCard) {
        this.path = path;
        File f = new File(path);
        this.name = f.getName();
        this.size = size;
        this.lastModified = lastModified;
        this.category = category;
        this.isOnSdCard = isOnSdCard;
        this.hasAlbumArt = false;
    }
}
