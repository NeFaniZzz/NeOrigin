package com.nefanizzz.neorigin.xposed.hooks;

import android.app.AndroidAppHelper;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Process;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Terminates system_server on ACTION_SOFT_REBOOT so Zygote restarts the Android runtime without root. */
public class SoftRebootFrameworkHook {

    private static final String TAG = "NeOrigin-SoftReboot";
    public static final String ACTION_SOFT_REBOOT = "com.nefanizzz.neorigin.ACTION_SOFT_REBOOT";
    private static volatile boolean sRegistered = false;

    public static void hook(XC_LoadPackage.LoadPackageParam lpparam) {
        // 1. Immediate attempt if system Context is already initialized
        tryRegister(getFrameworkContext());

        // 2. Hook ActivityManagerService.systemReady
        try {
            Class<?> ams = XposedHelpers.findClassIfExists("com.android.server.am.ActivityManagerService", lpparam.classLoader);
            if (ams != null) {
                XposedBridge.hookAllMethods(ams, "systemReady", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            Context ctx = (Context) XposedHelpers.getObjectField(param.thisObject, "mContext");
                            tryRegister(ctx);
                        } catch (Throwable ignored) {}
                    }
                });
            }
        } catch (Throwable ignored) {}

        // 3. Hook PhoneWindowManager.init
        try {
            Class<?> pwm = XposedHelpers.findClassIfExists("com.android.server.policy.PhoneWindowManager", lpparam.classLoader);
            if (pwm != null) {
                XposedBridge.hookAllMethods(pwm, "init", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            if (param.args.length > 0 && param.args[0] instanceof Context) {
                                tryRegister((Context) param.args[0]);
                            }
                        } catch (Throwable ignored) {}
                    }
                });
            }
        } catch (Throwable ignored) {}
    }

    private static synchronized void tryRegister(Context context) {
        if (sRegistered || context == null) return;
        try {
            IntentFilter filter = new IntentFilter(ACTION_SOFT_REBOOT);
            BroadcastReceiver receiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent intent) {
                    XposedBridge.log(TAG + ": Received ACTION_SOFT_REBOOT in system_server! Executing userspace soft reboot...");
                    new Thread(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                Thread.sleep(100);
                            } catch (Throwable ignored) {}
                            Process.killProcess(Process.myPid());
                            System.exit(0);
                        }
                    }).start();
                }
            };

            if (Build.VERSION.SDK_INT >= 33) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
            } else {
                context.registerReceiver(receiver, filter);
            }
            sRegistered = true;
            XposedBridge.log(TAG + ": Successfully registered ACTION_SOFT_REBOOT receiver in system_server");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed registering ACTION_SOFT_REBOOT receiver: " + t);
        }
    }

    private static Context getFrameworkContext() {
        try {
            Class<?> at = XposedHelpers.findClass("android.app.ActivityThread", null);
            Object cur = XposedHelpers.callStaticMethod(at, "currentActivityThread");
            Context c = (Context) XposedHelpers.callMethod(cur, "getSystemContext");
            if (c != null) return c;
        } catch (Throwable ignored) {}
        try {
            return AndroidAppHelper.currentApplication();
        } catch (Throwable ignored) {}
        return null;
    }
}
