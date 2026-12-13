package com.bustimes.app;

import android.content.Context;
import android.content.SharedPreferences;

/** Persistent settings and the favourites list. */
public final class Prefs {
    public static final int FAV_STATION = 0, FAV_LINE = 1, FAV_PLACE = 2, MAX_FAVS = 60;

    private final SharedPreferences sp;

    public String url = "";
    public String mapUrl = "";
    public int maxTransfers = 2;
    public int maxWalk = 700;
    public boolean english;

    public boolean myKnown;
    public int myLat, myLon;
    public String myName = "";

    public int favN;
    public final int[] favKind = new int[MAX_FAVS];
    public final int[] favA = new int[MAX_FAVS];
    public final int[] favLat = new int[MAX_FAVS];
    public final int[] favLon = new int[MAX_FAVS];
    public final String[] favName = new String[MAX_FAVS];

    public Prefs(Context c) {
        sp = c.getSharedPreferences("bus", Context.MODE_PRIVATE);
        load();
    }

    private void load() {
        url = sp.getString("url", "");
        mapUrl = sp.getString("mapUrl", "");
        maxTransfers = Math.max(0, Math.min(2, sp.getInt("maxTransfers", 2)));
        maxWalk = sp.getInt("maxWalk", 700);
        english = sp.getBoolean("english", false);
        myKnown = sp.getBoolean("myKnown", false);
        myLat = sp.getInt("myLat", 0);
        myLon = sp.getInt("myLon", 0);
        myName = sp.getString("myName", "");
        favN = 0;
        String s = sp.getString("favs", "");
        if (s.length() > 0) {
            String[] recs = s.split("\n");
            for (int i = 0; i < recs.length && favN < MAX_FAVS; i++) {
                String[] f = recs[i].split("\t", 5);
                if (f.length < 5) continue;
                try {
                    favKind[favN] = Integer.parseInt(f[0]);
                    favA[favN] = Integer.parseInt(f[1]);
                    favLat[favN] = Integer.parseInt(f[2]);
                    favLon[favN] = Integer.parseInt(f[3]);
                    favName[favN] = f[4];
                    favN++;
                } catch (NumberFormatException e) {
                    // skip a damaged record
                }
            }
        }
    }

    public void save() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < favN; i++) {
            if (i > 0) b.append('\n');
            b.append(favKind[i]).append('\t').append(favA[i]).append('\t').append(favLat[i]).append('\t')
                    .append(favLon[i]).append('\t').append(favName[i].replace('\n', ' ').replace('\t', ' '));
        }
        sp.edit().putString("url", url).putString("mapUrl", mapUrl).putInt("maxTransfers", maxTransfers)
                .putInt("maxWalk", maxWalk).putBoolean("english", english).putBoolean("myKnown", myKnown)
                .putInt("myLat", myLat).putInt("myLon", myLon).putString("myName", myName)
                .putString("favs", b.toString()).commit();
    }

    public int favIndex(int kind, int a, int lat, int lon) {
        for (int i = 0; i < favN; i++) {
            if (favKind[i] != kind) continue;
            if (kind == FAV_PLACE) {
                if (favLat[i] == lat && favLon[i] == lon) return i;
            } else if (favA[i] == a) {
                return i;
            }
        }
        return -1;
    }

    /** Adds or removes a favourite. Returns true if it was added, false if removed or the list is full. */
    public boolean toggleFav(int kind, int a, int lat, int lon, String name) {
        int i = favIndex(kind, a, lat, lon);
        if (i >= 0) {
            for (int k = i; k + 1 < favN; k++) {
                favKind[k] = favKind[k + 1];
                favA[k] = favA[k + 1];
                favLat[k] = favLat[k + 1];
                favLon[k] = favLon[k + 1];
                favName[k] = favName[k + 1];
            }
            favN--;
            save();
            return false;
        }
        if (favN >= MAX_FAVS) return false;
        favKind[favN] = kind;
        favA[favN] = a;
        favLat[favN] = lat;
        favLon[favN] = lon;
        favName[favN] = name;
        favN++;
        save();
        return true;
    }

    public void setMy(String name, int lat, int lon) {
        myName = name;
        myLat = lat;
        myLon = lon;
        myKnown = true;
    }
}