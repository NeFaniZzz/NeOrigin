package com.nefanizzz.neorigin.xposed;

import android.app.AndroidAppHelper;
import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import com.nefanizzz.neorigin.ConfigConstants;

import java.util.concurrent.atomic.AtomicBoolean;

public class ConfigReader {

    private static volatile Bundle sCachedConfig = null;
    private static volatile long sLastCheckTime = 0;
    private static final long CACHE_TTL_MS = 3000;
    private static final AtomicBoolean sIsRefreshing = new AtomicBoolean(false);
    private static final AtomicBoolean sReceiverRegistered = new AtomicBoolean(false);

    private static void ensureReceiver(Context context) {
        if (context == null || !sReceiverRegistered.compareAndSet(false, true)) return;
        try {
            Context appCtx = context.getApplicationContext() != null ? context.getApplicationContext() : context;
            IntentFilter filter = new IntentFilter();
            filter.addAction(ConfigConstants.ACTION_SETTINGS_CHANGED);
            filter.addAction(Intent.ACTION_USER_PRESENT);
            BroadcastReceiver receiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent intent) {
                    sCachedConfig = null;
                    sLastCheckTime = 0;
                    reload(appCtx);
                }
            };
            try {
                appCtx.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
            } catch (Throwable t) {
                appCtx.registerReceiver(receiver, filter);
            }

            try {
                ContentObserver observer = new ContentObserver(new Handler(Looper.getMainLooper())) {
                    @Override
                    public void onChange(boolean selfChange) {
                        sCachedConfig = null;
                        sLastCheckTime = 0;
                        reload(appCtx);
                    }
                };
                appCtx.getContentResolver().registerContentObserver(ConfigConstants.CONTENT_URI, true, observer);
            } catch (Throwable ignored) {}
        } catch (Throwable ignored) {}
    }

    public static Bundle getConfig() {
        return getConfig(null);
    }

    public static Bundle getConfig(Context context) {
        ensureReceiver(context);
        long now = SystemClock.elapsedRealtime();
        if (sCachedConfig != null) {
            if ((now - sLastCheckTime) >= CACHE_TTL_MS && sIsRefreshing.compareAndSet(false, true)) {
                final Context asyncCtx = context;
                new Thread(() -> {
                    try {
                        reload(asyncCtx);
                    } finally {
                        sIsRefreshing.set(false);
                    }
                }, "NeOrigin-ConfigRefresh").start();
            }
            return sCachedConfig;
        }

        return reload(context);
    }

    public static Bundle reload(Context context) {
        ensureReceiver(context);
        Context ctx = context;
        if (ctx == null) {
            try {
                Application app = AndroidAppHelper.currentApplication();
                if (app != null) ctx = app.getApplicationContext();
            } catch (Throwable ignored) {}
        }
        if (ctx == null) return sCachedConfig;

        try {
            Bundle extras = new Bundle();
            extras.putString("core_version", MainHook.CORE_VERSION);
            extras.putLong("core_ping_time", System.currentTimeMillis());
            Bundle bundle = ctx.getContentResolver().call(ConfigConstants.CONTENT_URI, "get", "core_ping", extras);
            if (bundle != null) {
                sCachedConfig = bundle;
                sLastCheckTime = SystemClock.elapsedRealtime();
            }
        } catch (Throwable ignored) {}

        return sCachedConfig;
    }
}
