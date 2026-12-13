package com.simplelauncher.app;

import android.app.Activity;
import android.os.Bundle;
import android.widget.CheckedTextView;
import android.widget.ArrayAdapter;
import android.widget.ListView;

import java.util.ArrayList;
import java.util.List;

/**
 * Lets the user choose which squares appear on the home screen and in
 * what order (list order = home-screen order, 4 per page). Saved only
 * to local SharedPreferences via HomePrefs — nothing leaves the device.
 */
public class HomeEditActivity extends Activity {

    private List<WidgetRegistry.WidgetDef> allWidgets;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home_edit);

        allWidgets = WidgetRegistry.all();
        List<String> labels = new ArrayList<>();
        for (WidgetRegistry.WidgetDef w : allWidgets) {
            labels.add(w.icon + "   " + w.label);
        }

        final ListView listView = (ListView) findViewById(R.id.widgets_list);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_list_item_multiple_choice, labels);
        listView.setAdapter(adapter);
        listView.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE);

        List<String> enabled = HomePrefs.getEnabledIds(this);
        for (int i = 0; i < allWidgets.size(); i++) {
            if (enabled.contains(allWidgets.get(i).id)) {
                listView.setItemChecked(i, true);
            }
        }

        listView.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(android.widget.AdapterView<?> parent, android.view.View view, int position, long id) {
                boolean checked = listView.isItemChecked(position);
                HomePrefs.setEnabled(HomeEditActivity.this, allWidgets.get(position).id, checked);
            }
        });
    }
}