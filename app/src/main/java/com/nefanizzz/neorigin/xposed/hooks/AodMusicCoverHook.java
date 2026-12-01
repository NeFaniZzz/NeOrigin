package com.nefanizzz.neorigin.xposed.hooks;

import android.app.AndroidAppHelper;
import android.app.Application;
import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import com.nefanizzz.neorigin.ConfigConstants;
import com.nefanizzz.neorigin.xposed.ConfigReader;

import java.lang.reflect.Field;
import java.util.List;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Enables third-party music metadata and album art on AOD and Lockscreen. */
public class AodMusicCoverHook {

    private static final String TAG = "NeOrigin-AODMusic";
    private static volatile Bitmap sLastAlbumArt = null;
    private static volatile int sLastDominantColor = 0;
    private static volatile String sLastTitle = null;
    private static volatile String sLastArtist = null;
    private static volatile String sLastPlayingPackage = null;

    public static int getDominantColor() {
        return sLastDominantColor;
    }

    private static boolean isAodCoverEnabled() {
        Bundle config = ConfigReader.getConfig(null);
        return config != null && config.getBoolean(ConfigConstants.KEY_AOD_MUSIC_COVER, false);
    }

    private static boolean isLockscreenEnabled() {
        Bundle config = ConfigReader.getConfig(null);
        boolean islandMaster = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_ENABLED, true);
        return islandMaster && (config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_ALLOW_LOCKSCREEN, true));
    }

    public static void hook(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!"com.vivo.aod".equals(lpparam.packageName) &&
            !"com.android.systemui".equals(lpparam.packageName) &&
            !"com.vivo.systemuiplugin".equals(lpparam.packageName)) {
            return;
        }

        ClassLoader cl = lpparam.classLoader;

        // 1. Hook com.vivo.aod (Always-On Display APK)
        if ("com.vivo.aod".equals(lpparam.packageName)) {
            hookAodPackage(cl);
            return;
        }

        // 2. Hook SystemUI & SystemUIPlugin Keyguard Music Widget
        if ("com.vivo.systemuiplugin".equals(lpparam.packageName) ||
            "com.android.systemui".equals(lpparam.packageName)) {
            hookSystemUiKeyguardMusic(cl);
        }
    }

    private static void hookAodPackage(ClassLoader cl) {
        XposedBridge.log(TAG + ": Initializing AOD music title & cover hooks in com.vivo.aod");

        // Hook MediaSessionManager to bypass Vivo component restriction
        try {
            XposedHelpers.findAndHookMethod(MediaSessionManager.class, "addOnActiveSessionsChangedListener",
                    MediaSessionManager.OnActiveSessionsChangedListener.class, ComponentName.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            param.args[1] = null;
                        }
                    });
            XposedHelpers.findAndHookMethod(MediaSessionManager.class, "getActiveSessions",
                    ComponentName.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            param.args[0] = null;
                        }
                    });
        } catch (Throwable ignored) {}

        // 1. Hook AodMediaManager
        try {
            Class<?> aodMediaMgr = XposedHelpers.findClassIfExists("com.vivo.aod.manager.AodMediaManager", cl);
            if (aodMediaMgr != null) {
                hookAodMediaManager(aodMediaMgr);
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking AodMediaManager: " + t);
        }

        // 2. Hook AodMusicView
        try {
            Class<?> aodMusicView = XposedHelpers.findClassIfExists("com.vivo.aod.widget.AodMusicView", cl);
            if (aodMusicView != null) {
                hookAodMusicView(aodMusicView);
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking AodMusicView: " + t);
        }
    }

    private static void hookAodMediaManager(Class<?> cls) {
        try {
            // Hook any package check methods (isSupport, isVivoMusic, isOfficialMusic, etc.)
            String[] filterMethods = {
                    "isSupport", "isSupportMusic", "isVivoMusic", "isOfficialMusic",
                    "checkPackage", "isMusicApp", "isAllowedPackage"
            };
            for (String method : filterMethods) {
                try {
                    XposedBridge.hookAllMethods(cls, method, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            param.setResult(true);
                        }
                    });
                } catch (Throwable ignored) {}
            }

            // Hook updateMediaMetadata / setMediaMetadata / onMetadataChanged
            XC_MethodHook metaHook = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    if (param.args == null || param.args.length == 0) return;
                    extractAndCacheMetadata(param.args[0]);
                }

                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    if (param.args != null && param.args.length > 0) {
                        extractAndCacheMetadata(param.args[0]);
                    }
                }
            };

            XposedBridge.hookAllMethods(cls, "updateMediaMetadata", metaHook);
            XposedBridge.hookAllMethods(cls, "setMediaMetadata", metaHook);
            try {
                XposedBridge.hookAllMethods(cls, "onMetadataChanged", metaHook);
            } catch (Throwable ignored) {}

            // Hook onActiveSessionsChanged: ensure non-Vivo controllers are retained
            try {
                XposedBridge.hookAllMethods(cls, "onActiveSessionsChanged", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                        if (param.args != null && param.args.length > 0 && param.args[0] instanceof List) {
                            List<?> controllers = (List<?>) param.args[0];
                            for (Object obj : controllers) {
                                if (obj instanceof MediaController) {
                                    MediaController mc = (MediaController) obj;
                                    PlaybackState ps = mc.getPlaybackState();
                                    if (ps != null && (ps.getState() == PlaybackState.STATE_PLAYING || ps.getState() == PlaybackState.STATE_BUFFERING)) {
                                        sLastPlayingPackage = mc.getPackageName();
                                        MediaMetadata mm = mc.getMetadata();
                                        if (mm != null) extractAndCacheMetadata(mm);
                                        break;
                                    }
                                }
                            }
                        }
                    }
                });
            } catch (Throwable ignored) {}

            XposedBridge.log(TAG + ": Hooked AodMediaManager successfully!");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking AodMediaManager: " + t);
        }
    }

    private static void hookAodMusicView(Class<?> cls) {
        try {
            // Hook artwork
            XposedBridge.hookAllMethods(cls, "setMediaArtwork", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    if (!isAodCoverEnabled()) return;
                    if (sLastAlbumArt != null && param.args != null && param.args.length > 0) {
                        param.args[0] = sLastAlbumArt;
                    }
                }
            });

            // Hook text and info updates
            XC_MethodHook updateHook = new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    if (!isAodCoverEnabled()) return;
                    applyTrackInfoToView((View) param.thisObject);
                }
            };

            String[] viewMethods = {
                    "updateMusicInfo", "updateMediaMetadata", "setMediaMetadata",
                    "setMediaTitle", "setTitle", "setArtist", "setTrackTitle",
                    "onAttachedToWindow", "updateView", "updateUi"
            };
            for (String m : viewMethods) {
                try {
                    XposedBridge.hookAllMethods(cls, m, updateHook);
                } catch (Throwable ignored) {}
            }

            // Ensure view is visible when playing
            XposedBridge.hookAllMethods(cls, "setVisibility", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    if (!isAodCoverEnabled()) return;
                    if (sLastTitle != null || sLastAlbumArt != null) {
                        param.args[0] = View.VISIBLE;
                    }
                }
            });

            XposedBridge.log(TAG + ": Hooked AodMusicView successfully!");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking AodMusicView: " + t);
        }
    }

    private static void hookSystemUiKeyguardMusic(ClassLoader cl) {
        try {
            XposedHelpers.findAndHookMethod(MediaSessionManager.class, "addOnActiveSessionsChangedListener",
                    MediaSessionManager.OnActiveSessionsChangedListener.class, ComponentName.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            param.args[1] = null;
                        }
                    });
            XposedHelpers.findAndHookMethod(MediaSessionManager.class, "getActiveSessions",
                    ComponentName.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            param.args[0] = null;
                        }
                    });
        } catch (Throwable ignored) {}

        try {
            Class<?> widgetMgrCls = XposedHelpers.findClassIfExists(
                    "com.vivo.systemuiplugin.keyguard.legacy.keyguard.presenter.remotewidget.KeyguardMusicWidgetManager", cl);
            if (widgetMgrCls != null) {
                XposedBridge.hookAllMethods(widgetMgrCls, "isMusicActive", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        if (!isLockscreenEnabled()) return;
                        boolean active = (Boolean) param.getResult();
                        if (!active && isAnyMediaPlaying()) {
                            param.setResult(true);
                        }
                    }
                });

                XposedBridge.hookAllMethods(widgetMgrCls, "getPlayingPackage", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        if (!isLockscreenEnabled()) return;
                        Object res = param.getResult();
                        if (res == null && sLastPlayingPackage != null) {
                            param.setResult(sLastPlayingPackage);
                        }
                    }
                });

                XposedBridge.log(TAG + ": Hooked KeyguardMusicWidgetManager in SystemUIPlugin!");
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking KeyguardMusicWidgetManager: " + t);
        }
    }

    private static void extractAndCacheMetadata(Object mmObj) {
        if (mmObj instanceof MediaMetadata) {
            MediaMetadata mm = (MediaMetadata) mmObj;
            String title = mm.getString(MediaMetadata.METADATA_KEY_TITLE);
            if (title == null) title = mm.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE);

            String artist = mm.getString(MediaMetadata.METADATA_KEY_ARTIST);
            if (artist == null) artist = mm.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
            if (artist == null) artist = mm.getString(MediaMetadata.METADATA_KEY_AUTHOR);

            if (title != null && !title.isEmpty()) {
                sLastTitle = title;
            }
            if (artist != null && !artist.isEmpty()) {
                sLastArtist = artist;
            }

            Bitmap art = mm.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
            if (art == null) art = mm.getBitmap(MediaMetadata.METADATA_KEY_ART);
            if (art != null) {
                sLastAlbumArt = getRoundedBitmap(art, 24);
                int dom = calculateDominantColor(sLastAlbumArt);
                if (dom != 0) {
                    sLastDominantColor = dom;
                    try {
                        IslandStyleHook.updateMusicColor(dom);
                    } catch (Throwable ignored) {}
                }
            }
        }
    }

    private static int calculateDominantColor(Bitmap bitmap) {
        if (bitmap == null) return 0;
        try {
            int width = bitmap.getWidth();
            int height = bitmap.getHeight();
            long rSum = 0, gSum = 0, bSum = 0, count = 0;
            int stepX = Math.max(1, width / 16);
            int stepY = Math.max(1, height / 16);
            for (int y = 0; y < height; y += stepY) {
                for (int x = 0; x < width; x += stepX) {
                    int pixel = bitmap.getPixel(x, y);
                    int a = android.graphics.Color.alpha(pixel);
                    if (a < 128) continue;
                    int r = android.graphics.Color.red(pixel);
                    int g = android.graphics.Color.green(pixel);
                    int b = android.graphics.Color.blue(pixel);
                    // Filter near-black and near-white
                    if (r < 25 && g < 25 && b < 25) continue;
                    if (r > 235 && g > 235 && b > 235) continue;
                    rSum += r;
                    gSum += g;
                    bSum += b;
                    count++;
                }
            }
            if (count > 0) {
                return android.graphics.Color.rgb((int)(rSum / count), (int)(gSum / count), (int)(bSum / count));
            }
        } catch (Throwable ignored) {}
        return 0;
    }

    private static void applyTrackInfoToView(View view) {
        if (view == null || sLastTitle == null) return;
        boolean titleApplied = false;
        try {
            Field[] fields = view.getClass().getDeclaredFields();
            for (Field f : fields) {
                if (TextView.class.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    TextView tv = (TextView) f.get(view);
                    if (tv != null) {
                        String name = f.getName().toLowerCase();
                        if (name.contains("title") || name.contains("name") || name.contains("song")) {
                            tv.setText(sLastTitle);
                            tv.setVisibility(View.VISIBLE);
                            titleApplied = true;
                        } else if (name.contains("artist") || name.contains("singer") || name.contains("author")) {
                            if (sLastArtist != null) {
                                tv.setText(sLastArtist);
                                tv.setVisibility(View.VISIBLE);
                            }
                        }
                    }
                } else if (ImageView.class.isAssignableFrom(f.getType()) && sLastAlbumArt != null) {
                    f.setAccessible(true);
                    ImageView iv = (ImageView) f.get(view);
                    if (iv != null) {
                        String name = f.getName().toLowerCase();
                        if (name.contains("cover") || name.contains("art") || name.contains("album") || name.contains("icon")) {
                            iv.setImageBitmap(sLastAlbumArt);
                            iv.setVisibility(View.VISIBLE);
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}

        if (!titleApplied && view instanceof android.view.ViewGroup) {
            try {
                findAndSetViews((android.view.ViewGroup) view, new int[]{0});
            } catch (Throwable ignored) {}
        }
    }

    private static void findAndSetViews(android.view.ViewGroup vg, int[] textCount) {
        for (int i = 0; i < vg.getChildCount(); i++) {
            View child = vg.getChildAt(i);
            if (child instanceof TextView) {
                TextView tv = (TextView) child;
                if (textCount[0] == 0 && sLastTitle != null) {
                    tv.setText(sLastTitle);
                    tv.setVisibility(View.VISIBLE);
                    textCount[0]++;
                } else if (textCount[0] == 1 && sLastArtist != null) {
                    tv.setText(sLastArtist);
                    tv.setVisibility(View.VISIBLE);
                    textCount[0]++;
                }
            } else if (child instanceof ImageView && sLastAlbumArt != null) {
                ImageView iv = (ImageView) child;
                iv.setImageBitmap(sLastAlbumArt);
                iv.setVisibility(View.VISIBLE);
            } else if (child instanceof android.view.ViewGroup) {
                findAndSetViews((android.view.ViewGroup) child, textCount);
            }
        }
    }

    private static boolean isAnyMediaPlaying() {
        Context ctx = null;
        try {
            Application app = AndroidAppHelper.currentApplication();
            if (app != null) ctx = app.getApplicationContext();
        } catch (Throwable ignored) {}
        if (ctx == null) return sLastTitle != null;

        try {
            MediaSessionManager msm = (MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
            if (msm == null) return sLastTitle != null;
            List<MediaController> controllers = null;
            try {
                controllers = msm.getActiveSessions(null);
            } catch (Throwable t) {
                try {
                    controllers = msm.getActiveSessions(new ComponentName(ctx, NotificationListenerService.class));
                } catch (Throwable ignored) {}
            }
            if (controllers != null) {
                for (MediaController mc : controllers) {
                    if (mc != null && mc.getPlaybackState() != null) {
                        int state = mc.getPlaybackState().getState();
                        if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING) {
                            sLastPlayingPackage = mc.getPackageName();
                            MediaMetadata mm = mc.getMetadata();
                            if (mm != null) extractAndCacheMetadata(mm);
                            return true;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}
        return sLastTitle != null;
    }

    public static Bitmap getRoundedBitmap(Bitmap bitmap, float cornerRadiusDp) {
        try {
            int width = Math.min(bitmap.getWidth(), 256);
            int height = Math.min(bitmap.getHeight(), 256);
            Bitmap scaled = Bitmap.createScaledBitmap(bitmap, width, height, true);
            Bitmap output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(output);

            final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            final Rect rect = new Rect(0, 0, width, height);
            final RectF rectF = new RectF(rect);

            canvas.drawRoundRect(rectF, cornerRadiusDp, cornerRadiusDp, paint);
            paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
            canvas.drawBitmap(scaled, rect, rect, paint);

            return output;
        } catch (Throwable t) {
            return bitmap;
        }
    }
}
