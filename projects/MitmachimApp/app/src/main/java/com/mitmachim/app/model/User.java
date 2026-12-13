package com.mitmachim.app.model;

import com.google.gson.annotations.SerializedName;

public class User {
    @SerializedName("uid") public int uid;
    @SerializedName("username") public String username;
    @SerializedName("picture") public String picture;
}
