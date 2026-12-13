package com.gemini.agent;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

/** The conversation shown in the app: the user's requests and the agent's final reports. Persisted across restarts. */
public class ChatStore {
    public static final int USER = 0, REPORT = 1;
    private static final int MAX_MSGS = 60;

    public static class Msg {
        public int type;
        public String text = "";
        /** success | partial | failed | stopped | question (reports only) */
        public String status = "";
        public ArrayList<String> steps = new ArrayList<String>();
        public long time;
        public long durationMs;
        public int stepCount;
    }

    public interface Listener { void onChanged(); }

    private static final ArrayList<Msg> msgs = new ArrayList<Msg>();
    private static volatile Listener listener;
    private static Context app;
    private static boolean loaded = false;

    public static synchronized void init(Context c) {
        if (loaded) return;
        loaded = true;
        app = c.getApplicationContext();
        try {
            JSONArray arr = new JSONArray(app.getSharedPreferences("chat", Context.MODE_PRIVATE).getString("msgs", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Msg m = new Msg();
                m.type = o.optInt("type", USER);
                m.text = o.optString("text", "");
                m.status = o.optString("status", "");
                m.time = o.optLong("time", 0);
                m.durationMs = o.optLong("dur", 0);
                m.stepCount = o.optInt("n", 0);
                JSONArray st = o.optJSONArray("steps");
                if (st != null) for (int k = 0; k < st.length(); k++) m.steps.add(st.optString(k));
                msgs.add(m);
            }
        } catch (Exception ignored) { }
    }

    public static synchronized ArrayList<Msg> snapshot() {
        return new ArrayList<Msg>(msgs);
    }

    public static void addUser(String text) {
        Msg m = new Msg();
        m.type = USER;
        m.text = text;
        add(m);
    }

    public static void addReport(String text, String status, ArrayList<String> steps, long durationMs, int stepCount) {
        Msg m = new Msg();
        m.type = REPORT;
        m.text = text == null ? "" : text;
        m.status = status;
        if (steps != null) m.steps.addAll(steps);
        m.durationMs = durationMs;
        m.stepCount = stepCount;
        add(m);
    }

    private static void add(Msg m) {
        synchronized (ChatStore.class) {
            m.time = System.currentTimeMillis();
            msgs.add(m);
            while (msgs.size() > MAX_MSGS) msgs.remove(0);
            save();
        }
        fire();
    }

    public static void clear() {
        synchronized (ChatStore.class) {
            msgs.clear();
            save();
        }
        fire();
    }

    /** Recent conversation as plain text, so a follow-up message ("now send her a photo too") has context. */
    public static synchronized String contextForAgent() {
        int end = msgs.size();
        if (end > 0 && msgs.get(end - 1).type == USER) end--; // the last user message is the current task itself
        int from = Math.max(0, end - 6);
        StringBuilder sb = new StringBuilder();
        for (int i = from; i < end; i++) {
            Msg m = msgs.get(i);
            if (m.type == USER) sb.append("User: ");
            else sb.append("Agent (").append(m.status).append("): ");
            sb.append(GeminiClient.clip(m.text.replace('\n', ' '), 400)).append('\n');
        }
        return sb.toString();
    }

    public static void setListener(Listener l) { listener = l; }

    private static void fire() {
        Listener l = listener;
        if (l != null) l.onChanged();
    }

    private static void save() {
        if (app == null) return;
        try {
            JSONArray arr = new JSONArray();
            for (Msg m : msgs) {
                JSONObject o = new JSONObject();
                o.put("type", m.type);
                o.put("text", m.text);
                o.put("status", m.status);
                o.put("time", m.time);
                o.put("dur", m.durationMs);
                o.put("n", m.stepCount);
                JSONArray st = new JSONArray();
                int from = Math.max(0, m.steps.size() - 60);
                for (int i = from; i < m.steps.size(); i++) st.put(m.steps.get(i));
                o.put("steps", st);
                arr.put(o);
            }
            app.getSharedPreferences("chat", Context.MODE_PRIVATE).edit().putString("msgs", arr.toString()).apply();
        } catch (Exception ignored) { }
    }
}