package com.example.callerphotooverlay;

import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.provider.ContactsContract;
import java.io.BufferedInputStream;
import java.io.InputStream;

public class ContactHelper {

    public static class ContactInfo {
        public String name;
        public String number;
        public Bitmap photo;
    }

    public static ContactInfo getContactInfo(Context context, String phoneNumber) {
        ContactInfo info = new ContactInfo();
        info.number = (phoneNumber != null && !phoneNumber.isEmpty()) ? phoneNumber : "מספר לא ידוע";
        info.name = info.number;

        if (phoneNumber == null || phoneNumber.isEmpty()) {
            return info;
        }

        Uri uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(phoneNumber));

        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(
                    uri,
                    new String[]{
                            ContactsContract.PhoneLookup.DISPLAY_NAME,
                            ContactsContract.PhoneLookup._ID
                    },
                    null, null, null);

            if (cursor != null && cursor.moveToFirst()) {
                int nameCol = cursor.getColumnIndex(ContactsContract.PhoneLookup.DISPLAY_NAME);
                int idCol   = cursor.getColumnIndex(ContactsContract.PhoneLookup._ID);
                if (nameCol >= 0) info.name = cursor.getString(nameCol);
                if (idCol   >= 0) {
                    long contactId = cursor.getLong(idCol);
                    info.photo = loadContactPhoto(context, contactId);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (cursor != null) {
                try { cursor.close(); } catch (Exception ignored) {}
            }
        }

        return info;
    }

    /**
     * טוען תמונת איש קשר — תומך בכל פורמטי התמונה (JPEG, PNG, WebP, GIF…).
     * מגדיר inSampleSize אוטומטי כדי למנוע OutOfMemoryError על תמונות גדולות.
     */
    private static Bitmap loadContactPhoto(Context context, long contactId) {
        // נסה תחילה תמונה בגודל מלא (CONTENT_URI עם openContactPhotoInputStream)
        Uri contactUri = ContentUris.withAppendedId(
                ContactsContract.Contacts.CONTENT_URI, contactId);

        Bitmap bmp = tryDecodeStream(context, contactUri, true);
        if (bmp != null) return bmp;

        // גיבוי: תמונה ממוזערת (CONTENT_PHOTO_URI)
        Uri photoUri = Uri.withAppendedPath(contactUri,
                ContactsContract.Contacts.Photo.DISPLAY_PHOTO);
        bmp = tryDecodeStream(context, photoUri, false);
        if (bmp != null) return bmp;

        // גיבוי שני: DATA_URI עם PHOTO_URI
        return loadViaDataUri(context, contactId);
    }

    private static Bitmap tryDecodeStream(Context context, Uri uri, boolean useHelper) {
        InputStream stream = null;
        try {
            if (useHelper) {
                stream = ContactsContract.Contacts.openContactPhotoInputStream(
                        context.getContentResolver(), uri, true);
            } else {
                stream = context.getContentResolver().openInputStream(uri);
            }
            if (stream == null) return null;

            BufferedInputStream bis = new BufferedInputStream(stream);

            // קרא את הגודל בלבד — ללא טעינה לזיכרון
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            bis.mark(bis.available() + 1);
            BitmapFactory.decodeStream(bis, null, opts);
            bis.reset();

            // חשב inSampleSize כדי לא לעלות על 2048px
            opts.inSampleSize = calculateSampleSize(opts.outWidth, opts.outHeight, 2048, 2048);
            opts.inJustDecodeBounds = false;
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;

            Bitmap result = BitmapFactory.decodeStream(bis, null, opts);
            return result;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        } finally {
            if (stream != null) {
                try { stream.close(); } catch (Exception ignored) {}
            }
        }
    }

    /** מנסה לטעון תמונה דרך ContactsContract.Data (מסלול גיבוי) */
    private static Bitmap loadViaDataUri(Context context, long contactId) {
        Cursor c = null;
        try {
            c = context.getContentResolver().query(
                    ContactsContract.Data.CONTENT_URI,
                    new String[]{ ContactsContract.CommonDataKinds.Photo.PHOTO_URI },
                    ContactsContract.Data.CONTACT_ID + "=? AND "
                            + ContactsContract.Data.MIMETYPE + "=?",
                    new String[]{ String.valueOf(contactId),
                            ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE },
                    null);
            if (c != null && c.moveToFirst()) {
                String uriStr = c.getString(0);
                if (uriStr != null) {
                    return tryDecodeStream(context, Uri.parse(uriStr), false);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) {}
        }
        return null;
    }

    private static int calculateSampleSize(int width, int height, int maxWidth, int maxHeight) {
        int inSampleSize = 1;
        if (height > maxHeight || width > maxWidth) {
            int halfH = height / 2;
            int halfW = width  / 2;
            while ((halfH / inSampleSize) >= maxHeight
                    && (halfW / inSampleSize) >= maxWidth) {
                inSampleSize *= 2;
            }
        }
        return inSampleSize;
    }
}