package com.smsgroups.app.ui;

import android.app.AlertDialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import com.smsgroups.app.R;
import com.smsgroups.app.ai.GeminiClient;
import com.smsgroups.app.model.AiMessage;
import com.smsgroups.app.util.Prefs;
import com.smsgroups.app.util.ThemeUtil;

import java.util.ArrayList;
import java.util.List;

/** A chat screen against the Gemini API, styled like a regular SMS conversation. */
public class AiChatActivity extends BaseActivity {

    private static final String DEFAULT_MODEL = "gemini-2.0-flash";

    private ListView list;
    private AiChatAdapter adapter;
    private EditText input;
    private final List<AiMessage> messages = new ArrayList<>();
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean waiting = false;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ai_chat);
        setTitle(R.string.ai_chat_title);
        if (getActionBar() != null) getActionBar().setDisplayHomeAsUpEnabled(true);

        list = findViewById(R.id.list);
        list.setEmptyView(findViewById(R.id.empty));
        adapter = new AiChatAdapter(this, ThemeUtil.isDark(this), getString(R.string.ai_chat_title));
        list.setAdapter(adapter);

        input = findViewById(R.id.input);
        findViewById(R.id.send).setOnClickListener(v -> send());

        if (Prefs.get(this).aiApiKey().length() == 0) {
            promptForApiKey(true);
        }
    }

    private void send() {
        String key = Prefs.get(this).aiApiKey();
        if (key.length() == 0) { promptForApiKey(true); return; }

        String text = input.getText().toString().trim();
        if (text.length() == 0 || waiting) return;

        input.setText("");
        AiMessage userMsg = new AiMessage(text, true, System.currentTimeMillis());
        messages.add(userMsg);

        AiMessage pending = new AiMessage("", false, System.currentTimeMillis());
        pending.pending = true;
        messages.add(pending);
        refresh();
        waiting = true;
        com.smsgroups.app.util.SoundUtil.playSend(this);

        final List<AiMessage> historySnapshot = new ArrayList<>(messages);
        historySnapshot.remove(historySnapshot.size() - 1); // drop the pending placeholder
        String model = Prefs.get(this).aiModel();

        new Thread(() -> GeminiClient.send(key, model, historySnapshot, new GeminiClient.Callback() {
            @Override public void onSuccess(String replyText) {
                main.post(() -> {
                    try {
                        messages.remove(pending);
                        userMsg.status = AiMessage.ST_DELIVERED;
                        messages.add(new AiMessage(replyText, false, System.currentTimeMillis()));
                        waiting = false;
                        refresh();
                        com.smsgroups.app.util.SoundUtil.playReceive(AiChatActivity.this);
                    } catch (Exception e) {
                        waiting = false;
                        Toast.makeText(AiChatActivity.this, String.valueOf(e.getMessage()), Toast.LENGTH_LONG).show();
                    }
                });
            }
            @Override public void onError(String message) {
                main.post(() -> {
                    try {
                        messages.remove(pending);
                        waiting = false;
                        refresh();
                    } catch (Exception ignored) {
                        waiting = false;
                    }
                    Toast.makeText(AiChatActivity.this, message, Toast.LENGTH_LONG).show();
                });
            }
        })).start();
    }

    private void refresh() {
        adapter.setData(messages);
        list.post(() -> list.setSelection(adapter.getCount() - 1));
    }

    // --------------------------------------------------------------- API key

    private void promptForApiKey(boolean explainFirst) {
        final EditText field = new EditText(this);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        field.setText(Prefs.get(this).aiApiKey());
        field.setHint(R.string.ai_api_key_hint);
        int pad = dp(16);
        field.setPadding(pad, pad, pad, pad);

        TextView msg = new TextView(this);
        msg.setText(R.string.ai_api_key_explain);
        msg.setPadding(pad, pad, pad, 0);
        msg.setAutoLinkMask(android.text.util.Linkify.WEB_URLS);
        msg.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());

        TextView linkBtn = new TextView(this);
        linkBtn.setText(R.string.ai_api_key_open_link);
        linkBtn.setPadding(pad, pad / 2, pad, pad / 2);
        linkBtn.setTextColor(0xFF1E88E5);
        linkBtn.setClickable(true);
        linkBtn.setFocusable(true);
        linkBtn.setOnClickListener(v -> {
            try {
                startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                        android.net.Uri.parse("https://mitmachim.top/post/1207480")));
            } catch (Exception e) {
                Toast.makeText(this, e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });

        android.widget.LinearLayout wrap = new android.widget.LinearLayout(this);
        wrap.setOrientation(android.widget.LinearLayout.VERTICAL);
        wrap.addView(msg);
        wrap.addView(linkBtn);
        wrap.addView(field);

        new AlertDialog.Builder(this)
                .setTitle(R.string.ai_api_key_title)
                .setView(wrap)
                .setPositiveButton(R.string.save, (d, w) -> {
                    String key = field.getText().toString().trim();
                    Prefs.get(this).setAiApiKey(key);
                    if (key.length() == 0) {
                        Toast.makeText(this, R.string.ai_api_key_missing, Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    // ------------------------------------------------------------------ Menu

    @Override public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_ai_chat, menu);
        return true;
    }

    @Override public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == android.R.id.home) { finish(); return true; }
        if (id == R.id.action_ai_api_key) { promptForApiKey(false); return true; }
        if (id == R.id.action_ai_clear) { confirmClear(); return true; }
        return super.onOptionsItemSelected(item);
    }

    private void confirmClear() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.clear_messages)
                .setMessage(R.string.delete_group_confirm)
                .setPositiveButton(R.string.delete, (d, w) -> { messages.clear(); refresh(); })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
