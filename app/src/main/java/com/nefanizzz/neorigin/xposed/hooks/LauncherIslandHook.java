package com.nefanizzz.neorigin.xposed.hooks;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.RectF;
import android.os.Bundle;

import com.nefanizzz.neorigin.ConfigConstants;
import com.nefanizzz.neorigin.xposed.ConfigReader;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Enables exit transition into Dynamic Island for active downloading apps in Vivo Launcher. */
public class LauncherIslandHook {

    private static final String TAG = "NeOrigin-LauncherIsland";
    private static final String ACTION_DOWNLOAD_STATE = "com.nefanizzz.neorigin.ACTION_DOWNLOAD_STATE";

    private static final Set<String> sActiveDownloadingPackages = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private static volatile Context sContext = null;
    private static volatile boolean sReceiverRegistered = false;

    public static void hook(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!"com.bbk.launcher2".equals(lpparam.packageName)) {
            return;
        }

        XposedBridge.log(TAG + ": Hooking BBKLauncher2 for Island Exit Animations");

        // 1. Hook Application to obtain Context and register broadcast receiver
        try {
            XposedHelpers.findAndHookMethod(Application.class, "onCreate", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    sContext = (Context) param.thisObject;
                    registerDownloadReceiver(sContext);
                }
            });
        } catch (Throwable ignored) {}

        // 2. Hook VivoIslandController & VivoIslandController$1
        hookVivoIslandController(lpparam.classLoader);

        // 3. Hook VivoOtherActivityGestureProcessor
        hookGestureProcessor(lpparam.classLoader);
    }

    private static synchronized void registerDownloadReceiver(Context context) {
        if (sReceiverRegistered || context == null) return;
        try {
            IntentFilter filter = new IntentFilter(ACTION_DOWNLOAD_STATE);
            BroadcastReceiver receiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent intent) {
                    if (intent == null) return;
                    String pkg = intent.getStringExtra("package");
                    boolean active = intent.getBooleanExtra("active", false);
                    if (pkg != null) {
                        if (active) {
                            sActiveDownloadingPackages.add(pkg);
                            XposedBridge.log(TAG + ": Download active for " + pkg);
                        } else {
                            sActiveDownloadingPackages.remove(pkg);
                            XposedBridge.log(TAG + ": Download removed for " + pkg);
                        }
                    }
                }
            };
            context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
            sReceiverRegistered = true;
            XposedBridge.log(TAG + ": Successfully registered download state receiver in Launcher!");
        } catch (Throwable t) {
            try {
                // Fallback for older API levels
                IntentFilter filter = new IntentFilter(ACTION_DOWNLOAD_STATE);
                BroadcastReceiver receiver = new BroadcastReceiver() {
                    @Override
                    public void onReceive(Context ctx, Intent intent) {
                        if (intent == null) return;
                        String pkg = intent.getStringExtra("package");
                        boolean active = intent.getBooleanExtra("active", false);
                        if (pkg != null) {
                            if (active) sActiveDownloadingPackages.add(pkg);
                            else sActiveDownloadingPackages.remove(pkg);
                        }
                    }
                };
                context.registerReceiver(receiver, filter);
                sReceiverRegistered = true;
            } catch (Throwable inner) {
                XposedBridge.log(TAG + ": Failed registering receiver: " + inner);
            }
        }
    }

    private static void hookVivoIslandController(ClassLoader cl) {
        try {
            Class<?> controllerCls = XposedHelpers.findClassIfExists(
                    "com.android.quickstep.sysytemui.VivoIslandController", cl);
            if (controllerCls == null) {
                XposedBridge.log(TAG + ": VivoIslandController not found");
                return;
            }

            // Capture context from constructor
            XposedBridge.hookAllConstructors(controllerCls, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    if (param.args != null && param.args.length > 0 && param.args[0] instanceof Context) {
                        sContext = (Context) param.args[0];
                        registerDownloadReceiver(sContext);
                    }
                }
            });

            // Hook checkPackageNameEquity
            XposedBridge.hookAllMethods(controllerCls, "checkPackageNameEquity", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    if (!isExitAnimEnabled()) return;

                    // param.args[0] is array of RemoteAnimationTarget or RemoteAnimationTargetCompat
                    Object targets = param.args != null && param.args.length > 0 ? param.args[0] : null;
                    if (targets != null && isAnyTargetDownloading(targets)) {
                        param.setResult(true);
                        return;
                    }

                    // param.args[1] is target package name if present
                    if (param.args != null && param.args.length > 1 && param.args[1] instanceof String) {
                        String pkg = (String) param.args[1];
                        if (sActiveDownloadingPackages.contains(pkg)) {
                            param.setResult(true);
                        }
                    }
                }
            });

            // Hook inner callback class VivoIslandController$1
            Class<?> innerCls = XposedHelpers.findClassIfExists(
                    "com.android.quickstep.sysytemui.VivoIslandController$1", cl);
            if (innerCls != null) {
                // Hook isIslandAnima
                XposedBridge.hookAllMethods(innerCls, "isIslandAnima", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                        if (!isExitAnimEnabled()) return;

                        if (param.args != null && param.args.length > 0 && param.args[0] instanceof String) {
                            String pkg = (String) param.args[0];
                            if (sActiveDownloadingPackages.contains(pkg)) {
                                ensureCurrentPackageSet(param.thisObject, pkg);
                                param.setResult(true);
                                return;
                            }
                        }

                        // Also check RemoteAnimationTarget arrays in args
                        if (param.args != null) {
                            for (Object arg : param.args) {
                                if (arg != null && arg.getClass().isArray() && isAnyTargetDownloading(arg)) {
                                    param.setResult(true);
                                    return;
                                }
                            }
                        }
                    }
                });

                // Hook isIslandAnima2
                XposedBridge.hookAllMethods(innerCls, "isIslandAnima2", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                        if (!isExitAnimEnabled()) return;

                        if (param.args != null) {
                            for (Object arg : param.args) {
                                if (arg != null && arg.getClass().isArray() && isAnyTargetDownloading(arg)) {
                                    param.setResult(true);
                                    return;
                                }
                            }
                        }
                    }
                });

                // Hook isIslandExist
                XposedBridge.hookAllMethods(innerCls, "isIslandExist", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                        if (isExitAnimEnabled() && !sActiveDownloadingPackages.isEmpty()) {
                            param.setResult(true);
                        }
                    }
                });
            }

            XposedBridge.log(TAG + ": Successfully hooked VivoIslandController!");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking VivoIslandController: " + t);
        }
    }

    private static void hookGestureProcessor(ClassLoader cl) {
        try {
            Class<?> processorCls = XposedHelpers.findClassIfExists(
                    "com.android.quickstep.gesture.otheractivity.VivoOtherActivityGestureProcessor", cl);
            if (processorCls == null) return;

            // Hook methods finishing app swipe to set mIsReturnToIsland
            XposedBridge.hookAllMethods(processorCls, "resetForToHomeFinished", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    checkAndSetReturnToIsland(param.thisObject);
                }
            });

            XposedBridge.hookAllMethods(processorCls, "setSfAppToHomeAnimListener", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    checkAndSetReturnToIsland(param.thisObject);
                }
            });

            XposedBridge.log(TAG + ": Successfully hooked VivoOtherActivityGestureProcessor!");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking VivoOtherActivityGestureProcessor: " + t);
        }
    }

    private static void checkAndSetReturnToIsland(Object processor) {
        if (!isExitAnimEnabled() || sActiveDownloadingPackages.isEmpty() || processor == null) return;
        try {
            // Check current running task / package
            Object taskInfo = XposedHelpers.getObjectField(processor, "mRunningTaskInfo");
            if (taskInfo != null) {
                String pkg = (String) XposedHelpers.getObjectField(taskInfo, "realActivity");
                if (pkg == null) {
                    pkg = (String) XposedHelpers.getObjectField(taskInfo, "baseActivity");
                }
                if (pkg != null) {
                    for (String dlPkg : sActiveDownloadingPackages) {
                        if (pkg.contains(dlPkg)) {
                            XposedHelpers.setBooleanField(processor, "mIsReturnToIsland", true);
                            break;
                        }
                    }
                }
            } else {
                // If any download is active, allow returning to island
                XposedHelpers.setBooleanField(processor, "mIsReturnToIsland", true);
            }
        } catch (Throwable ignored) {}
    }

    private static boolean isAnyTargetDownloading(Object targetArray) {
        if (targetArray == null || !targetArray.getClass().isArray()) return false;
        try {
            int length = java.lang.reflect.Array.getLength(targetArray);
            for (int i = 0; i < length; i++) {
                Object target = java.lang.reflect.Array.get(targetArray, i);
                if (target == null) continue;
                String pkg = null;
                try {
                    pkg = (String) XposedHelpers.getObjectField(target, "packageName");
                } catch (Throwable ignored) {}
                if (pkg == null) {
                    try {
                        Object comp = XposedHelpers.getObjectField(target, "component");
                        if (comp != null) pkg = comp.toString();
                    } catch (Throwable ignored) {}
                }
                if (pkg != null) {
                    for (String dlPkg : sActiveDownloadingPackages) {
                        if (pkg.contains(dlPkg)) return true;
                    }
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }

    private static void ensureCurrentPackageSet(Object innerObj, String pkg) {
        try {
            Object controller = XposedHelpers.getObjectField(innerObj, "this$0");
            if (controller != null) {
                XposedHelpers.setObjectField(controller, "mCurrentPackageName", pkg);
                RectF rect = (RectF) XposedHelpers.getObjectField(controller, "mIslandRectF");
                if (rect == null || rect.isEmpty()) {
                    // Provide standard centered top capsule bounds if not yet calculated
                    RectF defaultRect = new RectF(400f, 30f, 680f, 120f);
                    XposedHelpers.setObjectField(controller, "mIslandRectF", defaultRect);
                }
            }
        } catch (Throwable ignored) {}
    }

    private static boolean isExitAnimEnabled() {
        Bundle config = ConfigReader.getConfig(sContext);
        boolean islandMaster = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_ENABLED, true);
        return islandMaster && (config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_DOWNLOAD_EXIT_ANIM, true));
    }
}
