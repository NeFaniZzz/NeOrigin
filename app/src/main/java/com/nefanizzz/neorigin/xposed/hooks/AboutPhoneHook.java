package com.nefanizzz.neorigin.xposed.hooks;

import android.app.AndroidAppHelper;
import android.app.Application;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.widget.TextView;

import com.nefanizzz.neorigin.ConfigConstants;
import com.nefanizzz.neorigin.xposed.ConfigReader;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Custom About Phone banner, device specs, and text replacements in Settings. */
public class AboutPhoneHook {

    private static final String TAG = "NeOrigin-AboutPhone";
    private static volatile int targetIdRom16 = 0;
    private static volatile int targetIdBqd = 0;
    private static volatile int targetIdAppBg = 0;
    private static volatile int targetIdAppBg2 = 0;

    private static final Map<String, String> specFields = new HashMap<>();
    private static final Map<String, String> textReplacements = new HashMap<>();
    private static long lastTextsLoadTime = 0;

    private static boolean isEnabled() {
        try {
            android.os.Bundle bundle = ConfigReader.getConfig(null);
            if (bundle != null) {
                return bundle.getBoolean(ConfigConstants.KEY_ABOUT_PHONE_ENABLED, true);
            }
        } catch (Throwable ignored) {}
        return true;
    }

    public static void hook(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!"com.android.settings".equals(lpparam.packageName)) return;

        ClassLoader cl = lpparam.classLoader;

        // 1. Hook Banner Drawable loading in Settings
        try {
            Class<?> implCls = XposedHelpers.findClass("android.content.res.ResourcesImpl", cl);
            XposedHelpers.findAndHookMethod(implCls, "loadDrawable",
                    Resources.class, TypedValue.class, int.class, int.class, Resources.Theme.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (!isEnabled()) return;
                            try {
                                int id = (Integer) param.args[2];
                                if ((id >>> 24) != 0x7f) return;

                                Resources res = (Resources) param.args[0];
                                if (targetIdRom16 == 0) {
                                    int f1 = res.getIdentifier(ConfigConstants.RES_ABOUT_PHONE_ORIGIN, "drawable", "com.android.settings");
                                    targetIdRom16 = f1 != 0 ? f1 : -1;
                                }
                                if (targetIdBqd == 0) {
                                    int f2 = res.getIdentifier("bqd", "drawable", "com.android.settings");
                                    targetIdBqd = f2 != 0 ? f2 : -1;
                                }

                                if (id == targetIdRom16 || id == targetIdBqd) {
                                    Drawable d = loadBanner(res);
                                    if (d != null) param.setResult(d);
                                    return;
                                }
                            } catch (Throwable ignored) {}
                        }
                    });
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking loadDrawable: " + t);
        }

        // 2. Hook VivoDeviceInfoBaseController in OriginOS 6
        try {
            Class<?> baseCtrlCls = XposedHelpers.findClassIfExists(
                    "com.vivo.settings.aboutphone.deviceinfo.VivoDeviceInfoBaseController", cl);
            if (baseCtrlCls != null) {
                XposedBridge.hookAllMethods(baseCtrlCls, "getSummary", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        if (!isEnabled()) return;
                        loadTextsIfNeeded();
                        String clsName = param.thisObject.getClass().getSimpleName();

                        if (clsName.contains("Cpu") && specFields.containsKey("cpu")) {
                            param.setResult(specFields.get("cpu"));
                            return;
                        }
                        if ((clsName.contains("ProductModel") || clsName.contains("DeviceName")) && specFields.containsKey("device")) {
                            param.setResult(specFields.get("device"));
                            return;
                        }
                        if (clsName.contains("Ram") && specFields.containsKey("ram")) {
                            param.setResult(specFields.get("ram"));
                            return;
                        }
                        if (clsName.contains("Storage") && specFields.containsKey("storage")) {
                            param.setResult(specFields.get("storage"));
                            return;
                        }
                        if (clsName.contains("Battery") && specFields.containsKey("battery")) {
                            param.setResult(specFields.get("battery"));
                            return;
                        }
                        if (clsName.contains("Chip") && specFields.containsKey("chip")) {
                            param.setResult(specFields.get("chip"));
                            return;
                        }

                        // Substring replacement fallback
                        Object res = param.getResult();
                        if (res instanceof String && !textReplacements.isEmpty()) {
                            String str = (String) res;
                            if (textReplacements.containsKey(str)) {
                                param.setResult(textReplacements.get(str));
                                return;
                            }
                            for (Map.Entry<String, String> entry : textReplacements.entrySet()) {
                                if (str.contains(entry.getKey())) {
                                    str = str.replace(entry.getKey(), entry.getValue());
                                }
                            }
                            param.setResult(str);
                        }
                    }
                });
                XposedBridge.log(TAG + ": Hooked VivoDeviceInfoBaseController successfully!");
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking VivoDeviceInfoBaseController: " + t);
        }

        // 3. Hook TextView.setText across Settings
        try {
            XposedHelpers.findAndHookMethod(TextView.class, "setText", CharSequence.class, TextView.BufferType.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (!isEnabled()) return;
                    CharSequence text = (CharSequence) param.args[0];
                    if (text == null || text.length() == 0) return;

                    loadTextsIfNeeded();
                    if (textReplacements.isEmpty() && specFields.isEmpty()) return;

                    String str = text.toString();
                    if (textReplacements.containsKey(str)) {
                        param.args[0] = textReplacements.get(str);
                        return;
                    }

                    boolean changed = false;
                    for (Map.Entry<String, String> entry : textReplacements.entrySet()) {
                        if (entry.getKey().length() > 0 && str.contains(entry.getKey())) {
                            str = str.replace(entry.getKey(), entry.getValue());
                            changed = true;
                        }
                    }
                    if (changed) {
                        param.args[0] = str;
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking TextView.setText: " + t);
        }

        // 4. Hook Jetpack Compose AnnotatedString (OriginOS 6)
        try {
            Class<?> annotatedStringCls = XposedHelpers.findClassIfExists("androidx.compose.ui.text.AnnotatedString", cl);
            if (annotatedStringCls != null) {
                XposedBridge.hookAllConstructors(annotatedStringCls, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                        if (!isEnabled()) return;
                        if (param.args.length > 0 && param.args[0] instanceof String) {
                            String text = (String) param.args[0];
                            if (text == null || text.length() == 0) return;

                            loadTextsIfNeeded();
                            if (textReplacements.isEmpty()) return;

                            if (textReplacements.containsKey(text)) {
                                param.args[0] = textReplacements.get(text);
                                return;
                            }
                            boolean changed = false;
                            for (Map.Entry<String, String> entry : textReplacements.entrySet()) {
                                if (entry.getKey().length() > 0 && text.contains(entry.getKey())) {
                                    text = text.replace(entry.getKey(), entry.getValue());
                                    changed = true;
                                }
                            }
                            if (changed) {
                                param.args[0] = text;
                            }
                        }
                    }
                });
            }
        } catch (Throwable ignored) {}

        // 5. Hook android.os.SystemProperties.get
        try {
            Class<?> sysPropCls = XposedHelpers.findClass("android.os.SystemProperties", cl);
            XposedBridge.hookAllMethods(sysPropCls, "get", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    if (!isEnabled()) return;
                    if (param.args != null && param.args.length > 0 && param.args[0] instanceof String) {
                        String key = (String) param.args[0];
                        loadTextsIfNeeded();
                        if (("ro.product.model".equals(key) || "ro.vivo.market.name".equals(key) ||
                             "ro.vivo.product.model".equals(key) || "ro.product.device".equals(key)) &&
                            specFields.containsKey("device")) {
                            param.setResult(specFields.get("device"));
                        }
                    }
                }
            });
        } catch (Throwable ignored) {}
    }

    private synchronized static void loadTextsIfNeeded() {
        long now = System.currentTimeMillis();
        if (now - lastTextsLoadTime < 3000) return;
        lastTextsLoadTime = now;

        specFields.clear();
        textReplacements.clear();

        if (!isEnabled()) return;

        try {
            Application app = AndroidAppHelper.currentApplication();
            if (app == null) return;

            InputStream is = app.getContentResolver().openInputStream(ConfigConstants.URI_BANNER_TEXTS);
            if (is == null) return;

            BufferedReader reader = new BufferedReader(new InputStreamReader(is, "UTF-8"));
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;

                String[] parts = line.split("==", 2);
                if (parts.length < 2) continue;

                String key = parts[0].trim();
                String val = parts[1].trim();
                if (key.isEmpty() || val.isEmpty()) continue;

                // Handle named spec keys
                if ("device".equalsIgnoreCase(key) || "model".equalsIgnoreCase(key)) {
                    specFields.put("device", val);
                } else if ("cpu".equalsIgnoreCase(key) || "processor".equalsIgnoreCase(key)) {
                    specFields.put("cpu", val);
                } else if ("ram".equalsIgnoreCase(key)) {
                    specFields.put("ram", val);
                } else if ("storage".equalsIgnoreCase(key) || "rom".equalsIgnoreCase(key)) {
                    specFields.put("storage", val);
                } else if ("battery".equalsIgnoreCase(key)) {
                    specFields.put("battery", val);
                } else if ("chip".equalsIgnoreCase(key)) {
                    specFields.put("chip", val);
                } else if (key.startsWith("device_")) {
                    String cleanKey = key.substring(7).trim();
                    specFields.put("device", val);
                    if (!cleanKey.isEmpty()) textReplacements.put(cleanKey, val);
                } else if (key.startsWith("cpu_")) {
                    String cleanKey = key.substring(4).trim();
                    specFields.put("cpu", val);
                    if (!cleanKey.isEmpty()) textReplacements.put(cleanKey, val);
                } else if (key.startsWith("ram_")) {
                    String cleanKey = key.substring(4).trim();
                    specFields.put("ram", val);
                    if (!cleanKey.isEmpty()) textReplacements.put(cleanKey, val);
                } else {
                    textReplacements.put(key, val);
                }
            }
            reader.close();
        } catch (Throwable ignored) {}
    }

    private static Drawable loadBanner(Resources res) {
        try {
            Application app = AndroidAppHelper.currentApplication();
            if (app == null) return null;

            InputStream is = app.getContentResolver().openInputStream(ConfigConstants.URI_BANNER);
            if (is != null) {
                Bitmap bmp = BitmapFactory.decodeStream(is);
                is.close();
                if (bmp != null) {
                    return new BitmapDrawable(res, bmp);
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static Drawable loadCustomAppBg(Resources res) {
        try {
            java.io.File file = new java.io.File("/data/local/tmp/neorigin_app_bg.png");
            if (file.exists() && file.length() > 0) {
                Bitmap bmp = BitmapFactory.decodeFile(file.getAbsolutePath());
                if (bmp != null) {
                    return new BitmapDrawable(res, bmp);
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }
}
