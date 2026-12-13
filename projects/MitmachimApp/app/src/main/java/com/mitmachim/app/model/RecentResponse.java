package com.mitmachim.app.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class RecentResponse {
    @SerializedName("topics") public List<Topic> topics;
}
