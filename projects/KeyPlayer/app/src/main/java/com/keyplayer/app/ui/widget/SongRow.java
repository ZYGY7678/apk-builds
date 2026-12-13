package com.keyplayer.app.ui.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.keyplayer.app.data.Song;
import com.keyplayer.app.ui.Theme;
import com.keyplayer.app.util.AlbumArt;
import com.keyplayer.app.util.Dp;
import com.keyplayer.app.util.Fmt;

/**
 * שורת שיר אחידה (שלב 5): תמונה (אופציונלית), שם, אמן · אלבום, משך ו-⋯.
 * הרקע שקוף: מסגרת הפוקוס נצבעת מאחורי השורה על ידי ה-selector של ה-ListView (ראו SongListView).
 * שיר שמתנגן כרגע מודגש בצבע ההדגשה. כל המסכים בשלבים הבאים משתמשים בשורה הזו.
 */
public class SongRow extends LinearLayout {
    private static final int THUMB_DP = 36;

    private final ImageView thumb;
    private final TextView title, sub, dur;
    private long songId = -1;

    public SongRow(Context c) {
        super(c);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setMinimumHeight(Dp.px(50));
        setPadding(Dp.px(8), Dp.px(5), Dp.px(8), Dp.px(5));

        thumb = new ImageView(c);
        thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumb.setBackground(Theme.round(Theme.surface, 8));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(Dp.px(THUMB_DP), Dp.px(THUMB_DP));
        tp.setMarginEnd(Dp.px(8));
        addView(thumb, tp);

        LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(VERTICAL);
        title = line(c, Theme.text, 14);
        sub = line(c, Theme.dim, 11);
        texts.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        texts.addView(sub, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        dur = new TextView(c);
        dur.setTextColor(Theme.dim);
        dur.setTextSize(11);
        dur.setSingleLine(true);
        dur.setTextDirection(View.TEXT_DIRECTION_LTR);
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dp.setMarginStart(Dp.px(6));
        addView(dur, dp);

        TextView more = new TextView(c);
        more.setText("\u22EF");
        more.setTextColor(Theme.dim);
        more.setTextSize(16);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mp.setMarginStart(Dp.px(6));
        addView(more, mp);
    }

    private TextView line(Context c, int color, float sp) {
        TextView t = new TextView(c);
        t.setTextColor(color);
        t.setTextSize(sp);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setGravity(Gravity.START);
        return t;
    }

    public void bind(Song s, boolean playing, boolean showArt) {
        songId = s.id;
        title.setText(s.displayTitle());
        title.setTextColor(playing ? Theme.accent : Theme.text);
        title.setTypeface(playing ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        sub.setText(s.displayArtist() + " \u00B7 " + s.displayAlbum());
        dur.setText(Fmt.duration(s.durationMs));
        if (showArt) {
            thumb.setVisibility(View.VISIBLE);
            thumb.setImageBitmap(null);
            AlbumArt.load(getContext(), s, Dp.px(THUMB_DP), new AlbumArt.Callback() {
                @Override public void done(long id, Bitmap bitmap) {
                    if (id == songId && bitmap != null) thumb.setImageBitmap(bitmap);
                }
            });
        } else {
            thumb.setVisibility(View.GONE);
        }
    }
}