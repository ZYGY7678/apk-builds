package com.mitmachim.app.ui;

import android.os.Bundle;
import android.support.v7.app.AppCompatActivity;
import android.support.v7.widget.LinearLayoutManager;
import android.support.v7.widget.RecyclerView;
import android.text.Html;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import com.mitmachim.app.R;
import com.mitmachim.app.api.ApiClient;
import com.mitmachim.app.model.Post;
import com.mitmachim.app.model.SearchResponse;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SearchActivity extends AppCompatActivity {

    private final List<Integer> rowTopicIds = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_search);

        EditText searchInput = findViewById(R.id.searchInput);
        Button searchButton = findViewById(R.id.searchButton);
        RecyclerView contentList = findViewById(R.id.contentList);
        TextView statusText = findViewById(R.id.statusText);
        TextView offlineBanner = findViewById(R.id.offlineBanner);
        contentList.setLayoutManager(new LinearLayoutManager(this));

        searchButton.setOnClickListener(v -> {
            String term = searchInput.getText().toString().trim();
            if (TextUtils.isEmpty(term)) return;

            offlineBanner.setVisibility(View.GONE);
            statusText.setText(R.string.loading);
            statusText.setVisibility(View.VISIBLE);

            ApiClient.get().search(term, "posts").enqueue(new Callback<SearchResponse>() {
                @Override
                public void onResponse(Call<SearchResponse> call, Response<SearchResponse> response) {
                    if (!response.isSuccessful() || response.body() == null) {
                        statusText.setVisibility(View.GONE);
                        offlineBanner.setVisibility(View.VISIBLE);
                        return;
                    }
                    List<Post> posts = response.body().posts;
                    rowTopicIds.clear();
                    List<RowAdapter.Row> rows = new ArrayList<>();
                    if (posts != null) {
                        for (Post p : posts) {
                            String author = p.user != null ? p.user.username : "";
                            String content = p.content != null
                                    ? Html.fromHtml(p.content).toString().trim()
                                    : "";
                            rows.add(new RowAdapter.Row(author, content));
                            rowTopicIds.add(p.tid);
                        }
                    }
                    statusText.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
                    if (rows.isEmpty()) statusText.setText(R.string.empty_list);
                    contentList.setAdapter(new RowAdapter(rows, position -> {
                        if (position < 0 || position >= rowTopicIds.size()) return;
                        int tid = rowTopicIds.get(position);
                        if (tid <= 0) return;
                        android.content.Intent i = new android.content.Intent(SearchActivity.this, TopicActivity.class);
                        i.putExtra(TopicActivity.EXTRA_TID, tid);
                        startActivity(i);
                    }));
                }

                @Override
                public void onFailure(Call<SearchResponse> call, Throwable t) {
                    statusText.setVisibility(View.GONE);
                    offlineBanner.setVisibility(View.VISIBLE);
                }
            });
        });
    }
}