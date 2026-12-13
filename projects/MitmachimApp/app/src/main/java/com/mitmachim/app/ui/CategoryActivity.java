package com.mitmachim.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.support.v7.app.AppCompatActivity;
import android.support.v7.widget.LinearLayoutManager;
import android.support.v7.widget.RecyclerView;
import android.view.View;
import android.widget.TextView;

import com.mitmachim.app.R;
import com.mitmachim.app.api.ApiClient;
import com.mitmachim.app.model.CategoryResponse;
import com.mitmachim.app.model.Topic;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CategoryActivity extends AppCompatActivity {

    public static final String EXTRA_CID = "cid";

    private final List<Integer> rowTopicIds = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_category);

        int cid = getIntent().getIntExtra(EXTRA_CID, -1);
        RecyclerView contentList = findViewById(R.id.contentList);
        TextView statusText = findViewById(R.id.statusText);
        TextView offlineBanner = findViewById(R.id.offlineBanner);
        contentList.setLayoutManager(new LinearLayoutManager(this));

        if (cid < 0) {
            offlineBanner.setVisibility(View.VISIBLE);
            return;
        }

        ApiClient.get().getCategory(cid).enqueue(new Callback<CategoryResponse>() {
            @Override
            public void onResponse(Call<CategoryResponse> call, Response<CategoryResponse> response) {
                if (!response.isSuccessful() || response.body() == null) {
                    statusText.setVisibility(View.GONE);
                    offlineBanner.setVisibility(View.VISIBLE);
                    return;
                }
                if (response.body().name != null) setTitle(response.body().name);

                List<Topic> topics = response.body().topics;
                List<RowAdapter.Row> rows = new ArrayList<>();
                if (topics != null) {
                    for (Topic t : topics) {
                        String subtitle = t.postCount + " תגובות" +
                                (t.user != null ? " · " + t.user.username : "");
                        rows.add(new RowAdapter.Row(t.title, subtitle));
                        rowTopicIds.add(t.tid);
                    }
                }
                statusText.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
                if (rows.isEmpty()) statusText.setText(R.string.empty_list);
                contentList.setAdapter(new RowAdapter(rows, position -> {
                    if (position < 0 || position >= rowTopicIds.size()) return;
                    Intent i = new Intent(CategoryActivity.this, TopicActivity.class);
                    i.putExtra(TopicActivity.EXTRA_TID, rowTopicIds.get(position));
                    startActivity(i);
                }));
            }

            @Override
            public void onFailure(Call<CategoryResponse> call, Throwable t) {
                statusText.setVisibility(View.GONE);
                offlineBanner.setVisibility(View.VISIBLE);
            }
        });
    }
}