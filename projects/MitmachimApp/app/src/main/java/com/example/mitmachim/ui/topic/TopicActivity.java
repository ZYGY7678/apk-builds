package com.example.mitmachim.ui.topic;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.ViewGroup;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.mitmachim.R;
import com.example.mitmachim.model.CategoryResponse;
import com.example.mitmachim.model.TopicResponse;
import com.example.mitmachim.network.ApiService;
import com.example.mitmachim.network.RetrofitClient;
import com.example.mitmachim.ui.recent.TopicAdapter;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class TopicActivity extends AppCompatActivity {

    private static final String EXTRA_MODE = "extra_mode";
    private static final String EXTRA_ID = "extra_id";
    private static final String EXTRA_TITLE = "extra_title";
    private static final String MODE_CATEGORY = "category";
    private static final String MODE_TOPIC = "topic";

    /** Open a category: shows the list of topics inside it. */
    public static void start(Context context, int cid, String title) {
        Intent i = new Intent(context, TopicActivity.class);
        i.putExtra(EXTRA_MODE, MODE_CATEGORY);
        i.putExtra(EXTRA_ID, cid);
        i.putExtra(EXTRA_TITLE, title);
        context.startActivity(i);
    }

    /** Open a topic: shows its posts/replies. */
    public static void startTopic(Context context, int tid, String title) {
        Intent i = new Intent(context, TopicActivity.class);
        i.putExtra(EXTRA_MODE, MODE_TOPIC);
        i.putExtra(EXTRA_ID, tid);
        i.putExtra(EXTRA_TITLE, title);
        context.startActivity(i);
    }

    private SwipeRefreshLayout swipeRefresh;
    private RecyclerView recyclerView;
    private String mode;
    private int id;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_topic);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        String title = getIntent().getStringExtra(EXTRA_TITLE);
        if (getSupportActionBar() != null) getSupportActionBar().setTitle(title);
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);

        mode = getIntent().getStringExtra(EXTRA_MODE);
        id = getIntent().getIntExtra(EXTRA_ID, 0);

        recyclerView = findViewById(R.id.recyclerView);
        swipeRefresh = findViewById(R.id.swipeRefresh);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);

        swipeRefresh.setOnRefreshListener(this::load);
        load();
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }

    private void load() {
        ApiService api = RetrofitClient.getInstance(this).create(ApiService.class);

        if (MODE_CATEGORY.equals(mode)) {
            TopicAdapter adapter = new TopicAdapter(topic ->
                    TopicActivity.startTopic(this, topic.tid, topic.title));
            recyclerView.setAdapter(adapter);

            api.getCategory(id).enqueue(new Callback<CategoryResponse>() {
                @Override
                public void onResponse(Call<CategoryResponse> call, Response<CategoryResponse> response) {
                    swipeRefresh.setRefreshing(false);
                    if (response.isSuccessful() && response.body() != null) {
                        adapter.submitList(response.body().topics);
                    }
                }

                @Override
                public void onFailure(Call<CategoryResponse> call, Throwable t) {
                    swipeRefresh.setRefreshing(false);
                }
            });

        } else {
            PostAdapter adapter = new PostAdapter();
            recyclerView.setAdapter(adapter);

            api.getTopic(id).enqueue(new Callback<TopicResponse>() {
                @Override
                public void onResponse(Call<TopicResponse> call, Response<TopicResponse> response) {
                    swipeRefresh.setRefreshing(false);
                    if (response.isSuccessful() && response.body() != null) {
                        adapter.submitList(response.body().posts);
                    }
                }

                @Override
                public void onFailure(Call<TopicResponse> call, Throwable t) {
                    swipeRefresh.setRefreshing(false);
                }
            });
        }
    }
}
