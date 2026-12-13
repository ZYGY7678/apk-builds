package com.example.navmaps;

import org.mapsforge.core.model.LatLong;
import org.mapsforge.core.model.Tag;
import org.mapsforge.core.model.Tile;
import org.mapsforge.map.datastore.MapReadResult;
import org.mapsforge.map.datastore.Way;
import org.mapsforge.map.reader.MapFile;
import org.mapsforge.map.reader.header.MapFileInfo;

import java.io.File;
import java.util.List;

/** מקור הכבישים של OfflineRouter: קורא את הדרכים (highway) מקובץ מפה של Mapsforge. */
public final class OfflineMapRoads implements OfflineRouter.RoadSource {
    private final MapFile mf;
    private final int zMin, zMax, ts;

    public OfflineMapRoads(File f) {
        mf = new MapFile(f, "he");
        MapFileInfo info = mf.getMapFileInfo();
        zMin = info.zoomLevelMin;
        zMax = info.zoomLevelMax;
        ts = info.tilePixelSize > 0 ? info.tilePixelSize : 256;
    }

    public int minZoom() { return zMin; }
    public int maxZoom() { return zMax; }

    public void close() {
        try { mf.close(); } catch (Throwable ignored) {}
    }

    private static java.lang.reflect.Method rangeMethod;
    private static boolean rangeTried;

    /** קריאת טווח אריחים בזום גבוה (קיים רק בחלק מהגרסאות - לכן דרך reflection, כמו ב-MapSearch). */
    private MapReadResult readRange(Tile ul, Tile lr) {
        try {
            if (!rangeTried) {
                rangeTried = true;
                try { rangeMethod = MapFile.class.getMethod("readMapData", Tile.class, Tile.class); }
                catch (Throwable t) { rangeMethod = null; }
            }
            if (rangeMethod == null) return null;
            return (MapReadResult) rangeMethod.invoke(mf, ul, lr);
        } catch (Throwable t) { return null; }
    }

    public void readTile(int x, int y, int z, int queryZ, List<OfflineRouter.RawWay> out) {
        MapReadResult res = null;
        if (queryZ > z) {
            int sh = queryZ - z, n = 1 << sh;
            res = readRange(new Tile(x << sh, y << sh, (byte) queryZ, ts),
                    new Tile((x << sh) + n - 1, (y << sh) + n - 1, (byte) queryZ, ts));
        }
        if (res == null) res = mf.readMapData(new Tile(x, y, (byte) z, ts));
        if (res == null || res.ways == null) return;
        for (Way w : res.ways) {
            if (w.latLongs == null || w.latLongs.length == 0 || w.tags == null) continue;
            LatLong[] pts = w.latLongs[0];
            if (pts == null || pts.length < 2) continue;
            OfflineRouter.RawWay r = new OfflineRouter.RawWay();
            for (Tag t : w.tags) {
                String k = t.key, v = t.value;
                if (k == null || v == null) continue;
                if (k.equals("highway")) r.highway = v;
                else if (k.equals("name")) r.name = v;
                else if (k.equals("ref")) r.ref = v;
                else if (k.equals("oneway")) r.oneway = v;
                else if (k.equals("junction")) r.junction = v;
                else if (k.equals("maxspeed")) r.maxspeed = v;
                else if (k.equals("access")) r.access = v;
                else if (k.equals("motor_vehicle")) r.motorVehicle = v;
                else if (k.equals("bicycle")) r.bicycle = v;
                else if (k.equals("foot")) r.foot = v;
                else if (k.equals("bridge")) r.bridge = !v.equals("no");
                else if (k.equals("tunnel")) r.tunnel = !v.equals("no");
                else if (k.equals("area")) r.area = v.equals("yes");
            }
            if (r.highway == null) continue;
            r.lat = new double[pts.length];
            r.lon = new double[pts.length];
            for (int i = 0; i < pts.length; i++) { r.lat[i] = pts[i].latitude; r.lon[i] = pts[i].longitude; }
            out.add(r);
        }
    }
}
