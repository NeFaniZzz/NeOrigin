package com.nefanizzz.neorigin.xposed.hooks;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.widget.TextView;

import com.nefanizzz.neorigin.ConfigConstants;
import com.nefanizzz.neorigin.xposed.ConfigReader;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.WeakHashMap;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Adds seconds to the status bar clock and ticks every second while attached. */
public final class StatusBarClockHook {

    private static final String TAG = "NeOrigin-Clock";

    private static final WeakHashMap<Object, Runnable> sTickers = new WeakHashMap<>();
    private static final Handler sHandler = new Handler(Looper.getMainLooper());

    private StatusBarClockHook() {}

    public static void hook(XC_LoadPackage.LoadPackageParam lpparam) {
        Class<?> clockCls = XposedHelpers.findClassIfExists(
                "com.android.systemui.statusbar.policy.Clock", lpparam.classLoader);
        if (clockCls == null) {
            XposedBridge.log(TAG + ": Clock class not found in " + lpparam.packageName);
            return;
        }

        // 1. Rewrite the produced time string to include seconds.
        try {
            XposedHelpers.findAndHookMethod(clockCls, "getSmallTime", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (!isEnabled(ctxOf(param.thisObject))) return;
                    Context ctx = ctxOf(param.thisObject);
                    boolean is24 = ctx == null || DateFormat.is24HourFormat(ctx);
                    String pattern = is24 ? "HH:mm:ss" : "h:mm:ss";
                    try {
                        String s = new SimpleDateFormat(pattern, Locale.getDefault()).format(new Date());
                        param.setResult(s);
                    } catch (Throwable ignored) {}
                }
            });
            XposedBridge.log(TAG + ": Hooked Clock.getSmallTime");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": getSmallTime hook failed: " + t);
        }

        // 2. Tick every second while attached.
        try {
            XposedHelpers.findAndHookMethod(clockCls, "onAttachedToWindow", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    startTicker(param.thisObject);
                }
            });
        } catch (Throwable ignored) {}

        try {
            XposedHelpers.findAndHookMethod(clockCls, "onDetachedFromWindow", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    stopTicker(param.thisObject);
                }
            });
        } catch (Throwable ignored) {}
    }

    private static void startTicker(final Object clock) {
        if (clock == null || sTickers.containsKey(clock)) return;
        Runnable r = new Runnable() {
            @Override
            public void run() {
                if (!sTickers.containsKey(clock)) return;
                if (isEnabled(ctxOf(clock))) {
                    try { XposedHelpers.callMethod(clock, "updateClock"); } catch (Throwable ignored) {}
                }
                sHandler.postDelayed(this, 1000);
            }
        };
        sTickers.put(clock, r);
        sHandler.postDelayed(r, 1000);
    }

    private static void stopTicker(Object clock) {
        if (clock == null) return;
        Runnable r = sTickers.remove(clock);
        if (r != null) sHandler.removeCallbacks(r);
    }

    private static Context ctxOf(Object clock) {
        if (clock instanceof TextView) {
            try { return ((TextView) clock).getContext(); } catch (Throwable ignored) {}
        }
        return null;
    }

    private static boolean isEnabled(Context ctx) {
        try {
            Bundle c = ConfigReader.getConfig(ctx);
            return c != null && c.getBoolean(ConfigConstants.KEY_CLOCK_SECONDS_ENABLED, false);
        } catch (Throwable t) {
            return false;
        }
    }
}
