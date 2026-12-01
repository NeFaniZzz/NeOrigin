package com.nefanizzz.neorigin.theme;

import android.app.UiModeManager;
import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.SystemClock;
import android.util.Log;

import com.nefanizzz.neorigin.ConfigConstants;
import com.nefanizzz.neorigin.SoftRebootExecutor;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

/**
 * Handles parsing, inspecting, decrypting, extracting, and applying Vivo / OriginOS themes (.itz / .zip).
 */
public class ThemeInstaller {

    private static final String TAG = "NeThemes";

    public static class ThemeInfo {
        public String title = "Unknown Theme";
        public String author = "Unknown";
        public String version = "1.0";
        public String description = "";
        public String rawId = "";
        public String edition = "1";
        public boolean hasIcons = false;
        public boolean hasWallpaper = false;
        public boolean hasLockscreen = false;
        public boolean hasSystemUi = false;
        public boolean hasFont = false;
        public Bitmap previewBitmap = null;
        public File localZipFile = null;
    }

    public static class ComponentSelection {
        public boolean applyIcons = true;
        public boolean applyWallpaper = true;
        public boolean applyLockscreen = true;
        public boolean applySystemUi = true;
        public boolean applyFont = true;
    }

    /**
     * Inspect a theme file from a content URI or local file.
     * Caches the file into cacheDir and reads description.xml, preview image, and components.
     */
    public static ThemeInfo parseTheme(Context context, Uri uri) throws Exception {
        File cacheDir = new File(context.getCacheDir(), "nethemes_inspect");
        if (cacheDir.exists()) {
            deleteRecursively(cacheDir);
        }
        cacheDir.mkdirs();

        File tempZip = new File(cacheDir, "current_theme.itz");
        try (InputStream in = context.getContentResolver().openInputStream(uri);
             FileOutputStream out = new FileOutputStream(tempZip)) {
            if (in == null) throw new IllegalArgumentException("Cannot open stream for URI: " + uri);
            byte[] buf = new byte[16384];
            int len;
            while ((len = in.read(buf)) > 0) {
                out.write(buf, 0, len);
            }
        }

        ThemeInfo info = new ThemeInfo();
        info.localZipFile = tempZip;

        try (ZipFile zip = new ZipFile(tempZip)) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            byte[] previewBytes = null;
            byte[] descBytes = null;

            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName().toLowerCase();

                if (name.equals("description.xml") || name.endsWith("/description.xml")) {
                    descBytes = readEntryBytes(zip, entry);
                } else if (name.contains("preview") && (name.endsWith(".jpg") || name.endsWith(".png") || name.endsWith(".webp"))) {
                    if (previewBytes == null) {
                        previewBytes = readEntryBytes(zip, entry);
                    }
                }

                // Detect components
                if (name.startsWith("icons") || name.contains("/icons") || name.contains("themeicon") || name.startsWith("launcher")) {
                    info.hasIcons = true;
                }
                if (name.contains("wallpaper") || name.contains("background") || name.contains("desktop/")) {
                    info.hasWallpaper = true;
                }
                if (name.startsWith("lockscreen") || name.contains("unlock") || name.contains("manifest.xml")) {
                    info.hasLockscreen = true;
                }
                if (name.equals("vivo") || name.equals("vivo_nightmode") || name.startsWith("com.android.") || name.startsWith("com.vivo.") || name.startsWith("com.iqoo.")) {
                    info.hasSystemUi = true;
                }
                if (name.endsWith(".ttf") || name.endsWith(".otf") || name.contains("fonts/")) {
                    info.hasFont = true;
                }
            }

            if (descBytes != null) {
                parseDescriptionXml(descBytes, info);
            } else {
                info.title = tempZip.getName().replace(".itz", "").replace(".zip", "");
            }

            if (previewBytes != null) {
                try {
                    info.previewBitmap = BitmapFactory.decodeByteArray(previewBytes, 0, previewBytes.length);
                } catch (Throwable t) {
                    Log.w(TAG, "Failed to decode theme preview bitmap", t);
                }
            }
        }

        return info;
    }

    private static byte[] readEntryBytes(ZipFile zip, ZipEntry entry) {
        try (InputStream is = zip.getInputStream(entry);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int r;
            while ((r = is.read(buf)) != -1) {
                bos.write(buf, 0, r);
            }
            return bos.toByteArray();
        } catch (Throwable t) {
            return null;
        }
    }

    private static void parseDescriptionXml(byte[] data, ThemeInfo info) {
        try {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            DocumentBuilder db = dbf.newDocumentBuilder();
            Document doc = db.parse(new ByteArrayInputStream(data));
            doc.getDocumentElement().normalize();

            Element root = doc.getDocumentElement();
            info.title = getTagValue(root, "title", info.title);
            info.author = getTagValue(root, "designer", getTagValue(root, "author", info.author));
            info.version = getTagValue(root, "version", info.version);
            info.description = getTagValue(root, "description", getTagValue(root, "introduction", ""));
            info.rawId = getTagValue(root, "id", info.rawId);
            info.edition = getTagValue(root, "edition", "1");
        } catch (Throwable t) {
            Log.w(TAG, "Error parsing description.xml", t);
        }
    }

    private static String getTagValue(Element parent, String tag, String fallback) {
        NodeList nl = parent.getElementsByTagName(tag);
        if (nl != null && nl.getLength() > 0 && nl.item(0) != null) {
            String val = nl.item(0).getTextContent();
            if (val != null && !val.trim().isEmpty()) {
                return val.trim();
            }
        }
        return fallback;
    }

    /**
     * Decrypt Vivo proprietary encrypted TTF font if needed.
     */
    public static boolean decryptVivoFontIfNeeded(File fontFile) {
        if (fontFile == null || !fontFile.exists() || fontFile.length() < 1024) {
            return false;
        }
        try {
            try (RandomAccessFile raf = new RandomAccessFile(fontFile, "rw")) {
                long fileLength = raf.length();
                if (fileLength < 1024) return false;

                // Check 12-byte suffix
                raf.seek(fileLength - 12);
                byte[] suffix = new byte[12];
                raf.readFully(suffix);
                String tag = new String(suffix, StandardCharsets.UTF_8);
                if (!"VivoSettings".equals(tag)) {
                    Log.d(TAG, "Font is not VivoSettings encrypted, skipping decryption: " + fontFile.getName());
                    return true;
                }

                Log.d(TAG, "Font has VivoSettings encryption tag, decrypting: " + fontFile.getName());
                long newLength = fileLength - 12;
                raf.setLength(newLength);

                byte[] keyBytes = getVivoAesKey();
                Key key = new SecretKeySpec(keyBytes, "AES");
                Cipher cipher = Cipher.getInstance("AES/ECB/NoPadding");
                cipher.init(Cipher.DECRYPT_MODE, key);

                FileChannel channel = raf.getChannel();

                // 1. Decrypt first 512 bytes
                MappedByteBuffer mapFirst = channel.map(FileChannel.MapMode.READ_WRITE, 0, 512);
                byte[] firstBlock = new byte[512];
                mapFirst.get(firstBlock);
                byte[] decFirst = cipher.doFinal(firstBlock);
                mapFirst.position(0);
                mapFirst.put(decFirst);
                mapFirst.force();

                // 2. Decrypt 512 bytes at (fileLength - 524)
                MappedByteBuffer mapEnd = channel.map(FileChannel.MapMode.READ_WRITE, fileLength - 524, 512);
                byte[] endBlock = new byte[512];
                mapEnd.get(endBlock);
                byte[] decEnd = cipher.doFinal(endBlock);
                mapEnd.position(0);
                mapEnd.put(decEnd);
                mapEnd.force();

                channel.close();
            }
            Log.d(TAG, "Vivo font decrypted successfully!");
            return true;
        } catch (Throwable t) {
            Log.e(TAG, "Failed to decrypt Vivo font: " + fontFile.getAbsolutePath(), t);
            return false;
        }
    }

    private static byte[] getVivoAesKey() {
        byte[] bytes = "SETTINGS".getBytes(StandardCharsets.UTF_8);
        byte[] bArr = new byte[bytes.length];
        for (int i = 0; i < bytes.length; i++) {
            bArr[i] = (byte) (bytes[bytes.length - i - 1] + i);
        }
        String keyStr = new String(bArr, StandardCharsets.UTF_8);
        byte[] keyBytes = keyStr.getBytes(StandardCharsets.UTF_8);
        byte[] key = new byte[16];
        for (int i = 0; i < 16 && i < keyBytes.length; i++) {
            key[i] = keyBytes[i];
        }
        return key;
    }

    /**
     * Unpacks selected components into an app-private staging directory,
     * sets permissions, applies wallpapers via WallpaperManager and VivoWallpaperManager,
     * updates system settings, updates global theme configuration via VivoGlobalThemeManager,
     * and sends refresh signals.
     */
    public static boolean applyTheme(Context context, ThemeInfo themeInfo, ComponentSelection selection) {
        if (themeInfo == null || themeInfo.localZipFile == null || !themeInfo.localZipFile.exists()) {
            Log.e(TAG, "applyTheme: themeInfo or zip file is null/missing");
            return false;
        }

        File stagingDir = new File(context.getCacheDir(), "nethemes_staging");
        if (stagingDir.exists()) {
            deleteRecursively(stagingDir);
        }
        stagingDir.mkdirs();

        File stageTheme = new File(stagingDir, "theme");
        File stageUnlock = new File(stagingDir, "unlock");
        File stageFonts = new File(stagingDir, "fonts");
        stageTheme.mkdirs();
        stageUnlock.mkdirs();
        stageFonts.mkdirs();

        File stageIconsDir = new File(stageTheme, "icons");
        File stageLauncherDir = new File(stageTheme, "launcher");
        stageIconsDir.mkdirs();
        stageLauncherDir.mkdirs();

        File stageDesktopWpFile = null;
        File stageLockWpFile = null;
        String rawFontFileName = null;
        boolean hasVivoPackage = false;
        boolean hasVivoNightMode = false;
        byte[] vivoArchiveBytes = null;

        try (ZipFile zip = new ZipFile(themeInfo.localZipFile)) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                String nameLower = name.toLowerCase();

                // 1. Wallpaper
                if (selection.applyWallpaper) {
                    if (nameLower.equals("wallpaper/default_wallpaper.jpg") || nameLower.equals("wallpaper/default_wallpaper.png")
                            || nameLower.equals("default_wallpaper.jpg") || nameLower.equals("default_wallpaper.png")) {
                        stageDesktopWpFile = new File(stagingDir, "desktop_wallpaper.jpg");
                        copyEntryToFile(zip, entry, stageDesktopWpFile);
                    } else if (nameLower.equals("wallpaper/default_lock_wallpaper.jpg") || nameLower.equals("wallpaper/default_lock_wallpaper.png")
                            || nameLower.equals("default_lock_wallpaper.jpg") || nameLower.equals("default_lock_wallpaper.png")) {
                        stageLockWpFile = new File(stagingDir, "lock_wallpaper.jpg");
                        copyEntryToFile(zip, entry, stageLockWpFile);
                    } else if (nameLower.equals("background.jpg") || nameLower.equals("desktop/background.jpg")) {
                        if (stageDesktopWpFile == null) {
                            stageDesktopWpFile = new File(stagingDir, "desktop_wallpaper.jpg");
                            copyEntryToFile(zip, entry, stageDesktopWpFile);
                        }
                    }
                }

                // 2. Icons & Launcher
                if (selection.applyIcons) {
                    if (nameLower.equals("themeicon/icons.zip") || nameLower.endsWith("/icons.zip")) {
                        unpackNestedIconsZip(zip, entry, stageIconsDir, stageLauncherDir);
                    } else if (nameLower.startsWith("icons/") || nameLower.startsWith("launcher/") || nameLower.startsWith("style")) {
                        File dest = new File(stageTheme, name);
                        if (entry.isDirectory()) {
                            dest.mkdirs();
                        } else {
                            dest.getParentFile().mkdirs();
                            copyEntryToFile(zip, entry, dest);
                        }
                    }
                }

                // 3. System UI & Settings packages
                if (selection.applySystemUi) {
                    if (name.equals("vivo") || name.equals("vivo_nightmode") || name.startsWith("com.android.") || name.startsWith("com.vivo.") || name.startsWith("com.iqoo.")) {
                        File dest = new File(stageTheme, name);
                        copyEntryToFile(zip, entry, dest);
                        if (name.equals("vivo")) {
                            hasVivoPackage = true;
                            vivoArchiveBytes = readEntryBytes(zip, entry);
                        } else if (name.equals("vivo_nightmode")) {
                            hasVivoNightMode = true;
                        }
                    }
                }

                // 4. Lockscreen
                if (selection.applyLockscreen && (nameLower.startsWith("lockscreen") || nameLower.contains("unlock") || nameLower.contains("manifest.xml"))) {
                    String relative = name;
                    if (relative.startsWith("lockscreen/")) {
                        relative = relative.substring("lockscreen/".length());
                    } else if (relative.startsWith("unlock/")) {
                        relative = relative.substring("unlock/".length());
                    }
                    File dest = new File(stageUnlock, relative);
                    if (entry.isDirectory()) {
                        dest.mkdirs();
                    } else {
                        dest.getParentFile().mkdirs();
                        copyEntryToFile(zip, entry, dest);
                    }
                }

                // 5. Font
                if (selection.applyFont && (nameLower.endsWith(".ttf") || nameLower.endsWith(".otf"))) {
                    File dest = new File(stageFonts, "VivoFont.ttf");
                    copyEntryToFile(zip, entry, dest);
                    decryptVivoFontIfNeeded(dest);
                    rawFontFileName = entry.getName();
                    if (rawFontFileName.contains("/")) {
                        rawFontFileName = rawFontFileName.substring(rawFontFileName.lastIndexOf('/') + 1);
                    }
                    if (rawFontFileName != null && !rawFontFileName.isEmpty() && !rawFontFileName.equals("VivoFont.ttf")) {
                        File destRaw = new File(stageFonts, rawFontFileName);
                        copyFile(dest, destRaw);
                    }
                }

                // description.xml & manifest.xml
                if (nameLower.equals("description.xml") || nameLower.equals("manifest.xml")) {
                    File dest = new File(stageTheme, name);
                    copyEntryToFile(zip, entry, dest);
                }
            }
        } catch (Throwable t) {
            Log.e(TAG, "Failed extracting theme zip entries", t);
            return false;
        }

        // Calculate gray value for Settings background & extract 9-patch/png to /data/bbkcore/theme/
        int calculatedGrayValue = -1;
        if (selection.applySystemUi && vivoArchiveBytes != null) {
            calculatedGrayValue = extractSettingsBackgroundAndComputeGray(vivoArchiveBytes, stageTheme);
        }

        // Fallback: estimate brightness from desktop wallpaper if available
        if (calculatedGrayValue < 0 && stageDesktopWpFile != null && stageDesktopWpFile.exists()) {
            try {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = 8;
                Bitmap bmp = BitmapFactory.decodeFile(stageDesktopWpFile.getAbsolutePath(), opts);
                if (bmp != null) {
                    calculatedGrayValue = calculateBitmapGray(bmp);
                    bmp.recycle();
                }
            } catch (Throwable ignored) {}
        }

        // Determine if theme is dark or light mode
        boolean isDarkTheme = false;
        if (hasVivoNightMode && !hasVivoPackage) {
            isDarkTheme = true;
        } else if (calculatedGrayValue >= 0) {
            isDarkTheme = (calculatedGrayValue < 128);
        }

        // Ensure iconsize.xml has originostheme=1, supporticonraduischange=1, iconsneedredraw=1
        if (selection.applyIcons) {
            ensureIconSizeXml(stageLauncherDir);
        }

        // Compute theme ID and numeric configuration ID
        String themeIdStr = themeInfo.rawId != null && !themeInfo.rawId.isEmpty() ? themeInfo.rawId : "1577096632924";
        int numericConfigId = computeNumericConfigId(themeIdStr);

        // Also if font was applied, copy decrypted font into NeOrigin's system font manager and enable it!
        if (selection.applyFont) {
            File stagedFont = new File(stageFonts, "VivoFont.ttf");
            if (stagedFont.exists()) {
                try {
                    File localFontFile = new File(context.getFilesDir(), "custom_theme_font.ttf");
                    copyFile(stagedFont, localFontFile);

                    context.getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE)
                            .edit()
                            .putBoolean(ConfigConstants.KEY_SYSTEM_FONT_ENABLED, true)
                            .putString(ConfigConstants.KEY_SYSTEM_FONT_NAME, themeInfo.title != null ? themeInfo.title : "ThemeFont")
                            .putString(ConfigConstants.KEY_SYSTEM_FONT_PATH, localFontFile.getAbsolutePath())
                            .apply();

                    // Export globally to /data/local/tmp with system_file SELinux label
                    SoftRebootExecutor.runAsRoot(
                            "chmod 755 /data/local/tmp 2>/dev/null; "
                            + "cp -f '" + localFontFile.getAbsolutePath() + "' '" + ConfigConstants.FONT_GLOBAL_PATH + "'; "
                            + "chmod 644 '" + ConfigConstants.FONT_GLOBAL_PATH + "'; "
                            + "chcon u:object_r:system_file:s0 '" + ConfigConstants.FONT_GLOBAL_PATH + "' 2>/dev/null || true\n"
                    );
                } catch (Throwable t) {
                    Log.w(TAG, "Failed to register font with NeOrigin system font hook", t);
                }
            }
        }

        // Apply wallpapers via Android & Vivo WallpaperManager directly from NeOrigin
        if (selection.applyWallpaper) {
            applyWallpapersViaManager(context, stageDesktopWpFile, stageLockWpFile);
        }

        // Build shell commands executed with root
        StringBuilder script = new StringBuilder();
        script.append("set -e\n");

        // Ensure directories exist
        script.append("mkdir -p /data/bbkcore/theme/.dwd\n");
        script.append("mkdir -p /data/bbkcore/unlock\n");
        script.append("mkdir -p /data/fonts\n");
        script.append("mkdir -p /data/vfonts\n");

        // 1. Wallpaper copies to Vivo internal paths
        if (selection.applyWallpaper) {
            if (stageDesktopWpFile != null && stageDesktopWpFile.exists()) {
                script.append("mkdir -p /data/bbkcore/theme/wallpaper\n");
                script.append("cp -f '").append(stageDesktopWpFile.getAbsolutePath()).append("' /data/bbkcore/theme/wallpaper/default_wallpaper.jpg\n");
                script.append("cp -f '").append(stageDesktopWpFile.getAbsolutePath()).append("' /data/bbkcore/theme/.dwd/currentWallpaper.jpg\n");
                script.append("chmod 666 /data/bbkcore/theme/wallpaper/default_wallpaper.jpg 2>/dev/null || true\n");
                script.append("chmod 666 /data/bbkcore/theme/.dwd/currentWallpaper.jpg 2>/dev/null || true\n");
            }
            if (stageLockWpFile != null && stageLockWpFile.exists()) {
                script.append("mkdir -p /data/bbkcore/theme/wallpaper\n");
                script.append("cp -f '").append(stageLockWpFile.getAbsolutePath()).append("' /data/bbkcore/theme/wallpaper/default_lock_wallpaper.jpg\n");
                script.append("chmod 666 /data/bbkcore/theme/wallpaper/default_lock_wallpaper.jpg 2>/dev/null || true\n");
            }
        }

        // 2. Icons
        if (selection.applyIcons) {
            script.append("rm -rf /data/bbkcore/theme/icons\n");
            script.append("rm -rf /data/bbkcore/theme/launcher\n");
            script.append("rm -rf /data/bbkcore/theme/com.bbk.launcher2\n");
            script.append("rm -rf /data/bbkcore/theme/style\n");
            script.append("rm -rf /data/bbkcore/theme/style_big\n");

            // Copy stageTheme content
            script.append("cp -rf '").append(stageTheme.getAbsolutePath()).append("/'* /data/bbkcore/theme/\n");
        }

        // 3. System UI & Settings packages
        if (selection.applySystemUi) {
            script.append("cp -rf '").append(stageTheme.getAbsolutePath()).append("/'* /data/bbkcore/theme/\n");
            File stagedSettingsBg = new File(stageTheme, "vigour_window_settting_background_light.png");
            if (stagedSettingsBg.exists()) {
                script.append("mkdir -p /data/local/tmp 2>/dev/null; chmod 755 /data/local/tmp 2>/dev/null\n");
                script.append("cp -f '").append(stagedSettingsBg.getAbsolutePath()).append("' /data/local/tmp/neorigin_app_bg.png\n");
                script.append("chmod 644 /data/local/tmp/neorigin_app_bg.png\n");
                script.append("chcon u:object_r:system_file:s0 /data/local/tmp/neorigin_app_bg.png 2>/dev/null || true\n");

                File settingsPkg = new File(stageTheme, "com.android.settings");
                if (!settingsPkg.exists()) {
                    try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(settingsPkg))) {
                        String settingsValues = "<?xml version=\"1.0\" encoding=\"utf-8\" standalone=\"yes\" ?>\n"
                                + "<VIVO_Theme_Values>\n"
                                + "  <color name=\"origin_settings_bg_rom13\">#00000000</color>\n"
                                + "  <color name=\"origin_settings_actionbar_bg\">#00000000</color>\n"
                                + "  <color name=\"origin_settings_title_bg\">#00000000</color>\n"
                                + "  <color name=\"origin_settings_search_bg\">#00000000</color>\n"
                                + "  <color name=\"origin_settings_header_bg\">#00000000</color>\n"
                                + "  <color name=\"origin_settings_appbar_bg\">#00000000</color>\n"
                                + "  <color name=\"origin_actionbar_bg\">#00000000</color>\n"
                                + "  <color name=\"action_bar_background\">#00000000</color>\n"
                                + "  <color name=\"action_bar_bg\">#00000000</color>\n"
                                + "  <color name=\"action_bar_bg_light\">#00000000</color>\n"
                                + "  <color name=\"vivo_actionbar_bg\">#00000000</color>\n"
                                + "  <color name=\"vivo_titlebar_bg\">#00000000</color>\n"
                                + "  <color name=\"vivo_search_bar_bg\">#00000000</color>\n"
                                + "</VIVO_Theme_Values>\n";
                        ZipEntry ze = new ZipEntry("theme_values.xml");
                        zos.putNextEntry(ze);
                        zos.write(settingsValues.getBytes(StandardCharsets.UTF_8));
                        zos.closeEntry();
                    } catch (Throwable ignored) {}
                }
            }
            // Identification file required by OriginOS for whole mixed themes
            script.append("touch /data/bbkcore/theme/compatMix 2>/dev/null || true\n");
            script.append("chmod 666 /data/bbkcore/theme/compatMix 2>/dev/null || true\n");
        }

        // 4. Lockscreen
        if (selection.applyLockscreen) {
            script.append("cp -rf '").append(stageUnlock.getAbsolutePath()).append("/'* /data/bbkcore/unlock/\n");
        }

        // 5. Font
        if (selection.applyFont) {
            File stagedFont = new File(stageFonts, "VivoFont.ttf");
            if (stagedFont.exists()) {
                script.append("cp -f '").append(stagedFont.getAbsolutePath()).append("' /data/fonts/VivoFont.ttf\n");
                script.append("cp -f '").append(stagedFont.getAbsolutePath()).append("' /data/vfonts/VivoFont.ttf 2>/dev/null || true\n");
                script.append("chmod 666 /data/fonts/VivoFont.ttf\n");
                script.append("chmod 666 /data/vfonts/VivoFont.ttf 2>/dev/null || true\n");

                if (rawFontFileName != null && !rawFontFileName.isEmpty() && !rawFontFileName.equals("VivoFont.ttf")) {
                    File stagedRawFont = new File(stageFonts, rawFontFileName);
                    if (stagedRawFont.exists()) {
                        script.append("cp -f '").append(stagedRawFont.getAbsolutePath()).append("' '/data/fonts/").append(rawFontFileName).append("'\n");
                        script.append("cp -f '").append(stagedRawFont.getAbsolutePath()).append("' '/data/vfonts/").append(rawFontFileName).append("' 2>/dev/null || true\n");
                        script.append("chmod 666 '/data/fonts/").append(rawFontFileName).append("'\n");
                        script.append("chmod 666 '/data/vfonts/").append(rawFontFileName).append("' 2>/dev/null || true\n");
                    }
                }

                String fontTitle = themeInfo.title != null ? themeInfo.title : "CustomFont";
                script.append("settings put system cur_using_font_name '").append(fontTitle.replace("'", "")).append("'\n");
                script.append("settings put global cur_using_font_name '").append(fontTitle.replace("'", "")).append("'\n");
                script.append("settings put secure cur_font_type 1\n");
                script.append("settings put system cur_font_type 1\n");
            }
        }

        // Permissions
        script.append("chmod -R 777 /data/bbkcore/theme\n");
        script.append("chmod -R 777 /data/bbkcore/unlock\n");

        // Theme style and properties
        String themeStyle = (hasVivoPackage && selection.applySystemUi) ? "whole" : "general";
        script.append("settings put system theme_style '").append(themeStyle).append("'\n");
        script.append("settings put system theme_id '").append(themeIdStr).append("'\n");
        script.append("settings put secure theme_id '").append(themeIdStr).append("'\n");

        // Automatic Dark / Light mode switching based on theme
        if (selection.applySystemUi || hasVivoPackage || hasVivoNightMode) {
            if (isDarkTheme) {
                script.append("cmd uimode night yes 2>/dev/null || settings put secure ui_night_mode 2\n");
                script.append("settings put secure ui_night_mode 2\n");
                script.append("settings put system ui_night_mode 2\n");
            } else {
                script.append("cmd uimode night no 2>/dev/null || settings put secure ui_night_mode 1\n");
                script.append("settings put secure ui_night_mode 1\n");
                script.append("settings put system ui_night_mode 1\n");
            }
        }

        if (selection.applyIcons) {
            script.append("settings put system isThirdThemeIcon 1\n");
            script.append("settings put secure isThirdThemeIcon 1\n");
            script.append("settings put system cur_icon_style_res_from_themes 1\n");
            script.append("settings put secure cur_icon_style_res_from_themes 1\n");
            script.append("settings put system cur_icon_style_res_is_from_themes 1\n");
            script.append("settings put secure cur_icon_style_res_is_from_themes 1\n");
            script.append("settings put system themed_icon_enabled 0\n");
            if (themeInfo.title != null && !themeInfo.title.isEmpty()) {
                script.append("settings put secure cur_icon_style_res_name '").append(themeInfo.title.replace("'", "")).append("'\n");
                script.append("settings put system cur_icon_style_res_name '").append(themeInfo.title.replace("'", "")).append("'\n");
            }
        }

        if (selection.applySystemUi) {
            script.append("settings put system theme_style_control_center '1'\n");
            script.append("settings put system theme_style_control_center_id '").append(themeIdStr).append("'\n");
        }

        if (calculatedGrayValue >= 0) {
            script.append("settings put system theme_gray_value ").append(calculatedGrayValue).append("\n");
        }

        // Broadcasts
        script.append("am broadcast -a intent.action.theme.changed --es from_pkg 'com.bbk.theme' --es style '").append(themeStyle).append("' --es themeId '").append(themeIdStr).append("'\n");
        script.append("am broadcast -a intent.action.theme.changed -n com.android.settings/com.vivo.settings.ClearAppIconCacheReceiver --es from_pkg 'com.bbk.theme' --es style '").append(themeStyle).append("' --es themeId '").append(themeIdStr).append("'\n");
        script.append("am broadcast -a intent.action.desktop.changed\n");
        script.append("am broadcast -a vivo.intent.action.ICON_RADUIS_CHANGE\n");

        if (selection.applyWallpaper) {
            script.append("am broadcast -a android.intent.action.WALLPAPER_CHANGED\n");
            script.append("am broadcast -a intent.action.WALLPAPER_CHANGED\n");
            script.append("am broadcast -a vivo.intent.action.WALLPAPER_CHANGED_FOLD\n");
            script.append("am broadcast -a com.mediatek.lockscreen.action.WALLPAPER_SET\n");
        }

        if (selection.applyFont) {
            script.append("am broadcast -a android.intent.action.FONT_CONFIG_CHANGED\n");
            script.append("am broadcast -a intent.action.FONT_CONFIG_CHANGED\n");
        }

        if (selection.applySystemUi) {
            // Restart SystemUI and Settings to reload the theme drawables/colors
            script.append("pkill -9 -f com.android.settings || true\n");
            script.append("pkill -9 -f com.vivo.systemuiplugin || true\n");
            script.append("pkill -9 -f com.android.systemui || true\n");
        }

        // Restart Launcher to immediately recreate icons and read iconsize.xml
        script.append("pkill -9 -f com.bbk.launcher2 || killall -9 com.bbk.launcher2 || true\n");

        Log.d(TAG, "Executing root theme apply script:\n" + script.toString());
        boolean success = SoftRebootExecutor.runAsRoot(script.toString());
        Log.d(TAG, "Theme apply script executed with result: " + success);

        // Switch system night mode via Java reflection as well
        if (selection.applySystemUi || hasVivoPackage || hasVivoNightMode) {
            switchSystemNightMode(context, isDarkTheme);
        }

        // Update VivoGlobalThemeManager configuration & ActivityManager persistent config
        if (selection.applySystemUi) {
            updateVivoGlobalThemeConfiguration(numericConfigId);
        }

        if (selection.applyFont) {
            bumpPersistentFontConfiguration();
        }

        return success;
    }

    private static int computeNumericConfigId(String themeIdStr) {
        try {
            if (themeIdStr != null && !themeIdStr.isEmpty()) {
                String digitsOnly = themeIdStr.replaceAll("\\D+", "");
                if (!digitsOnly.isEmpty()) {
                    long val = Long.parseLong(digitsOnly);
                    long reduced = (val % 1000000000L) + 1120L;
                    return (int) reduced;
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "Error computing numeric config id", t);
        }
        return (int) (SystemClock.elapsedRealtime() % 1000000000L);
    }

    private static void ensureIconSizeXml(File stageLauncherDir) {
        File iconsizeFile = new File(stageLauncherDir, "iconsize.xml");
        try {
            String content = "";
            if (iconsizeFile.exists()) {
                try (FileInputStream fis = new FileInputStream(iconsizeFile);
                     ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
                    byte[] buf = new byte[4096];
                    int r;
                    while ((r = fis.read(buf)) != -1) {
                        bos.write(buf, 0, r);
                    }
                    content = new String(bos.toByteArray(), StandardCharsets.UTF_8);
                }
            }

            if (content.isEmpty() || !content.contains("<ICONSIZE>")) {
                content = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                        + "<ICONSIZE>\n"
                        + "\t<width>52</width>\n"
                        + "\t<height>52</height>\n"
                        + "\t<leftoffset>0</leftoffset>\n"
                        + "\t<topoffset>0</topoffset>\n"
                        + "\t<foldericonwidth>46</foldericonwidth>\n"
                        + "\t<foldericonheight>46</foldericonheight>\n"
                        + "\t<originostheme>1</originostheme>\n"
                        + "\t<supporticonraduischange>1</supporticonraduischange>\n"
                        + "\t<iconsneedredraw>1</iconsneedredraw>\n"
                        + "\t<version>1</version>\n"
                        + "</ICONSIZE>\n";
            } else {
                if (!content.contains("<originostheme>")) {
                    content = content.replace("</ICONSIZE>", "\t<originostheme>1</originostheme>\n</ICONSIZE>");
                }
                if (!content.contains("<supporticonraduischange>")) {
                    content = content.replace("</ICONSIZE>", "\t<supporticonraduischange>1</supporticonraduischange>\n</ICONSIZE>");
                }
                if (!content.contains("<iconsneedredraw>")) {
                    content = content.replace("</ICONSIZE>", "\t<iconsneedredraw>1</iconsneedredraw>\n</ICONSIZE>");
                }
            }

            iconsizeFile.getParentFile().mkdirs();
            try (FileOutputStream fos = new FileOutputStream(iconsizeFile)) {
                fos.write(content.getBytes(StandardCharsets.UTF_8));
            }
        } catch (Throwable t) {
            Log.w(TAG, "Failed ensuring iconsize.xml", t);
        }
    }

    private static int extractSettingsBackgroundAndComputeGray(byte[] vivoArchiveBytes, File stageTheme) {
        int avgGray = -1;
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(vivoArchiveBytes))) {
            ZipEntry ze;
            while ((ze = zis.getNextEntry()) != null) {
                String name = ze.getName();
                if (name.startsWith("vigour_window_settting_background_light")) {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    int r;
                    while ((r = zis.read(buf)) != -1) {
                        bos.write(buf, 0, r);
                    }
                    byte[] imgBytes = bos.toByteArray();

                    // Copy to stageTheme as vigour_window_settting_background_light.png
                    // and vigour_window_settting_background_light.9.png for compatibility
                    File bgFile = new File(stageTheme, name);
                    try (FileOutputStream fos = new FileOutputStream(bgFile)) {
                        fos.write(imgBytes);
                    }
                    if (name.endsWith(".png") && !name.endsWith(".9.png")) {
                        File bg9File = new File(stageTheme, name.replace(".png", ".9.png"));
                        try (FileOutputStream fos = new FileOutputStream(bg9File)) {
                            fos.write(imgBytes);
                        }
                    }

                    // Decode bitmap and calculate average gray level
                    Bitmap bmp = BitmapFactory.decodeByteArray(imgBytes, 0, imgBytes.length);
                    if (bmp != null) {
                        avgGray = calculateBitmapGray(bmp);
                        bmp.recycle();
                    }
                    break;
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "Failed to extract vigour settings background", t);
        }
        return avgGray;
    }

    private static int calculateBitmapGray(Bitmap bmp) {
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

    private static void updateVivoGlobalThemeConfiguration(int configId) {
        try {
            Class<?> cls = Class.forName("vivo.content.res.VivoGlobalThemeManager");
            Method method = cls.getDeclaredMethod("updateThemeConfiguration", int.class);
            method.setAccessible(true);
            Object res = method.invoke(null, configId);
            Log.d(TAG, "VivoGlobalThemeManager.updateThemeConfiguration(" + configId + ") returned: " + res);
        } catch (Throwable t) {
            Log.d(TAG, "In-app VivoGlobalThemeManager call skipped (" + t.getMessage() + ")");
        }
        try {
            String cmd = "cmd activity update-theme-configuration " + configId + " 2>/dev/null || true\n";
            SoftRebootExecutor.runAsRoot(cmd);
        } catch (Throwable ignored) {}
    }

    private static void bumpPersistentFontConfiguration() {
        try {
            Class<?> amClass = Class.forName("android.app.ActivityManagerNative");
            Method getDefaultMethod = amClass.getMethod("getDefault");
            Object am = getDefaultMethod.invoke(null);
            if (am != null) {
                Method getCfgMethod = am.getClass().getMethod("getConfiguration");
                Configuration cfg = (Configuration) getCfgMethod.invoke(am);
                if (cfg != null) {
                    try {
                        Field field = cfg.getClass().getField("typefaceChanged");
                        float current = field.getFloat(cfg);
                        field.setFloat(cfg, current + 0.01f);
                    } catch (Throwable t) {
                        cfg.fontScale = cfg.fontScale == 1.0f ? 1.0001f : 1.0f;
                    }
                    Method updateMethod = am.getClass().getMethod("updatePersistentConfiguration", Configuration.class);
                    updateMethod.invoke(am, cfg);
                    Log.d(TAG, "updatePersistentConfiguration called successfully");
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "bumpPersistentFontConfiguration error", t);
        }
    }

    /**
     * Set wallpapers using Android WallpaperManager and Vivo proprietary VivoWallpaperManager APIs
     */
    private static void applyWallpapersViaManager(Context context, File desktopWp, File lockWp) {
        WallpaperManager wm = WallpaperManager.getInstance(context);

        // Try getting VivoWallpaperManager instance
        Object vivoWpMgr = null;
        try {
            Class<?> vivoWpClass = Class.forName("com.vivo.common.utils.VivoWallpaperManager");
            Method getInstanceMethod = vivoWpClass.getDeclaredMethod("getInstance", Context.class);
            getInstanceMethod.setAccessible(true);
            vivoWpMgr = getInstanceMethod.invoke(null, context.getApplicationContext());
        } catch (Throwable ignored) {}

        // Desktop Wallpaper
        if (desktopWp != null && desktopWp.exists()) {
            boolean applied = false;
            if (vivoWpMgr != null) {
                try (InputStream is = new FileInputStream(desktopWp)) {
                    Method setStreamMethod = vivoWpMgr.getClass().getDeclaredMethod("setStream", InputStream.class, int.class, int.class);
                    setStreamMethod.setAccessible(true);
                    setStreamMethod.invoke(vivoWpMgr, is, 0, 1); // 1 = Desktop
                    applied = true;
                    Log.d(TAG, "Desktop wallpaper applied via VivoWallpaperManager");
                } catch (Throwable t) {
                    Log.d(TAG, "VivoWallpaperManager desktop fallback to WallpaperManager");
                }
            }
            if (!applied && wm != null) {
                try (InputStream is = new FileInputStream(desktopWp)) {
                    wm.setStream(is, null, true, WallpaperManager.FLAG_SYSTEM);
                    Log.d(TAG, "Desktop wallpaper applied via WallpaperManager");
                } catch (Throwable t) {
                    Log.w(TAG, "Failed to set desktop wallpaper via WallpaperManager", t);
                }
            }
        }

        // Lockscreen Wallpaper
        File lockFileToUse = (lockWp != null && lockWp.exists()) ? lockWp : desktopWp;
        if (lockFileToUse != null && lockFileToUse.exists()) {
            boolean applied = false;
            if (vivoWpMgr != null) {
                try (InputStream is = new FileInputStream(lockFileToUse)) {
                    Method setStreamMethod = vivoWpMgr.getClass().getDeclaredMethod("setStream", InputStream.class, int.class, int.class);
                    setStreamMethod.setAccessible(true);
                    setStreamMethod.invoke(vivoWpMgr, is, 0, 2); // 2 = Lockscreen
                    applied = true;
                    Log.d(TAG, "Lockscreen wallpaper applied via VivoWallpaperManager");
                } catch (Throwable t) {
                    try (InputStream is = new FileInputStream(lockFileToUse)) {
                        Method setStreamMethod2 = vivoWpMgr.getClass().getDeclaredMethod("setStream", InputStream.class);
                        setStreamMethod2.setAccessible(true);
                        setStreamMethod2.invoke(vivoWpMgr, is);
                        applied = true;
                        Log.d(TAG, "Lockscreen wallpaper applied via VivoWallpaperManager setStream(is)");
                    } catch (Throwable ignored) {}
                }
            }
            if (!applied && wm != null) {
                try (InputStream is = new FileInputStream(lockFileToUse)) {
                    wm.setStream(is, null, true, WallpaperManager.FLAG_LOCK);
                    Log.d(TAG, "Lockscreen wallpaper applied via WallpaperManager");
                } catch (Throwable t) {
                    Log.w(TAG, "Failed to set lockscreen wallpaper via WallpaperManager", t);
                }
            }
        }
    }

    /**
     * Switch system dark / light mode via Android UiModeManager and Vivo NightModeController.
     */
    public static void switchSystemNightMode(Context context, boolean isDark) {
        if (context == null) return;
        try {
            UiModeManager uim = (UiModeManager) context.getSystemService(Context.UI_MODE_SERVICE);
            if (uim != null) {
                uim.setNightMode(isDark ? UiModeManager.MODE_NIGHT_YES : UiModeManager.MODE_NIGHT_NO);
                try {
                    Method setActivated = uim.getClass().getMethod("setNightModeActivated", boolean.class);
                    setActivated.invoke(uim, isDark);
                } catch (Throwable ignored) {}
            }
        } catch (Throwable t) {
            Log.w(TAG, "UiModeManager switchNightMode failed", t);
        }
        try {
            Class<?> nmcClass = Class.forName("vivo.app.nightmode.NightModeController");
            Constructor<?>[] ctors = nmcClass.getDeclaredConstructors();
            for (Constructor<?> ctor : ctors) {
                ctor.setAccessible(true);
                nmcClass.getDeclaredMethod("switchNightMode", Context.class, boolean.class)
                        .invoke(ctor.newInstance(), context.getApplicationContext(), isDark);
                break;
            }
        } catch (Throwable ignored) {}
    }

    /** Resets installed themes/fonts back to system defaults. */
    public static boolean resetToDefault(Context context, boolean resetFont, boolean resetIconsAndTheme) {
        StringBuilder script = new StringBuilder();

        if (resetIconsAndTheme) {
            // 1. Thoroughly wipe custom theme directories (including hidden files like .dwd, etc.)
            script.append("rm -rf /data/bbkcore/theme/* /data/bbkcore/theme/.* 2>/dev/null || true\n");
            script.append("rm -rf /data/bbkcore/unlock/* /data/bbkcore/unlock/.* 2>/dev/null || true\n");
            script.append("rm -f /data/bbkcore/theme/compatMix 2>/dev/null || true\n");
            script.append("mkdir -p /data/bbkcore/theme /data/bbkcore/unlock /data/bbkcore/theme/.dwd 2>/dev/null || true\n");

            // 2. Restore stock/default theme files if available in firmware (/system/etc/theme or /oem/etc/theme)
            script.append("if [ -d /system/etc/theme ] && [ \"$(ls -A /system/etc/theme 2>/dev/null)\" ]; then\n");
            script.append("    cp -rf /system/etc/theme/* /data/bbkcore/theme/ 2>/dev/null || true\n");
            script.append("elif [ -d /system/etc/custom/localtheme ] && [ \"$(ls -A /system/etc/custom/localtheme 2>/dev/null)\" ]; then\n");
            script.append("    cp -rf /system/etc/custom/localtheme/* /data/bbkcore/theme/ 2>/dev/null || true\n");
            script.append("elif [ -d /oem/etc/theme ] && [ \"$(ls -A /oem/etc/theme 2>/dev/null)\" ]; then\n");
            script.append("    cp -rf /oem/etc/theme/* /data/bbkcore/theme/ 2>/dev/null || true\n");
            script.append("fi\n");
            script.append("rm -f /data/bbkcore/theme/compatMix 2>/dev/null || true\n");
            script.append("chmod -R 777 /data/bbkcore/theme /data/bbkcore/unlock 2>/dev/null || true\n");

            // 3. Clear app icon caches and drawable caches for Settings, SystemUIPlugin, SystemUI, Launcher
            script.append("rm -rf /data/data/com.android.settings/cache/* 2>/dev/null || true\n");
            script.append("rm -rf /data/user_de/0/com.android.settings/cache/* 2>/dev/null || true\n");
            script.append("rm -rf /data/data/com.android.settings/code_cache/* 2>/dev/null || true\n");
            script.append("rm -rf /data/user_de/0/com.android.settings/code_cache/* 2>/dev/null || true\n");
            script.append("rm -rf /data/data/com.vivo.systemuiplugin/cache/* 2>/dev/null || true\n");
            script.append("rm -rf /data/data/com.android.systemui/cache/* 2>/dev/null || true\n");
            script.append("rm -rf /data/data/com.bbk.launcher2/cache/* 2>/dev/null || true\n");

            // 4. Reset Settings in System, Secure, Global
            script.append("settings put system theme_style 'general'\n");
            script.append("settings put system theme_id ''\n");
            script.append("settings delete system theme_id 2>/dev/null || true\n");
            script.append("settings put secure theme_id ''\n");
            script.append("settings delete secure theme_id 2>/dev/null || true\n");
            script.append("settings put global theme_id ''\n");
            script.append("settings delete global theme_id 2>/dev/null || true\n");

            script.append("settings put system isThirdThemeIcon 0\n");
            script.append("settings put secure isThirdThemeIcon 0\n");

            script.append("settings put system cur_icon_style_res_from_themes 0\n");
            script.append("settings put secure cur_icon_style_res_from_themes 0\n");
            script.append("settings put system cur_icon_style_res_is_from_themes 0\n");
            script.append("settings put secure cur_icon_style_res_is_from_themes 0\n");

            script.append("settings put system cur_icon_style_res_name ''\n");
            script.append("settings delete system cur_icon_style_res_name 2>/dev/null || true\n");
            script.append("settings put secure cur_icon_style_res_name ''\n");
            script.append("settings delete secure cur_icon_style_res_name 2>/dev/null || true\n");

            script.append("settings put system theme_gray_value -1\n");
            script.append("settings put system theme_style_control_center ''\n");
            script.append("settings delete system theme_style_control_center 2>/dev/null || true\n");
            script.append("settings put system theme_style_control_center_id ''\n");
            script.append("settings delete system theme_style_control_center_id 2>/dev/null || true\n");
            script.append("settings put system control_center_style_version ''\n");
            script.append("settings delete system control_center_style_version 2>/dev/null || true\n");

            // 5. Broadcasts
            script.append("am broadcast -a intent.action.theme.changed --es from_pkg 'com.bbk.theme' --es style 'general' --es themeId ''\n");
            script.append("am broadcast -a intent.action.theme.changed -n com.android.settings/com.vivo.settings.ClearAppIconCacheReceiver --es from_pkg 'com.bbk.theme' --es style 'general' --es themeId ''\n");
            script.append("am broadcast -a intent.action.desktop.changed\n");
            script.append("am broadcast -a vivo.intent.action.ICON_RADUIS_CHANGE\n");

            // 6. Kill all affected UI processes to force full clean reload
            script.append("pkill -9 -f com.android.settings || true\n");
            script.append("pkill -9 -f com.vivo.systemuiplugin || true\n");
            script.append("pkill -9 -f com.android.systemui || true\n");
            script.append("pkill -9 -f com.bbk.launcher2 || killall -9 com.bbk.launcher2 || true\n");
            script.append("pkill -9 -f com.vivo.space || true\n");
        }

        if (resetFont) {
            script.append("rm -f /data/fonts/*\n");
            script.append("rm -f /data/vfonts/*\n");
            script.append("ln -sf /system/fonts/Roboto-Regular.ttf /data/fonts/VivoFont.ttf 2>/dev/null || true\n");
            script.append("ln -sf /system/fonts/Roboto-Regular.ttf /data/vfonts/VivoFont.ttf 2>/dev/null || true\n");

            script.append("settings put system cur_using_font_name ''\n");
            script.append("settings put global cur_using_font_name ''\n");
            script.append("settings put secure cur_font_type 0\n");
            script.append("settings put system cur_font_type 0\n");

            script.append("am broadcast -a android.intent.action.FONT_CONFIG_CHANGED\n");
            script.append("am broadcast -a intent.action.FONT_CONFIG_CHANGED\n");
            script.append("killall -HUP com.android.systemui 2>/dev/null || true\n");

            if (context != null) {
                context.getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .putBoolean(ConfigConstants.KEY_SYSTEM_FONT_ENABLED, false)
                        .putString(ConfigConstants.KEY_SYSTEM_FONT_PATH, "")
                        .apply();
                script.append("rm -f ").append(ConfigConstants.FONT_GLOBAL_PATH).append("\n");
            }
        }

        Log.d(TAG, "Executing reset root script:\n" + script.toString());
        boolean success = SoftRebootExecutor.runAsRoot(script.toString());

        if (resetIconsAndTheme) {
            updateVivoGlobalThemeConfiguration(0);
        }

        if (resetFont) {
            bumpPersistentFontConfiguration();
        }

        return success;
    }

    private static void unpackNestedIconsZip(ZipFile outerZip, ZipEntry entry, File stageIconsDir, File stageLauncherDir) {
        try (InputStream is = outerZip.getInputStream(entry);
             ZipInputStream zis = new ZipInputStream(is)) {
            ZipEntry subEntry;
            while ((subEntry = zis.getNextEntry()) != null) {
                if (subEntry.isDirectory()) {
                    continue;
                }
                String name = subEntry.getName();
                File dest;
                if (name.startsWith("launcher/")) {
                    dest = new File(stageLauncherDir, name.substring("launcher/".length()));
                } else if (name.startsWith("icons/")) {
                    dest = new File(stageIconsDir, name.substring("icons/".length()));
                } else {
                    dest = new File(stageIconsDir, name);
                }
                dest.getParentFile().mkdirs();
                try (FileOutputStream fos = new FileOutputStream(dest)) {
                    byte[] buf = new byte[8192];
                    int len;
                    while ((len = zis.read(buf)) > 0) {
                        fos.write(buf, 0, len);
                    }
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "Failed unpacking nested icons.zip", t);
        }
    }

    private static void copyEntryToFile(ZipFile zip, ZipEntry entry, File dest) {
        try {
            dest.getParentFile().mkdirs();
            try (InputStream in = zip.getInputStream(entry);
                 FileOutputStream out = new FileOutputStream(dest)) {
                byte[] buf = new byte[8192];
                int len;
                while ((len = in.read(buf)) > 0) {
                    out.write(buf, 0, len);
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "Failed to copy entry " + entry.getName() + " to " + dest.getAbsolutePath(), t);
        }
    }

    private static void copyFile(File src, File dest) {
        try {
            dest.getParentFile().mkdirs();
            try (FileInputStream in = new FileInputStream(src);
                 FileOutputStream out = new FileOutputStream(dest)) {
                byte[] buf = new byte[8192];
                int len;
                while ((len = in.read(buf)) > 0) {
                    out.write(buf, 0, len);
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "Failed to copy file " + src.getAbsolutePath() + " to " + dest.getAbsolutePath(), t);
        }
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
