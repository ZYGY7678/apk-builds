package com.example.mitmachim;

import androidx.multidex.MultiDexApplication;

/**
 * MultiDexApplication is required here because core library desugaring
 * (used so OkHttp/Retrofit's Java 8-style code runs on KitKat's older ART)
 * only works on minSdk < 21 when MultiDex is enabled.
 */
public class MitmachimApp extends MultiDexApplication {
}
