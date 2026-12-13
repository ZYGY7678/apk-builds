package com.musicapp.app.adapters;

import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import com.musicapp.app.R;
import com.musicapp.app.models.Song;
import com.musicapp.app.models.TreeRow;
import com.musicapp.app.utils.AppPreferences;

import java.util.List;

/**
 * מציג עץ תיקיות שטוח (תיקיות + שירים באותו ListView), עם הזחה (indent)
 * לפי רמת העומק - בדיוק כמו עץ תיקיות בסייר קבצים. גלילה/מיקוד טבעיים
 * של אנדרואיד (nativeMode) בדיוק כמו שאר הרשימות באפליקציה.
 */
public class TreeAdapter extends ArrayAdapter<TreeRow> {
    private Context context;
    private List<TreeRow> rows;
    private AppPreferences prefs;
    private long playingSongId = -1;
    private final int indentPx;

    public TreeAdapter(Context ctx, List<TreeRow> rows, AppPreferences prefs) {
        super(ctx, 0, rows);
        this.context = ctx;
        this.rows = rows;
        this.prefs = prefs;
        this.indentPx = (int) (18 * ctx.getResources().getDisplayMetrics().density);
    }

    public void setPlayingSongId(long id) {
        this.playingSongId = id;
        notifyDataSetChanged();
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        if (convertView == null) {
            convertView = LayoutInflater.from(context).inflate(R.layout.item_tree_row, parent, false);
        }
        TreeRow row = rows.get(position);

        View indent = convertView.findViewById(R.id.tree_indent);
        indent.getLayoutParams().width = row.level * indentPx;
        indent.requestLayout();

        TextView tvIcon = convertView.findViewById(R.id.tv_tree_icon);
        TextView tvTitle = convertView.findViewById(R.id.tv_tree_title);
        TextView tvSubtitle = convertView.findViewById(R.id.tv_tree_subtitle);
        TextView tvFav = convertView.findViewById(R.id.tv_tree_fav);

        int fontColor = prefs.getFontColor();
        int fontSize = prefs.getFontSize();
        tvTitle.setTextSize(fontSize);
        tvSubtitle.setTextSize(Math.max(10, fontSize - 3));

        if (row.type == TreeRow.TYPE_FOLDER) {
            tvIcon.setText(row.expanded ? "\uD83D\uDCC2" : "\uD83D\uDCC1"); // 📂 / 📁
            tvTitle.setText(lastPathSegment(row.folderPath));
            tvSubtitle.setVisibility(View.VISIBLE);
            tvSubtitle.setText(row.songCountDeep + " שירים");
            tvFav.setText("");
            tvTitle.setTextColor(fontColor);
            tvTitle.setTypeface(tvTitle.getTypeface(), android.graphics.Typeface.BOLD);
        } else {
            Song song = row.song;
            boolean isPlaying = (song != null && song.getId() == playingSongId);
            tvIcon.setText(isPlaying ? "\u25B6" : "\uD83C\uDFB5"); // ▶ / 🎵
            tvTitle.setText(song != null ? song.getTitle() : "");
            tvSubtitle.setVisibility(View.VISIBLE);
            tvSubtitle.setText(song != null ? (song.getArtist() + " — " + song.getAlbum()) : "");
            tvFav.setText(song != null && song.isFavorite() ? "★" : "");

            tvTitle.setTypeface(tvTitle.getTypeface(),
                    isPlaying ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            tvTitle.setTextColor(isPlaying ? 0xFFFFD700 : fontColor);
            tvSubtitle.setTextColor(isPlaying ? 0xFFE0C25C : Color.argb(180,
                    Color.red(fontColor), Color.green(fontColor), Color.blue(fontColor)));
            tvIcon.setTextColor(isPlaying ? 0xFFFFD700 : fontColor);
        }

        return convertView;
    }

    private String lastPathSegment(String path) {
        if (path == null || path.isEmpty()) return "/";
        String p = path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
        int idx = p.lastIndexOf('/');
        String name = (idx >= 0) ? p.substring(idx + 1) : p;
        return name.isEmpty() ? "/" : name;
    }
}
