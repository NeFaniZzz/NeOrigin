package com.nefanizzz.neorigin.xposed.hooks;

import android.app.ActivityManager;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.os.Binder;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.WindowManager;

import com.nefanizzz.neorigin.ConfigConstants;
import com.nefanizzz.neorigin.xposed.ConfigReader;

import java.lang.reflect.Member;
import java.lang.reflect.Method;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Circle to Search (CTS) and Google Assistant / Gemini hooks across system_server, SystemUI, upslide, and Google App. */
public class GoogleSearchHook {

    private static final String TAG = "NeOrigin-GoogleSearch";
    private static final String GOOGLE_PACKAGE = "com.google.android.googlequicksearchbox";
    private static final String ACTION_START_CTS_NEORIGIN = "com.nefanizzz.neorigin.START_CTS";
    private static final String ACTION_START_CTS_LEGACY = "io.github.origincts.START_CTS";

    private static final String STATE_HOLD = "neorigin.cts.hold";
    private static boolean sSystemUiRegistered = false;

    // 1. FRAMEWORK HOOKS (android / system_server)
    public static void hookFramework(XC_LoadPackage.LoadPackageParam lpparam) {
        ClassLoader cl = lpparam.classLoader;
        try {
            // Check config
            Bundle config = ConfigReader.getConfig(null);
            boolean searchMaster = config == null || config.getBoolean(ConfigConstants.KEY_GOOGLE_SEARCH_ENABLED, true);
            if (!searchMaster) return;

            boolean ctsEnabled = config == null || config.getBoolean(ConfigConstants.KEY_GOOGLE_CTS_ENABLED, true);
            boolean homeHoldEnabled = config == null || config.getBoolean(ConfigConstants.KEY_GOOGLE_CTS_HOME_HOLD, true);
            boolean powerAssistantEnabled = config == null || config.getBoolean(ConfigConstants.KEY_GOOGLE_POWER_ASSISTANT, true);

            if (!ctsEnabled && !powerAssistantEnabled) {
                return;
            }

            if (ctsEnabled) {
                installCtsFramework(cl);
            }
            if (homeHoldEnabled) {
                installHomeKeyFramework(cl);
            }
            if (powerAssistantEnabled) {
                installPowerAssistantFramework(cl);
            }

            XposedBridge.log(TAG + ": Framework hooks installed successfully!");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Error installing framework hooks: " + t);
        }
    }

    private static void installCtsFramework(ClassLoader cl) throws Exception {
        // Deoptimize SystemServer.startOtherServices
        try {
            for (Method m : XposedHelpers.findClass("com.android.server.SystemServer", cl).getDeclaredMethods()) {
                if ("startOtherServices".equals(m.getName())) {
                    deoptimize(m);
                }
            }
        } catch (Throwable ignored) {}

        // ContextualSearchManagerService.getContextualSearchPackageName -> return Google
        XposedHelpers.findAndHookMethod(
                "com.android.server.contextualsearch.ContextualSearchManagerService", cl,
                "getContextualSearchPackageName",
                XC_MethodReplacement.returnConstant(GOOGLE_PACKAGE)
        );

        // SystemServer.deviceHasConfigString -> true for config_defaultContextualSearchPackageName
        XposedHelpers.findAndHookMethod(
                "com.android.server.SystemServer", cl,
                "deviceHasConfigString",
                Context.class, Integer.TYPE,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        if (param.hasThrowable()) return;
                        try {
                            Context ctx = (Context) param.args[0];
                            int resId = ctx.getResources().getIdentifier("config_defaultContextualSearchPackageName", "string", "android");
                            if (resId != 0 && resId == ((Integer) param.args[1])) {
                                param.setResult(true);
                            }
                        } catch (Throwable ignored) {}
                    }
                }
        );

        // SystemUiPermission: allow SystemUI without SecurityException
        Class<?> stubClass = XposedHelpers.findClassIfExists("com.android.server.contextualsearch.ContextualSearchManagerService$ContextualSearchManagerStub", cl);
        if (stubClass != null) {
            for (Method m : stubClass.getDeclaredMethods()) {
                if ("startContextualSearch".equals(m.getName()) || "startContextualSearchAsUser".equals(m.getName())) {
                    deoptimize(m);
                }
            }
        }

        XposedHelpers.findAndHookMethod(
                "com.android.server.contextualsearch.ContextualSearchManagerService", cl,
                "enforcePermission",
                String.class,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        if (param.getThrowable() instanceof SecurityException && "startContextualSearch".equals(param.args[0])) {
                            try {
                                Context ctx = (Context) XposedHelpers.callMethod(param.thisObject, "getContext");
                                PackageManager pm = ctx.getPackageManager();
                                String[] pkgs = pm.getPackagesForUid(Binder.getCallingUid());
                                if (pkgs != null) {
                                    for (String pkg : pkgs) {
                                        if ("com.android.systemui".equals(pkg) || "com.nefanizzz.neorigin".equals(pkg)) {
                                            param.setResult(null);
                                            return;
                                        }
                                    }
                                }
                            } catch (Throwable ignored) {}
                        }
                    }
                }
        );

        // Resources.getString -> "com.google.android.googlequicksearchbox" for CTS provider config
        final int ctsResId = Resources.getSystem().getIdentifier("config_defaultContextualSearchPackageName", "string", "android");
        if (ctsResId != 0) {
            XposedHelpers.findAndHookMethod(
                    Resources.class, "getString",
                    Integer.TYPE,
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                            if (param.hasThrowable()) return;
                            if (((Integer) param.args[0]) == ctsResId) {
                                param.setResult(GOOGLE_PACKAGE);
                            }
                        }
                    }
            );
        }

        // Android 16 (SDK 36) MediaProjection overlay deoptimization
        if (Build.VERSION.SDK_INT >= 36) {
            try {
                Class<?> mpClass = XposedHelpers.findClassIfExists("com.android.server.media.projection.MediaProjectionManagerService$MediaProjection", cl);
                if (mpClass != null) {
                    for (Method m : mpClass.getDeclaredMethods()) {
                        if (m.getName().contains("setRecordingOverlay")) {
                            deoptimize(m);
                        }
                    }
                }
            } catch (Throwable ignored) {}
        }
    }

    private static void installHomeKeyFramework(ClassLoader cl) {
        try {
            Class<?> btnHandlerClass = XposedHelpers.findClassIfExists(
                    "com.android.server.policy.PhoneWindowManager$DisplayHomeButtonHandler", cl
            );
            if (btnHandlerClass != null) {
                for (Method m : btnHandlerClass.getDeclaredMethods()) {
                    if (m.getName().contains("handleHomeButton")) {
                        deoptimize(m);
                    }
                }
                XposedHelpers.findAndHookMethod(
                        btnHandlerClass, "handleLongPressOnHome",
                        KeyEvent.class,
                        new XC_MethodHook() {
                            @Override
                            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                                try {
                                    KeyEvent keyEvent = (KeyEvent) param.args[0];
                                    if (keyEvent.getKeyCode() == KeyEvent.KEYCODE_HOME && !keyEvent.isCanceled()
                                            && XposedHelpers.getIntField(param.thisObject, "mDisplayId") == 0
                                            && !XposedHelpers.getBooleanField(param.thisObject, "mHomeConsumed")) {
                                        Context ctx = (Context) XposedHelpers.getObjectField(
                                                XposedHelpers.getObjectField(param.thisObject, "this$0"), "mContext"
                                        );
                                        Bundle conf = ConfigReader.getConfig(ctx);
                                        if (conf != null && !conf.getBoolean(ConfigConstants.KEY_GOOGLE_CTS_HOME_HOLD, true)) {
                                            return;
                                        }
                                        if (launchNavigationCts(ctx, cl, 2, () -> {
                                            XposedHelpers.setBooleanField(param.thisObject, "mHomeConsumed", true);
                                            param.setResult(null);
                                        })) {
                                            XposedBridge.log(TAG + ": Home long-press CTS launched from framework");
                                        }
                                    }
                                } catch (Throwable t) {
                                    XposedBridge.log(TAG + ": Home hold framework error: " + t);
                                }
                            }
                        }
                );
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Error installing HomeKey framework hook: " + t);
        }
    }

    private static void installPowerAssistantFramework(ClassLoader cl) {
        try {
            Class<?> policyCls = XposedHelpers.findClassIfExists("com.android.server.policy.VivoInputPolicy", cl);
            Class<?> pwCls = XposedHelpers.findClassIfExists("com.android.server.policy.VivoPhoneWindowManagerImpl", cl);
            if (pwCls != null) {
                try {
                    deoptimize(pwCls.getDeclaredMethod("startJoviVoiceByPowerKey"));
                } catch (Throwable ignored) {}
            }
            if (policyCls != null) {
                XposedHelpers.findAndHookMethod(
                        policyCls, "startJoviVoiceByPowerKey",
                        new XC_MethodHook() {
                            @Override
                            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                                try {
                                    Bundle conf = ConfigReader.getConfig(null);
                                    if (conf != null && !conf.getBoolean(ConfigConstants.KEY_GOOGLE_POWER_ASSISTANT, true)) {
                                        return;
                                    }
                                    if (isPowerAssistantAllowed(param.thisObject, cl) && showGoogleAssistant(cl)) {
                                        XposedHelpers.setBooleanField(param.thisObject, "mPowerKeyHandledByJovi", true);
                                        param.setResult(true);
                                        XposedBridge.log(TAG + ": Power button redirected to Google Assistant / Gemini");
                                    }
                                } catch (Throwable t) {
                                    XposedBridge.log(TAG + ": Power assistant hook error: " + t);
                                }
                            }
                        }
                );
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Error installing power assistant hook: " + t);
        }
    }

    private static boolean isPowerAssistantAllowed(Object obj, ClassLoader cl) {
        try {
            if (!((Boolean) XposedHelpers.callMethod(XposedHelpers.getObjectField(obj, "mPhoneWindowManager"), "isUserSetupComplete"))) {
                return false;
            }
            if (XposedHelpers.getBooleanField(obj, "mIsSupportAiKey")) {
                return false;
            }
            if (XposedHelpers.getBooleanField(obj, "mInUnderWaterCamera")
                    && ((Boolean) XposedHelpers.callMethod(obj, "topActivityIsCamera"))) {
                return false;
            }
            Class<?> localSvcs = XposedHelpers.findClass("com.android.server.LocalServices", cl);
            Object notifSvc = XposedHelpers.callStaticMethod(localSvcs, "getService",
                    XposedHelpers.findClass("com.android.server.notification.NotificationManagerInternal", cl));
            Object powerSvc = XposedHelpers.callStaticMethod(localSvcs, "getService",
                    XposedHelpers.findClass("android.os.PowerManagerInternal", cl));
            if (notifSvc != null && ((Boolean) XposedHelpers.callMethod(notifSvc, "isMeditationMode"))) {
                return false;
            }
            if (powerSvc != null && ((Integer) XposedHelpers.callMethod(powerSvc, "getLastModeStatus")) == 1) {
                return false;
            }
            return true;
        } catch (Throwable t) {
            return true;
        }
    }

    private static boolean showGoogleAssistant(ClassLoader cl) {
        long token = Binder.clearCallingIdentity();
        try {
            IBinder binder = (IBinder) XposedHelpers.callStaticMethod(
                    XposedHelpers.findClass("android.os.ServiceManager", cl),
                    "getService",
                    "voiceinteraction"
            );
            if (binder == null) return false;
            Object voiceService = XposedHelpers.callStaticMethod(
                    XposedHelpers.findClass("com.android.internal.app.IVoiceInteractionManagerService$Stub", cl),
                    "asInterface",
                    binder
            );
            ComponentName comp = (ComponentName) XposedHelpers.callMethod(voiceService, "getActiveServiceComponentName");
            if (comp != null && GOOGLE_PACKAGE.equals(comp.getPackageName())) {
                Bundle args = new Bundle();
                args.putInt("invocation_type", 6);
                args.putLong("invocation_time_ms", SystemClock.elapsedRealtime());
                return (Boolean) XposedHelpers.callMethod(voiceService, "showSessionForActiveService",
                        args, 3, null, null, null);
            }
            XposedBridge.log(TAG + ": Google is not active digital assistant component: " + comp);
            return false;
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": showGoogleAssistant failed: " + t);
            return false;
        } finally {
            Binder.restoreCallingIdentity(token);
        }
    }

    // 2. SYSTEM UI HOOKS (com.android.systemui)
    public static void hookSystemUi(XC_LoadPackage.LoadPackageParam lpparam) {
        ClassLoader cl = lpparam.classLoader;
        try {
            Bundle config = ConfigReader.getConfig(null);
            boolean searchMaster = config == null || config.getBoolean(ConfigConstants.KEY_GOOGLE_SEARCH_ENABLED, true);
            if (!searchMaster) return;

            // Register SystemUI Bridge for CTS broadcast
            Handler mainHandler = new Handler(Looper.getMainLooper());
            Class<?> appClass = XposedHelpers.findClassIfExists("com.android.systemui.SystemUIApplication", cl);
            if (appClass != null) {
                XposedHelpers.findAndHookMethod(appClass, "onCreate", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        Context ctx = (Context) param.thisObject;
                        mainHandler.post(() -> registerSystemUiReceiver(ctx, cl));
                    }
                });
            }
            mainHandler.post(() -> {
                try {
                    Context ctx = (Context) XposedHelpers.callStaticMethod(
                            XposedHelpers.findClass("android.app.ActivityThread", cl), "currentApplication"
                    );
                    if (ctx != null) registerSystemUiReceiver(ctx, cl);
                } catch (Throwable ignored) {}
            });

            // SystemUI Home Key Long Click
            installSystemUiHomeKey(cl);

            XposedBridge.log(TAG + ": SystemUI CTS bridge & Home key installed");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": SystemUI hook error: " + t);
        }
    }

    private static synchronized void registerSystemUiReceiver(Context context, ClassLoader cl) {
        if (sSystemUiRegistered || context == null) return;
        try {
            IntentFilter filter = new IntentFilter();
            filter.addAction(ACTION_START_CTS_NEORIGIN);
            filter.addAction(ACTION_START_CTS_LEGACY);

            context.registerReceiver(new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent intent) {
                    String action = intent.getAction();
                    if (ACTION_START_CTS_NEORIGIN.equals(action) || ACTION_START_CTS_LEGACY.equals(action)) {
                        try {
                            KeyguardManager km = (KeyguardManager) context.getSystemService(KeyguardManager.class);
                            if (km != null && km.isKeyguardLocked()) {
                                setResultCode(0);
                                setResultData("Unlock the screen first.");
                                return;
                            }
                            startCts(cl, 1);
                            setResultCode(-1);
                            setResultData("CTS request sent.");
                            XposedBridge.log(TAG + ": CTS triggered via broadcast in SystemUI");
                        } catch (Throwable t) {
                            setResultCode(0);
                            setResultData("Could not open CTS: " + t.getMessage());
                            XposedBridge.log(TAG + ": Failed starting CTS from broadcast: " + t);
                        }
                    }
                }
            }, filter, Context.RECEIVER_EXPORTED);
            sSystemUiRegistered = true;
            XposedBridge.log(TAG + ": SystemUI CTS broadcast receiver registered");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Error registering SystemUI receiver: " + t);
        }
    }

    private static void installSystemUiHomeKey(ClassLoader cl) {
        try {
            // Android 15 / 16 NavigationBar button hooks
            String keyBtnPath = Build.VERSION.SDK_INT == 35
                    ? "com.android.systemui.navigationbar.buttons.KeyButtonView$1"
                    : "com.android.systemui.navigationbar.views.buttons.KeyButtonView$1";
            Class<?> kbClass = XposedHelpers.findClassIfExists(keyBtnPath, cl);
            if (kbClass != null) {
                XposedHelpers.findAndHookMethod(kbClass, "run", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                        try {
                            View view = (View) XposedHelpers.getObjectField(param.thisObject, "this$0");
                            if (XposedHelpers.getIntField(view, "mCode") == KeyEvent.KEYCODE_HOME
                                    && view.isPressed() && view.getDisplay() != null && view.getDisplay().getDisplayId() == 0) {
                                Bundle conf = ConfigReader.getConfig(view.getContext());
                                if (conf != null && !conf.getBoolean(ConfigConstants.KEY_GOOGLE_CTS_HOME_HOLD, true)) {
                                    return;
                                }
                                if (launchNavigationCts(view.getContext(), cl, 2, () -> {
                                    XposedHelpers.setBooleanField(view, "mLongClicked", true);
                                    XposedHelpers.callMethod(view, "abortCurrentGesture");
                                    param.setResult(null);
                                })) {
                                    view.performHapticFeedback(0);
                                }
                            }
                        } catch (Throwable ignored) {}
                    }
                });
            }

            // NavigationBar.onHomeLongClick
            String navBarPath = Build.VERSION.SDK_INT == 35
                    ? "com.android.systemui.navigationbar.NavigationBar"
                    : "com.android.systemui.navigationbar.views.NavigationBar";
            Class<?> navBarClass = XposedHelpers.findClassIfExists(navBarPath, cl);
            if (navBarClass != null) {
                XposedHelpers.findAndHookMethod(navBarClass, "onHomeLongClick", View.class, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                        try {
                            View view = (View) param.args[0];
                            if (view != null && view.getDisplay() != null && view.getDisplay().getDisplayId() == 0
                                    && !XposedHelpers.getBooleanField(param.thisObject, "mScreenPinningActive")) {
                                Bundle conf = ConfigReader.getConfig(view.getContext());
                                if (conf != null && !conf.getBoolean(ConfigConstants.KEY_GOOGLE_CTS_HOME_HOLD, true)) {
                                    return;
                                }
                                if (launchNavigationCts(view.getContext(), cl, 2, () -> {
                                    param.setResult(true);
                                    Object v = XposedHelpers.getObjectField(param.thisObject, "mView");
                                    if (v != null) XposedHelpers.callMethod(v, "abortCurrentGesture");
                                })) {
                                    view.performHapticFeedback(0);
                                }
                            }
                        } catch (Throwable ignored) {}
                    }
                });
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": SystemUI HomeKey install error: " + t);
        }
    }

    // 3. VIVO BOTTOM GESTURE BAR HOOK (com.vivo.upslide)
    public static void hookVivoUpslide(XC_LoadPackage.LoadPackageParam lpparam) {
        ClassLoader cl = lpparam.classLoader;
        try {
            Bundle config = ConfigReader.getConfig(null);
            boolean searchMaster = config == null || config.getBoolean(ConfigConstants.KEY_GOOGLE_SEARCH_ENABLED, true);
            if (!searchMaster) return;

            Class<?> barClass = XposedHelpers.findClassIfExists(
                    "com.vivo.upslide.navigation.sideslide.view.SideSlideGestureBar", cl
            );
            if (barClass == null) return;

            final Method onTouchEventMethod = barClass.getDeclaredMethod("onTouchEvent", MotionEvent.class);
            XposedBridge.hookMethod(onTouchEventMethod, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    try {
                        View view = (View) param.thisObject;
                        ViewGroup.LayoutParams lp = view.getLayoutParams();
                        if (lp instanceof WindowManager.LayoutParams
                                && "SideSlideGestureBar-Bottom".contentEquals(((WindowManager.LayoutParams) lp).getTitle())) {
                            HoldHandler hold = (HoldHandler) XposedHelpers.getAdditionalInstanceField(view, STATE_HOLD);
                            if (hold == null) {
                                hold = new HoldHandler(view, cl, onTouchEventMethod);
                                XposedHelpers.setAdditionalInstanceField(view, STATE_HOLD, hold);
                            }
                            if (hold.onTouch((MotionEvent) param.args[0])) {
                                param.setResult(true);
                            }
                        }
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + ": SideSlideGestureBar beforeHook error: " + t);
                    }
                }

                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    MotionEvent ev = (MotionEvent) param.args[0];
                    if (ev.getActionMasked() == MotionEvent.ACTION_UP || ev.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                        HoldHandler hold = (HoldHandler) XposedHelpers.getAdditionalInstanceField(param.thisObject, STATE_HOLD);
                        if (hold != null) hold.clear();
                    }
                }
            });

            XposedBridge.log(TAG + ": Vivo bottom gesture bar CTS hold installed");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Error hooking com.vivo.upslide: " + t);
        }
    }

    // 4. GOOGLE APP LIVE TRANSLATE HOOK (com.google.android.googlequicksearchbox)
    public static void hookGoogleApp(XC_LoadPackage.LoadPackageParam lpparam) {
        ClassLoader cl = lpparam.classLoader;
        try {
            Bundle config = ConfigReader.getConfig(null);
            boolean searchMaster = config == null || config.getBoolean(ConfigConstants.KEY_GOOGLE_SEARCH_ENABLED, true);
            if (!searchMaster) return;

            boolean ctsEnabled = config == null || config.getBoolean(ConfigConstants.KEY_GOOGLE_CTS_ENABLED, true);
            if (!ctsEnabled) return;

            Class<?> pmClass = XposedHelpers.findClassIfExists("android.app.ApplicationPackageManager", cl);
            if (pmClass != null) {
                XC_MethodHook featureHook = new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        if (param.hasThrowable()) return;
                        if ("com.google.android.feature.CONTEXTUAL_SEARCH_LIVE_TRANSLATE".equals(param.args[0])) {
                            param.setResult(true);
                        }
                    }
                };
                XposedHelpers.findAndHookMethod(pmClass, "hasSystemFeature", String.class, featureHook);
                XposedHelpers.findAndHookMethod(pmClass, "hasSystemFeature", String.class, Integer.TYPE, featureHook);
                XposedBridge.log(TAG + ": Unlocked Live Translate in Google App");
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Google App hook error: " + t);
        }
    }

    // HELPER: START CTS & NAVIGATION LAUNCH
    public static void startCts(ClassLoader classLoader, int entrypoint) {
        IBinder iBinder = (IBinder) XposedHelpers.callStaticMethod(
                XposedHelpers.findClass("android.os.ServiceManager", classLoader),
                "getService",
                "contextual_search"
        );
        if (iBinder == null) {
            throw new IllegalStateException("contextual_search service is unavailable");
        }
        Class<?> stubClass = XposedHelpers.findClass("android.app.contextualsearch.IContextualSearchManager$Stub", classLoader);
        Object manager = XposedHelpers.callStaticMethod(stubClass, "asInterface", iBinder);
        int currentUser = (int) XposedHelpers.callStaticMethod(
                XposedHelpers.findClass("android.app.ActivityManager", classLoader),
                "getCurrentUser"
        );
        XposedHelpers.callMethod(manager, "startContextualSearchAsUser", entrypoint, currentUser);
    }

    public static boolean launchNavigationCts(Context context, ClassLoader classLoader, int entrypoint, Runnable onProceed) {
        try {
            KeyguardManager km = (KeyguardManager) context.getSystemService(KeyguardManager.class);
            PowerManager pm = (PowerManager) context.getSystemService(PowerManager.class);
            ActivityManager am = (ActivityManager) context.getSystemService(ActivityManager.class);
            if (km != null && !km.isKeyguardLocked() && pm != null && pm.isInteractive() && am != null && am.getLockTaskModeState() == 0) {
                int currentUser = (int) XposedHelpers.callStaticMethod(
                        XposedHelpers.findClass("android.app.ActivityManager", classLoader),
                        "getCurrentUser"
                );
                int setup = (Integer) XposedHelpers.callStaticMethod(
                        Settings.Secure.class,
                        "getIntForUser",
                        context.getContentResolver(),
                        "user_setup_complete",
                        0,
                        currentUser
                );
                if (setup != 1) return false;

                if (onProceed != null) onProceed.run();
                startCts(classLoader, entrypoint);
                return true;
            }
            return false;
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": launchNavigationCts error: " + t);
            return false;
        }
    }

    private static void deoptimize(Member member) {
        if (member == null) return;
        try {
            Method m = XposedBridge.class.getMethod("deoptimizeMethod", Member.class);
            m.invoke(null, member);
        } catch (Throwable ignored) {}
    }

    // HOLD HANDLER FOR VIVO GESTURE BAR
    private static class HoldHandler implements Runnable, View.OnAttachStateChangeListener {
        private final View view;
        private final ClassLoader loader;
        private final Method touchMethod;
        private final int slop;
        private MotionEvent down;
        private float downX;
        private float downY;
        private boolean claimed = false;
        private boolean active = false;

        HoldHandler(View view, ClassLoader loader, Method touchMethod) {
            this.view = view;
            this.loader = loader;
            this.touchMethod = touchMethod;
            this.slop = ViewConfiguration.get(view.getContext()).getScaledTouchSlop();
            view.addOnAttachStateChangeListener(this);
        }

        boolean onTouch(MotionEvent event) throws Throwable {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                clear();
                this.downX = event.getX();
                this.downY = event.getY();
                // Check if touch is near horizontal center (within 80dp)
                float density = this.view.getResources().getDisplayMetrics().density;
                float halfW = this.view.getWidth() / 2.0f;
                boolean isCenter = event.getPointerCount() == 1
                        && event.getToolType(0) == MotionEvent.TOOL_TYPE_FINGER
                        && Math.abs(this.downX - halfW) <= Math.min(halfW, density * 80.0f);

                if (isCenter) {
                    this.active = true;
                    this.down = MotionEvent.obtain(event);
                    this.view.postDelayed(this, ViewConfiguration.getLongPressTimeout());
                    return true;
                }
                return false;
            } else if (action == MotionEvent.ACTION_MOVE) {
                if (this.active && !this.claimed) {
                    if (event.getPointerCount() != 1
                            || Math.abs(event.getX() - this.downX) > this.slop
                            || Math.abs(event.getY() - this.downY) > this.slop) {
                        clear();
                        replayDown();
                        return false;
                    }
                    return true;
                }
                return this.claimed;
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                boolean wasClaimed = this.claimed;
                clear();
                if (!wasClaimed && this.down != null) {
                    replayDown();
                }
                return wasClaimed;
            }
            return this.claimed;
        }

        private void replayDown() {
            if (this.down != null) {
                try {
                    XposedBridge.invokeOriginalMethod(this.touchMethod, this.view, new Object[]{this.down});
                } catch (Throwable ignored) {}
            }
        }

        @Override
        public void run() {
            if (this.active && !this.claimed) {
                if (!this.view.isAttachedToWindow() || !this.view.isShown()) {
                    clear();
                    return;
                }
                Bundle conf = ConfigReader.getConfig(this.view.getContext());
                if (conf != null && !conf.getBoolean(ConfigConstants.KEY_GOOGLE_CTS_GESTURE_HOLD, true)) {
                    clear();
                    return;
                }
                this.claimed = true;
                if (launchNavigationCts(this.view.getContext(), this.loader, 1, this::cancelVivoRecentsAnimation)) {
                    this.view.performHapticFeedback(0);
                } else {
                    this.claimed = false;
                    replayDown();
                }
            }
        }

        private void cancelVivoRecentsAnimation() {
            try {
                boolean is35 = Build.VERSION.SDK_INT == 35;
                Class<?> helperCls = XposedHelpers.findClass("com.vivo.upslide.dependency.VivoLauncherHelper", this.loader);
                Object helper = XposedHelpers.callStaticMethod(helperCls, is35 ? "getInstance" : "k", this.view.getContext());
                XposedHelpers.callMethod(helper, is35 ? "cancelRecentAnimation" : "j");
                XposedHelpers.callMethod(helper, is35 ? "onSideSlipStatusChanged" : "u", false);
            } catch (Throwable ignored) {}
        }

        void clear() {
            this.view.removeCallbacks(this);
            this.active = false;
            this.claimed = false;
            if (this.down != null) {
                this.down.recycle();
                this.down = null;
            }
        }

        @Override
        public void onViewAttachedToWindow(View v) {}

        @Override
        public void onViewDetachedFromWindow(View v) {
            clear();
        }
    }
}
