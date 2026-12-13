package com.simple.contacts;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.LoaderManager;
import android.content.ContentUris;
import android.content.CursorLoader;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.Loader;
import android.database.Cursor;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.CallLog;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import androidx.viewpager.widget.PagerAdapter;
import androidx.viewpager.widget.ViewPager;

import java.util.ArrayList;

public class CallLogActivity extends Activity implements LoaderManager.LoaderCallbacks<Cursor> {
    private static final int ACT_ADD = 3;
    private static final int ACT_CALL = 0;
    private static final int ACT_DELETE = 4;
    private static final int ACT_OPEN = 2;
    private static final int ACT_SMS = 1;
    private static final int[] FILTERS = {0, 3, 1, 2, 5};
    private static final int N = 5;
    private static final int PRIMARY = 0xFF1F4E79;

    private TextView categoryBar;
    private LayoutInflater inflater;
    private ViewPager pager;
    private String[] titles;
    private HorizontalScrollView chipScroll;
    private final TextView[] chips = new TextView[N];
    private final CallLogAdapter[] adapters = new CallLogAdapter[N];
    private final ListView[] lists = new ListView[N];

    private int dp(float v) {
        return (int) (getResources().getDisplayMetrics().density * v + 0.5f);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_call_log);
        Anim.pressAll(findViewById(android.R.id.content));
        inflater = LayoutInflater.from(this);
        pager = (ViewPager) findViewById(R.id.pager);
        titles = getResources().getStringArray(R.array.call_log_tabs);
        categoryBar = (TextView) findViewById(R.id.category_bar);
        categoryBar.setText(getTitle());
        categoryBar.setTextSize(20f);
        categoryBar.setPadding(0, dp(12f), 0, dp(12f));
        buildChips();
        for (int i = 0; i < N; i++) {
            adapters[i] = new CallLogAdapter(this);
            getLoaderManager().initLoader(i, null, this);
        }
        pager.setAdapter(new Pages());
        pager.setOffscreenPageLimit(N);
        pager.addOnPageChangeListener(new ViewPager.SimpleOnPageChangeListener() {
            @Override
            public void onPageSelected(int position) {
                selectTab(position);
            }
        });
        pager.setCurrentItem(0, false);
        selectTab(0);
    }

    /** Tab chips under the title; they follow the swipe and can be tapped. */
    private void buildChips() {
        chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.setBackgroundColor(0xFFFFFFFF);
        chipScroll.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setPadding(dp(8f), dp(8f), dp(8f), dp(8f));
        for (int i = 0; i < N; i++) {
            TextView t = new TextView(this);
            t.setText(titles[i]);
            t.setTextSize(16f);
            t.setTypeface(null, 1);
            t.setGravity(17);
            t.setSingleLine(true);
            t.setPadding(dp(16f), dp(8f), dp(16f), dp(8f));
            final int idx = i;
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    pager.setCurrentItem(idx, true);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(dp(4f), 0, dp(4f), 0);
            strip.addView(t, lp);
            chips[i] = t;
        }
        chipScroll.addView(strip);
        ViewGroup parent = (ViewGroup) categoryBar.getParent();
        parent.addView(chipScroll, parent.indexOfChild(categoryBar) + 1, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void selectTab(int position) {
        for (int i = 0; i < N; i++) {
            boolean on = (i == position);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(20f));
            bg.setColor(on ? PRIMARY : 0xFFE9EDF2);
            chips[i].setBackground(bg);
            chips[i].setTextColor(on ? 0xFFFFFFFF : 0xFF3C4A5A);
        }
        final TextView sel = chips[position];
        chipScroll.post(new Runnable() {
            @Override
            public void run() {
                chipScroll.smoothScrollTo(Math.max(0, sel.getLeft() - dp(60f)), 0);
            }
        });
    }

    private View createLog(ViewGroup container, int index) {
        View v = inflater.inflate(R.layout.page_log, container, false);
        v.setBackgroundColor(0xFFF2F4F7);
        ListView list = (ListView) v.findViewById(R.id.list);
        list.setAdapter(adapters[index]);
        list.setEmptyView(v.findViewById(R.id.empty));
        list.setDivider(new ColorDrawable(0));
        list.setDividerHeight(dp(8f));
        list.setPadding(dp(10f), dp(10f), dp(10f), dp(10f));
        list.setClipToPadding(false);
        lists[index] = list;
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                Cursor c = (Cursor) parent.getItemAtPosition(position);
                String n = c.getString(1);
                if (CallLogAdapter.isHidden(n)) {
                    showOptions(c);
                } else {
                    Actions.call(CallLogActivity.this, n, null);
                }
            }
        });
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                showOptions((Cursor) parent.getItemAtPosition(position));
                return true;
            }
        });
        return v;
    }

    private class Pages extends PagerAdapter {
        @Override
        public int getCount() {
            return N;
        }

        @Override
        public boolean isViewFromObject(View view, Object object) {
            return view == object;
        }

        @Override
        public Object instantiateItem(ViewGroup container, int position) {
            View v = createLog(container, position);
            container.addView(v);
            return v;
        }

        @Override
        public void destroyItem(ViewGroup container, int position, Object object) {
            container.removeView((View) object);
        }
    }

    private void showOptions(Cursor c) {
        final long rowId = c.getLong(0);
        final String num = c.getString(1);
        boolean hidden = CallLogAdapter.isHidden(num);
        final ContactLookup.Info info = hidden ? ContactLookup.NONE : ContactLookup.find(this, num);
        ArrayList<String> labels = new ArrayList<String>();
        final ArrayList<Integer> actions = new ArrayList<Integer>();
        if (!hidden) {
            labels.add(getString(R.string.act_call));
            actions.add(ACT_CALL);
            labels.add(getString(R.string.act_sms));
            actions.add(ACT_SMS);
            if (info.id > 0) {
                labels.add(getString(R.string.act_open));
                actions.add(ACT_OPEN);
            } else {
                labels.add(getString(R.string.act_add));
                actions.add(ACT_ADD);
            }
        }
        labels.add(getString(R.string.act_delete));
        actions.add(ACT_DELETE);
        new AlertDialog.Builder(this).setItems(labels.toArray(new String[labels.size()]),
                new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        switch (actions.get(which)) {
                            case ACT_CALL:
                                Actions.call(CallLogActivity.this, num, null);
                                return;
                            case ACT_SMS:
                                Actions.sms(CallLogActivity.this, num);
                                return;
                            case ACT_OPEN:
                                Intent open = new Intent(CallLogActivity.this, ContactActivity.class);
                                open.setData(ContentUris.withAppendedId(LocalContacts.CONTACTS_URI, info.id));
                                startActivity(open);
                                return;
                            case ACT_ADD:
                                Intent add = new Intent(CallLogActivity.this, EditContactActivity.class);
                                add.putExtra("phone", num);
                                startActivity(add);
                                return;
                            case ACT_DELETE:
                                getContentResolver().delete(CallLog.Calls.CONTENT_URI, "_id=?",
                                        new String[]{String.valueOf(rowId)});
                                return;
                            default:
                                return;
                        }
                    }
                }).show();
    }

    private static String digitFor(int keyCode) {
        if (keyCode >= 7 && keyCode <= 16) return String.valueOf((char) ((keyCode - 7) + 48));
        if (keyCode == 17) return "*";
        if (keyCode == 18) return "#";
        return null;
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == 5) {
            int index = pager.getCurrentItem();
            ListView list = lists[index];
            if (list != null) {
                int p = list.getSelectedItemPosition();
                if (p >= 0) {
                    Cursor c = (Cursor) list.getItemAtPosition(p);
                    String n = c.getString(1);
                    if (!CallLogAdapter.isHidden(n)) Actions.call(this, n, null);
                }
            }
            return true;
        }
        if (keyCode == 82) {
            int index = pager.getCurrentItem();
            ListView list = lists[index];
            if (list != null) {
                int p = list.getSelectedItemPosition();
                if (p >= 0) {
                    showOptions((Cursor) list.getItemAtPosition(p));
                    return true;
                }
            }
        }
        String digit = digitFor(keyCode);
        if (digit != null) {
            Intent i = new Intent(this, DialerActivity.class);
            i.setData(Uri.fromParts("tel", digit, null));
            startActivity(i);
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onResume() {
        super.onResume();
        ContactLookup.clear();
        for (CallLogAdapter a : adapters) {
            if (a != null) a.notifyDataSetChanged();
        }
    }

    @Override
    public Loader<Cursor> onCreateLoader(int id, Bundle args) {
        String selection = FILTERS[id] == 0 ? null : "type=" + FILTERS[id];
        return new CursorLoader(this, CallLog.Calls.CONTENT_URI, CallLogAdapter.PROJECTION,
                selection, null, "date DESC LIMIT 200");
    }

    @Override
    public void onLoadFinished(Loader<Cursor> loader, Cursor data) {
        adapters[loader.getId()].swapCursor(data);
    }

    @Override
    public void onLoaderReset(Loader<Cursor> loader) {
        adapters[loader.getId()].swapCursor(null);
    }
}