package com.musicapp.app.widget;

import com.musicapp.app.models.Song;

import java.util.ArrayList;
import java.util.List;

/**
 * מחזיק את המצב האחרון של הנגן (שיר נוכחי, תור השירים הבאים, האם מתנגן)
 * כדי שהווידג'ט יוכל לקרוא אותו בכל רגע בלי תלות ישירה ב-Service.
 * מעודכן על ידי MusicService בכל שינוי מצב.
 */
public class WidgetState {
    private static volatile Song currentSong = null;
    private static volatile boolean playing = false;
    private static volatile List<Song> nextSongs = new ArrayList<>();

    public static synchronized void update(Song current, List<Song> queue, boolean isPlaying) {
        currentSong = current;
        playing = isPlaying;
        List<Song> next = new ArrayList<>();
        if (queue != null && current != null) {
            int idx = -1;
            for (int i = 0; i < queue.size(); i++) {
                if (queue.get(i).getId() == current.getId()) { idx = i; break; }
            }
            if (idx >= 0) {
                for (int i = idx + 1; i < queue.size(); i++) next.add(queue.get(i));
            }
        } else if (queue != null) {
            next.addAll(queue);
        }
        nextSongs = next;
    }

    public static Song getCurrentSong() { return currentSong; }
    public static boolean isPlaying() { return playing; }
    public static List<Song> getNextSongs() { return nextSongs; }
}
