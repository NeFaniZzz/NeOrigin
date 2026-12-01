package com.nefanizzz.neorigin.xposed;

import android.app.AndroidAppHelper;
import android.content.Context;
import android.content.Intent;
import android.os.PowerManager;

import de.robv.android.xposed.XposedBridge;

public class SoftRebootExecutor {

    private static final String TAG = "NeOrigin-SoftReboot";
    public static final String ACTION_SOFT_REBOOT = "com.nefanizzz.neorigin.ACTION_SOFT_REBOOT";

    public static void executeSoftReboot() {
        executeSoftReboot(null);
    }

    /** Userspace soft reboot via system_server broadcast, PowerManager, or root fallback. */
    public static void executeSoftReboot(final Context ctx) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                Context context = ctx;
                if (context == null) {
                    try {
                        context = AndroidAppHelper.currentApplication();
                    } catch (Throwable ignored) {}
                }

                // Primary: broadcast to system_server hook (works without root)
                if (context != null) {
                    try {
                        Intent intent = new Intent(ACTION_SOFT_REBOOT);
                        intent.addFlags(Intent.FLAG_RECEIVER_FOREGROUND);
                        context.sendBroadcast(intent);
                        XposedBridge.log(TAG + ": Broadcasted ACTION_SOFT_REBOOT to framework");
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + ": Broadcast failed: " + t);
                    }
                }

                // Wait for system_server to handle the broadcast
                try {
                    Thread.sleep(350);
                } catch (InterruptedException ignored) {}

                // PowerManager fallback
                if (context != null) {
                    try {
                        PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
                        if (pm != null) {
                            pm.reboot("userspace");
                        }
                    } catch (Throwable ignored) {}
                }

                // Root fallback
                try {
                    String[] cmds = new String[]{
                            "/data/adb/ksu/bin/ksud soft-reboot",
                            "/data/adb/ap/bin/apd soft-reboot",
                            "su -c 'killall -9 system_server || pkill -9 system_server || setprop ctl.restart zygote'",
                            "su 0 -c 'setprop ctl.restart zygote'",
                            "setprop ctl.restart zygote"
                    };
                    for (String cmd : cmds) {
                        try {
                            Process p = Runtime.getRuntime().exec(new String[]{"sh", "-c", cmd});
                            p.waitFor();
                        } catch (Throwable ignored) {}
                    }
                } catch (Throwable ignored) {}
            }
        }).start();
    }
}
