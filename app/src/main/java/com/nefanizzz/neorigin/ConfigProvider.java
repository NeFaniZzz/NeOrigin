package com.nefanizzz.neorigin;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

public class ConfigProvider extends ContentProvider {

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        Context context = getContext();
        if (context == null) return null;

        Context deCtx = context.isDeviceProtectedStorage() ? context : context.createDeviceProtectedStorageContext();
        SharedPreferences dePrefs = (deCtx != null)
                ? deCtx.getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE)
                : null;

        android.os.UserManager um = (android.os.UserManager) context.getSystemService(Context.USER_SERVICE);
        boolean isUnlocked = (um == null) || um.isUserUnlocked();
        SharedPreferences prefs = (isUnlocked)
                ? context.getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE)
                : (dePrefs != null ? dePrefs : context.getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE));

        if ("get".equals(method)) {
            if ("core_ping".equals(arg) || (extras != null && extras.containsKey("core_version"))) {
                String ver = extras != null ? extras.getString("core_version", "0.6.3 beta") : "0.6.3 beta";
                prefs.edit()
                        .putBoolean("core_system_active", true)
                        .putLong("core_last_seen", System.currentTimeMillis())
                        .putString("core_version", ver)
                        .commit();
            }

            Bundle bundle = new Bundle();

            // Populate all current entries from preferences
            for (java.util.Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
                String k = e.getKey();
                Object v = e.getValue();
                if (k == null || v == null) continue;
                if (v instanceof Boolean) bundle.putBoolean(k, (Boolean) v);
                else if (v instanceof Integer) bundle.putInt(k, (Integer) v);
                else if (v instanceof Long) bundle.putLong(k, (Long) v);
                else if (v instanceof Float) bundle.putFloat(k, (Float) v);
                else if (v instanceof String) bundle.putString(k, (String) v);
                else if (v instanceof Set) {
                    bundle.putStringArrayList(k, new ArrayList<>((Set<String>) v));
                }
            }

            // Ensure all defaults exist for expected configuration keys if not explicitly saved
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_ENABLED))
                bundle.putBoolean(ConfigConstants.KEY_ISLAND_ENABLED, true);
            if (!bundle.containsKey(ConfigConstants.KEY_POWER_ENABLED))
                bundle.putBoolean(ConfigConstants.KEY_POWER_ENABLED, true);
            if (!bundle.containsKey(ConfigConstants.KEY_CENTER_ENABLED))
                bundle.putBoolean(ConfigConstants.KEY_CENTER_ENABLED, true);
            if (!bundle.containsKey(ConfigConstants.KEY_ABOUT_PHONE_ENABLED))
                bundle.putBoolean(ConfigConstants.KEY_ABOUT_PHONE_ENABLED, true);
            if (!bundle.containsKey(ConfigConstants.KEY_ACTIONS_ENABLED))
                bundle.putBoolean(ConfigConstants.KEY_ACTIONS_ENABLED, true);
            if (!bundle.containsKey(ConfigConstants.KEY_GOOGLE_SEARCH_ENABLED))
                bundle.putBoolean(ConfigConstants.KEY_GOOGLE_SEARCH_ENABLED, true);
            if (!bundle.containsKey(ConfigConstants.KEY_LIQUID_GLASS_ENABLED))
                bundle.putBoolean(ConfigConstants.KEY_LIQUID_GLASS_ENABLED, false);
            if (!bundle.containsKey(ConfigConstants.KEY_SYSTEM_FONT_ENABLED))
                bundle.putBoolean(ConfigConstants.KEY_SYSTEM_FONT_ENABLED, false);
            if (!bundle.containsKey(ConfigConstants.KEY_SHADE_BLUR_ENABLED))
                bundle.putBoolean(ConfigConstants.KEY_SHADE_BLUR_ENABLED, false);
            if (!bundle.containsKey(ConfigConstants.KEY_CLOCK_SECONDS_ENABLED))
                bundle.putBoolean(ConfigConstants.KEY_CLOCK_SECONDS_ENABLED, false);

            if (!bundle.containsKey(ConfigConstants.KEY_APP_BG_ENABLED))
                bundle.putBoolean(ConfigConstants.KEY_APP_BG_ENABLED, false);
            if (!bundle.containsKey(ConfigConstants.KEY_APP_BG_TARGET_SETTINGS))
                bundle.putBoolean(ConfigConstants.KEY_APP_BG_TARGET_SETTINGS, true);
            if (!bundle.containsKey(ConfigConstants.KEY_APP_BG_TARGET_CONTACTS))
                bundle.putBoolean(ConfigConstants.KEY_APP_BG_TARGET_CONTACTS, true);
            if (!bundle.containsKey(ConfigConstants.KEY_APP_BG_TARGET_MMS))
                bundle.putBoolean(ConfigConstants.KEY_APP_BG_TARGET_MMS, true);
            if (!bundle.containsKey(ConfigConstants.KEY_APP_BG_TARGET_SYSTEM))
                bundle.putBoolean(ConfigConstants.KEY_APP_BG_TARGET_SYSTEM, false);

            if (!bundle.containsKey(ConfigConstants.KEY_POWER_SLIDER_ENABLED))
                bundle.putBoolean(ConfigConstants.KEY_POWER_SLIDER_ENABLED, true);
            if (!bundle.containsKey(ConfigConstants.KEY_POWER_SLIDER_TEXT))
                bundle.putString(ConfigConstants.KEY_POWER_SLIDER_TEXT, ConfigConstants.DEFAULT_POWER_SLIDER_TEXT);
            if (!bundle.containsKey(ConfigConstants.KEY_POWER_SLIDER_BELOW_REBOOT))
                bundle.putBoolean(ConfigConstants.KEY_POWER_SLIDER_BELOW_REBOOT, false);
            if (!bundle.containsKey(ConfigConstants.KEY_POWER_LONG_PRESS_ENABLED))
                bundle.putBoolean(ConfigConstants.KEY_POWER_LONG_PRESS_ENABLED, true);
            if (!bundle.containsKey("power_spacing_enabled"))
                bundle.putBoolean("power_spacing_enabled", true);
            if (!bundle.containsKey("power_tint_enabled"))
                bundle.putBoolean("power_tint_enabled", true);

            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_ALLOW_ALL))
                bundle.putBoolean(ConfigConstants.KEY_ISLAND_ALLOW_ALL, true);
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_ALLOW_LOCKSCREEN))
                bundle.putBoolean(ConfigConstants.KEY_ISLAND_ALLOW_LOCKSCREEN, true);
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_ENABLED_PACKAGES))
                bundle.putStringArrayList(ConfigConstants.KEY_ISLAND_ENABLED_PACKAGES, new ArrayList<>(ConfigConstants.getDefaultPlayersSet()));
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_CUSTOM_PACKAGES))
                bundle.putString(ConfigConstants.KEY_ISLAND_CUSTOM_PACKAGES, "");
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_MUSIC_BLACKLIST))
                bundle.putString(ConfigConstants.KEY_ISLAND_MUSIC_BLACKLIST, "");

            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_DOWNLOADS_ENABLED))
                bundle.putBoolean(ConfigConstants.KEY_ISLAND_DOWNLOADS_ENABLED, true);
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_DOWNLOAD_ALL))
                bundle.putBoolean(ConfigConstants.KEY_ISLAND_DOWNLOAD_ALL, true);
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_DOWNLOAD_PACKAGES))
                bundle.putStringArrayList(ConfigConstants.KEY_ISLAND_DOWNLOAD_PACKAGES, new ArrayList<>(ConfigConstants.getDefaultDownloadPackagesSet()));
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_DOWNLOAD_CUSTOM))
                bundle.putString(ConfigConstants.KEY_ISLAND_DOWNLOAD_CUSTOM, "");
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_DOWNLOAD_BLACKLIST))
                bundle.putString(ConfigConstants.KEY_ISLAND_DOWNLOAD_BLACKLIST, "");
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_DOWNLOAD_PERCENT_OUTSIDE))
                bundle.putBoolean(ConfigConstants.KEY_ISLAND_DOWNLOAD_PERCENT_OUTSIDE, false);
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_DOWNLOAD_SPEED_PILL))
                bundle.putBoolean(ConfigConstants.KEY_ISLAND_DOWNLOAD_SPEED_PILL, true);
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_DOWNLOAD_EXIT_ANIM))
                bundle.putBoolean(ConfigConstants.KEY_ISLAND_DOWNLOAD_EXIT_ANIM, true);

            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_RING_STYLE))
                bundle.putInt(ConfigConstants.KEY_ISLAND_RING_STYLE, 0);
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_RING_THICKNESS))
                bundle.putInt(ConfigConstants.KEY_ISLAND_RING_THICKNESS, 0);
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_EDGE_GLOW_STYLE))
                bundle.putInt(ConfigConstants.KEY_ISLAND_EDGE_GLOW_STYLE, 0);
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_EDGE_GLOW_WIDTH))
                bundle.putInt(ConfigConstants.KEY_ISLAND_EDGE_GLOW_WIDTH, 0);
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_EDGE_GLOW_EXPANDED))
                bundle.putBoolean(ConfigConstants.KEY_ISLAND_EDGE_GLOW_EXPANDED, true);
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_SPOT_GLOW_STYLE))
                bundle.putInt(ConfigConstants.KEY_ISLAND_SPOT_GLOW_STYLE, 0);
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_SPOT_GLOW_SIZE))
                bundle.putInt(ConfigConstants.KEY_ISLAND_SPOT_GLOW_SIZE, 0);
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_SPOT_GLOW_SPEED))
                bundle.putInt(ConfigConstants.KEY_ISLAND_SPOT_GLOW_SPEED, 1);
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_SPOT_GLOW_ONLY_MUSIC))
                bundle.putBoolean(ConfigConstants.KEY_ISLAND_SPOT_GLOW_ONLY_MUSIC, false);
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_SPOT_GLOW_EXPANDED))
                bundle.putBoolean(ConfigConstants.KEY_ISLAND_SPOT_GLOW_EXPANDED, true);
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_SPOT_GLOW_ALPHA))
                bundle.putInt(ConfigConstants.KEY_ISLAND_SPOT_GLOW_ALPHA, 75);

            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_EXPANDED_BG_ENABLED))
                bundle.putBoolean(ConfigConstants.KEY_ISLAND_EXPANDED_BG_ENABLED, false);
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_EXPANDED_BG_ALPHA))
                bundle.putInt(ConfigConstants.KEY_ISLAND_EXPANDED_BG_ALPHA, 80);
            if (!bundle.containsKey(ConfigConstants.KEY_AOD_MUSIC_COVER))
                bundle.putBoolean(ConfigConstants.KEY_AOD_MUSIC_COVER, false);

            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_TIMERS_ENABLED))
                bundle.putBoolean(ConfigConstants.KEY_ISLAND_TIMERS_ENABLED, true);
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_BLUETOOTH_ENABLED))
                bundle.putBoolean(ConfigConstants.KEY_ISLAND_BLUETOOTH_ENABLED, true);
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_FLASHLIGHT_ENABLED))
                bundle.putBoolean(ConfigConstants.KEY_ISLAND_FLASHLIGHT_ENABLED, true);
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_CHARGING_ENABLED))
                bundle.putBoolean(ConfigConstants.KEY_ISLAND_CHARGING_ENABLED, true);
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_CALLS_ENABLED))
                bundle.putBoolean(ConfigConstants.KEY_ISLAND_CALLS_ENABLED, true);
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_TAXI_ENABLED))
                bundle.putBoolean(ConfigConstants.KEY_ISLAND_TAXI_ENABLED, true);
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_SMS_OTP_ENABLED))
                bundle.putBoolean(ConfigConstants.KEY_ISLAND_SMS_OTP_ENABLED, true);
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_LSPOSED_ENABLED))
                bundle.putBoolean(ConfigConstants.KEY_ISLAND_LSPOSED_ENABLED, true);
            if (!bundle.containsKey(ConfigConstants.KEY_ISLAND_PRIVACY_ENABLED))
                bundle.putBoolean(ConfigConstants.KEY_ISLAND_PRIVACY_ENABLED, true);

            if (!bundle.containsKey(ConfigConstants.KEY_ENABLE_BLUR))
                bundle.putBoolean(ConfigConstants.KEY_ENABLE_BLUR, false);
            if (!bundle.containsKey(ConfigConstants.KEY_ENABLE_LIQUID_GLASS))
                bundle.putBoolean(ConfigConstants.KEY_ENABLE_LIQUID_GLASS, false);
            if (!bundle.containsKey(ConfigConstants.KEY_ENABLE_ISLAND_BLUR))
                bundle.putBoolean(ConfigConstants.KEY_ENABLE_ISLAND_BLUR, false);
            if (!bundle.containsKey(ConfigConstants.KEY_RADIUS_SCALE))
                bundle.putInt(ConfigConstants.KEY_RADIUS_SCALE, 100);
            if (!bundle.containsKey(ConfigConstants.KEY_ALPHA_SCALE))
                bundle.putInt(ConfigConstants.KEY_ALPHA_SCALE, 100);
            if (!bundle.containsKey(ConfigConstants.KEY_BLUR_GLASS_OPACITY))
                bundle.putInt(ConfigConstants.KEY_BLUR_GLASS_OPACITY, 40);
            if (!bundle.containsKey(ConfigConstants.KEY_GLASS_BLUR_RADIUS_PX))
                bundle.putInt(ConfigConstants.KEY_GLASS_BLUR_RADIUS_PX, 8);
            if (!bundle.containsKey(ConfigConstants.KEY_SHADE_BLUR_RADIUS))
                bundle.putInt(ConfigConstants.KEY_SHADE_BLUR_RADIUS, 150);

            if (!bundle.containsKey(ConfigConstants.KEY_GOOGLE_CTS_ENABLED))
                bundle.putBoolean(ConfigConstants.KEY_GOOGLE_CTS_ENABLED, true);
            if (!bundle.containsKey(ConfigConstants.KEY_GOOGLE_CTS_HOME_HOLD))
                bundle.putBoolean(ConfigConstants.KEY_GOOGLE_CTS_HOME_HOLD, true);
            if (!bundle.containsKey(ConfigConstants.KEY_GOOGLE_CTS_GESTURE_HOLD))
                bundle.putBoolean(ConfigConstants.KEY_GOOGLE_CTS_GESTURE_HOLD, true);
            if (!bundle.containsKey(ConfigConstants.KEY_GOOGLE_POWER_ASSISTANT))
                bundle.putBoolean(ConfigConstants.KEY_GOOGLE_POWER_ASSISTANT, true);

            return bundle;
        } else if ("set".equals(method) && extras != null) {
            SharedPreferences.Editor editor = prefs.edit();
            for (String key : extras.keySet()) {
                Object val = extras.get(key);
                if (val instanceof Boolean) {
                    editor.putBoolean(key, (Boolean) val);
                } else if (val instanceof Integer) {
                    editor.putInt(key, (Integer) val);
                } else if (val instanceof Long) {
                    editor.putLong(key, (Long) val);
                } else if (val instanceof Float) {
                    editor.putFloat(key, (Float) val);
                } else if (val instanceof String) {
                    editor.putString(key, (String) val);
                } else if (val instanceof ArrayList) {
                    ArrayList<?> list = (ArrayList<?>) val;
                    HashSet<String> set = new HashSet<>();
                    for (Object item : list) {
                        if (item != null) set.add(String.valueOf(item));
                    }
                    editor.putStringSet(key, set);
                } else if (val instanceof Set) {
                    HashSet<String> set = new HashSet<>();
                    for (Object item : (Set<?>) val) {
                        if (item != null) set.add(String.valueOf(item));
                    }
                    editor.putStringSet(key, set);
                }
            }
            editor.commit();

            if (dePrefs != null) {
                try {
                    SharedPreferences.Editor deEditor = dePrefs.edit();
                    for (String key : extras.keySet()) {
                        Object val = extras.get(key);
                        if (val instanceof Boolean) deEditor.putBoolean(key, (Boolean) val);
                        else if (val instanceof Integer) deEditor.putInt(key, (Integer) val);
                        else if (val instanceof Long) deEditor.putLong(key, (Long) val);
                        else if (val instanceof Float) deEditor.putFloat(key, (Float) val);
                        else if (val instanceof String) deEditor.putString(key, (String) val);
                        else if (val instanceof ArrayList) {
                            ArrayList<?> list = (ArrayList<?>) val;
                            HashSet<String> set = new HashSet<>();
                            for (Object item : list) if (item != null) set.add(String.valueOf(item));
                            deEditor.putStringSet(key, set);
                        } else if (val instanceof Set) {
                            HashSet<String> set = new HashSet<>();
                            for (Object item : (Set<?>) val) if (item != null) set.add(String.valueOf(item));
                            deEditor.putStringSet(key, set);
                        }
                    }
                    deEditor.commit();
                } catch (Throwable ignored) {}
            }

            try {
                context.getContentResolver().notifyChange(ConfigConstants.CONTENT_URI, null);
                Intent chg = new Intent(ConfigConstants.ACTION_SETTINGS_CHANGED);
                context.sendBroadcast(chg);
            } catch (Throwable ignored) {}

            return Bundle.EMPTY;
        } else if ("ping_core".equals(method)) {
            String ver = (arg != null && !arg.isEmpty()) ? arg :
                    (extras != null ? extras.getString("core_version", "0.6.3 beta") : "0.6.3 beta");
            prefs.edit()
                    .putBoolean("core_system_active", true)
                    .putLong("core_last_seen", System.currentTimeMillis())
                    .putString("core_version", ver)
                    .commit();
            return Bundle.EMPTY;
        }

        return null;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        return null;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        Context context = getContext();
        if (context == null) throw new FileNotFoundException("No context");

        String segment = uri.getLastPathSegment();
        if ("texts".equals(segment)) {
            File f = new File(context.getFilesDir(), ConfigConstants.FILE_BANNER_TEXTS);
            if (!f.exists()) throw new FileNotFoundException("No banner texts set");
            return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
        }
        if ("banner".equals(segment)) {
            File f = new File(context.getFilesDir(), ConfigConstants.FILE_BANNER);
            if (!f.exists()) throw new FileNotFoundException("No banner image set");
            return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
        }
        if ("island_bg".equals(segment)) {
            File f = new File(context.getFilesDir(), ConfigConstants.FILE_ISLAND_BG);
            if (!f.exists()) throw new FileNotFoundException("No island bg set");
            return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
        }
        if ("app_bg".equals(segment)) {
            File f = new File(context.getFilesDir(), ConfigConstants.FILE_APP_BG);
            if (!f.exists()) throw new FileNotFoundException("No custom app bg set");
            return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
        }
        if ("font".equals(segment)) {
            SharedPreferences fp = context.getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE);
            String path = fp.getString(ConfigConstants.KEY_SYSTEM_FONT_PATH, "");
            if (path == null || path.isEmpty()) throw new FileNotFoundException("No system font set");
            File f = new File(path);
            if (!f.exists()) throw new FileNotFoundException("System font file missing: " + path);
            return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
        }
        throw new FileNotFoundException("Unsupported URI: " + uri);
    }

    @Override
    public String getType(Uri uri) {
        String segment = uri.getLastPathSegment();
        if ("texts".equals(segment)) return "text/plain";
        if ("banner".equals(segment)) return "image/webp";
        if ("island_bg".equals(segment)) return "image/png";
        if ("app_bg".equals(segment)) return "image/png";
        return "vnd.android.cursor.item/settings";
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
