package com.nefanizzz.neorigin.xposed.hooks;

import android.app.AndroidAppHelper;
import android.app.Application;
import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.Icon;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import com.nefanizzz.neorigin.ConfigConstants;
import com.nefanizzz.neorigin.xposed.ConfigReader;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Maps system notifications (downloads, timers, calls, taxi/delivery, OTP) to Dynamic Island. */
public class SuperXNotificationHook {

    private static final String TAG = "NeOrigin-SuperXNotification";

    private static final String CLASS_PLUGIN_NOTIFICATION_LISTENER =
            "com.vivo.systemuiplugin.systemui.statusbar.notification.PluginNotificationListenerImpl";
    private static final String CLASS_SUPERX_CAPSULE_CONTROLLER =
            "com.vivo.systemuiplugin.superx.statusbar.SuperXCapsuleDataController";

    private static volatile Context sContext = null;
    private static volatile ClassLoader sClassLoader = null;
    private static class CallRecord {
        final long startTime;
        volatile long lastSeen;
        CallRecord(long s, long l) { this.startTime = s; this.lastSeen = l; }
    }
    private static final Set<String> sActiveTrackers = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private static final java.util.Map<String, CallRecord> sCallRecords = new ConcurrentHashMap<>();
    private static volatile boolean sListenerHooked = false;
    private static volatile boolean sCapsuleControllerHooked = false;

    public static void hook(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!"com.android.systemui".equals(lpparam.packageName) &&
            !"com.vivo.systemuiplugin".equals(lpparam.packageName)) {
            return;
        }

        sClassLoader = lpparam.classLoader;
        XposedBridge.log(TAG + ": Initializing SuperX Notification hooks in " + lpparam.packageName);

        try {
            Class<?> listenerCls = XposedHelpers.findClassIfExists(CLASS_PLUGIN_NOTIFICATION_LISTENER, lpparam.classLoader);
            if (listenerCls != null) {
                hookPluginNotificationListener(listenerCls);
            }
        } catch (Throwable t) {
            // Process doesn't link NotificationListenerController, safely ignored
        }

        try {
            Class<?> capsuleCls = XposedHelpers.findClassIfExists(CLASS_SUPERX_CAPSULE_CONTROLLER, lpparam.classLoader);
            if (capsuleCls != null) {
                hookSuperXCapsuleController(capsuleCls);
            }
        } catch (Throwable t) {
            // Safely ignored
        }

        try {
            XposedHelpers.findAndHookMethod(ClassLoader.class, "loadClass", String.class, boolean.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    try {
                        String className = (String) param.args[0];
                        if (CLASS_PLUGIN_NOTIFICATION_LISTENER.equals(className)) {
                            Class<?> cls = (Class<?>) param.getResult();
                            if (cls != null) hookPluginNotificationListener(cls);
                        } else if (CLASS_SUPERX_CAPSULE_CONTROLLER.equals(className)) {
                            Class<?> cls = (Class<?>) param.getResult();
                            if (cls != null) hookSuperXCapsuleController(cls);
                        }
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking loadClass: " + t);
        }
    }

    private synchronized static void hookPluginNotificationListener(Class<?> cls) {
        if (sListenerHooked) return;
        sListenerHooked = true;
        sClassLoader = cls.getClassLoader();

        try {
            XposedBridge.hookAllMethods(cls, "onCreate", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    if (param.args != null && param.args.length > 0 && param.args[0] instanceof Context) {
                        sContext = (Context) param.args[0];
                    } else if (param.args != null && param.args.length > 1 && param.args[1] instanceof Context) {
                        sContext = (Context) param.args[1];
                    }
                }
            });

            XposedHelpers.findAndHookMethod(cls, "onNotificationPosted",
                    StatusBarNotification.class, NotificationListenerService.RankingMap.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            StatusBarNotification sbn = (StatusBarNotification) param.args[0];
                            if (sbn != null) {
                                handleNotificationPosted(sbn);
                            }
                        }
                    });

            XposedHelpers.findAndHookMethod(cls, "onNotificationRemoved",
                    StatusBarNotification.class, NotificationListenerService.RankingMap.class, int.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            StatusBarNotification sbn = (StatusBarNotification) param.args[0];
                            if (sbn != null) {
                                String key = sbn.getKey();
                                String pkg = sbn.getPackageName();
                                CallRecord rec = sCallRecords.get(pkg);
                                if (rec != null) {
                                    rec.lastSeen = System.currentTimeMillis();
                                }
                                if (key != null && sActiveTrackers.remove(key)) {
                                    postIslandRemoval(key);
                                }
                            }
                        }
                    });

            XposedBridge.log(TAG + ": Hooked PluginNotificationListenerImpl successfully!");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking PluginNotificationListenerImpl: " + t);
        }
    }

    private synchronized static void hookSuperXCapsuleController(Class<?> cls) {
        if (sCapsuleControllerHooked) return;
        sCapsuleControllerHooked = true;
        sClassLoader = cls.getClassLoader();

        try {
            XposedHelpers.findAndHookMethod(cls, "addAtomIslandElementToShow",
                    StatusBarNotification.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            StatusBarNotification sbn = (StatusBarNotification) param.args[0];
                            if (sbn != null) {
                                handleNotificationPosted(sbn);
                            }
                        }
                    });

            XposedBridge.log(TAG + ": Hooked SuperXCapsuleDataController successfully!");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking SuperXCapsuleDataController: " + t);
        }
    }

    private static void handleNotificationPosted(StatusBarNotification sbn) {
        try {
            if (sbn == null) return;
            Notification notif = sbn.getNotification();
            if (notif == null || notif.extras == null) return;

            String pkg = sbn.getPackageName();
            if (pkg == null || pkg.isEmpty()) return;

            // If genuine OriginOS island already exists, don't overwrite
            if (notif.extras.containsKey("notification.superx.island") &&
                !notif.extras.getBoolean("neorigin.synthetic.island", false)) {
                return;
            }

            // CRITICAL FIX: Skip any music or media playback notification!
            // OriginOS dynamic island already handles music natively via com.vivo.musicwidgetmix
            // (enhanced by MusicIslandHook). If SuperXNotificationHook also creates a synthetic
            // download/status island for a media notification, OriginOS enters STATE_DUAL_CAP
            // (dual capsule mode), displaying a tiny icon capsule + music capsule!
            if (isMediaNotification(sbn, notif)) {
                String key = sbn.getKey();
                if (key != null && sActiveTrackers.remove(key)) {
                    postIslandRemoval(key);
                }
                return;
            }

            Context ctx = getContext();
            Bundle config = ConfigReader.getConfig(ctx);

            boolean islandEnabled = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_ENABLED, true);
            if (!islandEnabled) return;

            Bundle extras = notif.extras;
            String key = sbn.getKey();

            // 1. Try Download Handler
            if (handleDownload(ctx, config, sbn, notif, extras, key)) {
                return;
            }

            // 2. Try Timer / Stopwatch Handler
            if (handleTimer(ctx, config, sbn, notif, extras, key)) {
                return;
            }

            // 3. Try VoIP / Call Handler
            if (handleCall(ctx, config, sbn, notif, extras, key)) {
                return;
            }

            // 4. Try Taxi & Delivery Handler
            if (handleTaxiDelivery(ctx, config, sbn, notif, extras, key)) {
                return;
            }

            // 5. Try SMS OTP Handler
            if (handleSmsOtp(ctx, config, sbn, notif, extras, key)) {
                return;
            }

            // If it was tracked previously and is no longer any of the above, request cleanup
            if (sActiveTrackers.remove(key)) {
                extras.putBoolean("neorigin.synthetic.island", true);
                extras.putInt("notification.superx.displays", 0);
                extras.putParcelable("notification.superx.island", new Bundle());
                postIslandRemoval(key);
            }

        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Error handling notification: " + t);
        }
    }

    private static boolean isMediaNotification(StatusBarNotification sbn, Notification notif) {
        if (sbn == null || notif == null) return false;
        String pkg = sbn.getPackageName();
        if (pkg != null) {
            String lower = pkg.toLowerCase();
            if (lower.equals("com.vivo.musicwidgetmix") ||
                lower.contains("musicwidgetmix") ||
                lower.contains("spotify") ||
                lower.contains("soundcloud") ||
                lower.contains("deezer") ||
                lower.contains("tidal") ||
                lower.contains("poweramp") ||
                lower.contains("aimp") ||
                lower.contains("youtube.music") ||
                lower.contains("youtube") ||
                lower.contains("morphe") ||
                lower.contains("yandex.music") ||
                lower.contains("zvuk") ||
                lower.contains("apple.android.music") ||
                lower.contains("stellio") ||
                lower.contains("musicolet") ||
                lower.contains("retromusic") ||
                lower.contains("vimusic") ||
                lower.contains("blackhole") ||
                lower.contains("innertune") ||
                ConfigConstants.getDefaultPlayersSet().contains(pkg)) {
                return true;
            }

            Context ctx = getContext();
            if (ctx != null) {
                Bundle config = ConfigReader.getConfig(ctx);
                if (config != null) {
                    try {
                        String customStr = config.getString(ConfigConstants.KEY_ISLAND_CUSTOM_PACKAGES);
                        if (customStr != null && !customStr.isEmpty()) {
                            for (String p : customStr.split("[,;\\s\\n\\r]+")) {
                                String clean = p.trim().replaceAll("^[\"']+|[\"']+$", "").toLowerCase(java.util.Locale.ROOT);
                                if (!clean.isEmpty() && (lower.equals(clean) || lower.contains(clean) || clean.contains(lower))) {
                                    return true;
                                }
                            }
                        }
                    } catch (Throwable ignored) {}
                    try {
                        ArrayList<String> enabledList = config.getStringArrayList(ConfigConstants.KEY_ISLAND_ENABLED_PACKAGES);
                        if (enabledList != null && enabledList.contains(pkg)) {
                            return true;
                        }
                    } catch (Throwable ignored) {}
                }
            }
        }

        // Category check
        if (Notification.CATEGORY_TRANSPORT.equals(notif.category)) {
            return true;
        }

        // Extras check for MediaSession and MediaStyle
        if (notif.extras != null) {
            if (notif.extras.containsKey(Notification.EXTRA_MEDIA_SESSION) ||
                notif.extras.containsKey("android.mediaSession")) {
                return true;
            }
            String template = notif.extras.getString(Notification.EXTRA_TEMPLATE, "");
            if (template != null && template.contains("MediaStyle")) {
                return true;
            }
        }

        // Media playback actions check
        if (notif.actions != null && notif.actions.length > 0) {
            for (Notification.Action act : notif.actions) {
                if (act != null && act.title != null) {
                    String title = act.title.toString().toLowerCase();
                    if (title.contains("play") || title.contains("pause") ||
                        title.contains("next") || title.contains("prev") ||
                        title.contains("воспроиз") || title.contains("пауз") ||
                        title.contains("следующ") || title.contains("предыдущ")) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    // 1. DOWNLOAD HANDLER
    private static boolean handleDownload(Context ctx, Bundle config, StatusBarNotification sbn,
                                          Notification notif, Bundle extras, String key) {
        boolean downloadsEnabled = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_DOWNLOADS_ENABLED, true);
        if (!downloadsEnabled) return false;

        String pkg = sbn.getPackageName();
        if (isDownloadBlacklisted(config, pkg)) {
            return false;
        }

        boolean allowAll = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_DOWNLOAD_ALL, true);
        if (!allowAll && !isDownloadPackageAllowed(config, pkg)) {
            return false;
        }

        int max = extras.getInt(Notification.EXTRA_PROGRESS_MAX, -1);
        int progress = extras.getInt(Notification.EXTRA_PROGRESS, -1);
        boolean indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false);
        boolean hasProgress = (max > 0) || indeterminate;

        if (!hasProgress) return false;

        sActiveTrackers.add(key);

        int percent = 0;
        if (max > 0) {
            percent = Math.min(100, Math.max(0, (int) Math.round((progress * 100.0) / max)));
        }

        Icon leftIcon = resolveNotificationIcon(ctx, pkg, notif, extras);

        int progressColor = notif.color;
        if (progressColor == 0 || progressColor == Color.TRANSPARENT) {
            if ("com.android.vending".equals(pkg)) progressColor = Color.parseColor("#01875F");
            else if (pkg.contains("chrome")) progressColor = Color.parseColor("#1A73E8");
            else if (pkg.contains("firefox")) progressColor = Color.parseColor("#FF7139");
            else if (pkg.contains("yandex")) progressColor = Color.parseColor("#FF3333");
            else if (pkg.contains("opera")) progressColor = Color.parseColor("#FF1B2D");
            else if (pkg.contains("telegram")) progressColor = Color.parseColor("#24A1DE");
            else progressColor = Color.parseColor("#2979FF");
        }

        boolean paused = isDownloadPaused(notif, extras);

        Bundle leftInfo = new Bundle();
        leftInfo.putParcelable("island.superx.leftInfo.icon", leftIcon);
        leftInfo.putInt("island.superx.leftInfo.generatingStatus", 0);

        Bundle rightInfo = new Bundle();
        rightInfo.putInt("island.superx.rightInfo.progressValue", percent);
        rightInfo.putString("island.superx.rightInfo.progressContent", indeterminate ? "..." : (percent + "%"));
        rightInfo.putInt("island.superx.rightInfo.progressColor", progressColor);
        rightInfo.putInt("island.superx.rightInfo.progressBgColor", Color.parseColor("#33FFFFFF"));
        rightInfo.putInt("island.superx.rightInfo.progressState", paused ? 2 : 1);

        if (notif.contentIntent != null) {
            rightInfo.putParcelable("island.superx.rightInfo.clickResp", notif.contentIntent);
        }

        Bundle islandBundle = new Bundle();
        islandBundle.putInt("island.superx.leftTemplate", 101);
        islandBundle.putInt("island.superx.rightTemplate", 2);
        islandBundle.putParcelable("island.superx.leftInfo", leftInfo);
        islandBundle.putParcelable("island.superx.rightInfo", rightInfo);

        if (notif.contentIntent != null) {
            islandBundle.putParcelable("island.superx.clickResp", notif.contentIntent);
        }
        islandBundle.putInt("island.superx.islandClick", 1);
        islandBundle.putString("island.superx.business", "DOWNLOAD_PROGRESS");

        if (percent >= 100) {
            rightInfo.putInt("island.superx.rightCommonIconValue", 1);
            islandBundle.putBoolean("island.superx.permanent", false);
            islandBundle.putInt("island.superx.showTime", 3);
            sActiveTrackers.remove(key);
        } else {
            islandBundle.putBoolean("island.superx.permanent", true);
            islandBundle.putBoolean("island.superx.forceShow", true);
        }

        extras.putParcelable("notification.superx.island", islandBundle);
        extras.putInt("notification.superx.displays", 256 | 16);
        extras.putString("notification.superx.scene", "DOWNLOAD");
        extras.putBoolean("neorigin.synthetic.island", true);
        return true;
    }

    // 2. TIMER / STOPWATCH HANDLER
    private static boolean handleTimer(Context ctx, Bundle config, StatusBarNotification sbn,
                                       Notification notif, Bundle extras, String key) {
        boolean enabled = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_TIMERS_ENABLED, true);
        if (!enabled) return false;

        String pkg = sbn.getPackageName();
        boolean isClockPkg = "com.google.android.deskclock".equals(pkg) ||
                             "com.android.bbkclock".equals(pkg) ||
                             "com.sec.android.app.clockpackage".equals(pkg) ||
                             pkg.contains("clock") || pkg.contains("timer");

        boolean isAlarmCategory = Notification.CATEGORY_ALARM.equals(notif.category) ||
                                  Notification.CATEGORY_STOPWATCH.equals(notif.category);
        boolean hasChronometer = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false);

        CharSequence title = extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence text = extras.getCharSequence(Notification.EXTRA_TEXT);
        String titleStr = title != null ? title.toString().toLowerCase() : "";
        String textStr = text != null ? text.toString().toLowerCase() : "";

        boolean isTimerWord = titleStr.contains("таймер") || titleStr.contains("timer") ||
                             titleStr.contains("секундомер") || titleStr.contains("stopwatch") ||
                             textStr.contains("таймер") || textStr.contains("timer");

        if (!isClockPkg && !isAlarmCategory && !hasChronometer && !isTimerWord) {
            return false;
        }

        String rawTime = text != null ? text.toString() : (title != null ? title.toString() : "00:00");
        Matcher m = Pattern.compile("(\\d{1,2}:\\d{2}(?::\\d{2})?)").matcher(rawTime);
        String displayTime = m.find() ? m.group(1) : rawTime;
        if (displayTime.length() > 10) displayTime = displayTime.substring(0, 10);

        sActiveTrackers.add(key);

        Icon icon = resolveNotificationIcon(ctx, pkg, notif, extras);

        Bundle leftInfo = new Bundle();
        leftInfo.putParcelable("island.superx.leftInfo.icon", icon);

        Bundle rightInfo = new Bundle();
        rightInfo.putCharSequence("island.superx.rightInfo.content", displayTime);

        Bundle islandBundle = new Bundle();
        islandBundle.putInt("island.superx.leftTemplate", 101);
        islandBundle.putInt("island.superx.rightTemplate", 102);
        islandBundle.putParcelable("island.superx.leftInfo", leftInfo);
        islandBundle.putParcelable("island.superx.rightInfo", rightInfo);

        if (notif.contentIntent != null) {
            islandBundle.putParcelable("island.superx.clickResp", notif.contentIntent);
        }
        islandBundle.putInt("island.superx.islandClick", 1);
        islandBundle.putBoolean("island.superx.permanent", true);
        islandBundle.putString("island.superx.business", "TIMER");

        extras.putParcelable("notification.superx.island", islandBundle);
        extras.putInt("notification.superx.displays", 256 | 16);
        extras.putBoolean("neorigin.synthetic.island", true);
        return true;
    }

    // 3. VOIP / CALL HANDLER
    private static boolean handleCall(Context ctx, Bundle config, StatusBarNotification sbn,
                                      Notification notif, Bundle extras, String key) {
        boolean enabled = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_CALLS_ENABLED, true);
        if (!enabled) return false;

        String pkg = sbn.getPackageName();
        boolean isCallCat = Notification.CATEGORY_CALL.equals(notif.category);
        boolean isCallApp = "org.telegram.messenger".equals(pkg) ||
                            "com.whatsapp".equals(pkg) ||
                            "com.discord".equals(pkg) ||
                            "com.viber.voip".equals(pkg) ||
                            "com.google.android.dialer".equals(pkg) ||
                            "com.android.incallui".equals(pkg) ||
                            "com.android.server.telecom".equals(pkg);

        if (!isCallCat && !isCallApp) return false;
        if (!sbn.isOngoing()) return false;

        sActiveTrackers.add(key);

        // Retain call start timestamp across Telegram app switches
        String callKey = pkg;
        long now = System.currentTimeMillis();
        CallRecord rec = sCallRecords.get(callKey);
        long callStart;
        if (rec != null && (now - rec.lastSeen) < 180_000L && (now - rec.startTime) < 12 * 3600 * 1000L) {
            callStart = rec.startTime;
            rec.lastSeen = now;
        } else {
            callStart = notif.when > 0 ? notif.when : now;
            sCallRecords.put(callKey, new CallRecord(callStart, now));
        }
        notif.when = callStart;
        extras.putLong(Notification.EXTRA_SHOW_WHEN, callStart);

        Icon callerIcon = resolveNotificationIcon(ctx, pkg, notif, extras);

        Bundle leftInfo = new Bundle();
        leftInfo.putParcelable("island.superx.leftInfo.icon", callerIcon);

        Bundle rightInfo = new Bundle();
        ArrayList<Integer> waveColors = new ArrayList<>();
        waveColors.add(Color.parseColor("#00E676"));
        waveColors.add(Color.parseColor("#00B0FF"));
        rightInfo.putIntegerArrayList("island.superx.rightInfo.waveColor", waveColors);
        rightInfo.putInt("island.superx.rightInfo.waveState", 1);

        Bundle islandBundle = new Bundle();
        islandBundle.putInt("island.superx.leftTemplate", 101);
        islandBundle.putInt("island.superx.rightTemplate", 5); // Pulsing wave visualizer
        islandBundle.putParcelable("island.superx.leftInfo", leftInfo);
        islandBundle.putParcelable("island.superx.rightInfo", rightInfo);

        if (notif.contentIntent != null) {
            islandBundle.putParcelable("island.superx.clickResp", notif.contentIntent);
        }
        islandBundle.putInt("island.superx.islandClick", 1);
        islandBundle.putBoolean("island.superx.permanent", true);
        islandBundle.putString("island.superx.business", "VOIP_CALL");

        extras.putParcelable("notification.superx.island", islandBundle);
        extras.putInt("notification.superx.displays", 256 | 16);
        extras.putBoolean("neorigin.synthetic.island", true);
        return true;
    }

    // 4. TAXI & DELIVERY HANDLER
    private static boolean handleTaxiDelivery(Context ctx, Bundle config, StatusBarNotification sbn,
                                              Notification notif, Bundle extras, String key) {
        boolean enabled = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_TAXI_ENABLED, true);
        if (!enabled) return false;

        String pkg = sbn.getPackageName();
        boolean isTaxi = "ru.yandex.taxi".equals(pkg) || "com.ubercab".equals(pkg) ||
                         "com.didi.global".equals(pkg) || "ru.citymobile.citystar".equals(pkg);

        boolean isDelivery = "ru.yandex.eda".equals(pkg) || "ru.samokat".equals(pkg) ||
                             "com.instamart".equals(pkg) || "ru.deliveryclub".equals(pkg) ||
                             "ru.cdek.client".equals(pkg) || "ru.ozon.app.android".equals(pkg);

        if (!isTaxi && !isDelivery) return false;

        CharSequence title = extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence text = extras.getCharSequence(Notification.EXTRA_TEXT);
        if (title == null && text == null) return false;

        String status = (text != null && text.length() > 0) ? text.toString() : title.toString();
        if (status.length() > 22) status = status.substring(0, 20) + "…";

        sActiveTrackers.add(key);

        Icon icon = resolveNotificationIcon(ctx, pkg, notif, extras);

        Bundle leftInfo = new Bundle();
        leftInfo.putParcelable("island.superx.leftInfo.icon", icon);

        Bundle rightInfo = new Bundle();
        rightInfo.putCharSequence("island.superx.rightInfo.content", status);

        Bundle islandBundle = new Bundle();
        islandBundle.putInt("island.superx.leftTemplate", 101);
        islandBundle.putInt("island.superx.rightTemplate", 102);
        islandBundle.putParcelable("island.superx.leftInfo", leftInfo);
        islandBundle.putParcelable("island.superx.rightInfo", rightInfo);

        if (notif.contentIntent != null) {
            islandBundle.putParcelable("island.superx.clickResp", notif.contentIntent);
        }
        islandBundle.putInt("island.superx.islandClick", 1);
        islandBundle.putBoolean("island.superx.permanent", true);
        islandBundle.putString("island.superx.business", isTaxi ? "BUSINESS_TAXI" : "BUSINESS_EXPRESS");

        extras.putParcelable("notification.superx.island", islandBundle);
        extras.putInt("notification.superx.displays", 256 | 16);
        extras.putBoolean("neorigin.synthetic.island", true);
        return true;
    }

    // 5. SMS OTP CODE HANDLER
    private static boolean handleSmsOtp(Context ctx, Bundle config, StatusBarNotification sbn,
                                        Notification notif, Bundle extras, String key) {
        boolean enabled = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_SMS_OTP_ENABLED, true);
        if (!enabled) return false;

        String pkg = sbn.getPackageName();
        boolean isSms = "com.google.android.apps.messaging".equals(pkg) ||
                        "com.android.mms".equals(pkg) ||
                        "com.samsung.android.messaging".equals(pkg) ||
                        pkg.contains("mms") || pkg.contains("sms") || pkg.contains("message");

        CharSequence text = extras.getCharSequence(Notification.EXTRA_TEXT);
        CharSequence title = extras.getCharSequence(Notification.EXTRA_TITLE);
        String combined = ((title != null ? title : "") + " " + (text != null ? text : "")).toLowerCase();

        boolean hasKeyword = combined.contains("код") || combined.contains("code") ||
                             combined.contains("пароль") || combined.contains("password") ||
                             combined.contains("auth") || combined.contains("подтвержд") ||
                             combined.contains("otp") || combined.contains("mã") ||
                             combined.contains("xác thực") || combined.contains("xác nhận");

        if (!hasKeyword && !isSms) return false;
        if (!hasKeyword) return false;

        String rawContent = (title != null ? title : "") + " " + (text != null ? text : "");
        Matcher m = Pattern.compile("(?<!\\d)(\\d{4,8})(?!\\d)").matcher(rawContent);
        if (!m.find()) return false;
        String code = m.group(1);

        Icon icon = resolveNotificationIcon(ctx, pkg, notif, extras);

        Bundle leftInfo = new Bundle();
        leftInfo.putParcelable("island.superx.leftInfo.icon", icon);

        Bundle rightInfo = new Bundle();
        rightInfo.putCharSequence("island.superx.rightInfo.content", com.nefanizzz.neorigin.xposed.IslandLocale.getOtpIslandContent(ctx, code));

        PendingIntent copyPi = SystemEventsIslandHook.createClipboardCopyIntent(ctx, code);

        Bundle islandBundle = new Bundle();
        islandBundle.putInt("island.superx.leftTemplate", 101);
        islandBundle.putInt("island.superx.rightTemplate", 102);
        islandBundle.putParcelable("island.superx.leftInfo", leftInfo);
        islandBundle.putParcelable("island.superx.rightInfo", rightInfo);

        if (copyPi != null) {
            islandBundle.putParcelable("island.superx.clickResp", copyPi);
        } else if (notif.contentIntent != null) {
            islandBundle.putParcelable("island.superx.clickResp", notif.contentIntent);
        }
        islandBundle.putInt("island.superx.islandClick", 1);
        islandBundle.putBoolean("island.superx.permanent", false);
        islandBundle.putInt("island.superx.showTime", 7); // 7s timeout
        islandBundle.putString("island.superx.business", "SMS_OTP");

        extras.putParcelable("notification.superx.island", islandBundle);
        extras.putInt("notification.superx.displays", 256 | 16);
        extras.putBoolean("neorigin.synthetic.island", true);
        return true;
    }

    // HELPER METHODS
    private static void postIslandRemoval(String key) {
        if (key == null) return;
        try {
            ClassLoader cl = sClassLoader;
            if (cl == null) return;
            Class<?> proxyCls = XposedHelpers.findClassIfExists("com.vivo.systemuiplugin.systemui.islands.IslandServiceProxy", cl);
            Class<?> beanCls = XposedHelpers.findClassIfExists("com.vivo.systemuiplugin.superx.bean.IslandDataBean", cl);
            if (proxyCls != null && beanCls != null) {
                Object instance = XposedHelpers.getStaticObjectField(proxyCls, "INSTANCE");
                Object bean = XposedHelpers.callStaticMethod(beanCls, "createDefaultModel");
                XposedHelpers.callMethod(bean, "setOperation", 2);
                XposedHelpers.callMethod(bean, "setId", key);
                XposedHelpers.callMethod(instance, "postIslandDataBean", bean);
                XposedBridge.log(TAG + ": Explicitly removed island for key: " + key);
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed postIslandRemoval: " + t);
        }
    }

    private static Icon resolveNotificationIcon(Context ctx, String pkg, Notification notif, Bundle extras) {
        if (notif.getLargeIcon() != null) return notif.getLargeIcon();

        Object large = extras.get(Notification.EXTRA_LARGE_ICON);
        if (large instanceof Icon) {
            return (Icon) large;
        } else if (large instanceof Bitmap) {
            try {
                return Icon.createWithBitmap((Bitmap) large);
            } catch (Throwable ignored) {}
        }

        if (ctx != null) {
            try {
                PackageManager pm = ctx.getPackageManager();
                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                if (ai != null && ai.icon != 0) {
                    return Icon.createWithResource(pkg, ai.icon);
                }
            } catch (Throwable ignored) {}
        }

        if (notif.getSmallIcon() != null) return notif.getSmallIcon();
        return null;
    }

    private static boolean isDownloadPaused(Notification notif, Bundle extras) {
        CharSequence text = extras.getCharSequence(Notification.EXTRA_TEXT);
        if (text != null) {
            String s = text.toString().toLowerCase();
            if (s.contains("pause") || s.contains("пауз") || s.contains("приостанов")) return true;
        }
        CharSequence title = extras.getCharSequence(Notification.EXTRA_TITLE);
        if (title != null) {
            String s = title.toString().toLowerCase();
            if (s.contains("pause") || s.contains("пауз") || s.contains("приостанов")) return true;
        }
        if (notif.actions != null) {
            for (Notification.Action action : notif.actions) {
                if (action != null && action.title != null) {
                    String actionTitle = action.title.toString().toLowerCase();
                    if (actionTitle.contains("resume") || actionTitle.contains("возобнов") || actionTitle.contains("продолж")) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean isDownloadBlacklisted(Bundle config, String pkg) {
        if (config == null || pkg == null) return false;
        String blacklist = config.getString(ConfigConstants.KEY_ISLAND_DOWNLOAD_BLACKLIST, "");
        if (blacklist == null || blacklist.trim().isEmpty()) return false;
        String basePkg = pkg.contains(":") ? pkg.substring(0, pkg.indexOf(":")) : pkg;
        String lowerPkg = pkg.toLowerCase(java.util.Locale.ROOT);
        String lowerBase = basePkg.toLowerCase(java.util.Locale.ROOT);
        for (String raw : blacklist.split("[,;\\s\\n\\r]+")) {
            String token = raw.trim().replaceAll("^[\"']+|[\"']+$", "").toLowerCase(java.util.Locale.ROOT);
            if (!token.isEmpty()) {
                if (lowerPkg.equals(token) || lowerBase.equals(token) ||
                    lowerPkg.contains(token) || token.contains(lowerBase)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isDownloadPackageAllowed(Bundle config, String pkg) {
        if (config == null || pkg == null) return true;
        String basePkg = pkg.contains(":") ? pkg.substring(0, pkg.indexOf(":")) : pkg;
        String lowerPkg = pkg.toLowerCase(java.util.Locale.ROOT);
        String lowerBase = basePkg.toLowerCase(java.util.Locale.ROOT);

        ArrayList<String> enabledList = config.getStringArrayList(ConfigConstants.KEY_ISLAND_DOWNLOAD_PACKAGES);
        if (enabledList != null) {
            for (String allowed : enabledList) {
                if (allowed != null) {
                    String lowerAllowed = allowed.toLowerCase(java.util.Locale.ROOT);
                    if (lowerPkg.equals(lowerAllowed) || lowerBase.equals(lowerAllowed)) {
                        return true;
                    }
                }
            }
        }

        String custom = config.getString(ConfigConstants.KEY_ISLAND_DOWNLOAD_CUSTOM, "");
        if (custom != null && !custom.trim().isEmpty()) {
            for (String raw : custom.split("[,;\\s\\n\\r]+")) {
                String token = raw.trim().replaceAll("^[\"']+|[\"']+$", "").toLowerCase(java.util.Locale.ROOT);
                if (!token.isEmpty()) {
                    if (lowerPkg.equals(token) || lowerBase.equals(token) ||
                        lowerPkg.contains(token) || token.contains(lowerBase)) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private static Context getContext() {
        if (sContext != null) return sContext;
        try {
            Application app = AndroidAppHelper.currentApplication();
            if (app != null) {
                sContext = app.getApplicationContext();
                return sContext;
            }
        } catch (Throwable ignored) {}
        return null;
    }
}
