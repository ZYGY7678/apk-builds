package com.example.mitmachim.ui.topic;

import android.text.Html;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mitmachim.R;
import com.example.mitmachim.model.Post;

import java.util.ArrayList;
import java.util.List;

public class PostAdapter extends RecyclerView.Adapter<PostAdapter.VH> {

    private final List<Post> items = new ArrayList<>();

    public void submitList(List<Post> posts) {
        items.clear();
        if (posts != null) items.addAll(posts);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_post, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Post p = items.get(position);
        String author = (p.user != null && p.user.username != null) ? p.user.username : "אנונימי";
        holder.author.setText(author);
        // NodeBB post "content" is HTML — render it as plain-ish text.
        CharSequence html = Html.fromHtml(p.content == null ? "" : p.content);
        holder.content.setText(html);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView author, content;
        VH(@NonNull View itemView) {
            super(itemView);
            author = itemView.findViewById(R.id.tvPostAuthor);
            content = itemView.findViewById(R.id.tvPostContent);
        }
    }
}
