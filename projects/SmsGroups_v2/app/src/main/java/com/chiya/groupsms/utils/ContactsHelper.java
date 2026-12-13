package com.chiya.groupsms.utils;

import android.content.Context;
import android.database.Cursor;
import android.provider.ContactsContract;

import com.chiya.groupsms.models.Contact;

import java.util.ArrayList;
import java.util.List;

public class ContactsHelper {

    public static List<Contact> getAllContacts(Context context) {
        List<Contact> contacts = new ArrayList<>();
        Cursor cursor = context.getContentResolver().query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                new String[]{
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                        ContactsContract.CommonDataKinds.Phone.NUMBER
                },
                null, null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
        );

        if (cursor != null) {
            while (cursor.moveToNext()) {
                String name = cursor.getString(0);
                String phone = cursor.getString(1);
                if (name != null && phone != null) {
                    contacts.add(new Contact(name, phone));
                }
            }
            cursor.close();
        }
        return contacts;
    }

    public static List<Contact> searchContacts(Context context, String query) {
        List<Contact> all = getAllContacts(context);
        if (query == null || query.isEmpty()) return all;
        List<Contact> result = new ArrayList<>();
        String lowerQuery = query.toLowerCase();
        for (Contact c : all) {
            if (c.getName().toLowerCase().contains(lowerQuery) ||
                    c.getPhone().contains(query)) {
                result.add(c);
            }
        }
        return result;
    }

    public static String getContactName(Context context, String phone) {
        String normalizedPhone = DataManager.normalizePhone(phone);
        Cursor cursor = context.getContentResolver().query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                new String[]{ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME},
                ContactsContract.CommonDataKinds.Phone.NUMBER + " = ?",
                new String[]{phone},
                null
        );
        if (cursor != null && cursor.moveToFirst()) {
            String name = cursor.getString(0);
            cursor.close();
            return name;
        }
        return phone;
    }
}
