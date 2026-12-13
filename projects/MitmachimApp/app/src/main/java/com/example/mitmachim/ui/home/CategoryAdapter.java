package com.example.mitmachim.ui.home;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mitmachim.R;
import com.example.mitmachim.model.Category;

import java.util.ArrayList;
import java.util.List;

public class CategoryAdapter extends RecyclerView.Adapter<CategoryAdapter.VH> {

    public interface OnCategoryClick {
        void onClick(Category category);
    }

    private final List<Category> items = new ArrayList<>();
    private final OnCategoryClick listener;

    public CategoryAdapter(OnCategoryClick listener) {
        this.listener = listener;
    }

    public void submitList(List<Category> categories) {
        items.clear();
        if (categories != null) items.addAll(categories);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_category, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Category c = items.get(position);
        holder.name.setText(c.name);
        holder.stats.setText(String.format("%,d נושאים · %,d פוסטים", c.topicCount, c.postCount));

        // Row is focusable (set in XML) so physical D-Pad / keypad "up/down"
        // keys move between categories, and the center/OK key triggers this:
        holder.itemView.setOnClickListener(v -> listener.onClick(c));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView name, stats;
        VH(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.tvCategoryName);
            stats = itemView.findViewById(R.id.tvCategoryStats);
        }
    }
}
