package com.simple.contacts;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentUris;
import android.content.res.AssetFileDescriptor;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.ContactsContract.Contacts;
import android.provider.ContactsContract.RawContacts;
import android.telephony.PhoneNumberUtils;
import android.view.KeyEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.OutputStream;
import java.util.HashSet;
import java.util.Set;

public class ContactActivity extends Activity {

    private static final int REQ_PHOTO = 1;

    private Uri contactUri;
    private long contactId;
    private String contactName = "";
    private String firstNumber;
    private boolean focusSet;

    private TextView avatar, nameView, noPhones;
    private LinearLayout phones;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        contactUri = getIntent().getData();
        if (contactUri == null) {
            finish();
            return;
        }
        contactId = ContentUris.parseId(contactUri);
        setContentView(R.layout.activity_contact);

        avatar = (TextView) findViewById(R.id.avatar);
        nameView = (TextView) findViewById(R.id.name);
        noPhones = (TextView) findViewById(R.id.no_phones);
        phones = (LinearLayout) findViewById(R.id.phones);

        View.OnClickListener pickPhoto = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                i.setType("image/*");
                i.addCategory(Intent.CATEGORY_OPENABLE);
                try {
                    startActivityForResult(
                            Intent.createChooser(i, getString(R.string.choose_photo)), REQ_PHOTO);
                } catch (Exception e) {
                    Toast.makeText(ContactActivity.this, R.string.cant_do, Toast.LENGTH_SHORT).show();
                }
            }
        };
        findViewById(R.id.btn_photo).setOnClickListener(pickPhoto);
        avatar.setOnClickListener(pickPhoto);

        findViewById(R.id.btn_edit).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    startActivity(new Intent(Intent.ACTION_EDIT, contactUri));
                } catch (Exception e) {
                    Toast.makeText(ContactActivity.this, R.string.cant_do, Toast.LENGTH_SHORT).show();
                }
            }
        });
        findViewById(R.id.btn_delete).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmDelete();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (contactUri != null) load();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PHOTO && resultCode == RESULT_OK
                && data != null && data.getData() != null) {
            savePhoto(data.getData());
        }
    }

    private void load() {
        String photoUri = null;
        Cursor c = getContentResolver().query(contactUri,
                new String[] { Contacts.DISPLAY_NAME, Contacts.PHOTO_URI }, null, null, null);
        try {
            if (c == null || !c.moveToFirst()) {   // נמחק
                finish();
                return;
            }
            contactName = c.getString(0);
            photoUri = c.getString(1);
        } finally {
            if (c != null) c.close();
        }
        nameView.setText(contactName);
        Avatar.bind(avatar, contactName, photoUri, 256);

        phones.removeAllViews();
        firstNumber = null;

        Cursor p = getContentResolver().query(Phone.CONTENT_URI,
                new String[] { Phone.NUMBER, Phone.TYPE, Phone.LABEL },
                Phone.CONTACT_ID + "=?", new String[] { String.valueOf(contactId) },
                Phone.IS_SUPER_PRIMARY + " DESC");
        Set<String> seen = new HashSet<String>();
        try {
            while (p != null && p.moveToNext()) {
                final String number = p.getString(0);
                if (number == null || number.length() == 0) continue;
                if (!seen.add(PhoneNumberUtils.stripSeparators(number))) continue;
                if (firstNumber == null) firstNumber = number;

                CharSequence label = Phone.getTypeLabel(getResources(), p.getInt(1), p.getString(2));
                View row = getLayoutInflater().inflate(R.layout.item_phone, phones, false);
                ((TextView) row.findViewById(R.id.type)).setText(label);
                ((TextView) row.findViewById(R.id.number)).setText(number);

                View call = row.findViewById(R.id.call);
                View sms = row.findViewById(R.id.sms);
                call.setTag(number);
                sms.setTag(number);
                call.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Actions.call(ContactActivity.this, number, contactUri);
                    }
                });
                sms.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { Actions.sms(ContactActivity.this, number); }
                });
                phones.addView(row);
            }
        } finally {
            if (p != null) p.close();
        }
        noPhones.setVisibility(firstNumber == null ? View.VISIBLE : View.GONE);

        if (!focusSet) {
            focusSet = true;
            View first = phones.getChildCount() > 0
                    ? phones.getChildAt(0).findViewById(R.id.call)
                    : findViewById(R.id.btn_photo);
            first.requestFocus();
        }
    }

    /** בוחר רשומת איש קשר שאפשר לכתוב אליה (מעדיף חשבון מקומי או גוגל). */
    private long findRawContactId() {
        long best = -1;
        Cursor c = getContentResolver().query(RawContacts.CONTENT_URI,
                new String[] { RawContacts._ID, RawContacts.ACCOUNT_TYPE },
                RawContacts.CONTACT_ID + "=? AND " + RawContacts.DELETED + "=0",
                new String[] { String.valueOf(contactId) }, null);
        try {
            while (c != null && c.moveToNext()) {
                long id = c.getLong(0);
                String type = c.getString(1);
                boolean preferred = type == null || type.equals("com.google")
                        || type.equals("com.android.local");
                if (preferred) return id;
                if (best < 0) best = id;
            }
        } finally {
            if (c != null) c.close();
        }
        return best;
    }

    private void savePhoto(Uri source) {
        Bitmap bmp = Avatar.decode(getContentResolver(), source, 512, true);
        long rawId = findRawContactId();
        if (bmp == null || rawId < 0) {
            Toast.makeText(this, R.string.photo_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        Uri rawUri = ContentUris.withAppendedId(RawContacts.CONTENT_URI, rawId);
        Uri photoUri = Uri.withAppendedPath(rawUri, RawContacts.DisplayPhoto.CONTENT_DIRECTORY);
        try {
            AssetFileDescriptor fd = getContentResolver().openAssetFileDescriptor(photoUri, "rw");
            OutputStream os = fd.createOutputStream();
            bmp.compress(Bitmap.CompressFormat.JPEG, 90, os);
            os.close();
            fd.close();
            Avatar.clearCache();
            Toast.makeText(this, R.string.photo_saved, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, R.string.photo_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.delete_title)
                .setMessage(getString(R.string.delete_msg, contactName))
                .setPositiveButton(R.string.yes, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        try {
                            getContentResolver().delete(contactUri, null, null);
                        } catch (Exception e) {
                            Toast.makeText(ContactActivity.this, R.string.cant_do, Toast.LENGTH_SHORT).show();
                            return;
                        }
                        finish();
                    }
                })
                .setNegativeButton(R.string.no, null)
                .show();
    }

    /** מקש "התקשר": מתקשר למספר המסומן, או למספר הראשון. */
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_CALL) {
            View f = getCurrentFocus();
            Object tag = f != null ? f.getTag() : null;
            String n = tag instanceof String ? (String) tag : firstNumber;
            if (n != null) Actions.call(this, n, contactUri);
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }
}