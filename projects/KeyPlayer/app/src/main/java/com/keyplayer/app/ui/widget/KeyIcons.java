package com.keyplayer.app.ui.widget;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/**
 * אייקוני קו של פעולות המקשים (שלב 4). רשת 24x24, מצוירים בקוד כי אין vector drawable ב-API 19.
 * הצבע והעובי נקבעים ב-Paint שמגיע מבחוץ.
 */
public final class KeyIcons {
    public static final int STAR = 0, VOL_UP = 1, ADD_LIST = 2, PREV = 3, PLAY = 4, PAUSE = 5,
            NEXT = 6, REWIND = 7, VOL_DOWN = 8, FORWARD = 9, SEARCH = 10, SELECT = 11, PLAYER = 12;

    private static final Path PATH = new Path();

    private KeyIcons() {}

    private static void poly(Canvas cv, Paint p, boolean close, float... xy) {
        PATH.reset();
        PATH.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) PATH.lineTo(xy[i], xy[i + 1]);
        if (close) PATH.close();
        cv.drawPath(PATH, p);
    }

    private static void speaker(Canvas cv, Paint p) {
        poly(cv, p, true, 3, 9, 7, 9, 12, 5, 12, 19, 7, 15, 3, 15);
    }

    /** מצייר אייקון בתוך ריבוע 24x24 (הקורא כבר הזיז וקנה מידה). */
    public static void draw(Canvas cv, int type, Paint p) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        switch (type) {
            case STAR:
                poly(cv, p, true, 12, 3, 14.6f, 9, 21, 9.5f, 16.2f, 13.8f, 17.7f, 20.2f,
                        12, 16.9f, 6.3f, 20.2f, 7.8f, 13.8f, 3, 9.5f, 9.4f, 9);
                break;
            case VOL_UP:
                speaker(cv, p);
                cv.drawLine(16, 12, 22, 12, p);
                cv.drawLine(19, 9, 19, 15, p);
                break;
            case VOL_DOWN:
                speaker(cv, p);
                cv.drawLine(16, 12, 22, 12, p);
                break;
            case ADD_LIST:
                cv.drawLine(3, 6, 15, 6, p);
                cv.drawLine(3, 12, 11, 12, p);
                cv.drawLine(3, 18, 11, 18, p);
                cv.drawLine(18, 11, 18, 21, p);
                cv.drawLine(13, 16, 23, 16, p);
                break;
            case PREV:
                cv.drawLine(6, 5, 6, 19, p);
                poly(cv, p, true, 19, 5, 9, 12, 19, 19);
                break;
            case NEXT:
                cv.drawLine(18, 5, 18, 19, p);
                poly(cv, p, true, 5, 5, 15, 12, 5, 19);
                break;
            case PLAY:
                poly(cv, p, true, 7, 4, 19, 12, 7, 20);
                break;
            case PAUSE:
                cv.drawLine(8, 5, 8, 19, p);
                cv.drawLine(16, 5, 16, 19, p);
                break;
            case REWIND:
                poly(cv, p, true, 12, 5, 3, 12, 12, 19);
                poly(cv, p, true, 21, 5, 12, 12, 21, 19);
                break;
            case FORWARD:
                poly(cv, p, true, 12, 5, 21, 12, 12, 19);
                poly(cv, p, true, 3, 5, 12, 12, 3, 19);
                break;
            case SEARCH:
                cv.drawCircle(10, 10, 6.5f, p);
                cv.drawLine(15, 15, 21, 21, p);
                break;
            case SELECT:
                poly(cv, p, true, 4, 4, 20, 4, 20, 20, 4, 20);
                poly(cv, p, false, 8, 12, 11, 15.5f, 16.5f, 8.5f);
                break;
            case PLAYER:
                cv.drawCircle(12, 12, 9, p);
                poly(cv, p, true, 10, 8, 16, 12, 10, 16);
                break;
            default:
                break;
        }
    }
}
