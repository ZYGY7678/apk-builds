package com.gemini.agent;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.annotation.TargetApi;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Path;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Base64;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class AgentAccessibilityService extends AccessibilityService {

    public static volatile AgentAccessibilityService instance;

    public static class Screen {
        public String text;
        public boolean sparse;
    }

    private final ArrayList<AccessibilityNodeInfo> nodes = new ArrayList<AccessibilityNodeInfo>();

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        AgentLog.add("✅ שירות הנגישות מחובר");
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) { }

    @Override
    public void onInterrupt() { }

    @Override
    public boolean onUnbind(Intent intent) {
        instance = null;
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        instance = null;
        super.onDestroy();
    }

    // ------------------------------------------------------------------ screen dump

    public synchronized Screen dumpScreen() {
        nodes.clear();
        AccessibilityNodeInfo root = null;
        for (int i = 0; i < 10 && root == null; i++) {
            root = getRootInActiveWindow();
            if (root == null) sleep(300);
        }
        Screen s = new Screen();
        DisplayMetrics dm = getResources().getDisplayMetrics();
        StringBuilder sb = new StringBuilder();
        sb.append("screen ").append(dm.widthPixels).append("x").append(dm.heightPixels).append("\n");
        if (root == null) {
            sb.append("app: unknown (no accessible window)\n");
            s.text = sb.toString();
            s.sparse = true;
            return s;
        }
        sb.append("app: ").append(root.getPackageName()).append("\n");
        walk(root, 0, sb);
        s.text = sb.toString();
        s.sparse = nodes.size() < 3;
        return s;
    }

    private void walk(AccessibilityNodeInfo n, int depth, StringBuilder sb) {
        if (n == null || depth > 40 || nodes.size() >= 250 || sb.length() > 14000) return;
        if (!n.isVisibleToUser()) return;

        CharSequence t = n.getText();
        CharSequence d = n.getContentDescription();
        boolean hasT = t != null && t.length() > 0;
        boolean hasD = d != null && d.length() > 0;
        boolean interactive = n.isClickable() || n.isLongClickable() || n.isEditable()
                || n.isCheckable() || n.isScrollable();

        if (interactive || hasT || hasD) {
            int idx = nodes.size();
            nodes.add(n);
            Rect r = new Rect();
            n.getBoundsInScreen(r);
            sb.append('[').append(idx).append("] ").append(shortClass(n.getClassName()));
            if (hasT) sb.append(" \"").append(clip(t.toString(), 100)).append('"');
            if (hasD && !(hasT && d.toString().contentEquals(t))) {
                sb.append(" (").append(clip(d.toString(), 60)).append(')');
            }
            CharSequence hint = n.getHintText();
            if (hint != null && hint.length() > 0 && n.isEditable()) {
                sb.append(" hint=\"").append(clip(hint.toString(), 40)).append('"');
            }
            String rid = n.getViewIdResourceName();
            if (rid != null) {
                int k = rid.indexOf(":id/");
                sb.append(" #").append(k >= 0 ? rid.substring(k + 4) : rid);
            }
            if (n.isClickable()) sb.append(" click");
            if (n.isLongClickable()) sb.append(" long");
            if (n.isEditable()) sb.append(" edit");
            if (n.isCheckable()) sb.append(n.isChecked() ? " checked" : " unchecked");
            if (n.isScrollable()) sb.append(" scroll");
            if (n.isFocused()) sb.append(" focused");
            if (n.isSelected()) sb.append(" selected");
            if (!n.isEnabled()) sb.append(" disabled");
            sb.append(" @").append(r.centerX()).append(',').append(r.centerY()).append('\n');
        }
        int cc = n.getChildCount();
        for (int i = 0; i < cc; i++) walk(n.getChild(i), depth + 1, sb);
    }

    // ------------------------------------------------------------------ actions

    public String perform(JSONObject a) {
        String act = a.optString("action", "");
        try {
            if (act.equals("click")) return clickNode(a.optInt("id", -1), false);
            if (act.equals("long_click")) return clickNode(a.optInt("id", -1), true);
            if (act.equals("tap")) {
                float x = (float) a.optDouble("x", -1), y = (float) a.optDouble("y", -1);
                return gesture(x, y, x, y, 60) ? "tapped " + (int) x + "," + (int) y : "tap failed";
            }
            if (act.equals("long_tap")) {
                float x = (float) a.optDouble("x", -1), y = (float) a.optDouble("y", -1);
                return gesture(x, y, x, y, Math.max(500, a.optLong("duration", 800)))
                        ? "long-tapped " + (int) x + "," + (int) y : "long tap failed";
            }
            if (act.equals("swipe")) {
                boolean ok = gesture((float) a.optDouble("x1"), (float) a.optDouble("y1"),
                        (float) a.optDouble("x2"), (float) a.optDouble("y2"), a.optLong("duration", 300));
                return ok ? "swiped" : "swipe failed";
            }
            if (act.equals("scroll")) return scroll(a.optString("direction", "down"));
            if (act.equals("set_text")) return setText(a);
            if (act.equals("back")) return global(GLOBAL_ACTION_BACK, "back");
            if (act.equals("home")) return global(GLOBAL_ACTION_HOME, "home");
            if (act.equals("recents")) return global(GLOBAL_ACTION_RECENTS, "recents");
            if (act.equals("notifications")) return global(GLOBAL_ACTION_NOTIFICATIONS, "notifications");
            if (act.equals("quick_settings")) return global(GLOBAL_ACTION_QUICK_SETTINGS, "quick_settings");
            if (act.equals("open_app")) return openApp(a);
            if (act.equals("list_apps")) return listApps();
            if (act.equals("open_uri")) return openUri(a);
            if (act.equals("wait")) {
                double sec = Math.max(0.5, Math.min(10, a.optDouble("seconds", 2)));
                sleep((long) (sec * 1000));
                return "waited " + sec + "s";
            }
            if (act.equals("look")) return "screenshot will be attached on the next turn";
            return "unknown action: " + act;
        } catch (Exception e) {
            return "error: " + e.getMessage();
        }
    }

    private String clickNode(int id, boolean lng) {
        if (id < 0 || id >= nodes.size()) return "invalid id " + id;
        AccessibilityNodeInfo n = nodes.get(id);
        AccessibilityNodeInfo c = n;
        for (int i = 0; i < 6 && c != null; i++) {
            boolean can = lng ? c.isLongClickable() : c.isClickable();
            if (can) {
                if (c.performAction(lng ? AccessibilityNodeInfo.ACTION_LONG_CLICK : AccessibilityNodeInfo.ACTION_CLICK)) {
                    return (lng ? "long-clicked " : "clicked ") + id;
                }
                break;
            }
            c = c.getParent();
        }
        Rect r = new Rect();
        n.getBoundsInScreen(r);
        boolean ok = gesture(r.centerX(), r.centerY(), r.centerX(), r.centerY(), lng ? 800 : 60);
        return ok ? "tapped center of " + id : "failed to click " + id;
    }

    private String setText(JSONObject a) {
        String text = a.optString("text", "");
        boolean append = a.optBoolean("append", false);
        AccessibilityNodeInfo n = null;
        int id = a.optInt("id", -1);
        if (id >= 0) {
            if (id >= nodes.size()) return "invalid id " + id;
            n = nodes.get(id);
        } else {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root != null) n = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        }
        if (n == null) return "no input field found (pass the id of an editable element)";
        n.performAction(AccessibilityNodeInfo.ACTION_FOCUS);

        String base = "";
        if (append) {
            CharSequence cur = n.getText();
            if (cur != null && !n.isShowingHintText()) base = cur.toString();
        }
        Bundle b = new Bundle();
        b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, base + text);
        boolean ok = n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
        if (!ok) {
            n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
            sleep(300);
            ok = n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
        }
        if (!ok) return "set_text failed on this element";
        String r = "typed text";
        if (a.optBoolean("submit", false)) {
            if (Build.VERSION.SDK_INT >= 30) {
                sleep(300);
                boolean e = n.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId());
                r += e ? " + enter" : " (enter failed, click the send/search button instead)";
            } else {
                r += " (submit unsupported on this Android, click the send/search button instead)";
            }
        }
        return r;
    }

    private String scroll(String dir) {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        float w = dm.widthPixels, h = dm.heightPixels;
        float x1 = w / 2, y1 = h / 2, x2 = w / 2, y2 = h / 2;
        if (dir.equals("down")) { y1 = h * 0.72f; y2 = h * 0.28f; }
        else if (dir.equals("up")) { y1 = h * 0.28f; y2 = h * 0.72f; }
        else if (dir.equals("right")) { x1 = w * 0.8f; x2 = w * 0.2f; }
        else if (dir.equals("left")) { x1 = w * 0.2f; x2 = w * 0.8f; }
        else return "bad direction " + dir;
        return gesture(x1, y1, x2, y2, 400) ? "scrolled " + dir : "scroll failed";
    }

    private String global(int action, String name) {
        boolean ok = performGlobalAction(action);
        sleep(600);
        return ok ? name : "failed: " + name;
    }

    private boolean gesture(float x1, float y1, float x2, float y2, long dur) {
        Path p = new Path();
        p.moveTo(x1, y1);
        if (x1 != x2 || y1 != y2) p.lineTo(x2, y2);
        GestureDescription.Builder b = new GestureDescription.Builder();
        b.addStroke(new GestureDescription.StrokeDescription(p, 0, Math.max(dur, 1)));
        final CountDownLatch l = new CountDownLatch(1);
        final boolean[] ok = new boolean[1];
        boolean sent = dispatchGesture(b.build(), new GestureResultCallback() {
            @Override
            public void onCompleted(GestureDescription g) { ok[0] = true; l.countDown(); }

            @Override
            public void onCancelled(GestureDescription g) { l.countDown(); }
        }, null);
        if (!sent) return false;
        try { l.await(dur + 4000, TimeUnit.MILLISECONDS); } catch (InterruptedException e) { return false; }
        return ok[0];
    }

    // ------------------------------------------------------------------ apps / intents

    private String openApp(JSONObject a) {
        PackageManager pm = getPackageManager();
        String pkg = a.optString("package", "");
        String name = a.optString("name", "").trim();
        if (pkg.length() == 0) {
            if (name.length() == 0) return "open_app needs name or package";
            Intent q = new Intent(Intent.ACTION_MAIN);
            q.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> l = pm.queryIntentActivities(q, 0);
            String ln = name.toLowerCase();
            String best = null;
            int bestScore = 0;
            for (ResolveInfo ri : l) {
                String label = ri.loadLabel(pm).toString().toLowerCase();
                int sc = 0;
                if (label.equals(ln)) sc = 3;
                else if (label.contains(ln) || (label.length() > 2 && ln.contains(label))) sc = 2;
                else if (ri.activityInfo.packageName.toLowerCase().contains(ln)) sc = 1;
                if (sc > bestScore) { bestScore = sc; best = ri.activityInfo.packageName; }
            }
            if (best == null) return "app not found: " + name + " (use list_apps)";
            pkg = best;
        }
        Intent i = pm.getLaunchIntentForPackage(pkg);
        if (i == null) return "cannot launch " + pkg;
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
        sleep(1500);
        return "opened " + pkg;
    }

    private String listApps() {
        PackageManager pm = getPackageManager();
        Intent q = new Intent(Intent.ACTION_MAIN);
        q.addCategory(Intent.CATEGORY_LAUNCHER);
        StringBuilder sb = new StringBuilder("apps: ");
        for (ResolveInfo ri : pm.queryIntentActivities(q, 0)) {
            if (sb.length() > 3500) break;
            sb.append(ri.loadLabel(pm)).append(" (").append(ri.activityInfo.packageName).append("), ");
        }
        return sb.toString();
    }

    private String openUri(JSONObject a) {
        String uri = a.optString("uri", "");
        if (uri.length() == 0) return "open_uri needs uri";
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        String pkg = a.optString("package", "");
        if (pkg.length() > 0) i.setPackage(pkg);
        startActivity(i);
        sleep(1500);
        return "opened " + uri;
    }

    // ------------------------------------------------------------------ screenshot (Android 11+)

    @TargetApi(30)
    public String screenshotJpegBase64() {
        if (Build.VERSION.SDK_INT < 30) return null;
        final CountDownLatch l = new CountDownLatch(1);
        final Bitmap[] out = new Bitmap[1];
        try {
            takeScreenshot(Display.DEFAULT_DISPLAY, getMainExecutor(), new AccessibilityService.TakeScreenshotCallback() {
                @Override
                public void onSuccess(AccessibilityService.ScreenshotResult r) {
                    try {
                        Bitmap hw = Bitmap.wrapHardwareBuffer(r.getHardwareBuffer(), r.getColorSpace());
                        if (hw != null) {
                            out[0] = hw.copy(Bitmap.Config.ARGB_8888, false);
                            hw.recycle();
                        }
                        r.getHardwareBuffer().close();
                    } catch (Throwable ignored) { }
                    l.countDown();
                }

                @Override
                public void onFailure(int errorCode) { l.countDown(); }
            });
            l.await(6, TimeUnit.SECONDS);
        } catch (Throwable t) {
            return null;
        }
        Bitmap bmp = out[0];
        if (bmp == null) return null;
        int w = bmp.getWidth(), h = bmp.getHeight();
        if (w > 720) {
            float sc = 720f / w;
            bmp = Bitmap.createScaledBitmap(bmp, 720, Math.round(h * sc), true);
        }
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        bmp.compress(Bitmap.CompressFormat.JPEG, 60, bo);
        return Base64.encodeToString(bo.toByteArray(), Base64.NO_WRAP);
    }

    // ------------------------------------------------------------------ helpers

    private static String shortClass(CharSequence c) {
        if (c == null) return "View";
        String s = c.toString();
        int k = s.lastIndexOf('.');
        return k >= 0 ? s.substring(k + 1) : s;
    }

    private static String clip(String s, int n) {
        s = s.replace('\n', ' ');
        return s.length() <= n ? s : s.substring(0, n) + "…";
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) { }
    }
}