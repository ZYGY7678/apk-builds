package com.example.mitmachim.ui.recent;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mitmachim.R;
import com.example.mitmachim.model.Topic;

import java.util.ArrayList;
import java.util.List;

public class TopicAdapter extends RecyclerView.Adapter<TopicAdapter.VH> {

    public interface OnTopicClick {
        void onClick(Topic topic);
    }

    private final List<Topic> items = new ArrayList<>();
    private final OnTopicClick listener;

    public TopicAdapter(OnTopicClick listener) {
        this.listener = listener;
    }

    public void submitList(List<Topic> topics) {
        items.clear();
        if (topics != null) items.addAll(topics);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_topic, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Topic t = items.get(position);
        holder.title.setText(t.title);
        String author = (t.user != null && t.user.username != null) ? t.user.username : "אנונימי";
        holder.meta.setText(String.format("נכתב ע״י %s · %d תגובות", author, t.postCount));
        holder.itemView.setOnClickListener(v -> listener.onClick(t));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView title, meta;
        VH(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.tvTopicTitle);
            meta = itemView.findViewById(R.id.tvTopicMeta);
        }
    }
}
