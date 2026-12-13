package com.keyplayer.app.ui.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import com.keyplayer.app.ui.Theme;

/** אייקוני קו פשוטים שמצוירים בקוד (אין vector drawable ב-API 19). רשת 24x24. */
public class IconView extends View {
    public static final int QUEUE = 0, NOW = 1, FOLDER = 2, ALBUM = 3, ARTIST = 4,
            GENRE = 5, PLAYLIST = 6, SEARCH = 7, MORE = 8;

    private final int type;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    public IconView(Context c, int type) {
        super(c);
        this.type = type;
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(Theme.text);
    }

    public void setColor(int color) {
        p.setColor(color);
        invalidate();
    }

    private void poly(Canvas cv, boolean close, float... xy) {
        path.reset();
        path.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) path.lineTo(xy[i], xy[i + 1]);
        if (close) path.close();
        cv.drawPath(path, p);
    }

    @Override
    protected void onDraw(Canvas cv) {
        float s = Math.min(getWidth(), getHeight()) / 24f;
        cv.save();
        cv.translate((getWidth() - 24 * s) / 2f, (getHeight() - 24 * s) / 2f);
        cv.scale(s, s);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2f);

        switch (type) {
            case QUEUE:
                cv.drawLine(4, 6, 20, 6, p);
                cv.drawLine(4, 12, 12, 12, p);
                cv.drawLine(4, 18, 12, 18, p);
                poly(cv, true, 15, 11, 21, 15.5f, 15, 20);
                break;
            case NOW:
                cv.drawCircle(12, 12, 9, p);
                poly(cv, true, 10, 8, 16, 12, 10, 16);
                break;
            case FOLDER:
                poly(cv, true, 3, 6, 9, 6, 11, 9, 21, 9, 21, 19, 3, 19);
                break;
            case ALBUM:
                cv.drawCircle(12, 12, 9, p);
                cv.drawCircle(12, 12, 2.5f, p);
                break;
            case ARTIST:
                cv.drawCircle(12, 8, 4, p);
                path.reset();
                path.moveTo(4, 21);
                path.quadTo(4, 14, 12, 14);
                path.quadTo(20, 14, 20, 21);
                cv.drawPath(path, p);
                break;
            case GENRE:
                cv.drawLine(11, 18, 11, 5, p);
                cv.drawLine(19, 16, 19, 3, p);
                cv.drawLine(11, 5, 19, 3, p);
                cv.drawCircle(8, 18, 3, p);
                cv.drawCircle(16, 16, 3, p);
                break;
            case PLAYLIST:
                cv.drawLine(3, 6, 16, 6, p);
                cv.drawLine(3, 12, 16, 12, p);
                cv.drawLine(3, 18, 10, 18, p);
                cv.drawCircle(16, 18, 2.5f, p);
                cv.drawLine(18.5f, 18, 18.5f, 9, p);
                break;
            case SEARCH:
                cv.drawCircle(10, 10, 6.5f, p);
                cv.drawLine(15, 15, 21, 21, p);
                break;
            case MORE:
                p.setStyle(Paint.Style.FILL);
                cv.drawCircle(12, 5, 2, p);
                cv.drawCircle(12, 12, 2, p);
                cv.drawCircle(12, 19, 2, p);
                break;
            default:
                break;
        }
        cv.restore();
    }
}