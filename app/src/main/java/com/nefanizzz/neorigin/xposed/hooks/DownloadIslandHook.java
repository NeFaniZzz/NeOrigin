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

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.net.TrafficStats;
import android.os.SystemClock;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Shows download progress notifications in Dynamic Island. */
public class DownloadIslandHook {

    private static final String TAG = "NeOrigin-DownloadIsland";

    private static final String CLASS_PLUGIN_NOTIFICATION_LISTENER =
            "com.vivo.systemuiplugin.systemui.statusbar.notification.PluginNotificationListenerImpl";
    private static final String CLASS_SUPERX_CAPSULE_CONTROLLER =
            "com.vivo.systemuiplugin.superx.statusbar.SuperXCapsuleDataController";

    private static final String CHANNEL_ID = "neorigin_system_island_channel";
    private static final int NOTIF_ID_SPEED_PILL = 8804;

    private static volatile Context sContext = null;
    private static volatile ClassLoader sClassLoader = null;
    private static volatile NotificationManager sNotificationManager = null;
    private static final Set<String> sActiveDownloads = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private static final Map<String, SpeedTracker> sSpeedTrackers = new ConcurrentHashMap<>();
    private static volatile boolean sListenerHooked = false;
    private static volatile boolean sCapsuleControllerHooked = false;

    private static class SpeedTracker {
        long lastBytes = 0;
        long lastTime = 0;
        String lastFormattedSpeed = "0.0 MB/s";
    }

    public static void hook(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!"com.android.systemui".equals(lpparam.packageName) &&
            !"com.vivo.systemuiplugin".equals(lpparam.packageName)) {
            return;
        }

        sClassLoader = lpparam.classLoader;
        XposedBridge.log(TAG + ": Initializing Download Island hooks in " + lpparam.packageName);

        // Try direct class resolution first
        Class<?> listenerCls = XposedHelpers.findClassIfExists(CLASS_PLUGIN_NOTIFICATION_LISTENER, lpparam.classLoader);
        if (listenerCls != null) {
            hookPluginNotificationListener(listenerCls);
        }

        Class<?> capsuleCls = XposedHelpers.findClassIfExists(CLASS_SUPERX_CAPSULE_CONTROLLER, lpparam.classLoader);
        if (capsuleCls != null) {
            hookSuperXCapsuleController(capsuleCls);
        }

        // Also intercept dynamic class loading via PluginClassLoader
        try {
            XposedHelpers.findAndHookMethod(ClassLoader.class, "loadClass", String.class, boolean.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    String className = (String) param.args[0];
                    if (CLASS_PLUGIN_NOTIFICATION_LISTENER.equals(className)) {
                        Class<?> cls = (Class<?>) param.getResult();
                        if (cls != null) hookPluginNotificationListener(cls);
                    } else if (CLASS_SUPERX_CAPSULE_CONTROLLER.equals(className)) {
                        Class<?> cls = (Class<?>) param.getResult();
                        if (cls != null) hookSuperXCapsuleController(cls);
                    }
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
            // Hook onCreate to obtain valid Context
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

            // Hook onNotificationPosted: entry point for every system notification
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

            // Hook onNotificationRemoved: cleanup when download finishes or notification is dismissed
            XposedHelpers.findAndHookMethod(cls, "onNotificationRemoved",
                    StatusBarNotification.class, NotificationListenerService.RankingMap.class, int.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            StatusBarNotification sbn = (StatusBarNotification) param.args[0];
                            if (sbn != null) {
                                String key = sbn.getKey();
                                if (key != null && sActiveDownloads.remove(key)) {
                                    postIslandRemoval(key);
                                    broadcastDownloadState(getContext(), sbn.getPackageName(), false);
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
            // Hook addAtomIslandElementToShow as secondary trigger
            XposedHelpers.findAndHookMethod(cls, "addAtomIslandElementToShow",
                    StatusBarNotification.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            if (sContext == null) {
                                try {
                                    sContext = (Context) XposedHelpers.getObjectField(param.thisObject, "mContext");
                                } catch (Throwable ignored) {}
                            }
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

            // Never treat media/music notifications as download progress
            if (isMediaNotification(notif, pkg)) {
                String key = sbn.getKey();
                if (key != null && sActiveDownloads.remove(key)) {
                    postIslandRemoval(key);
                    broadcastDownloadState(getContext(), pkg, false);
                }
                return;
            }

            // If the notification already has a genuine Vivo island not generated by NeOrigin, do not overwrite
            if (notif.extras.containsKey("notification.superx.island") &&
                !notif.extras.getBoolean("neorigin.synthetic.island", false)) {
                return;
            }

            Context ctx = getContext();
            Bundle config = ConfigReader.getConfig(ctx);

            boolean islandEnabled = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_ENABLED, true);
            if (!islandEnabled) return;

            boolean downloadsEnabled = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_DOWNLOADS_ENABLED, true);
            if (!downloadsEnabled) return;

            if (isDownloadBlacklisted(config, pkg)) {
                return;
            }

            boolean allowAll = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_DOWNLOAD_ALL, true);
            if (!allowAll && !isPackageAllowed(config, pkg)) {
                return;
            }

            Bundle extras = notif.extras;
            String key = sbn.getKey();

            int max = extras.getInt(Notification.EXTRA_PROGRESS_MAX, -1);
            int progress = extras.getInt(Notification.EXTRA_PROGRESS, -1);
            boolean indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false);

            boolean hasProgress = (max > 0) || indeterminate;

            if (!hasProgress) {
                // If it was previously an active download, notify island removal
                if (sActiveDownloads.remove(key)) {
                    extras.putBoolean("neorigin.synthetic.island", true);
                    extras.putInt("notification.superx.displays", 0);
                    extras.putParcelable("notification.superx.island", new Bundle());
                    postIslandRemoval(key);
                    broadcastDownloadState(ctx, pkg, false);
                }
                return;
            }

            // Valid progress download notification
            sActiveDownloads.add(key);
            broadcastDownloadState(ctx, pkg, true);

            // 1. Resolve exact percentage
            int percent = -1;
            java.util.regex.Pattern percentPattern = java.util.regex.Pattern.compile("(\\d{1,3})\\s*[%％]");
            CharSequence[] texts = new CharSequence[] {
                    extras.getCharSequence(Notification.EXTRA_TEXT),
                    extras.getCharSequence(Notification.EXTRA_SUB_TEXT),
                    extras.getCharSequence(Notification.EXTRA_TITLE)
            };
            for (CharSequence cs : texts) {
                if (cs != null) {
                    java.util.regex.Matcher m = percentPattern.matcher(cs);
                    if (m.find()) {
                        try {
                            int parsed = Integer.parseInt(m.group(1));
                            if (parsed >= 0 && parsed <= 100) {
                                percent = parsed;
                                break;
                            }
                        } catch (Throwable ignored) {}
                    }
                }
            }
            if (percent < 0 && max > 0) {
                // Google Play uses floor integer percentage
                percent = Math.min(100, Math.max(0, (int) Math.floor((progress * 100.0) / max)));
            } else if (percent < 0) {
                percent = 0;
            }

            // 2. Resolve pause state and live download speed
            boolean paused = isDownloadPaused(notif, extras);
            String speedText = resolveDownloadSpeed(ctx, pkg, sbn, extras);

            // Speed pill is disabled as requested
            hideSpeedIsland();

            // 3. Resolve application icon for the left capsule pill
            Icon leftIcon = resolveNotificationIcon(ctx, pkg, notif, extras);

            // 4. Resolve accent color
            int progressColor = notif.color;
            if (progressColor == 0 || progressColor == Color.TRANSPARENT) {
                if ("com.android.vending".equals(pkg)) {
                    progressColor = Color.parseColor("#01875F"); // Google Play Green
                } else if (pkg.contains("chrome")) {
                    progressColor = Color.parseColor("#1A73E8"); // Chrome Blue
                } else if (pkg.contains("firefox")) {
                    progressColor = Color.parseColor("#FF7139"); // Firefox Orange
                } else if (pkg.contains("yandex")) {
                    progressColor = Color.parseColor("#FF3333"); // Yandex Red
                } else if (pkg.contains("opera")) {
                    progressColor = Color.parseColor("#FF1B2D"); // Opera Red
                } else if (pkg.contains("telegram")) {
                    progressColor = Color.parseColor("#24A1DE"); // Telegram Blue
                } else {
                    progressColor = Color.parseColor("#2979FF"); // Default Material Blue
                }
            }

            boolean percentOutside = config != null && config.getBoolean(ConfigConstants.KEY_ISLAND_DOWNLOAD_PERCENT_OUTSIDE, false);

            // 5. Build Left Info (Icon)
            Bundle leftInfo = new Bundle();
            leftInfo.putParcelable("island.superx.leftInfo.icon", leftIcon);
            leftInfo.putInt("island.superx.leftInfo.generatingStatus", 0);

            // 6. Build Right Info (CircleProgressBar)
            Bundle rightInfo = new Bundle();
            rightInfo.putInt("island.superx.rightInfo.progressValue", percent);
            rightInfo.putString("island.superx.rightInfo.progressContent", indeterminate ? "..." : (percent + "%"));
            rightInfo.putInt("island.superx.rightInfo.progressColor", progressColor);
            rightInfo.putInt("island.superx.rightInfo.progressBgColor", Color.parseColor("#33FFFFFF"));
            rightInfo.putInt("island.superx.rightInfo.progressState", paused ? 2 : 1);

            if (notif.contentIntent != null) {
                rightInfo.putParcelable("island.superx.rightInfo.clickResp", notif.contentIntent);
            }

            // 7. Assemble Island Bundle
            Bundle islandBundle = new Bundle();
            islandBundle.putInt("island.superx.leftTemplate", 101); // Template: Icon only on left
            islandBundle.putInt("island.superx.rightTemplate", 2);   // Template: CircleProgressBar on right
            islandBundle.putParcelable("island.superx.leftInfo", leftInfo);
            islandBundle.putParcelable("island.superx.rightInfo", rightInfo);
            islandBundle.putBoolean("neorigin.percent.outside", percentOutside);

            if (notif.contentIntent != null) {
                islandBundle.putParcelable("island.superx.clickResp", notif.contentIntent);
            }
            islandBundle.putInt("island.superx.islandClick", 1);
            islandBundle.putString("island.superx.business", "DOWNLOAD_PROGRESS");

            if (percent >= 100) {
                // Completed state: show success checkmark and auto-dismiss after 3 seconds
                rightInfo.putInt("island.superx.rightCommonIconValue", 1);
                islandBundle.putBoolean("island.superx.permanent", false);
                islandBundle.putInt("island.superx.showTime", 3);
                sActiveDownloads.remove(key);
                hideSpeedIsland();
                broadcastDownloadState(ctx, pkg, false);
            } else {
                islandBundle.putBoolean("island.superx.permanent", true);
                islandBundle.putBoolean("island.superx.forceShow", true);
            }

            // 6. Inject into notification extras
            extras.putParcelable("notification.superx.island", islandBundle);
            extras.putInt("notification.superx.displays", 256 | 16); // Lockscreen + Status Bar
            extras.putString("notification.superx.scene", "DOWNLOAD");
            extras.putBoolean("neorigin.synthetic.island", true);

        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Error handling download notification: " + t);
        }
    }

    private static Icon resolveNotificationIcon(Context ctx, String pkg, Notification notif, Bundle extras) {
        // Priority 1: Large icon from notification (e.g. app icon being downloaded in Google Play)
        if (notif.getLargeIcon() != null) {
            return notif.getLargeIcon();
        }

        Object large = extras.get(Notification.EXTRA_LARGE_ICON);
        if (large instanceof Icon) {
            return (Icon) large;
        } else if (large instanceof Bitmap) {
            try {
                return Icon.createWithBitmap((Bitmap) large);
            } catch (Throwable ignored) {}
        }

        // Priority 2: Installed application icon (e.g. Chrome, Firefox)
        if (ctx != null) {
            try {
                PackageManager pm = ctx.getPackageManager();
                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                if (ai != null && ai.icon != 0) {
                    return Icon.createWithResource(pkg, ai.icon);
                }
            } catch (Throwable ignored) {}
        }

        // Priority 3: Notification small icon
        if (notif.getSmallIcon() != null) {
            return notif.getSmallIcon();
        }

        return null;
    }

    private static boolean isDownloadPaused(Notification notif, Bundle extras) {
        CharSequence text = extras.getCharSequence(Notification.EXTRA_TEXT);
        if (text != null) {
            String s = text.toString().toLowerCase();
            if (s.contains("pause") || s.contains("пауз") || s.contains("приостанов")) {
                return true;
            }
        }
        CharSequence title = extras.getCharSequence(Notification.EXTRA_TITLE);
        if (title != null) {
            String s = title.toString().toLowerCase();
            if (s.contains("pause") || s.contains("пауз") || s.contains("приостанов")) {
                return true;
            }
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
                XposedHelpers.callMethod(bean, "setOperation", 2); // 2 = remove/delete
                XposedHelpers.callMethod(bean, "setId", key);
                XposedHelpers.callMethod(instance, "postIslandDataBean", bean);
                XposedBridge.log(TAG + ": Explicitly requested island removal for key: " + key);
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed postIslandRemoval: " + t);
        }
    }

    private static boolean isMediaNotification(Notification notif, String pkg) {
        if (notif == null) return false;
        // 1. Android category for media playback
        if (Notification.CATEGORY_TRANSPORT.equals(notif.category)) {
            return true;
        }

        // 2. Notification extras indicating media session or media style
        if (notif.extras != null) {
            if (notif.extras.containsKey(Notification.EXTRA_MEDIA_SESSION) ||
                notif.extras.containsKey("android.mediaSession")) {
                return true;
            }
            String template = notif.extras.getString(Notification.EXTRA_TEMPLATE);
            if (template != null && template.contains("MediaStyle")) {
                return true;
            }
        }

        // 3. Known music player packages or packages containing music/audio
        if (pkg != null) {
            if (ConfigConstants.getDefaultPlayersSet().contains(pkg)) {
                return true;
            }
            String lowerPkg = pkg.toLowerCase(java.util.Locale.ROOT);
            if (lowerPkg.contains("music") ||
                lowerPkg.contains("bbkmusic") ||
                lowerPkg.contains("audioplayer") ||
                lowerPkg.contains("spotify") ||
                lowerPkg.contains("deezer") ||
                lowerPkg.contains("soundcloud") ||
                lowerPkg.contains("podcast")) {
                return true;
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

    private static boolean isPackageAllowed(Bundle config, String pkg) {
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

    private static String resolveDownloadSpeed(Context ctx, String pkg, StatusBarNotification sbn, Bundle extras) {
        // 1. Try to extract speed from notification text (Chrome, 1DM, ADM, Yandex, etc.)
        Pattern speedPattern = Pattern.compile("(\\d+(?:\\.\\d+)?\\s*(?:[KMG]B|[КМГ]Б)/[sс])", Pattern.CASE_INSENSITIVE);
        CharSequence[] texts = new CharSequence[] {
                extras.getCharSequence(Notification.EXTRA_TEXT),
                extras.getCharSequence(Notification.EXTRA_SUB_TEXT),
                extras.getCharSequence(Notification.EXTRA_TITLE)
        };
        for (CharSequence cs : texts) {
            if (cs != null) {
                Matcher m = speedPattern.matcher(cs);
                if (m.find()) {
                    return m.group(1);
                }
            }
        }

        // 2. Measure by TrafficStats / UID
        int uid = sbn.getUid();
        long currentBytes = uid > 0 ? TrafficStats.getUidRxBytes(uid) : TrafficStats.getTotalRxBytes();
        long now = SystemClock.elapsedRealtime();

        SpeedTracker tracker = sSpeedTrackers.computeIfAbsent(sbn.getKey(), k -> new SpeedTracker());
        if (tracker.lastTime > 0 && now > tracker.lastTime && currentBytes >= tracker.lastBytes) {
            long deltaBytes = currentBytes - tracker.lastBytes;
            long deltaMs = now - tracker.lastTime;
            if (deltaMs >= 400) {
                double bytesPerSec = (deltaBytes * 1000.0) / deltaMs;
                if (bytesPerSec >= 1024 * 1024) {
                    tracker.lastFormattedSpeed = String.format(java.util.Locale.US, "%.1f MB/s", bytesPerSec / (1024 * 1024));
                } else if (bytesPerSec >= 1024) {
                    tracker.lastFormattedSpeed = String.format(java.util.Locale.US, "%.0f KB/s", bytesPerSec / 1024);
                } else if (bytesPerSec > 0) {
                    tracker.lastFormattedSpeed = String.format(java.util.Locale.US, "%.1f MB/s", bytesPerSec / (1024 * 1024));
                }
                tracker.lastBytes = currentBytes;
                tracker.lastTime = now;
            }
        } else {
            tracker.lastBytes = currentBytes;
            tracker.lastTime = now;
        }
        return tracker.lastFormattedSpeed;
    }

    private static void showSpeedIsland(Context ctx, String speedText) {
        // Disabled as requested
    }

    private static void postSpeedIslandDataBean(String speedText, boolean isDelete) {
        try {
            ClassLoader cl = sClassLoader;
            if (cl == null) return;
            Class<?> proxyCls = XposedHelpers.findClassIfExists("com.vivo.systemuiplugin.systemui.islands.IslandServiceProxy", cl);
            Class<?> beanCls = XposedHelpers.findClassIfExists("com.vivo.island.bean.IslandDataBean", cl);
            if (proxyCls == null || beanCls == null) return;

            Object instance = XposedHelpers.getStaticObjectField(proxyCls, "INSTANCE");
            Object bean = XposedHelpers.callStaticMethod(beanCls, "createDefaultModel");
            XposedHelpers.callMethod(bean, "setId", "neorigin_speed_island");

            if (isDelete) {
                XposedHelpers.callMethod(bean, "setOperation", 2);
            } else {
                XposedHelpers.callMethod(bean, "setOperation", 0);
                XposedHelpers.callMethod(bean, "setBusinessKey", "NEW_SUPER_X");
                XposedHelpers.callMethod(bean, "setPriority", 2);
                XposedHelpers.callMethod(bean, "setAtomIslandsType", 2);
                XposedHelpers.callMethod(bean, "setPermanent", true);
                XposedHelpers.callMethod(bean, "setForceShow", true);

                Class<?> leftCls = XposedHelpers.findClassIfExists("com.vivo.island.bean.LeftIslandBean", cl);
                Class<?> rightCls = XposedHelpers.findClassIfExists("com.vivo.island.bean.RightIslandBean", cl);
                if (leftCls != null && rightCls != null) {
                    Object leftBean = XposedHelpers.callStaticMethod(leftCls, "createLeftIslandBeanModel");
                    XposedHelpers.callMethod(leftBean, "setLeftTemplate", 101);
                    Context ctx = getContext();
                    if (ctx != null) {
                        XposedHelpers.callMethod(leftBean, "setLeftIcon",
                                Icon.createWithResource(ctx, android.R.drawable.stat_sys_download));
                    }

                    Object rightBean = XposedHelpers.callStaticMethod(rightCls, "createRightIslandBeanModel");
                    XposedHelpers.callMethod(rightBean, "setRightTemplate", 102);
                    XposedHelpers.callMethod(rightBean, "setRightContent", speedText);

                    XposedHelpers.callMethod(bean, "setLeftIsland", leftBean);
                    XposedHelpers.callMethod(bean, "setRightIsland", rightBean);
                }
            }
            XposedHelpers.callMethod(instance, "postIslandDataBean", bean);
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": postSpeedIslandDataBean failed: " + t);
        }
    }

    private static void hideSpeedIsland() {
        postSpeedIslandDataBean("", true);
        if (sNotificationManager != null) {
            try {
                sNotificationManager.cancel("neorigin_island", NOTIF_ID_SPEED_PILL);
            } catch (Throwable ignored) {}
        }
    }

    private static void broadcastDownloadState(Context ctx, String pkg, boolean active) {
        if (ctx == null || pkg == null) return;
        try {
            android.content.Intent intent = new android.content.Intent("com.nefanizzz.neorigin.ACTION_DOWNLOAD_STATE");
            intent.putExtra("package", pkg);
            intent.putExtra("active", active);
            ctx.sendBroadcast(intent);
        } catch (Throwable ignored) {}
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
