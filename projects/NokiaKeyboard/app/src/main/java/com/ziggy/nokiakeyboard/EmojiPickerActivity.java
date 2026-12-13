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

public class EmojiPickerActivity extends Activity {

    private GridView mGrid;
    private List<String> mEmojiList;
    private EmojiAdapter mAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_emoji_picker);

        mGrid = (GridView) findViewById(R.id.emoji_grid);
        mEmojiList = buildEmojiList();
        mAdapter = new EmojiAdapter();
        mGrid.setAdapter(mAdapter);

        mGrid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                String emoji = mEmojiList.get(position);
                insertEmojiToKeyboard(emoji);
                finish();
            }
        });

        mGrid.requestFocus();
    }

    private void insertEmojiToKeyboard(String emoji) {
        // Try via service instance
        if (NokiaKeyboardService.sInstance != null) {
            NokiaKeyboardService.sInstance.insertEmoji(emoji);
        } else {
            // Fallback: broadcast result
            Intent result = new Intent();
            result.putExtra("emoji", emoji);
            setResult(RESULT_OK, result);
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            finish();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    /**
     * Build a comprehensive list of emoji that work on Android 4.4.4.
     * These are all from the Basic Multilingual Plane, within Android 4.4 emoji font support.
     */
    private List<String> buildEmojiList() {
        List<String> list = new ArrayList<String>();

        // Smileys & People
        list.add("\uD83D\uDE00"); // 😀
        list.add("\uD83D\uDE01"); // 😁
        list.add("\uD83D\uDE02"); // 😂
        list.add("\uD83D\uDE03"); // 😃
        list.add("\uD83D\uDE04"); // 😄
        list.add("\uD83D\uDE05"); // 😅
        list.add("\uD83D\uDE06"); // 😆
        list.add("\uD83D\uDE09"); // 😉
        list.add("\uD83D\uDE0A"); // 😊
        list.add("\uD83D\uDE0B"); // 😋
        list.add("\uD83D\uDE0C"); // 😌
        list.add("\uD83D\uDE0D"); // 😍
        list.add("\uD83D\uDE0F"); // 😏
        list.add("\uD83D\uDE12"); // 😒
        list.add("\uD83D\uDE13"); // 😓
        list.add("\uD83D\uDE14"); // 😔
        list.add("\uD83D\uDE16"); // 😖
        list.add("\uD83D\uDE18"); // 😘
        list.add("\uD83D\uDE1A"); // 😚
        list.add("\uD83D\uDE1C"); // 😜
        list.add("\uD83D\uDE1D"); // 😝
        list.add("\uD83D\uDE1E"); // 😞
        list.add("\uD83D\uDE20"); // 😠
        list.add("\uD83D\uDE21"); // 😡
        list.add("\uD83D\uDE22"); // 😢
        list.add("\uD83D\uDE23"); // 😣
        list.add("\uD83D\uDE24"); // 😤
        list.add("\uD83D\uDE25"); // 😥
        list.add("\uD83D\uDE28"); // 😨
        list.add("\uD83D\uDE29"); // 😩
        list.add("\uD83D\uDE2A"); // 😪
        list.add("\uD83D\uDE2B"); // 😫
        list.add("\uD83D\uDE2D"); // 😭
        list.add("\uD83D\uDE30"); // 😰
        list.add("\uD83D\uDE31"); // 😱
        list.add("\uD83D\uDE32"); // 😲
        list.add("\uD83D\uDE33"); // 😳
        list.add("\uD83D\uDE35"); // 😵
        list.add("\uD83D\uDE37"); // 😷
        list.add("\uD83D\uDE38"); // 😸
        list.add("\uD83D\uDE39"); // 😹
        list.add("\uD83D\uDE3A"); // 😺
        list.add("\uD83D\uDE3B"); // 😻
        list.add("\uD83D\uDE3C"); // 😼
        list.add("\uD83D\uDE3D"); // 😽
        list.add("\uD83D\uDE3E"); // 😾
        list.add("\uD83D\uDE3F"); // 😿
        list.add("\uD83D\uDE40"); // 🙀
        list.add("\uD83D\uDE45"); // 🙅
        list.add("\uD83D\uDE46"); // 🙆
        list.add("\uD83D\uDE47"); // 🙇
        list.add("\uD83D\uDE48"); // 🙈
        list.add("\uD83D\uDE49"); // 🙉
        list.add("\uD83D\uDE4A"); // 🙊
        list.add("\uD83D\uDE4B"); // 🙋
        list.add("\uD83D\uDE4C"); // 🙌
        list.add("\uD83D\uDE4D"); // 🙍
        list.add("\uD83D\uDE4E"); // 🙎
        list.add("\uD83D\uDE4F"); // 🙏

        // Hand gestures
        list.add("\uD83D\uDC4D"); // 👍
        list.add("\uD83D\uDC4E"); // 👎
        list.add("\uD83D\uDC4F"); // 👏
        list.add("\uD83D\uDC50"); // 👐
        list.add("\uD83D\uDC46"); // 👆
        list.add("\uD83D\uDC47"); // 👇
        list.add("\uD83D\uDC48"); // 👈
        list.add("\uD83D\uDC49"); // 👉
        list.add("\u261D");       // ☝
        list.add("\uD83D\uDC4A"); // 👊
        list.add("\uD83D\uDC4B"); // 👋
        list.add("\uD83D\uDC4C"); // 👌
        list.add("\uD83D\uDC51"); // 👑
        list.add("\uD83D\uDC52"); // 👒
        list.add("\uD83D\uDC53"); // 👓

        // Hearts & symbols
        list.add("\u2764");       // ❤
        list.add("\uD83D\uDC93"); // 💓
        list.add("\uD83D\uDC94"); // 💔
        list.add("\uD83D\uDC95"); // 💕
        list.add("\uD83D\uDC96"); // 💖
        list.add("\uD83D\uDC97"); // 💗
        list.add("\uD83D\uDC98"); // 💘
        list.add("\uD83D\uDC99"); // 💙
        list.add("\uD83D\uDC9A"); // 💚
        list.add("\uD83D\uDC9B"); // 💛
        list.add("\uD83D\uDC9C"); // 💜
        list.add("\uD83D\uDC9D"); // 💝
        list.add("\uD83D\uDC9E"); // 💞
        list.add("\uD83D\uDC9F"); // 💟
        list.add("\u2665");       // ♥
        list.add("\u2666");       // ♦
        list.add("\u2660");       // ♠
        list.add("\u2663");       // ♣
        list.add("\u2605");       // ★
        list.add("\u2606");       // ☆
        list.add("\u2B50");       // ⭐
        list.add("\uD83D\uDCAB"); // 💫
        list.add("\uD83D\uDCA5"); // 💥
        list.add("\uD83D\uDCA6"); // 💦
        list.add("\uD83D\uDCA7"); // 💧
        list.add("\uD83D\uDD25"); // 🔥
        list.add("\uD83C\uDF0A"); // 🌊

        // Nature & animals
        list.add("\uD83D\uDC36"); // 🐶
        list.add("\uD83D\uDC31"); // 🐱
        list.add("\uD83D\uDC2D"); // 🐭
        list.add("\uD83D\uDC39"); // 🐹
        list.add("\uD83D\uDC30"); // 🐰
        list.add("\uD83D\uDC3A"); // 🐺
        list.add("\uD83D\uDC3B"); // 🐻
        list.add("\uD83D\uDC37"); // 🐷
        list.add("\uD83D\uDC28"); // 🐨
        list.add("\uD83D\uDC2F"); // 🐯
        list.add("\uD83D\uDC3C"); // 🐼
        list.add("\uD83D\uDC27"); // 🐧
        list.add("\uD83D\uDC26"); // 🐦
        list.add("\uD83D\uDC24"); // 🐤
        list.add("\uD83D\uDC22"); // 🐢
        list.add("\uD83D\uDC1B"); // 🐛
        list.add("\uD83D\uDC1D"); // 🐝
        list.add("\uD83D\uDC1E"); // 🐞
        list.add("\uD83D\uDC0D"); // 🐍
        list.add("\uD83D\uDC20"); // 🐠
        list.add("\uD83D\uDC2C"); // 🐬
        list.add("\uD83D\uDC33"); // 🐳
        list.add("\uD83D\uDC0B"); // 🐋

        // Food
        list.add("\uD83C\uDF4E"); // 🍎
        list.add("\uD83C\uDF4C"); // 🍌
        list.add("\uD83C\uDF53"); // 🍓
        list.add("\uD83C\uDF55"); // 🍕
        list.add("\uD83C\uDF54"); // 🍔
        list.add("\uD83C\uDF5C"); // 🍜
        list.add("\uD83C\uDF63"); // 🍣
        list.add("\uD83C\uDF70"); // 🎰 (cake)
        list.add("\uD83C\uDF6B"); // 🍫
        list.add("\uD83C\uDF6C"); // 🍬
        list.add("\uD83C\uDF6D"); // 🍭
        list.add("\uD83C\uDF7A"); // 🍺
        list.add("\uD83C\uDF7B"); // 🍻
        list.add("\u2615");       // ☕
        list.add("\uD83C\uDF79"); // 🍹

        // Travel & places
        list.add("\uD83D\uDE97"); // 🚗
        list.add("\uD83D\uDE95"); // 🚕
        list.add("\uD83D\uDE8C"); // 🚌
        list.add("\uD83D\uDE82"); // 🚂
        list.add("\uD83D\uDEB2"); // 🚲
        list.add("\u2708");       // ✈
        list.add("\uD83D\uDE80"); // 🚀
        list.add("\uD83C\uDFE0"); // 🏠
        list.add("\uD83C\uDFE2"); // 🏢
        list.add("\uD83C\uDF0D"); // 🌍
        list.add("\uD83C\uDF0E"); // 🌎
        list.add("\uD83C\uDF0F"); // 🌏
        list.add("\uD83C\uDF11"); // 🌑
        list.add("\uD83C\uDF1F"); // 🌟
        list.add("\u2600");       // ☀
        list.add("\u26C5");       // ⛅
        list.add("\u2614");       // ☔
        list.add("\u26A1");       // ⚡
        list.add("\u2744");       // ❄
        list.add("\uD83C\uDF08"); // 🌈

        // Activities
        list.add("\u26BD");       // ⚽
        list.add("\uD83C\uDFC0"); // 🏀
        list.add("\uD83C\uDFC8"); // 🏈
        list.add("\u26BE");       // ⚾
        list.add("\uD83C\uDFBE"); // 🎾
        list.add("\uD83C\uDFB5"); // 🎵
        list.add("\uD83C\uDFB6"); // 🎶
        list.add("\uD83C\uDFB8"); // 🎸
        list.add("\uD83C\uDFAE"); // 🎮
        list.add("\uD83C\uDFA8"); // 🎨
        list.add("\uD83D\uDCF7"); // 📷
        list.add("\uD83D\uDCF1"); // 📱
        list.add("\uD83D\uDCBB"); // 💻
        list.add("\u260E");       // ☎
        list.add("\uD83D\uDCE7"); // 📧
        list.add("\uD83D\uDCE8"); // 📨
        list.add("\uD83D\uDCEC"); // 📬
        list.add("\uD83D\uDCF0"); // 📰

        // Misc symbols
        list.add("\u2714");       // ✔
        list.add("\u2716");       // ✖
        list.add("\u2795");       // ➕
        list.add("\u2796");       // ➖
        list.add("\u2757");       // ❗
        list.add("\u2753");       // ❓
        list.add("\uD83D\uDD51"); // 🕑
        list.add("\uD83D\uDCA4"); // 💤
        list.add("\uD83D\uDCE2"); // 📢
        list.add("\uD83D\uDD14"); // 🔔
        list.add("\uD83D\uDD12"); // 🔒
        list.add("\uD83D\uDD13"); // 🔓
        list.add("\uD83D\uDD0D"); // 🔍
        list.add("\uD83D\uDCA1"); // 💡
        list.add("\uD83D\uDCB0"); // 💰
        list.add("\uD83D\uDCB3"); // 💳
        list.add("\uD83C\uDF81"); // 🎁
        list.add("\uD83C\uDF89"); // 🎉

        return list;
    }

    // ---- Adapter ----

    private class EmojiAdapter extends BaseAdapter {
        @Override
        public int getCount() { return mEmojiList.size(); }

        @Override
        public Object getItem(int position) { return mEmojiList.get(position); }

        @Override
        public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            TextView tv;
            if (convertView == null) {
                tv = new TextView(EmojiPickerActivity.this);
                tv.setTextSize(24);
                tv.setPadding(4, 4, 4, 4);
                tv.setGravity(android.view.Gravity.CENTER);
                tv.setFocusable(true);
                tv.setBackgroundResource(android.R.drawable.list_selector_background);
            } else {
                tv = (TextView) convertView;
            }
            tv.setText(mEmojiList.get(position));
            return tv;
        }
    }
}
