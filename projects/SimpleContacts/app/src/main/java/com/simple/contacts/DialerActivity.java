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
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.net.Uri;
import android.os.Bundle;
import android.provider.CallLog;
import android.provider.ContactsContract;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.ContactsContract.Contacts;
import android.telephony.PhoneNumberUtils;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.viewpager.widget.PagerAdapter;
import androidx.viewpager.widget.ViewPager;

import java.util.ArrayList;

/**
 * חייגן: מקלדת + יומן שיחות בלשוניות (הכל / לא נענו / התקבלו / חויגו / נדחו).
 * סדר הלשוניות הלוגי הוא מימין לשמאל; ה-ViewPager עצמו הפוך (LTR), ולכן
 * position = N - 1 - index.
 */
public class DialerActivity extends Activity implements LoaderManager.LoaderCallbacks<Cursor> {

    private static final int N = 6; // 0 מקלדת, 1 הכל, 2 לא נענו, 3 התקבלו, 4 חויגו, 5 נדחו
    private static final int[] TYPE_FILTER = {
            0, 0, CallLog.Calls.MISSED_TYPE, CallLog.Calls.INCOMING_TYPE,
            CallLog.Calls.OUTGOING_TYPE, CallLogAdapter.TYPE_REJECTED
    };

    private static final int ACT_CALL = 0, ACT_SMS = 1, ACT_OPEN = 2, ACT_ADD = 3, ACT_DELETE = 4;

    private LayoutInflater inflater;
    private ViewPager pager;
    private HorizontalScrollView tabsScroll;
    private LinearLayout tabs;
    private final TextView[] tabViews = new TextView[N];
    private final CallLogAdapter[] adapters = new CallLogAdapter[N];
    private final ListView[] lists = new ListView[N];

    private final StringBuilder number = new StringBuilder();
    private TextView display;
    private TextView suggestion;
    private String suggestionNumber;
    private ToneGenerator tone;

    private static int pos(int index) {
        return N - 1 - index;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dialer);
        Nav.bind(this, Nav.DIALER);
        inflater = LayoutInflater.from(this);

        Uri data = getIntent().getData();
        if (data != null && "tel".equals(data.getScheme())) {
            String n = Uri.decode(data.getSchemeSpecificPart());
            if (n != null) number.append(n);
        }

        pager = (ViewPager) findViewById(R.id.pager);
        tabsScroll = (HorizontalScrollView) findViewById(R.id.tabs_scroll);
        tabs = (LinearLayout) findViewById(R.id.tabs);

        String[] titles = getResources().getStringArray(R.array.dialer_tabs);
        for (int p = 0; p < N; p++) {
            final int position = p;
            int index = N - 1 - p;
            TextView t = (TextView) inflater.inflate(R.layout.item_tab, tabs, false);
            t.setText(titles[index]);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { pager.setCurrentItem(position); }
            });
            t.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean hasFocus) {
                    if (hasFocus && !v.isInTouchMode()) pager.setCurrentItem(position);
                }
            });
            tabViews[index] = t;
            tabs.addView(t);
        }

        for (int i = 1; i < N; i++) {
            adapters[i] = new CallLogAdapter(this);
            getLoaderManager().initLoader(i, null, this);
        }

        pager.setAdapter(new Pages());
        pager.setOffscreenPageLimit(N);
        pager.addOnPageChangeListener(new ViewPager.SimpleOnPageChangeListener() {
            @Override public void onPageSelected(int position) { selectTab(position); }
        });
        pager.setCurrentItem(pos(0), false);
        selectTab(pos(0));

        pager.post(new Runnable() {
            @Override public void run() {
                View five = findViewById(R.id.key_5);
                if (five != null) five.requestFocus();
            }
        });
    }

    private void selectTab(int position) {
        for (int i = 0; i < N; i++) tabViews[i].setSelected(pos(i) == position);
        final TextView t = tabViews[N - 1 - position];
        tabsScroll.post(new Runnable() {
            @Override public void run() {
                int x = t.getLeft() - (tabsScroll.getWidth() - t.getWidth()) / 2;
                tabsScroll.smoothScrollTo(Math.max(0, x), 0);
            }
        });
    }

    private int currentIndex() {
        return N - 1 - pager.getCurrentItem();
    }

    // ---------------- Pager ----------------
    private class Pages extends PagerAdapter {
        @Override public int getCount() { return N; }
        @Override public boolean isViewFromObject(View view, Object object) { return view == object; }

        @Override
        public Object instantiateItem(ViewGroup container, int position) {
            int index = N - 1 - position;
            View v = index == 0 ? createKeypad(container) : createLog(container, index);
            container.addView(v);
            return v;
        }

        @Override
        public void destroyItem(ViewGroup container, int position, Object object) {
            container.removeView((View) object);
        }
    }

    private View createLog(ViewGroup container, final int index) {
        View v = inflater.inflate(R.layout.page_log, container, false);
        ListView list = (ListView) v.findViewById(R.id.list);
        list.setAdapter(adapters[index]);
        list.setEmptyView(v.findViewById(R.id.empty));
        lists[index] = list;

        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                Cursor c = (Cursor) parent.getItemAtPosition(position);
                String n = c.getString(CallLogAdapter.NUMBER);
                if (CallLogAdapter.isHidden(n)) showOptions(c);
                else Actions.call(DialerActivity.this, n, null);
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

    private View createKeypad(ViewGroup container) {
        View v = inflater.inflate(R.layout.page_keypad, container, false);
        display = (TextView) v.findViewById(R.id.display);
        suggestion = (TextView) v.findViewById(R.id.suggestion);

        int[] ids = { R.id.key_1, R.id.key_2, R.id.key_3, R.id.key_4, R.id.key_5, R.id.key_6,
                R.id.key_7, R.id.key_8, R.id.key_9, R.id.key_star, R.id.key_0, R.id.key_pound };
        String[] vals = { "1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "0", "#" };
        for (int i = 0; i < ids.length; i++) {
            TextView k = (TextView) v.findViewById(ids[i]);
            final String val = vals[i];
            k.setText(val);
            k.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) { press(val); }
            });
            if (val.equals("0")) {
                k.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override public boolean onLongClick(View view) { append("+"); return true; }
                });
            }
        }

        View back = v.findViewById(R.id.btn_back);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { backspace(); }
        });
        back.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View view) { clearNumber(); return true; }
        });
        v.findViewById(R.id.btn_call).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { dialTyped(); }
        });
        suggestion.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                if (suggestionNumber != null) {
                    number.setLength(0);
                    number.append(PhoneNumberUtils.stripSeparators(suggestionNumber));
                    updateDisplay();
                }
            }
        });
        updateDisplay();
        return v;
    }

    // ---------------- Keypad logic ----------------
    private void press(String val) {
        playTone(val);
        append(val);
    }

    private void append(String s) {
        number.append(s);
        updateDisplay();
    }

    private void backspace() {
        if (number.length() > 0) {
            number.setLength(number.length() - 1);
            updateDisplay();
        }
    }

    private void clearNumber() {
        number.setLength(0);
        updateDisplay();
    }

    private void updateDisplay() {
        if (display == null) return;
        String s = number.toString();
        display.setText(s);
        display.setTextSize(s.length() > 16 ? 22 : s.length() > 11 ? 28 : 36);
        updateSuggestion(s);
    }

    private void updateSuggestion(String s) {
        if (suggestion == null) return;
        suggestion.setText("");
        suggestionNumber = null;
        if (s.length() < 2 || !s.matches("[0-9+]+")) return;
        Cursor c = null;
        try {
            c = getContentResolver().query(
                    Uri.withAppendedPath(Phone.CONTENT_FILTER_URI, Uri.encode(s)),
                    new String[] { Phone.DISPLAY_NAME, Phone.NUMBER }, null, null, null);
            if (c != null && c.moveToFirst()) {
                suggestionNumber = c.getString(1);
                suggestion.setText(c.getString(0) + "  ·  " + suggestionNumber);
            }
        } catch (Exception ignored) {
            // אין הצעה
        } finally {
            if (c != null) c.close();
        }
    }

    private void dialTyped() {
        if (number.length() == 0) {
            // חיוג חוזר: ממלא את המספר האחרון שחויג
            try {
                String last = CallLog.Calls.getLastOutgoingCall(this);
                if (last != null && last.length() > 0) {
                    number.append(last);
                    updateDisplay();
                }
            } catch (Exception ignored) {
                // אין יומן
            }
            return;
        }
        Actions.call(this, number.toString(), null);
    }

    private void playTone(String val) {
        int code;
        char ch = val.charAt(0);
        if (ch >= '0' && ch <= '9') code = ToneGenerator.TONE_DTMF_0 + (ch - '0');
        else if (ch == '*') code = ToneGenerator.TONE_DTMF_S;
        else if (ch == '#') code = ToneGenerator.TONE_DTMF_P;
        else return;
        try {
            if (tone == null) tone = new ToneGenerator(AudioManager.STREAM_DTMF, 70);
            tone.startTone(code, 120);
        } catch (Exception ignored) {
            // בלי צליל
        }
    }

    // ---------------- Call log options ----------------
    private void showOptions(Cursor c) {
        final long rowId = c.getLong(0);
        final String num = c.getString(CallLogAdapter.NUMBER);
        final boolean hidden = CallLogAdapter.isHidden(num);
        final ContactLookup.Info info = hidden ? ContactLookup.NONE : ContactLookup.find(this, num);

        final ArrayList<String> labels = new ArrayList<String>();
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

        new AlertDialog.Builder(this)
                .setItems(labels.toArray(new String[labels.size()]), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        switch (actions.get(which)) {
                            case ACT_CALL:
                                Actions.call(DialerActivity.this, num, null);
                                break;
                            case ACT_SMS:
                                Actions.sms(DialerActivity.this, num);
                                break;
                            case ACT_OPEN:
                                Intent open = new Intent(DialerActivity.this, ContactActivity.class);
                                open.setData(ContentUris.withAppendedId(Contacts.CONTENT_URI, info.id));
                                startActivity(open);
                                break;
                            case ACT_ADD:
                                try {
                                    Intent add = new Intent(Intent.ACTION_INSERT, Contacts.CONTENT_URI);
                                    add.putExtra(ContactsContract.Intents.Insert.PHONE, num);
                                    startActivity(add);
                                } catch (Exception e) {
                                    Toast.makeText(DialerActivity.this, R.string.cant_do, Toast.LENGTH_SHORT).show();
                                }
                                break;
                            case ACT_DELETE:
                                try {
                                    getContentResolver().delete(CallLog.Calls.CONTENT_URI,
                                            CallLog.Calls._ID + "=?", new String[] { String.valueOf(rowId) });
                                } catch (Exception e) {
                                    Toast.makeText(DialerActivity.this, R.string.cant_do, Toast.LENGTH_SHORT).show();
                                }
                                break;
                            default:
                                break;
                        }
                    }
                })
                .show();
    }

    // ---------------- Keys ----------------
    private static String digitFor(int keyCode) {
        if (keyCode >= KeyEvent.KEYCODE_0 && keyCode <= KeyEvent.KEYCODE_9) {
            return String.valueOf((char) ('0' + (keyCode - KeyEvent.KEYCODE_0)));
        }
        if (keyCode == KeyEvent.KEYCODE_STAR) return "*";
        if (keyCode == KeyEvent.KEYCODE_POUND) return "#";
        return null;
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        String digit = digitFor(keyCode);
        if (digit != null) {
            pager.setCurrentItem(pos(0));
            press(digit);
            return true;
        }
        int index = currentIndex();
        if (keyCode == KeyEvent.KEYCODE_DEL && index == 0 && number.length() > 0) {
            backspace();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_CALL) {
            if (index == 0) {
                dialTyped();
            } else if (lists[index] != null) {
                int p = lists[index].getSelectedItemPosition();
                if (p >= 0) {
                    Cursor c = (Cursor) lists[index].getItemAtPosition(p);
                    String n = c.getString(CallLogAdapter.NUMBER);
                    if (!CallLogAdapter.isHidden(n)) Actions.call(this, n, null);
                }
            }
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_MENU && index > 0 && lists[index] != null) {
            int p = lists[index].getSelectedItemPosition();
            if (p >= 0) {
                showOptions((Cursor) lists[index].getItemAtPosition(p));
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public void onBackPressed() {
        if (currentIndex() == 0 && number.length() > 0) {
            clearNumber();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        ContactLookup.clear();
        for (int i = 1; i < N; i++) {
            if (adapters[i] != null) adapters[i].notifyDataSetChanged();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (tone != null) {
            tone.release();
            tone = null;
        }
    }

    // ---------------- Loader ----------------
    @Override
    public Loader<Cursor> onCreateLoader(int id, Bundle args) {
        String selection = null;
        if (id >= 2) selection = CallLog.Calls.TYPE + "=" + TYPE_FILTER[id];
        return new CursorLoader(this, CallLog.Calls.CONTENT_URI, CallLogAdapter.PROJECTION,
                selection, null, CallLog.Calls.DATE + " DESC LIMIT 200");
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