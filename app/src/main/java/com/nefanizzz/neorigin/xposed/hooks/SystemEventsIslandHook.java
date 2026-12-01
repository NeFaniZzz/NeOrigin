package com.nefanizzz.neorigin.xposed.hooks;

import android.app.AndroidAppHelper;
import android.app.Application;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.bluetooth.BluetoothA2dp;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothHeadset;
import android.bluetooth.BluetoothProfile;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.Icon;
import android.hardware.camera2.CameraManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import com.nefanizzz.neorigin.ConfigConstants;
import com.nefanizzz.neorigin.xposed.ConfigReader;
import com.nefanizzz.neorigin.xposed.IslandLocale;

import java.lang.reflect.Method;
import java.util.regex.Pattern;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Dynamic Island events: flashlight toggle, charging, Bluetooth TWS popup, privacy, and LSPosed updates. */
public class SystemEventsIslandHook {

    private static final String TAG = "NeOrigin-SystemEventsIsland";

    private static final String CHANNEL_ID = "neorigin_system_island_channel";
    private static final int NOTIF_ID_FLASHLIGHT = 8801;
    private static final int NOTIF_ID_CHARGING = 8802;
    private static final int NOTIF_ID_BLUETOOTH = 8803;

    private static final String ACTION_TOGGLE_FLASHLIGHT = "com.nefanizzz.neorigin.ACTION_TOGGLE_FLASHLIGHT";
    private static final String ACTION_COPY_OTP = "com.nefanizzz.neorigin.ACTION_COPY_OTP";
    private static final String ACTION_SHOW_LSPOSED_ISLAND = "com.nefanizzz.neorigin.ACTION_SHOW_LSPOSED_ISLAND";
    private static final String EXTRA_OTP_CODE = "extra_otp_code";
    private static final String EXTRA_LSPOSED_TEXT = "extra_lsposed_text";
    private static final String EXTRA_LSPOSED_INTENT = "extra_lsposed_intent";
    private static final int NOTIF_ID_LSPOSED = 8804;
    private static final int NOTIF_ID_PRIVACY = 8805;

    private static volatile boolean sPrivacyRegistered = false;
    private static volatile boolean sMicActive = false;
    private static volatile boolean sCamActive = false;

    private static volatile Context sContext = null;
    private static volatile NotificationManager sNotificationManager = null;
    private static volatile Object sFlashlightController = null;
    private static volatile boolean sFlashlightOn = false;
    private static volatile boolean sReceiverRegistered = false;
    private static final Handler sHandler = new Handler(Looper.getMainLooper());

    // Suppress Bluetooth "connected" islands briefly after process start, so a SystemUI /
    // soft-reboot restart doesn't replay bonded/last-active devices as fake connections.
    private static volatile long sBtGraceUntil = 0;

    private static boolean isBtStartupGrace() {
        return android.os.SystemClock.elapsedRealtime() < sBtGraceUntil;
    }

    public static void hook(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!"com.android.systemui".equals(lpparam.packageName) &&
            !"com.vivo.systemuiplugin".equals(lpparam.packageName)) {
            return;
        }

        sBtGraceUntil = android.os.SystemClock.elapsedRealtime() + 10000;

        // 1. Hook Flashlight Controller & Click handlers
        hookFlashlight(lpparam);
        hookIslandClicks(lpparam);

        // 2. Hook Bluetooth Controller directly for instant headphone detection
        hookBluetoothDirectly(lpparam);

        // 3. Initialize SystemUI Context and Receivers
        try {
            XposedHelpers.findAndHookMethod(Application.class, "onCreate", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    Application app = (Application) param.thisObject;
                    initContext(app);
                }
            });
        } catch (Throwable ignored) {}

        // Immediate check if Application already exists
        try {
            Application app = AndroidAppHelper.currentApplication();
            if (app != null) {
                initContext(app);
            }
        } catch (Throwable ignored) {}
    }

    private synchronized static void initContext(Context context) {
        if (sContext != null || context == null) return;
        sContext = context.getApplicationContext();

        sNotificationManager = (NotificationManager) sContext.getSystemService(Context.NOTIFICATION_SERVICE);
        if (sNotificationManager != null) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "Dynamic Island Events", NotificationManager.IMPORTANCE_LOW);
            channel.enableVibration(false);
            channel.setSound(null, null);
            channel.setShowBadge(false);
            sNotificationManager.createNotificationChannel(channel);
        }

        registerReceivers();
        registerPrivacyWatcher();
    }

    private static void registerReceivers() {
        if (sReceiverRegistered || sContext == null) return;
        sReceiverRegistered = true;

        BroadcastReceiver receiver = new BroadcastReceiver() {
            private int mLastPlugged = -1;

            @Override
            public void onReceive(Context context, Intent intent) {
                String action = intent.getAction();
                if (action == null) return;

                Bundle config = ConfigReader.getConfig(context);
                boolean islandMaster = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_ENABLED, true);

                if (ACTION_TOGGLE_FLASHLIGHT.equals(action)) {
                    toggleFlashlightOff();
                } else if (ACTION_SHOW_LSPOSED_ISLAND.equals(action)) {
                    boolean enabled = islandMaster && (config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_LSPOSED_ENABLED, true));
                    if (enabled) {
                        PendingIntent pi = intent.getParcelableExtra(EXTRA_LSPOSED_INTENT);
                        showLsposedIsland(intent.getStringExtra(EXTRA_LSPOSED_TEXT), pi);
                    }
                } else if (ACTION_COPY_OTP.equals(action)) {
                    String code = intent.getStringExtra(EXTRA_OTP_CODE);
                    if (code != null) {
                        copyToClipboard(context, code);
                    }
                } else if (Intent.ACTION_POWER_CONNECTED.equals(action)) {
                    boolean enabled = islandMaster && (config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_CHARGING_ENABLED, true));
                    if (enabled) {
                        showChargingIsland(context, intent);
                    }
                } else if (Intent.ACTION_BATTERY_CHANGED.equals(action)) {
                    int plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
                    if (plugged > 0 && mLastPlugged == 0) {
                        boolean enabled = islandMaster && (config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_CHARGING_ENABLED, true));
                        if (enabled) {
                            showChargingIsland(context, intent);
                        }
                    }
                    mLastPlugged = plugged;
                } else if (BluetoothDevice.ACTION_ACL_CONNECTED.equals(action) ||
                           BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED.equals(action) ||
                           BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED.equals(action) ||
                           "android.bluetooth.adapter.action.CONNECTION_STATE_CHANGED".equals(action) ||
                           "android.bluetooth.device.extra.BATTERY_LEVEL".equals(action) ||
                           "com.android.bluetooth.btservice.action.BATTERY_LEVEL_CHANGED".equals(action) ||
                           "android.bluetooth.headset.action.VENDOR_SPECIFIC_HEADSET_EVENT".equals(action)) {

                    boolean enabled = islandMaster && (config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_BLUETOOTH_ENABLED, true));
                    if (enabled && !isBtStartupGrace()) {
                        int state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1);
                        // Only fire on a REAL connection: an ACL connect, or an explicit
                        // profile STATE_CONNECTED. Never on state == -1 (adapter toggles,
                        // battery/vendor broadcasts and sticky replays carry no EXTRA_STATE).
                        boolean realConnect = BluetoothDevice.ACTION_ACL_CONNECTED.equals(action)
                                || state == BluetoothProfile.STATE_CONNECTED;
                        if (realConnect) {
                            showBluetoothIsland(context, intent);
                        }
                    }
                }
            }
        };

        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_POWER_CONNECTED);
        filter.addAction(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction(BluetoothDevice.ACTION_ACL_CONNECTED);
        filter.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        filter.addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED);
        filter.addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED);
        filter.addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED);
        filter.addAction("android.bluetooth.device.extra.BATTERY_LEVEL");
        filter.addAction("com.android.bluetooth.btservice.action.BATTERY_LEVEL_CHANGED");
        filter.addAction("android.bluetooth.headset.action.VENDOR_SPECIFIC_HEADSET_EVENT");
        filter.addAction(ACTION_TOGGLE_FLASHLIGHT);
        filter.addAction(ACTION_COPY_OTP);
        filter.addAction(ACTION_SHOW_LSPOSED_ISLAND);

        try {
            if (Build.VERSION.SDK_INT >= 33) {
                // Must use Context.RECEIVER_EXPORTED (0x2) on Android 13+ to avoid SecurityException
                sContext.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
            } else {
                sContext.registerReceiver(receiver, filter);
            }
            XposedBridge.log(TAG + ": Successfully registered system event receivers with RECEIVER_EXPORTED");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Error registering broadcast receiver: " + t);
        }
    }

    // 1. FLASHLIGHT CONTROLLER & 1-TAP TOGGLE HOOKS
    private static void hookFlashlight(XC_LoadPackage.LoadPackageParam lpparam) {
        String[] controllerClasses = new String[]{
                "com.vivo.systemuiplugin.android.systemui.statusbar.policy.FlashlightControllerImpl",
                "com.vivo.systemuiplugin.systemui.statusbar.policy.VivoFlashlightControllerImpl",
                "com.android.systemui.statusbar.policy.FlashlightControllerImpl"
        };

        for (String clsName : controllerClasses) {
            Class<?> cls = XposedHelpers.findClassIfExists(clsName, lpparam.classLoader);
            if (cls != null) {
                hookFlashlightClass(cls);
            }
        }

        try {
            XposedHelpers.findAndHookMethod(ClassLoader.class, "loadClass", String.class, boolean.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    String name = (String) param.args[0];
                    if (name != null && name.contains("FlashlightControllerImpl")) {
                        Class<?> cls = (Class<?>) param.getResult();
                        if (cls != null) hookFlashlightClass(cls);
                    }
                }
            });
        } catch (Throwable ignored) {}
    }

    private synchronized static void hookFlashlightClass(Class<?> cls) {
        try {
            XposedBridge.hookAllMethods(cls, "dispatchModeChanged", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    sFlashlightController = param.thisObject;
                    boolean enabled = (boolean) param.args[0];
                    sFlashlightOn = enabled;

                    Context ctx = sContext;
                    if (ctx == null && param.thisObject != null) {
                        try {
                            ctx = (Context) XposedHelpers.getObjectField(param.thisObject, "mContext");
                        } catch (Throwable ignored) {}
                    }
                    if (ctx != null) initContext(ctx);

                    Bundle config = ConfigReader.getConfig(ctx != null ? ctx : sContext);
                    boolean islandMaster = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_ENABLED, true);
                    boolean islandEnabled = islandMaster && (config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_FLASHLIGHT_ENABLED, true));

                    if (enabled && islandEnabled) {
                        showFlashlightIsland();
                    } else {
                        hideFlashlightIsland();
                    }
                }
            });
            XposedBridge.log(TAG + ": Hooked dispatchModeChanged in " + cls.getName());
        } catch (Throwable ignored) {}
    }

    private static void hookIslandClicks(XC_LoadPackage.LoadPackageParam lpparam) {
        ClassLoader cl = lpparam.classLoader;

        // Hook IslandUtils.startPendingIntent
        try {
            Class<?> utilsCls = XposedHelpers.findClassIfExists("com.vivo.island.utils.IslandUtils", cl);
            if (utilsCls != null) {
                XposedHelpers.findAndHookMethod(utilsCls, "startPendingIntent", Context.class, PendingIntent.class, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                        if (sFlashlightOn) {
                            toggleFlashlightOff();
                            param.setResult(null);
                        }
                    }
                });
            }
        } catch (Throwable ignored) {}

        // Hook AtomIslandBaseLinearLayout.performClick
        try {
            Class<?> baseCls = XposedHelpers.findClassIfExists("com.vivo.island.template.AtomIslandBaseLinearLayout", cl);
            if (baseCls != null) {
                XposedHelpers.findAndHookMethod(baseCls, "performClick", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                        if (sFlashlightOn) {
                            toggleFlashlightOff();
                        }
                    }
                });
            }
        } catch (Throwable ignored) {}

        // Hook CapsuleContentView.performClick
        try {
            Class<?> capCls = XposedHelpers.findClassIfExists("com.vivo.island.view.CapsuleContentView", cl);
            if (capCls != null) {
                XposedHelpers.findAndHookMethod(capCls, "performClick", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                        if (sFlashlightOn) {
                            toggleFlashlightOff();
                        }
                    }
                });
            }
        } catch (Throwable ignored) {}
    }

    private static void showFlashlightIsland() {
        if (sNotificationManager == null || sContext == null) return;
        try {
            Icon flashIcon = createColorCircleIcon(0xFFFFCC00, "🔦");

            Intent toggleIntent = new Intent(ACTION_TOGGLE_FLASHLIGHT);
            PendingIntent pi = PendingIntent.getBroadcast(sContext, 100, toggleIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            Bundle leftInfo = new Bundle();
            leftInfo.putParcelable("island.superx.leftInfo.icon", flashIcon);

            Bundle rightInfo = new Bundle();
            rightInfo.putCharSequence("island.superx.rightInfo.content", IslandLocale.getFlashlightIslandContent(sContext));
            rightInfo.putParcelable("island.superx.rightInfo.clickResp", pi);

            Bundle islandBundle = new Bundle();
            islandBundle.putInt("island.superx.leftTemplate", 101);
            islandBundle.putInt("island.superx.rightTemplate", 102);
            islandBundle.putParcelable("island.superx.leftInfo", leftInfo);
            islandBundle.putParcelable("island.superx.rightInfo", rightInfo);
            islandBundle.putParcelable("island.superx.clickResp", pi);
            islandBundle.putInt("island.superx.islandClick", 1);
            islandBundle.putBoolean("island.superx.permanent", true);
            islandBundle.putString("island.superx.business", "FLASHLIGHT");

            Notification.Builder nb = new Notification.Builder(sContext, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
                    .setContentTitle(IslandLocale.getFlashlightTitle(sContext))
                    .setContentText(IslandLocale.getFlashlightDesc(sContext))
                    .setContentIntent(pi)
                    .setOngoing(true);

            Bundle extras = nb.getExtras();
            extras.putParcelable("notification.superx.island", islandBundle);
            extras.putInt("notification.superx.displays", 256 | 16);
            extras.putBoolean("neorigin.synthetic.island", true);

            sNotificationManager.notify("neorigin_island", NOTIF_ID_FLASHLIGHT, nb.build());
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Error showFlashlightIsland: " + t);
        }
    }

    private static void hideFlashlightIsland() {
        if (sNotificationManager != null) {
            try {
                sNotificationManager.cancel("neorigin_island", NOTIF_ID_FLASHLIGHT);
            } catch (Throwable ignored) {}
        }
    }

    // LSPOSED "module installed/updated" -> Dynamic Island

    private static volatile long sLastLsposedTime = 0;
    private static volatile String sLastLsposedText = null;

    /**
     * Runs in system_server (package "android"). Detects notifications posted by the LSPosed
     * manager and forwards a broadcast to SystemUI, which actually renders the island (posting
     * from a system package is what the vivo SuperX island honors).
     */
    public static void hookLsposedFramework(XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            Class<?> nms = XposedHelpers.findClassIfExists(
                    "com.android.server.notification.NotificationManagerService", lpparam.classLoader);
            if (nms == null) return;

            XposedBridge.hookAllMethods(nms, "enqueueNotificationInternal", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        Notification notif = null;
                        for (Object o : param.args) {
                            if (o instanceof Notification) { notif = (Notification) o; break; }
                        }
                        if (notif == null) return;

                        // LSPosed posts under pkg "android" (uid 1000), NOT "org.lsposed.manager",
                        // so match on its notification channel / substName instead of the package.
                        // Channels: lsposed_module_updated (install/not-activated), lsposed_module_scope,
                        // lsposed_status (persistent). Only the module-updated one is interesting.
                        String channel = null;
                        try { channel = notif.getChannelId(); } catch (Throwable ignored) {}
                        String substName = null;
                        try { substName = notif.extras.getString("android.substName"); } catch (Throwable ignored) {}

                        boolean isLsposed = (channel != null && channel.toLowerCase().contains("lsposed"))
                                || "LSPosed".equalsIgnoreCase(substName);
                        if (!isLsposed) return;
                        // Skip the persistent "LSPosed is running" status channel
                        if (channel != null && channel.contains("status")) return;

                        // Ignore persistent/ongoing status notifications to avoid island spam
                        if ((notif.flags & Notification.FLAG_ONGOING_EVENT) != 0) return;

                        CharSequence t = null;
                        CharSequence c = null;
                        try {
                            Bundle ex = notif.extras;
                            t = ex.getCharSequence(Notification.EXTRA_TITLE);
                            c = ex.getCharSequence(Notification.EXTRA_TEXT);
                        } catch (Throwable ignored) {}

                        String moduleName = extractModuleName(t, c);

                        // Dedupe identical events within 3s (NMS can enqueue repeatedly)
                        long now = android.os.SystemClock.elapsedRealtime();
                        if (now - sLastLsposedTime < 3000
                                && moduleName != null && moduleName.equals(sLastLsposedText)) {
                            param.setResult(null); // Cancel duplicate notification
                            return;
                        }
                        sLastLsposedTime = now;
                        sLastLsposedText = moduleName;

                        Context ctx = getFrameworkContext();
                        if (ctx != null) {
                            Bundle config = ConfigReader.getConfig(ctx);
                            boolean islandMaster = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_ENABLED, true);
                            boolean lsposedEnabled = islandMaster && (config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_LSPOSED_ENABLED, true));
                            if (!lsposedEnabled) return;

                            Intent i = new Intent(ACTION_SHOW_LSPOSED_ISLAND);
                            i.putExtra(EXTRA_LSPOSED_TEXT, moduleName);
                            if (notif.contentIntent != null) {
                                i.putExtra(EXTRA_LSPOSED_INTENT, notif.contentIntent);
                            }
                            i.addFlags(Intent.FLAG_RECEIVER_FOREGROUND);
                            ctx.sendBroadcast(i);

                            // Cancel/suppress original LSPosed notification from reaching the notification drawer!
                            param.setResult(null);
                        }
                    } catch (Throwable ignored) {}
                }
            });
            XposedBridge.log(TAG + ": Hooked NMS for LSPosed module notifications");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking NMS: " + t);
        }
    }

    private static String extractModuleName(CharSequence titleCs, CharSequence textCs) {
        String title = titleCs != null ? titleCs.toString().trim() : "";
        String text = textCs != null ? textCs.toString().trim() : "";

        if (title.isEmpty() && text.isEmpty()) return "";

        String candidate = title;
        String lowerTitle = title.toLowerCase();

        // If title is generic, inspect text
        if (lowerTitle.contains("lsposed")
                || lowerTitle.contains("модуль")
                || lowerTitle.contains("module")
                || lowerTitle.contains("mô-đun")
                || lowerTitle.contains("mô đun")
                || lowerTitle.contains("обновлен")
                || lowerTitle.contains("установлен")
                || lowerTitle.contains("активирован")
                || lowerTitle.contains("activated")
                || lowerTitle.contains("kích hoạt")
                || lowerTitle.contains("cài đặt")) {
            if (title.contains(":")) {
                candidate = title.substring(title.indexOf(":") + 1).trim();
            } else if (!text.isEmpty()) {
                candidate = text;
            }
        }

        if (candidate.contains(":")) {
            candidate = candidate.substring(candidate.indexOf(":") + 1).trim();
        }

        String[] stripPhrases = {
                // Russian
                "не активирован", "не активировано", "активируйте", "нажмите для активации",
                "нажмите, чтобы активировать", "модуль xposed", "xposed модуль", "модуль",
                // English
                "tap to activate and configure", "tap to activate",
                "is not activated", "not activated", "xposed module", "module",
                // Vietnamese
                "chưa được kích hoạt", "chưa kích hoạt", "nhấn để kích hoạt và định cấu hình",
                "nhấn để kích hoạt", "mô-đun xposed", "mô đun xposed", "mô-đun", "mô đun", "kích hoạt"
        };
        for (String phrase : stripPhrases) {
            if (candidate.toLowerCase().contains(phrase)) {
                candidate = candidate.replaceAll("(?i)" + Pattern.quote(phrase), "").trim();
            }
        }

        candidate = candidate.replace("«", "").replace("»", "").replace("\"", "").replace("'", "").trim();
        if (candidate.endsWith(".") || candidate.endsWith(":")) {
            candidate = candidate.substring(0, candidate.length() - 1).trim();
        }

        if (candidate.isEmpty()) {
            candidate = !title.isEmpty() ? title : text;
        }

        return candidate;
    }

    private static Context getFrameworkContext() {
        try {
            Class<?> at = XposedHelpers.findClass("android.app.ActivityThread", null);
            Object cur = XposedHelpers.callStaticMethod(at, "currentActivityThread");
            Context c = (Context) XposedHelpers.callMethod(cur, "getSystemContext");
            if (c != null) return c;
        } catch (Throwable ignored) {}
        try {
            return AndroidAppHelper.currentApplication();
        } catch (Throwable ignored) {}
        return null;
    }

    private static void showLsposedIsland(String moduleName, PendingIntent contentIntent) {
        if (sNotificationManager == null || sContext == null) return;
        try {
            Icon icon = createColorCircleIcon(0xFF7E57C2, "🧩");
            String content = IslandLocale.getModuleInstalledText(sContext, moduleName);
            if (content.length() > 28) content = content.substring(0, 27) + "…";

            Bundle leftInfo = new Bundle();
            leftInfo.putParcelable("island.superx.leftInfo.icon", icon);

            Bundle rightInfo = new Bundle();
            rightInfo.putCharSequence("island.superx.rightInfo.content", content);

            Bundle islandBundle = new Bundle();
            islandBundle.putInt("island.superx.leftTemplate", 101);
            islandBundle.putInt("island.superx.rightTemplate", 102);
            islandBundle.putParcelable("island.superx.leftInfo", leftInfo);
            islandBundle.putParcelable("island.superx.rightInfo", rightInfo);
            if (contentIntent != null) {
                islandBundle.putParcelable("island.superx.clickResp", contentIntent);
                islandBundle.putInt("island.superx.islandClick", 1);
            }
            islandBundle.putBoolean("island.superx.permanent", false);
            islandBundle.putInt("island.superx.showTime", 5);
            islandBundle.putString("island.superx.business", "LSPOSED");

            Notification.Builder nb = new Notification.Builder(sContext, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_popup_reminder)
                    .setContentTitle("LSPosed")
                    .setContentText(content)
                    .setAutoCancel(true);
            if (contentIntent != null) {
                nb.setContentIntent(contentIntent);
            }

            Bundle extras = nb.getExtras();
            extras.putParcelable("notification.superx.island", islandBundle);
            // 256 only = Island only! NO 16 for drawer/shade!
            extras.putInt("notification.superx.displays", 256);
            extras.putBoolean("neorigin.synthetic.island", true);

            sNotificationManager.notify("neorigin_island", NOTIF_ID_LSPOSED, nb.build());

            sHandler.postDelayed(() -> {
                try {
                    sNotificationManager.cancel("neorigin_island", NOTIF_ID_LSPOSED);
                } catch (Throwable ignored) {}
            }, 5000);
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Error showLsposedIsland: " + t);
        }
    }

    public static void toggleFlashlightOff() {
        sFlashlightOn = false;

        // 1. Try Controller
        if (sFlashlightController != null) {
            try {
                XposedHelpers.callMethod(sFlashlightController, "setFlashlight", false);
            } catch (Throwable t) {
                XposedBridge.log(TAG + ": Error turning flashlight off via controller: " + t);
            }
        }

        // 2. Fallback to CameraManager directly
        if (sContext != null) {
            try {
                CameraManager cm = (CameraManager) sContext.getSystemService(Context.CAMERA_SERVICE);
                if (cm != null) {
                    for (String id : cm.getCameraIdList()) {
                        try {
                            cm.setTorchMode(id, false);
                        } catch (Throwable ignored) {}
                    }
                }
            } catch (Throwable ignored) {}
        }

        hideFlashlightIsland();

        if (sContext != null) {
            sHandler.post(() -> Toast.makeText(sContext, IslandLocale.getFlashlightOffToast(sContext), Toast.LENGTH_SHORT).show());
        }
    }

    // PRIVACY INDICATORS (microphone / camera) -> Dynamic Island

    private static void registerPrivacyWatcher() {
        if (sPrivacyRegistered || sContext == null) return;
        if (Build.VERSION.SDK_INT < 30) return;
        try {
            final android.app.AppOpsManager aom =
                    (android.app.AppOpsManager) sContext.getSystemService(Context.APP_OPS_SERVICE);
            if (aom == null) return;

            String[] ops = {
                    android.app.AppOpsManager.OPSTR_RECORD_AUDIO,
                    android.app.AppOpsManager.OPSTR_CAMERA,
            };
            aom.startWatchingActive(ops, sContext.getMainExecutor(),
                    new android.app.AppOpsManager.OnOpActiveChangedListener() {
                        @Override
                        public void onOpActiveChanged(String op, int uid, String packageName, boolean active) {
                            try {
                                if (android.app.AppOpsManager.OPSTR_RECORD_AUDIO.equals(op)) sMicActive = active;
                                else if (android.app.AppOpsManager.OPSTR_CAMERA.equals(op)) sCamActive = active;

                                Bundle config = ConfigReader.getConfig(sContext);
                                boolean islandMaster = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_ENABLED, true);
                                boolean enabled = islandMaster && (config == null
                                        || config.getBoolean(ConfigConstants.KEY_ISLAND_PRIVACY_ENABLED, true));
                                if (!enabled) { hidePrivacyIsland(); return; }

                                if (sMicActive || sCamActive) {
                                    showPrivacyIsland(sMicActive, sCamActive);
                                } else {
                                    hidePrivacyIsland();
                                }
                            } catch (Throwable ignored) {}
                        }
                    });
            sPrivacyRegistered = true;
            XposedBridge.log(TAG + ": Privacy appops watcher registered");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed privacy watcher: " + t);
        }
    }

    private static void showPrivacyIsland(boolean mic, boolean cam) {
        if (sNotificationManager == null || sContext == null) return;
        try {
            String emoji;
            String text = IslandLocale.getPrivacyText(sContext, mic, cam);
            if (mic && cam) { emoji = "📷"; }
            else if (cam) { emoji = "📷"; }
            else { emoji = "🎤"; }

            Icon icon = createColorCircleIcon(0xFF34D399, emoji);

            Bundle leftInfo = new Bundle();
            leftInfo.putParcelable("island.superx.leftInfo.icon", icon);

            Bundle rightInfo = new Bundle();
            rightInfo.putCharSequence("island.superx.rightInfo.content", text);

            Bundle islandBundle = new Bundle();
            islandBundle.putInt("island.superx.leftTemplate", 101);
            islandBundle.putInt("island.superx.rightTemplate", 102);
            islandBundle.putParcelable("island.superx.leftInfo", leftInfo);
            islandBundle.putParcelable("island.superx.rightInfo", rightInfo);
            islandBundle.putBoolean("island.superx.permanent", true);
            islandBundle.putString("island.superx.business", "PRIVACY");

            Notification.Builder nb = new Notification.Builder(sContext, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_menu_camera)
                    .setContentTitle("NeOrigin")
                    .setContentText(text)
                    .setOngoing(true);

            Bundle extras = nb.getExtras();
            extras.putParcelable("notification.superx.island", islandBundle);
            extras.putInt("notification.superx.displays", 256 | 16);
            extras.putBoolean("neorigin.synthetic.island", true);

            sNotificationManager.notify("neorigin_island", NOTIF_ID_PRIVACY, nb.build());
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Error showPrivacyIsland: " + t);
        }
    }

    private static void hidePrivacyIsland() {
        if (sNotificationManager != null) {
            try {
                sNotificationManager.cancel("neorigin_island", NOTIF_ID_PRIVACY);
            } catch (Throwable ignored) {}
        }
    }

    // 2. DIRECT BLUETOOTH HOOKS
    private static void hookBluetoothDirectly(XC_LoadPackage.LoadPackageParam lpparam) {
        ClassLoader cl = lpparam.classLoader;

        // 1. Hook BluetoothEventManager (dispatchActiveDeviceChanged / dispatchDeviceAdded)
        try {
            Class<?> managerCls = XposedHelpers.findClassIfExists("com.android.settingslib.bluetooth.BluetoothEventManager", cl);
            if (managerCls != null) {
                XposedBridge.hookAllMethods(managerCls, "dispatchActiveDeviceChanged", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        if (param.args != null && param.args.length > 0 && param.args[0] != null) {
                            handleCachedBluetoothDevice(param.args[0]);
                        }
                    }
                });

                XposedBridge.hookAllMethods(managerCls, "dispatchDeviceAdded", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        if (param.args != null && param.args.length > 0 && param.args[0] != null) {
                            handleCachedBluetoothDevice(param.args[0]);
                        }
                    }
                });
                XposedBridge.log(TAG + ": Hooked BluetoothEventManager successfully");
            }
        } catch (Throwable ignored) {}

        // 2. Hook BluetoothControllerImpl / VivoBluetoothControllerImpl
        String[] btControllers = new String[]{
                "com.android.systemui.statusbar.policy.BluetoothControllerImpl",
                "com.vivo.systemuiplugin.systemui.qs.controllers.impl.VivoBluetoothControllerImpl"
        };

        for (String clsName : btControllers) {
            Class<?> cls = XposedHelpers.findClassIfExists(clsName, cl);
            if (cls != null) {
                try {
                    XposedBridge.hookAllMethods(cls, "onActiveDeviceChanged", new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                            if (param.args != null && param.args.length > 0 && param.args[0] instanceof BluetoothDevice) {
                                BluetoothDevice dev = (BluetoothDevice) param.args[0];
                                handleRawBluetoothDevice(dev);
                            }
                        }
                    });
                } catch (Throwable ignored) {}
            }
        }
    }

    private static void handleCachedBluetoothDevice(Object cachedDev) {
        if (cachedDev == null || sContext == null) return;
        try {
            Bundle config = ConfigReader.getConfig(sContext);
            boolean islandMaster = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_ENABLED, true);
            if (!islandMaster) return;
            boolean enabled = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_BLUETOOTH_ENABLED, true);
            if (!enabled) return;

            String name = (String) XposedHelpers.callMethod(cachedDev, "getName");
            int battery = -1;
            try {
                battery = (int) XposedHelpers.callMethod(cachedDev, "getBatteryLevel");
            } catch (Throwable ignored) {}

            boolean isConnected = false;
            try {
                isConnected = (boolean) XposedHelpers.callMethod(cachedDev, "isConnected");
            } catch (Throwable ignored) {
                isConnected = false;
            }

            if (isConnected && !isBtStartupGrace()) {
                showBluetoothIslandDirect(name, battery);
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Error handleCachedBluetoothDevice: " + t);
        }
    }

    private static void handleRawBluetoothDevice(BluetoothDevice dev) {
        if (dev == null || sContext == null) return;
        try {
            Bundle config = ConfigReader.getConfig(sContext);
            boolean islandMaster = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_ENABLED, true);
            if (!islandMaster) return;
            boolean enabled = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_BLUETOOTH_ENABLED, true);
            if (!enabled || isBtStartupGrace()) return;

            // Only announce an actually-connected device (onActiveDeviceChanged can replay the
            // last active device on SystemUI/soft-reboot even when nothing is connected).
            boolean isConnected = false;
            try {
                Method cm = dev.getClass().getMethod("isConnected");
                Object r = cm.invoke(dev);
                if (r instanceof Boolean) isConnected = (Boolean) r;
            } catch (Throwable ignored) {
                isConnected = false;
            }
            if (!isConnected) return;

            String name = dev.getName();
            int battery = -1;
            try {
                Method m = dev.getClass().getMethod("getBatteryLevel");
                battery = (int) m.invoke(dev);
            } catch (Throwable ignored) {}

            showBluetoothIslandDirect(name, battery);
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Error handleRawBluetoothDevice: " + t);
        }
    }

    // 3. CHARGING & BLUETOOTH DISPLAY
    private static void showChargingIsland(Context ctx, Intent batteryIntent) {
        if (sNotificationManager == null || ctx == null) return;
        try {
            int level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            int percent = (level >= 0 && scale > 0) ? (level * 100 / scale) : 75;

            int status = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            boolean isCharging = (status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL);
            if (!isCharging) return;

            int chargePlug = batteryIntent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1);
            String title;
            int color = Color.parseColor("#00E676"); // Material Green
            if (chargePlug == BatteryManager.BATTERY_PLUGGED_AC) {
                title = "FlashCharge • " + percent + "%";
                color = Color.parseColor("#00E5FF"); // FlashCharge Cyan
            } else if (chargePlug == BatteryManager.BATTERY_PLUGGED_WIRELESS) {
                title = IslandLocale.getChargingWirelessTitle(ctx, percent);
                color = Color.parseColor("#7C4DFF"); // Wireless Purple
            } else {
                title = IslandLocale.getChargingNormalTitle(ctx, percent);
            }

            Icon boltIcon = createColorCircleIcon(color, "⚡");

            Bundle leftInfo = new Bundle();
            leftInfo.putParcelable("island.superx.leftInfo.icon", boltIcon);

            Bundle rightInfo = new Bundle();
            rightInfo.putInt("island.superx.rightInfo.progressValue", percent);
            rightInfo.putString("island.superx.rightInfo.progressContent", percent + "%");
            rightInfo.putInt("island.superx.rightInfo.progressColor", color);
            rightInfo.putInt("island.superx.rightInfo.progressBgColor", Color.parseColor("#33FFFFFF"));
            rightInfo.putInt("island.superx.rightInfo.progressState", 1);

            Bundle islandBundle = new Bundle();
            islandBundle.putInt("island.superx.leftTemplate", 101);
            islandBundle.putInt("island.superx.rightTemplate", 2); // CircleProgressBar!
            islandBundle.putParcelable("island.superx.leftInfo", leftInfo);
            islandBundle.putParcelable("island.superx.rightInfo", rightInfo);
            islandBundle.putBoolean("island.superx.permanent", false);
            islandBundle.putInt("island.superx.showTime", 4);
            islandBundle.putString("island.superx.business", "CHARGING");

            Notification.Builder nb = new Notification.Builder(ctx, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
                    .setContentTitle(title)
                    .setContentText(IslandLocale.getChargingPercentText(ctx, percent));

            Bundle extras = nb.getExtras();
            extras.putParcelable("notification.superx.island", islandBundle);
            extras.putInt("notification.superx.displays", 256 | 16);
            extras.putBoolean("neorigin.synthetic.island", true);

            sNotificationManager.notify("neorigin_island", NOTIF_ID_CHARGING, nb.build());

            // Auto-cancel notification after 4 seconds
            sHandler.postDelayed(() -> {
                try {
                    if (sNotificationManager != null) sNotificationManager.cancel("neorigin_island", NOTIF_ID_CHARGING);
                } catch (Throwable ignored) {}
            }, 4200);

        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Error showChargingIsland: " + t);
        }
    }

    private static void showBluetoothIsland(Context ctx, Intent btIntent) {
        if (sNotificationManager == null || ctx == null) return;
        try {
            BluetoothDevice device = btIntent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
            if (device == null) {
                BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
                if (adapter != null) {
                    for (BluetoothDevice bonded : adapter.getBondedDevices()) {
                        device = bonded;
                        break;
                    }
                }
            }
            if (device == null) return;

            String devName = device.getName();
            int battery = btIntent.getIntExtra("android.bluetooth.device.extra.BATTERY_LEVEL", -1);
            if (battery < 0) {
                try {
                    Method m = device.getClass().getMethod("getBatteryLevel");
                    battery = (int) m.invoke(device);
                } catch (Throwable ignored) {}
            }

            showBluetoothIslandDirect(devName, battery);
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Error showBluetoothIsland: " + t);
        }
    }

    private static void showBluetoothIslandDirect(String devName, int battery) {
        if (sNotificationManager == null || sContext == null) return;
        try {
            if (devName == null || devName.trim().isEmpty()) {
                devName = IslandLocale.getBluetoothDefaultName(sContext);
            } else {
                devName = devName.trim();
                if (devName.length() > 8) {
                    devName = devName.substring(0, 7) + "…";
                }
            }

            String content = (battery >= 0) ? (battery + "%") : "OK";
            int color = Color.parseColor("#2979FF"); // Bluetooth Blue
            Icon icon = createColorCircleIcon(color, "🎧");

            Bundle leftInfo = new Bundle();
            leftInfo.putParcelable("island.superx.leftInfo.icon", icon);

            Bundle rightInfo = new Bundle();
            if (battery >= 0) {
                rightInfo.putCharSequence("island.superx.rightInfo.content", battery + "%");
                rightInfo.putInt("island.superx.rightInfo.color", color);
            } else {
                rightInfo.putCharSequence("island.superx.rightInfo.content", IslandLocale.getBluetoothConnectedText(sContext));
            }

            Bundle islandBundle = new Bundle();
            islandBundle.putInt("island.superx.leftTemplate", 101);
            islandBundle.putInt("island.superx.rightTemplate", 102);
            islandBundle.putParcelable("island.superx.leftInfo", leftInfo);
            islandBundle.putParcelable("island.superx.rightInfo", rightInfo);
            islandBundle.putBoolean("island.superx.permanent", false);
            islandBundle.putInt("island.superx.showTime", 4);
            islandBundle.putString("island.superx.business", "BLUETOOTH");

            Notification.Builder nb = new Notification.Builder(sContext, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
                    .setContentTitle(devName)
                    .setContentText(content);

            Bundle extras = nb.getExtras();
            extras.putParcelable("notification.superx.island", islandBundle);
            extras.putInt("notification.superx.displays", 256 | 16);
            extras.putBoolean("neorigin.synthetic.island", true);

            sNotificationManager.notify("neorigin_island", NOTIF_ID_BLUETOOTH, nb.build());

            sHandler.postDelayed(() -> {
                try {
                    if (sNotificationManager != null) sNotificationManager.cancel("neorigin_island", NOTIF_ID_BLUETOOTH);
                } catch (Throwable ignored) {}
            }, 4200);

        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Error showBluetoothIslandDirect: " + t);
        }
    }

    public static PendingIntent createClipboardCopyIntent(Context ctx, String code) {
        if (ctx == null || code == null) return null;
        try {
            Intent intent = new Intent(ACTION_COPY_OTP);
            intent.putExtra(EXTRA_OTP_CODE, code);
            return PendingIntent.getBroadcast(ctx, code.hashCode(), intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void copyToClipboard(Context ctx, String text) {
        try {
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("OTP Code", text));
                sHandler.post(() -> Toast.makeText(ctx, IslandLocale.getOtpCopiedToast(ctx, text), Toast.LENGTH_SHORT).show());
            }
        } catch (Throwable ignored) {}
    }

    private static Icon createColorCircleIcon(int color, String emoji) {
        try {
            int size = 96;
            Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);

            Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            bgPaint.setColor(color);
            canvas.drawCircle(size / 2f, size / 2f, size / 2f, bgPaint);

            Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            textPaint.setTextSize(48f);
            textPaint.setTextAlign(Paint.Align.CENTER);
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            canvas.drawText(emoji, size / 2f, (size / 2f) - ((fm.top + fm.bottom) / 2f), textPaint);

            return Icon.createWithBitmap(bmp);
        } catch (Throwable t) {
            return null;
        }
    }
}
