package com.example.applocker;

import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.os.Build;

/**
 * Wraps Device Owner / Device Admin capabilities.
 *
 * IMPORTANT: Being "Device Owner" (as opposed to plain Device Admin) is what real MDM
 * (Mobile Device Management) apps use. Device Owner gives access to:
 *  - True kiosk / lock-task mode (user cannot leave the app, no home/recents button)
 *  - Hiding other apps, disabling status bar
 *  - Preventing factory reset
 *  - Preventing the admin app from being uninstalled far more strongly than plain Device Admin
 *
 * Device Owner CANNOT be granted through a normal permission dialog. It can only be set:
 *  1. Via ADB on a device with NO Google account added yet:
 *     adb shell dpm set-device-owner com.example.applocker/.AdminReceiver
 *  2. Via NFC/QR "provisioning" during initial device setup (standard MDM enrollment flow)
 *  3. On a freshly factory-reset device before any account is added
 */
public class MdmHelper {

    private final DevicePolicyManager dpm;
    private final ComponentName adminComponent;
    private final Context context;

    public MdmHelper(Context context) {
        this.context = context.getApplicationContext();
        this.dpm = (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
        this.adminComponent = new ComponentName(context, AdminReceiver.class);
    }

    public boolean isDeviceAdminActive() {
        return dpm.isAdminActive(adminComponent);
    }

    public boolean isDeviceOwner() {
        return dpm.isDeviceOwnerApp(context.getPackageName());
    }

    /** Registers the app's package as the only one allowed to run in lock-task (kiosk) mode. */
    public void enableKioskForSelf() {
        if (isDeviceOwner()) {
            dpm.setLockTaskPackages(adminComponent, new String[]{context.getPackageName()});
        }
    }

    public void enableKioskForPackages(String[] packages) {
        if (isDeviceOwner()) {
            dpm.setLockTaskPackages(adminComponent, packages);
        }
    }

    /** Hides the status bar / notification pulldown while in lock task mode (API 23+). */
    public void setStatusBarDisabled(boolean disabled) {
        if (isDeviceOwner() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            dpm.setStatusBarDisabled(adminComponent, disabled);
        }
    }

    /** Prevents factory reset from within Settings. */
    public void setFactoryResetDisabled(boolean disabled) {
        if (isDeviceOwner()) {
            if (disabled) {
                dpm.addUserRestriction(adminComponent, "no_factory_reset");
            } else {
                dpm.clearUserRestriction(adminComponent, "no_factory_reset");
            }
        }
    }

    public String getAdbEnrollCommand() {
        return "adb shell dpm set-device-owner "
                + context.getPackageName() + "/" + AdminReceiver.class.getName();
    }
}
