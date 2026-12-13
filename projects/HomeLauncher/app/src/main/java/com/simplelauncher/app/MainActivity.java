package com.simplelauncher.app;

import android.os.Bundle;
import android.os.Handler;
import android.app.Activity;
import android.support.v4.view.ViewPager;
import android.text.format.DateFormat;
import android.widget.TextView;

import java.util.Date;

public class MainActivity extends Activity {

    private TextView tvClock;
    private TextView tvPageIndicator;
    private ViewPager pager;
    private HomePagerAdapter adapter;
    private Handler handler = new Handler();
    private Runnable clockUpdater;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvClock = (TextView) findViewById(R.id.tv_clock);
        tvPageIndicator = (TextView) findViewById(R.id.tv_page_indicator);
        pager = (ViewPager) findViewById(R.id.home_pager);

        adapter = new HomePagerAdapter(this);
        pager.setAdapter(adapter);
        updatePageIndicator(0);

        pager.setOnPageChangeListener(new ViewPager.OnPageChangeListener() {
            @Override public void onPageScrolled(int position, float positionOffset, int positionOffsetPixels) { }
            @Override public void onPageSelected(int position) { updatePageIndicator(position); }
            @Override public void onPageScrollStateChanged(int state) { }
        });

        clockUpdater = new Runnable() {
            @Override public void run() {
                tvClock.setText(DateFormat.format("HH:mm", new Date()));
                handler.postDelayed(clockUpdater, 30000);
            }
        };
    }

    private void updatePageIndicator(int position) {
        tvPageIndicator.setText((position + 1) + "/" + Math.max(1, adapter.getPageCount()));
    }

    @Override
    protected void onResume() {
        super.onResume();
        clockUpdater.run();
        // Re-read enabled widgets in case the user changed them in Settings
        adapter.rebuild();
        updatePageIndicator(pager.getCurrentItem());
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(clockUpdater);
    }

    // Block the back button so the launcher behaves like a device home screen
    @Override
    public void onBackPressed() {
        // do nothing - this is a home screen replacement
    }
}