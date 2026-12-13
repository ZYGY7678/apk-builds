package com.tiles.rhythm;

import java.util.ArrayList;

public class Song {
    public static class Note {
        public int midi;
        public long timeMs;
        public long durMs;
        public int col;
        public boolean hold;
        public int state; // 0 = pending, 1 = holding, 2 = done
    }

    public String id = "";
    public String name;
    public int bpm;
    public long endMs;
    public final ArrayList<Note> notes = new ArrayList<Note>();
    /** Accompaniment notes (played automatically, not shown as tiles). */
    public final ArrayList<Note> backing = new ArrayList<Note>();

    public void reset() {
        for (Note n : notes) n.state = 0;
    }
}