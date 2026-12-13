package com.example.mitmachim.network;

import android.content.Context;

import org.json.JSONException;
import org.json.JSONObject;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * NodeBB login flow, same two steps the website's own JS performs:
 *   1) GET /api/config  -> read "csrf_token"
 *   2) POST /login with username + password + _csrf, cookies included
 * On success the session cookie is stored by PrefsCookieJar and every
 * later request (posting, replying) is authenticated automatically.
 */
public class AuthRepository {

    public interface LoginCallback {
        void onSuccess();
        void onFailure(String message);
    }

    private final ApiService api;

    public AuthRepository(Context context) {
        this.api = RetrofitClient.getInstance(context).create(ApiService.class);
    }

    public void login(String username, String password, LoginCallback callback) {
        api.getConfig().enqueue(new Callback<ResponseBody>() {
            @Override
            public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                if (!response.isSuccessful() || response.body() == null) {
                    callback.onFailure("לא ניתן להתחבר לשרת");
                    return;
                }
                String csrfToken;
                try {
                    String json = response.body().string();
                    csrfToken = new JSONObject(json).getString("csrf_token");
                } catch (Exception e) {
                    callback.onFailure("שגיאה בקבלת אישור אבטחה (CSRF)");
                    return;
                }
                doLogin(username, password, csrfToken, callback);
            }

            @Override
            public void onFailure(Call<ResponseBody> call, Throwable t) {
                callback.onFailure("אין חיבור לאינטרנט");
            }
        });
    }

    private void doLogin(String username, String password, String csrf, LoginCallback callback) {
        api.login(username, password, csrf).enqueue(new Callback<ResponseBody>() {
            @Override
            public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                if (response.isSuccessful()) {
                    callback.onSuccess();
                } else if (response.code() == 403) {
                    callback.onFailure("שם משתמש או סיסמה שגויים");
                } else {
                    callback.onFailure("ההתחברות נכשלה (קוד " + response.code() + ")");
                }
            }

            @Override
            public void onFailure(Call<ResponseBody> call, Throwable t) {
                callback.onFailure("אין חיבור לאינטרנט");
            }
        });
    }

    public void logout(Context context) {
        RetrofitClient.getCookieJar().clear();
    }
}
