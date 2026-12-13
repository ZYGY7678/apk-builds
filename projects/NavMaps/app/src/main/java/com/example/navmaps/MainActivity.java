package com.example.navmaps;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.os.Handler;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;
import org.mapsforge.core.graphics.Paint;
import org.mapsforge.core.graphics.Style;
import org.mapsforge.core.model.BoundingBox;
import org.mapsforge.core.model.LatLong;
import org.mapsforge.core.model.MapPosition;
import org.mapsforge.core.util.LatLongUtils;
import org.mapsforge.map.android.graphics.AndroidGraphicFactory;
import org.mapsforge.map.android.util.AndroidUtil;
import org.mapsforge.map.android.view.MapView;
import org.mapsforge.map.layer.Layers;
import org.mapsforge.map.layer.cache.TileCache;
import org.mapsforge.map.layer.overlay.Circle;
import org.mapsforge.map.layer.overlay.Polyline;
import org.mapsforge.map.layer.renderer.TileRendererLayer;
import org.mapsforge.map.reader.MapFile;
import org.mapsforge.map.rendertheme.InternalRenderTheme;

import java.io.File;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity implements LocationListener {
    private static final int REQ_PICK = 1;
    private static final String KEY_PATH = Prefs.MAP_PATH;
    private static final int IDLE = 0, PREVIEW = 1, NAV = 2;

    /** צעד בהוראות הניווט (OSRM). */
    private static final class Step {
        double lat, lon, dist, along;
        String type = "", mod = "", name = "";
        int exit;
    }

    // ----- מפה -----
    private FrameLayout root;
    private MapView mapView;
    private View nightShade;
    private TileCache tileCache;
    private TileRendererLayer rendererLayer;
    private MapFile mapFile;
    private Circle me, dest;
    private Polyline routeLine, routeCase;
    private Paint routePaint, casePaint;
    private int appliedMapTheme = -1;

    // ----- ממשק -----
    private Ui.Pal pal;
    private LinearLayout topCard, navBanner, rightTop, fabs, etaPanel;
    private LinearLayout.LayoutParams statusLp;
    private FrameLayout.LayoutParams rightTopLp;
    private EditText search;
    private TextView status, navDist, navText, etaTime, etaSub, goBtn;
    private Ui.Icon icSearch, icStar, btnSet, btnMap, btnSound, fabIn, fabOut, fabLoc, navArrow, btnCancel, btnFav;
    private Ui.Speed speedView;
    private final List<Ui.Icon> roundBtns = new ArrayList<Ui.Icon>();

    // ----- מיקום וניווט -----
    private LocationManager lm;
    private Location lastLoc;
    private AlertDialog locDialog;
    private boolean follow = true;
    private int state = IDLE;
    private int panPx = 80;
    private long lastInteract, lastBeep, lastReroute;
    private float speedKmh;
    private int lastAutoZoom = -1;

    private double destLat, destLon;
    private String destName = "";
    private double routeDist, routeDur, total, lon0, lat0, mx, my;
    private double[] rx, ry, cum;
    private List<Step> steps;
    private int cur, offCount;
    private boolean[] ann1, ann2;
    private boolean rerouting;
    private double projDist;

    // ----- קול -----
    private TextToSpeech tts;
    private boolean ttsReady, ttsWarned;
    private ToneGenerator tone;
    private final Handler handler = new Handler();
    private final Runnable tick = new Runnable() {
        public void run() {
            int[] secs = {0, 5, 10, 20};
            int ar = Prefs.i(MainActivity.this, Prefs.AUTO_RECENTER, 1);
            if (state != IDLE && !follow && ar > 0 && ar < 4
                    && System.currentTimeMillis() - lastInteract > secs[ar] * 1000L && me.getPosition() != null) {
                centerOnMe();
            }
            handler.postDelayed(this, 1000);
        }
    };

    private int dp(float v) { return Ui.dp(this, v); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        AndroidGraphicFactory.createInstance(getApplication());
        pal = Ui.pal(this);
        follow = Prefs.b(this, Prefs.FOLLOW_START, true);

        root = new FrameLayout(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        root.setFocusable(true);
        root.setFocusableInTouchMode(true);

        mapView = new MapView(this);
        mapView.setClickable(true);
        mapView.setFocusable(false);
        mapView.getMapScaleBar().setVisible(true);
        mapView.setBuiltInZoomControls(false);
        try { // מרים את סרגל קנה המידה מעל הכפתורים (אם הגרסה תומכת)
            java.lang.reflect.Method m = mapView.getMapScaleBar().getClass().getMethod("setMarginVertical", int.class);
            m.invoke(mapView.getMapScaleBar(), dp(150));
        } catch (Throwable ignored) {}
        mapView.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    if (follow) setFollow(false);
                    lastInteract = System.currentTimeMillis();
                }
                return false;
            }
        });
        root.addView(mapView, new FrameLayout.LayoutParams(-1, -1));

        nightShade = new View(this);
        nightShade.setBackgroundColor(0x6006101C);
        nightShade.setVisibility(View.GONE);
        root.addView(nightShade, new FrameLayout.LayoutParams(-1, -1));

        // ===== אזור עליון: כרטיס חיפוש / באנר ניווט =====
        LinearLayout topArea = new LinearLayout(this);
        topArea.setOrientation(LinearLayout.VERTICAL);

        topCard = new LinearLayout(this);
        topCard.setOrientation(LinearLayout.HORIZONTAL);
        topCard.setGravity(Gravity.CENTER_VERTICAL);
        topCard.setPadding(dp(6), dp(2), dp(6), dp(2));
        icSearch = new Ui.Icon(this, Ui.Icon.SEARCH, pal.accent);
        icSearch.setFocusable(false);
        icSearch.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { doSearch(); } });
        topCard.addView(icSearch, new LinearLayout.LayoutParams(dp(44), dp(48)));
        search = new EditText(this);
        search.setHint("לאן?");
        search.setSingleLine(true);
        search.setBackgroundColor(0);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            public boolean onEditorAction(TextView v, int id, KeyEvent e) {
                if (id == EditorInfo.IME_ACTION_SEARCH
                        || (e != null && e.getKeyCode() == KeyEvent.KEYCODE_ENTER && e.getAction() == KeyEvent.ACTION_DOWN)) {
                    doSearch();
                    return true;
                }
                return false;
            }
        });
        topCard.addView(search, new LinearLayout.LayoutParams(0, dp(48), 1f));
        icStar = new Ui.Icon(this, Ui.Icon.STAR, pal.accent);
        icStar.setFocusable(false);
        icStar.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { showPlaces(); } });
        topCard.addView(icStar, new LinearLayout.LayoutParams(dp(44), dp(48)));
        topArea.addView(topCard, new LinearLayout.LayoutParams(-1, -2));

        navBanner = new LinearLayout(this);
        navBanner.setOrientation(LinearLayout.HORIZONTAL);
        navBanner.setGravity(Gravity.CENTER_VERTICAL);
        navBanner.setPadding(dp(12), dp(10), dp(14), dp(10));
        navBanner.setBackground(Ui.round(this, pal.nav, 20, 0));
        navBanner.setVisibility(View.GONE);
        navArrow = new Ui.Icon(this, Ui.Icon.STRAIGHT, 0xFFFFFFFF);
        navBanner.addView(navArrow, new LinearLayout.LayoutParams(dp(60), dp(60)));
        LinearLayout nt = new LinearLayout(this);
        nt.setOrientation(LinearLayout.VERTICAL);
        nt.setPadding(dp(10), 0, 0, 0);
        navDist = new TextView(this);
        navDist.setTextColor(0xFFFFFFFF);
        navDist.setTextSize(28);
        navDist.setTypeface(Typeface.DEFAULT_BOLD);
        nt.addView(navDist);
        navText = new TextView(this);
        navText.setTextColor(0xFFD6E2F0);
        navText.setTextSize(16);
        nt.addView(navText);
        navBanner.addView(nt, new LinearLayout.LayoutParams(0, -2, 1f));
        topArea.addView(navBanner, new LinearLayout.LayoutParams(-1, -2));

        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        tl.setMargins(dp(10), dp(10), dp(10), 0);
        root.addView(topArea, tl);

        // ===== כפתורי צד ימין-עליון =====
        rightTop = new LinearLayout(this);
        rightTop.setOrientation(LinearLayout.VERTICAL);
        btnSet = roundBtn(rightTop, Ui.Icon.GEAR, new View.OnClickListener() { public void onClick(View v) { openSettings(); } });
        btnMap = roundBtn(rightTop, Ui.Icon.MAP, new View.OnClickListener() { public void onClick(View v) { openPicker(); } });
        btnSound = roundBtn(rightTop, Ui.Icon.SOUND, new View.OnClickListener() {
            public void onClick(View v) {
                boolean on = !Prefs.b(MainActivity.this, Prefs.VOICE, true);
                Prefs.sp(MainActivity.this).edit().putBoolean(Prefs.VOICE, on).apply();
                if (!on && tts != null) tts.stop();
                updateSoundIcon();
                toast(on ? "קול פועל" : "קול מושתק");
            }
        });
        rightTopLp = new FrameLayout.LayoutParams(-2, -2, Gravity.RIGHT | Gravity.TOP);
        rightTopLp.setMargins(0, dp(76), dp(10), 0);
        root.addView(rightTop, rightTopLp);

        // ===== אזור תחתון: מד מהירות + זום, ואז פאנל מידע =====
        LinearLayout bottomCol = new LinearLayout(this);
        bottomCol.setOrientation(LinearLayout.VERTICAL);

        LinearLayout midRow = new LinearLayout(this);
        midRow.setOrientation(LinearLayout.HORIZONTAL);
        midRow.setGravity(Gravity.BOTTOM);
        speedView = new Ui.Speed(this, pal);
        midRow.addView(speedView, new LinearLayout.LayoutParams(dp(88), dp(88)));
        View spacer = new View(this);
        midRow.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
        fabs = new LinearLayout(this);
        fabs.setOrientation(LinearLayout.VERTICAL);
        fabIn = roundBtn(fabs, Ui.Icon.PLUS, new View.OnClickListener() {
            public void onClick(View v) { mapView.getModel().mapViewPosition.zoomIn(); } });
        fabOut = roundBtn(fabs, Ui.Icon.MINUS, new View.OnClickListener() {
            public void onClick(View v) { mapView.getModel().mapViewPosition.zoomOut(); } });
        fabLoc = roundBtn(fabs, Ui.Icon.LOCATE, new View.OnClickListener() { public void onClick(View v) { centerOnMe(); } });
        midRow.addView(fabs, new LinearLayout.LayoutParams(-2, -2));
        bottomCol.addView(midRow, new LinearLayout.LayoutParams(-1, -2));

        status = new TextView(this);
        status.setTypeface(Typeface.DEFAULT_BOLD);
        status.setGravity(Gravity.CENTER);
        status.setPadding(dp(16), dp(9), dp(16), dp(9));
        statusLp = new LinearLayout.LayoutParams(-2, -2);
        statusLp.gravity = Gravity.CENTER_HORIZONTAL;
        statusLp.topMargin = dp(8);
        bottomCol.addView(status, statusLp);

        etaPanel = new LinearLayout(this);
        etaPanel.setOrientation(LinearLayout.HORIZONTAL);
        etaPanel.setGravity(Gravity.CENTER_VERTICAL);
        etaPanel.setPadding(dp(10), dp(10), dp(10), dp(10));
        etaPanel.setVisibility(View.GONE);
        btnCancel = new Ui.Icon(this, Ui.Icon.CLOSE, pal.text);
        btnCancel.setFocusable(false);
        btnCancel.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { clearRoute(); } });
        etaPanel.addView(btnCancel, new LinearLayout.LayoutParams(dp(46), dp(46)));
        LinearLayout et = new LinearLayout(this);
        et.setOrientation(LinearLayout.VERTICAL);
        et.setGravity(Gravity.CENTER);
        etaTime = new TextView(this);
        etaTime.setTextSize(24);
        etaTime.setTypeface(Typeface.DEFAULT_BOLD);
        etaTime.setGravity(Gravity.CENTER);
        et.addView(etaTime);
        etaSub = new TextView(this);
        etaSub.setTextSize(14);
        etaSub.setGravity(Gravity.CENTER);
        et.addView(etaSub);
        etaPanel.addView(et, new LinearLayout.LayoutParams(0, -2, 1f));
        btnFav = new Ui.Icon(this, Ui.Icon.STAR, pal.accent);
        btnFav.setFocusable(false);
        btnFav.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { toggleFav(); } });
        etaPanel.addView(btnFav, new LinearLayout.LayoutParams(dp(46), dp(46)));
        goBtn = new TextView(this);
        goBtn.setText("צא!");
        goBtn.setTextSize(18);
        goBtn.setTypeface(Typeface.DEFAULT_BOLD);
        goBtn.setTextColor(0xFFFFFFFF);
        goBtn.setGravity(Gravity.CENTER);
        goBtn.setPadding(dp(22), dp(10), dp(22), dp(10));
        goBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { startNav(); } });
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-2, -2);
        gl.leftMargin = dp(6);
        etaPanel.addView(goBtn, gl);
        LinearLayout.LayoutParams el = new LinearLayout.LayoutParams(-1, -2);
        el.topMargin = dp(8);
        bottomCol.addView(etaPanel, el);

        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        bl.setMargins(dp(10), 0, dp(10), dp(10));
        root.addView(bottomCol, bl);

        setContentView(root);
        root.requestFocus();

        tileCache = AndroidUtil.createTileCache(this, "navmaps_cache",
                mapView.getModel().displayModel.getTileSize(), 1f,
                mapView.getModel().frameBufferModel.getOverdrawFactor());

        me = new Circle(null, 20f, paint(0xCC1E64FF, Style.FILL, 0), paint(0xFFFFFFFF, Style.STROKE, 4));
        dest = new Circle(null, 25f, paint(0xCCE02020, Style.FILL, 0), paint(0xFFFFFFFF, Style.STROKE, 4));
        routePaint = paint(0xFF2D9BFF, Style.STROKE, 8);
        casePaint = paint(0xFFFFFFFF, Style.STROKE, 14);

        lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        applyTheme();

        String saved = Prefs.sp(this).getString(KEY_PATH, null);
        if (saved != null && new File(saved).isFile()) loadMap(new File(saved));
        else showStatus("לא נבחרה מפה. לחץ על סמל המפה או על 0 לבחירת קובץ .map");
        applyState();
    }

    private Paint paint(int color, Style style, float width) {
        Paint p = AndroidGraphicFactory.INSTANCE.createPaint();
        p.setColor(color);
        p.setStyle(style);
        if (width > 0) p.setStrokeWidth(width);
        return p;
    }

    // ===================== עיצוב והגדרות =====================
    private Ui.Icon roundBtn(LinearLayout parent, int type, View.OnClickListener l) {
        Ui.Icon v = new Ui.Icon(this, type, pal.text);
        v.setFocusable(false);
        v.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(46), dp(46));
        lp.topMargin = dp(8);
        parent.addView(v, lp);
        roundBtns.add(v);
        return v;
    }

    private void applyTheme() {
        pal = Ui.pal(this);
        int cardA = Ui.alpha(pal.card, 0xF4);
        topCard.setBackground(Ui.round(this, cardA, 28, pal.stroke));
        etaPanel.setBackground(Ui.round(this, cardA, 24, pal.stroke));
        status.setBackground(Ui.round(this, cardA, 20, pal.stroke));
        goBtn.setBackground(Ui.round(this, pal.good, 24, 0));
        navBanner.setBackground(Ui.round(this, pal.nav, 20, 0));
        search.setTextColor(pal.text);
        search.setHintTextColor(pal.hint);
        status.setTextColor(pal.text);
        etaTime.setTextColor(pal.text);
        etaSub.setTextColor(pal.sub);
        icSearch.setColor(pal.accent);
        icStar.setColor(pal.accent);
        btnFav.setColor(pal.accent);
        btnCancel.setColor(pal.sub);
        btnCancel.setBackground(Ui.stateBg(this, pal.press, pal.stroke, 23, 0));
        for (Ui.Icon i : roundBtns) {
            i.setColor(pal.text);
            i.setBackground(Ui.stateBg(this, cardA, pal.press, 23, pal.stroke));
        }
        speedView.setPal(pal);
        casePaint.setColor(pal.dark ? 0xFF0B1620 : 0xFFFFFFFF);
        updateFollowIcon();
        updateSoundIcon();
    }

    private void updateFollowIcon() { if (fabLoc != null) fabLoc.setColor(follow ? pal.accent : pal.text); }
    private void updateSoundIcon() {
        if (btnSound != null) btnSound.setType(Prefs.b(this, Prefs.VOICE, true) ? Ui.Icon.SOUND : Ui.Icon.MUTE);
    }
    private void setFollow(boolean f) { follow = f; updateFollowIcon(); }

    private void applyPrefs() {
        applyTheme();
        int ts = Prefs.i(this, Prefs.TEXT_SIZE, 1);
        float[] sizes = {13f, 15f, 18f};
        if (ts < 0 || ts > 2) ts = 1;
        status.setTextSize(sizes[ts]);
        search.setTextSize(sizes[ts] + 2);
        navText.setTextSize(sizes[ts] + 1);
        try { mapView.getMapScaleBar().setVisible(Prefs.b(this, Prefs.SCALE_BAR, true)); } catch (Throwable ignored) {}
        fabs.setVisibility(Prefs.b(this, Prefs.SHOW_FABS, true) ? View.VISIBLE : View.GONE);
        nightShade.setVisibility(pal.dark && Prefs.b(this, Prefs.NIGHT_SHADE, true) ? View.VISIBLE : View.GONE);

        speedView.setVisibility(Prefs.b(this, Prefs.SPEEDO, true) ? View.VISIBLE : View.INVISIBLE);
        int[] sd = {72, 88, 108};
        int ss = Prefs.i(this, Prefs.SPEEDO_SIZE, 1);
        int size = dp(sd[ss < 0 || ss > 2 ? 1 : ss]);
        LinearLayout.LayoutParams sl = (LinearLayout.LayoutParams) speedView.getLayoutParams();
        if (sl.width != size) { sl.width = size; sl.height = size; speedView.setLayoutParams(sl); }

        int[] pans = {50, 80, 140};
        int ps = Prefs.i(this, Prefs.PAN_STEP, 1);
        panPx = pans[ps < 0 || ps > 2 ? 1 : ps];

        int rc = Prefs.i(this, Prefs.ROUTE_COLOR, 0);
        int rw = Prefs.i(this, Prefs.ROUTE_WIDTH, 1);
        float[] widths = {5f, 8f, 12f};
        float w = dp(widths[rw < 0 || rw > 2 ? 1 : rw]);
        routePaint.setColor(Prefs.ROUTE_COLORS[rc < 0 || rc >= Prefs.ROUTE_COLORS.length ? 0 : rc]);
        routePaint.setStrokeWidth(w);
        casePaint.setStrokeWidth(w + dp(4));
        if (routeLine != null) routeLine.requestRedraw();
        if (routeCase != null) routeCase.requestRedraw();

        if (Prefs.b(this, Prefs.PURGE_CACHE, false)) {
            Prefs.sp(this).edit().putBoolean(Prefs.PURGE_CACHE, false).apply();
            try { tileCache.purge(); } catch (Throwable ignored) {}
            if (rendererLayer != null) rendererLayer.requestRedraw();
            toast("מטמון המפה נוקה");
        }

        int mt = Prefs.i(this, Prefs.MAP_THEME, 0);
        if (rendererLayer != null && mt != appliedMapTheme) {
            String saved = Prefs.sp(this).getString(KEY_PATH, null);
            if (saved != null && new File(saved).isFile()) loadMap(new File(saved), true);
        }
        applyKeepScreen();
        updateSpeedView();
    }

    private void applyKeepScreen() {
        int k = Prefs.i(this, Prefs.KEEP2, 1);
        boolean on = k == 2 || (k == 1 && state == NAV);
        if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private void openSettings() { startActivity(new Intent(this, SettingsActivity.class)); }

    private void showMenu() {
        dlg().setItems(new String[]{"בחירת מפה", "מועדפים והיסטוריה", "הגדרות"}, new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface d, int i) {
                if (i == 0) openPicker(); else if (i == 1) showPlaces(); else openSettings();
            }
        }).show();
    }

    private AlertDialog.Builder dlg() {
        return new AlertDialog.Builder(this, pal.dark ? AlertDialog.THEME_HOLO_DARK : AlertDialog.THEME_HOLO_LIGHT);
    }

    private void centerOnMe() {
        setFollow(true);
        LatLong p = me.getPosition();
        if (p != null) mapView.getModel().mapViewPosition.setCenter(p);
        else toast("אין עדיין מיקום");
    }

    /** מצבי מסך: רגיל / תצוגת מסלול / ניווט. */
    private void applyState() {
        topCard.setVisibility(state == IDLE ? View.VISIBLE : View.GONE);
        navBanner.setVisibility(state == NAV ? View.VISIBLE : View.GONE);
        etaPanel.setVisibility(state == IDLE ? View.GONE : View.VISIBLE);
        goBtn.setVisibility(state == PREVIEW ? View.VISIBLE : View.GONE);
        status.setVisibility(state == IDLE && status.getText().length() > 0 ? View.VISIBLE : View.GONE);
        rightTopLp.topMargin = dp(state == IDLE ? 76 : state == PREVIEW ? 10 : 118);
        rightTop.setLayoutParams(rightTopLp);
        applyKeepScreen();
    }

    private void showStatus(String s) {
        status.setText(s);
        if (state == IDLE) status.setVisibility(s.length() > 0 ? View.VISIBLE : View.GONE);
    }

    // ===================== מפה =====================
    private void openPicker() {
        Intent i = new Intent(this, FileBrowserActivity.class);
        String saved = Prefs.sp(this).getString(KEY_PATH, null);
        if (saved != null) i.putExtra(FileBrowserActivity.EXTRA_START_DIR, new File(saved).getParent());
        startActivityForResult(i, REQ_PICK);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (req == REQ_PICK && res == RESULT_OK && data != null) {
            String p = data.getStringExtra(FileBrowserActivity.EXTRA_PATH);
            if (p != null) loadMap(new File(p));
        }
    }

    private void loadMap(File f) { loadMap(f, false); }

    private void loadMap(File f, boolean keepPos) {
        String err = MapValidator.check(f);
        if (err != null) { toast(err); return; }
        MapFile mf;
        BoundingBox bb;
        try {
            mf = new MapFile(f);
            bb = mf.boundingBox();
            if (bb == null) { mf.close(); toast("המפה לא מכילה גבולות גיאוגרפיים"); return; }
        } catch (Throwable t) {
            toast("טעינת המפה נכשלה: " + t.getMessage());
            return;
        }
        MapPosition oldPos = keepPos ? mapView.getModel().mapViewPosition.getMapPosition() : null;
        Layers layers = mapView.getLayerManager().getLayers();
        if (rendererLayer != null) {
            layers.remove(rendererLayer);
            rendererLayer.onDestroy();
            rendererLayer = null;
        }
        if (mapFile != null) { try { mapFile.close(); } catch (Throwable ignored) {} }
        mapFile = mf;
        tileCache.purge();

        rendererLayer = new TileRendererLayer(tileCache, mf,
                mapView.getModel().mapViewPosition, AndroidGraphicFactory.INSTANCE);
        appliedMapTheme = Prefs.i(this, Prefs.MAP_THEME, 0);
        rendererLayer.setXmlRenderTheme(appliedMapTheme == 1 ? InternalRenderTheme.DEFAULT : InternalRenderTheme.OSMARENDER);
        layers.add(0, rendererLayer);
        restackOverlays();

        mapView.getModel().mapViewPosition.setMapLimit(bb);
        if (oldPos != null) {
            mapView.getModel().mapViewPosition.setMapPosition(oldPos);
        } else {
            LatLong center = mf.startPosition();
            if (center == null) center = bb.getCenterPoint();
            Byte z = mf.startZoomLevel();
            mapView.getModel().mapViewPosition.setMapPosition(new MapPosition(center, z != null ? z : (byte) 12));
        }

        Prefs.sp(this).edit().putString(KEY_PATH, f.getAbsolutePath()).apply();
        showStatus("מפה: " + f.getName());
        if (!keepPos) toast("המפה נטענה: " + f.getName());
    }

    /** סדר שכבות: מפה, מסגרת מסלול, מסלול, יעד, אני. */
    private void restackOverlays() {
        Layers layers = mapView.getLayerManager().getLayers();
        if (routeCase != null) layers.remove(routeCase);
        if (routeLine != null) layers.remove(routeLine);
        layers.remove(dest);
        layers.remove(me);
        if (routeCase != null) layers.add(routeCase);
        if (routeLine != null) layers.add(routeLine);
        layers.add(dest);
        layers.add(me);
    }

    // ===================== מיקום =====================
    private boolean locationEnabled() {
        try {
            return lm.isProviderEnabled(LocationManager.GPS_PROVIDER)
                    || lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
        } catch (Throwable t) { return false; }
    }

    private void askEnableLocation() {
        if (isFinishing() || (locDialog != null && locDialog.isShowing())) return;
        locDialog = dlg()
                .setTitle("המיקום כבוי")
                .setMessage("כדי לנווט מהמיקום שלך יש להדליק את שירותי המיקום (GPS).")
                .setPositiveButton("פתח הגדרות", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        try { startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)); }
                        catch (Throwable t) { toast("פתח ידנית: הגדרות > מיקום"); }
                    }
                })
                .setNegativeButton("ביטול", null)
                .show();
    }

    private Location bestLocation() {
        if (lastLoc != null) return lastLoc;
        try {
            Location l = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            if (l == null) l = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
            return l;
        } catch (Throwable t) { return null; }
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyPrefs();
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, 1000);
        if (!locationEnabled()) { askEnableLocation(); return; }
        int gm = Prefs.i(this, Prefs.GPS_MODE, 1);
        long[] gT = {5000, 1000, 500}, nT = {10000, 3000, 2000};
        float[] gD = {10, 1, 0}, nD = {20, 5, 2};
        if (gm < 0 || gm > 2) gm = 1;
        try {
            lm.removeUpdates(this);
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER))
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, gT[gm], gD[gm], this);
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER))
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, nT[gm], nD[gm], this);
        } catch (Throwable t) { toast("שירותי מיקום לא זמינים"); }
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tick);
        try { lm.removeUpdates(this); } catch (Throwable ignored) {}
    }

    public void onLocationChanged(Location l) {
        boolean keepGps = lastLoc != null && LocationManager.GPS_PROVIDER.equals(lastLoc.getProvider())
                && !LocationManager.GPS_PROVIDER.equals(l.getProvider())
                && l.getTime() - lastLoc.getTime() < 15000;
        if (!keepGps) lastLoc = l;
        float v = lastLoc.hasSpeed() ? lastLoc.getSpeed() : 0f;
        speedKmh = v < 0.5f ? 0f : v * 3.6f;
        LatLong p = new LatLong(lastLoc.getLatitude(), lastLoc.getLongitude());
        me.setLatLong(p);
        me.requestRedraw();
        updateSpeedView();
        if (state == NAV) updateNav(p);
        if (follow && rendererLayer != null) {
            mapView.getModel().mapViewPosition.setCenter(p);
            if (state == NAV && Prefs.b(this, Prefs.AUTO_ZOOM, true)) {
                int z = speedKmh < 25 ? 17 : speedKmh < 55 ? 16 : speedKmh < 85 ? 15 : 14;
                if (z != lastAutoZoom) {
                    lastAutoZoom = z;
                    mapView.getModel().mapViewPosition.setZoomLevel((byte) z);
                }
            }
        }
    }
    public void onStatusChanged(String s, int st, Bundle b) {}
    public void onProviderEnabled(String s) {
        if (locDialog != null && locDialog.isShowing() && locationEnabled()) locDialog.dismiss();
    }
    public void onProviderDisabled(String s) {
        if (!locationEnabled()) askEnableLocation();
    }

    // ===================== מד מהירות =====================
    private void updateSpeedView() {
        boolean mph = Prefs.i(this, Prefs.UNITS, 0) == 1;
        double k = mph ? 0.621371 : 1.0;
        int li = Prefs.i(this, Prefs.SPEED_LIMIT, 0);
        int lim = li > 0 && li < Prefs.LIMITS.length ? Prefs.LIMITS[li] : 0;
        boolean over = lim > 0 && Math.round(speedKmh) > lim;
        speedView.set((int) Math.round(speedKmh * k), mph ? "mph" : "קמ״ש", lim > 0 ? (int) Math.round(lim * k) : 0, over);
        long now = System.currentTimeMillis();
        if (over && Prefs.b(this, Prefs.SPEED_BEEP, true) && now - lastBeep > 4000) {
            lastBeep = now;
            try {
                if (tone == null) tone = new ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90);
                tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 250);
            } catch (Throwable ignored) {}
        }
    }

    // ===================== קול =====================
    private void initTts() {
        if (tts != null) return;
        tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
            public void onInit(int st) {
                if (st == TextToSpeech.SUCCESS) {
                    int r = tts.setLanguage(new Locale("he", "IL"));
                    ttsReady = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED;
                    if (!ttsReady && !ttsWarned) {
                        ttsWarned = true;
                        toast("אין קול בעברית במכשיר – ההכרזות הקוליות לא יפעלו");
                    }
                }
            }
        });
    }

    private void say(String s) {
        if (!Prefs.b(this, Prefs.VOICE, true)) return;
        initTts();
        if (ttsReady) tts.speak(s, TextToSpeech.QUEUE_FLUSH, null);
    }

    // ===================== חיפוש, מועדפים, היסטוריה =====================
    private JSONArray readArr(String key) {
        try { return new JSONArray(Prefs.sp(this).getString(key, "[]")); } catch (Throwable t) { return new JSONArray(); }
    }

    private void addRecent(String q) {
        if (!Prefs.b(this, Prefs.SAVE_HISTORY, true)) return;
        try {
            JSONArray old = readArr(Prefs.RECENTS), nw = new JSONArray();
            nw.put(q);
            for (int i = 0; i < old.length() && nw.length() < 8; i++)
                if (!q.equalsIgnoreCase(old.getString(i))) nw.put(old.getString(i));
            Prefs.sp(this).edit().putString(Prefs.RECENTS, nw.toString()).apply();
        } catch (Throwable ignored) {}
    }

    private int favIndex(String name) {
        JSONArray a = readArr(Prefs.FAVS);
        for (int i = 0; i < a.length(); i++)
            if (name.equals(a.optJSONObject(i).optString("n"))) return i;
        return -1;
    }

    private void toggleFav() {
        if (destName.length() == 0) return;
        try {
            int idx = favIndex(destName);
            JSONArray old = readArr(Prefs.FAVS), nw = new JSONArray();
            if (idx >= 0) {
                for (int i = 0; i < old.length(); i++) if (i != idx) nw.put(old.get(i));
                toast("הוסר מהמועדפים");
            } else {
                JSONObject o = new JSONObject();
                o.put("n", destName); o.put("la", destLat); o.put("lo", destLon);
                nw = old; nw.put(o);
                toast("נשמר במועדפים");
            }
            Prefs.sp(this).edit().putString(Prefs.FAVS, nw.toString()).apply();
            updateFavIcon();
        } catch (Throwable ignored) {}
    }

    private void updateFavIcon() { btnFav.setFilled(favIndex(destName) >= 0); }

    private void showPlaces() {
        final JSONArray favs = readArr(Prefs.FAVS), rec = readArr(Prefs.RECENTS);
        final List<String> items = new ArrayList<String>();
        for (int i = 0; i < favs.length(); i++) items.add("מועדף:  " + favs.optJSONObject(i).optString("n"));
        for (int i = 0; i < rec.length(); i++) items.add("חיפוש:  " + rec.optString(i));
        if (items.isEmpty()) { toast("אין עדיין מועדפים או חיפושים אחרונים"); return; }
        AlertDialog.Builder b = dlg().setTitle("מקומות שמורים")
                .setItems(items.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int i) {
                        if (i < favs.length()) {
                            JSONObject o = favs.optJSONObject(i);
                            startRouteTo(o.optDouble("la"), o.optDouble("lo"), o.optString("n"));
                        } else {
                            search.setText(rec.optString(i - favs.length()));
                            doSearch();
                        }
                    }
                });
        if (favs.length() > 0) {
            b.setNeutralButton("מחק מועדף", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) { showDeleteFav(); }
            });
        }
        b.show();
    }

    private void showDeleteFav() {
        final JSONArray favs = readArr(Prefs.FAVS);
        String[] names = new String[favs.length()];
        for (int i = 0; i < names.length; i++) names[i] = favs.optJSONObject(i).optString("n");
        dlg().setTitle("בחר מועדף למחיקה").setItems(names, new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface d, int idx) {
                try {
                    JSONArray nw = new JSONArray();
                    for (int i = 0; i < favs.length(); i++) if (i != idx) nw.put(favs.get(i));
                    Prefs.sp(MainActivity.this).edit().putString(Prefs.FAVS, nw.toString()).apply();
                    toast("נמחק");
                } catch (Throwable ignored) {}
            }
        }).show();
    }

    private boolean readyToRoute() {
        if (!locationEnabled()) { askEnableLocation(); return false; }
        if (bestLocation() == null) { toast("ממתין לאיתור מיקום... נסה שוב בעוד רגע"); return false; }
        return true;
    }

    private void startRouteTo(double la, double lo, String name) {
        if (!readyToRoute()) return;
        route(la, lo, name, false);
    }

    private void doSearch() {
        final String q = search.getText().toString().trim();
        if (q.length() == 0) { showPlaces(); return; }
        if (!readyToRoute()) return;
        releaseFocus();
        addRecent(q);
        showStatus("מחפש: " + q);
        final Context app = getApplicationContext();
        final int scope = Prefs.i(this, Prefs.SEARCH_SCOPE, 0);
        int[] lims = {3, 6, 10};
        int li = Prefs.i(this, Prefs.SEARCH_LIMIT, 1);
        final int limit = lims[li < 0 || li > 2 ? 1 : li];
        new Thread(new Runnable() {
            public void run() {
                try {
                    String url = "https://nominatim.openstreetmap.org/search?format=json&limit=" + limit
                            + (scope == 0 ? "&countrycodes=il,ps" : "")
                            + "&accept-language=he&q=" + URLEncoder.encode(q, "UTF-8");
                    JSONArray a = new JSONArray(Net.get(app, url));
                    final int n = a.length();
                    final String[] names = new String[n];
                    final double[] lat = new double[n], lon = new double[n];
                    for (int i = 0; i < n; i++) {
                        JSONObject o = a.getJSONObject(i);
                        String dn = o.optString("display_name", "?");
                        names[i] = dn.length() > 80 ? dn.substring(0, 80) + "…" : dn;
                        lat[i] = o.getDouble("lat");
                        lon[i] = o.getDouble("lon");
                    }
                    runOnUiThread(new Runnable() {
                        public void run() {
                            if (n == 0) { showStatus("לא נמצאו תוצאות"); toast("לא נמצאו תוצאות"); }
                            else if (n == 1) route(lat[0], lon[0], names[0], false);
                            else { showStatus(""); showResults(names, lat, lon); }
                        }
                    });
                } catch (final Throwable t) {
                    runOnUiThread(new Runnable() { public void run() {
                        showStatus("החיפוש נכשל");
                        toast("החיפוש נכשל: " + t.getMessage());
                    }});
                }
            }
        }).start();
    }

    private void showResults(final String[] names, final double[] lat, final double[] lon) {
        dlg().setTitle("בחר יעד")
                .setItems(names, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int i) { route(lat[i], lon[i], names[i], false); }
                }).show();
    }

    // ===================== ניתוב =====================
    private void route(final double dLat, final double dLon, final String name, final boolean reroute) {
        Location l = bestLocation();
        if (l == null) { toast("אין מיקום התחלה"); rerouting = false; return; }
        if (!reroute) showStatus("מחשב מסלול...");
        final Context app = getApplicationContext();
        int prof = Prefs.i(this, Prefs.PROFILE, 0);
        if (Prefs.b(this, Prefs.OFFLINE_ROUTE, true)) {
            routeOffline(l.getLatitude(), l.getLongitude(), dLat, dLon, name, reroute, prof);
            return;
        }
        String base = prof == 1 ? "https://routing.openstreetmap.de/routed-bike/route/v1/driving/"
                : prof == 2 ? "https://routing.openstreetmap.de/routed-foot/route/v1/driving/"
                : "https://router.project-osrm.org/route/v1/driving/";
        final String url = String.format(Locale.US,
                base + "%f,%f;%f,%f?overview=full&geometries=polyline&steps=true",
                l.getLongitude(), l.getLatitude(), dLon, dLat);
        new Thread(new Runnable() {
            public void run() {
                try {
                    JSONObject o = new JSONObject(Net.get(app, url));
                    if (!"Ok".equals(o.optString("code"))) throw new Exception("לא נמצא מסלול");
                    JSONObject r = o.getJSONArray("routes").getJSONObject(0);
                    final double dist = r.getDouble("distance"), dur = r.getDouble("duration");
                    final List<LatLong> pts = decode(r.getString("geometry"));
                    final List<Step> st = new ArrayList<Step>();
                    JSONArray legs = r.optJSONArray("legs");
                    for (int li = 0; legs != null && li < legs.length(); li++) {
                        JSONArray sa = legs.getJSONObject(li).optJSONArray("steps");
                        for (int j = 0; sa != null && j < sa.length(); j++) {
                            JSONObject so = sa.getJSONObject(j), mo = so.getJSONObject("maneuver");
                            JSONArray loc = mo.getJSONArray("location");
                            Step s = new Step();
                            s.lon = loc.getDouble(0); s.lat = loc.getDouble(1);
                            s.type = mo.optString("type", ""); s.mod = mo.optString("modifier", "");
                            s.exit = mo.optInt("exit", 0);
                            s.name = so.optString("name", "");
                            s.dist = so.optDouble("distance", 0);
                            st.add(s);
                        }
                    }
                    runOnUiThread(new Runnable() { public void run() {
                        applyRoute(pts, st, dist, dur, name, dLat, dLon, reroute);
                    }});
                } catch (final Throwable t) {
                    runOnUiThread(new Runnable() { public void run() {
                        rerouting = false;
                        if (!reroute) showStatus("חישוב המסלול נכשל");
                        toast("חישוב המסלול נכשל: " + t.getMessage());
                    }});
                }
            }
        }).start();
    }

    private void applyRoute(List<LatLong> pts, List<Step> st, double dist, double dur, String name,
                            double dLat, double dLon, boolean reroute) {
        Layers layers = mapView.getLayerManager().getLayers();
        if (routeLine != null) layers.remove(routeLine);
        if (routeCase != null) layers.remove(routeCase);
        routeCase = new Polyline(casePaint, AndroidGraphicFactory.INSTANCE);
        routeCase.getLatLongs().addAll(pts);
        routeLine = new Polyline(routePaint, AndroidGraphicFactory.INSTANCE);
        routeLine.getLatLongs().addAll(pts);
        dest.setLatLong(new LatLong(dLat, dLon));
        restackOverlays();

        destLat = dLat; destLon = dLon; destName = name;
        routeDist = dist; routeDur = dur;
        steps = st;
        buildGeometry(pts);
        cur = 0; offCount = 0; rerouting = false;
        ann1 = new boolean[steps.size() + 2];
        ann2 = new boolean[steps.size() + 2];
        updateFavIcon();

        if (reroute) {
            lastReroute = System.currentTimeMillis();
            if (me.getPosition() != null) updateNav(me.getPosition());
            return;
        }
        showStatus("");
        setFollow(false);
        fitRoute(pts);
        setState(PREVIEW);
        updateEta(dist, dur);
        if (Prefs.b(this, Prefs.AUTO_START, false)) startNav();
    }

    private void fitRoute(List<LatLong> pts) {
        double minLa = 90, maxLa = -90, minLo = 180, maxLo = -180;
        for (LatLong p : pts) {
            minLa = Math.min(minLa, p.latitude); maxLa = Math.max(maxLa, p.latitude);
            minLo = Math.min(minLo, p.longitude); maxLo = Math.max(maxLo, p.longitude);
        }
        try {
            BoundingBox bb = new BoundingBox(minLa, minLo, maxLa, maxLo);
            byte z = LatLongUtils.zoomForBounds(mapView.getDimension(), bb,
                    mapView.getModel().displayModel.getTileSize());
            mapView.getModel().mapViewPosition.setMapPosition(
                    new MapPosition(bb.getCenterPoint(), (byte) Math.max(3, z - 1)));
        } catch (Throwable ignored) {}
    }

    private void setState(int s) { state = s; applyState(); }

    private void startNav() {
        if (steps == null || steps.size() < 2) { toast("אין הוראות ניווט למסלול הזה"); }
        setState(NAV);
        setFollow(true);
        lastAutoZoom = -1;
        cur = 0;
        LatLong p = me.getPosition();
        if (p != null) {
            mapView.getModel().mapViewPosition.setCenter(p);
            if (!Prefs.b(this, Prefs.AUTO_ZOOM, true)) mapView.getModel().mapViewPosition.setZoomLevel((byte) 16);
            updateNav(p);
        }
        say("מתחילים בנסיעה");
    }

    // ----- גיאומטריה של המסלול (לחישוב התקדמות) -----
    private void buildGeometry(List<LatLong> pts) {
        int n = pts.size();
        lat0 = pts.get(0).latitude; lon0 = pts.get(0).longitude;
        my = 110540.0; mx = 111320.0 * Math.cos(Math.toRadians(lat0));
        rx = new double[n]; ry = new double[n]; cum = new double[n];
        for (int i = 0; i < n; i++) {
            rx[i] = (pts.get(i).longitude - lon0) * mx;
            ry[i] = (pts.get(i).latitude - lat0) * my;
            if (i > 0) { double dx = rx[i] - rx[i - 1], dy = ry[i] - ry[i - 1]; cum[i] = cum[i - 1] + Math.sqrt(dx * dx + dy * dy); }
        }
        total = Math.max(1, cum[n - 1]);
        for (Step s : steps) s.along = project((s.lon - lon0) * mx, (s.lat - lat0) * my);
    }

    /** מחזיר מרחק לאורך המסלול לנקודה הקרובה ביותר; projDist = הסטייה במטרים. */
    private double project(double x, double y) {
        double best = Double.MAX_VALUE, along = 0;
        for (int i = 0; i < rx.length - 1; i++) {
            double ax = rx[i], ay = ry[i], dx = rx[i + 1] - ax, dy = ry[i + 1] - ay;
            double len2 = dx * dx + dy * dy;
            double t = len2 <= 0 ? 0 : ((x - ax) * dx + (y - ay) * dy) / len2;
            if (t < 0) t = 0; else if (t > 1) t = 1;
            double qx = ax + t * dx - x, qy = ay + t * dy - y;
            double d2 = qx * qx + qy * qy;
            if (d2 < best) { best = d2; along = cum[i] + t * Math.sqrt(len2); }
        }
        projDist = Math.sqrt(best);
        return along;
    }

    private void updateNav(LatLong p) {
        if (rx == null || steps == null) return;
        double along = project((p.longitude - lon0) * mx, (p.latitude - lat0) * my);
        double off = projDist;
        double k = routeDist / total;
        double remM = Math.max(0, (total - along) * k);
        double remS = routeDur * Math.max(0, total - along) / total;
        updateEta(remM, remS);

        // סטייה מהמסלול
        if (off > 60) {
            offCount++;
            long now = System.currentTimeMillis();
            if (offCount >= 3 && !rerouting && Prefs.b(this, Prefs.AUTO_REROUTE, true) && now - lastReroute > 15000) {
                rerouting = true;
                say("מחשב מסלול מחדש");
                route(destLat, destLon, destName, true);
            }
        } else offCount = 0;

        // הגעה
        if (remM < 30) { arrived(); return; }

        // צעד הבא
        int last = steps.size() - 1;
        while (cur + 1 < last && (steps.get(cur + 1).along - along) * k < 15) cur++;
        if (cur + 1 > last) return;
        Step nx = steps.get(cur + 1);
        double d = Math.max(0, (nx.along - along) * k);
        navDist.setText(fmtDist(d));
        navText.setText(instr(nx));
        navArrow.setType(iconFor(nx));
        int id = cur + 1;
        if (off <= 60) {
            if (d <= 60 && !ann2[id]) { ann2[id] = true; ann1[id] = true; say(instr(nx)); }
            else if (d <= 300 && d > 60 && !ann1[id]) {
                ann1[id] = true;
                say("בעוד " + (Math.round(d / 10.0) * 10) + " מטר, " + instr(nx));
            }
        }
    }

    private void arrived() {
        say("הגעת ליעד");
        toast("הגעת ליעד");
        clearRoute();
        showStatus("הגעת ליעד");
    }

    private void updateEta(double distM, double durS) {
        String eta = new SimpleDateFormat("HH:mm", Locale.US).format(new Date(System.currentTimeMillis() + (long) (durS * 1000)));
        etaTime.setText(eta);
        String title = destName.indexOf(',') > 0 ? destName.substring(0, destName.indexOf(',')) : destName;
        etaSub.setText(fmtDur(durS) + "  ·  " + fmtDist(distM) + (title.length() > 0 ? "\n" + title : ""));
    }

    // ----- הוראות בעברית -----
    private static String dirHe(String mod) {
        if (mod.contains("left")) return "שמאלה";
        if (mod.contains("right")) return "ימינה";
        return "";
    }

    private static String instr(Step s) {
        String t = s.type, d = dirHe(s.mod), base;
        if ("arrive".equals(t)) return "הגעת ליעד";
        if ("depart".equals(t)) base = "התחל בנסיעה";
        else if (t.startsWith("roundabout") || "rotary".equals(t))
            base = s.exit > 0 ? "בכיכר, צא ביציאה " + s.exit : "היכנס לכיכר";
        else if ("uturn".equals(s.mod)) base = "פנה פניית פרסה";
        else if (d.length() == 0) base = "המשך ישר";
        else if ("fork".equals(t)) base = "בפיצול, החזק " + d;
        else if ("merge".equals(t)) base = "השתלב " + d;
        else if (s.mod.startsWith("slight")) base = "פנה קלות " + d;
        else if (s.mod.startsWith("sharp")) base = "פנה בחדות " + d;
        else base = "פנה " + d;
        if (s.name.length() > 0) base += " אל " + s.name;
        return base;
    }

    private static int iconFor(Step s) {
        if ("arrive".equals(s.type)) return Ui.Icon.ARRIVE;
        if (s.type.startsWith("roundabout") || "rotary".equals(s.type)) return Ui.Icon.ROUNDABOUT;
        if ("uturn".equals(s.mod)) return Ui.Icon.UTURN;
        if (s.mod.contains("left")) return Ui.Icon.TURN_LEFT;
        if (s.mod.contains("right")) return Ui.Icon.TURN_RIGHT;
        return Ui.Icon.STRAIGHT;
    }

    private String fmtDist(double m) {
        if (Prefs.i(this, Prefs.UNITS, 0) == 1) return String.format(Locale.US, "%.1f מייל", m / 1609.344);
        if (m < 1000) return Math.round(m) + " מ׳";
        return String.format(Locale.US, "%.1f ק״מ", m / 1000.0);
    }

    private String fmtDur(double s) {
        long min = Math.round(s / 60.0);
        if (min < 60) return min + " דק׳";
        return (min / 60) + " שע׳ " + (min % 60) + " דק׳";
    }

    private void clearRoute() {
        Layers layers = mapView.getLayerManager().getLayers();
        if (routeLine != null) layers.remove(routeLine);
        if (routeCase != null) layers.remove(routeCase);
        routeLine = null; routeCase = null;
        steps = null; rx = null;
        dest.setLatLong(null);
        dest.requestRedraw();
        if (tts != null) tts.stop();
        showStatus("");
        setState(IDLE);
    }

    private static List<LatLong> decode(String s) {
        List<LatLong> out = new ArrayList<LatLong>();
        int i = 0, lat = 0, lng = 0;
        while (i < s.length()) {
            int b, shift = 0, res = 0;
            do { b = s.charAt(i++) - 63; res |= (b & 0x1f) << shift; shift += 5; } while (b >= 0x20);
            lat += (res & 1) != 0 ? ~(res >> 1) : (res >> 1);
            shift = 0; res = 0;
            do { b = s.charAt(i++) - 63; res |= (b & 0x1f) << shift; shift += 5; } while (b >= 0x20);
            lng += (res & 1) != 0 ? ~(res >> 1) : (res >> 1);
            out.add(new LatLong(lat / 1e5, lng / 1e5));
        }
        return out;
    }

    // ===================== מקשים =====================
    private void releaseFocus() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(search.getWindowToken(), 0);
        search.clearFocus();
        root.requestFocus();
    }

    @Override
    public void onBackPressed() {
        if (search.hasFocus()) releaseFocus();
        else if (state != IDLE) clearRoute();
        else super.onBackPressed();
    }

    @Override
    public boolean onKeyDown(int k, KeyEvent e) {
        if (search.hasFocus()) return super.onKeyDown(k, e);
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_LEFT:  case KeyEvent.KEYCODE_4: pan(-panPx, 0); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_6: pan(panPx, 0); return true;
            case KeyEvent.KEYCODE_DPAD_UP:    case KeyEvent.KEYCODE_2: pan(0, -panPx); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:  case KeyEvent.KEYCODE_8: pan(0, panPx); return true;
            case KeyEvent.KEYCODE_1: case KeyEvent.KEYCODE_STAR:  case KeyEvent.KEYCODE_VOLUME_UP:
                mapView.getModel().mapViewPosition.zoomIn(); return true;
            case KeyEvent.KEYCODE_3: case KeyEvent.KEYCODE_POUND: case KeyEvent.KEYCODE_VOLUME_DOWN:
                mapView.getModel().mapViewPosition.zoomOut(); return true;
            case KeyEvent.KEYCODE_5: case KeyEvent.KEYCODE_DPAD_CENTER:
                if (state == PREVIEW) startNav(); else centerOnMe();
                return true;
            case KeyEvent.KEYCODE_7:
                if (state != IDLE) return true;
                search.requestFocus();
                ((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE)).showSoftInput(search, 0);
                return true;
            case KeyEvent.KEYCODE_9: clearRoute(); return true;
            case KeyEvent.KEYCODE_0: openPicker(); return true;
            case KeyEvent.KEYCODE_MENU: showMenu(); return true;
        }
        return super.onKeyDown(k, e);
    }

    private void pan(int dx, int dy) {
        setFollow(false);
        lastInteract = System.currentTimeMillis();
        mapView.getModel().mapViewPosition.moveCenter(dx, dy);
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(tick);
        try { if (tts != null) { tts.stop(); tts.shutdown(); } } catch (Throwable ignored) {}
        try { if (tone != null) tone.release(); } catch (Throwable ignored) {}
        try { tileCache.destroy(); } catch (Throwable ignored) {}
        try { mapView.getModel().mapViewPosition.destroy(); } catch (Throwable ignored) {}
        try { mapView.destroyAll(); } catch (Throwable ignored) {}
        AndroidGraphicFactory.clearResourceMemoryCache();
        super.onDestroy();
    }
}