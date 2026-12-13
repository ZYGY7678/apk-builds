package com.keyplayer.app.data;

/**
 * שלב 7: אלבום אחד (לפי שם + album_id, כמו שהסריקה מפרידה). sampleId/samplePath = שיר מייצג של האלבום,
 * בשביל טעינת תמונת האלבום (AlbumArt עובד לפי Song). artist = אמן האלבום (או האמן שמולו מציגים אותו).
 */
public final class AlbumInfo {
    public String name = "", artist = "", samplePath = "";
    public boolean various;
    public long albumId, sampleId;
    public int songCount, year;
    public long duration;

    public String displayName() { return name.length() > 0 ? name : "אלבום לא ידוע"; }

    public String displayArtist() {
        if (various) return "אמנים שונים";
        return artist.length() > 0 ? artist : "אמן לא ידוע";
    }

    /** שיר מייצג להצגת תמונה. id אמיתי של שיר באלבום, אז מפתח המטמון ייחודי לאלבום. */
    public Song sampleSong() {
        String folder = "";
        int i = samplePath.lastIndexOf('/');
        if (i > 0) folder = samplePath.substring(0, i);
        return new Song(sampleId, samplePath, folder, "", "", "", name, albumId, "", "", 0, 0, 0);
    }

    public boolean sameAs(AlbumInfo o) {
        return o != null && albumId == o.albumId && name.equals(o.name);
    }
}