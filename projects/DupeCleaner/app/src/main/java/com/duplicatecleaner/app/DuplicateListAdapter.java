package com.duplicatecleaner.app;

import android.content.Context;
import android.text.format.Formatter;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders a flat list mixing category header rows and duplicate-file rows.
 * Item rows are focusable so DPAD/keypad navigation moves cleanly from
 * row to row, matching the pattern used across the developer's other
 * keypad-only apps (focus-based selection instead of relying on touch).
 */
public class DuplicateListAdapter extends BaseAdapter {

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_ITEM = 1;

    private final Context context;
    private final List<Object> rows = new ArrayList<Object>(); // String (header) or FileEntry (item)

    public DuplicateListAdapter(Context context, List<DuplicateGroup> groups) {
        this.context = context;
        buildRows(groups);
    }

    private void buildRows(List<DuplicateGroup> groups) {
        addCategoryRows(groups, FileEntry.CATEGORY_MUSIC, context.getString(R.string.category_music));
        addCategoryRows(groups, FileEntry.CATEGORY_VIDEO, context.getString(R.string.category_video));
        addCategoryRows(groups, FileEntry.CATEGORY_APPS, context.getString(R.string.category_apps));
        addCategoryRows(groups, FileEntry.CATEGORY_TEXT, context.getString(R.string.category_text));
    }

    private void addCategoryRows(List<DuplicateGroup> groups, int category, String headerText) {
        boolean addedHeader = false;
        for (DuplicateGroup g : groups) {
            if (g.category != category) continue;
            if (!addedHeader) {
                rows.add(headerText);
                addedHeader = true;
            }
            for (FileEntry fe : g.files) {
                rows.add(fe);
            }
        }
    }

    @Override
    public int getCount() {
        return rows.size();
    }

    @Override
    public Object getItem(int position) {
        return rows.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public int getItemViewType(int position) {
        return (rows.get(position) instanceof String) ? TYPE_HEADER : TYPE_ITEM;
    }

    @Override
    public int getViewTypeCount() {
        return 2;
    }

    @Override
    public boolean isEnabled(int position) {
        return getItemViewType(position) == TYPE_ITEM;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        int type = getItemViewType(position);

        if (type == TYPE_HEADER) {
            View view = convertView;
            if (view == null) {
                view = LayoutInflater.from(context).inflate(R.layout.row_header, parent, false);
            }
            TextView tv = (TextView) view.findViewById(R.id.tvHeader);
            tv.setText((String) rows.get(position));
            return view;
        }

        View view = convertView;
        if (view == null) {
            view = LayoutInflater.from(context).inflate(R.layout.row_duplicate, parent, false);
        }

        final FileEntry fe = (FileEntry) rows.get(position);

        CheckBox checkBox = (CheckBox) view.findViewById(R.id.checkBox);
        TextView tvName = (TextView) view.findViewById(R.id.tvFileName);
        TextView tvPath = (TextView) view.findViewById(R.id.tvFilePath);
        TextView tvMeta = (TextView) view.findViewById(R.id.tvFileMeta);

        tvName.setText(fe.name);
        tvPath.setText(fe.path);
        checkBox.setChecked(fe.checked);

        String sizeStr = Formatter.formatShortFileSize(context, fe.size);
        String location = fe.isOnSdCard ? "כרטיס זיכרון" : "זיכרון פנימי";
        String metaStr = sizeStr + " • " + location;
        if (fe.category == FileEntry.CATEGORY_MUSIC) {
            metaStr += " • " + (fe.hasAlbumArt
                    ? context.getString(R.string.has_album_art)
                    : context.getString(R.string.no_album_art));
        }
        tvMeta.setText(metaStr);

        // Row itself (not the checkbox) receives DPAD focus and toggles the
        // checkbox on center/enter press, since checkboxes are unreliable
        // targets on physical-key-only devices.
        view.setFocusable(true);
        view.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                fe.checked = !fe.checked;
                notifyDataSetChanged();
            }
        });

        return view;
    }
}
