package com.musicplayer;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ListView;

public class SwipeListView extends ListView {

    public interface OnSwipeListener {
        void onSwipeRight(int position);
        void onSwipeLeft(int position);
    }

    private OnSwipeListener swipeListener;
    private float startX, startY;
    private static final int SWIPE_THRESHOLD = 100;

    public SwipeListView(Context context) { super(context); }
    public SwipeListView(Context context, AttributeSet attrs) { super(context, attrs); }

    public void setOnSwipeListener(OnSwipeListener listener) {
        this.swipeListener = listener;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getAction()) {
            case MotionEvent.ACTION_DOWN:
                startX = e.getX();
                startY = e.getY();
                break;
            case MotionEvent.ACTION_UP:
                float dx = e.getX() - startX;
                float dy = e.getY() - startY;
                if (Math.abs(dx) > SWIPE_THRESHOLD && Math.abs(dx) > Math.abs(dy) * 2) {
                    int pos = pointToPosition((int) startX, (int) startY);
                    if (pos != INVALID_POSITION && swipeListener != null) {
                        if (dx > 0) swipeListener.onSwipeRight(pos);
                        else swipeListener.onSwipeLeft(pos);
                        return true;
                    }
                }
                break;
        }
        return super.onTouchEvent(e);
    }
}