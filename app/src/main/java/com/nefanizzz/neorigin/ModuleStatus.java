package com.nefanizzz.neorigin;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

public class ModuleStatus {

    private static volatile Context sContext = null;

    public static void init(Context context) {
        if (context != null) {
            sContext = context.getApplicationContext();
        }
    }

    /** Hooked in LSPosed to return true when the module is active. */
    public static boolean isCoreHooked() {
        return false;
    }

    /** Hooked in LSPosed to return the module version. */
    public static String getHookedVersion() {
        return null;
    }

    public static boolean isCoreInstalled(Context context) {
        return true;
    }

    public static String getInstalledVersion(Context context) {
        Context ctx = context != null ? context : sContext;
        if (ctx == null) return null;

        try {
            PackageManager pm = ctx.getPackageManager();
            PackageInfo pi = pm.getPackageInfo(ctx.getPackageName(), 0);
            if (pi != null && pi.versionName != null) return pi.versionName;
        } catch (Throwable ignored) {}

        return null;
    }

    public static boolean isCoreSystemActive(Context context) {
        Context ctx = context != null ? context : sContext;
        if (ctx == null) return false;
        try {
            SharedPreferences prefs = ctx.getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE);
            long lastSeen = prefs.getLong("core_last_seen", 0);
            return (System.currentTimeMillis() - lastSeen) < 300_000; // active within last 5 minutes
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isCoreActive() {
        return isCoreActive(sContext);
    }

    public static boolean isCoreActive(Context context) {
        if (isCoreHooked()) return true;
        if (isCoreSystemActive(context)) return true;
        return false;
    }

    public static String getCoreVersion() {
        return getCoreVersion(sContext);
    }

    public static String getCoreVersion(Context context) {
        String hookedVer = getHookedVersion();
        if (hookedVer != null && !hookedVer.isEmpty()) {
            return hookedVer;
        }
        Context ctx = context != null ? context : sContext;
        if (ctx != null) {
            SharedPreferences prefs = ctx.getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE);
            String sysVer = prefs.getString("core_version", null);
            if (sysVer != null && isCoreSystemActive(ctx)) {
                return sysVer;
            }
            String installedVer = getInstalledVersion(ctx);
            if (installedVer != null && !installedVer.isEmpty()) {
                return installedVer;
            }
        }
        return "0.6.3 beta";
    }
}
