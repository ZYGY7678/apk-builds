package com.duplicatecleaner.app;

import java.util.ArrayList;
import java.util.List;

/**
 * A group of files that are byte-for-byte duplicates of each other
 * (same content hash), all belonging to the same category.
 */
public class DuplicateGroup {

    public String contentHash;
    public int category;
    public List<FileEntry> files = new ArrayList<FileEntry>();

    // True if this group has files spread across both internal storage and sd card.
    // Such groups require user decision instead of auto-selection.
    public boolean needsStorageDecision = false;

    public DuplicateGroup(String contentHash, int category) {
        this.contentHash = contentHash;
        this.category = category;
    }
}
