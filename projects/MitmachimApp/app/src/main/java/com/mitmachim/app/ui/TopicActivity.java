package com.mitmachim.app.ui;

import android.os.Bundle;
import android.support.v7.app.AppCompatActivity;
import android.support.v7.widget.LinearLayoutManager;
import android.support.v7.widget.RecyclerView;
import android.text.Html;
import android.view.View;
import android.widget.TextView;

import com.mitmachim.app.R;
import com.mitmachim.app.api.ApiClient;
import com.mitmachim.app.model.Post;
import com.mitmachim.app.model.TopicResponse;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class TopicActivity extends AppCompatActivity {

    public static final String EXTRA_TID = "tid";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_topic);

        int tid = getIntent().getIntExtra(EXTRA_TID, -1);
        TextView topicTitle = findViewById(R.id.topicTitle);
        RecyclerView contentList = findViewById(R.id.contentList);
        TextView statusText = findViewById(R.id.statusText);
        TextView offlineBanner = findViewById(R.id.offlineBanner);
        contentList.setLayoutManager(new LinearLayoutManager(this));

        if (tid < 0) {
            offlineBanner.setVisibility(View.VISIBLE);
            return;
        }

        ApiClient.get().getTopic(tid).enqueue(new Callback<TopicResponse>() {
            @Override
            public void onResponse(Call<TopicResponse> call, Response<TopicResponse> response) {
                if (!response.isSuccessful() || response.body() == null) {
                    statusText.setVisibility(View.GONE);
                    offlineBanner.setVisibility(View.VISIBLE);
                    return;
                }
                topicTitle.setText(response.body().title);

                List<Post> posts = response.body().posts;
                List<RowAdapter.Row> rows = new ArrayList<>();
                if (posts != null) {
                    for (Post p : posts) {
                        String author = p.user != null ? p.user.username : "";
                        String content = p.content != null
                                ? Html.fromHtml(p.content).toString().trim()
                                : "";
                        rows.add(new RowAdapter.Row(author, content));
                    }
                }
                statusText.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
                if (rows.isEmpty()) statusText.setText(R.string.empty_list);
                // Posts aren't clickable navigation targets, just content.
                contentList.setAdapter(new RowAdapter(rows, position -> { }));
            }

            @Override
            public void onFailure(Call<TopicResponse> call, Throwable t) {
                statusText.setVisibility(View.GONE);
                offlineBanner.setVisibility(View.VISIBLE);
            }
        });
    }
}