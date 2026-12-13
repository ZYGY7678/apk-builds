package com.mitmachim.app.api;

import com.mitmachim.app.model.CategoryResponse;
import com.mitmachim.app.model.ConfigResponse;
import com.mitmachim.app.model.RecentResponse;
import com.mitmachim.app.model.SearchResponse;
import com.mitmachim.app.model.TopicResponse;

import retrofit2.Call;
import retrofit2.http.FormUrlEncoded;
import retrofit2.http.Field;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface NodeBBApi {

    @GET("api/")
    Call<CategoryResponse> getHome();

    @GET("api/category/{cid}")
    Call<CategoryResponse> getCategory(@Path("cid") int cid);

    @GET("api/topic/{tid}")
    Call<TopicResponse> getTopic(@Path("tid") int tid);

    @GET("api/recent")
    Call<RecentResponse> getRecent();

    @GET("api/popular")
    Call<RecentResponse> getPopular();

    @GET("api/unread")
    Call<RecentResponse> getUnread();

    // NodeBB exposes the csrf token (needed for login/POST requests) here.
    @GET("api/config")
    Call<ConfigResponse> getConfig();

    // NodeBB's built-in search endpoint.
    @GET("api/search")
    Call<SearchResponse> search(@Query("term") String term, @Query("in") String in);

    // Login uses NodeBB's standard form endpoint; session cookie + csrf
    // token are captured by the CookieJar in ApiClient, not returned here.
    @FormUrlEncoded
    @POST("login")
    Call<Void> login(@Field("username") String username,
                      @Field("password") String password,
                      @Field("_csrf") String csrf);
}
