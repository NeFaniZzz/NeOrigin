package com.nefanizzz.neorigin.xposed.hooks;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.ImageView;

import com.nefanizzz.neorigin.ConfigConstants;
import com.nefanizzz.neorigin.xposed.ConfigReader;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/** 3D Y-axis flip animation with mid-flip cover swap for the music island artwork. */
public class MusicCoverFlipHook {

    private static final String TAG = "NeOrigin-MusicFlip";

    private static final String CLASS_ISLAND_MUSIC_WIDGET = "com.vivo.musicwidgetmix.view.steep.island.IslandMusicWidget";
    private static final String CLASS_ISLAND_MUSIC_GLIDE_TARGET = "com.vivo.musicwidgetmix.view.steep.island.IslandMusicWidget$h";
    private static final String CLASS_MUSIC_CONTROL_PANEL = "com.vivo.musicwidgetmix.view.steep.MusicControlPanelView";

    private static final Set<ClassLoader> sHookedLoaders = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private static final Set<Class<?>> sHookedClasses = Collections.newSetFromMap(new ConcurrentHashMap<>());

    private static volatile WeakReference<ImageView> sCurrentCoverRef = null;
    private static volatile WeakReference<View> sCurrentWidgetRef = null;

    // Track identity state
    private static volatile String sLastKnownTrackKey = null;
    private static volatile long sIslandOpenTime = 0;
    private static volatile boolean sIslandExpanded = false;

    // Animation state machine
    private static final int STATE_IDLE = 0;
    private static final int STATE_EXITING = 1;       // Phase 1: 0° -> 90° (showing old cover)
    private static final int STATE_WAITING_AT_90 = 2;  // Edge-on at 90° waiting for new cover
    private static final int STATE_ENTERING = 3;      // Phase 2: -90° -> 0° + wobble (showing new cover)

    private static volatile int sFlipState = STATE_IDLE;
    private static volatile int sPendingDirection = 0; // +1 for next, -1 for prev

    // Deferred cover art delivery
    private static volatile Bitmap sPendingBitmap = null;
    private static volatile Drawable sPendingDrawable = null;
    private static volatile int sPendingResId = 0;
    private static volatile boolean sHasPendingCover = false;
    private static volatile boolean sApplyingPendingCover = false;

    private static volatile Runnable sSafetyTimeoutRunnable = null;
    private static volatile ValueAnimator sCurrentExitAnimator = null;
    private static volatile ValueAnimator sCurrentEnterAnimator = null;

    public static void hook(ClassLoader classLoader) {
        if (classLoader == null || !sHookedLoaders.add(classLoader)) {
            return;
        }

        try {
            hookImageViewSetters(ImageView.class);

            Class<?> widgetCls = XposedHelpers.findClassIfExists(CLASS_ISLAND_MUSIC_WIDGET, classLoader);
            if (widgetCls != null) {
                hookIslandMusicWidget(widgetCls);
            }

            Class<?> targetCls = XposedHelpers.findClassIfExists(CLASS_ISLAND_MUSIC_GLIDE_TARGET, classLoader);
            if (targetCls != null) {
                hookGlideTarget(targetCls);
            }

            Class<?> panelCls = XposedHelpers.findClassIfExists(CLASS_MUSIC_CONTROL_PANEL, classLoader);
            if (panelCls != null) {
                hookControlPanel(panelCls);
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": hook error: " + t);
        }
    }

    public static void hookIslandWidgetInstance(View widgetView) {
        if (widgetView == null) return;
        sCurrentWidgetRef = new WeakReference<>(widgetView);
        hook(widgetView.getClass().getClassLoader());
        try {
            ImageView cover = getCoverView(widgetView);
            if (cover != null) {
                sCurrentCoverRef = new WeakReference<>(cover);
                hookImageViewSetters(cover.getClass());
            }
        } catch (Throwable ignored) {}
    }

    private static synchronized void hookIslandMusicWidget(Class<?> cls) {
        if (!sHookedClasses.add(cls)) return;

        try {
            XposedHelpers.findAndHookMethod(cls, "onPlayNextClicked", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    handleButtonTrackSwitch(param.thisObject, +1);
                }
            });

            XposedHelpers.findAndHookMethod(cls, "onPlayPrevClicked", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    handleButtonTrackSwitch(param.thisObject, -1);
                }
            });

            // Auto-advance check on album path update
            try {
                XposedHelpers.findAndHookMethod(cls, "updateAlbumPath", String.class, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                        String newPath = (String) param.args[0];
                        onTrackOrAlbumChanged(param.thisObject, newPath);
                    }
                });
            } catch (Throwable ignored) {}

            try {
                XposedHelpers.findAndHookMethod(cls, "onMusicCardShowingStateChange", boolean.class, int.class, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        boolean isShow = (boolean) param.args[0];
                        if (isShow) {
                            onIslandCardOpened(param.thisObject);
                        } else {
                            resetFlipState(param.thisObject);
                        }
                    }
                });
            } catch (Throwable ignored) {}

            try {
                XposedHelpers.findAndHookMethod(cls, "initView", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        try {
                            final Object widgetObj = param.thisObject;
                            ImageView cover = (ImageView) XposedHelpers.getObjectField(widgetObj, "albumImageView");
                            if (cover != null) {
                                sCurrentCoverRef = new WeakReference<>(cover);
                                hookImageViewSetters(cover.getClass());
                            }
                            View trackTv = (View) XposedHelpers.getObjectField(widgetObj, "trackNameText");
                            if (trackTv != null) {
                                XposedHelpers.findAndHookMethod(trackTv.getClass(), "setText", CharSequence.class, new XC_MethodHook() {
                                    @Override
                                    protected void afterHookedMethod(MethodHookParam textParam) throws Throwable {
                                        onTrackOrAlbumChanged(widgetObj, null);
                                    }
                                });
                            }
                        } catch (Throwable ignored) {}
                    }
                });
            } catch (Throwable ignored) {}

            XposedBridge.log(TAG + ": Successfully hooked IslandMusicWidget for instant 3D cover flip");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Error hooking IslandMusicWidget: " + t);
        }
    }

    private static synchronized void hookGlideTarget(Class<?> cls) {
        if (!sHookedClasses.add(cls)) return;

        try {
            // Glide target onResourceReady
            try {
                XposedHelpers.findAndHookMethod(cls, "d", Bitmap.class, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                        Bitmap bmp = (Bitmap) param.args[0];
                        ImageView cover = sCurrentCoverRef != null ? sCurrentCoverRef.get() : null;
                        if (cover != null && handleIncomingCover(cover, bmp, null, 0)) {
                            param.setResult(null);
                        }
                    }
                });
            } catch (Throwable ignored) {}

            // Glide target onLoadFailed (delegates to setImageResource)
            try {
                XposedHelpers.findAndHookMethod(cls, "c", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                        ImageView cover = sCurrentCoverRef != null ? sCurrentCoverRef.get() : null;
                        if (cover != null && (sFlipState == STATE_EXITING || sFlipState == STATE_WAITING_AT_90)) {
                        }
                    }
                });
            } catch (Throwable ignored) {}

            XposedBridge.log(TAG + ": Successfully hooked IslandMusicWidget$h Glide target");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Error hooking Glide target: " + t);
        }
    }

    private static synchronized void hookControlPanel(Class<?> cls) {
        if (!sHookedClasses.add(cls)) return;

        try {
            XposedHelpers.findAndHookMethod(cls, "onNextItemClick", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    View panel = (View) param.thisObject;
                    handleButtonTrackSwitch(findParentWidget(panel), +1);
                }
            });

            XposedHelpers.findAndHookMethod(cls, "onPreItemClick", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    View panel = (View) param.thisObject;
                    handleButtonTrackSwitch(findParentWidget(panel), -1);
                }
            });

            XposedBridge.log(TAG + ": Successfully hooked MusicControlPanelView");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Error hooking MusicControlPanelView: " + t);
        }
    }

    private static synchronized void hookImageViewSetters(Class<?> cls) {
        if (!sHookedClasses.add(cls)) return;

        try {
            XposedHelpers.findAndHookMethod(cls, "setImageBitmap", Bitmap.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    if (handleIncomingCover(param.thisObject, (Bitmap) param.args[0], null, 0)) {
                        param.setResult(null); // Defer until 90° flip edge
                    }
                }
            });

            XposedHelpers.findAndHookMethod(cls, "setImageDrawable", Drawable.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    if (handleIncomingCover(param.thisObject, null, (Drawable) param.args[0], 0)) {
                        param.setResult(null); // Defer until 90° flip edge
                    }
                }
            });

            XposedHelpers.findAndHookMethod(cls, "setImageResource", int.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    int resId = (Integer) param.args[0];
                    if (handleIncomingCover(param.thisObject, null, null, resId)) {
                        param.setResult(null); // Defer until 90° flip edge
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Error hooking ImageView setters: " + t);
        }
    }

    /** Defers incoming cover updates until the view reaches 90 deg edge-on. */
    private static boolean handleIncomingCover(Object targetView, Bitmap bitmap, Drawable drawable, int resId) {
        if (sApplyingPendingCover) {
            return false;
        }

        ImageView coverView = sCurrentCoverRef != null ? sCurrentCoverRef.get() : null;
        if (coverView == null || targetView != coverView) {
            return false;
        }

        if (sFlipState == STATE_EXITING) {
            sPendingBitmap = bitmap;
            sPendingDrawable = drawable;
            sPendingResId = resId;
            sHasPendingCover = true;
            return true;
        } else if (sFlipState == STATE_WAITING_AT_90) {
            sPendingBitmap = bitmap;
            sPendingDrawable = drawable;
            sPendingResId = resId;
            sHasPendingCover = true;
            coverView.post(new Runnable() {
                @Override
                public void run() {
                    applyPendingCoverAndLaunchEnter();
                }
            });
            return true;
        }

        return false;
    }

    private static void handleButtonTrackSwitch(Object widgetObj, int direction) {
        if (widgetObj == null) return;
        try {
            View widgetView = (View) widgetObj;
            Context ctx = widgetView.getContext();

            Bundle config = ConfigReader.getConfig(ctx);
            if (config != null && !config.getBoolean(ConfigConstants.KEY_ISLAND_ENABLED, true)) return;
            if (config != null && !config.getBoolean(ConfigConstants.KEY_ISLAND_COVER_FLIP_ANIMATION, true)) return;

            sCurrentWidgetRef = new WeakReference<>(widgetView);
            ImageView coverView = getCoverView(widgetObj);
            if (coverView == null) return;

            sCurrentCoverRef = new WeakReference<>(coverView);
            sPendingDirection = direction;

            start3DFlipWithWobble(coverView, direction);

        } catch (Throwable t) {
            XposedBridge.log(TAG + ": handleButtonTrackSwitch error: " + t);
        }
    }

    private static void onIslandCardOpened(Object widgetObj) {
        sIslandExpanded = true;
        sIslandOpenTime = SystemClock.uptimeMillis();
        sPendingDirection = 0;
        sLastKnownTrackKey = getTrackKey(widgetObj);
        if (widgetObj != null && widgetObj instanceof View) {
            sCurrentWidgetRef = new WeakReference<>((View) widgetObj);
        }
        resetFlipState(widgetObj);
    }

    private static void onTrackOrAlbumChanged(Object widgetObj, String newAlbumPath) {
        if (widgetObj == null) return;
        try {
            String currentKey = getTrackKey(widgetObj);
            if (newAlbumPath != null && !newAlbumPath.isEmpty()) {
                currentKey = currentKey + "|||p:" + newAlbumPath;
            }

            if (sLastKnownTrackKey == null) {
                sLastKnownTrackKey = currentKey;
                return;
            }

            if (currentKey.equals(sLastKnownTrackKey)) {
                return;
            }

            sLastKnownTrackKey = currentKey;

            if (sFlipState != STATE_IDLE) {
                return;
            }

            long now = SystemClock.uptimeMillis();
            // Skip flip right after opening the island
            if (!sIslandExpanded || (now - sIslandOpenTime < 3500)) {
                return;
            }

            if (!isWidgetExpandedAndVisible(widgetObj)) {
                return;
            }

            ImageView coverView = getCoverView(widgetObj);
            if (coverView != null) {
                start3DFlipWithWobble(coverView, +1);
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": onTrackOrAlbumChanged error: " + t);
        }
    }

    private static Object findParentWidget(View childView) {
        if (childView == null) return sCurrentWidgetRef != null ? sCurrentWidgetRef.get() : null;
        ViewParent p = childView.getParent();
        while (p != null) {
            if (p.getClass().getName().contains("IslandMusicWidget")) {
                return p;
            }
            p = p.getParent();
        }
        return sCurrentWidgetRef != null ? sCurrentWidgetRef.get() : childView.getRootView();
    }

    private static ImageView getCoverView(Object widgetObj) {
        if (widgetObj == null) {
            return sCurrentCoverRef != null ? sCurrentCoverRef.get() : null;
        }
        try {
            ImageView cover = (ImageView) XposedHelpers.getObjectField(widgetObj, "albumImageView");
            if (cover != null) {
                sCurrentCoverRef = new WeakReference<>(cover);
                return cover;
            }
        } catch (Throwable ignored) {}

        if (widgetObj instanceof View) {
            View v = (View) widgetObj;
            ImageView cover = v.findViewById(0x7f090052);
            if (cover != null) {
                sCurrentCoverRef = new WeakReference<>(cover);
                return cover;
            }
        }

        return sCurrentCoverRef != null ? sCurrentCoverRef.get() : null;
    }

    private static String getTrackKey(Object widgetObj) {
        if (widgetObj == null) return "";
        try {
            String track = (String) XposedHelpers.getObjectField(widgetObj, "mTrackName");
            String artist = (String) XposedHelpers.getObjectField(widgetObj, "mArtistName");
            String path = (String) XposedHelpers.getObjectField(widgetObj, "albumImagePath");
            String id = (String) XposedHelpers.getObjectField(widgetObj, "mMusicId");
            return (track != null ? track : "") + ":::" +
                   (artist != null ? artist : "") + ":::" +
                   (path != null ? path : "") + ":::" +
                   (id != null ? id : "");
        } catch (Throwable t) {
            return "";
        }
    }

    private static boolean isWidgetExpandedAndVisible(Object widgetObj) {
        if (widgetObj == null) return false;
        try {
            View v = (View) widgetObj;
            if (!v.isShown() || v.getVisibility() != View.VISIBLE) return false;
            try {
                Boolean isShow = (Boolean) XposedHelpers.getObjectField(widgetObj, "mIsShow");
                if (isShow != null && !isShow) return false;
            } catch (Throwable ignored) {}
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void cancelActiveAnimators() {
        if (sCurrentExitAnimator != null) {
            sCurrentExitAnimator.cancel();
            sCurrentExitAnimator = null;
        }
        if (sCurrentEnterAnimator != null) {
            sCurrentEnterAnimator.cancel();
            sCurrentEnterAnimator = null;
        }
    }

    public static void start3DFlipWithWobble(final ImageView coverView, final int direction) {
        if (coverView == null) return;

        coverView.post(new Runnable() {
            @Override
            public void run() {
                try {
                    cancelActiveAnimators();

                    if (sSafetyTimeoutRunnable != null) {
                        coverView.removeCallbacks(sSafetyTimeoutRunnable);
                        sSafetyTimeoutRunnable = null;
                    }

                    float density = coverView.getResources().getDisplayMetrics().density;
                    if (density <= 0) density = 1.0f;

                    coverView.setCameraDistance(4800f * density);
                    coverView.setRotation(0.0f);

                    ViewParent parent = coverView.getParent();
                    if (parent instanceof ViewGroup) {
                        ((ViewGroup) parent).setClipChildren(false);
                        ((ViewGroup) parent).setClipToPadding(false);
                    }

                    int w = coverView.getWidth();
                    int h = coverView.getHeight();
                    if (w > 0 && h > 0) {
                        coverView.setPivotX(w * 0.5f);
                        coverView.setPivotY(h * 0.5f);
                    }

                    sCurrentCoverRef = new WeakReference<>(coverView);
                    sPendingDirection = direction;

                    sPendingBitmap = null;
                    sPendingDrawable = null;
                    sPendingResId = 0;
                    sHasPendingCover = false;
                    sFlipState = STATE_EXITING;

                    final float dirFactor = direction > 0 ? 1.0f : -1.0f;
                    final float exitTargetRotationY = dirFactor * 90.0f;

                    // Phase 1: rotate out to 90 deg
                    ValueAnimator exitAnim = ValueAnimator.ofFloat(0.0f, 1.0f);
                    exitAnim.setDuration(200);
                    exitAnim.setInterpolator(new AccelerateInterpolator(1.2f));
                    exitAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                        @Override
                        public void onAnimationUpdate(ValueAnimator animation) {
                            float t = (Float) animation.getAnimatedValue();
                            coverView.setRotationY(t * exitTargetRotationY);
                            float scale = 1.0f - 0.08f * t; // subtle depth scale to 0.92
                            coverView.setScaleX(scale);
                            coverView.setScaleY(scale);
                            coverView.setAlpha(1.0f - 0.15f * t);
                        }
                    });

                    exitAnim.addListener(new AnimatorListenerAdapter() {
                        @Override
                        public void onAnimationEnd(Animator animation) {
                            sCurrentExitAnimator = null;
                            coverView.setRotationY(exitTargetRotationY); // strictly 90° edge-on

                            if (sHasPendingCover) {
                                applyPendingCoverAndLaunchEnter();
                            } else {
                                sFlipState = STATE_WAITING_AT_90;

                                // Fallback timeout if the new cover takes too long
                                sSafetyTimeoutRunnable = new Runnable() {
                                    @Override
                                    public void run() {
                                        if (sFlipState == STATE_WAITING_AT_90) {
                                            applyPendingCoverAndLaunchEnter();
                                        }
                                    }
                                };
                                coverView.postDelayed(sSafetyTimeoutRunnable, 900);
                            }
                        }
                    });

                    sCurrentExitAnimator = exitAnim;
                    exitAnim.start();

                } catch (Throwable t) {
                    XposedBridge.log(TAG + ": start3DFlipWithWobble run error: " + t);
                }
            }
        });
    }

    private static void applyPendingCoverAndLaunchEnter() {
        final ImageView coverView = sCurrentCoverRef != null ? sCurrentCoverRef.get() : null;
        if (coverView == null) {
            sFlipState = STATE_IDLE;
            return;
        }

        if (sSafetyTimeoutRunnable != null) {
            coverView.removeCallbacks(sSafetyTimeoutRunnable);
            sSafetyTimeoutRunnable = null;
        }

        // Apply new cover seamlessly while edge-on at 90°:
        sApplyingPendingCover = true;
        try {
            if (sPendingBitmap != null) {
                coverView.setImageBitmap(sPendingBitmap);
            } else if (sPendingDrawable != null) {
                coverView.setImageDrawable(sPendingDrawable);
            } else if (sPendingResId != 0) {
                coverView.setImageResource(sPendingResId);
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Error applying pending cover at 90°: " + t);
        } finally {
            sApplyingPendingCover = false;
            sPendingBitmap = null;
            sPendingDrawable = null;
            sPendingResId = 0;
            sHasPendingCover = false;
        }

        final float dirFactor = sPendingDirection != 0 ? (sPendingDirection > 0 ? 1f : -1f) : 1f;
        final float enterStartRotationY = -dirFactor * 90.0f;

        completeEnterWithWobble(coverView, enterStartRotationY, dirFactor);
    }

    public static void completeEnterWithWobble(final ImageView coverView, final float startAngleY, final float dirFactor) {
        if (coverView == null) {
            sFlipState = STATE_IDLE;
            return;
        }

        coverView.post(new Runnable() {
            @Override
            public void run() {
                try {
                    sFlipState = STATE_ENTERING;

                    coverView.setRotationY(startAngleY);
                    coverView.setRotation(0.0f);
                    coverView.setScaleX(0.92f);
                    coverView.setScaleY(0.92f);
                    coverView.setAlpha(0.85f);

                    final float overshootY = -startAngleY * 0.052f;

                    // Phase 2: rotate in from -90 deg with damped wobble
                    ValueAnimator enterAnim = ValueAnimator.ofFloat(0.0f, 1.0f);
                    enterAnim.setDuration(340);
                    enterAnim.setInterpolator(new LinearInterpolator());
                    enterAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                        @Override
                        public void onAnimationUpdate(ValueAnimator animation) {
                            float t = (Float) animation.getAnimatedValue();
                            float rotY;
                            float scale;
                            float alpha;

                            if (t < 0.45f) {
                                // Smooth swing from -90° past 0° to overshoot (+4.7°)
                                float p = t / 0.45f;
                                float ease = 1.0f - (float) Math.pow(1.0f - p, 2.2);
                                rotY = startAngleY * (1.0f - ease) + overshootY * ease;
                                scale = 0.92f + 0.10f * ease; // smoothly reaches 1.02
                                alpha = 0.85f + 0.15f * ease;
                            } else {
                                // Soft physical spring wobble ("качание") settling smoothly to 0°
                                float p = (t - 0.45f) / 0.55f; // 0.0 to 1.0
                                float decay = (float) Math.exp(-4.5 * p);
                                float wave = (float) Math.cos(p * 2.2 * Math.PI);

                                rotY = overshootY * decay * wave;
                                scale = 1.0f + 0.02f * decay * (float) Math.cos(p * 2.5 * Math.PI);
                                alpha = 1.0f;
                            }

                            coverView.setRotationY(rotY);
                            coverView.setRotation(0.0f); // strictly upright
                            coverView.setScaleX(scale);
                            coverView.setScaleY(scale);
                            coverView.setAlpha(alpha);
                        }
                    });

                    enterAnim.addListener(new AnimatorListenerAdapter() {
                        @Override
                        public void onAnimationEnd(Animator animation) {
                            sCurrentEnterAnimator = null;
                            sFlipState = STATE_IDLE;
                            // Clean final resting state
                            coverView.setRotationY(0.0f);
                            coverView.setRotation(0.0f);
                            coverView.setScaleX(1.0f);
                            coverView.setScaleY(1.0f);
                            coverView.setAlpha(1.0f);
                        }
                    });

                    sCurrentEnterAnimator = enterAnim;
                    enterAnim.start();

                } catch (Throwable t) {
                    XposedBridge.log(TAG + ": completeEnterWithWobble error: " + t);
                    sFlipState = STATE_IDLE;
                }
            }
        });
    }

    public static void resetFlipState(Object widgetObj) {
        try {
            cancelActiveAnimators();
            if (sSafetyTimeoutRunnable != null) {
                ImageView coverView = sCurrentCoverRef != null ? sCurrentCoverRef.get() : null;
                if (coverView != null) coverView.removeCallbacks(sSafetyTimeoutRunnable);
                sSafetyTimeoutRunnable = null;
            }
            ImageView cover = getCoverView(widgetObj);
            if (cover != null) {
                cover.setRotationY(0.0f);
                cover.setRotation(0.0f);
                cover.setScaleX(1.0f);
                cover.setScaleY(1.0f);
                cover.setAlpha(1.0f);
            }
            sFlipState = STATE_IDLE;
            sPendingBitmap = null;
            sPendingDrawable = null;
            sPendingResId = 0;
            sHasPendingCover = false;
            sPendingDirection = 0;
        } catch (Throwable ignored) {}
    }
}
