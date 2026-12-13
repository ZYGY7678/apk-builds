import re
p='MainActivity.orig.java'
s=open(p,encoding='utf-8').read()

def rep(old,new,count=1):
    global s
    n=s.count(old)
    assert n==count, ("pattern count %d != %d for: %s" % (n,count,old[:80]))
    s=s.replace(old,new)

# ---- imports / dialog types ----
rep("import android.app.AlertDialog;\n","")
rep("    private AlertDialog locDialog;","    private Ui.Dlg locDialog;")
rep("    private AlertDialog infoDlg;","    private Ui.Dlg infoDlg;")
rep("""    private AlertDialog.Builder dlg() {
        return new AlertDialog.Builder(this, pal.dark ? AlertDialog.THEME_HOLO_DARK : AlertDialog.THEME_HOLO_LIGHT);
    }""","""    private Ui.Dlg.Builder dlg() {
        return new Ui.Dlg.Builder(this, pal);
    }""")
rep("        AlertDialog.Builder b = dlg().setTitle(\"מקומות שמורים\")","        Ui.Dlg.Builder b = dlg().setTitle(\"מקומות שמורים\")")
rep("        AlertDialog dd = b.create();","        Ui.Dlg dd = b.create();")
rep("        AlertDialog.Builder b = dlg().setTitle(title).setView(box)","        Ui.Dlg.Builder b = dlg().setTitle(title).setView(box)")
rep("        final AlertDialog dialog = b.create();","        final Ui.Dlg dialog = b.create();")
rep("dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();","dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick();")
rep("        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);",
    "        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE\n                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);")

# ---- askText: styled input ----
rep("""        et.setSingleLine(true);
        et.setHint(hint);
        et.setImeOptions(EditorInfo.IME_ACTION_DONE);
        FrameLayout box = new FrameLayout(this);
        box.setPadding(dp(16), dp(8), dp(16), 0);""","""        et.setSingleLine(true);
        et.setHint(hint);
        et.setTextSize(17);
        et.setTextColor(pal.text);
        et.setHintTextColor(pal.hint);
        et.setBackground(Ui.round(this, pal.bg, 14, pal.stroke));
        et.setPadding(dp(14), dp(12), dp(14), dp(12));
        et.setImeOptions(EditorInfo.IME_ACTION_DONE);
        FrameLayout box = new FrameLayout(this);
        box.setPadding(dp(18), dp(8), dp(18), dp(8));""")

# ---- toast -> floating snackbar ----
rep("    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }",
    "    private void toast(String s) { Ui.snack(this, s, 150); }")

# ---- transitions between screens ----
rep("    private void openSettings() { startActivity(new Intent(this, SettingsActivity.class)); }",
    "    private void openSettings() { startActivity(new Intent(this, SettingsActivity.class)); Ui.Anim.open(this); }")
rep("        startActivityForResult(i, REQ_PICK);","        startActivityForResult(i, REQ_PICK);\n        Ui.Anim.open(this);")

# ---- top area: margins live on the search card now, so the nav banner can be full-bleed ----
rep("        topArea.addView(topCard, new LinearLayout.LayoutParams(-1, -2));",
    "        LinearLayout.LayoutParams tcLp = new LinearLayout.LayoutParams(-1, -2);\n        tcLp.setMargins(dp(10), dp(10), dp(10), 0);\n        topArea.addView(topCard, tcLp);")
rep("        topLp.setMargins(dp(10), dp(10), dp(10), 0);\n        root.addView(topArea, topLp);",
    "        topLp.setMargins(0, 0, 0, 0);\n        root.addView(topArea, topLp);")
rep("        if (state == NAV) topLp.setMargins(0, 0, 0, 0); else topLp.setMargins(dp(10), dp(10), dp(10), 0);\n        topArea.setLayoutParams(topLp);\n","")

# ---- nav banner: rounded hanging card + arrow plate ----
rep("""        navBanner.setPadding(dp(14), dp(12), dp(14), dp(12));
        navBanner.setBackground(Ui.corners(this, pal.nav, 0, 0, 0, 0, 0));""","""        navBanner.setPadding(dp(14), dp(12), dp(14), dp(15));
        navBanner.setBackground(Ui.hanging(this, pal.nav, 22));""")
rep("""        navBanner.addView(navArrow, new LinearLayout.LayoutParams(dp(60), dp(60)));""","""        navArrow.setBackground(Ui.round(this, 0x26FFFFFF, 18, 0));
        navBanner.addView(navArrow, new LinearLayout.LayoutParams(dp(62), dp(62)));""")
rep("""        thenRow.setPadding(dp(14), dp(2), dp(14), dp(2));""","""        thenRow.setPadding(dp(16), dp(3), dp(14), dp(6));""")
rep("""        LinearLayout.LayoutParams thenLp = new LinearLayout.LayoutParams(-2, -2);
        topArea.addView(thenRow, thenLp);""","""        LinearLayout.LayoutParams thenLp = new LinearLayout.LayoutParams(-2, -2);
        thenLp.setMargins(dp(14), dp(8), 0, 0);
        topArea.addView(thenRow, thenLp);""")

# ---- bottom panel paddings & go button ----
rep("        etaPanel.setPadding(dp(12), dp(8), dp(12), dp(8));","        etaPanel.setPadding(dp(14), dp(13), dp(14), dp(10));")
rep("        goBtn.setPadding(dp(22), dp(10), dp(22), dp(10));","        goBtn.setPadding(dp(26), dp(11), dp(26), dp(11));")

# ---- press feedback on buttons (created in onCreate) ----
rep("""        icSearch.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { doSearch(); } });""",
    """        icSearch.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { doSearch(); } });
        Ui.Anim.press(icSearch);""")
rep("""        icStar.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { showPlaces(); } });""",
    """        icStar.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { showPlaces(); } });
        Ui.Anim.press(icStar);""")
rep("""        btnReport.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { showMenu(); } });""",
    """        btnReport.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { showMenu(); } });
        Ui.Anim.press(btnReport, 0.88f);""")
rep("""        btnFav.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { toggleFav(); } });""",
    """        btnFav.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { toggleFav(); } });
        Ui.Anim.press(btnFav);""")
rep("""        goBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { startNav(); } });""",
    """        goBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { startNav(); } });
        Ui.Anim.press(goBtn, 0.93f);""")
rep("""        btnChev.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { showNavMenu(); } });""",
    """        btnChev.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { showNavMenu(); } });
        Ui.Anim.press(btnChev);""")
rep("""            public void onClick(View v) { if (state == IDLE) openSearch(); else clearRoute(); }
        });""","""            public void onClick(View v) { if (state == IDLE) openSearch(); else clearRoute(); }
        });
        Ui.Anim.press(btnCancel);""")
rep("""        v.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(46), dp(46));""","""        v.setOnClickListener(l);
        Ui.Anim.press(v);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(46), dp(46));""")

# ---- theme: modern lifted surfaces ----
rep("""        topCard.setBackground(Ui.round(this, cardA, 28, pal.stroke));
        etaPanel.setBackground(Ui.corners(this, pal.card, 18, 18, 0, 0, pal.stroke));
        status.setBackground(Ui.round(this, cardA, 20, pal.stroke));
        goBtn.setBackground(Ui.round(this, 0xFF2FA4FF, 24, 0));
        navBanner.setBackground(Ui.corners(this, pal.nav, 0, 0, 0, 0, 0));
        thenRow.setBackground(Ui.corners(this, pal.navSub, 0, 0, 16, 16, 0));""","""        topCard.setBackground(Ui.lifted(this, cardA, 28, pal.stroke));
        etaPanel.setBackground(Ui.sheet(this, pal.card, 26, pal.stroke));
        status.setBackground(Ui.lifted(this, cardA, 20, pal.stroke));
        goBtn.setBackground(Ui.gradState(this, Ui.BTN_A, Ui.BTN_B, 24));
        navBanner.setBackground(Ui.hanging(this, pal.nav, 22));
        thenRow.setBackground(Ui.lifted(this, pal.navSub, 18, 0));""")
rep("            i.setBackground(Ui.stateBg(this, cardA, pal.press, 23, pal.stroke));","            i.setBackground(Ui.liftedCircleState(this, cardA, pal.press, pal.stroke));")

# ---- night shade: soft fade ----
rep("        nightShade.setVisibility(pal.dark && Prefs.b(this, Prefs.NIGHT_SHADE, true) ? View.VISIBLE : View.GONE);\n\n        speedView",
    "        Ui.Anim.vis(nightShade, pal.dark && Prefs.b(this, Prefs.NIGHT_SHADE, true), 0, 0);\n\n        speedView")

# ---- icon swaps pop ----
rep("""        if (btnSound != null) btnSound.setType(Prefs.b(this, Prefs.VOICE, true) ? Ui.Icon.SOUND : Ui.Icon.MUTE);""",
    """        if (btnSound == null) return;
        int t = Prefs.b(this, Prefs.VOICE, true) ? Ui.Icon.SOUND : Ui.Icon.MUTE;
        if (btnSound.getType() != t) { btnSound.setType(t); Ui.Anim.pop(btnSound); }""")
rep("""            Prefs.sp(this).edit().putString(Prefs.FAVS, nw.toString()).apply();
            updateFavIcon();""","""            Prefs.sp(this).edit().putString(Prefs.FAVS, nw.toString()).apply();
            updateFavIcon();
            Ui.Anim.pop(btnFav);""")

# ---- screen states with motion ----
old_state=s[s.index("    private void applyState() {"):s.index("    private void updateClock() {")]
new_state='''    private void applyState() {
        Ui.Anim.vis(topCard, state == IDLE && searchOpen, 0, -44);
        Ui.Anim.vis(navBanner, state == NAV, 0, -96);
        if (state != NAV) Ui.Anim.vis(thenRow, false, 0, -30);
        etaPanel.setVisibility(View.VISIBLE);
        Ui.Anim.popVis(goBtn, state == PREVIEW);
        Ui.Anim.popVis(btnFav, state == PREVIEW);
        Ui.Anim.popVis(btnChev, state == NAV);
        Ui.Anim.vis(etaSub, state != IDLE, 0, 10);
        int ct = state == IDLE ? Ui.Icon.SEARCH : Ui.Icon.CLOSE;
        if (btnCancel.getType() != ct) { btnCancel.setType(ct); Ui.Anim.pop(btnCancel); }
        btnCancel.setColor(state == IDLE ? pal.accent : pal.sub);
        if (state == IDLE) updateClock();
        Ui.Anim.vis(status, state == IDLE && status.getText().length() > 0, 0, 16);
        Ui.Anim.vis(rightTop, state == NAV, 70, 0);
        rightTopLp.topMargin = dp(state == NAV ? 134 : 10);
        rightTop.setLayoutParams(rightTopLp);
        applyKeepScreen();
    }

'''
s=s.replace(old_state,new_state)
rep("""        status.setText(s);
        if (state == IDLE) status.setVisibility(s.length() > 0 ? View.VISIBLE : View.GONE);""","""        status.setText(s);
        if (state == IDLE) Ui.Anim.vis(status, s.length() > 0, 0, 16);""")

# ---- navigation banner updates ----
rep("""        navDist.setText(fmtDist(d));
        navText.setText(nx.name.length() > 0 ? nx.name : instr(nx));
        navArrow.setType(iconFor(nx));
        if (cur + 2 <= last) { thenIcon.setType(iconFor(steps.get(cur + 2))); thenRow.setVisibility(View.VISIBLE); }
        else thenRow.setVisibility(View.GONE);""","""        navDist.setText(fmtDist(d));
        Ui.Anim.swapText(navText, nx.name.length() > 0 ? nx.name : instr(nx));
        int arrowIcon = iconFor(nx);
        if (navArrow.getType() != arrowIcon || shownStep != cur) {
            navArrow.setType(arrowIcon);
            if (shownStep != cur) Ui.Anim.pop(navArrow);
            shownStep = cur;
        }
        if (cur + 2 <= last) {
            int then = iconFor(steps.get(cur + 2));
            if (thenIcon.getType() != then) { thenIcon.setType(then); Ui.Anim.pop(thenIcon); }
            Ui.Anim.vis(thenRow, true, 0, -26);
        } else Ui.Anim.vis(thenRow, false, 0, -26);""")
rep("    private void setState(int s) { state = s; applyState(); }","    private int shownStep = -1;   // הפנייה שמוצגת כרגע בבאנר (כדי להפעיל אנימציה רק כשהיא מתחלפת)\n\n    private void setState(int s) { state = s; applyState(); }")
rep("""        setState(NAV);
        setFollow(true);
        lastAutoZoom = -1;
        cur = 0;""","""        shownStep = -1;
        setState(NAV);
        setFollow(true);
        lastAutoZoom = -1;
        cur = 0;""")
rep("""        steps = null; rx = null;
        searchOpen = false;""","""        steps = null; rx = null;
        shownStep = -1;
        searchOpen = false;""")

# ---- intro animation ----
rep("""        applyState();
        if (Prefs.b(this, Prefs.VOICE, true)) initTts(); // כדי שהקול יהיה מוכן כבר ללחיצה על "צא\"""","""        applyState();
        if (Prefs.b(this, Prefs.VOICE, true)) initTts(); // כדי שהקול יהיה מוכן כבר ללחיצה על "צא"
        root.post(new Runnable() { public void run() { playIntro(); } });""")

intro='''
    /** אנימציית פתיחה: הפאנל התחתון עולה, הכפתורים קופצים בזה אחר זה והמד מופיע. */
    private void playIntro() {
        if (!Ui.Anim.on(this)) return;
        etaPanel.setTranslationY(dp(150));
        Ui.Anim.pa(etaPanel, 480, 60, Ui.Anim.DEC).translationY(0f);
        View[] pops = {fabIn, fabOut, fabLoc, btnReport};
        for (int i = 0; i < pops.length; i++) {
            View v = pops[i];
            v.setAlpha(0f); v.setScaleX(0.3f); v.setScaleY(0.3f);
            Ui.Anim.pa(v, 420, 180 + 80L * i, Ui.Anim.OVER).alpha(1f).scaleX(1f).scaleY(1f);
        }
        speedView.setAlpha(0f); speedView.setScaleX(0.6f); speedView.setScaleY(0.6f);
        Ui.Anim.pa(speedView, 460, 260, Ui.Anim.OVER).alpha(1f).scaleX(1f).scaleY(1f);
    }
'''
rep("    private Paint paint(int color, Style style, float width) {",intro.lstrip('\n')+"\n    private Paint paint(int color, Style style, float width) {")

open('src/MainActivity.java','w',encoding='utf-8').write(s)
print("patched OK")