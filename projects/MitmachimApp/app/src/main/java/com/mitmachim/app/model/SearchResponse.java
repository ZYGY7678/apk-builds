package com.mitmachim.app.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class SearchResponse {
    @SerializedName("posts") public List<Post> posts;
}
