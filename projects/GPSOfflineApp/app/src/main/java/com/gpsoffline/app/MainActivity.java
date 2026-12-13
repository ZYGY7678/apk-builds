package com.gpsoffline.app;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.GpsSatellite;
import android.location.GpsStatus;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.appcompat.app.AppCompatActivity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.ITileSource;
import org.osmdroid.tileprovider.tilesource.XYTileSource;
import org.osmdroid.tileprovider.modules.OfflineTileProvider;
import org.osmdroid.tileprovider.util.SimpleRegisterReceiver;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider;
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.ScaleBarOverlay;
import org.osmdroid.views.overlay.compass.CompassOverlay;

import java.io.File;

public class MainActivity extends AppCompatActivity implements LocationListener {

    private static final int REQUEST_PERMISSIONS = 1;
    private static final double ISRAEL_LAT = 31.5;
    private static final double ISRAEL_LON = 35.0;
    private static final double PAN_STEP = 0.005; // כמה לזוז בכל לחיצת מקש
    private static final double ZOOM_STEP = 1.0;

    private MapView mapView;
    private MyLocationNewOverlay locationOverlay;
    private LocationManager locationManager;
    private TextView tvCoordinates;
    private TextView tvStatus;
    private TextView tvSatellites;
    private Marker currentLocationMarker;
    private boolean isFollowingLocation = true;

    private boolean hasOfflineMaps = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Configure osmdroid user agent (required)
        Configuration.getInstance().setUserAgentValue(getPackageName());

        // Set cache path for offline tiles
        File osmCacheDir = new File(getExternalFilesDir(null), "osmdroid");
        Configuration.getInstance().setOsmdroidBasePath(osmCacheDir);
        Configuration.getInstance().setOsmdroidTileCache(new File(osmCacheDir, "tiles"));

        // Copy bundled offline maps (assets/maps/*.mbtiles) to the tile cache on first run
        hasOfflineMaps = OfflineTileHelper.ensureBundledMapsCopied(this);

        setContentView(R.layout.activity_main);

        // Initialize views
        mapView = (MapView) findViewById(R.id.mapView);
        tvCoordinates = (TextView) findViewById(R.id.tvCoordinates);
        tvStatus = (TextView) findViewById(R.id.tvStatus);
        tvSatellites = (TextView) findViewById(R.id.tvSatellites);

        // Setup map
        setupMap();

        // Request permissions
        checkPermissions();
    }

    private void setupMap() {
        // Use offline tile source - OSMDroid will look for tiles in cache first
        mapView.setTileSource(new XYTileSource(
            "Mapnik",
            0, 19,
            256,
            ".png",
            new String[]{"https://offline.invalid/"} // לעולם לא תיגש לאינטרנט בפועל - osmdroid תמיד בודק cache קודם
        ));

        // לוודא שאין גישה לרשת - cache/assets בלבד
        Configuration.getInstance().setExpirationOverrideDuration(Long.MAX_VALUE);

        mapView.setBuiltInZoomControls(false);
        mapView.setMultiTouchControls(true);

        // Set initial position to Israel center
        GeoPoint israelCenter = new GeoPoint(ISRAEL_LAT, ISRAEL_LON);
        mapView.getController().setZoom(8.0);
        mapView.getController().setCenter(israelCenter);

        // Add scale bar
        ScaleBarOverlay scaleBarOverlay = new ScaleBarOverlay(mapView);
        scaleBarOverlay.setCentred(true);
        scaleBarOverlay.setScaleBarOffset(200, 10);
        mapView.getOverlays().add(scaleBarOverlay);

        // Add compass
        CompassOverlay compassOverlay = new CompassOverlay(this, mapView);
        compassOverlay.enableCompass();
        mapView.getOverlays().add(compassOverlay);

        // Add location overlay
        locationOverlay = new MyLocationNewOverlay(new GpsMyLocationProvider(this), mapView);
        locationOverlay.enableMyLocation();
        mapView.getOverlays().add(locationOverlay);

        // Add current location marker
        currentLocationMarker = new Marker(mapView);
        currentLocationMarker.setTitle("המיקום שלי");
        currentLocationMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        mapView.getOverlays().add(currentLocationMarker);
        currentLocationMarker.setVisible(false);
    }

    private void panMap(double lonDelta, double latDelta) {
        isFollowingLocation = false;
        GeoPoint center = (GeoPoint) mapView.getMapCenter();
        double newLat = center.getLatitude() + latDelta;
        double newLon = center.getLongitude() + lonDelta;
        mapView.getController().animateTo(new GeoPoint(newLat, newLon));
    }

    private void goToMyLocation() {
        isFollowingLocation = true;
        Location lastLoc = locationOverlay.getLastFix();
        if (lastLoc != null) {
            GeoPoint point = new GeoPoint(lastLoc.getLatitude(), lastLoc.getLongitude());
            mapView.getController().animateTo(point);
        } else {
            Toast.makeText(this, "ממתין לאות GPS...", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_VOLUME_UP:
            case KeyEvent.KEYCODE_2:
            case KeyEvent.KEYCODE_NUMPAD_2:
                // Volume Up / מקש 2 = זום נכנס (הגדלה)
                mapView.getController().zoomIn();
                return true;

            case KeyEvent.KEYCODE_VOLUME_DOWN:
            case KeyEvent.KEYCODE_8:
            case KeyEvent.KEYCODE_NUMPAD_8:
                // Volume Down / מקש 8 = זום יוצא (הקטנה)
                mapView.getController().zoomOut();
                return true;

            case KeyEvent.KEYCODE_5:
            case KeyEvent.KEYCODE_NUMPAD_5:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
                // מקש 5 / לחיצה מרכזית = חזרה למיקום שלי
                goToMyLocation();
                return true;

            case KeyEvent.KEYCODE_DPAD_UP:
                panMap(0, PAN_STEP);
                return true;

            case KeyEvent.KEYCODE_DPAD_DOWN:
                panMap(0, -PAN_STEP);
                return true;

            case KeyEvent.KEYCODE_4:
            case KeyEvent.KEYCODE_NUMPAD_4:
            case KeyEvent.KEYCODE_DPAD_LEFT:
                panMap(-PAN_STEP, 0);
                return true;

            case KeyEvent.KEYCODE_6:
            case KeyEvent.KEYCODE_NUMPAD_6:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                panMap(PAN_STEP, 0);
                return true;

            case KeyEvent.KEYCODE_BACK:
                // Back = יציאה (ברירת מחדל אנדרואיד)
                return super.onKeyDown(keyCode, event);
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyLongPress(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_5:
            case KeyEvent.KEYCODE_NUMPAD_5:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
                // לחיצה ארוכה על 5 / מרכז = מידע על האפליקציה
                showInfo();
                return true;
        }
        return super.onKeyLongPress(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_VOLUME_UP:
            case KeyEvent.KEYCODE_VOLUME_DOWN:
            case KeyEvent.KEYCODE_2:
            case KeyEvent.KEYCODE_NUMPAD_2:
            case KeyEvent.KEYCODE_8:
            case KeyEvent.KEYCODE_NUMPAD_8:
            case KeyEvent.KEYCODE_5:
            case KeyEvent.KEYCODE_NUMPAD_5:
            case KeyEvent.KEYCODE_4:
            case KeyEvent.KEYCODE_NUMPAD_4:
            case KeyEvent.KEYCODE_6:
            case KeyEvent.KEYCODE_NUMPAD_6:
                return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    // ============================================================
    // GPS Location Updates
    // ============================================================
    @Override
    public void onLocationChanged(Location location) {
        double lat = location.getLatitude();
        double lon = location.getLongitude();
        float accuracy = location.getAccuracy();

        String coords = String.format("רוחב: %.5f\nאורך: %.5f\nדיוק: %.0f מטר", lat, lon, accuracy);
        tvCoordinates.setText(coords);
        tvStatus.setText("🟢 GPS פעיל");

        GeoPoint point = new GeoPoint(lat, lon);

        // Update marker
        currentLocationMarker.setPosition(point);
        currentLocationMarker.setVisible(true);
        mapView.invalidate();

        // Follow location if enabled
        if (isFollowingLocation) {
            mapView.getController().animateTo(point);
        }
    }

    @Override
    public void onStatusChanged(String provider, int status, Bundle extras) {}

    @Override
    public void onProviderEnabled(String provider) {
        tvStatus.setText("🟡 GPS מופעל - ממתין לאות...");
    }

    @Override
    public void onProviderDisabled(String provider) {
        tvStatus.setText("🔴 GPS כבוי");
        Toast.makeText(this, "אנא הפעל GPS בהגדרות", Toast.LENGTH_LONG).show();
    }

    // ============================================================
    // Permissions
    // ============================================================
    private void checkPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            String[] permissions = {
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
                Manifest.permission.READ_EXTERNAL_STORAGE
            };

            boolean needRequest = false;
            for (String perm : permissions) {
                if (ContextCompat.checkSelfPermission(this, perm) != PackageManager.PERMISSION_GRANTED) {
                    needRequest = true;
                    break;
                }
            }

            if (needRequest) {
                ActivityCompat.requestPermissions(this, permissions, REQUEST_PERMISSIONS);
            } else {
                startGPS();
            }
        } else {
            startGPS();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == REQUEST_PERMISSIONS) {
            boolean allGranted = true;
            for (int result : grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    allGranted = false;
                    break;
                }
            }
            if (allGranted) {
                startGPS();
            } else {
                Toast.makeText(this, "נדרשת הרשאת GPS לפעולת האפליקציה", Toast.LENGTH_LONG).show();
                tvStatus.setText("⚠️ הרשאת GPS נדחתה");
            }
        }
    }

    private void startGPS() {
        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);

        if (!locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            Toast.makeText(this, "אנא הפעל GPS בהגדרות הטלפון", Toast.LENGTH_LONG).show();
            tvStatus.setText("🔴 GPS כבוי - פתח הגדרות");
            return;
        }

        try {
            // Request GPS updates every 3 seconds or 5 meters
            locationManager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                3000,   // מינימום זמן בין עדכונים (מילישניות)
                5,      // מינימום מרחק בין עדכונים (מטרים)
                this
            );

            // GPS satellite status listener
            locationManager.addGpsStatusListener(new GpsStatus.Listener() {
                @Override
                public void onGpsStatusChanged(int event) {
                    if (event == GpsStatus.GPS_EVENT_SATELLITE_STATUS) {
                        try {
                            GpsStatus status = locationManager.getGpsStatus(null);
                            int totalSats = 0;
                            int usedSats = 0;
                            if (status != null) {
                                for (GpsSatellite sat : status.getSatellites()) {
                                    totalSats++;
                                    if (sat.usedInFix()) usedSats++;
                                }
                            }
                            final String satText = "לוויינים: " + usedSats + "/" + totalSats;
                            tvSatellites.setText(satText);
                        } catch (SecurityException e) {
                            // Permission not granted
                        }
                    }
                }
            });

            tvStatus.setText("🟡 ממתין לאות GPS...");

            // Try to get last known location
            Location lastKnown = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            if (lastKnown != null) {
                onLocationChanged(lastKnown);
            }

        } catch (SecurityException e) {
            tvStatus.setText("⚠️ שגיאת הרשאה");
        }
    }

    private void showInfo() {
        String mapsStatus = hasOfflineMaps
            ? "✅ מפות אופליין טעונות ומוכנות לשימוש"
            : "⚠️ לא נמצאו קבצי מפה (.mbtiles) - הוסף לתיקיית assets/maps בפרויקט ובנה מחדש";

        String info = "📱 GPS אופליין ישראל\n\n" +
            "🗺️ מקשי ניווט:\n" +
            "• Volume Up/Down = זום נכנס/יוצא\n" +
            "• D-Pad = הזזת מפה\n" +
            "• כפתור מרכזי = חזרה למיקומי\n\n" +
            "📡 GPS בלבד - ללא אינטרנט\n\n" +
            "🗺️ מפות:\n" + mapsStatus + "\n\n" +
            "נתיב מפות:\n" + getExternalFilesDir(null) + "/osmdroid/";
        Toast.makeText(this, info, Toast.LENGTH_LONG).show();
    }

    // ============================================================
    // Lifecycle
    // ============================================================
    @Override
    protected void onResume() {
        super.onResume();
        mapView.onResume();
        if (locationManager != null) {
            checkPermissions();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        mapView.onPause();
        if (locationManager != null) {
            locationManager.removeUpdates(this);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mapView.onDetach();
        if (locationManager != null) {
            locationManager.removeUpdates(this);
        }
    }
}
