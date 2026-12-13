package com.example.callerphotooverlay;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentProviderOperation;
import android.content.ContentUris;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public class ContactsActivity extends Activity {

    public static final int REQUEST_PICK_GALLERY = 100;
    public static final int REQUEST_PICK_FILE    = 101;

    private List<ContactEntry> allContacts      = new ArrayList<>();
    private List<ContactEntry> filteredContacts = new ArrayList<>();
    private ContactsAdapter adapter;
    private ListView listView;
    private EditText searchBox;
    private long selectedContactId = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_contacts);

        searchBox = (EditText) findViewById(R.id.et_search);
        listView  = (ListView) findViewById(R.id.list_contacts);

        loadContacts();

        adapter = new ContactsAdapter();
        listView.setAdapter(adapter);

        // חיפוש בזמן אמת
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void afterTextChanged(Editable s) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterContacts(s.toString());
            }
        });

        // ניווט מקשים מתוך שדה החיפוש:
        // חץ למטה → עובר לרשימה
        searchBox.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN) {
                    if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                        listView.requestFocus();
                        listView.setSelection(0);
                        return true;
                    }
                }
                return false;
            }
        });

        // ניווט מקשים ברשימה
        listView.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN) {
                    if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                            || keyCode == KeyEvent.KEYCODE_ENTER
                            || keyCode == KeyEvent.KEYCODE_CALL) {
                        int pos = listView.getSelectedItemPosition();
                        if (pos >= 0 && pos < filteredContacts.size()) {
                            selectedContactId = filteredContacts.get(pos).id;
                            showPickDialog();
                            return true;
                        }
                    }
                    // חץ למעלה מהשורה הראשונה → חזור לחיפוש
                    if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                        if (listView.getSelectedItemPosition() == 0) {
                            searchBox.requestFocus();
                            return true;
                        }
                    }
                }
                return false;
            }
        });

        listView.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(android.widget.AdapterView<?> parent, View view,
                                    int position, long id) {
                selectedContactId = filteredContacts.get(position).id;
                showPickDialog();
            }
        });

        // פוקוס התחלתי על שדה החיפוש
        searchBox.requestFocus();
    }

    private void filterContacts(String query) {
        filteredContacts.clear();
        if (query.trim().isEmpty()) {
            filteredContacts.addAll(allContacts);
        } else {
            String lower = query.toLowerCase();
            for (ContactEntry c : allContacts) {
                if (c.name != null && c.name.toLowerCase().contains(lower)) {
                    filteredContacts.add(c);
                }
            }
        }
        adapter.notifyDataSetChanged();
    }

    private void showPickDialog() {
        new AlertDialog.Builder(this)
                .setTitle("בחר מקור תמונה")
                .setItems(new CharSequence[]{"גלריה", "קבצים (File Manager)"},
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                if (which == 0) openGallery();
                                else            openFileManager();
                            }
                        })
                .setNegativeButton("ביטול", null)
                .show();
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setType("image/*");
        startActivityForResult(intent, REQUEST_PICK_GALLERY);
    }

    private void openFileManager() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("image/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(
                Intent.createChooser(intent, "בחר תמונה מהקבצים"),
                REQUEST_PICK_FILE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (resultCode != RESULT_OK || data == null) return;
        if (requestCode == REQUEST_PICK_GALLERY || requestCode == REQUEST_PICK_FILE) {
            Uri imageUri = data.getData();
            if (imageUri == null) return;
            try {
                InputStream stream = getContentResolver().openInputStream(imageUri);
                Bitmap bitmap = BitmapFactory.decodeStream(stream);
                if (bitmap != null) {
                    savePhotoToContact(selectedContactId, bitmap);
                    loadContacts();
                    filterContacts(searchBox.getText().toString());
                    Toast.makeText(this, "התמונה נשמרה!", Toast.LENGTH_SHORT).show();
                }
            } catch (Exception e) {
                Toast.makeText(this, "שגיאה בטעינת תמונה", Toast.LENGTH_SHORT).show();
                e.printStackTrace();
            }
        }
    }

    private void loadContacts() {
        allContacts.clear();
        Cursor cursor = getContentResolver().query(
                ContactsContract.Contacts.CONTENT_URI,
                new String[]{
                        ContactsContract.Contacts._ID,
                        ContactsContract.Contacts.DISPLAY_NAME
                },
                null, null,
                ContactsContract.Contacts.DISPLAY_NAME + " ASC");

        if (cursor != null) {
            while (cursor.moveToNext()) {
                ContactEntry entry = new ContactEntry();
                entry.id = cursor.getLong(
                        cursor.getColumnIndex(ContactsContract.Contacts._ID));
                entry.name = cursor.getString(
                        cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME));
                entry.photo = loadPhoto(entry.id);
                allContacts.add(entry);
            }
            cursor.close();
        }
        filteredContacts.clear();
        filteredContacts.addAll(allContacts);
    }

    private Bitmap loadPhoto(long contactId) {
        Uri contactUri = ContentUris.withAppendedId(
                ContactsContract.Contacts.CONTENT_URI, contactId);
        InputStream stream = ContactsContract.Contacts.openContactPhotoInputStream(
                getContentResolver(), contactUri);
        if (stream != null) {
            try { return BitmapFactory.decodeStream(stream); }
            catch (Exception e) { e.printStackTrace(); }
        }
        return null;
    }

    private void savePhotoToContact(long contactId, Bitmap bitmap) {
        ByteArrayOutputStream stream = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, stream);
        byte[] photoBytes = stream.toByteArray();

        Cursor cursor = getContentResolver().query(
                ContactsContract.RawContacts.CONTENT_URI,
                new String[]{ContactsContract.RawContacts._ID},
                ContactsContract.RawContacts.CONTACT_ID + "=?",
                new String[]{String.valueOf(contactId)},
                null);

        if (cursor != null && cursor.moveToFirst()) {
            long rawContactId = cursor.getLong(0);
            cursor.close();

            ArrayList<ContentProviderOperation> ops = new ArrayList<>();
            ops.add(ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                    .withSelection(
                            ContactsContract.Data.RAW_CONTACT_ID + "=? AND "
                                    + ContactsContract.Data.MIMETYPE + "=?",
                            new String[]{
                                    String.valueOf(rawContactId),
                                    ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE
                            })
                    .build());

            ops.add(ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawContactId)
                    .withValue(ContactsContract.Data.MIMETYPE,
                            ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE)
                    .withValue(ContactsContract.CommonDataKinds.Photo.PHOTO, photoBytes)
                    .build());

            try {
                getContentResolver().applyBatch(ContactsContract.AUTHORITY, ops);
            } catch (Exception e) {
                e.printStackTrace();
                Toast.makeText(this, "שגיאה בשמירה", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            finish();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    static class ContactEntry {
        long id;
        String name;
        Bitmap photo;
    }

    class ContactsAdapter extends ArrayAdapter<ContactEntry> {
        ContactsAdapter() {
            super(ContactsActivity.this, R.layout.item_contact, filteredContacts);
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = getLayoutInflater().inflate(
                        R.layout.item_contact, parent, false);
            }
            ContactEntry entry = filteredContacts.get(position);

            ImageView photo = (ImageView) convertView.findViewById(R.id.img_contact);
            TextView name   = (TextView)  convertView.findViewById(R.id.tv_contact_name);
            TextView hint   = (TextView)  convertView.findViewById(R.id.tv_hint);

            name.setText(entry.name);
            if (entry.photo != null) {
                photo.setImageBitmap(entry.photo);
                hint.setText("לחץ אישור להחלפת תמונה");
            } else {
                photo.setImageResource(R.drawable.ic_no_photo);
                hint.setText("לחץ אישור להוספת תמונה");
            }
            return convertView;
        }
    }
}