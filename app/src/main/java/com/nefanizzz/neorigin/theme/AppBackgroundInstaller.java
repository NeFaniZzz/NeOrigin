package com.nefanizzz.neorigin.theme;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.util.Log;

import com.nefanizzz.neorigin.SoftRebootExecutor;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Applies custom background wallpaper to Settings, Contacts, Dialer, and system apps. */
public class AppBackgroundInstaller {

    private static final String TAG = "AppBgInstaller";
    private static final String THEME_ID = "1577096632924";

    public static boolean applyCustomBackground(Context context, Bitmap portraitBmp, boolean targetSettings, boolean targetContacts, boolean targetMms, boolean targetSystem) {
        if (context == null || portraitBmp == null) return false;

        try {
            // 1. Save background bitmap directly to internal app storage (served via ConfigProvider)
            File bgFile = new File(context.getFilesDir(), com.nefanizzz.neorigin.ConfigConstants.FILE_APP_BG);
            try (FileOutputStream fos = new FileOutputStream(bgFile)) {
                portraitBmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
                fos.flush();
            }

            // 2. Update SharedPreferences
            context.getSharedPreferences(com.nefanizzz.neorigin.ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(com.nefanizzz.neorigin.ConfigConstants.KEY_APP_BG_ENABLED, true)
                    .putBoolean(com.nefanizzz.neorigin.ConfigConstants.KEY_APP_BG_TARGET_SETTINGS, targetSettings)
                    .putBoolean(com.nefanizzz.neorigin.ConfigConstants.KEY_APP_BG_TARGET_CONTACTS, targetContacts)
                    .putBoolean(com.nefanizzz.neorigin.ConfigConstants.KEY_APP_BG_TARGET_MMS, targetMms)
                    .putBoolean(com.nefanizzz.neorigin.ConfigConstants.KEY_APP_BG_TARGET_SYSTEM, targetSystem)
                    .apply();

            // 3. Clean up any corrupted legacy theme files in /data/bbkcore/theme and prepare fallback in /data/local/tmp
            StringBuilder script = new StringBuilder();
            script.append("set -e\n");

            // Purge broken theme overrides
            script.append("rm -f /data/bbkcore/theme/vigour_window_*\n");
            script.append("rm -f /data/bbkcore/theme/*_nightmode\n");
            script.append("rm -f /data/bbkcore/theme/com.android.settings*\n");
            script.append("rm -f /data/bbkcore/theme/dialer_contacts*\n");
            script.append("rm -f /data/bbkcore/theme/com.android.contacts*\n");
            script.append("rm -f /data/bbkcore/theme/vivo*\n");
            script.append("rm -f /data/bbkcore/theme/compatMix\n");

            // Reset fake theme_id if it was set by previous versions
            script.append("CUR_ID=$(settings get system theme_id 2>/dev/null || true)\n");
            script.append("if [ \"$CUR_ID\" = \"").append(THEME_ID).append("\" ]; then\n");
            script.append("    settings put system theme_id ''\n");
            script.append("    settings delete system theme_id 2>/dev/null || true\n");
            script.append("    settings put secure theme_id ''\n");
            script.append("    settings delete secure theme_id 2>/dev/null || true\n");
            script.append("    settings put global theme_id ''\n");
            script.append("    settings delete global theme_id 2>/dev/null || true\n");
            script.append("    settings put system theme_style 'general'\n");
            script.append("    rm -f /data/bbkcore/theme/vivo\n");
            script.append("fi\n");

            // Also provide fallback file in /data/local/tmp with full read permissions
            script.append("mkdir -p /data/local/tmp 2>/dev/null; chmod 755 /data/local/tmp 2>/dev/null\n");
            script.append("cp -f '").append(bgFile.getAbsolutePath()).append("' /data/local/tmp/neorigin_app_bg.png 2>/dev/null || true\n");
            script.append("chmod 666 /data/local/tmp/neorigin_app_bg.png 2>/dev/null || true\n");

            // Restart affected apps so they pick up the new background cleanly
            if (targetSettings) {
                script.append("am force-stop com.android.settings 2>/dev/null || true\n");
                script.append("pkill -9 -f com.android.settings || true\n");
            }
            if (targetContacts) {
                script.append("am force-stop com.android.contacts 2>/dev/null || true\n");
                script.append("am force-stop com.vivo.contacts 2>/dev/null || true\n");
                script.append("am force-stop com.android.dialer 2>/dev/null || true\n");
                script.append("am force-stop com.vivo.dialer 2>/dev/null || true\n");
                script.append("am force-stop com.android.incallui 2>/dev/null || true\n");
                script.append("am force-stop com.android.phone 2>/dev/null || true\n");
                script.append("pkill -9 -f com.android.contacts || true\n");
                script.append("pkill -9 -f com.vivo.contacts || true\n");
                script.append("pkill -9 -f com.android.dialer || true\n");
                script.append("pkill -9 -f com.vivo.dialer || true\n");
                script.append("pkill -9 -f com.android.incallui || true\n");
            }
            if (targetMms) {
                script.append("am force-stop com.android.mms 2>/dev/null || true\n");
                script.append("am force-stop com.vivo.mms 2>/dev/null || true\n");
                script.append("pkill -9 -f com.android.mms || true\n");
                script.append("pkill -9 -f com.vivo.mms || true\n");
            }

            Log.d(TAG, "Executing applyCustomBackground script:\n" + script);
            SoftRebootExecutor.runAsRoot(script.toString());

            return true;
        } catch (Throwable t) {
            Log.e(TAG, "Failed applying custom background", t);
            return false;
        }
    }

    public static boolean resetCustomBackground(Context context) {
        try {
            if (context != null) {
                File bgFile = new File(context.getFilesDir(), com.nefanizzz.neorigin.ConfigConstants.FILE_APP_BG);
                if (bgFile.exists()) bgFile.delete();

                context.getSharedPreferences(com.nefanizzz.neorigin.ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .putBoolean(com.nefanizzz.neorigin.ConfigConstants.KEY_APP_BG_ENABLED, false)
                        .apply();
            }

            StringBuilder script = new StringBuilder();
            script.append("rm -f /data/bbkcore/theme/vigour_window_*\n");
            script.append("rm -f /data/bbkcore/theme/*_nightmode\n");
            script.append("rm -f /data/bbkcore/theme/com.android.settings*\n");
            script.append("rm -f /data/bbkcore/theme/dialer_contacts*\n");
            script.append("rm -f /data/bbkcore/theme/com.android.contacts*\n");
            script.append("rm -f /data/bbkcore/theme/vivo*\n");
            script.append("rm -f /data/bbkcore/theme/compatMix\n");
            script.append("rm -f /data/local/tmp/neorigin_app_bg.png\n");
            script.append("rm -f /data/local/tmp/custom_bg_cropped.png\n");

            // Restore stock/default theme files if available in firmware
            script.append("if [ -f /system/etc/theme/vivo ]; then\n");
            script.append("    cp -f /system/etc/theme/vivo /data/bbkcore/theme/vivo 2>/dev/null || true\n");
            script.append("elif [ -f /system/etc/custom/localtheme/vivo ]; then\n");
            script.append("    cp -f /system/etc/custom/localtheme/vivo /data/bbkcore/theme/vivo 2>/dev/null || true\n");
            script.append("elif [ -f /oem/etc/theme/vivo ]; then\n");
            script.append("    cp -f /oem/etc/theme/vivo /data/bbkcore/theme/vivo 2>/dev/null || true\n");
            script.append("fi\n");
            script.append("chmod -R 777 /data/bbkcore/theme 2>/dev/null || true\n");

            // Clear app caches
            script.append("rm -rf /data/data/com.android.settings/cache/* 2>/dev/null || true\n");
            script.append("rm -rf /data/user_de/0/com.android.settings/cache/* 2>/dev/null || true\n");
            script.append("rm -rf /data/data/com.android.settings/code_cache/* 2>/dev/null || true\n");
            script.append("rm -rf /data/user_de/0/com.android.settings/code_cache/* 2>/dev/null || true\n");
            script.append("rm -rf /data/data/com.android.contacts/cache/* 2>/dev/null || true\n");
            script.append("rm -rf /data/data/com.vivo.dialer/cache/* 2>/dev/null || true\n");

            // Reset settings
            script.append("settings put system theme_style 'general'\n");
            script.append("settings put system theme_id ''\n");
            script.append("settings delete system theme_id 2>/dev/null || true\n");
            script.append("settings put secure theme_id ''\n");
            script.append("settings delete secure theme_id 2>/dev/null || true\n");
            script.append("settings put global theme_id ''\n");
            script.append("settings delete global theme_id 2>/dev/null || true\n");
            script.append("settings put system theme_style_control_center ''\n");
            script.append("settings delete system theme_style_control_center 2>/dev/null || true\n");
            script.append("settings put system theme_style_control_center_id ''\n");
            script.append("settings delete system theme_style_control_center_id 2>/dev/null || true\n");
            script.append("settings delete system theme_gray_value 2>/dev/null || true\n");

            // Force stop apps
            script.append("am force-stop com.android.settings 2>/dev/null || true\n");
            script.append("am force-stop com.android.contacts 2>/dev/null || true\n");
            script.append("am force-stop com.android.incallui 2>/dev/null || true\n");
            script.append("am force-stop com.vivo.dialer 2>/dev/null || true\n");
            script.append("pkill -9 -f com.android.settings || true\n");
            script.append("pkill -9 -f com.android.contacts || true\n");
            script.append("pkill -9 -f com.android.incallui || true\n");
            script.append("pkill -9 -f com.vivo.dialer || true\n");

            // Broadcasts & Theme configuration
            script.append("am broadcast -a intent.action.theme.changed --es from_pkg 'com.bbk.theme' --es style 'general' --es themeId ''\n");
            script.append("am broadcast -a intent.action.theme.changed -n com.android.settings/com.vivo.settings.ClearAppIconCacheReceiver --es from_pkg 'com.bbk.theme' --es style 'general' --es themeId ''\n");
            script.append("cmd activity update-theme-configuration 0 2>/dev/null || true\n");

            boolean ok = SoftRebootExecutor.runAsRoot(script.toString());
            updateVivoGlobalThemeConfiguration(0);
            return ok;
        } catch (Throwable t) {
            Log.e(TAG, "Failed resetting custom background", t);
            return false;
        }
    }

    private static void updateVivoGlobalThemeConfiguration(int configId) {
        try {
            Class<?> cls = Class.forName("vivo.content.res.VivoGlobalThemeManager");
            Method method = cls.getDeclaredMethod("updateThemeConfiguration", int.class);
            method.setAccessible(true);
            method.invoke(null, configId);
        } catch (Throwable ignored) {}
    }

    public static int calculateBitmapGray(Bitmap bmp) {
        try {
            int width = Math.min(bmp.getWidth(), 200);
            int height = Math.min(bmp.getHeight(), 200);
            Bitmap scaled = Bitmap.createScaledBitmap(bmp, width, height, false);
            long sum = 0;
            int total = width * height;
            int[] pixels = new int[total];
            scaled.getPixels(pixels, 0, width, 0, 0, width, height);
            for (int p : pixels) {
                int r = (p >> 16) & 0xFF;
                int g = (p >> 8) & 0xFF;
                int b = p & 0xFF;
                int gray = (r * 30 + g * 59 + b * 11) / 100;
                sum += gray;
            }
            scaled.recycle();
            return (int) (sum / total);
        } catch (Throwable t) {
            return -1;
        }
    }

    private static void addZipEntry(ZipOutputStream zos, String entryName, byte[] data) throws Exception {
        ZipEntry entry = new ZipEntry(entryName);
        zos.putNextEntry(entry);
        zos.write(data);
        zos.closeEntry();
    }

    private static byte[] readAllBytes(File file) throws Exception {
        try (FileInputStream fis = new FileInputStream(file)) {
            return readStream(fis);
        }
    }

    private static byte[] readStream(InputStream is) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int len;
        while ((len = is.read(buf)) > 0) {
            bos.write(buf, 0, len);
        }
        return bos.toByteArray();
    }

    private static void deleteRecursively(File fileOrDir) {
        if (fileOrDir.isDirectory()) {
            File[] children = fileOrDir.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursively(child);
                }
            }
        }
        fileOrDir.delete();
    }
}
