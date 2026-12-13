package com.duplicatecleaner.app;

import android.media.MediaMetadataRetriever;
import android.os.Environment;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Scans internal storage and the SD card for files, groups exact duplicates
 * by content hash, and applies the auto-selection rules:
 *  - within a category, if one copy has album art and another doesn't (audio only),
 *    the copy without album art is auto-marked for deletion.
 *  - if duplicates span internal storage and sd card, no auto-decision is made;
 *    the calling UI must resolve these via a per-group dialog.
 */
public class FileScanner {

    private static final String[] MUSIC_EXT = {".mp3", ".m4a", ".ogg", ".wav", ".flac", ".aac"};
    private static final String[] IMAGE_EXT = {".jpg", ".jpeg", ".png", ".gif", ".bmp", ".webp"};
    private static final String[] VIDEO_EXT = {".mp4", ".3gp", ".mkv", ".avi", ".mov", ".webm"};

    public interface ScanCallback {
        void onProgress(int filesScanned);
    }

    public List<DuplicateGroup> scan(ScanCallback callback) {
        List<FileEntry> allFiles = new ArrayList<FileEntry>();

        File internalRoot = Environment.getExternalStorageDirectory();
        if (internalRoot != null && internalRoot.exists()) {
            collectFiles(internalRoot, allFiles, false, callback);
        }

        File sdCardRoot = findSdCardRoot();
        if (sdCardRoot != null && sdCardRoot.exists()) {
            collectFiles(sdCardRoot, allFiles, true, callback);
        }

        // compute content hashes
        for (int i = 0; i < allFiles.size(); i++) {
            FileEntry fe = allFiles.get(i);
            fe.contentHash = computeQuickHash(fe.path, fe.size);
            if (fe.category == FileEntry.CATEGORY_MUSIC) {
                fe.hasAlbumArt = checkAlbumArt(fe.path);
            }
        }

        // group by category + hash
        Map<String, DuplicateGroup> groups = new HashMap<String, DuplicateGroup>();
        for (int i = 0; i < allFiles.size(); i++) {
            FileEntry fe = allFiles.get(i);
            if (fe.contentHash == null) continue;
            String key = fe.category + "_" + fe.contentHash;
            DuplicateGroup g = groups.get(key);
            if (g == null) {
                g = new DuplicateGroup(fe.contentHash, fe.category);
                groups.put(key, g);
            }
            g.files.add(fe);
        }

        List<DuplicateGroup> result = new ArrayList<DuplicateGroup>();
        for (DuplicateGroup g : groups.values()) {
            if (g.files.size() < 2) continue; // not a duplicate

            boolean hasInternal = false, hasSd = false;
            for (FileEntry fe : g.files) {
                if (fe.isOnSdCard) hasSd = true; else hasInternal = true;
            }
            g.needsStorageDecision = hasInternal && hasSd;

            applyAutoSelection(g);
            result.add(g);
        }

        return result;
    }

    /**
     * Default auto-selection: keep the oldest file, mark the rest for deletion.
     * Exception: for music files, if exactly one copy in the group lacks album art
     * while others have it, the one WITHOUT album art is marked for deletion
     * regardless of date, and the kept file is one that has album art.
     * Groups spanning internal/sd storage are left unmarked (needsStorageDecision=true)
     * for explicit user resolution.
     */
    private void applyAutoSelection(DuplicateGroup g) {
        if (g.needsStorageDecision) {
            // Leave checked state as default (pre-checked), but the UI will prompt
            // the user for a decision on which storage location to delete from.
            return;
        }

        if (g.category == FileEntry.CATEGORY_MUSIC) {
            boolean anyWithArt = false, anyWithoutArt = false;
            for (FileEntry fe : g.files) {
                if (fe.hasAlbumArt) anyWithArt = true; else anyWithoutArt = true;
            }
            if (anyWithArt && anyWithoutArt) {
                for (FileEntry fe : g.files) {
                    fe.markedForDeletion = !fe.hasAlbumArt;
                    fe.checked = fe.markedForDeletion;
                }
                return;
            }
        }

        // default: keep oldest (first created) file, delete the rest
        FileEntry keep = g.files.get(0);
        for (FileEntry fe : g.files) {
            if (fe.lastModified < keep.lastModified) keep = fe;
        }
        for (FileEntry fe : g.files) {
            fe.markedForDeletion = (fe != keep);
            fe.checked = fe.markedForDeletion;
        }
    }

    private void collectFiles(File dir, List<FileEntry> out, boolean isOnSdCard, ScanCallback callback) {
        File[] children = dir.listFiles();
        if (children == null) return;

        for (File child : children) {
            if (child.isDirectory()) {
                if (child.getName().startsWith(".")) continue;
                collectFiles(child, out, isOnSdCard, callback);
            } else {
                int category = categorize(child.getName());
                FileEntry fe = new FileEntry(child.getAbsolutePath(), child.length(),
                        child.lastModified(), category, isOnSdCard);
                out.add(fe);
                if (callback != null) callback.onProgress(out.size());
            }
        }
    }

    private int categorize(String fileName) {
        String lower = fileName.toLowerCase();
        for (String ext : MUSIC_EXT) if (lower.endsWith(ext)) return FileEntry.CATEGORY_MUSIC;
        for (String ext : IMAGE_EXT) if (lower.endsWith(ext)) return FileEntry.CATEGORY_IMAGES;
        for (String ext : VIDEO_EXT) if (lower.endsWith(ext)) return FileEntry.CATEGORY_VIDEO;
        return FileEntry.CATEGORY_OTHER;
    }

    /**
     * Computes an MD5 hash of the file contents. For very large files this reads
     * the whole file; this is intentionally exact (not just size/name) to avoid
     * false-positive duplicate detection.
     */
    private String computeQuickHash(String path, long size) {
        FileInputStream fis = null;
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            fis = new FileInputStream(path);
            byte[] buffer = new byte[8192];
            int read;
            while ((read = fis.read(buffer)) != -1) {
                md.update(buffer, 0, read);
            }
            byte[] digest = md.digest();
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (IOException e) {
            return null;
        } catch (NoSuchAlgorithmException e) {
            return null;
        } finally {
            if (fis != null) {
                try { fis.close(); } catch (IOException ignored) { }
            }
        }
    }

    private boolean checkAlbumArt(String path) {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(path);
            byte[] art = retriever.getEmbeddedPicture();
            return art != null && art.length > 0;
        } catch (Exception e) {
            return false;
        } finally {
            try { retriever.release(); } catch (Exception ignored) { }
        }
    }

    /**
     * Best-effort SD card root detection. Duoqin / Xiaomi keypad devices commonly
     * expose the sd card under one of these paths; falls back to null if none exist.
     */
    private File findSdCardRoot() {
        String[] candidates = {
                "/storage/sdcard1",
                "/storage/extSdCard",
                "/storage/external_SD",
                "/mnt/extSdCard",
                "/mnt/external_sd"
        };
        for (String candidate : candidates) {
            File f = new File(candidate);
            if (f.exists() && f.isDirectory() && f.listFiles() != null) {
                return f;
            }
        }
        return null;
    }
}
