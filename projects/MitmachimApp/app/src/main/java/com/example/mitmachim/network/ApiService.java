package com.example.mitmachim.network;

import com.example.mitmachim.model.CategoryResponse;
import com.example.mitmachim.model.HomeResponse;
import com.example.mitmachim.model.TopicListResponse;
import com.example.mitmachim.model.TopicResponse;

import retrofit2.Call;
import retrofit2.http.Field;
import retrofit2.http.FormUrlEncoded;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Path;

/**
 * Every NodeBB page has a matching /api/... route that returns the exact
 * same data as JSON instead of rendered HTML — no separate "developer" key
 * is required for read access, this is the same public endpoint the site's
 * own front-end calls.
 */
public interface ApiService {

    @GET("api/")
    Call<HomeResponse> getHome();

    @GET("api/category/{cid}")
    Call<CategoryResponse> getCategory(@Path("cid") int cid);

    @GET("api/topic/{tid}")
    Call<TopicResponse> getTopic(@Path("tid") int tid);

    @GET("api/recent")
    Call<TopicListResponse> getRecent();

    @GET("api/popular")
    Call<TopicListResponse> getPopular();

    @GET("api/unsolved")
    Call<TopicListResponse> getUnsolved();

    // ---- Auth (session-cookie based, same as the browser does) ----

    // NodeBB requires a CSRF token fetched from /api/config before POSTing
    // to /login. NodeBBAuth wraps this two-step flow.
    @GET("api/config")
    Call<okhttp3.ResponseBody> getConfig();

    @FormUrlEncoded
    @POST("login")
    Call<okhttp3.ResponseBody> login(
            @Field("username") String username,
            @Field("password") String password,
            @Field("_csrf") String csrfToken
    );
}
