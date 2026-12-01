package com.nefanizzz.neorigin.xposed.hooks;

import android.app.AndroidAppHelper;
import android.app.Application;
import android.content.ComponentName;
import android.content.Context;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Bundle;
import android.os.SystemClock;
import android.service.notification.NotificationListenerService;

import com.nefanizzz.neorigin.ConfigConstants;
import com.nefanizzz.neorigin.xposed.ConfigReader;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class MusicIslandHook {

    private static final String TAG = "NeOrigin-Island";
    private static final String TARGET_PKG = "com.vivo.musicwidgetmix";

    private static final Set<String> sAllowedPackages = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private static final Set<String> sCustomPackages = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private static final Set<String> sBlacklistedPackages = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private static volatile boolean sIslandEnabled = true;
    private static volatile boolean sAllowAll = true;
    private static volatile boolean sAllowLockscreen = true;
    private static volatile long sLastConfigCheck = 0;
    private static volatile ClassLoader sClassLoader = null;
    private static volatile Class<?> sMainAppClass = null;

    static {
        sAllowedPackages.addAll(ConfigConstants.getDefaultPlayersSet());
    }

    public static void hook(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!TARGET_PKG.equals(lpparam.packageName)) {
            return;
        }

        sClassLoader = lpparam.classLoader;
        sMainAppClass = XposedHelpers.findClassIfExists("com.vivo.musicwidgetmix.MainApplication", lpparam.classLoader);
        reloadConfigIfNeeded(null);

        XposedBridge.log(TAG + ": Initializing Dynamic Island hooks in " + lpparam.packageName);

        hookWhitelistClass(lpparam.classLoader);
        hookAppUtilsClass(lpparam.classLoader);
        hookCommonUtilsClass(lpparam.classLoader);
        hookMusicWidgetMixService(lpparam.classLoader);
        hookMainApplication(lpparam.classLoader);
        hookControllerFactory(lpparam.classLoader);
        hookCorporationMsController(lpparam.classLoader);
        hookIslandNotificationManager(lpparam.classLoader);
        hookMediaSessionManager();
        try {
            MusicCoverFlipHook.hook(lpparam.classLoader);
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": MusicCoverFlipHook failed: " + t);
        }
    }

    private static void hookWhitelistClass(ClassLoader cl) {
        try {
            Class<?> m0Class = XposedHelpers.findClassIfExists("t4.m0", cl);
            if (m0Class == null) return;

            XposedBridge.hookAllConstructors(m0Class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    injectIntoM0Instance(param.thisObject);
                }
            });

            XposedHelpers.findAndHookMethod(m0Class, "b", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    List<?> list = (List<?>) param.getResult();
                    if (list != null) ensureAllPackagesInList((List<String>) list);
                }
            });

            XposedHelpers.findAndHookMethod(m0Class, "c", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    List<?> list = (List<?>) param.getResult();
                    if (list != null) ensureAllPackagesInList((List<String>) list);
                }
            });

            XposedHelpers.findAndHookMethod(m0Class, "d", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    List<?> list = (List<?>) param.getResult();
                    if (list != null) ensureAllPackagesInList((List<String>) list);
                }
            });

            try {
                XposedHelpers.findAndHookMethod(m0Class, "e", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        List<?> list = (List<?>) param.getResult();
                        if (list != null) ensureAllPackagesInList((List<String>) list);
                    }
                });
            } catch (Throwable ignored) {}

            XposedBridge.log(TAG + ": Hooked t4.m0 whitelist");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking t4.m0: " + t);
        }
    }

    private static void injectIntoM0Instance(Object m0Instance) {
        if (m0Instance == null) return;
        String[] fieldNames = {"a", "b", "c", "d", "e", "f", "f17955a", "f17956b", "f17957c", "f17958d"};
        for (String fieldName : fieldNames) {
            try {
                Object val = XposedHelpers.getObjectField(m0Instance, fieldName);
                if (val instanceof List) {
                    ensureAllPackagesInList((List<String>) val);
                }
            } catch (Throwable ignored) {}
        }
    }

    private static void hookAppUtilsClass(ClassLoader cl) {
        try {
            Class<?> dClass = XposedHelpers.findClassIfExists("com.vivo.musicwidgetmix.utils.d", cl);
            if (dClass == null) return;

            // X: Audio track whitelist check
            XposedHelpers.findAndHookMethod(dClass, "X", Context.class, String.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    Context ctx = (Context) param.args[0];
                    String pkg = (String) param.args[1];
                    if (isAllowedMusicPackage(ctx, pkg)) param.setResult(true);
                }
            });

            // Y: resident whitelist check
            XposedHelpers.findAndHookMethod(dClass, "Y", Context.class, String.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    Context ctx = (Context) param.args[0];
                    String pkg = (String) param.args[1];
                    if (isAllowedMusicPackage(ctx, pkg)) param.setResult(true);
                }
            });

            // U: cooperation music check
            XposedHelpers.findAndHookMethod(dClass, "U", Context.class, String.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    Context ctx = (Context) param.args[0];
                    String pkg = (String) param.args[1];
                    if (isAllowedMusicPackage(ctx, pkg)) param.setResult(true);
                }
            });

            // d: version compatibility check (critical: if false, i0 aborts controller)
            XposedHelpers.findAndHookMethod(dClass, "d", Context.class, String.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    Context ctx = (Context) param.args[0];
                    String pkg = (String) param.args[1];
                    if (isAllowedMusicPackage(ctx, pkg)) param.setResult(true);
                }
            });

            // O: currentAppPlayState
            XposedHelpers.findAndHookMethod(dClass, "O", Context.class, String.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    Context ctx = (Context) param.args[0];
                    String pkg = (String) param.args[1];
                    if (isAllowedMusicPackage(ctx, pkg)) {
                        int state = (Integer) param.getResult();
                        if (state < 2) {
                            MediaController mc = findMediaControllerForPackage(ctx, pkg);
                            if (mc != null && mc.getPlaybackState() != null) {
                                int s = mc.getPlaybackState().getState();
                                if (s == PlaybackState.STATE_PLAYING || s == PlaybackState.STATE_BUFFERING) {
                                    param.setResult(3);
                                }
                            }
                        }
                    }
                }
            });

            // b0: Lock screen support check (CRITICAL for lock screen music widget!)
            XposedHelpers.findAndHookMethod(dClass, "b0", Context.class, String.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    if (sAllowLockscreen) {
                        Context ctx = (Context) param.args[0];
                        String pkg = (String) param.args[1];
                        if (isAllowedMusicPackage(ctx, pkg)) param.setResult(true);
                    }
                }
            });

            // g0: Video/external media app check (CRITICAL for YouTube, video players, and third-party media!)
            XposedHelpers.findAndHookMethod(dClass, "g0", String.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    String pkg = (String) param.args[0];
                    if (isAllowedMusicPackage(null, pkg)) param.setResult(true);
                }
            });

            // r: Island settings app list
            XposedHelpers.findAndHookMethod(dClass, "r", Context.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    List<?> list = (List<?>) param.getResult();
                    if (list != null) ensureAllPackagesInList((List<String>) list);
                }
            });

            // G: Lock screen support list
            XposedHelpers.findAndHookMethod(dClass, "G", Context.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    if (sAllowLockscreen) {
                        List<?> list = (List<?>) param.getResult();
                        if (list != null) ensureAllPackagesInList((List<String>) list);
                    }
                }
            });

            // F: Lock screen filtered whitelist
            try {
                XposedHelpers.findAndHookMethod(dClass, "F", Context.class, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        if (sAllowLockscreen) {
                            List<?> list = (List<?>) param.getResult();
                            if (list != null) ensureAllPackagesInList((List<String>) list);
                        }
                    }
                });
            } catch (Throwable ignored) {}

            // q: Cooperation music app list
            try {
                XposedHelpers.findAndHookMethod(dClass, "q", Context.class, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        List<?> list = (List<?>) param.getResult();
                        if (list != null) ensureAllPackagesInList((List<String>) list);
                    }
                });
            } catch (Throwable ignored) {}

            // v: Installed and supported packages
            try {
                XposedHelpers.findAndHookMethod(dClass, "v", Context.class, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        List<?> list = (List<?>) param.getResult();
                        if (list != null) ensureAllPackagesInList((List<String>) list);
                    }
                });
            } catch (Throwable ignored) {}

            // w: Installed music packages
            try {
                XposedHelpers.findAndHookMethod(dClass, "w", Context.class, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        List<?> list = (List<?>) param.getResult();
                        if (list != null) ensureAllPackagesInList((List<String>) list);
                    }
                });
            } catch (Throwable ignored) {}

            XposedBridge.log(TAG + ": Hooked com.vivo.musicwidgetmix.utils.d");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking utils.d: " + t);
        }
    }

    private static void hookCommonUtilsClass(ClassLoader cl) {
        try {
            Class<?> uClass = XposedHelpers.findClassIfExists("com.vivo.musicwidgetmix.utils.u", cl);
            if (uClass == null) return;

            // c: MediaController c(context, pkg)
            XposedHelpers.findAndHookMethod(uClass, "c", Context.class, String.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    Context ctx = (Context) param.args[0];
                    String pkg = (String) param.args[1];
                    if (pkg == null) return;

                    Object existing = param.getResult();
                    if (existing == null || isAllowedMusicPackage(ctx, pkg)) {
                        MediaController mc = findMediaControllerForPackage(ctx, pkg);
                        if (mc != null) {
                            param.setResult(mc);
                        }
                    }
                }
            });

            // d: getMediaSessionPlayState
            XposedHelpers.findAndHookMethod(uClass, "d", Context.class, String.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    Context ctx = (Context) param.args[0];
                    String pkg = (String) param.args[1];
                    if (isAllowedMusicPackage(ctx, pkg)) {
                        int state = (Integer) param.getResult();
                        if (state == 0) {
                            MediaController mc = findMediaControllerForPackage(ctx, pkg);
                            if (mc != null && mc.getPlaybackState() != null) {
                                int s = mc.getPlaybackState().getState();
                                if (s == PlaybackState.STATE_PLAYING || s == PlaybackState.STATE_BUFFERING) {
                                    param.setResult(3);
                                }
                            }
                        }
                    }
                }
            });

            XposedBridge.log(TAG + ": Hooked com.vivo.musicwidgetmix.utils.u");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking utils.u: " + t);
        }
    }

    private static void hookMusicWidgetMixService(ClassLoader cl) {
        try {
            Class<?> serviceClass = XposedHelpers.findClassIfExists("com.vivo.musicwidgetmix.service.MusicWidgetMixService", cl);
            if (serviceClass == null) return;

            // i0: version unsupported check -> force return false
            XposedHelpers.findAndHookMethod(serviceClass, "i0", String.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    String pkg = (String) param.args[0];
                    if (isAllowedMusicPackage(null, pkg)) {
                        param.setResult(false);
                    }
                }
            });

            // h1: switchMusicController -> ensure playState >= 2 if playing
            XposedHelpers.findAndHookMethod(serviceClass, "h1", int.class, String.class, int.class, String.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    String pkg = (String) param.args[1];
                    int thirdPlayState = (Integer) param.args[2];
                    if (isAllowedMusicPackage(null, pkg) && thirdPlayState < 2) {
                        MediaController mc = findMediaControllerForPackage(null, pkg);
                        if (mc != null && mc.getPlaybackState() != null) {
                            int s = mc.getPlaybackState().getState();
                            if (s == PlaybackState.STATE_PLAYING || s == PlaybackState.STATE_BUFFERING) {
                                param.args[2] = 3;
                            }
                        }
                    }
                }
            });

            XposedBridge.log(TAG + ": Hooked MusicWidgetMixService");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking MusicWidgetMixService: " + t);
        }
    }

    private static void hookMainApplication(ClassLoader cl) {
        try {
            Class<?> appClass = XposedHelpers.findClassIfExists("com.vivo.musicwidgetmix.MainApplication", cl);
            if (appClass == null) return;

            XposedHelpers.findAndHookMethod(appClass, "onCreate", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    injectIntoMainApplicationLists(appClass);
                }
            });

            XposedHelpers.findAndHookMethod(appClass, "initWhiteList", List.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    injectIntoMainApplicationLists(appClass);
                }
            });

            XposedBridge.log(TAG + ": Hooked MainApplication");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking MainApplication: " + t);
        }
    }

    private static void injectIntoMainApplicationLists(Class<?> appClass) {
        if (appClass == null) return;
        try {
            // Real DEX field names in VivoMusicWidgetMix MainApplication (and deobfuscated fallbacks):
            // f0: whitelist List (for n0 CorporationMsController)
            // g0: audio track whitelist List
            // h0: resident whitelist List
            // j0: lockscreen whitelist List
            // Note: DO NOT inject into l0 or i0! l0 causes b3.a to instantiate b0 (dummy internal controller)
            // instead of n0 (MediaSession controller).
            String[] listFieldNames = {
                    "f0", "g0", "h0", "j0",
                    "f9357f0", "f9358g0", "f9359h0", "f9361j0"
            };
            for (String fieldName : listFieldNames) {
                try {
                    List<String> list = (List<String>) XposedHelpers.getStaticObjectField(appClass, fieldName);
                    if (list != null) ensureAllPackagesInList(list);
                } catch (Throwable ignored) {}
            }

            // Real DEX map fields:
            // c0: HashMap<String, Boolean> (version/support check in MusicWidgetMixService.i0)
            // k0: HashMap<String, Boolean>
            String[] mapFieldNames = {"c0", "k0", "f9354c0"};
            for (String fieldName : mapFieldNames) {
                try {
                    Map<String, Boolean> map = (Map<String, Boolean>) XposedHelpers.getStaticObjectField(appClass, fieldName);
                    if (map != null) {
                        for (String pkg : sAllowedPackages) {
                            map.put(pkg, Boolean.TRUE);
                        }
                    }
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
    }

    private static void hookControllerFactory(ClassLoader cl) {
        try {
            Class<?> b3Class = XposedHelpers.findClassIfExists("com.vivo.musicwidgetmix.controller.b3", cl);
            Class<?> aVarClass = XposedHelpers.findClassIfExists("com.vivo.musicwidgetmix.controller.a3$a", cl);
            Class<?> appClass = XposedHelpers.findClassIfExists("com.vivo.musicwidgetmix.MainApplication", cl);
            if (b3Class == null) return;

            XC_MethodHook hook = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    Context ctx = (Context) param.args[0];
                    String pkg = (String) param.args[2];
                    if (isAllowedMusicPackage(ctx, pkg) && appClass != null) {
                        String[] listFieldNames = {"f0", "f9357f0"};
                        for (String f : listFieldNames) {
                            try {
                                List<String> list = (List<String>) XposedHelpers.getStaticObjectField(appClass, f);
                                if (list != null && !list.contains(pkg)) {
                                    list.add(pkg);
                                }
                            } catch (Throwable ignored) {}
                        }
                        String[] mapFieldNames = {"c0", "f9354c0"};
                        for (String f : mapFieldNames) {
                            try {
                                Map<String, Boolean> map = (Map<String, Boolean>) XposedHelpers.getStaticObjectField(appClass, f);
                                if (map != null) {
                                    map.put(pkg, Boolean.TRUE);
                                }
                            } catch (Throwable ignored) {}
                        }
                    }
                }

                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    Context ctx = (Context) param.args[0];
                    String pkg = (String) param.args[2];
                    Object result = param.getResult();

                    boolean isN0 = result != null && (result.getClass().getName().contains("n0") ||
                            result.getClass().getName().contains("CorporationMsController"));
                    if (isAllowedMusicPackage(ctx, pkg) && !isN0) {
                        try {
                            Class<?> n0Class = XposedHelpers.findClass("com.vivo.musicwidgetmix.controller.n0", cl);
                            Object n0Instance = XposedHelpers.newInstance(n0Class, ctx, pkg, param.args[3]);
                            param.setResult(n0Instance);
                            XposedBridge.log(TAG + ": Created CorporationMsController (n0) for " + pkg);
                        } catch (Throwable t) {
                            XposedBridge.log(TAG + ": Failed creating n0 for " + pkg + ": " + t);
                        }
                    }
                }
            };

            if (aVarClass != null) {
                XposedHelpers.findAndHookMethod(b3Class, "a", Context.class, int.class, String.class, aVarClass, hook);
            } else {
                XposedBridge.hookAllMethods(b3Class, "a", hook);
            }

            XposedBridge.log(TAG + ": Hooked controller factory b3");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking b3: " + t);
        }
    }

    private static void hookCorporationMsController(ClassLoader cl) {
        try {
            Class<?> n0Class = XposedHelpers.findClassIfExists("com.vivo.musicwidgetmix.controller.n0", cl);
            if (n0Class == null) return;

            XposedHelpers.findAndHookMethod(n0Class, "a", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    Object n0Obj = param.thisObject;
                    MediaController mc = null;
                    try {
                        mc = (MediaController) XposedHelpers.getObjectField(n0Obj, "D");
                    } catch (Throwable ignored) {}

                    String pkg = null;
                    try {
                        pkg = (String) XposedHelpers.getObjectField(n0Obj, "f9576b");
                    } catch (Throwable ignored) {}
                    if (pkg == null) {
                        try {
                            pkg = (String) XposedHelpers.getObjectField(n0Obj, "b");
                        } catch (Throwable ignored) {}
                    }

                    Context ctx = null;
                    try {
                        ctx = (Context) XposedHelpers.getObjectField(n0Obj, "f9597w");
                    } catch (Throwable ignored) {}
                    if (ctx == null) {
                        try {
                            ctx = (Context) XposedHelpers.getObjectField(n0Obj, "w");
                        } catch (Throwable ignored) {}
                    }

                    if (mc == null && pkg != null) {
                        MediaController fallback = findMediaControllerForPackage(ctx, pkg);
                        if (fallback != null) {
                            try {
                                XposedHelpers.setObjectField(n0Obj, "D", fallback);
                            } catch (Throwable ignored) {}

                            MediaController.Callback cb = null;
                            try {
                                cb = (MediaController.Callback) XposedHelpers.getObjectField(n0Obj, "G");
                            } catch (Throwable ignored) {}

                            if (cb != null) {
                                try {
                                    fallback.registerCallback(cb);
                                } catch (Throwable ignored) {}
                            }

                            try {
                                XposedHelpers.callMethod(n0Obj, "d0");
                            } catch (Throwable ignored) {}

                            XposedBridge.log(TAG + ": Injected fallback MediaController for " + pkg);
                        }
                    }
                }
            });

            XposedBridge.log(TAG + ": Hooked CorporationMsController n0");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking n0: " + t);
        }
    }

    private static void hookIslandNotificationManager(ClassLoader cl) {
        try {
            Class<?> eClass = XposedHelpers.findClassIfExists("t4.e", cl);
            if (eClass == null) return;

            XposedHelpers.findAndHookMethod(eClass, "B", String.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    String pkg = (String) param.args[0];
                    if (isAllowedMusicPackage(null, pkg)) {
                        sAllowedPackages.add(pkg);
                        injectPkgIntoVivo(pkg);
                    }
                }
            });

            XposedHelpers.findAndHookMethod(eClass, "v", int.class, int.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    try {
                        String pkg = null;
                        try {
                            pkg = (String) XposedHelpers.getObjectField(param.thisObject, "f17873l");
                        } catch (Throwable ignored) {}
                        if (pkg == null) {
                            try {
                                pkg = (String) XposedHelpers.getObjectField(param.thisObject, "l");
                            } catch (Throwable ignored) {}
                        }
                        if (pkg != null && isAllowedMusicPackage(null, pkg)) {
                            sAllowedPackages.add(pkg);
                            injectPkgIntoVivo(pkg);
                        }
                    } catch (Throwable ignored) {}
                }
            });

            XposedBridge.log(TAG + ": Hooked IslandNotificationManager t4.e");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking t4.e: " + t);
        }
    }

    private static void hookMediaSessionManager() {
        try {
            XposedHelpers.findAndHookMethod(MediaSessionManager.class, "addOnActiveSessionsChangedListener",
                    MediaSessionManager.OnActiveSessionsChangedListener.class, ComponentName.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            param.args[1] = null;
                        }
                    });

            XposedBridge.log(TAG + ": Hooked MediaSessionManager");
        } catch (Throwable ignored) {}
    }

    private static void injectPkgIntoVivo(String pkg) {
        if (pkg == null || pkg.isEmpty()) return;
        makeSureM0Contains(sClassLoader, pkg);
        if (sMainAppClass != null) {
            String[] listFieldNames = {"f0", "g0", "h0", "j0", "f9357f0", "f9358g0", "f9359h0", "f9361j0"};
            for (String f : listFieldNames) {
                try {
                    List<String> list = (List<String>) XposedHelpers.getStaticObjectField(sMainAppClass, f);
                    if (list != null && !list.contains(pkg)) {
                        list.add(pkg);
                    }
                } catch (Throwable ignored) {}
            }
            String[] mapFieldNames = {"c0", "k0", "f9354c0"};
            for (String f : mapFieldNames) {
                try {
                    Map<String, Boolean> map = (Map<String, Boolean>) XposedHelpers.getStaticObjectField(sMainAppClass, f);
                    if (map != null) {
                        map.put(pkg, Boolean.TRUE);
                    }
                } catch (Throwable ignored) {}
            }
        }
    }

    private static void makeSureM0Contains(ClassLoader cl, String pkg) {
        try {
            ClassLoader loader = cl != null ? cl : sClassLoader;
            if (loader == null) return;
            Class<?> m0Class = XposedHelpers.findClassIfExists("t4.m0", loader);
            if (m0Class != null) {
                Object m0Instance = XposedHelpers.callStaticMethod(m0Class, "a");
                if (m0Instance != null) {
                    injectIntoM0Instance(m0Instance);
                    String[] listMethodNames = {"b", "c", "d", "e"};
                    for (String m : listMethodNames) {
                        try {
                            List<String> l = (List<String>) XposedHelpers.callMethod(m0Instance, m);
                            if (l != null && !l.contains(pkg)) l.add(pkg);
                        } catch (Throwable ignored) {}
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    private static boolean isMusicBlacklisted(String pkg, String basePkg) {
        if (sBlacklistedPackages.isEmpty()) return false;
        String lowerPkg = pkg != null ? pkg.toLowerCase(java.util.Locale.ROOT) : "";
        String lowerBase = basePkg != null ? basePkg.toLowerCase(java.util.Locale.ROOT) : "";
        for (String bl : sBlacklistedPackages) {
            if (bl != null && !bl.isEmpty()) {
                if (lowerPkg.equals(bl) || lowerBase.equals(bl) || lowerPkg.contains(bl) || bl.contains(lowerBase)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isAllowedMusicPackage(Context context, String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        String basePkg = pkg.contains(":") ? pkg.substring(0, pkg.indexOf(":")) : pkg;

        reloadConfigIfNeeded(context);

        if (!sIslandEnabled) {
            return false;
        }

        if (isMusicBlacklisted(pkg, basePkg)) {
            return false;
        }

        String lowerPkg = pkg.toLowerCase(java.util.Locale.ROOT);
        String lowerBase = basePkg.toLowerCase(java.util.Locale.ROOT);

        // 1. Priority check: Custom packages added by user (e.g. Poweramp, AIMP, VLC)
        for (String custom : sCustomPackages) {
            if (custom != null && !custom.isEmpty()) {
                String lowerCustom = custom.toLowerCase(java.util.Locale.ROOT);
                if (lowerPkg.equals(lowerCustom) || lowerBase.equals(lowerCustom) ||
                    lowerPkg.contains(lowerCustom) || lowerCustom.contains(lowerBase)) {
                    sAllowedPackages.add(pkg);
                    sAllowedPackages.add(basePkg);
                    injectPkgIntoVivo(pkg);
                    injectPkgIntoVivo(basePkg);
                    return true;
                }
            }
        }

        // 2. Direct check in allowed packages (enabled popular players & defaults)
        for (String allowed : sAllowedPackages) {
            if (allowed != null && !allowed.isEmpty()) {
                String lowerAllowed = allowed.toLowerCase(java.util.Locale.ROOT);
                if (lowerPkg.equals(lowerAllowed) || lowerBase.equals(lowerAllowed) ||
                    lowerPkg.contains(lowerAllowed) || lowerAllowed.contains(lowerBase)) {
                    sAllowedPackages.add(pkg);
                    sAllowedPackages.add(basePkg);
                    injectPkgIntoVivo(pkg);
                    injectPkgIntoVivo(basePkg);
                    return true;
                }
            }
        }

        // 3. If Allow All Players is enabled, auto-allow YouTube / player distributions and active media controllers
        if (sAllowAll) {
            if (lowerPkg.contains("youtube") || lowerBase.contains("youtube") ||
                lowerPkg.contains("morphe") || lowerBase.contains("morphe") ||
                lowerPkg.contains("revanced") || lowerBase.contains("revanced") ||
                lowerPkg.contains("vanced") || lowerBase.contains("vanced") ||
                lowerPkg.contains("music") || lowerBase.contains("music") ||
                lowerPkg.contains("player") || lowerBase.contains("player") ||
                lowerPkg.contains("audio") || lowerBase.contains("audio") ||
                lowerPkg.contains("sound") || lowerBase.contains("sound") ||
                lowerPkg.contains("radio") || lowerBase.contains("radio") ||
                lowerPkg.contains("podcast") || lowerBase.contains("podcast")) {
                sAllowedPackages.add(pkg);
                sAllowedPackages.add(basePkg);
                injectPkgIntoVivo(pkg);
                injectPkgIntoVivo(basePkg);
                return true;
            }

            MediaController mc = findMediaControllerForPackage(context, basePkg);
            if (mc != null) {
                sAllowedPackages.add(pkg);
                sAllowedPackages.add(basePkg);
                injectPkgIntoVivo(pkg);
                injectPkgIntoVivo(basePkg);
                return true;
            }
        }

        return false;
    }

    public static MediaController findMediaControllerForPackage(Context context, String targetPkg) {
        Context ctx = context;
        if (ctx == null) {
            try {
                Application app = AndroidAppHelper.currentApplication();
                if (app != null) ctx = app.getApplicationContext();
            } catch (Throwable ignored) {}
        }
        if (ctx == null) return null;

        try {
            MediaSessionManager msm = (MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
            if (msm == null) return null;

            List<MediaController> controllers = null;
            try {
                controllers = msm.getActiveSessions(new ComponentName(ctx, NotificationListenerService.class));
            } catch (Throwable t) {
                try {
                    controllers = msm.getActiveSessions(null);
                } catch (Throwable ignored) {}
            }
            if (controllers == null || controllers.isEmpty()) {
                try {
                    controllers = msm.getActiveSessions(null);
                } catch (Throwable ignored) {}
            }

            if (controllers == null || controllers.isEmpty()) return null;

            String basePkg = targetPkg != null && targetPkg.contains(":") ?
                    targetPkg.substring(0, targetPkg.indexOf(":")) : targetPkg;

            String lowerTarget = targetPkg != null ? targetPkg.toLowerCase(java.util.Locale.ROOT) : null;
            String lowerBase = basePkg != null ? basePkg.toLowerCase(java.util.Locale.ROOT) : null;

            // 1. Exact match (case-insensitive)
            for (MediaController mc : controllers) {
                if (mc != null && mc.getPackageName() != null && lowerTarget != null) {
                    if (lowerTarget.equalsIgnoreCase(mc.getPackageName())) {
                        return mc;
                    }
                }
            }

            // 2. Base package match
            if (lowerBase != null) {
                for (MediaController mc : controllers) {
                    if (mc != null && mc.getPackageName() != null) {
                        if (lowerBase.equalsIgnoreCase(mc.getPackageName())) {
                            return mc;
                        }
                    }
                }
            }

            // 3. Substring match (e.g. revanced, youtube.music, etc.)
            if (lowerBase != null) {
                for (MediaController mc : controllers) {
                    if (mc != null && mc.getPackageName() != null) {
                        String mcPkg = mc.getPackageName().toLowerCase(java.util.Locale.ROOT);
                        if (mcPkg.contains(lowerBase) || lowerBase.contains(mcPkg)) {
                            return mc;
                        }
                        if (mc.getTag() != null) {
                            String tag = mc.getTag().toLowerCase(java.util.Locale.ROOT);
                            if (tag.contains(lowerBase) || lowerBase.contains(tag)) {
                                return mc;
                            }
                        }
                    }
                }
            }

            // 4. Any controller currently in playing state if that controller or targetPkg is allowed
            for (MediaController mc : controllers) {
                if (mc != null && mc.getPackageName() != null && !isMusicBlacklisted(mc.getPackageName(), mc.getPackageName()) && mc.getPlaybackState() != null) {
                    int state = mc.getPlaybackState().getState();
                    if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING) {
                        if (sAllowAll || isAllowedMusicPackage(ctx, mc.getPackageName()) || (targetPkg != null && isAllowedMusicPackage(ctx, targetPkg))) {
                            return mc;
                        }
                    }
                }
            }

            // 5. If only 1 controller in system
            if (controllers.size() == 1) {
                MediaController single = controllers.get(0);
                if (single != null && single.getPackageName() != null && !isMusicBlacklisted(single.getPackageName(), single.getPackageName())) {
                    if (sAllowAll || isAllowedMusicPackage(ctx, single.getPackageName())) {
                        return single;
                    }
                }
            }
        } catch (Throwable ignored) {}

        return null;
    }

    private static void ensureAllPackagesInList(List<String> list) {
        if (list == null) return;
        for (String pkg : sAllowedPackages) {
            if (!list.contains(pkg)) {
                list.add(pkg);
            }
        }
    }

    private static void reloadConfigIfNeeded(Context context) {
        long now = SystemClock.elapsedRealtime();
        if (now - sLastConfigCheck < 2000) return;
        sLastConfigCheck = now;

        Bundle bundle = ConfigReader.getConfig(context);
        if (bundle != null) {
            sIslandEnabled = bundle.getBoolean(ConfigConstants.KEY_ISLAND_ENABLED, true);
            sAllowAll = bundle.getBoolean(ConfigConstants.KEY_ISLAND_ALLOW_ALL, true);
            sAllowLockscreen = bundle.getBoolean(ConfigConstants.KEY_ISLAND_ALLOW_LOCKSCREEN, true);

            Set<String> newBlacklist = new HashSet<>();
            String blacklist = bundle.getString(ConfigConstants.KEY_ISLAND_MUSIC_BLACKLIST, "");
            if (blacklist != null && !blacklist.trim().isEmpty()) {
                for (String p : blacklist.split("[,;\\s\\n\\r]+")) {
                    String clean = p.trim().replaceAll("^[\"']+|[\"']+$", "").toLowerCase(java.util.Locale.ROOT);
                    if (!clean.isEmpty()) {
                        newBlacklist.add(clean);
                    }
                }
            }

            Set<String> newCustom = new HashSet<>();
            String custom = bundle.getString(ConfigConstants.KEY_ISLAND_CUSTOM_PACKAGES, "");
            if (custom != null && !custom.trim().isEmpty()) {
                for (String p : custom.split("[,;\\s\\n\\r]+")) {
                    String clean = p.trim().replaceAll("^[\"']+|[\"']+$", "");
                    if (!clean.isEmpty()) {
                        newCustom.add(clean);
                    }
                }
            }

            Set<String> newAllowed = new HashSet<>();
            if (sAllowAll) {
                newAllowed.addAll(ConfigConstants.getDefaultPlayersSet());
            }

            ArrayList<String> list = bundle.getStringArrayList(ConfigConstants.KEY_ISLAND_ENABLED_PACKAGES);
            if (list != null) {
                newAllowed.addAll(list);
            }

            newAllowed.addAll(newCustom);

            sBlacklistedPackages.clear();
            sBlacklistedPackages.addAll(newBlacklist);

            sCustomPackages.clear();
            sCustomPackages.addAll(newCustom);

            sAllowedPackages.clear();
            sAllowedPackages.addAll(newAllowed);

            for (String cp : newCustom) {
                injectPkgIntoVivo(cp);
            }
        }
    }
}
