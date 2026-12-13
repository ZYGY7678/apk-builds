package com.example.aiassist;

import android.accessibilityservice.AccessibilityService;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class AssistService extends AccessibilityService {
    private WindowManager wm;
    private TextView btn, btn2;
    private boolean shown, shown2, busy, watching;
    private final Handler h = new Handler(Looper.getMainLooper());
    private Set<String> lastLines = new HashSet<String>();
    private final List<String> sent = new ArrayList<String>();

    @Override protected void onServiceConnected() {
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        try {
            Rect kb = keyboardBounds();
            if (kb != null) showButtons(kb); else hideButtons();
        } catch (Exception ignored) {}
    }

    private Rect keyboardBounds() {
        for (AccessibilityWindowInfo w : getWindows()) {
            if (w.getType() == AccessibilityWindowInfo.TYPE_INPUT_METHOD) {
                Rect r = new Rect();
                w.getBoundsInScreen(r);
                if (r.height() > 0) return r;
            }
        }
        return null;
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private TextView makeBtn(String label, int color) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(22);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(0xFFFFFFFF);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        t.setBackground(g);
        t.setElevation(dp(6));
        return t;
    }

    private WindowManager.LayoutParams params(int x, int y) {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                dp(52), dp(52), WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.BOTTOM | Gravity.END;
        lp.x = x;
        lp.y = y;
        return lp;
    }

    private void showButtons(Rect kb) {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int y = Math.max(0, dm.heightPixels - kb.top) + dp(8);
        if (btn == null) {
            btn = makeBtn("✨", 0xFF6750A4);
            btn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { onClickAi(); }
            });
            btn2 = makeBtn(watching ? "⏹" : "📋", 0xFF2E7D32);
            btn2.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { toggleWatch(); }
            });
        }
        try {
            if (shown) wm.updateViewLayout(btn, params(dp(12), y)); else { wm.addView(btn, params(dp(12), y)); shown = true; }
            if (shown2) wm.updateViewLayout(btn2, params(dp(72), y)); else { wm.addView(btn2, params(dp(72), y)); shown2 = true; }
        } catch (Exception ignored) {}
    }

    private void hideButtons() {
        if (shown && btn != null) { try { wm.removeView(btn); } catch (Exception ignored) {} shown = false; }
        if (shown2 && btn2 != null) { try { wm.removeView(btn2); } catch (Exception ignored) {} shown2 = false; }
    }

    // ---------- page text ----------

    private static String norm(String s) { return s.trim().replaceAll("\\s+", " "); }

    private void collect(AccessibilityNodeInfo n, List<String> out, int depth, boolean detect) {
        if (n == null || depth > 60 || !n.isVisibleToUser()) return;
        if (detect) {
            CharSequence pk = n.getPackageName();
            if (pk != null && pk.toString().equals("com.android.systemui")) return;
            if (n.isEditable()) return;
        }
        if (!n.isPassword()) {
            CharSequence c = n.getText();
            if (c == null || c.length() == 0) c = n.getContentDescription();
            if (c != null && c.length() > 0) {
                String line = c.toString().trim();
                if (!line.isEmpty() && (out.isEmpty() || !out.get(out.size() - 1).equals(line))) out.add(line);
            }
        }
        for (int i = 0; i < n.getChildCount(); i++) collect(n.getChild(i), out, depth + 1, detect);
    }

    private List<String> lines(boolean detect) {
        List<String> out = new ArrayList<String>();
        for (AccessibilityWindowInfo w : getWindows()) {
            if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
            AccessibilityNodeInfo root = w.getRoot();
            if (root != null) collect(root, out, 0, detect);
        }
        return out;
    }

    private String pageText() {
        StringBuilder sb = new StringBuilder();
        for (String l : lines(false)) sb.append(l).append('\n');
        return sb.toString().trim();
    }

    /** True for lines that change on their own: clocks, dates, battery, presence labels. */
    private static boolean noise(String line) {
        String n = norm(line);
        String low = n.toLowerCase(Locale.ROOT);
        if (n.length() <= 16 && n.matches(".*\\d{1,2}[:.]\\d{2}.*")) return true;
        if (n.matches("^[\\d\\s%:.,/\\-+]*(am|pm|AM|PM)?$")) return true;
        String[] words = {"now", "עכשיו", "היום", "אתמול", "today", "yesterday", "online", "typing",
                "מקליד", "מקלידה", "מחובר", "מחוברת", "נראה לאחרונה", "last seen", "פעיל", "הקלד הודעה", "type a message"};
        for (String w : words) if (low.equals(w) || low.startsWith(w + " ")) return true;
        return false;
    }

    private List<String> detectLines() {
        List<String> res = new ArrayList<String>();
        for (String l : lines(true)) { String n = norm(l); if (!n.isEmpty() && !noise(n)) res.add(n); }
        return res;
    }

    private boolean isOwn(String line) {
        String n = norm(line);
        for (String s : sent) {
            if (n.equals(s)) return true;
            if (n.length() >= 4 && s.contains(n)) return true;
            if (s.length() >= 4 && n.contains(s)) return true;
        }
        return false;
    }

    private void rememberSent(String text) {
        sent.add(norm(text));
        for (String l : text.split("\n")) if (norm(l).length() >= 2) sent.add(norm(l));
        while (sent.size() > 40) sent.remove(0);
    }

    // ---------- watch / auto ----------

    private void setClip(String t) {
        ((ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE))
                .setPrimaryClip(ClipData.newPlainText("page", t));
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!watching) return;
            try {
                List<String> cur = detectLines();
                if (!cur.isEmpty()) {
                    String last = cur.get(cur.size() - 1);
                    boolean changed = !lastLines.contains(last) && !isOwn(last);
                    lastLines = new HashSet<String>(cur);
                    if (changed) {
                        String full = pageText();
                        setClip(full);
                        notifyChange(last);
                        SharedPreferences p = getSharedPreferences("cfg", MODE_PRIVATE);
                        if (p.getBoolean("auto", false)) autoReply(full, last);
                    }
                }
            } catch (Exception ignored) {}
            h.postDelayed(this, 20000);
        }
    };

    private void toggleWatch() {
        if (watching) {
            watching = false;
            h.removeCallbacks(tick);
            if (btn2 != null) btn2.setText("📋");
            toast("המעקב הופסק");
            return;
        }
        String t = pageText();
        if (t.isEmpty()) { toast("לא נמצא טקסט בדף"); return; }
        lastLines = new HashSet<String>(detectLines());
        setClip(t);
        watching = true;
        if (btn2 != null) btn2.setText("⏹");
        boolean auto = getSharedPreferences("cfg", MODE_PRIVATE).getBoolean("auto", false);
        toast("הועתקו " + t.length() + " תווים. בדיקה כל 20 שניות" + (auto ? " + שליחה אוטומטית" : "") + " (לחץ שוב לעצירה)");
        h.postDelayed(tick, 20000);
    }

    private void notifyChange(String t) {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            nm.createNotificationChannel(new NotificationChannel("chg", "שינוי בטקסט", NotificationManager.IMPORTANCE_DEFAULT));
            String prev = t.length() > 100 ? t.substring(t.length() - 100) : t;
            Notification n = new Notification.Builder(this, "chg")
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle("הודעה חדשה בדף")
                    .setContentText(prev.replace('\n', ' '))
                    .setAutoCancel(true).build();
            nm.notify(1, n);
        } catch (Exception ignored) {}
    }

    // ---------- Gemini ----------

    private String buildPrompt(String pageTxt, String newest) {
        SharedPreferences p = getSharedPreferences("cfg", MODE_PRIVATE);
        String instr = p.getString("instr", "").trim();
        StringBuilder sb = new StringBuilder();
        sb.append("להלן כל הטקסט שמופיע כרגע על מסך של שיחה (בסדר שבו הוא מופיע, ההודעה האחרונה בסוף). ")
          .append("כתוב תשובה קצרה וטבעית להודעה האחרונה בשיחה, באותה שפה של השיחה. ")
          .append("החזר רק את טקסט התשובה, בלי הסברים.");
        if (!instr.isEmpty()) sb.append("\nהנחיה קבועה מהמשתמש שיש לפעול לפיה: ").append(instr);
        if (newest != null) sb.append("\nההודעה החדשה שצריך להגיב עליה: ").append(newest);
        sb.append("\n\n").append(pageTxt);
        return sb.toString();
    }

    private String modelPref() {
        String sm = getSharedPreferences("cfg", MODE_PRIVATE).getString("model", "");
        if (sm.isEmpty() || sm.equals("gemini-2.5-flash") || sm.equals("gemini-flash-latest")) sm = "gemini-3.1-flash-lite";
        return sm;
    }

    private String gemini(String prompt, String key, String model) throws Exception {
        JSONObject txt = new JSONObject().put("text", prompt);
        JSONObject body = new JSONObject().put("contents", new JSONArray().put(
                new JSONObject().put("parts", new JSONArray().put(txt))));
        String[] models = {model, "gemini-3.1-flash-lite", "gemini-flash-latest", "gemini-3.6-flash"};
        String resp = null, lastErr = "";
        for (String md : models) {
            if (md == null || md.isEmpty()) continue;
            HttpURLConnection c = (HttpURLConnection) new URL(
                    "https://generativelanguage.googleapis.com/v1beta/models/" + md + ":generateContent").openConnection();
            c.setRequestMethod("POST");
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("x-goog-api-key", key);
            c.setDoOutput(true);
            c.setConnectTimeout(10000);
            c.setReadTimeout(30000);
            OutputStream os = c.getOutputStream();
            os.write(body.toString().getBytes("UTF-8"));
            os.close();
            int code = c.getResponseCode();
            InputStream is = code < 400 ? c.getInputStream() : c.getErrorStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096]; int n;
            while ((n = is.read(buf)) > 0) out.write(buf, 0, n);
            String r = out.toString("UTF-8");
            if (code < 400) { resp = r; break; }
            lastErr = md + " HTTP " + code + ": " + r;
            if (code == 401 || code == 403) throw new Exception(lastErr);
        }
        if (resp == null) throw new Exception(lastErr);
        return new JSONObject(resp).getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text").trim();
    }

    private void ui(Runnable r) { h.post(r); }

    private void fail(Throwable ex) {
        final String m = (ex instanceof java.net.SocketTimeoutException)
                ? "הבקשה ארכה יותר מדי. בדוק אינטרנט ונסה שוב" : String.valueOf(ex.getMessage());
        ui(new Runnable() { @Override public void run() {
            toast("שגיאה: " + m.substring(0, Math.min(150, m.length()))); finish(); } });
    }

    private void finish() { busy = false; if (btn != null) btn.setText("✨"); }

    // ✨ button: generate a reply and type it into the input (no sending)
    private void onClickAi() {
        if (busy) return;
        SharedPreferences p = getSharedPreferences("cfg", MODE_PRIVATE);
        final String key = p.getString("key", "");
        if (key.isEmpty()) { toast("הגדר מפתח API באפליקציה"); return; }
        String text = pageText();
        if (text.isEmpty()) { toast("לא נמצא טקסט בדף"); return; }
        if (text.length() > 12000) text = text.substring(text.length() - 12000);
        busy = true;
        btn.setText("…");
        toast("שולח ל-Gemini…");
        final String prompt = buildPrompt(text, null);
        final String model = modelPref();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final String ans = gemini(prompt, key, model);
                    ui(new Runnable() { @Override public void run() { insert(ans); finish(); } });
                } catch (Throwable t) { fail(t); }
            }
        }).start();
    }

    // auto mode: generate, type, and press send
    private void autoReply(String full, String newest) {
        if (busy) return;
        SharedPreferences p = getSharedPreferences("cfg", MODE_PRIVATE);
        final String key = p.getString("key", "");
        if (key.isEmpty()) return;
        if (findFocus(AccessibilityNodeInfo.FOCUS_INPUT) == null) { toast("אין שדה טקסט פעיל, לא נשלח"); return; }
        if (full.length() > 12000) full = full.substring(full.length() - 12000);
        busy = true;
        if (btn != null) btn.setText("…");
        final String prompt = buildPrompt(full, newest);
        final String model = modelPref();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final String ans = gemini(prompt, key, model);
                    ui(new Runnable() { @Override public void run() {
                        boolean ok = insert(ans);
                        finish();
                        if (ok) h.postDelayed(new Runnable() { @Override public void run() { pressSend(); } }, 600);
                    } });
                } catch (Throwable t) { fail(t); }
            }
        }).start();
    }

    private boolean insert(String text) {
        rememberSent(text);
        AccessibilityNodeInfo f = findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        boolean ok = false;
        if (f != null) {
            Bundle a = new Bundle();
            a.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
            ok = f.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, a);
        }
        if (!ok) {
            setClip(text);
            toast("הועתק ללוח — הדבק בשדה");
        }
        return ok;
    }

    private void pressSend() {
        AccessibilityNodeInfo best = null;
        int bestBottom = -1;
        String[] labels = {"שלח", "שליחה", "Send"};
        for (AccessibilityWindowInfo w : getWindows()) {
            if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
            AccessibilityNodeInfo root = w.getRoot();
            if (root == null) continue;
            for (String lb : labels) {
                List<AccessibilityNodeInfo> found = root.findAccessibilityNodeInfosByText(lb);
                if (found == null) continue;
                for (AccessibilityNodeInfo n : found) {
                    if (n.isEditable()) continue;
                    CharSequence t = n.getText() != null ? n.getText() : n.getContentDescription();
                    if (t == null || t.length() > 14) continue;
                    AccessibilityNodeInfo c = n;
                    int up = 0;
                    while (c != null && !c.isClickable() && up < 3) { c = c.getParent(); up++; }
                    if (c == null || !c.isClickable()) continue;
                    Rect r = new Rect();
                    c.getBoundsInScreen(r);
                    if (r.bottom > bestBottom) { bestBottom = r.bottom; best = c; }
                }
            }
        }
        if (best != null && best.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return;
        AccessibilityNodeInfo f = findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (f != null) f.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId());
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    @Override public void onInterrupt() { hideButtons(); watching = false; h.removeCallbacks(tick); }
    @Override public boolean onUnbind(android.content.Intent i) { hideButtons(); h.removeCallbacks(tick); return super.onUnbind(i); }
}