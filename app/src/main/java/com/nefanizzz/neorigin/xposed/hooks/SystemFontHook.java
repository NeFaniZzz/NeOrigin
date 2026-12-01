package com.nefanizzz.neorigin.xposed.hooks;

import android.graphics.Typeface;
import android.os.Build;
import android.util.Log;

import com.nefanizzz.neorigin.ConfigConstants;
import com.nefanizzz.neorigin.xposed.ConfigReader;
import com.nefanizzz.neorigin.xposed.FileDiag;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Replaces system fonts by patching Typeface.sSystemFontMap and default Typeface fields. */
public final class SystemFontHook {

    private static final String TAG = "NeOrigin-SystemFont";
    private static final AtomicBoolean sInitialized = new AtomicBoolean(false);

    private static volatile Typeface sCustomRegular = null;
    private static volatile Typeface sCustomBold = null;
    private static volatile Typeface sCustomItalic = null;
    private static volatile Typeface sCustomBoldItalic = null;

    private SystemFontHook() {}

    public static void hook(XC_LoadPackage.LoadPackageParam lpparam) {
        // Do not override fonts inside the manager app itself to guarantee UI accessibility if a broken font is loaded
        if ("com.nefanizzz.neorigin".equals(lpparam.packageName)) {
            return;
        }

        // 1. Try applying immediately upon classloader availability (no context yet, best-effort)
        applyCustomFont(lpparam.classLoader, null);

        // 2. attachBaseContext is the EARLIEST per-process point with a usable Context,
        //    well before any Activity/View is created. Loading here is what makes the font
        //    actually take effect app-wide instead of only in apps that build views late.
        try {
            XposedHelpers.findAndHookMethod(android.app.Application.class, "attachBaseContext",
                    android.content.Context.class, new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            if (sCustomRegular == null) {
                                try {
                                    android.content.Context base = (android.content.Context) param.args[0];
                                    if (base != null) applyCustomFont(lpparam.classLoader, base);
                                } catch (Throwable ignored) {}
                            }
                        }
                    });
        } catch (Throwable ignored) {}

        // Backup apply on Application.onCreate
        try {
            XposedHelpers.findAndHookMethod(android.app.Application.class, "onCreate", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (sCustomRegular == null) {
                        try {
                            android.app.Application app = (android.app.Application) param.thisObject;
                            if (app != null) {
                                applyCustomFont(lpparam.classLoader, app);
                            }
                        } catch (Throwable ignored) {}
                    }
                }
            });
        } catch (Throwable ignored) {}

        // Hook Typeface.create to guarantee fallback requests redirect to custom font
        try {
            XposedHelpers.findAndHookMethod(Typeface.class, "create", String.class, int.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    ensureLoaded();
                    if (sCustomRegular == null) return;
                    String family = (String) param.args[0];
                    if (isTargetFamily(family)) {
                        int style = (Integer) param.args[1];
                        param.setResult(getTypefaceForStyle(style));
                    }
                }
            });
        } catch (Throwable ignored) {}

        try {
            XposedHelpers.findAndHookMethod(Typeface.class, "defaultFromStyle", int.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    ensureLoaded();
                    if (sCustomRegular == null) return;
                    int style = (Integer) param.args[0];
                    param.setResult(getTypefaceForStyle(style));
                }
            });
        } catch (Throwable ignored) {}

        // Typeface.create(Typeface, int) used by TextView and themes
        try {
            XposedHelpers.findAndHookMethod(Typeface.class, "create", Typeface.class, int.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    ensureLoaded();
                    if (sCustomRegular == null) return;
                    Typeface family = (Typeface) param.args[0];
                    if (family == null || family == Typeface.DEFAULT || family == Typeface.DEFAULT_BOLD
                            || family == Typeface.SANS_SERIF || family == Typeface.MONOSPACE || family == Typeface.SERIF) {
                        int style = (Integer) param.args[1];
                        param.setResult(getTypefaceForStyle(style));
                    }
                }
            });
        } catch (Throwable ignored) {}

        // For Android 9+ Typeface.create(Typeface, int, boolean)
        try {
            XposedHelpers.findAndHookMethod(Typeface.class, "create", Typeface.class, int.class, boolean.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    ensureLoaded();
                    if (sCustomRegular == null) return;
                    Typeface family = (Typeface) param.args[0];
                    if (family == null || family == Typeface.DEFAULT || family == Typeface.SANS_SERIF) {
                        int weight = (Integer) param.args[1];
                        boolean italic = (Boolean) param.args[2];
                        boolean bold = weight >= 600;
                        if (bold && italic) param.setResult(sCustomBoldItalic);
                        else if (bold) param.setResult(sCustomBold);
                        else if (italic) param.setResult(sCustomItalic);
                        else param.setResult(sCustomRegular);
                    }
                }
            });
        } catch (Throwable ignored) {}
    }

    private static final java.util.concurrent.atomic.AtomicInteger sLazyAttempts =
            new java.util.concurrent.atomic.AtomicInteger(0);

    /** Lazy-loads the font on first Typeface request if early hooks missed it. */
    private static void ensureLoaded() {
        if (sCustomRegular != null) return;
        if (sLazyAttempts.get() > 6) return;
        sLazyAttempts.incrementAndGet();
        try {
            android.app.Application app = android.app.AndroidAppHelper.currentApplication();
            if (app != null) {
                applyCustomFont(null, app.getApplicationContext());
            }
        } catch (Throwable ignored) {}
    }

    private static boolean isTargetFamily(String family) {
        if (family == null) return true;
        String f = family.toLowerCase();
        return f.contains("sans") || f.contains("roboto") || f.contains("vivo")
                || f.contains("default") || f.contains("system") || f.contains("miui") || f.contains("oppo");
    }

    private static Typeface getTypefaceForStyle(int style) {
        switch (style) {
            case Typeface.BOLD:
                return sCustomBold != null ? sCustomBold : sCustomRegular;
            case Typeface.ITALIC:
                return sCustomItalic != null ? sCustomItalic : sCustomRegular;
            case Typeface.BOLD_ITALIC:
                return sCustomBoldItalic != null ? sCustomBoldItalic : (sCustomBold != null ? sCustomBold : sCustomRegular);
            case Typeface.NORMAL:
            default:
                return sCustomRegular;
        }
    }

    public static void applyCustomFont(ClassLoader cl, android.content.Context context) {
        if (sCustomRegular != null) {
            return;
        }

        try {
            android.os.Bundle config = ConfigReader.getConfig(context);
            boolean enabled = config != null && config.getBoolean(ConfigConstants.KEY_SYSTEM_FONT_ENABLED, false);
            if (!enabled) {
                return;
            }

            // Load via ContentProvider FD (SELinux blocks /data/local/tmp in untrusted_app)
            Typeface regular = null;
            if (context != null) {
                regular = buildTypefaceFromProvider(context);
            }

            // Fallback: direct file read (works for system_server / privileged domains only)
            if (regular == null) {
                File fontFile = new File(ConfigConstants.FONT_GLOBAL_PATH);
                if (!fontFile.exists() || !fontFile.canRead() || fontFile.length() < 1024) {
                    String customPath = config != null ? config.getString(ConfigConstants.KEY_SYSTEM_FONT_PATH, null) : null;
                    if (customPath != null) {
                        fontFile = new File(customPath);
                    }
                }
                if (fontFile.exists() && fontFile.canRead()) {
                    try {
                        regular = Typeface.createFromFile(fontFile);
                    } catch (Throwable ignored) {}
                }
            }

            if (regular == null) {
                FileDiag.log(TAG, "Custom font could not be loaded (provider + file both failed)");
                return;
            }

            sCustomRegular = regular;
            sCustomBold = Typeface.create(regular, Typeface.BOLD);
            sCustomItalic = Typeface.create(regular, Typeface.ITALIC);
            sCustomBoldItalic = Typeface.create(regular, Typeface.BOLD_ITALIC);

            // 1. Patch static Map<String, Typeface> sSystemFontMap
            patchSystemFontMap(regular);

            // 2. Patch static Typeface fields: DEFAULT, DEFAULT_BOLD, SANS_SERIF
            setStaticFinalField(Typeface.class, "DEFAULT", regular);
            setStaticFinalField(Typeface.class, "DEFAULT_BOLD", sCustomBold);
            setStaticFinalField(Typeface.class, "SANS_SERIF", regular);

            FileDiag.log(TAG, "Successfully installed custom system font (" + regular + ")");
        } catch (Throwable t) {
            FileDiag.log(TAG, "Error applying custom font: " + t);
            XposedBridge.log(TAG + ": Error applying custom font: " + t);
        }
    }

    /** Loads font bytes through NeOrigin's ContentProvider FD to work across SELinux domains. */
    private static Typeface buildTypefaceFromProvider(android.content.Context context) {
        android.os.ParcelFileDescriptor pfd = null;
        try {
            pfd = context.getContentResolver().openFileDescriptor(ConfigConstants.URI_SYSTEM_FONT, "r");
            if (pfd == null) return null;

            byte[] bytes;
            try (java.io.FileInputStream fis = new java.io.FileInputStream(pfd.getFileDescriptor());
                 java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream()) {
                byte[] buf = new byte[16384];
                int n;
                while ((n = fis.read(buf)) > 0) {
                    bos.write(buf, 0, n);
                }
                bytes = bos.toByteArray();
            }
            if (bytes.length < 1024) return null;

            // API 29+: build a Typeface directly from an in-memory ByteBuffer (no file path needed)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                java.nio.ByteBuffer bb = java.nio.ByteBuffer.allocateDirect(bytes.length);
                bb.put(bytes);
                bb.rewind();
                android.graphics.fonts.Font font = new android.graphics.fonts.Font.Builder(bb).build();
                android.graphics.fonts.FontFamily family =
                        new android.graphics.fonts.FontFamily.Builder(font).build();
                return new Typeface.CustomFallbackBuilder(family).build();
            }

            // Pre-Q fallback: spill to the module's own private cache dir (readable by this process)
            File cache = new File(context.getCacheDir(), "neorigin_font.ttf");
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(cache)) {
                out.write(bytes);
            }
            return Typeface.createFromFile(cache);
        } catch (Throwable t) {
            FileDiag.log(TAG, "Provider font load failed: " + t);
            return null;
        } finally {
            if (pfd != null) {
                try { pfd.close(); } catch (Throwable ignored) {}
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static void patchSystemFontMap(Typeface regular) {
        try {
            Field mapField = null;
            String[] candidateNames = {"sSystemFontMap", "SYSTEM_FONTS_BY_NAME"};
            for (String name : candidateNames) {
                try {
                    Field f = Typeface.class.getDeclaredField(name);
                    f.setAccessible(true);
                    mapField = f;
                    break;
                } catch (Throwable ignored) {}
            }

            if (mapField == null) {
                for (Field f : Typeface.class.getDeclaredFields()) {
                    if (Map.class.isAssignableFrom(f.getType()) && Modifier.isStatic(f.getModifiers())) {
                        f.setAccessible(true);
                        mapField = f;
                        break;
                    }
                }
            }

            if (mapField == null) {
                FileDiag.log(TAG, "sSystemFontMap field not found");
                return;
            }

            Map<String, Typeface> originalMap = (Map<String, Typeface>) mapField.get(null);
            Map<String, Typeface> newMap;
            if (originalMap != null) {
                newMap = new HashMap<>(originalMap);
            } else {
                newMap = new HashMap<>();
            }

            // Target families (Standard Android, Vivo Sans, OriginOS vivo-serif/sans, BBK)
            String[] families = {
                    "sans-serif", "sans-serif-regular", "sans-serif-medium", "sans-serif-black",
                    "sans-serif-condensed", "sans-serif-light", "sans-serif-thin",
                    "roboto", "roboto-regular", "roboto-medium", "roboto-bold",
                    "vivo-sans", "vivo-sans-regular", "vivo-sans-medium", "vivo-sans-bold",
                    "vivo-sans-sc", "vivo-sans-tc", "vivo-sans-en", "vivo-font", "system",
                    "vivo-serif", "vivo-serif-regular", "vivo-serif-medium", "vivo-serif-bold",
                    "vivo-sans-vf", "vivo-title", "vivo-brand", "vivo-body", "vivo-num",
                    "bbk-sans", "bbk-sans-regular", "bbk-sans-medium", "bbk-sans-bold"
            };

            for (String fam : families) {
                if (fam.contains("bold") || fam.contains("black")) {
                    newMap.put(fam, sCustomBold);
                } else if (fam.contains("medium")) {
                    newMap.put(fam, sCustomBold);
                } else {
                    newMap.put(fam, regular);
                }
            }

            // Replace map
            setStaticFinalField(Typeface.class, mapField.getName(), newMap);
            FileDiag.log(TAG, "Patched sSystemFontMap successfully with " + families.length + " family overrides");
        } catch (Throwable t) {
            FileDiag.log(TAG, "Failed patching sSystemFontMap: " + t);
        }
    }

    private static void setStaticFinalField(Class<?> clazz, String fieldName, Object value) {
        try {
            Field field = clazz.getDeclaredField(fieldName);
            field.setAccessible(true);

            Field modifiersField = null;
            try {
                modifiersField = Field.class.getDeclaredField("modifiers");
                modifiersField.setAccessible(true);
                modifiersField.setInt(field, field.getModifiers() & ~Modifier.FINAL);
            } catch (Throwable ignored) {}

            field.set(null, value);
        } catch (Throwable ignored) {}
    }
}
