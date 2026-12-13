package com.keyplayer.app.service;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.os.Bundle;

/** שלב 16: בסיס משותף לשלושת הווידג'טים. כל העבודה ב-WidgetUpdater. */
public abstract class WidgetBase extends AppWidgetProvider {
    @Override
    public void onEnabled(Context c) {
        WidgetUpdater.ensure(c);
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        WidgetUpdater.ensure(c);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle options) {
        WidgetUpdater.ensure(c);
    }
}