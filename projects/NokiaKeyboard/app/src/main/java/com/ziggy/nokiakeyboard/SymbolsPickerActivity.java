package com.ziggy.nokiakeyboard;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class SymbolsPickerActivity extends Activity {

    private GridView mGrid;
    private List<String> mSymbolList;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_symbols_picker);

        mGrid = (GridView) findViewById(R.id.symbols_grid);
        mSymbolList = buildSymbolList();

        mGrid.setAdapter(new SymbolAdapter());
        mGrid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                String sym = mSymbolList.get(position);
                if (NokiaKeyboardService.sInstance != null) {
                    NokiaKeyboardService.sInstance.insertEmoji(sym);
                }
                finish();
            }
        });

        mGrid.requestFocus();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            finish();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private List<String> buildSymbolList() {
        List<String> list = new ArrayList<String>();

        // Punctuation
        list.add("!"); list.add("?"); list.add("."); list.add(",");
        list.add(";"); list.add(":"); list.add("'"); list.add("\"");
        list.add("`"); list.add("~"); list.add("-"); list.add("_");
        list.add("/"); list.add("\\"); list.add("|"); list.add("@");

        // Math / number symbols
        list.add("+"); list.add("-"); list.add("="); list.add("*");
        list.add("%"); list.add("^"); list.add("<"); list.add(">");
        list.add("\u00B1"); // ±
        list.add("\u00D7"); // ×
        list.add("\u00F7"); // ÷
        list.add("\u2260"); // ≠
        list.add("\u2264"); // ≤
        list.add("\u2265"); // ≥
        list.add("\u221E"); // ∞
        list.add("\u221A"); // √

        // Currency
        list.add("$"); list.add("\u20AC"); // €
        list.add("\u00A3"); // £
        list.add("\u00A5"); // ¥
        list.add("\u20AA"); // ₪ (shekel)
        list.add("\u00A2"); // ¢
        list.add("\u20BF"); // ₿

        // Brackets
        list.add("("); list.add(")");
        list.add("["); list.add("]");
        list.add("{"); list.add("}");
        list.add("\u2039"); // ‹
        list.add("\u203A"); // ›
        list.add("\u00AB"); // «
        list.add("\u00BB"); // »

        // Arrows
        list.add("\u2190"); // ←
        list.add("\u2192"); // →
        list.add("\u2191"); // ↑
        list.add("\u2193"); // ↓
        list.add("\u2194"); // ↔
        list.add("\u21D0"); // ⇐
        list.add("\u21D2"); // ⇒
        list.add("\u21D4"); // ⇔

        // Misc special
        list.add("#"); list.add("&");
        list.add("\u00A7"); // §
        list.add("\u00B6"); // ¶
        list.add("\u00A9"); // ©
        list.add("\u00AE"); // ®
        list.add("\u2122"); // ™
        list.add("\u2020"); // †
        list.add("\u2021"); // ‡
        list.add("\u2022"); // •
        list.add("\u2026"); // …
        list.add("\u2030"); // ‰
        list.add("\u00B0"); // °
        list.add("\u00B5"); // µ
        list.add("\u03C0"); // π
        list.add("\u03A3"); // Σ
        list.add("\u03A9"); // Ω
        list.add("\u0394"); // Δ
        list.add("\u03B1"); // α
        list.add("\u03B2"); // β
        list.add("\u03B3"); // γ

        // Line / geometry
        list.add("\u2500"); // ─
        list.add("\u2502"); // │
        list.add("\u250C"); // ┌
        list.add("\u2510"); // ┐
        list.add("\u2514"); // └
        list.add("\u2518"); // ┘
        list.add("\u253C"); // ┼
        list.add("\u2588"); // █
        list.add("\u2591"); // ░
        list.add("\u25A0"); // ■
        list.add("\u25A1"); // □
        list.add("\u25CF"); // ●
        list.add("\u25CB"); // ○
        list.add("\u25B2"); // ▲
        list.add("\u25BC"); // ▼
        list.add("\u25C6"); // ◆

        // Quotes & dashes
        list.add("\u2018"); // '
        list.add("\u2019"); // '
        list.add("\u201C"); // "
        list.add("\u201D"); // "
        list.add("\u2013"); // –
        list.add("\u2014"); // —
        list.add("\u2015"); // ―
        list.add("\u00AD"); // soft hyphen
        list.add("\u2011"); // non-breaking hyphen

        // Music / misc fun
        list.add("\u266A"); // ♪
        list.add("\u266B"); // ♫
        list.add("\u266C"); // ♬
        list.add("\u2714"); // ✔
        list.add("\u2716"); // ✖
        list.add("\u2717"); // ✗
        list.add("\u2718"); // ✘
        list.add("\u2713"); // ✓
        list.add("\u2605"); // ★
        list.add("\u2606"); // ☆
        list.add("\u2764"); // ❤
        list.add("\u2665"); // ♥
        list.add("\u2660"); // ♠
        list.add("\u2663"); // ♣
        list.add("\u2666"); // ♦
        list.add("\u2BC0"); // ⯀

        return list;
    }

    private class SymbolAdapter extends BaseAdapter {
        @Override
        public int getCount() { return mSymbolList.size(); }

        @Override
        public Object getItem(int position) { return mSymbolList.get(position); }

        @Override
        public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            TextView tv;
            if (convertView == null) {
                tv = new TextView(SymbolsPickerActivity.this);
                tv.setTextSize(20);
                tv.setPadding(6, 6, 6, 6);
                tv.setGravity(android.view.Gravity.CENTER);
                tv.setTextColor(0xFFFFFFFF);
                tv.setFocusable(true);
                tv.setBackgroundResource(android.R.drawable.list_selector_background);
            } else {
                tv = (TextView) convertView;
            }
            tv.setText(mSymbolList.get(position));
            return tv;
        }
    }
}
