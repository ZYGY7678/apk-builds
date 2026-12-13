package com.gemini.agent;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.IBinder;
import android.os.PowerManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

public class AgentService extends Service {

    public static final String ACTION_START = "com.gemini.agent.START";
    public static final String ACTION_STOP = "com.gemini.agent.STOP";
    public static final String DEFAULT_MODEL = "gemini-flash-lite-latest";
    private static final int MAX_STEPS = 80;
    private static final String CH_RUN = "agent_run";
    private static final String CH_DONE = "agent_done";

    public static volatile boolean stopRequested = false;
    public static volatile boolean running = false;

    /** How a run ended. status: success | partial | failed | stopped | question */
    private static class Result {
        final String status;
        final String message;
        Result(String status, String message) { this.status = status; this.message = message; }
    }

    private Thread worker;
    private PowerManager.WakeLock wl;
    private final ArrayList<String> stepLog = new ArrayList<String>();
    private int stepsDone = 0;
    private String lastNotif = "";

    private static final String SYSTEM =
            "You are an autonomous Android phone agent. You control the phone through an accessibility service.\n"
            + "Each turn you get: the user's TASK, a HISTORY of your previous actions and their results, and the CURRENT SCREEN as a list of UI elements.\n"
            + "Screen line format: [id] Class \"text\" (content-description) hint=\"..\" #resourceId flags @centerX,centerY\n"
            + "Reply with EXACTLY ONE JSON object and nothing else: {\"thought\":\"short reasoning\",\"say\":\"what you are doing now, for the user\",\"action\":\"<name>\", ...params}\n\n"
            + "Actions:\n"
            + "- open_app {\"name\":\"WhatsApp\"} or {\"package\":\"com.whatsapp\"}\n"
            + "- list_apps {}  (list installed launcher apps)\n"
            + "- open_uri {\"uri\":\"https://...\" | \"tel:+972...\" | \"sms:+972...?body=hi\" | \"mailto:a@b.com\" | \"geo:0,0?q=place\" | \"https://wa.me/972...?text=hi\"}\n"
            + "- click {\"id\":N}   long_click {\"id\":N}\n"
            + "- tap {\"x\":X,\"y\":Y}   long_tap {\"x\":X,\"y\":Y}   (only when no element id fits)\n"
            + "- set_text {\"id\":N,\"text\":\"...\",\"append\":false,\"submit\":false}  (omit id to type into the focused field)\n"
            + "- scroll {\"direction\":\"down|up|left|right\"}  (\"down\" reveals content further down)\n"
            + "- swipe {\"x1\":..,\"y1\":..,\"x2\":..,\"y2\":..,\"duration\":300}\n"
            + "- back {}  home {}  recents {}  notifications {}  quick_settings {}\n"
            + "- wait {\"seconds\":2}\n"
            + "- look {}  (a screenshot is attached on the next turn, use when the element list is empty or unclear)\n"
            + "- done {\"status\":\"success|partial|failed\",\"message\":\"report for the user\"}\n"
            + "- ask_user {\"question\":\"...\"}  (only if you truly cannot continue without the user)\n\n"
            + "Rules:\n"
            + "- One action per turn. After each action check the new screen before continuing.\n"
            + "- \"say\" is shown live to the user in a small floating box while you work: one short first-person sentence (max 8 words) in the language of the task, describing what you are doing right now, e.g. \"מצאתי את כרום, נכנס אליו\" or \"מקליד את ההודעה\". Always include it.\n"
            + "- When you call done, \"message\" is the final report the user reads when the app opens again: 1-3 short sentences saying what you actually did and the final state/result (include any information the user asked for). \"status\" is success if the task is fully completed and verified, partial if only part of it was done, failed if you could not do it.\n"
            + "- A small floating status box of this agent app may appear at the side of the screen. Ignore it, it is not part of the task.\n"
            + "- The user may continue an earlier conversation; EARLIER CONVERSATION is only context, the TASK is the current request.\n"
            + "- Prefer element ids. Ids change every turn, always use ids from the CURRENT SCREEN.\n"
            + "- Do exactly what the task asks, nothing extra. Do not buy, delete or send anything the task did not ask for.\n"
            + "- Allow/accept system permission dialogs and dismiss popups that block the task.\n"
            + "- If an action had no effect, try a different approach. Never repeat the same failing action more than twice.\n"
            + "- Call done only when the task is really completed and verified on screen (e.g. the message appears as sent), or when it cannot be completed.\n"
            + "- Write the done message, the question and \"say\" in the same language as the task.";

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String act = intent == null ? null : intent.getAction();
        if (ACTION_STOP.equals(act)) {
            stopRequested = true;
            AgentLog.add("⏹ נעצר על ידי המשתמש");
            if (!running) stopSelf();
            return START_NOT_STICKY;
        }
        if (!ACTION_START.equals(act)) {
            if (!running) stopSelf();
            return START_NOT_STICKY;
        }
        if (running) return START_NOT_STICKY;

        ChatStore.init(this);
        final String task = intent.getStringExtra("task");
        startForeground(1, buildRunNotification("מתחיל…"));
        running = true;
        stopRequested = false;
        stepLog.clear();
        stepsDone = 0;
        lastNotif = "";
        LiveStatus.begin();
        AgentOverlay.show(this);

        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "geminiagent:run");
        wl.acquire(60L * 60L * 1000L);

        final long t0 = System.currentTimeMillis();
        worker = new Thread(new Runnable() {
            @Override
            public void run() {
                Result r;
                try {
                    r = runAgent(task == null ? "" : task);
                } catch (Throwable t) {
                    AgentLog.add("❌ קרס: " + t);
                    r = new Result("failed", "הסוכן קרס באמצע העבודה: " + t.getMessage());
                }
                running = false;
                try { if (wl != null && wl.isHeld()) wl.release(); } catch (Throwable ignored) { }
                AgentOverlay.hide();
                try {
                    ChatStore.addReport(r.message, r.status, new ArrayList<String>(stepLog),
                            System.currentTimeMillis() - t0, stepsDone);
                } catch (Throwable ignored) { }
                postDone(r);
                try { stopForeground(true); } catch (Throwable ignored) { }
                bringAppToFront();
                stopSelf();
            }
        });
        worker.start();
        return START_NOT_STICKY;
    }

    // ------------------------------------------------------------------ the loop

    private Result runAgent(String task) {
        KeyPool.load(this);
        KeyPool.reset();
        String model = KeyPool.prefs(this).getString("model", DEFAULT_MODEL).trim();
        if (model.length() == 0) model = DEFAULT_MODEL;
        AgentLog.add("▶ משימה: " + task);
        AgentLog.add("מודל: " + model + " | מפתחות פעילים: " + KeyPool.activeCount());

        String chatContext = ChatStore.contextForAgent();
        ArrayList<String> history = new ArrayList<String>();
        int errors = 0;
        String lastSig = "";
        int repeat = 0;
        boolean wantShot = false;

        for (int step = 1; step <= MAX_STEPS; step++) {
            if (stopRequested) return stopped();

            AgentAccessibilityService svc = AgentAccessibilityService.instance;
            if (svc == null) {
                AgentLog.add("❌ שירות הנגישות לא פעיל. הפעל אותו בהגדרות ונסה שוב");
                return new Result("failed", "שירות הנגישות כבוי, ולכן לא יכולתי לשלוט בטלפון. הפעל אותו בהגדרות ונסה שוב.");
            }

            live(step, "מסתכל על המסך…");
            AgentAccessibilityService.Screen scr = svc.dumpScreen();
            String jpeg = null;
            if (wantShot || scr.sparse) jpeg = svc.screenshotJpegBase64();
            wantShot = false;

            StringBuilder p = new StringBuilder();
            p.append("TASK:\n").append(task).append("\n\n");
            if (chatContext.length() > 0) {
                p.append("EARLIER CONVERSATION WITH THE USER (context only):\n").append(chatContext).append('\n');
            }
            p.append("HISTORY (oldest first):\n");
            if (history.isEmpty()) p.append("(none)\n");
            for (int i = Math.max(0, history.size() - 15); i < history.size(); i++) {
                p.append(history.get(i)).append('\n');
            }
            p.append("\nCURRENT SCREEN:\n").append(scr.text);
            if (jpeg != null) p.append("\n(A screenshot of the current screen is attached.)");

            live(step, "חושב מה לעשות…");
            String resp;
            try {
                resp = GeminiClient.generate(model, SYSTEM, p.toString(), jpeg);
            } catch (GeminiClient.StopException e) {
                return stopped();
            } catch (Exception e) {
                errors++;
                AgentLog.add("⚠ שגיאה: " + e.getMessage());
                if (errors >= 4) {
                    AgentLog.add("❌ נעצר אחרי שגיאות חוזרות");
                    return new Result("failed", "נעצרתי אחרי שגיאות חוזרות מ-Gemini: " + e.getMessage() + lastDid());
                }
                sleep(2000);
                step--;
                continue;
            }

            JSONObject a;
            try {
                a = parse(resp);
            } catch (Exception e) {
                errors++;
                AgentLog.add("⚠ תשובה לא תקינה: " + GeminiClient.clip(resp, 120));
                history.add("(your last reply was not a valid JSON object, reply with exactly one JSON object)");
                if (errors >= 4) return new Result("failed", "המודל החזיר תשובות לא תקינות שוב ושוב, ולכן נעצרתי." + lastDid());
                continue;
            }
            errors = 0;

            String act = a.optString("action", "");
            String thought = a.optString("thought", "");
            String say = a.optString("say", "").trim();
            if (say.length() == 0) say = describe(a);
            String sum = summarize(a);
            AgentLog.add("[" + step + "] " + (thought.length() > 0 ? thought : say));
            AgentLog.add("   ➜ " + sum);

            if (act.equals("done")) {
                String m = a.optString("message", "").trim();
                if (m.length() == 0) m = "המשימה הושלמה.";
                String st = a.optString("status", "success").trim().toLowerCase();
                if (!st.equals("partial") && !st.equals("failed")) st = "success";
                AgentLog.add("✅ " + m);
                return new Result(st, m);
            }
            if (act.equals("ask_user")) {
                String q = a.optString("question", "").trim();
                AgentLog.add("❓ " + q);
                return new Result("question", q.length() > 0 ? q : "אני צריך ממך הבהרה כדי להמשיך.");
            }
            if (act.equals("look")) wantShot = true;

            live(step, say);
            if (stepLog.isEmpty() || !stepLog.get(stepLog.size() - 1).equals(say)) stepLog.add(say);
            stepsDone = step;

            String result = svc.perform(a);
            AgentLog.add("   " + result);
            history.add(step + ". " + sum + " => " + result);

            String sig = sum + "|" + scr.text.hashCode();
            if (sig.equals(lastSig)) repeat++;
            else { repeat = 0; lastSig = sig; }
            if (repeat >= 2) {
                history.add("WARNING: you repeated the same action on the same screen with no effect. Try something different.");
            }
            if (repeat >= 5) {
                AgentLog.add("❌ הסוכן נתקע בלולאה");
                return new Result("failed", "נתקעתי בלולאה – חזרתי על אותה פעולה בלי שהמסך השתנה." + lastDid());
            }
            sleep(800);
        }
        AgentLog.add("❌ הגעתי למגבלת " + MAX_STEPS + " צעדים");
        return new Result("failed", "הגעתי למגבלת " + MAX_STEPS + " צעדים בלי להשלים את המשימה." + lastDid());
    }

    private Result stopped() {
        return new Result("stopped", "עצרת אותי באמצע." + lastDid());
    }

    private String lastDid() {
        if (stepLog.isEmpty()) return "";
        return " הפעולה האחרונה שלי: " + stepLog.get(stepLog.size() - 1);
    }

    /** Updates everything that shows the agent's current activity: app card, floating box, notification. */
    private void live(int step, String text) {
        LiveStatus.set(step, text);
        AgentOverlay.update(step, text);
        if (!text.equals(lastNotif)) {
            lastNotif = text;
            try {
                ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(1, buildRunNotification(text));
            } catch (Throwable ignored) { }
        }
    }

    /** Hebrew fallback for when the model forgot to include "say". */
    private static String describe(JSONObject a) {
        String act = a.optString("action", "");
        if (act.equals("open_app")) {
            String n = a.optString("name", "");
            if (n.length() == 0) n = a.optString("package", "אפליקציה");
            return "פותח את " + n;
        }
        if (act.equals("list_apps")) return "בודק אילו אפליקציות מותקנות";
        if (act.equals("open_uri")) return "פותח קישור";
        if (act.equals("click")) return "לוחץ על אלמנט במסך";
        if (act.equals("long_click")) return "לחיצה ארוכה על אלמנט";
        if (act.equals("tap")) return "לוחץ במסך";
        if (act.equals("long_tap")) return "לחיצה ארוכה במסך";
        if (act.equals("set_text")) return "מקליד טקסט";
        if (act.equals("scroll")) {
            String d = a.optString("direction", "down");
            return d.equals("up") ? "גולל למעלה" : d.equals("left") ? "גולל שמאלה" : d.equals("right") ? "גולל ימינה" : "גולל למטה";
        }
        if (act.equals("swipe")) return "מחליק על המסך";
        if (act.equals("back")) return "חוזר אחורה";
        if (act.equals("home")) return "חוזר למסך הבית";
        if (act.equals("recents")) return "פותח את האפליקציות האחרונות";
        if (act.equals("notifications")) return "פותח את מגש ההתראות";
        if (act.equals("quick_settings")) return "פותח הגדרות מהירות";
        if (act.equals("wait")) return "ממתין רגע";
        if (act.equals("look")) return "מסתכל על המסך";
        return "מבצע פעולה";
    }

    private static JSONObject parse(String s) throws Exception {
        s = s.trim();
        if (s.startsWith("```")) {
            int a = s.indexOf('\n');
            int b = s.lastIndexOf("```");
            if (a >= 0 && b > a) s = s.substring(a + 1, b).trim();
        }
        if (s.startsWith("[")) {
            JSONArray arr = new JSONArray(s);
            return arr.getJSONObject(0);
        }
        return new JSONObject(s);
    }

    private static String summarize(JSONObject a) {
        JSONObject c;
        try { c = new JSONObject(a.toString()); } catch (Exception e) { return a.toString(); }
        c.remove("thought");
        c.remove("say");
        return c.toString();
    }

    private static void sleep(long ms) {
        long end = System.currentTimeMillis() + ms;
        while (System.currentTimeMillis() < end) {
            if (stopRequested) return;
            try { Thread.sleep(100); } catch (InterruptedException e) { return; }
        }
    }

    // ------------------------------------------------------------------ back to the app

    /** After the task ends, bring the app to the front so the user sees the report. */
    private void bringAppToFront() {
        if (!KeyPool.prefs(this).getBoolean("return_to_app", true)) return;
        Intent i = new Intent(this, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        try {
            AgentAccessibilityService svc = AgentAccessibilityService.instance;
            if (svc != null) svc.startActivity(i);
            else startActivity(i);
        } catch (Throwable t) {
            try { startActivity(i); } catch (Throwable ignored) { }
        }
    }

    // ------------------------------------------------------------------ notifications

    private void ensureChannels() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel(CH_RUN, "הסוכן רץ", NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(new NotificationChannel(CH_DONE, "סיום משימה", NotificationManager.IMPORTANCE_DEFAULT));
    }

    private Notification buildRunNotification(String text) {
        ensureChannels();
        Intent stop = new Intent(this, AgentService.class).setAction(ACTION_STOP);
        PendingIntent pi = PendingIntent.getService(this, 1, stop, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Action act = new Notification.Action.Builder(
                Icon.createWithResource(this, android.R.drawable.ic_delete), "עצור", pi).build();
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent po = PendingIntent.getActivity(this, 2, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CH_RUN)
                .setSmallIcon(android.R.drawable.stat_notify_sync)
                .setContentTitle("סוכן גימיני עובד")
                .setContentText(text)
                .setContentIntent(po)
                .addAction(act)
                .setOngoing(true)
                .build();
    }

    private void postDone(Result r) {
        try {
            ensureChannels();
            Intent open = new Intent(this, MainActivity.class);
            PendingIntent po = PendingIntent.getActivity(this, 3, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            String title = r.status.equals("success") ? "הסוכן סיים ✓"
                    : r.status.equals("partial") ? "הסוכן סיים חלקית"
                    : r.status.equals("question") ? "הסוכן צריך ממך תשובה"
                    : r.status.equals("stopped") ? "הסוכן נעצר"
                    : "הסוכן לא הצליח";
            Notification n = new Notification.Builder(this, CH_DONE)
                    .setSmallIcon(android.R.drawable.stat_notify_sync)
                    .setContentTitle(title)
                    .setContentText(r.message)
                    .setStyle(new Notification.BigTextStyle().bigText(r.message))
                    .setContentIntent(po)
                    .setAutoCancel(true)
                    .build();
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(2, n);
        } catch (Throwable ignored) { }
    }
}