package com.simple.contacts;

import android.content.Context;
import android.database.Cursor;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CursorAdapter;
import android.widget.TextView;

class ContactsAdapter extends CursorAdapter {
    private final LayoutInflater inflater;

    ContactsAdapter(Context context) {
        super(context, null, 0);
        inflater = LayoutInflater.from(context);
    }

    @Override
    public View newView(Context context, Cursor cursor, ViewGroup parent) {
        return inflater.inflate(R.layout.item_contact, parent, false);
    }

    @Override
    public void bindView(View view, Context context, Cursor cursor) {
        String name = cursor.getString(1);
        String photo = cursor.getString(2);
        ((TextView) view.findViewById(R.id.name)).setText(name);
        Avatar.bind((TextView) view.findViewById(R.id.avatar), name, photo, 96);
    }
}