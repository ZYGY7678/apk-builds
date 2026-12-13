package com.bustimes.app;

import android.content.Context;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;

/** Keeps the last known position of the phone. */
public final class Gps implements LocationListener {
    public interface Callback {
        void gpsFix(int lat, int lon, int accuracy);
    }

    private final Context ctx;
    private final Callback cb;
    private LocationManager lm;
    private boolean on;

    public Gps(Context c, Callback cb) {
        this.ctx = c;
        this.cb = cb;
    }

    public boolean isOn() {
        return on;
    }

    /** @return false if the phone has no location provider or permission is missing */
    public boolean start() {
        if (on) return true;
        try {
            lm = (LocationManager) ctx.getSystemService(Context.LOCATION_SERVICE);
            if (lm == null) return false;
            boolean any = false;
            if (lm.getAllProviders().contains(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 3000L, 0f, this);
                any = true;
                Location l = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
                if (l != null) onLocationChanged(l);
            }
            if (lm.getAllProviders().contains(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 5000L, 0f, this);
                any = true;
                Location l = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
                if (l != null) onLocationChanged(l);
            }
            on = any;
            return any;
        } catch (SecurityException e) {
            on = false;
            return false;
        } catch (RuntimeException e) {
            on = false;
            return false;
        }
    }

    public void stop() {
        if (lm != null) {
            try {
                lm.removeUpdates(this);
            } catch (RuntimeException e) {
                // ignore
            }
        }
        on = false;
    }

    @Override
    public void onLocationChanged(Location l) {
        if (l == null) return;
        cb.gpsFix((int) (l.getLatitude() * 1000000.0), (int) (l.getLongitude() * 1000000.0), (int) l.getAccuracy());
    }

    @Override
    public void onStatusChanged(String provider, int status, Bundle extras) {
    }

    @Override
    public void onProviderEnabled(String provider) {
    }

    @Override
    public void onProviderDisabled(String provider) {
    }
}