package com.expert.tagger;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** מאגר התוספים (userscripts): שמירה, פענוח כותרת, התאמת כתובות, עדכון, ועטיפה להזרקה. */
final class Plugins {
    private static final String KEY = "plugins";
    private Plugins() {}

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("tagger", Context.MODE_PRIVATE);
    }

    static synchronized JSONArray list(Context c) {
        try {
            String s = sp(c).getString(KEY, null);
            return s == null ? new JSONArray() : new JSONArray(s);
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    static synchronized void save(Context c, JSONArray a) {
        sp(c).edit().putString(KEY, a.toString()).apply();
    }

    /* ---------- פענוח כותרת ---------- */

    static JSONObject parseMeta(String code) {
        JSONObject m = new JSONObject();
        JSONArray match = new JSONArray(), exclude = new JSONArray();
        try {
            int a = code.indexOf("==UserScript==");
            int b = code.indexOf("==/UserScript==");
            if (a >= 0 && b > a) {
                Matcher mt = Pattern.compile("^\\s*//\\s*@([\\w:-]+)\\s*(.*)$", Pattern.MULTILINE).matcher(code.substring(a, b));
                while (mt.find()) {
                    String k = mt.group(1), v = mt.group(2).trim();
                    if (v.isEmpty()) continue;
                    switch (k) {
                        case "name": if (!m.has("name")) m.put("name", v); break;
                        case "version": m.put("version", v); break;
                        case "match": case "include": match.put(v); break;
                        case "exclude": case "exclude-match": exclude.put(v); break;
                        case "updateURL": m.put("updateUrl", v); break;
                        case "downloadURL": if (!m.has("updateUrl")) m.put("updateUrl", v); break;
                        default: break;
                    }
                }
            }
            m.put("match", match);
            m.put("exclude", exclude);
        } catch (Exception ignored) {}
        return m;
    }

    private static boolean glob(String pat, String url) {
        try {
            if (pat.equals("<all_urls>") || pat.equals("*")) return true;
            if (pat.length() > 2 && pat.startsWith("/") && pat.endsWith("/"))
                return Pattern.compile(pat.substring(1, pat.length() - 1)).matcher(url).find();
            String[] parts = pat.split("\\*", -1);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < parts.length; i++) {
                if (i > 0) sb.append(".*");
                sb.append(Pattern.quote(parts[i]));
            }
            return Pattern.compile(sb.toString(), Pattern.CASE_INSENSITIVE).matcher(url).matches();
        } catch (Exception e) {
            return false;
        }
    }

    static boolean runsOn(JSONObject p, String url) {
        JSONArray ex = p.optJSONArray("exclude");
        for (int i = 0; ex != null && i < ex.length(); i++) if (glob(ex.optString(i), url)) return false;
        JSONArray m = p.optJSONArray("match");
        if (m == null || m.length() == 0) return url.contains("mitmachim.top");
        for (int i = 0; i < m.length(); i++) if (glob(m.optString(i), url)) return true;
        return false;
    }

    /* ---------- ניהול ---------- */

    private static JSONObject make(String code, String url) throws Exception {
        JSONObject meta = parseMeta(code);
        JSONObject p = new JSONObject();
        p.put("id", Long.toString(System.currentTimeMillis()) + (int) (Math.random() * 1000));
        p.put("name", meta.optString("name", "תוסף ללא שם"));
        p.put("version", meta.optString("version"));
        p.put("code", code);
        p.put("url", url == null ? "" : url);
        p.put("updateUrl", meta.optString("updateUrl", url == null ? "" : url));
        p.put("match", meta.optJSONArray("match"));
        p.put("exclude", meta.optJSONArray("exclude"));
        p.put("enabled", true);
        p.put("checked", System.currentTimeMillis());
        return p;
    }

    private static void apply(JSONObject p, String code) throws Exception {
        JSONObject meta = parseMeta(code);
        p.put("code", code);
        p.put("name", meta.optString("name", p.optString("name")));
        p.put("version", meta.optString("version"));
        p.put("match", meta.optJSONArray("match"));
        p.put("exclude", meta.optJSONArray("exclude"));
        p.put("checked", System.currentTimeMillis());
    }

    /** מוסיף תוסף (או מעדכן קיים עם אותו שם). מחזיר את שמו. */
    static synchronized String add(Context c, String code, String url) throws Exception {
        if (!code.contains("==UserScript==") && code.trim().length() < 10) throw new Exception("קוד ריק");
        JSONArray a = list(c);
        JSONObject meta = parseMeta(code);
        String name = meta.optString("name", "תוסף ללא שם");
        for (int i = 0; i < a.length(); i++) {
            JSONObject p = a.getJSONObject(i);
            if (!p.optBoolean("builtin") && p.optString("name").equals(name)) {
                apply(p, code);
                if (url != null && !url.isEmpty()) { p.put("url", url); p.put("updateUrl", meta.optString("updateUrl", url)); }
                save(c, a);
                return name;
            }
        }
        a.put(make(code, url));
        save(c, a);
        return name;
    }

    static synchronized void ensureBuiltin(Context c) {
        try {
            String code = Fetcher.asset(c, "tagger.js");
            if (code.isEmpty()) return;
            JSONArray a = list(c);
            boolean found = false;
            for (int i = 0; i < a.length(); i++) {
                JSONObject p = a.getJSONObject(i);
                if (p.optBoolean("builtin")) { apply(p, code); p.put("name", "תיוג מומחים (מובנה)"); found = true; }
            }
            if (!found) {
                JSONObject p = make(code, "");
                p.put("builtin", true);
                p.put("name", "תיוג מומחים (מובנה)");
                a.put(p);
            }
            save(c, a);
        } catch (Exception ignored) {}
    }

    static synchronized void setEnabled(Context c, String id, boolean on) {
        try {
            JSONArray a = list(c);
            for (int i = 0; i < a.length(); i++) if (a.getJSONObject(i).optString("id").equals(id)) a.getJSONObject(i).put("enabled", on);
            save(c, a);
        } catch (Exception ignored) {}
    }

    static synchronized void remove(Context c, String id) {
        try {
            JSONArray a = list(c), n = new JSONArray();
            for (int i = 0; i < a.length(); i++) if (!a.getJSONObject(i).optString("id").equals(id)) n.put(a.getJSONObject(i));
            save(c, n);
        } catch (Exception ignored) {}
    }

    /** בודק עדכונים לכל התוספים שיש להם קישור. חוסם – להריץ ב-thread נפרד. מחזיר כמה עודכנו. */
    static int updateAll(Context c, boolean force) {
        int updated = 0;
        JSONArray a = list(c);
        for (int i = 0; i < a.length(); i++) {
            try {
                JSONObject p = a.getJSONObject(i);
                String u = p.optString("updateUrl");
                if (p.optBoolean("builtin") || u.isEmpty()) continue;
                if (!force && System.currentTimeMillis() - p.optLong("checked") < Store.TTL) continue;
                String code = Net.get(u);
                String ver = parseMeta(code).optString("version");
                if (!code.equals(p.optString("code")) && (ver.isEmpty() || !ver.equals(p.optString("version")))) {
                    add(c, code, p.optString("url"));
                    updated++;
                } else {
                    synchronized (Plugins.class) {
                        JSONArray cur = list(c);
                        for (int j = 0; j < cur.length(); j++)
                            if (cur.getJSONObject(j).optString("id").equals(p.optString("id"))) cur.getJSONObject(j).put("checked", System.currentTimeMillis());
                        save(c, cur);
                    }
                }
            } catch (Exception ignored) {}
        }
        return updated;
    }

    /** העטיפה להזרקה: מונעת הרצה כפולה, מספקת GM_* בסיסיים, ומבודדת שגיאות לכל תוסף. */
    static String wrap(JSONObject p) {
        String id = p.optString("id");
        String name = JSONObject.quote(p.optString("name"));
        String ver = JSONObject.quote(p.optString("version"));
        return "(function(){if(window['__pl_" + id + "'])return;window['__pl_" + id + "']=1;"
            + "var NS='__gm_" + id + "_';"
            + "var GM_getValue=function(n,d){try{var v=localStorage.getItem(NS+n);return v===null?d:JSON.parse(v);}catch(e){return d;}};"
            + "var GM_setValue=function(n,v){try{localStorage.setItem(NS+n,JSON.stringify(v));}catch(e){}};"
            + "var GM_deleteValue=function(n){try{localStorage.removeItem(NS+n);}catch(e){}};"
            + "var GM_addStyle=function(css){var s=document.createElement('style');s.textContent=css;(document.head||document.documentElement).appendChild(s);return s;};"
            + "var GM_log=function(){console.log.apply(console,arguments);};"
            + "var GM_info={script:{name:" + name + ",version:" + ver + "}};"
            + "var unsafeWindow=window;"
            + "try{\n" + p.optString("code") + "\n}catch(e){console.error('[plugin '+" + name + "+']',e);}"
            + "})();";
    }
}