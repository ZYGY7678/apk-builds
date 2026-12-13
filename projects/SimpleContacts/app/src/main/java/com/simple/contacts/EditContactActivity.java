package com.simple.contacts;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.content.ContentProviderOperation;
import android.content.ContentUris;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.provider.ContactsContract.CommonDataKinds.Email;
import android.provider.ContactsContract.CommonDataKinds.Event;
import android.provider.ContactsContract.CommonDataKinds.Nickname;
import android.provider.ContactsContract.CommonDataKinds.Note;
import android.provider.ContactsContract.CommonDataKinds.Organization;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.ContactsContract.CommonDataKinds.StructuredName;
import android.provider.ContactsContract.CommonDataKinds.StructuredPostal;
import android.provider.ContactsContract.CommonDataKinds.Website;
import android.provider.ContactsContract.Contacts;
import android.provider.ContactsContract.Data;
import android.provider.ContactsContract.RawContacts;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;

/** עורך אנשי קשר מפורט: שם, טלפונים, מיילים, כתובות, אתרים, ארגון, יום הולדת והערות. */
public class EditContactActivity extends Activity {

    static final String EXTRA_PHONE = "phone";
    static final String EXTRA_NAME = "name";

    private static final int K_PHONE = 0, K_EMAIL = 1, K_ADDR = 2, K_WEB = 3;

    private static final String[][] TYPE_LABELS = {
            { "נייד", "בית", "עבודה", "ראשי", "פקס", "אחר" },
            { "בית", "עבודה", "נייד", "אחר" },
            { "בית", "עבודה", "אחר" },
            { "דף בית", "בלוג", "פרופיל", "בית", "עבודה", "אחר" }
    };
    private static final int[][] TYPE_VALUES = {
            { Phone.TYPE_MOBILE, Phone.TYPE_HOME, Phone.TYPE_WORK, Phone.TYPE_MAIN, Phone.TYPE_FAX_WORK, Phone.TYPE_OTHER },
            { Email.TYPE_HOME, Email.TYPE_WORK, Email.TYPE_MOBILE, Email.TYPE_OTHER },
            { StructuredPostal.TYPE_HOME, StructuredPostal.TYPE_WORK, StructuredPostal.TYPE_OTHER },
            { Website.TYPE_HOMEPAGE, Website.TYPE_BLOG, Website.TYPE_PROFILE, Website.TYPE_HOME, Website.TYPE_WORK, Website.TYPE_OTHER }
    };

    private static final class Row {
        int kind;
        View view;
        Spinner type;
        EditText value;
    }

    private final ArrayList<Row> rows = new ArrayList<Row>();
    private final LinearLayout[] containers = new LinearLayout[4];

    private EditText prefix, first, middle, last, suffix, nick, company, title, notes;
    private TextView birthday;
    private String birthdayValue = "";

    private Uri contactUri;
    private long rawId = -1;
    private boolean editing;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        contactUri = getIntent().getData();
        editing = contactUri != null;

        LinearLayout root = Ui.vertical(this);
        root.addView(Ui.header(this, getString(editing ? R.string.edit_contact : R.string.new_contact_title)));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout box = Ui.vertical(this);
        int pad = Ui.dp(this, 12);
        box.setPadding(pad, 0, pad, pad);
        scroll.addView(box);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        int text = InputType.TYPE_CLASS_TEXT;
        int cap = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS;

        box.addView(Ui.section(this, "שם"));
        prefix = field(box, "תואר (ד״ר, מר…)", cap);
        first = field(box, "שם פרטי", cap);
        middle = field(box, "שם אמצעי", cap);
        last = field(box, "שם משפחה", cap);
        suffix = field(box, "סיומת", cap);
        nick = field(box, "כינוי", cap);

        box.addView(Ui.section(this, "טלפונים"));
        containers[K_PHONE] = Ui.vertical(this);
        box.addView(containers[K_PHONE]);
        addMore(box, K_PHONE, "+ הוספת מספר");

        box.addView(Ui.section(this, "אימייל"));
        containers[K_EMAIL] = Ui.vertical(this);
        box.addView(containers[K_EMAIL]);
        addMore(box, K_EMAIL, "+ הוספת אימייל");

        box.addView(Ui.section(this, "עבודה"));
        company = field(box, "חברה / ארגון", text);
        title = field(box, "תפקיד", text);

        box.addView(Ui.section(this, "כתובת"));
        containers[K_ADDR] = Ui.vertical(this);
        box.addView(containers[K_ADDR]);
        addMore(box, K_ADDR, "+ הוספת כתובת");

        box.addView(Ui.section(this, "אתר"));
        containers[K_WEB] = Ui.vertical(this);
        box.addView(containers[K_WEB]);
        addMore(box, K_WEB, "+ הוספת אתר");

        box.addView(Ui.section(this, "יום הולדת"));
        birthday = Ui.button(this, getString(R.string.pick_date), R.drawable.btn_neutral, 0xFF1B2733);
        birthday.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickDate(); }
        });
        birthday.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                birthdayValue = "";
                birthday.setText(R.string.pick_date);
                return true;
            }
        });
        box.addView(birthday);

        box.addView(Ui.section(this, "הערות"));
        notes = Ui.edit(this, "הערות", InputType.TYPE_CLASS_TEXT, true);
        box.addView(notes);

        // סרגל תחתון: ביטול / שמירה
        LinearLayout bar = Ui.horizontal(this);
        bar.setPadding(pad, pad, pad, pad);
        TextView cancel = Ui.button(this, getString(R.string.cancel), R.drawable.btn_neutral, 0xFF1B2733);
        TextView save = Ui.button(this, getString(R.string.save), R.drawable.btn_green, 0xFFFFFFFF);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { save(); }
        });
        bar.addView(cancel, Ui.margins(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f), 0, 0, Ui.dp(this, 6), 0));
        bar.addView(save, Ui.margins(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f), Ui.dp(this, 6), 0, 0, 0));
        root.addView(bar);
        setContentView(root);

        if (editing) {
            load();
        } else {
            String phone = getIntent().getStringExtra(EXTRA_PHONE);
            String name = getIntent().getStringExtra(EXTRA_NAME);
            if (name != null) first.setText(name);
            addRow(K_PHONE, phone == null ? "" : phone, Phone.TYPE_MOBILE);
        }
        if (rowsOf(K_PHONE) == 0) addRow(K_PHONE, "", Phone.TYPE_MOBILE);
        first.requestFocus();
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN
                | android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }

    private EditText field(LinearLayout box, String hint, int type) {
        EditText e = Ui.edit(this, hint, type, false);
        box.addView(e, Ui.margins(Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
                0, Ui.dp(this, 6), 0, 0));
        return e;
    }

    private void addMore(LinearLayout box, final int kind, String label) {
        TextView b = Ui.button(this, label, R.drawable.btn_neutral, 0xFF1B2733);
        b.setTextSize(16);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Row r = addRow(kind, "", TYPE_VALUES[kind][0]);
                r.value.requestFocus();
            }
        });
        box.addView(b, Ui.margins(Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
                0, Ui.dp(this, 6), 0, 0));
    }

    private int rowsOf(int kind) {
        int n = 0;
        for (Row r : rows) if (r.kind == kind) n++;
        return n;
    }

    private Row addRow(final int kind, String value, int typeValue) {
        final Row r = new Row();
        r.kind = kind;
        LinearLayout line = Ui.horizontal(this);
        r.type = new Spinner(this);
        ArrayAdapter<String> ad = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, TYPE_LABELS[kind]);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        r.type.setAdapter(ad);
        int sel = 0;
        for (int i = 0; i < TYPE_VALUES[kind].length; i++) if (TYPE_VALUES[kind][i] == typeValue) sel = i;
        r.type.setSelection(sel);

        int input = kind == K_PHONE ? InputType.TYPE_CLASS_PHONE
                : kind == K_EMAIL ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                : kind == K_WEB ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE;
        String hint = kind == K_PHONE ? "מספר" : kind == K_EMAIL ? "כתובת אימייל" : kind == K_WEB ? "כתובת אתר" : "כתובת";
        r.value = Ui.edit(this, hint, input, false);
        if (kind == K_PHONE || kind == K_EMAIL || kind == K_WEB) r.value.setTextDirection(View.TEXT_DIRECTION_LTR);
        r.value.setText(value);

        TextView del = Ui.button(this, "✕", R.drawable.btn_danger, 0xFFFFFFFF);
        del.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        del.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                containers[kind].removeView(r.view);
                rows.remove(r);
            }
        });
        line.addView(r.type, new LinearLayout.LayoutParams(Ui.dp(this, 110), ViewGroup.LayoutParams.WRAP_CONTENT));
        line.addView(r.value, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        line.addView(del, Ui.margins(Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT), Ui.dp(this, 6), 0, 0, 0));
        r.view = line;
        containers[kind].addView(line, Ui.margins(Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
                0, Ui.dp(this, 6), 0, 0));
        rows.add(r);
        return r;
    }

    private void pickDate() {
        Calendar c = Calendar.getInstance();
        if (birthdayValue.matches("\\d{4}-\\d{2}-\\d{2}")) {
            c.set(Integer.parseInt(birthdayValue.substring(0, 4)),
                    Integer.parseInt(birthdayValue.substring(5, 7)) - 1,
                    Integer.parseInt(birthdayValue.substring(8, 10)));
        }
        new DatePickerDialog(this, new DatePickerDialog.OnDateSetListener() {
            @Override public void onDateSet(android.widget.DatePicker v, int y, int m, int d) {
                birthdayValue = String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d);
                birthday.setText(birthdayValue);
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    // ---------------- טעינה ----------------
    private long findRawContactId(long contactId) {
        long best = -1;
        Cursor c = getContentResolver().query(RawContacts.CONTENT_URI,
                new String[] { RawContacts._ID, RawContacts.ACCOUNT_TYPE },
                RawContacts.CONTACT_ID + "=? AND " + RawContacts.DELETED + "=0",
                new String[] { String.valueOf(contactId) }, null);
        try {
            while (c != null && c.moveToNext()) {
                long id = c.getLong(0);
                String type = c.getString(1);
                if (type == null || type.equals("com.google") || type.equals("com.android.local")) return id;
                if (best < 0) best = id;
            }
        } finally {
            if (c != null) c.close();
        }
        return best;
    }

    private void load() {
        long contactId = ContentUris.parseId(contactUri);
        rawId = findRawContactId(contactId);
        if (rawId < 0) {
            Toast.makeText(this, R.string.cant_do, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        Cursor c = getContentResolver().query(Data.CONTENT_URI,
                new String[] { Data.MIMETYPE, Data.DATA1, Data.DATA2, Data.DATA3, Data.DATA4, Data.DATA5, Data.DATA6 },
                Data.RAW_CONTACT_ID + "=?", new String[] { String.valueOf(rawId) }, null);
        try {
            while (c != null && c.moveToNext()) {
                String mime = c.getString(0);
                String d1 = c.getString(1);
                if (StructuredName.CONTENT_ITEM_TYPE.equals(mime)) {
                    first.setText(c.getString(2));
                    last.setText(c.getString(3));
                    prefix.setText(c.getString(4));
                    middle.setText(c.getString(5));
                    suffix.setText(c.getString(6));
                } else if (Phone.CONTENT_ITEM_TYPE.equals(mime)) {
                    addRow(K_PHONE, nz(d1), c.getInt(2));
                } else if (Email.CONTENT_ITEM_TYPE.equals(mime)) {
                    addRow(K_EMAIL, nz(d1), c.getInt(2));
                } else if (StructuredPostal.CONTENT_ITEM_TYPE.equals(mime)) {
                    addRow(K_ADDR, nz(d1), c.getInt(2));
                } else if (Website.CONTENT_ITEM_TYPE.equals(mime)) {
                    addRow(K_WEB, nz(d1), c.getInt(2));
                } else if (Organization.CONTENT_ITEM_TYPE.equals(mime)) {
                    company.setText(d1);
                    title.setText(c.getString(4));
                } else if (Nickname.CONTENT_ITEM_TYPE.equals(mime)) {
                    nick.setText(d1);
                } else if (Note.CONTENT_ITEM_TYPE.equals(mime)) {
                    notes.setText(d1);
                } else if (Event.CONTENT_ITEM_TYPE.equals(mime) && c.getInt(2) == Event.TYPE_BIRTHDAY) {
                    birthdayValue = nz(d1);
                    if (birthdayValue.length() > 0) birthday.setText(birthdayValue);
                }
            }
        } finally {
            if (c != null) c.close();
        }
        // אם אין שם פרטי/משפחה אבל יש שם מוצג: משתמשים בו
        if (first.getText().length() == 0 && last.getText().length() == 0) {
            Cursor n = getContentResolver().query(contactUri, new String[] { Contacts.DISPLAY_NAME }, null, null, null);
            try {
                if (n != null && n.moveToFirst() && n.getString(0) != null) first.setText(n.getString(0));
            } finally {
                if (n != null) n.close();
            }
        }
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    // ---------------- שמירה ----------------
    private static String t(EditText e) {
        return e.getText().toString().trim();
    }

    private void save() {
        boolean hasContent = t(first).length() > 0 || t(last).length() > 0 || t(company).length() > 0;
        for (Row r : rows) if (t(r.value).length() > 0 && (r.kind == K_PHONE || r.kind == K_EMAIL)) hasContent = true;
        if (!hasContent) {
            Toast.makeText(this, R.string.need_something, Toast.LENGTH_SHORT).show();
            return;
        }

        ArrayList<ContentProviderOperation> ops = new ArrayList<ContentProviderOperation>();
        int ref = -1;
        if (editing) {
            String[] mimes = { StructuredName.CONTENT_ITEM_TYPE, Phone.CONTENT_ITEM_TYPE, Email.CONTENT_ITEM_TYPE,
                    StructuredPostal.CONTENT_ITEM_TYPE, Website.CONTENT_ITEM_TYPE, Organization.CONTENT_ITEM_TYPE,
                    Nickname.CONTENT_ITEM_TYPE, Note.CONTENT_ITEM_TYPE };
            ops.add(ContentProviderOperation.newDelete(Data.CONTENT_URI)
                    .withSelection(Data.RAW_CONTACT_ID + "=? AND (" + Data.MIMETYPE + "=? OR " + Data.MIMETYPE + "=? OR "
                            + Data.MIMETYPE + "=? OR " + Data.MIMETYPE + "=? OR " + Data.MIMETYPE + "=? OR "
                            + Data.MIMETYPE + "=? OR " + Data.MIMETYPE + "=? OR " + Data.MIMETYPE + "=?)",
                            concat(String.valueOf(rawId), mimes))
                    .build());
            ops.add(ContentProviderOperation.newDelete(Data.CONTENT_URI)
                    .withSelection(Data.RAW_CONTACT_ID + "=? AND " + Data.MIMETYPE + "=? AND " + Data.DATA2 + "=?",
                            new String[] { String.valueOf(rawId), Event.CONTENT_ITEM_TYPE, String.valueOf(Event.TYPE_BIRTHDAY) })
                    .build());
        } else {
            ops.add(ContentProviderOperation.newInsert(RawContacts.CONTENT_URI)
                    .withValue(RawContacts.ACCOUNT_TYPE, null)
                    .withValue(RawContacts.ACCOUNT_NAME, null)
                    .build());
            ref = 0;
        }

        // שם
        ops.add(insert(ref, StructuredName.CONTENT_ITEM_TYPE)
                .withValue(StructuredName.PREFIX, t(prefix))
                .withValue(StructuredName.GIVEN_NAME, t(first))
                .withValue(StructuredName.MIDDLE_NAME, t(middle))
                .withValue(StructuredName.FAMILY_NAME, t(last))
                .withValue(StructuredName.SUFFIX, t(suffix))
                .build());
        if (t(nick).length() > 0) {
            ops.add(insert(ref, Nickname.CONTENT_ITEM_TYPE)
                    .withValue(Nickname.NAME, t(nick))
                    .withValue(Nickname.TYPE, Nickname.TYPE_DEFAULT)
                    .build());
        }
        for (Row r : rows) {
            String v = t(r.value);
            if (v.length() == 0) continue;
            int type = TYPE_VALUES[r.kind][r.type.getSelectedItemPosition()];
            if (r.kind == K_PHONE) {
                ops.add(insert(ref, Phone.CONTENT_ITEM_TYPE).withValue(Phone.NUMBER, v).withValue(Phone.TYPE, type).build());
            } else if (r.kind == K_EMAIL) {
                ops.add(insert(ref, Email.CONTENT_ITEM_TYPE).withValue(Email.ADDRESS, v).withValue(Email.TYPE, type).build());
            } else if (r.kind == K_ADDR) {
                ops.add(insert(ref, StructuredPostal.CONTENT_ITEM_TYPE)
                        .withValue(StructuredPostal.FORMATTED_ADDRESS, v)
                        .withValue(StructuredPostal.TYPE, type).build());
            } else {
                ops.add(insert(ref, Website.CONTENT_ITEM_TYPE).withValue(Website.URL, v).withValue(Website.TYPE, type).build());
            }
        }
        if (t(company).length() > 0 || t(title).length() > 0) {
            ops.add(insert(ref, Organization.CONTENT_ITEM_TYPE)
                    .withValue(Organization.COMPANY, t(company))
                    .withValue(Organization.TITLE, t(title))
                    .withValue(Organization.TYPE, Organization.TYPE_WORK).build());
        }
        if (birthdayValue.length() > 0) {
            ops.add(insert(ref, Event.CONTENT_ITEM_TYPE)
                    .withValue(Event.START_DATE, birthdayValue)
                    .withValue(Event.TYPE, Event.TYPE_BIRTHDAY).build());
        }
        if (t(notes).length() > 0) {
            ops.add(insert(ref, Note.CONTENT_ITEM_TYPE).withValue(Note.NOTE, t(notes)).build());
        }

        try {
            getContentResolver().applyBatch(ContactsContract.AUTHORITY, ops);
            Avatar.clearCache();
            ContactLookup.clear();
            Toast.makeText(this, R.string.contact_saved, Toast.LENGTH_SHORT).show();
            finish();
        } catch (Exception e) {
            Toast.makeText(this, R.string.contact_save_failed, Toast.LENGTH_LONG).show();
        }
    }

    private ContentProviderOperation.Builder insert(int backRef, String mime) {
        ContentProviderOperation.Builder b = ContentProviderOperation.newInsert(Data.CONTENT_URI);
        if (backRef >= 0) b.withValueBackReference(Data.RAW_CONTACT_ID, backRef);
        else b.withValue(Data.RAW_CONTACT_ID, rawId);
        b.withValue(Data.MIMETYPE, mime);
        return b;
    }

    private static String[] concat(String first, String[] rest) {
        String[] out = new String[rest.length + 1];
        out[0] = first;
        System.arraycopy(rest, 0, out, 1, rest.length);
        return out;
    }
}