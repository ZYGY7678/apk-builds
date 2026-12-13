package com.example.mitmachim.ui.recent;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.mitmachim.R;
import com.example.mitmachim.model.TopicListResponse;
import com.example.mitmachim.network.ApiService;
import com.example.mitmachim.network.RetrofitClient;
import com.example.mitmachim.ui.topic.TopicActivity;
import com.example.mitmachim.util.NetworkUtil;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class TopicListFragment extends Fragment {

    public static final String MODE_RECENT = "recent";
    public static final String MODE_POPULAR = "popular";
    private static final String ARG_MODE = "arg_mode";

    private String mode = MODE_RECENT;
    private TopicAdapter adapter;
    private SwipeRefreshLayout swipeRefresh;
    private TextView offlineBanner;

    public static TopicListFragment newInstance(String mode) {
        TopicListFragment f = new TopicListFragment();
        Bundle args = new Bundle();
        args.putString(ARG_MODE, mode);
        f.setArguments(args);
        return f;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            mode = getArguments().getString(ARG_MODE, MODE_RECENT);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                              @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_home, container, false); // reuse layout
        RecyclerView recyclerView = root.findViewById(R.id.recyclerView);
        swipeRefresh = root.findViewById(R.id.swipeRefresh);
        offlineBanner = root.findViewById(R.id.tvOfflineBanner);

        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        recyclerView.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);

        adapter = new TopicAdapter(topic -> TopicActivity.startTopic(getContext(), topic.tid, topic.title));
        recyclerView.setAdapter(adapter);

        swipeRefresh.setOnRefreshListener(this::load);
        load();
        return root;
    }

    private void load() {
        if (!NetworkUtil.isOnline(getContext())) {
            offlineBanner.setVisibility(View.VISIBLE);
            swipeRefresh.setRefreshing(false);
            return;
        }
        offlineBanner.setVisibility(View.GONE);

        ApiService api = RetrofitClient.getInstance(getContext()).create(ApiService.class);
        Call<TopicListResponse> call = MODE_POPULAR.equals(mode) ? api.getPopular() : api.getRecent();
        call.enqueue(new Callback<TopicListResponse>() {
            @Override
            public void onResponse(Call<TopicListResponse> call, Response<TopicListResponse> response) {
                swipeRefresh.setRefreshing(false);
                if (response.isSuccessful() && response.body() != null) {
                    adapter.submitList(response.body().topics);
                }
            }

            @Override
            public void onFailure(Call<TopicListResponse> call, Throwable t) {
                swipeRefresh.setRefreshing(false);
                offlineBanner.setVisibility(View.VISIBLE);
            }
        });
    }
}
