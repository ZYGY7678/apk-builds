package com.musicapp.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.provider.MediaStore;
import android.view.KeyEvent;
import android.view.View;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import android.view.ViewGroup;

import java.io.File;

import com.musicapp.app.adapters.SongAdapter;
import com.musicapp.app.adapters.StringAdapter;
import com.musicapp.app.models.Song;
import com.musicapp.app.service.MusicService;
import com.musicapp.app.utils.AppPreferences;
import com.musicapp.app.utils.MusicLoader;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity implements MusicService.MusicCallback {

    private static final int TAB_MUSIC = 0;
    private static final int TAB_ARTISTS = 1;
    private static final int TAB_ALBUMS = 2;
    private static final int TAB_QUEUE = 3;
    private static final int TAB_FAVORITES = 4;
    private static final int TAB_PLAYLISTS = 5;
    private static final int TAB_NOW_PLAYING = 6;

    private TabHost tabHost;
    private int currentTab = 0;

    private ListView lvMusic, lvArtists, lvAlbums, lvQueue, lvFavorites, lvPlaylists, lvPlaylistSongs;
    private SongAdapter musicAdapter, queueAdapter, favAdapter, playlistSongsAdapter;
    private StringAdapter artistAdapter, albumAdapter, playlistAdapter;

    private List<Song> allSongs = new ArrayList<>();
    private List<Song> favSongs = new ArrayList<>();
    private List<Song> currentPlaylistSongs = new ArrayList<>();
    private List<String> artists = new ArrayList<>();
    private List<String> albums = new ArrayList<>();
    private List<String> playlistNames = new ArrayList<>();
    private String openPlaylistName = null;

    private TextView tvNowTitle, tvNowArtist, tvNowAlbum, tvNowTime;
    private android.widget.ProgressBar pbNowProgress;
    private ImageView ivNowBackground;

    // ===================== ווידג'ט "מתנגן כרגע": תמונה גדולה + רשימת השירים הבאים =====================
    private ImageView ivNowCoverBig;
    private View llNowCoverContainer;
    private View llNowNextContainer;
    private View nowDragHandle;
    private ListView lvNowNext;
    private SongAdapter nowNextAdapter;
    private List<Song> currentNextSongs = new ArrayList<>();

    private MusicService musicService;
    private boolean serviceBound = false;

    private long lastPlayTime = 0;

    private AppPreferences prefs;
    private Handler progressHandler = new Handler();
    private Runnable progressRunnable;

    private ServiceConnection serviceConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            MusicService.MusicBinder binder = (MusicService.MusicBinder) service;
            musicService = binder.getService();
            musicService.setCallback(MainActivity.this);
            serviceBound = true;
            startProgressUpdater();
            restoreLastPlayedIfEmpty();
            // טיפול ב-URI שממתין (פתח באמצעות)
            if (pendingOpenUri != null) {
                playUriDirectly(pendingOpenUri);
                pendingOpenUri = null;
            }
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            serviceBound = false;
        }
    };

    /**
     * אם נכנסים לנגן ואין שיר נוכחי טעון (השירות עלה לראשונה, בלי שום נגינה),
     * טוענים את השיר האחרון ששמעו במצב מושהה - כך שמסך הנגן הראשי לא ריק
     * וניתן להמשיך נגינה בלחיצה אחת.
     */
    private void restoreLastPlayedIfEmpty() {
        if (!serviceBound) return;
        if (musicService.getCurrentSong() != null) return; // יש כבר שיר טעון/מתנגן - לא נוגעים
        if (recentlyPlayedSongs == null || recentlyPlayedSongs.isEmpty()) return; // אין היסטוריה

        Song lastSong = recentlyPlayedSongs.get(0);
        int indexInLibrary = findSongIndexById(allSongs, lastSong.getId());
        if (indexInLibrary < 0) return; // השיר לא קיים יותר בספרייה

        musicService.loadQueuePaused(allSongs, indexInLibrary);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefs = new AppPreferences(this);
        setupTabs();
        setupNowPlayingViews();
        loadMusic();

        Intent intent = new Intent(this, MusicService.class);
        bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE);
        startService(intent);

        // טיפול בפתיחת קובץ אודיו מבחוץ (פתח באמצעות)
        handleOpenWithIntent(getIntent());
    }

    /** פתח שיר שהועבר מבחוץ (פתח באמצעות) */
    private Uri pendingOpenUri = null;

    private void handleOpenWithIntent(Intent incoming) {
        if (incoming == null) return;
        String action = incoming.getAction();
        if (!Intent.ACTION_VIEW.equals(action)) return;
        Uri uri = incoming.getData();
        if (uri == null) return;

        if (serviceBound) {
            playUriDirectly(uri);
        } else {
            // השירות עוד לא מוכן – נשמור ונפעיל כשיתחבר
            pendingOpenUri = uri;
        }
    }

    private void playUriDirectly(Uri uri) {
        try {
            // ננסה למצוא את השיר ברשימה לפי URI
            String path = uri.getPath();
            if (path != null) {
                for (int i = 0; i < allSongs.size(); i++) {
                    Song s = allSongs.get(i);
                    if (path.equals(s.getPath())) {
                        playSongFromList(allSongs, i);
                        showTab(TAB_NOW_PLAYING);
                        currentTab = TAB_NOW_PLAYING;
                        return;
                    }
                }
            }
            // לא נמצא ברשימה – השמע ישירות דרך Uri
            if (serviceBound) {
                musicService.playFromUri(uri);
                showTab(TAB_NOW_PLAYING);
                currentTab = TAB_NOW_PLAYING;
            }
        } catch (Exception e) {
            android.widget.Toast.makeText(this, "שגיאה בפתיחת הקובץ", android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    private void setupTabs() {
        tabHost = (TabHost) findViewById(android.R.id.tabhost);
        tabHost.setup();

        addTab(TAB_MUSIC, getString(R.string.tab_music), R.id.tab_music);
        addTab(TAB_ARTISTS, getString(R.string.tab_artists), R.id.tab_artists);
        addTab(TAB_ALBUMS, getString(R.string.tab_albums), R.id.tab_albums);
        addTab(TAB_QUEUE, getString(R.string.tab_queue), R.id.tab_queue);
        addTab(TAB_FAVORITES, getString(R.string.tab_favorites), R.id.tab_favorites);
        addTab(TAB_PLAYLISTS, getString(R.string.tab_playlists), R.id.tab_playlists);
        addTab(TAB_NOW_PLAYING, getString(R.string.tab_now_playing), R.id.tab_now_playing);

        tabHost.setOnTabChangedListener(new TabHost.OnTabChangeListener() {
            @Override
            public void onTabChanged(String tabId) {
                currentTab = tabHost.getCurrentTab();
                refreshCurrentTab();
            }
        });

        lvMusic = (ListView) findViewById(R.id.lv_music);
        lvArtists = (ListView) findViewById(R.id.lv_artists);
        lvAlbums = (ListView) findViewById(R.id.lv_albums);
        lvQueue = (ListView) findViewById(R.id.lv_queue);
        lvFavorites = (ListView) findViewById(R.id.lv_favorites);
        lvPlaylists = (ListView) findViewById(R.id.lv_playlists);
        lvPlaylistSongs = (ListView) findViewById(R.id.lv_playlist_songs);

        setupListClickListeners();
    }

    private void addTab(int index, String label, int contentId) {
        TabHost.TabSpec spec = tabHost.newTabSpec("tab" + index);
        spec.setIndicator(label);
        spec.setContent(contentId);
        tabHost.addTab(spec);
    }

    /**
     * מחבר לרשימת שירים מאזין ללחיצה ארוכה על הפריט הממוקד.
     *
     * חשוב: המכשיר שעליו רץ האפליקציה הוא טלפון מקשים בלי מסך מגע —
     * ולכן חייבים להשתמש ב-OnItemLongClickListener הטבעי של אנדרואיד, ולא
     * במאזין מגע (OnTouchListener/MotionEvent). המנגנון הטבעי הזה כבר
     * מובנה בתוך View.onKeyDown(): כשמחזיקים לחוץ את מקש ה-OK/מרכז/Enter
     * על שורה ממוקדת ברשימה, אנדרואיד עצמו מפעיל את הלחיצה הארוכה אחרי
     * זמן ה-long-press הרגיל — בדיוק כמו שקורה כבר היום ברשימת הפלייליסטים.
     * גרסה קודמת ביטלה את המאזין הזה (setOnItemLongClickListener(null))
     * והחליפה אותו במאזין מגע בלבד — שלא יכול היה להיקרא בכלל במכשיר בלי
     * מסך מגע, ומשם הבאג שהאפשרות לא עבדה.
     */
    private void attachSongLongPress(final ListView lv,
                                     final SongAdapterProvider adapterProvider,
                                     final SongListProvider listProvider) {
        lv.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                SongAdapter adapter = adapterProvider.get();
                List<Song> list = listProvider.get();
                if (adapter != null && list != null && position >= 0 && position < list.size()) {
                    onSongLongClick(adapter, list, position);
                    return true;
                }
                return false;
            }
        });
    }

    interface SongAdapterProvider { SongAdapter get(); }
    interface SongListProvider    { List<Song> get(); }

    /**
     * גרסה של attachSongLongPress ייעודית לעץ התיקיות: הרשימה מכילה גם
     * שורות תיקייה וגם שורות שיר יחד, אז לחיצה ארוכה פותחת תפריט אפשרויות
     * רק אם השורה שנלחצה היא שיר; על שורת תיקייה לחיצה ארוכה לא עושה כלום
     * מיוחד (הקליק הרגיל בהמשך יטפל בהרחבה/כיווץ).
     */
    private void attachFolderTreeLongPress() {
        final Handler h = new Handler();
        final boolean[] longPressFired = {false};
        final long LONG_PRESS_MS = 350;

        lvFolders.setOnItemLongClickListener(null);

        lvFolders.setOnTouchListener(new View.OnTouchListener() {
            private int touchedPosition = -1;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN: {
                        longPressFired[0] = false;
                        int x = (int) event.getX();
                        int y = (int) event.getY();
                        touchedPosition = lvFolders.pointToPosition(x, y);
                        final int pos = touchedPosition;
                        h.postDelayed(new Runnable() {
                            @Override public void run() {
                                if (pos < 0 || pos >= rowSongIndex.size()) return;
                                int songIdx = rowSongIndex.get(pos);
                                if (songIdx >= 0 && folderSongsAdapter != null
                                        && songIdx < currentFolderSongs.size()) {
                                    longPressFired[0] = true;
                                    onSongLongClick(folderSongsAdapter, currentFolderSongs, songIdx);
                                }
                            }
                        }, LONG_PRESS_MS);
                        break;
                    }
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        h.removeCallbacksAndMessages(null);
                        break;
                    case MotionEvent.ACTION_MOVE:
                        if (Math.abs(event.getX()) > 20 || Math.abs(event.getY()) > 20) {
                            h.removeCallbacksAndMessages(null);
                        }
                        break;
                }
                return longPressFired[0];
            }
        });
    }

    private void setupListClickListeners() {
        // ===== לחיצה אחת מנגנת שיר =====
        lvMusic.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                musicAdapter.setFocusedPosition(position);
                playSongFromList(allSongs, position);
            }
        });
        lvMusic.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < allSongs.size()) showSongMenu(allSongs.get(position), null);
                return true;
            }
        });

        lvFavorites.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                favAdapter.setFocusedPosition(position);
                playSongFromList(favSongs, position);
            }
        });
        lvFavorites.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < favSongs.size()) showSongMenu(favSongs.get(position), null);
                return true;
            }
        });

        lvQueue.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (queueAdapter != null && queueAdapter.isSelectionMode()) {
                    queueAdapter.toggleSelection(position);
                    return;
                }
                if (serviceBound) {
                    musicService.playSongAtIndex(position);
                    switchToTab(TAB_NOW_PLAYING);
                }
            }
        });
        attachSongLongPress(lvQueue,
                new SongAdapterProvider() { @Override public SongAdapter get() { return queueAdapter; } },
                new SongListProvider()    { @Override public List<Song> get()  {
                    return serviceBound ? musicService.getQueue() : new ArrayList<Song>();
                } });

        lvArtists.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                String artist = artists.get(position);
                List<Song> artistSongs = MusicLoader.getSongsByArtist(allSongs, artist);
                playSongFromList(artistSongs, 0);
            }
        });

        lvAlbums.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                String album = albums.get(position);
                List<Song> albumSongs = MusicLoader.getSongsByAlbum(allSongs, album);
                playSongFromList(albumSongs, 0);
            }
        });

        // לחיצה על רשימת השמעה — פותח אותה
        lvPlaylists.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                openPlaylist(playlistNames.get(position));
            }
        });
        // לחיצה ארוכה על רשימת השמעה — אפשרויות (שינוי שם / מחיקה)
        lvPlaylists.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < playlistNames.size()) {
                    showPlaylistMenu(playlistNames.get(position));
                }
                return true;
            }
        });

        // לחיצה אחת על שיר בתוך רשימת השמעה — מנגן
        lvPlaylistSongs.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (playlistSongsAdapter != null && playlistSongsAdapter.isSelectionMode()) {
                    playlistSongsAdapter.toggleSelection(position);
                    return;
                }
                playlistSongsAdapter.setFocusedPosition(position);
                playSongFromList(currentPlaylistSongs, position);
            }
        });
        attachSongLongPress(lvPlaylistSongs,
                new SongAdapterProvider() { @Override public SongAdapter get() { return playlistSongsAdapter; } },
                new SongListProvider()    { @Override public List<Song> get()  { return currentPlaylistSongs; } });
    }

    private void setupNowPlayingViews() {
        ivNowBackground = (ImageView) findViewById(R.id.iv_now_background);
        tvNowTitle = (TextView) findViewById(R.id.tv_now_title);
        tvNowArtist = (TextView) findViewById(R.id.tv_now_artist);
        tvNowAlbum = (TextView) findViewById(R.id.tv_now_album);
        tvNowTime = (TextView) findViewById(R.id.tv_now_time);
        pbNowProgress = (android.widget.ProgressBar) findViewById(R.id.pb_now_progress);

        ivNowCoverBig = (ImageView) findViewById(R.id.iv_now_cover_big);
        llNowCoverContainer = findViewById(R.id.ll_now_cover_container);
        llNowNextContainer = findViewById(R.id.ll_now_next_container);
        nowDragHandle = findViewById(R.id.now_drag_handle);
        lvNowNext = (ListView) findViewById(R.id.lv_now_next);

        lvNowNext.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (!serviceBound) return;
                int realIndex = musicService.getCurrentIndex() + 1 + position;
                musicService.playSongAtIndex(realIndex);
            }
        });
        attachSongLongPress(lvNowNext,
                new SongAdapterProvider() { @Override public SongAdapter get() { return nowNextAdapter; } },
                new SongListProvider()    { @Override public List<Song> get()  { return currentNextSongs; } });

        setupNowPlayingResizeHandle();
    }

    /** בונה מחדש את רשימת "השירים הבאים בתור" שמוצגת מתחת לתמונת האלבום הגדולה */
    private void refreshNowNextList() {
        if (lvNowNext == null) return;
        currentNextSongs = new ArrayList<>();
        if (serviceBound) {
            List<Song> queue = musicService.getQueue();
            int idx = musicService.getCurrentIndex();
            if (queue != null) {
                for (int i = idx + 1; i < queue.size(); i++) currentNextSongs.add(queue.get(i));
            }
        }
        if (nowNextAdapter == null) {
            nowNextAdapter = new SongAdapter(this, currentNextSongs, prefs, true);
            lvNowNext.setAdapter(nowNextAdapter);
        } else {
            nowNextAdapter.notifyDataSetChanged();
        }
    }

    /**
     * מאפשר לגרור את הידית שבין תמונת האלבום הגדולה לרשימת השירים הבאים,
     * כדי לשנות את הגודל היחסי של שני האזורים (resize) - בדיוק כמו מפריד
     * בין שני פאנלים. שינוי הגובה נעשה בפיקסלים ממשיים כדי שיפעל בצורה
     * חלקה בלי תלות ב-layout_weight המקורי.
     */
    private void setupNowPlayingResizeHandle() {
        if (nowDragHandle == null || llNowCoverContainer == null || llNowNextContainer == null) return;
        final int minHeightPx = (int) (80 * getResources().getDisplayMetrics().density);

        nowDragHandle.setOnTouchListener(new View.OnTouchListener() {
            private float startRawY;
            private int startCoverHeight;
            private int startNextHeight;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        startRawY = event.getRawY();
                        startCoverHeight = llNowCoverContainer.getHeight();
                        startNextHeight = llNowNextContainer.getHeight();
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        float deltaY = event.getRawY() - startRawY;
                        int totalHeight = startCoverHeight + startNextHeight;
                        if (totalHeight <= 0) return true;

                        int newCoverHeight = (int) (startCoverHeight + deltaY);
                        if (newCoverHeight < minHeightPx) newCoverHeight = minHeightPx;
                        if (newCoverHeight > totalHeight - minHeightPx) newCoverHeight = totalHeight - minHeightPx;
                        int newNextHeight = totalHeight - newCoverHeight;

                        ViewGroup.LayoutParams coverParams = llNowCoverContainer.getLayoutParams();
                        coverParams.height = newCoverHeight;
                        llNowCoverContainer.setLayoutParams(coverParams);

                        ViewGroup.LayoutParams nextParams = llNowNextContainer.getLayoutParams();
                        nextParams.height = newNextHeight;
                        llNowNextContainer.setLayoutParams(nextParams);
                        return true;
                    }
                }
                return false;
            }
        });
    }

    private void loadMusic() {
        allSongs = MusicLoader.loadAllSongs(this, prefs);
        artists = MusicLoader.getArtists(allSongs);
        albums = MusicLoader.getAlbums(allSongs);

        favSongs = new ArrayList<>();
        for (Song s : allSongs) {
            s.setFavorite(prefs.isFavorite(s.getId()));
            if (s.isFavorite()) favSongs.add(s);
        }

        musicAdapter = new SongAdapter(this, allSongs, prefs);
        lvMusic.setAdapter(musicAdapter);

        artistAdapter = new StringAdapter(this, artists, prefs, true);
        lvArtists.setAdapter(artistAdapter);

        albumAdapter = new StringAdapter(this, albums, prefs, true);
        lvAlbums.setAdapter(albumAdapter);

        favAdapter = new SongAdapter(this, favSongs, prefs);
        lvFavorites.setAdapter(favAdapter);

        playlistNames = prefs.getPlaylistNames();
        playlistAdapter = new StringAdapter(this, playlistNames, prefs);
        lvPlaylists.setAdapter(playlistAdapter);
    }

    private void refreshFavorites() {
        int savedPos = (favAdapter != null) ? favAdapter.getFocusedPosition() : 0;
        favSongs.clear();
        for (Song s : allSongs) {
            s.setFavorite(prefs.isFavorite(s.getId()));
            if (s.isFavorite()) favSongs.add(s);
        }
        if (favAdapter != null) {
            int clampedPos = (savedPos < favSongs.size()) ? savedPos : 0;
            favAdapter.setFocusedPosition(clampedPos);
            favAdapter.notifyDataSetChanged();
            if (currentTab == TAB_FAVORITES && lvFavorites != null) {
                lvFavorites.setSelection(clampedPos);
            }
        }
    }

    private void refreshCurrentTab() {
        switch (currentTab) {
            case TAB_FAVORITES:
                refreshFavorites();
                break;
            case TAB_QUEUE:
                if (serviceBound && queueAdapter == null) {
                    queueAdapter = new SongAdapter(this, musicService.getQueue(), prefs);
                    lvQueue.setAdapter(queueAdapter);
                } else if (queueAdapter != null) {
                    queueAdapter.notifyDataSetChanged();
                }
                break;
            case TAB_PLAYLISTS:
                refreshPlaylistsTab();
                break;
        }
    }

    private void refreshPlaylistsTab() {
        if (openPlaylistName != null) {
            if (!prefs.getPlaylistNames().contains(openPlaylistName)) {
                showPlaylistsList();
                return;
            }
            refreshOpenPlaylistSongs();
        } else {
            playlistNames = prefs.getPlaylistNames();
            if (playlistAdapter != null) {
                int saved = playlistAdapter.getFocusedPosition();
                playlistAdapter = new StringAdapter(this, playlistNames, prefs);
                int clamped = (saved < playlistNames.size()) ? saved : 0;
                playlistAdapter.setFocusedPosition(clamped);
                lvPlaylists.setAdapter(playlistAdapter);
            }
        }
    }

    private void openPlaylist(String name) {
        openPlaylistName = name;
        refreshOpenPlaylistSongs();
        lvPlaylists.setVisibility(View.GONE);
        lvPlaylistSongs.setVisibility(View.VISIBLE);
    }

    private void showPlaylistsList() {
        openPlaylistName = null;
        playlistNames = prefs.getPlaylistNames();
        playlistAdapter = new StringAdapter(this, playlistNames, prefs);
        lvPlaylists.setAdapter(playlistAdapter);
        lvPlaylistSongs.setVisibility(View.GONE);
        lvPlaylists.setVisibility(View.VISIBLE);
    }

    private void refreshOpenPlaylistSongs() {
        if (openPlaylistName == null) return;
        java.util.Set<String> ids = prefs.getPlaylistSongIds(openPlaylistName);
        int savedPos = readSelected(lvPlaylistSongs, currentPlaylistSongs.size());
        if (savedPos < 0) savedPos = 0;
        currentPlaylistSongs = new ArrayList<>();
        for (Song s : allSongs) {
            if (ids.contains(String.valueOf(s.getId()))) currentPlaylistSongs.add(s);
        }
        playlistSongsAdapter = new SongAdapter(this, currentPlaylistSongs, prefs, true);
        int clamped = (savedPos < currentPlaylistSongs.size()) ? savedPos : 0;
        lvPlaylistSongs.setAdapter(playlistSongsAdapter);
        lvPlaylistSongs.setSelection(clamped);
    }

    private void playSongFromList(final List<Song> songs, final int index) {
        playSongFromList(songs, index, false);
    }

    private void playSongFromList(final List<Song> songs, final int index, boolean forcePlay) {
        if (songs == null || songs.isEmpty()) return;
        long now = System.currentTimeMillis();
        if (!forcePlay && now - lastPlayTime < 500) return;
        lastPlayTime = now;

        if (serviceBound) {
            musicService.setQueue(songs, index);
            queueAdapter = new SongAdapter(this, musicService.getQueue(), prefs);
            lvQueue.setAdapter(queueAdapter);
            switchToTab(TAB_NOW_PLAYING);
        } else {
            final Handler retryHandler = new Handler();
            final Runnable[] retry = new Runnable[1];
            final long start = System.currentTimeMillis();
            retry[0] = new Runnable() {
                @Override public void run() {
                    if (serviceBound) {
                        musicService.setQueue(songs, index);
                        queueAdapter = new SongAdapter(MainActivity.this, musicService.getQueue(), prefs);
                        lvQueue.setAdapter(queueAdapter);
                        switchToTab(TAB_NOW_PLAYING);
                    } else if (System.currentTimeMillis() - start < 3000) {
                        retryHandler.postDelayed(retry[0], 100);
                    }
                }
            };
            retryHandler.postDelayed(retry[0], 100);
        }
    }

    private void switchToTab(int index) {
        tabHost.setCurrentTab(index);
        currentTab = index;
    }

    // ===================== KEY HANDLING =====================
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_1:
                if (serviceBound) {
                    Song current = musicService.getCurrentSong();
                    if (current != null) showAddToPlaylistDialog(current);
                }
                return true;
            case KeyEvent.KEYCODE_2:
                adjustVolume(true);
                return true;
            case KeyEvent.KEYCODE_3:
                Song songFor3 = getSelectedSong();
                if (songFor3 != null) showAddToPlaylistDialog(songFor3);
                return true;
            case KeyEvent.KEYCODE_4:
                if (serviceBound) musicService.playPrevious();
                return true;
            case KeyEvent.KEYCODE_5:
                if (serviceBound) musicService.togglePlayPause();
                return true;
            case KeyEvent.KEYCODE_6:
                if (serviceBound) musicService.playNext();
                return true;
            case KeyEvent.KEYCODE_7:
                if (serviceBound) musicService.seekBackward(prefs.getJumpSeconds());
                return true;
            case KeyEvent.KEYCODE_8:
                adjustVolume(false);
                return true;
            case KeyEvent.KEYCODE_9:
                if (serviceBound) musicService.seekForward(prefs.getJumpSeconds());
                return true;
            case KeyEvent.KEYCODE_0:
                openSearch();
                return true;
            case KeyEvent.KEYCODE_MENU:
                showMainMenu();
                return true;
            case KeyEvent.KEYCODE_BACK:
                if (currentTab == TAB_PLAYLISTS && openPlaylistName != null) {
                    showPlaylistsList();
                    return true;
                }
                if (currentTab != TAB_MUSIC) {
                    switchToTab(TAB_MUSIC);
                    return true;
                }
                break;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (currentTab > 0) switchToTab(currentTab - 1);
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (currentTab < TAB_NOW_PLAYING) switchToTab(currentTab + 1);
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
                if (currentTab == TAB_FOLDERS) {
                    ListView nativeLv = (openFolderName == null) ? lvFolders : lvFolderSongs;
                    nativeLv.requestFocus();
                    return nativeLv.onKeyDown(keyCode, event);
                }
                scrollCurrentList(-1);
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (currentTab == TAB_FOLDERS) {
                    ListView nativeLv = (openFolderName == null) ? lvFolders : lvFolderSongs;
                    nativeLv.requestFocus();
                    return nativeLv.onKeyDown(keyCode, event);
                }
                scrollCurrentList(1);
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
                if (event.getRepeatCount() == 0) {
                    keyLongPressFired = false;
                    keyLongPressHandler.removeCallbacksAndMessages(null);
                    keyLongPressHandler.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            keyLongPressFired = true;
                            triggerLongPressOnSelection();
                        }
                    }, KEY_LONG_PRESS_MS);
                }
                return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    // ===================== לחיצה ארוכה במקלדת (טלפון עם מקשים, ללא מסך מגע) =====================
    private final Handler keyLongPressHandler = new Handler();
    private boolean keyLongPressFired = false;
    private static final long KEY_LONG_PRESS_MS = 500;

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            keyLongPressHandler.removeCallbacksAndMessages(null);
            if (keyLongPressFired) {
                // הלחיצה הארוכה כבר טופלה - לא מבצעים גם לחיצה רגילה
                keyLongPressFired = false;
                return true;
            }
            selectCurrentItem();
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    /**
     * מדמה "לחיצה ארוכה" (החזקת OK/Enter) על הפריט הנבחר כרגע ברשימה
     * הגלויה - כדי שתפריט האפשרויות של שיר/פלייליסט יהיה נגיש גם
     * בטלפון עם מקשים בלבד, בלי מסך מגע.
     */
    private void triggerLongPressOnSelection() {
        switch (currentTab) {
            case TAB_CENTRAL:
                if (centralSelectedOption != null && centralSelectedOption == CENTRAL_PLAYLISTS) {
                    if (openPlaylistName == null) {
                        int pos = readSelected(lvPlaylists, playlistNames.size());
                        if (pos >= 0) showPlaylistMenu(playlistNames.get(pos));
                    } else {
                        onSongLongClick(playlistSongsAdapter, currentPlaylistSongs,
                                readSelected(lvPlaylistSongs, currentPlaylistSongs.size()));
                    }
                } else if (activeCentralAdapter != null && activeCentralSongs != null) {
                    onSongLongClick(activeCentralAdapter, activeCentralSongs,
                            readSelected(lvMusic, activeCentralSongs.size()));
                }
                break;
            case TAB_GENRES:
                if (openGenreName != null) {
                    onSongLongClick(genreSongsAdapter, currentGenreSongs,
                            readSelected(lvGenreSongs, currentGenreSongs.size()));
                }
                break;
            case TAB_ARTISTS:
                if (openArtistName != null) {
                    onSongLongClick(artistSongsAdapter, currentArtistSongs,
                            readSelected(lvArtistSongs, currentArtistSongs.size()));
                }
                break;
            case TAB_FOLDERS: {
                int fpos = readSelected(lvFolders, folders.size());
                if (fpos >= 0 && fpos < rowSongIndex.size()) {
                    int songIdx = rowSongIndex.get(fpos);
                    if (songIdx >= 0) onSongLongClick(folderSongsAdapter, currentFolderSongs, songIdx);
                }
                break;
            }
            case TAB_QUEUE:
                if (queueAdapter != null && serviceBound) {
                    List<Song> q = musicService.getQueue();
                    onSongLongClick(queueAdapter, q, readSelected(lvQueue, q.size()));
                }
                break;
        }
    }

    private void scrollCurrentList(int direction) {
        switch (currentTab) {
            case TAB_MUSIC:
                moveFocus(musicAdapter, allSongs.size(), direction, lvMusic);
                break;
            case TAB_ARTISTS:
                moveFocus(artistAdapter, artists.size(), direction, lvArtists);
                break;
            case TAB_ALBUMS:
                moveFocus(albumAdapter, albums.size(), direction, lvAlbums);
                break;
            case TAB_FOLDERS:
                if (openFolderName == null) {
                    moveFocus(folderAdapter, folders.size(), direction, lvFolders);
                } else {
                    moveFocus(folderSongsAdapter, currentFolderSongs.size(), direction, lvFolderSongs);
                }
                break;
            case TAB_QUEUE:
                if (serviceBound && musicService != null)
                    moveFocus(queueAdapter, musicService.getQueue().size(), direction, lvQueue);
                break;
            case TAB_FAVORITES:
                moveFocus(favAdapter, favSongs.size(), direction, lvFavorites);
                break;
            case TAB_PLAYLISTS:
                if (openPlaylistName == null)
                    moveFocus(playlistAdapter, playlistNames.size(), direction, lvPlaylists);
                else
                    moveFocus(playlistSongsAdapter, currentPlaylistSongs.size(), direction, lvPlaylistSongs);
                break;
        }
    }

    // גלילה נוקיה: הפוקוס עובר שורה, הרשימה עוקבת בשקט עם setSelection
    private final java.util.Map<ListView, Integer> listWindowTop = new java.util.HashMap<>();

    private void moveFocus(SongAdapter adapter, int size, int direction, ListView lv) {
        if (adapter == null || size == 0 || lv == null) return;
        int pos = adapter.getFocusedPosition() + direction;
        if (pos < 0) pos = 0;
        if (pos >= size) pos = size - 1;
        adapter.setFocusedPosition(pos);
        adapter.notifyDataSetChanged();
        nokiaScroll(lv, pos, size);
    }

    private void moveFocus(StringAdapter adapter, int size, int direction, ListView lv) {
        if (adapter == null || size == 0 || lv == null) return;
        int pos = adapter.getFocusedPosition() + direction;
        if (pos < 0) pos = 0;
        if (pos >= size) pos = size - 1;
        adapter.setFocusedPosition(pos);
        adapter.notifyDataSetChanged();
        nokiaScroll(lv, pos, size);
    }

    // ההדגשה צריכה "לזוז" בתוך המסך כל עוד יש מקום, ולגלול את הרשימה שורה אחת בלבד
    // כשמגיעים לקצה — בדיוק כמו בנוקיה. כדי שזה לא "יברח", המצב (windowTop) נשמר
    // ומנוהל כאן בעצמנו, ולא נקרא מה-ListView (שיכול להיות לא מסונכרן בזמן לחיצות
    // מהירות) — כך שאין שום אפשרות להצטברות שגיאה.
    private void nokiaScroll(ListView lv, int pos, int size) {
        int visibleRows = Math.max(1, lv.getChildCount());
        Integer cached = listWindowTop.get(lv);
        int windowTop = (cached != null) ? cached : 0;

        if (pos < windowTop) {
            windowTop = pos;
        } else if (pos > windowTop + visibleRows - 1) {
            windowTop = pos - visibleRows + 1;
        }
        if (windowTop < 0) windowTop = 0;
        int maxTop = Math.max(0, size - visibleRows);
        if (windowTop > maxTop) windowTop = maxTop;

        listWindowTop.put(lv, windowTop);
        lv.setSelectionFromTop(windowTop, 0);
    }

    private void selectCurrentItem() {
        switch (currentTab) {
            case TAB_MUSIC:
                int pos = musicAdapter.getFocusedPosition();
                if (pos < allSongs.size()) playSongFromList(allSongs, pos);
                break;
            case TAB_ARTISTS:
                int apos = artistAdapter.getFocusedPosition();
                if (apos < artists.size()) {
                    List<Song> aSongs = MusicLoader.getSongsByArtist(allSongs, artists.get(apos));
                    playSongFromList(aSongs, 0);
                }
                break;
            case TAB_ALBUMS:
                int alpos = albumAdapter.getFocusedPosition();
                if (alpos < albums.size()) {
                    List<Song> alSongs = MusicLoader.getSongsByAlbum(allSongs, albums.get(alpos));
                    playSongFromList(alSongs, 0);
                }
                break;
            case TAB_FOLDERS:
                if (openFolderName == null) {
                    int fpos = lvFolders.getSelectedItemPosition();
                    if (fpos == ListView.INVALID_POSITION && !folders.isEmpty()) fpos = 0;
                    if (fpos >= 0 && fpos < folders.size()) openFolder(folders.get(fpos));
                } else {
                    if (!currentFolderSongs.isEmpty()) {
                        int fspos = lvFolderSongs.getSelectedItemPosition();
                        if (fspos == ListView.INVALID_POSITION) fspos = 0;
                        if (fspos >= 0 && fspos < currentFolderSongs.size())
                            playSongFromList(currentFolderSongs, fspos);
                    }
                }
                break;
            case TAB_QUEUE:
                if (queueAdapter != null && serviceBound) {
                    int qpos = queueAdapter.getFocusedPosition();
                    musicService.playSongAtIndex(qpos);
                    switchToTab(TAB_NOW_PLAYING);
                }
                break;
            case TAB_FAVORITES:
                if (favAdapter == null || favSongs.isEmpty()) break;
                int fpos = favAdapter.getFocusedPosition();
                if (fpos >= 0 && fpos < favSongs.size()) playSongFromList(favSongs, fpos);
                break;
            case TAB_PLAYLISTS:
                if (openPlaylistName == null) {
                    if (playlistAdapter == null || playlistNames.isEmpty()) break;
                    int ppos = playlistAdapter.getFocusedPosition();
                    if (ppos >= 0 && ppos < playlistNames.size()) openPlaylist(playlistNames.get(ppos));
                } else {
                    if (playlistSongsAdapter == null || currentPlaylistSongs.isEmpty()) break;
                    int pspos = playlistSongsAdapter.getFocusedPosition();
                    if (pspos >= 0 && pspos < currentPlaylistSongs.size())
                        playSongFromList(currentPlaylistSongs, pspos);
                }
                break;
        }
    }

    private void toggleFavorite() {
        if (!serviceBound) return;
        Song current = musicService.getCurrentSong();
        if (current == null) return;
        prefs.toggleFavorite(current.getId());
        current.setFavorite(prefs.isFavorite(current.getId()));
        String msg = current.isFavorite() ?
                getString(R.string.added_to_favorites) : getString(R.string.removed_from_favorites);
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
        refreshFavorites();
        if (musicAdapter != null) musicAdapter.notifyDataSetChanged();
    }

    private void adjustVolume(boolean up) {
        android.media.AudioManager am = (android.media.AudioManager)
                getSystemService(Context.AUDIO_SERVICE);
        am.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC,
                up ? android.media.AudioManager.ADJUST_RAISE
                   : android.media.AudioManager.ADJUST_LOWER,
                android.media.AudioManager.FLAG_SHOW_UI);
    }

    private void openSearch() {
        Intent intent = new Intent(this, SearchActivity.class);
        startActivityForResult(intent, 100);
    }

    private static final int REQUEST_PICK_APK = 200;

    private void pickApkToInstall() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("application/vnd.android.package-archive");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(Intent.createChooser(intent, "בחר קובץ APK"), REQUEST_PICK_APK);
        } catch (Exception e) {
            Toast.makeText(this, "לא נמצא מנהל קבצים", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQUEST_PICK_APK && resultCode == RESULT_OK && data != null) {
            Uri apkUri = data.getData();
            if (apkUri != null) {
                try {
                    Intent installIntent = new Intent(Intent.ACTION_VIEW);
                    installIntent.setDataAndType(apkUri, "application/vnd.android.package-archive");
                    installIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    installIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(installIntent);
                } catch (Exception e) {
                    Toast.makeText(this, "שגיאה בהתקנת APK: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            }
            return;
        }
        if (requestCode == 100 && resultCode == RESULT_OK && data != null) {
            long songId = data.getLongExtra("song_id", -1);
            long[] resultIds = data.getLongArrayExtra("search_result_ids");
            int selectedIndex = data.getIntExtra("selected_index", -1);

            if (resultIds != null && resultIds.length > 0 && selectedIndex >= 0) {
                // בונים את התור מתוצאות החיפוש בלבד (לא מכל הספרייה),
                // ושומרים על אותם אובייקטי Song מתוך allSongs כדי לסנכרן favorites וכו'
                List<Song> searchQueue = new ArrayList<>();
                for (long id : resultIds) {
                    Song match = findSongById(allSongs, id);
                    if (match != null) searchQueue.add(match);
                }
                int newIndex = 0;
                for (int i = 0; i < searchQueue.size(); i++) {
                    if (searchQueue.get(i).getId() == songId) {
                        newIndex = i;
                        break;
                    }
                }
                if (!searchQueue.isEmpty()) {
                    playSongFromList(searchQueue, newIndex);
                    return;
                }
            }

            // נפילה לאחור: אם לא התקבלו תוצאות חיפוש (גרסת אינטנט ישנה וכד'), נשמר על ההתנהגות הקודמת
            if (songId != -1) {
                for (int i = 0; i < allSongs.size(); i++) {
                    if (allSongs.get(i).getId() == songId) {
                        playSongFromList(allSongs, i);
                        break;
                    }
                }
            }
        }
    }

    private Song findSongById(List<Song> songs, long id) {
        for (Song s : songs) {
            if (s.getId() == id) return s;
        }
        return null;
    }

    // ===================== SERVICE CALLBACKS =====================
    @Override
    public void onSongChanged(final Song song) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                updateNowPlaying(song);
                // עדכון Queue adapter — תמיד בשקט (setFocusedPosition בלי refresh)
                if (queueAdapter != null && serviceBound) {
                    int qidx = musicService.getCurrentIndex();
                    if (currentTab == TAB_QUEUE) {
                        queueAdapter.setFocusedPositionAndRefresh(qidx);
                    } else {
                        queueAdapter.setFocusedPosition(qidx);
                    }
                }
                if (song != null) {
                    // עדכון musicAdapter — refresh רק אם בטאב Music
                    if (musicAdapter != null) {
                        int idx = findSongIndexById(allSongs, song.getId());
                        if (idx >= 0) {
                            if (currentTab == TAB_MUSIC) {
                                musicAdapter.setFocusedPositionAndRefresh(idx);
                            } else {
                                musicAdapter.setFocusedPosition(idx);
                            }
                        }
                    }
                    // עדכון favAdapter — refresh רק אם בטאב Favorites
                    if (favAdapter != null) {
                        int fidx = findSongIndexById(favSongs, song.getId());
                        if (fidx >= 0) {
                            if (currentTab == TAB_FAVORITES) {
                                favAdapter.setFocusedPositionAndRefresh(fidx);
                            } else {
                                favAdapter.setFocusedPosition(fidx);
                            }
                        }
                        // אם השיר לא במועדפים — אל תשנה את הפוקוס של favAdapter
                    }
                }
            }
        });
    }

    private int findSongIndexById(List<Song> songs, long id) {
        for (int i = 0; i < songs.size(); i++) {
            if (songs.get(i).getId() == id) return i;
        }
        return -1;
    }

    @Override
    public void onPlayStateChanged(final boolean isPlaying) {
        // הוסר הצגת טקסט "מתנגן/מושהה" - מצב הנגינה מועבר ויזואלית ע"י פס ההתקדמות בלבד
    }

    /**
     * נקרא כשקובץ לא ניתן לניגון (פורמט לא נתמך ע"י המכשיר/קובץ פגום).
     * במקום שהאפליקציה תיתקע או תקרוס — מציגים הודעה ברורה וממשיכים הלאה.
     */
    @Override
    public void onPlaybackError(final Song song) {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                String title = (song != null) ? song.getTitle() : "";
                Toast.makeText(MainActivity.this,
                        "לא ניתן לנגן את \"" + title + "\" — הפורמט לא נתמך או שהקובץ פגום",
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    public void onProgress(int currentMs, int totalMs) {
        // handled by progressRunnable
    }

    private void updateNowPlaying(Song song) {
        if (song == null) return;
        tvNowTitle.setText(song.getTitle());
        tvNowArtist.setText(song.getArtist());
        tvNowAlbum.setText(song.getAlbum());
        loadAlbumArt(song);
    }

    /**
     * טוענים תמונת אלבום ברקע (thread נפרד), עם דגימה מוקטנת (inSampleSize)
     * כדי שקובץ עם תמונה מוטבעת ענקית לא יגרום ל-OutOfMemoryError וקריסה.
     * תופסים גם Throwable (לא רק Exception) כדי לתפוס גם שגיאות קיצוניות -
     * שיר בעייתי לעולם לא יפיל את האפליקציה, פשוט תוצג תמונת ברירת מחדל.
     */
    private void loadAlbumArt(final Song song) {
        if (ivNowBackground == null) return;
        final String path = song.getPath();
        final long albumId = song.getAlbumId();
        final long requestSongId = song.getId();

        ivNowBackground.setImageResource(R.drawable.default_album_art);
        ivNowBackground.setVisibility(View.VISIBLE);
        if (ivNowCoverBig != null) ivNowCoverBig.setImageResource(R.drawable.default_album_art);

        new Thread(new Runnable() {
            @Override
            public void run() {
                Bitmap albumArt = safeDecodeEmbeddedArt(path);

                if (albumArt == null) {
                    try {
                        Uri albumArtUri = Uri.parse("content://media/external/audio/albumart");
                        Uri songUri = ContentUris.withAppendedId(albumArtUri, albumId);
                        albumArt = android.provider.MediaStore.Images.Media.getBitmap(
                                getContentResolver(), songUri);
                    } catch (Throwable t) { albumArt = null; }
                }

                final Bitmap result = albumArt;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Song current = serviceBound ? musicService.getCurrentSong() : null;
                        if (current != null && current.getId() != requestSongId) return;
                        if (ivNowBackground == null) return;
                        if (result != null) {
                            ivNowBackground.setImageBitmap(result);
                            if (ivNowCoverBig != null) ivNowCoverBig.setImageBitmap(result);
                        } else {
                            ivNowBackground.setImageResource(R.drawable.default_album_art);
                            if (ivNowCoverBig != null) ivNowCoverBig.setImageResource(R.drawable.default_album_art);
                        }
                    }
                });
            }
        }, "AlbumArtLoader").start();
    }

    /**
     * מחלץ תמונת אלבום מוטבעת בקובץ בבטחה, עם דגימה מוקטנת כדי למנוע
     * קריסת זיכרון. תופס Throwable כדי לתפוס גם קבצים פגומים/פורמטים
     * לא תקינים שגורמים לחריגות ברמת ה-native.
     */
    private Bitmap safeDecodeEmbeddedArt(String path) {
        MediaMetadataRetriever retriever = null;
        try {
            retriever = new MediaMetadataRetriever();
            retriever.setDataSource(path);
            byte[] art = retriever.getEmbeddedPicture();
            if (art == null || art.length == 0) return null;

            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(art, 0, art.length, bounds);

            int targetSize = 1024;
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

    /**
     * מפענח Bitmap מתוך מערך בייטים תוך "הקטנה" (subsample) לפי גודל יעד,
     * כדי למנוע קריסת OutOfMemoryError עם תמונות עטיפה גדולות/ברזולוציה
     * גבוהה - בעיה נפוצה במיוחד במכשירים ישנים עם מעט זיכרון.
     */
    private Bitmap decodeSampledBitmapFromByteArray(byte[] data, int reqWidth, int reqHeight) {
        try {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, options);

            int sampleSize = 1;
            int halfHeight = options.outHeight / 2;
            int halfWidth = options.outWidth / 2;
            while ((halfHeight / sampleSize) >= reqHeight && (halfWidth / sampleSize) >= reqWidth) {
                sampleSize *= 2;
            }

            BitmapFactory.Options decodeOptions = new BitmapFactory.Options();
            decodeOptions.inSampleSize = sampleSize;
            return BitmapFactory.decodeByteArray(data, 0, data.length, decodeOptions);
        } catch (Throwable e) {
            return null;
        }
    }

    private void startProgressUpdater() {
        progressRunnable = new Runnable() {
            @Override
            public void run() {
                if (serviceBound && musicService != null && tvNowTime != null) {
                    int cur = musicService.getCurrentPosition();
                    int total = musicService.getDuration();
                    tvNowTime.setText(formatTime(cur) + " / " + formatTime(total));
                    if (pbNowProgress != null) {
                        if (total > 0) {
                            int progress = (int) (((long) cur * pbNowProgress.getMax()) / total);
                            pbNowProgress.setProgress(progress);
                        } else {
                            pbNowProgress.setProgress(0);
                        }
                    }
                }
                progressHandler.postDelayed(this, 1000);
            }
        };
        progressHandler.post(progressRunnable);
    }

    private String formatTime(int ms) {
        int secs = ms / 1000;
        return String.format("%d:%02d", secs / 60, secs % 60);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (musicAdapter != null) musicAdapter.notifyDataSetChanged();
        if (artistAdapter != null) artistAdapter.notifyDataSetChanged();
        if (albumAdapter != null) albumAdapter.notifyDataSetChanged();
        if (currentTab == TAB_PLAYLISTS) refreshPlaylistsTab();
    }

    // ===================== MAIN MENU (MENU KEY) =====================

    private void showMainMenu() {
        final Song selectedSong = getSelectedSong();
        final String sourcePlaylist = (currentTab == TAB_PLAYLISTS && openPlaylistName != null)
                ? openPlaylistName : null;

        final List<String> options = new ArrayList<>();
        options.add(getString(R.string.settings));
        if (selectedSong != null) {
            options.add(getString(R.string.menu_song_options) + ": " + selectedSong.getTitle());
        }
        if (currentTab == TAB_PLAYLISTS && openPlaylistName == null) {
            options.add(getString(R.string.new_playlist));
        }

        final String[] items = options.toArray(new String[0]);
        final Song songRef = selectedSong;
        final String playlistRef = sourcePlaylist;

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog)
                .setTitle(R.string.app_name)
                .setItems(items, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        String sel = items[which];
                        if (sel.equals(getString(R.string.settings))) {
                            startActivity(new Intent(MainActivity.this, SettingsActivity.class));
                        } else if (sel.startsWith(getString(R.string.menu_song_options))) {
                            if (songRef != null) showSongMenu(songRef, playlistRef);
                        } else if (sel.equals(getString(R.string.new_playlist))) {
                            promptNewPlaylistName(null);
                        }
                    }
                })
                .show();
    }

    private Song getSelectedSong() {
        switch (currentTab) {
            case TAB_MUSIC:
                if (musicAdapter != null && !allSongs.isEmpty()) {
                    int pos = musicAdapter.getFocusedPosition();
                    if (pos >= 0 && pos < allSongs.size()) return allSongs.get(pos);
                }
                break;
            case TAB_FAVORITES:
                if (favAdapter != null && !favSongs.isEmpty()) {
                    int pos = favAdapter.getFocusedPosition();
                    if (pos >= 0 && pos < favSongs.size()) return favSongs.get(pos);
                }
                break;
            case TAB_QUEUE:
                if (queueAdapter != null && serviceBound && !musicService.getQueue().isEmpty()) {
                    int pos = queueAdapter.getFocusedPosition();
                    List<Song> q = musicService.getQueue();
                    if (pos >= 0 && pos < q.size()) return q.get(pos);
                }
                break;
            case TAB_PLAYLISTS:
                if (openPlaylistName != null && playlistSongsAdapter != null
                        && !currentPlaylistSongs.isEmpty()) {
                    int pos = playlistSongsAdapter.getFocusedPosition();
                    if (pos >= 0 && pos < currentPlaylistSongs.size())
                        return currentPlaylistSongs.get(pos);
                }
                break;
            case TAB_NOW_PLAYING:
                if (serviceBound) return musicService.getCurrentSong();
                break;
        }
        return null;
    }

    // ===================== SONG CONTEXT MENU =====================

    private void showSongMenu(final Song song, final String sourcePlaylist) {
        List<String> options = new ArrayList<>();
        options.add(getString(R.string.menu_share));
        options.add(getString(R.string.menu_add_to_playlist));
        if (sourcePlaylist != null) {
            options.add(getString(R.string.menu_remove_from_playlist));
        }
        options.add(getString(R.string.menu_delete));

        final String[] items = options.toArray(new String[0]);

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog)
                .setTitle(song.getTitle())
                .setItems(items, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        String selected = items[which];
                        if (selected.equals(getString(R.string.menu_share))) {
                            shareSong(song);
                        } else if (selected.equals(getString(R.string.menu_add_to_playlist))) {
                            showAddToPlaylistDialog(song);
                        } else if (selected.equals(getString(R.string.menu_remove_from_playlist))) {
                            removeSongFromCurrentPlaylist(song);
                        } else if (selected.equals(getString(R.string.menu_delete))) {
                            confirmDeleteSong(song);
                        }
                    }
                })
                .show();
    }

    private void shareSong(Song song) {
        try {
            Uri contentUri = ContentUris.withAppendedId(
                    android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, song.getId());
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("audio/*");
            shareIntent.putExtra(Intent.EXTRA_STREAM, contentUri);
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(shareIntent, getString(R.string.share_song_title)));
        } catch (Exception e) {
            Toast.makeText(this, R.string.error_deleting_song, Toast.LENGTH_SHORT).show();
        }
    }

    private void showAddToPlaylistDialog(final Song song) {
        final List<String> names = new ArrayList<>(prefs.getPlaylistNames());
        final List<String> items = new ArrayList<>(names);
        items.add(getString(R.string.new_playlist));

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog)
                .setTitle(R.string.choose_playlist)
                .setItems(items.toArray(new String[0]), new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        if (which == names.size()) {
                            promptNewPlaylistName(song);
                        } else {
                            String playlistName = names.get(which);
                            prefs.addSongToPlaylist(playlistName, song.getId());
                            Toast.makeText(MainActivity.this, R.string.added_to_playlist, Toast.LENGTH_SHORT).show();
                            if (currentTab == TAB_PLAYLISTS) refreshPlaylistsTab();
                        }
                    }
                })
                .show();
    }

    private void promptNewPlaylistName(final Song songToAdd) {
        final EditText input = new EditText(this);
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog)
                .setTitle(R.string.new_playlist)
                .setMessage(R.string.enter_playlist_name)
                .setView(input)
                .setPositiveButton(android.R.string.ok, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        String name = input.getText().toString().trim();
                        if (!name.isEmpty()) {
                            prefs.createPlaylist(name);
                            if (songToAdd != null) {
                                prefs.addSongToPlaylist(name, songToAdd.getId());
                                Toast.makeText(MainActivity.this, R.string.added_to_playlist, Toast.LENGTH_SHORT).show();
                            } else {
                                Toast.makeText(MainActivity.this, R.string.playlist_created, Toast.LENGTH_SHORT).show();
                            }
                            if (currentTab == TAB_PLAYLISTS) refreshPlaylistsTab();
                        }
                    }
                })
                .setNegativeButton(R.string.menu_cancel, null)
                .show();
    }

    // ===================== PLAYLIST LONG-PRESS MENU =====================

    private void showPlaylistMenu(final String name) {
        String[] items = new String[]{
                getString(R.string.playlist_rename),
                getString(R.string.menu_delete)
        };

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog)
                .setTitle(name)
                .setItems(items, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        if (which == 0) {
                            promptRenamePlaylist(name);
                        } else {
                            confirmDeletePlaylist(name);
                        }
                    }
                })
                .show();
    }

    private void promptRenamePlaylist(final String oldName) {
        final EditText input = new EditText(this);
        input.setText(oldName != null ? oldName : "");
        if (oldName != null) input.setSelection(oldName.length());
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog)
                .setTitle(R.string.playlist_rename)
                .setView(input)
                .setPositiveButton(android.R.string.ok, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        String newName = input.getText().toString().trim();
                        if (!newName.isEmpty() && !newName.equals(oldName)) {
                            // העתק שירים לרשימה חדשה ומחק ישנה
                            java.util.Set<String> songIds = prefs.getPlaylistSongIds(oldName);
                            prefs.createPlaylist(newName);
                            for (String id : songIds) {
                                try {
                                    prefs.addSongToPlaylist(newName, Long.parseLong(id));
                                } catch (NumberFormatException e) { }
                            }
                            prefs.deletePlaylist(oldName);
                            Toast.makeText(MainActivity.this, R.string.playlist_renamed, Toast.LENGTH_SHORT).show();
                            refreshPlaylistsTab();
                        }
                    }
                })
                .setNegativeButton(R.string.menu_cancel, null)
                .show();
    }

    private void removeSongFromCurrentPlaylist(Song song) {
        if (openPlaylistName == null) return;
        prefs.removeSongFromPlaylist(openPlaylistName, song.getId());
        Toast.makeText(this, R.string.removed_from_playlist, Toast.LENGTH_SHORT).show();
        refreshOpenPlaylistSongs();
    }

    private void confirmDeletePlaylist(final String name) {
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog)
                .setTitle(name)
                .setMessage(R.string.delete_confirm_message)
                .setPositiveButton(R.string.yes, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        prefs.deletePlaylist(name);
                        Toast.makeText(MainActivity.this, R.string.playlist_deleted, Toast.LENGTH_SHORT).show();
                        refreshPlaylistsTab();
                    }
                })
                .setNegativeButton(R.string.no, null)
                .show();
    }

    private void confirmDeleteSong(final Song song) {
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog)
                .setTitle(R.string.delete_confirm_title)
                .setMessage(R.string.delete_confirm_message)
                .setPositiveButton(R.string.yes, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        deleteSong(song);
                    }
                })
                .setNegativeButton(R.string.no, null)
                .show();
    }

    private void deleteSong(Song song) {
        try {
            if (serviceBound && musicService.getCurrentSong() != null
                    && musicService.getCurrentSong().getId() == song.getId()) {
                musicService.playNext();
            }

            File file = new File(song.getPath());
            file.delete();

            getContentResolver().delete(
                    android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    android.provider.MediaStore.Audio.Media._ID + "=?",
                    new String[]{String.valueOf(song.getId())});

            if (prefs.isFavorite(song.getId())) {
                prefs.toggleFavorite(song.getId());
            }
            for (String pl : prefs.getPlaylistNames()) {
                prefs.removeSongFromPlaylist(pl, song.getId());
            }

            Toast.makeText(this, R.string.song_deleted, Toast.LENGTH_SHORT).show();

            loadMusic();
            refreshFavorites();
            if (currentTab == TAB_PLAYLISTS) refreshPlaylistsTab();
            if (musicAdapter != null) musicAdapter.notifyDataSetChanged();
        } catch (Exception e) {
            Toast.makeText(this, R.string.error_deleting_song, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        if (progressRunnable != null) progressHandler.removeCallbacks(progressRunnable);
        if (serviceBound) {
            unbindService(serviceConnection);
            serviceBound = false;
        }
        super.onDestroy();
    }
}