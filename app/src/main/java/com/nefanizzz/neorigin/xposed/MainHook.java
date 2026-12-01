package com.nefanizzz.neorigin.xposed;

import com.nefanizzz.neorigin.xposed.hooks.GoogleSearchHook;
import com.nefanizzz.neorigin.xposed.hooks.IslandStyleHook;
import com.nefanizzz.neorigin.xposed.hooks.MusicIslandHook;
import com.nefanizzz.neorigin.xposed.hooks.PowerMenuHook;
import com.nefanizzz.neorigin.xposed.hooks.SuperXNotificationHook;
import com.nefanizzz.neorigin.xposed.hooks.SystemEventsIslandHook;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class MainHook implements IXposedHookLoadPackage {

    private static final String TAG = "NeOrigin";
    public static final String CORE_VERSION = "0.6.6 beta";

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        FileDiag.log("MainHook", "loaded pkg=" + lpparam.packageName + " proc=" + lpparam.processName);

        // Preload config on Application.onCreate
        try {
            XposedHelpers.findAndHookMethod(android.app.Application.class, "onCreate", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        android.app.Application app = (android.app.Application) param.thisObject;
                        if (app != null) {
                            ConfigReader.getConfig(app);
                        }
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable ignored) {}

        // Manager app status hook
        if ("com.nefanizzz.neorigin".equals(lpparam.packageName)) {
            try {
                Class<?> statusClass = XposedHelpers.findClassIfExists("com.nefanizzz.neorigin.ModuleStatus", lpparam.classLoader);
                if (statusClass != null) {
                    XposedHelpers.findAndHookMethod(statusClass, "isCoreActive", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            param.setResult(true);
                        }
                    });

                    try {
                        XposedHelpers.findAndHookMethod(statusClass, "isCoreActive", android.content.Context.class, new XC_MethodHook() {
                            @Override
                            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                                param.setResult(true);
                            }
                        });
                    } catch (Throwable ignored) {}

                    XposedHelpers.findAndHookMethod(statusClass, "isCoreHooked", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            param.setResult(true);
                        }
                    });

                    XposedHelpers.findAndHookMethod(statusClass, "getCoreVersion", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            param.setResult(CORE_VERSION);
                        }
                    });

                    try {
                        XposedHelpers.findAndHookMethod(statusClass, "getCoreVersion", android.content.Context.class, new XC_MethodHook() {
                            @Override
                            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                                param.setResult(CORE_VERSION);
                            }
                        });
                    } catch (Throwable ignored) {}

                    XposedHelpers.findAndHookMethod(statusClass, "getHookedVersion", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            param.setResult(CORE_VERSION);
                        }
                    });

                    XposedBridge.log(TAG + ": Activated NeOrigin manager interface!");
                }
            } catch (Throwable t) {
                XposedBridge.log(TAG + ": Failed hooking NeOrigin status: " + t);
            }
            return;
        }

        // System-wide font hook
        try {
            com.nefanizzz.neorigin.xposed.hooks.SystemFontHook.hook(lpparam);
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": SystemFontHook failed: " + t);
        }

        // system_server hooks
        if ("android".equals(lpparam.packageName) &&
            ("android".equals(lpparam.processName) || "system_server".equals(lpparam.processName))) {
            GoogleSearchHook.hookFramework(lpparam);
            try { SystemEventsIslandHook.hookLsposedFramework(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": hookLsposedFramework failed: " + t); }
            try { com.nefanizzz.neorigin.xposed.hooks.SoftRebootFrameworkHook.hook(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": SoftRebootFrameworkHook failed: " + t); }
            return;
        }

        // SystemUI & Vivo SystemUI Plugin hooks
        if ("com.android.systemui".equals(lpparam.packageName) ||
            "com.vivo.systemuiplugin".equals(lpparam.packageName)) {
            try { PowerMenuHook.hook(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": PowerMenuHook failed: " + t); }
            try { SuperXNotificationHook.hook(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": SuperXNotificationHook failed: " + t); }
            try { IslandStyleHook.hook(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": IslandStyleHook failed: " + t); }
            try { SystemEventsIslandHook.hook(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": SystemEventsIslandHook failed: " + t); }
            try { com.nefanizzz.neorigin.xposed.hooks.DownloadIslandHook.hook(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": DownloadIslandHook failed: " + t); }
            try { com.nefanizzz.neorigin.xposed.hooks.ShadeBlurHook.hook(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": ShadeBlurHook failed: " + t); }
            try { com.nefanizzz.neorigin.xposed.hooks.AodMusicCoverHook.hook(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": AodMusicCoverHook failed: " + t); }
            try { com.nefanizzz.neorigin.xposed.hooks.MusicCoverFlipHook.hook(lpparam.classLoader); } catch (Throwable t) { XposedBridge.log(TAG + ": MusicCoverFlipHook failed: " + t); }
            try { com.nefanizzz.neorigin.xposed.hooks.StatusBarClockHook.hook(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": StatusBarClockHook failed: " + t); }
            if ("com.android.systemui".equals(lpparam.packageName)) {
                try { GoogleSearchHook.hookSystemUi(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": GoogleSearchHook failed: " + t); }
            }
            return;
        }

        // Vivo gesture bar
        if ("com.vivo.upslide".equals(lpparam.packageName)) {
            GoogleSearchHook.hookVivoUpslide(lpparam);
            return;
        }

        if ("com.vivo.card".equals(lpparam.packageName)) {
            return;
        }

        // Google App (CTS Live Translate)
        if ("com.google.android.googlequicksearchbox".equals(lpparam.packageName)) {
            GoogleSearchHook.hookGoogleApp(lpparam);
            return;
        }

        // Vivo Music Widget Mix
        if ("com.vivo.musicwidgetmix".equals(lpparam.packageName)) {
            MusicIslandHook.hook(lpparam);
            return;
        }

        // Settings, Contacts, Dialer, MMS
        if ("com.android.settings".equals(lpparam.packageName) ||
            "com.android.contacts".equals(lpparam.packageName) ||
            "com.vivo.contacts".equals(lpparam.packageName) ||
            "com.android.dialer".equals(lpparam.packageName) ||
            "com.vivo.dialer".equals(lpparam.packageName) ||
            "com.android.incallui".equals(lpparam.packageName) ||
            "com.android.phone".equals(lpparam.packageName) ||
            "com.android.mms".equals(lpparam.packageName) ||
            "com.vivo.mms".equals(lpparam.packageName)) {
            try {
                com.nefanizzz.neorigin.xposed.hooks.AppBackgroundHook.hook(lpparam);
            } catch (Throwable t) {
                XposedBridge.log(TAG + ": AppBackgroundHook failed: " + t);
            }
            if ("com.android.settings".equals(lpparam.packageName)) {
                com.nefanizzz.neorigin.xposed.hooks.AboutPhoneHook.hook(lpparam);
            }
            return;
        }

        // AOD
        if ("com.vivo.aod".equals(lpparam.packageName)) {
            com.nefanizzz.neorigin.xposed.hooks.AodMusicCoverHook.hook(lpparam);
            return;
        }

        // Vivo Launcher
        if ("com.bbk.launcher2".equals(lpparam.packageName)) {
            com.nefanizzz.neorigin.xposed.hooks.LauncherIslandHook.hook(lpparam);
        }
    }
}
