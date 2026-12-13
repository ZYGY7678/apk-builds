package com.simplelauncher.app;

import android.content.Context;
import android.content.Intent;
import android.support.v4.view.PagerAdapter;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the home screen's swipeable pages, 4 squares per page, from
 * whichever widgets are currently enabled in HomePrefs. Nothing here
 * talks to the system launcher — this only lays out our own tiles.
 */
public class HomePagerAdapter extends PagerAdapter {

    private final Context context;
    private final List<List<WidgetRegistry.WidgetDef>> pages = new ArrayList<>();

    public HomePagerAdapter(Context context) {
        this.context = context;
        rebuild();
    }

    public void rebuild() {
        pages.clear();
        List<String> enabledIds = HomePrefs.getEnabledIds(context);
        List<WidgetRegistry.WidgetDef> enabledWidgets = new ArrayList<>();
        for (String id : enabledIds) {
            WidgetRegistry.WidgetDef def = WidgetRegistry.byId(id);
            if (def != null) enabledWidgets.add(def);
        }
        if (enabledWidgets.isEmpty()) {
            enabledWidgets.add(WidgetRegistry.byId("settings"));
        }
        for (int i = 0; i < enabledWidgets.size(); i += 4) {
            int end = Math.min(i + 4, enabledWidgets.size());
            pages.add(new ArrayList<>(enabledWidgets.subList(i, end)));
        }
        notifyDataSetChanged();
    }

    public int getPageCount() {
        return pages.size();
    }

    @Override
    public int getCount() {
        return pages.size();
    }

    @Override
    public boolean isViewFromObject(View view, Object object) {
        return view == object;
    }

    @Override
    public Object instantiateItem(ViewGroup container, int position) {
        View page = LayoutInflater.from(context).inflate(R.layout.page_grid, container, false);
        List<WidgetRegistry.WidgetDef> widgets = pages.get(position);

        int[] slotIds = {R.id.slot_0, R.id.slot_1, R.id.slot_2, R.id.slot_3};
        for (int i = 0; i < slotIds.length; i++) {
            View slot = page.findViewById(slotIds[i]);
            if (i < widgets.size()) {
                final WidgetRegistry.WidgetDef def = widgets.get(i);
                TextView icon = (TextView) slot.findViewById(R.id.tile_icon);
                icon.setText(def.icon);
                slot.setVisibility(View.VISIBLE);
                slot.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        context.startActivity(new Intent(context, def.targetActivity)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    }
                });
            } else {
                slot.setVisibility(View.INVISIBLE);
                slot.setOnClickListener(null);
            }
        }

        container.addView(page);
        return page;
    }

    @Override
    public void destroyItem(ViewGroup container, int position, Object object) {
        container.removeView((View) object);
    }
}
