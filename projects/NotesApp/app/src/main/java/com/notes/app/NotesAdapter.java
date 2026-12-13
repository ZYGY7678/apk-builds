package com.notes.app;

import android.content.Context;
import android.support.v7.widget.RecyclerView;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.util.Date;
import java.util.List;

public class NotesAdapter extends RecyclerView.Adapter<NotesAdapter.NoteViewHolder> {

    private List<Note> notes;
    private Context context;
    private OnNoteClickListener listener;

    private static final int[] NOTE_COLORS = {
        R.color.note_color_0,
        R.color.note_color_1,
        R.color.note_color_2,
        R.color.note_color_3,
        R.color.note_color_4
    };

    public interface OnNoteClickListener {
        void onNoteClick(Note note);
        void onNoteLongClick(Note note, int position);
    }

    public NotesAdapter(Context context, List<Note> notes, OnNoteClickListener listener) {
        this.context = context;
        this.notes = notes;
        this.listener = listener;
    }

    @Override
    public NoteViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(context).inflate(R.layout.item_note, parent, false);
        return new NoteViewHolder(v);
    }

    @Override
    public void onBindViewHolder(NoteViewHolder holder, int position) {
        final Note note = notes.get(position);

        holder.tvTitle.setText(note.getTitle().isEmpty() ? context.getString(R.string.untitled) : note.getTitle());
        holder.tvContent.setText(note.getContent());

        String date = DateFormat.format("dd/MM/yyyy", new Date(note.getTimestamp())).toString();
        holder.tvDate.setText(date);

        int colorRes = NOTE_COLORS[note.getColorIndex() % NOTE_COLORS.length];
        holder.cardRoot.setBackgroundColor(context.getResources().getColor(colorRes));

        holder.itemView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onNoteClick(note);
            }
        });

        final int pos = position;
        holder.itemView.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                listener.onNoteLongClick(note, pos);
                return true;
            }
        });
    }

    @Override
    public int getItemCount() {
        return notes.size();
    }

    public void updateNotes(List<Note> newNotes) {
        this.notes = newNotes;
        notifyDataSetChanged();
    }

    public void removeNote(int position) {
        notes.remove(position);
        notifyItemRemoved(position);
    }

    class NoteViewHolder extends RecyclerView.ViewHolder {
        View cardRoot;
        TextView tvTitle;
        TextView tvContent;
        TextView tvDate;

        NoteViewHolder(View itemView) {
            super(itemView);
            cardRoot = itemView.findViewById(R.id.card_root);
            tvTitle = (TextView) itemView.findViewById(R.id.tv_title);
            tvContent = (TextView) itemView.findViewById(R.id.tv_content);
            tvDate = (TextView) itemView.findViewById(R.id.tv_date);
        }
    }
}
