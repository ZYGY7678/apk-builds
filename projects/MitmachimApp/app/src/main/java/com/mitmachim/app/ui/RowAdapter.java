package com.mitmachim.app.ui;

import android.support.annotation.NonNull;
import android.support.v7.widget.RecyclerView;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.mitmachim.app.R;

import java.util.List;

public class RowAdapter extends RecyclerView.Adapter<RowAdapter.RowVH> {

    public interface OnRowClick { void onClick(int position); }

    public static class Row {
        public final String title;
        public final String subtitle;
        public Row(String title, String subtitle) { this.title = title; this.subtitle = subtitle; }
    }

    private final List<Row> rows;
    private final OnRowClick listener;

    public RowAdapter(List<Row> rows, OnRowClick listener) {
        this.rows = rows;
        this.listener = listener;
    }

    @NonNull
    @Override
    public RowVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_row, parent, false);
        return new RowVH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull RowVH holder, int position) {
        Row row = rows.get(position);
        holder.title.setText(row.title);
        holder.subtitle.setText(row.subtitle);

        // D-Pad chaining: each row focuses the next/previous row explicitly,
        // so Up/Down always moves predictably through the list.
        holder.itemView.setNextFocusDownId(View.NO_ID);
        holder.itemView.setNextFocusUpId(View.NO_ID);
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onClick(holder.getAdapterPosition());
        });
        holder.itemView.setOnKeyListener((v, keyCode, event) -> false);
    }

    @Override
    public int getItemCount() { return rows.size(); }

    static class RowVH extends RecyclerView.ViewHolder {
        TextView title, subtitle;
        RowVH(View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.rowTitle);
            subtitle = itemView.findViewById(R.id.rowSubtitle);
        }
    }
}
