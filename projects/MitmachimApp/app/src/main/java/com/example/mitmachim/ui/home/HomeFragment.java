package com.example.mitmachim.ui.home;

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
import com.example.mitmachim.model.Category;
import com.example.mitmachim.model.HomeResponse;
import com.example.mitmachim.network.ApiService;
import com.example.mitmachim.network.RetrofitClient;
import com.example.mitmachim.ui.topic.TopicActivity;
import com.example.mitmachim.util.NetworkUtil;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class HomeFragment extends Fragment {

    private RecyclerView recyclerView;
    private SwipeRefreshLayout swipeRefresh;
    private TextView offlineBanner;
    private CategoryAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                              @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_home, container, false);

        recyclerView = root.findViewById(R.id.recyclerView);
        swipeRefresh = root.findViewById(R.id.swipeRefresh);
        offlineBanner = root.findViewById(R.id.tvOfflineBanner);

        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        // afterDescendants lets D-Pad "down" travel row-to-row instead of
        // jumping focus straight to the SwipeRefreshLayout container.
        recyclerView.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);

        adapter = new CategoryAdapter(category -> {
            TopicActivity.start(getContext(), category.cid, category.name);
        });
        recyclerView.setAdapter(adapter);

        swipeRefresh.setOnRefreshListener(this::loadCategories);
        loadCategories();

        return root;
    }

    private void loadCategories() {
        if (!NetworkUtil.isOnline(getContext())) {
            offlineBanner.setVisibility(View.VISIBLE);
            swipeRefresh.setRefreshing(false);
            return; // Adapter simply keeps whatever it last showed.
        }
        offlineBanner.setVisibility(View.GONE);

        ApiService api = RetrofitClient.getInstance(getContext()).create(ApiService.class);
        api.getHome().enqueue(new Callback<HomeResponse>() {
            @Override
            public void onResponse(Call<HomeResponse> call, Response<HomeResponse> response) {
                swipeRefresh.setRefreshing(false);
                if (response.isSuccessful() && response.body() != null) {
                    adapter.submitList(response.body().categories);
                }
            }

            @Override
            public void onFailure(Call<HomeResponse> call, Throwable t) {
                swipeRefresh.setRefreshing(false);
                offlineBanner.setVisibility(View.VISIBLE);
            }
        });
    }
}
