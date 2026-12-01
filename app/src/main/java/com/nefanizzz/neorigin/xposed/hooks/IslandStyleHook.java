package com.nefanizzz.neorigin.xposed.hooks;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;

import java.io.File;
import java.io.InputStream;

import com.nefanizzz.neorigin.ConfigConstants;
import com.nefanizzz.neorigin.xposed.ConfigReader;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Customizes Dynamic Island ring progress, border glow, ambient spot glow, and expanded background. */
public class IslandStyleHook {

    private static final String TAG = "NeOrigin-IslandStyle";

    private static final String CLASS_CIRCLE_PROGRESS_BAR = "com.vivo.island.widget.CircleProgressBar";
    private static final String CLASS_CONTAINER_ANIMATOR = "com.vivo.island.animation.ContainerAnimatorCommon";
    private static final String CLASS_CAPSULE_CONTAINER = "com.vivo.island.view.DynamicCapsuleContainer";
    private static final String CLASS_BASE_LINEAR_LAYOUT = "com.vivo.island.template.AtomIslandBaseLinearLayout";
    private static final String CLASS_CAPSULE_CONTENT_VIEW = "com.vivo.island.view.CapsuleContentView";
    private static final String CLASS_ISLAND_MUSIC_WAVE_VIEW = "com.vivo.island.widget.music.IslandMusicWaveView";
    private static final String CLASS_ATOM_MAIN_RIGHT_TEMPLATE = "com.vivo.island.template.AtomMainIslandRightTemplate";
    private static final String CLASS_WAVE_ANIMATOR = "com.vivo.island.widget.music.WaveAnimator";
    private static final String CLASS_DISPLAY_CONTROLLER = "com.vivo.island.data.AtomIslandDisplayController";
    private static final String CLASS_REMOTE_MUSIC_MANAGER = "com.vivo.island.music.RemoteMusicManager";
    private static final String CLASS_ISLAND_MUSIC_WIDGET = "com.vivo.musicwidgetmix.view.steep.island.IslandMusicWidget";

    private static final int[] RAINBOW_COLORS = new int[]{
            0xFFFF1A1A, 0xFFFF8800, 0xFFFFFF00, 0xFF00FF66,
            0xFF00E5FF, 0xFF2979FF, 0xFFAA00FF, 0xFFFF1A1A
    };

    private static final int[] NEON_COLORS = new int[]{
            0xFF00F0FF, 0xFFFF007F, 0xFF7000FF, 0xFF00F0FF
    };

    private static final int[] COMET_COLORS = new int[]{
            0x00FFFFFF, 0x00FFFFFF, 0x2200E5FF, 0x8800E5FF, 0xFFFFFFFF, 0x8800E5FF, 0x00FFFFFF
    };

    private static final int[] AURORA_COLORS = new int[]{
            0xFFFFD700, 0xFF00E676, 0xFF1DE9B6, 0xFFFFAB00, 0xFFFFD700
    };

    private static Paint sCometPaint = null;
    private static Paint sEdgeGlowPaint = null;
    private static Paint sSpotPaint = null;
    private static Paint sOutsideTextPaint = null;
    private static Paint sWavePaint = null;
    private static Paint sCrestPaint = null;
    private static Paint sStardustPaint = null;
    private static Paint sBeamPaint = null;
    private static Paint sPrismPaint = null;
    private static final Path sWavePath1 = new Path();
    private static final Path sWavePath2 = new Path();
    private static final Path sWaveCrest = new Path();

    private static volatile boolean sProgressHooked = false;
    private static volatile boolean sAnimatorHooked = false;
    private static volatile boolean sContainerHooked = false;
    private static volatile boolean sBaseLayoutHooked = false;
    private static volatile boolean sCapsuleContentHooked = false;
    private static volatile boolean sMusicWaveHooked = false;
    private static volatile boolean sWaveAnimatorHooked = false;
    private static volatile boolean sTemplateHooked = false;
    private static volatile boolean sDisplayControllerHooked = false;

    private static volatile long sLastCardBgDrawTime = 0;

    // Music Equalizer Beat State
    private static volatile boolean sMusicPlaying = false;
    private static volatile long sLastMusicBeatTime = 0;
    private static volatile float sBeatEnergy = 0.5f;

    // Smooth Music Color Transition State
    private static volatile int sTargetMusicColor = 0xFF00E5FF;
    private static volatile int sCurrentMusicColor = 0xFF00E5FF;
    private static volatile long sLastColorFrameTime = 0;

    public static synchronized void updateMusicColor(int newColor) {
        if (newColor != 0 && (newColor & 0x00FFFFFF) != 0) {
            // Ensure fully opaque RGB representation
            int opaqueColor = newColor | 0xFF000000;
            if (sTargetMusicColor != opaqueColor) {
                sTargetMusicColor = opaqueColor;
                sLastColorFrameTime = SystemClock.uptimeMillis();
            }
        }
    }

    public static int getAnimatedMusicColor() {
        int target = sTargetMusicColor;
        int current = sCurrentMusicColor;
        if (current == target) {
            return target;
        }

        long now = SystemClock.uptimeMillis();
        long dt = sLastColorFrameTime > 0 ? (now - sLastColorFrameTime) : 16;
        sLastColorFrameTime = now;
        if (dt <= 0) dt = 16;
        if (dt > 100) dt = 100;

        // Exponential smoothing (~300ms half-life)
        float factor = 1.0f - (float) Math.exp(-dt / 250.0);
        factor = Math.max(0.01f, Math.min(1.0f, factor));

        int blended = blendColor(current, target, factor);
        if (Math.abs(Color.red(blended) - Color.red(target)) <= 1 &&
            Math.abs(Color.green(blended) - Color.green(target)) <= 1 &&
            Math.abs(Color.blue(blended) - Color.blue(target)) <= 1) {
            blended = target;
        }
        sCurrentMusicColor = blended;
        return blended;
    }

    private static int blendColor(int from, int to, float ratio) {
        int r = (int) (Color.red(from) + (Color.red(to) - Color.red(from)) * ratio);
        int g = (int) (Color.green(from) + (Color.green(to) - Color.green(from)) * ratio);
        int b = (int) (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * ratio);
        return Color.rgb(r, g, b);
    }

    public static void hook(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!"com.android.systemui".equals(lpparam.packageName) &&
            !"com.vivo.systemuiplugin".equals(lpparam.packageName)) {
            return;
        }

        ClassLoader cl = lpparam.classLoader;

        // 1. Hook CircleProgressBar
        Class<?> barCls = XposedHelpers.findClassIfExists(CLASS_CIRCLE_PROGRESS_BAR, cl);
        if (barCls != null) hookProgressBarClass(barCls);

        // 2. Hook ContainerAnimatorCommon (drawBounds draws the native capsule/card bounds path)
        Class<?> animCls = XposedHelpers.findClassIfExists(CLASS_CONTAINER_ANIMATOR, cl);
        if (animCls != null) hookContainerAnimatorClass(animCls);

        // 3. Hook DynamicCapsuleContainer
        Class<?> contCls = XposedHelpers.findClassIfExists(CLASS_CAPSULE_CONTAINER, cl);
        if (contCls != null) hookCapsuleContainerClass(contCls);

        // 4. Hook AtomIslandBaseLinearLayout
        Class<?> baseCls = XposedHelpers.findClassIfExists(CLASS_BASE_LINEAR_LAYOUT, cl);
        if (baseCls != null) hookBaseLayoutClass(baseCls);

        // 5. Hook IslandMusicWaveView (for Dynamic Music Equalizer / Beat detection)
        Class<?> waveCls = XposedHelpers.findClassIfExists(CLASS_ISLAND_MUSIC_WAVE_VIEW, cl);
        if (waveCls != null) hookMusicWaveClass(waveCls);

        // 6. Hook WaveAnimator (for instant setColors)
        Class<?> waveAnimCls = XposedHelpers.findClassIfExists(CLASS_WAVE_ANIMATOR, cl);
        if (waveAnimCls != null) hookWaveAnimatorClass(waveAnimCls);

        // 7. Hook AtomMainIslandRightTemplate (for immediate capsule data updates)
        Class<?> templateCls = XposedHelpers.findClassIfExists(CLASS_ATOM_MAIN_RIGHT_TEMPLATE, cl);
        if (templateCls != null) hookTemplateClass(templateCls);

        // 8. Hook AtomIslandDisplayController (for real-time island change dispatch)
        Class<?> displayCls = XposedHelpers.findClassIfExists(CLASS_DISPLAY_CONTROLLER, cl);
        if (displayCls != null) hookDisplayControllerClass(displayCls);

        // 9. Hook CapsuleContentView
        Class<?> capContentCls = XposedHelpers.findClassIfExists(CLASS_CAPSULE_CONTENT_VIEW, cl);
        if (capContentCls != null) hookCapsuleContentViewClass(capContentCls);

        // 10. Hook RemoteMusicManager & 3D Cover Flip
        try {
            MusicCoverFlipHook.hook(cl);
            Class<?> rmmCls = XposedHelpers.findClassIfExists(CLASS_REMOTE_MUSIC_MANAGER, cl);
            if (rmmCls != null) {
                XposedHelpers.findAndHookMethod(rmmCls, "getIslandMusicWidget", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        View widget = (View) param.getResult();
                        if (widget != null) {
                            MusicCoverFlipHook.hookIslandWidgetInstance(widget);
                        }
                    }
                });
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Error hooking RemoteMusicManager: " + t);
        }

        // Listen for dynamically loaded classes
        try {
            XposedHelpers.findAndHookMethod(ClassLoader.class, "loadClass", String.class, boolean.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    String name = (String) param.args[0];
                    if (CLASS_CIRCLE_PROGRESS_BAR.equals(name)) {
                        Class<?> cls = (Class<?>) param.getResult();
                        if (cls != null) hookProgressBarClass(cls);
                    } else if (CLASS_CONTAINER_ANIMATOR.equals(name)) {
                        Class<?> cls = (Class<?>) param.getResult();
                        if (cls != null) hookContainerAnimatorClass(cls);
                    } else if (CLASS_CAPSULE_CONTAINER.equals(name)) {
                        Class<?> cls = (Class<?>) param.getResult();
                        if (cls != null) hookCapsuleContainerClass(cls);
                    } else if (CLASS_BASE_LINEAR_LAYOUT.equals(name)) {
                        Class<?> cls = (Class<?>) param.getResult();
                        if (cls != null) hookBaseLayoutClass(cls);
                    } else if (CLASS_CAPSULE_CONTENT_VIEW.equals(name)) {
                        Class<?> cls = (Class<?>) param.getResult();
                        if (cls != null) hookCapsuleContentViewClass(cls);
                    } else if (CLASS_ISLAND_MUSIC_WAVE_VIEW.equals(name)) {
                        Class<?> cls = (Class<?>) param.getResult();
                        if (cls != null) hookMusicWaveClass(cls);
                    } else if (CLASS_WAVE_ANIMATOR.equals(name)) {
                        Class<?> cls = (Class<?>) param.getResult();
                        if (cls != null) hookWaveAnimatorClass(cls);
                    } else if (CLASS_ATOM_MAIN_RIGHT_TEMPLATE.equals(name)) {
                        Class<?> cls = (Class<?>) param.getResult();
                        if (cls != null) hookTemplateClass(cls);
                    } else if (CLASS_DISPLAY_CONTROLLER.equals(name)) {
                        Class<?> cls = (Class<?>) param.getResult();
                        if (cls != null) hookDisplayControllerClass(cls);
                    } else if (CLASS_ISLAND_MUSIC_WIDGET.equals(name)) {
                        Class<?> cls = (Class<?>) param.getResult();
                        if (cls != null) MusicCoverFlipHook.hook(cls.getClassLoader());
                    } else if (CLASS_REMOTE_MUSIC_MANAGER.equals(name)) {
                        Class<?> cls = (Class<?>) param.getResult();
                        if (cls != null) {
                            try {
                                XposedHelpers.findAndHookMethod(cls, "getIslandMusicWidget", new XC_MethodHook() {
                                    @Override
                                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                                        View widget = (View) param.getResult();
                                        if (widget != null) {
                                            MusicCoverFlipHook.hookIslandWidgetInstance(widget);
                                        }
                                    }
                                });
                            } catch (Throwable ignored) {}
                        }
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Error hooking loadClass: " + t);
        }
    }

    // CircleProgressBar ring customization
    private synchronized static void hookProgressBarClass(Class<?> cls) {
        if (sProgressHooked) return;
        sProgressHooked = true;

        try {
            XposedHelpers.findAndHookMethod(cls, "onDraw", Canvas.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    View view = (View) param.thisObject;
                    Context ctx = view.getContext();
                    Bundle config = ConfigReader.getConfig(ctx);
                    if (config != null && !config.getBoolean(ConfigConstants.KEY_ISLAND_ENABLED, true)) return;

                    int style = config != null ? config.getInt(ConfigConstants.KEY_ISLAND_RING_STYLE, 0) : 0;
                    int thickness = config != null ? config.getInt(ConfigConstants.KEY_ISLAND_RING_THICKNESS, 0) : 0;
                    boolean percentOutside = config != null && config.getBoolean(ConfigConstants.KEY_ISLAND_DOWNLOAD_PERCENT_OUTSIDE, false);

                    if (percentOutside) {
                        try {
                            String content = (String) XposedHelpers.getObjectField(param.thisObject, "mProgressContent");
                            if (content != null && !content.isEmpty()) {
                                param.setObjectExtra("saved_content", content);
                                XposedHelpers.setObjectField(param.thisObject, "mProgressContent", "");
                            }
                            ViewParent p = view.getParent();
                            if (p instanceof ViewGroup) {
                                ((ViewGroup) p).setClipChildren(false);
                                ((ViewGroup) p).setClipToPadding(false);
                                ViewParent gp = p.getParent();
                                if (gp instanceof ViewGroup) {
                                    ((ViewGroup) gp).setClipChildren(false);
                                    ((ViewGroup) gp).setClipToPadding(false);
                                }
                            }
                        } catch (Throwable ignored) {}
                    }

                    Paint progressPaint = (Paint) XposedHelpers.getObjectField(param.thisObject, "mProgressPaint");
                    Paint bgPaint = (Paint) XposedHelpers.getObjectField(param.thisObject, "mBgPaint");

                    if (progressPaint == null) return;

                    // Apply thickness
                    float strokeW = 7.0f;
                    if (thickness == 1) strokeW = 4.5f; // Thin
                    else if (thickness == 2) strokeW = 10.0f; // Thick

                    progressPaint.setStrokeWidth(strokeW);
                    if (bgPaint != null) {
                        bgPaint.setStrokeWidth(strokeW - 0.5f);
                    }

                    int width = view.getWidth();
                    int height = view.getHeight();
                    if (width <= 0 || height <= 0) return;

                    float cx = width / 2.0f;
                    float cy = height / 2.0f;

                    switch (style) {
                        case 1: { // Rainbow Sweep
                            float rot = (SystemClock.uptimeMillis() / 6f) % 360f;
                            Matrix matrix = new Matrix();
                            matrix.postRotate(rot, cx, cy);
                            SweepGradient sg = new SweepGradient(cx, cy, RAINBOW_COLORS, null);
                            sg.setLocalMatrix(matrix);
                            progressPaint.setShader(sg);
                            progressPaint.setAlpha(255);
                            break;
                        }
                        case 2: { // Chasing Comet
                            progressPaint.setShader(null);
                            progressPaint.setAlpha(255);
                            break;
                        }
                        case 3: { // Neon Cyberpunk
                            float rot = (SystemClock.uptimeMillis() / 8f) % 360f;
                            Matrix matrix = new Matrix();
                            matrix.postRotate(rot, cx, cy);
                            SweepGradient sg = new SweepGradient(cx, cy, NEON_COLORS, null);
                            sg.setLocalMatrix(matrix);
                            progressPaint.setShader(sg);
                            progressPaint.setAlpha(255);
                            break;
                        }
                        case 4: { // Pulse Glow
                            float phase = (float) ((Math.sin(SystemClock.uptimeMillis() / 220.0) + 1.0) / 2.0);
                            int alpha = (int) (140 + phase * 115);
                            progressPaint.setShader(null);
                            progressPaint.setAlpha(alpha);
                            break;
                        }
                        default: { // Normal
                            progressPaint.setShader(null);
                            progressPaint.setAlpha(255);
                            break;
                        }
                    }
                }

                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    View view = (View) param.thisObject;
                    Canvas canvas = (Canvas) param.args[0];
                    Context ctx = view.getContext();
                    Bundle config = ConfigReader.getConfig(ctx);
                    if (config != null && !config.getBoolean(ConfigConstants.KEY_ISLAND_ENABLED, true)) return;

                    // Restore & render outside percentage before the circle
                    String savedContent = (String) param.getObjectExtra("saved_content");
                    if (savedContent != null && !savedContent.isEmpty()) {
                        XposedHelpers.setObjectField(param.thisObject, "mProgressContent", savedContent);
                        RectF rect = (RectF) XposedHelpers.getObjectField(param.thisObject, "mProgressRect");
                        if (rect != null && canvas != null) {
                            if (sOutsideTextPaint == null) {
                                sOutsideTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                                sOutsideTextPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                                sOutsideTextPaint.setColor(Color.WHITE);
                            }
                            float circleH = rect.height() > 0 ? rect.height() : (view.getHeight() > 0 ? view.getHeight() : 44.0f);
                            float targetSize = circleH * 0.42f; // slightly larger percentage font
                            sOutsideTextPaint.setTextSize(targetSize);

                            float textW = sOutsideTextPaint.measureText(savedContent);
                            Paint.FontMetrics fm = sOutsideTextPaint.getFontMetrics();
                            float baseline = rect.centerY() - (fm.ascent + fm.descent) / 2f;
                            float x = rect.left - textW - 8.0f; // placed fully left of the ring with clearance
                            canvas.drawText(savedContent, x, baseline, sOutsideTextPaint);
                        }
                    }

                    int style = config != null ? config.getInt(ConfigConstants.KEY_ISLAND_RING_STYLE, 0) : 0;

                    if (style == 2) { // Chasing Comet effect
                        int width = view.getWidth();
                        int height = view.getHeight();
                        if (width > 0 && height > 0) {
                            Paint progressPaint = (Paint) XposedHelpers.getObjectField(param.thisObject, "mProgressPaint");
                            float strokeW = progressPaint != null ? progressPaint.getStrokeWidth() : 7.0f;
                            float bgW = strokeW / 2.0f;
                            RectF rect = new RectF(bgW, bgW, width - bgW, height - bgW);

                            float cometAngle = -90.0f + ((SystemClock.uptimeMillis() % 1300) / 1300.0f) * 360.0f;

                            if (sCometPaint == null) {
                                sCometPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                                sCometPaint.setStyle(Paint.Style.STROKE);
                                sCometPaint.setStrokeCap(Paint.Cap.ROUND);
                                sCometPaint.setColor(Color.WHITE);
                            }
                            sCometPaint.setStrokeWidth(strokeW * 1.25f);
                            canvas.drawArc(rect, cometAngle, 40.0f, false, sCometPaint);
                        }
                    }

                    if (style != 0) {
                        view.postInvalidateOnAnimation();
                    }
                }
            });

            XposedBridge.log(TAG + ": Hooked CircleProgressBar onDraw successfully!");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking CircleProgressBar: " + t);
        }
    }

    // Dynamic Island border glow
    private synchronized static void hookContainerAnimatorClass(Class<?> cls) {
        if (sAnimatorHooked) return;
        sAnimatorHooked = true;

        try {
            XposedHelpers.findAndHookMethod(cls, "drawBounds", Canvas.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    Canvas canvas = (Canvas) param.args[0];
                    Object mainCapsule = XposedHelpers.getObjectField(param.thisObject, "mMainCapsule");
                    View containerView = (View) XposedHelpers.getObjectField(param.thisObject, "mContainer");
                    if (mainCapsule == null || canvas == null) return;

                    Context ctx = containerView != null ? containerView.getContext() : null;
                    Bundle config = ConfigReader.getConfig(ctx);
                    if (config == null || !config.getBoolean(ConfigConstants.KEY_ISLAND_ENABLED, true)) return;

                    int edgeStyle = config.getInt(ConfigConstants.KEY_ISLAND_EDGE_GLOW_STYLE, 0);
                    int spotStyle = config.getInt(ConfigConstants.KEY_ISLAND_SPOT_GLOW_STYLE, 0);
                    boolean bgEnabled = config.getBoolean(ConfigConstants.KEY_ISLAND_EXPANDED_BG_ENABLED, false);
                    if (edgeStyle <= 0 && spotStyle <= 0 && !bgEnabled) return;

                    Path bounds = null;
                    try {
                        bounds = (Path) XposedHelpers.getObjectField(param.thisObject, "mStrokePathMain");
                    } catch (Throwable ignored) {}
                    if (bounds == null || bounds.isEmpty()) {
                        try {
                            bounds = (Path) XposedHelpers.getObjectField(mainCapsule, "mBounds");
                        } catch (Throwable ignored) {}
                    }
                    if (bounds == null || bounds.isEmpty()) {
                        try {
                            bounds = (Path) XposedHelpers.callMethod(mainCapsule, "getBoundsPath");
                        } catch (Throwable ignored) {}
                    }
                    if (bounds == null) return;

                    float expandFraction = 0f;
                    try {
                        expandFraction = (float) XposedHelpers.callMethod(mainCapsule, "getExpandFraction");
                    } catch (Throwable ignored) {}

                    boolean drewSomething = false;

                    // 0. Dynamic Island Expanded Background Image (Кастомный фон позади кнопок и контента)
                    if (bgEnabled) {
                        RectF boundsRect = new RectF();
                        bounds.computeBounds(boundsRect, true);

                        // Only draw when expanded! Collapsed capsule is small (~30-45dp), expanded is card-sized
                        boolean isExpanded = expandFraction > 0.05f || boundsRect.height() > 180f;
                        if (isExpanded) {
                            Bitmap bgBmp = getIslandBgBitmap(ctx);
                            if (bgBmp != null) {
                                int alphaPercent = config.getInt(ConfigConstants.KEY_ISLAND_EXPANDED_BG_ALPHA, 80);
                                drawExpandedIslandBackground(canvas, bounds, boundsRect, bgBmp, alphaPercent, expandFraction);
                                drewSomething = true;
                            }
                        }
                    }

                    // 1. Dynamic Island Ambient Spot Glow (Мягкое переливание динамического острова пятнами)
                    if (spotStyle > 0) {
                        boolean spotPersist = config.getBoolean(ConfigConstants.KEY_ISLAND_SPOT_GLOW_EXPANDED, true);
                        if (spotPersist || expandFraction <= 0.5f) {
                            boolean spotOnlyMusic = config.getBoolean(ConfigConstants.KEY_ISLAND_SPOT_GLOW_ONLY_MUSIC, false);
                            boolean isMusicActive = sMusicPlaying || (SystemClock.uptimeMillis() - sLastMusicBeatTime < 2500);
                            if (!spotOnlyMusic || isMusicActive) {
                                int spotSize = config.getInt(ConfigConstants.KEY_ISLAND_SPOT_GLOW_SIZE, 0);
                                int spotSpeed = config.getInt(ConfigConstants.KEY_ISLAND_SPOT_GLOW_SPEED, 1);
                                int spotAlpha = config.getInt(ConfigConstants.KEY_ISLAND_SPOT_GLOW_ALPHA, 75);
                                drawIslandSpotGlow(canvas, bounds, spotStyle, spotSize, spotSpeed, spotAlpha);
                                drewSomething = true;
                            }
                        }
                    }

                    // 2. Island Outer Edge / Border Glow (Переливание граней)
                    if (edgeStyle > 0) {
                        boolean persistExpanded = config.getBoolean(ConfigConstants.KEY_ISLAND_EDGE_GLOW_EXPANDED, true);
                        if (persistExpanded || expandFraction <= 0.5f) {
                            int edgeThick = config.getInt(ConfigConstants.KEY_ISLAND_EDGE_GLOW_WIDTH, 0);
                            float strokeWidth = 7.5f; // Standard ~3.5dp
                            if (edgeThick == 1) strokeWidth = 4.5f; // Thin ~2dp
                            else if (edgeThick == 2) strokeWidth = 12.0f; // Bold ~5.5dp

                            int edgeAlpha = config.getInt(ConfigConstants.KEY_ISLAND_SPOT_GLOW_ALPHA, 75);
                            drawEdgeGlow(canvas, bounds, edgeStyle, strokeWidth, edgeAlpha);
                            drewSomething = true;
                        }
                    }

                    if (containerView != null && (spotStyle > 0 || edgeStyle > 0 || (bgEnabled && expandFraction > 0f && expandFraction < 1f))) {
                        containerView.postInvalidateOnAnimation();
                    }
                }
            });
            XposedBridge.log(TAG + ": Hooked ContainerAnimatorCommon.drawBounds successfully!");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking ContainerAnimatorCommon: " + t);
        }
    }

    private synchronized static void hookMusicWaveClass(Class<?> cls) {
        if (sMusicWaveHooked) return;
        sMusicWaveHooked = true;

        try {
            XposedHelpers.findAndHookMethod(cls, "onDraw", Canvas.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    try {
                        boolean isStart = false;
                        try {
                            isStart = XposedHelpers.getBooleanField(param.thisObject, "mMusicStart");
                        } catch (Throwable ignored) {}

                        float[] waveVals = null;
                        try {
                            waveVals = (float[]) XposedHelpers.getObjectField(param.thisObject, "mWaveValue");
                        } catch (Throwable ignored) {}

                        int[] colors = null;
                        try {
                            colors = (int[]) XposedHelpers.getObjectField(param.thisObject, "mColors");
                        } catch (Throwable ignored) {}

                        onMusicWaveDraw(isStart, waveVals, colors);
                    } catch (Throwable ignored) {}
                }
            });
            XposedBridge.hookAllMethods(cls, "setColors", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    try {
                        if (param.args != null && param.args.length > 0 && param.args[0] instanceof int[]) {
                            int[] colors = (int[]) param.args[0];
                            if (colors != null && colors.length > 0 && colors[0] != 0) {
                                updateMusicColor(colors[0]);
                            }
                        }
                    } catch (Throwable ignored) {}
                }
            });

            XposedBridge.log(TAG + ": Hooked IslandMusicWaveView onDraw & setColors successfully!");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking IslandMusicWaveView: " + t);
        }
    }

    private static void onMusicWaveDraw(boolean isStart, float[] waveVals, int[] colors) {
        sLastMusicBeatTime = SystemClock.uptimeMillis();
        sMusicPlaying = isStart;

        if (colors != null && colors.length > 0 && colors[0] != 0) {
            updateMusicColor(colors[0]);
        }

        if (waveVals != null && waveVals.length > 0) {
            float sum = 0f;
            for (float f : waveVals) {
                sum += Math.max(0f, f);
            }
            float avg = sum / waveVals.length;
            sBeatEnergy = 0.65f * sBeatEnergy + 0.35f * avg;
        } else {
            sBeatEnergy = 0.5f + 0.3f * (float) Math.sin(SystemClock.uptimeMillis() / 160.0);
        }
    }

    private synchronized static void hookCapsuleContainerClass(Class<?> cls) {
        if (sContainerHooked) return;
        sContainerHooked = true;

        try {
            XposedHelpers.findAndHookMethod(cls, "dispatchDraw", Canvas.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    View view = (View) param.thisObject;
                    Canvas canvas = (Canvas) param.args[0];
                    if (view == null || canvas == null) return;
                    int width = view.getWidth();
                    int height = view.getHeight();
                    if (width <= 0 || height < 120) return;

                    if (SystemClock.uptimeMillis() - sLastCardBgDrawTime < 40) return;

                    Context ctx = view.getContext();
                    Bundle config = ConfigReader.getConfig(ctx);
                    if (config == null || !config.getBoolean(ConfigConstants.KEY_ISLAND_ENABLED, true)) return;
                    if (!config.getBoolean(ConfigConstants.KEY_ISLAND_EXPANDED_BG_ENABLED, false)) return;

                    Bitmap bgBmp = getIslandBgBitmap(ctx);
                    if (bgBmp != null) {
                        int alphaPercent = config.getInt(ConfigConstants.KEY_ISLAND_EXPANDED_BG_ALPHA, 80);
                        float density = ctx.getResources().getDisplayMetrics().density;
                        float radius = Math.min(height / 2f, 28f * density);

                        RectF rfBounds = new RectF(0, 0, width, height);
                        Path pathBounds = new Path();
                        pathBounds.addRoundRect(rfBounds, radius, radius, Path.Direction.CW);

                        drawExpandedIslandBackground(canvas, pathBounds, rfBounds, bgBmp, alphaPercent, 1.0f);
                    }
                }

                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    View view = (View) param.thisObject;
                    Context ctx = view.getContext();
                    Bundle config = ConfigReader.getConfig(ctx);
                    if (config == null || !config.getBoolean(ConfigConstants.KEY_ISLAND_ENABLED, true)) return;

                    int edgeStyle = config.getInt(ConfigConstants.KEY_ISLAND_EDGE_GLOW_STYLE, 0);
                    int spotStyle = config.getInt(ConfigConstants.KEY_ISLAND_SPOT_GLOW_STYLE, 0);
                    if (edgeStyle > 0 || spotStyle > 0) {
                        view.postInvalidateOnAnimation();
                    }
                }
            });
        } catch (Throwable ignored) {}
    }

    private synchronized static void hookBaseLayoutClass(Class<?> cls) {
        if (sBaseLayoutHooked) return;
        sBaseLayoutHooked = true;

        try {
            XposedHelpers.findAndHookMethod(cls, "dispatchDraw", Canvas.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    View view = (View) param.thisObject;
                    Canvas canvas = (Canvas) param.args[0];
                    if (view == null || canvas == null) return;

                    int width = view.getWidth();
                    int height = view.getHeight();
                    if (width <= 0 || height < 120) return; // Only expanded card!

                    Context ctx = view.getContext();
                    Bundle config = ConfigReader.getConfig(ctx);
                    if (config == null || !config.getBoolean(ConfigConstants.KEY_ISLAND_ENABLED, true)) return;

                    boolean bgEnabled = config.getBoolean(ConfigConstants.KEY_ISLAND_EXPANDED_BG_ENABLED, false);
                    if (!bgEnabled) return;

                    Bitmap bgBmp = getIslandBgBitmap(ctx);
                    if (bgBmp != null) {
                        int alphaPercent = config.getInt(ConfigConstants.KEY_ISLAND_EXPANDED_BG_ALPHA, 80);
                        float density = ctx.getResources().getDisplayMetrics().density;
                        float radius = 28f * density;
                        try {
                            Drawable bg = view.getBackground();
                            if (bg instanceof android.graphics.drawable.GradientDrawable) {
                                float r = ((android.graphics.drawable.GradientDrawable) bg).getCornerRadius();
                                if (r > 0) radius = r;
                            }
                        } catch (Throwable ignored) {}
                        radius = Math.min(radius, height / 2f);

                        RectF rfBounds = new RectF(0, 0, width, height);
                        Path pathBounds = new Path();
                        pathBounds.addRoundRect(rfBounds, radius, radius, Path.Direction.CW);

                        drawExpandedIslandBackground(canvas, pathBounds, rfBounds, bgBmp, alphaPercent, 1.0f);
                        sLastCardBgDrawTime = SystemClock.uptimeMillis();
                    }
                }

                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    View view = (View) param.thisObject;
                    Canvas canvas = (Canvas) param.args[0];
                    Context ctx = view.getContext();
                    Bundle config = ConfigReader.getConfig(ctx);
                    if (config == null || !config.getBoolean(ConfigConstants.KEY_ISLAND_ENABLED, true) || canvas == null) return;

                    int edgeStyle = config.getInt(ConfigConstants.KEY_ISLAND_EDGE_GLOW_STYLE, 0);
                    int spotStyle = config.getInt(ConfigConstants.KEY_ISLAND_SPOT_GLOW_STYLE, 0);
                    if (edgeStyle <= 0 && spotStyle <= 0) return;

                    int width = view.getWidth();
                    int height = view.getHeight();
                    if (width <= 0 || height <= 0) return;

                    boolean drewSomething = false;
                    float density = ctx.getResources().getDisplayMetrics().density;
                    float radius = Math.min(height / 2f, 28f * density);

                    // 1. Dynamic Island Ambient Spot Glow inside bounds
                    if (spotStyle > 0) {
                        boolean spotOnlyMusic = config.getBoolean(ConfigConstants.KEY_ISLAND_SPOT_GLOW_ONLY_MUSIC, false);
                        boolean isMusicActive = sMusicPlaying || (SystemClock.uptimeMillis() - sLastMusicBeatTime < 2500);
                        if (!spotOnlyMusic || isMusicActive) {
                            RectF rfBounds = new RectF(0, 0, width, height);
                            Path pathBounds = new Path();
                            pathBounds.addRoundRect(rfBounds, radius, radius, Path.Direction.CW);
                            int spotSize = config.getInt(ConfigConstants.KEY_ISLAND_SPOT_GLOW_SIZE, 0);
                            int spotSpeed = config.getInt(ConfigConstants.KEY_ISLAND_SPOT_GLOW_SPEED, 1);
                            int spotAlpha = config.getInt(ConfigConstants.KEY_ISLAND_SPOT_GLOW_ALPHA, 75);
                            drawIslandSpotGlow(canvas, pathBounds, spotStyle, spotSize, spotSpeed, spotAlpha);
                            drewSomething = true;
                        }
                    }

                    // 2. Island Outer Edge / Border Glow around stroke
                    if (edgeStyle > 0) {
                        int edgeThick = config.getInt(ConfigConstants.KEY_ISLAND_EDGE_GLOW_WIDTH, 0);
                        float strokeWidth = 7.5f;
                        if (edgeThick == 1) strokeWidth = 4.5f;
                        else if (edgeThick == 2) strokeWidth = 12.0f;

                        float inset = strokeWidth / 2f;
                        RectF rf = new RectF(inset, inset, width - inset, height - inset);
                        Path path = new Path();
                        path.addRoundRect(rf, radius, radius, Path.Direction.CW);
                        int spotAlpha = config.getInt(ConfigConstants.KEY_ISLAND_SPOT_GLOW_ALPHA, 75);
                        drawEdgeGlow(canvas, path, edgeStyle, strokeWidth, spotAlpha);
                        drewSomething = true;
                    }

                    if (drewSomething) {
                        view.postInvalidateOnAnimation();
                    }
                }
            });
        } catch (Throwable ignored) {}
    }

    private synchronized static void hookCapsuleContentViewClass(Class<?> cls) {
        if (sCapsuleContentHooked) return;
        sCapsuleContentHooked = true;

        try {
            XposedHelpers.findAndHookMethod(cls, "dispatchDraw", Canvas.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    View view = (View) param.thisObject;
                    Canvas canvas = (Canvas) param.args[0];
                    if (view == null || canvas == null) return;
                    int width = view.getWidth();
                    int height = view.getHeight();
                    if (width <= 0 || height < 120) return;

                    if (SystemClock.uptimeMillis() - sLastCardBgDrawTime < 40) return;

                    Context ctx = view.getContext();
                    Bundle config = ConfigReader.getConfig(ctx);
                    if (config == null || !config.getBoolean(ConfigConstants.KEY_ISLAND_ENABLED, true)) return;
                    if (!config.getBoolean(ConfigConstants.KEY_ISLAND_EXPANDED_BG_ENABLED, false)) return;

                    Bitmap bgBmp = getIslandBgBitmap(ctx);
                    if (bgBmp != null) {
                        int alphaPercent = config.getInt(ConfigConstants.KEY_ISLAND_EXPANDED_BG_ALPHA, 80);
                        float density = ctx.getResources().getDisplayMetrics().density;
                        float radius = Math.min(height / 2f, 28f * density);

                        RectF rfBounds = new RectF(0, 0, width, height);
                        Path pathBounds = new Path();
                        pathBounds.addRoundRect(rfBounds, radius, radius, Path.Direction.CW);

                        drawExpandedIslandBackground(canvas, pathBounds, rfBounds, bgBmp, alphaPercent, 1.0f);
                    }
                }
            });
        } catch (Throwable ignored) {}
    }

    private synchronized static void hookWaveAnimatorClass(Class<?> cls) {
        if (sWaveAnimatorHooked) return;
        sWaveAnimatorHooked = true;

        try {
            XposedBridge.hookAllMethods(cls, "setColors", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    try {
                        if (param.args != null && param.args.length > 0 && param.args[0] instanceof int[]) {
                            int[] colors = (int[]) param.args[0];
                            if (colors != null && colors.length > 0 && colors[0] != 0) {
                                updateMusicColor(colors[0]);
                            }
                        }
                    } catch (Throwable ignored) {}
                }
            });
            XposedBridge.log(TAG + ": Hooked WaveAnimator setColors successfully!");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking WaveAnimator: " + t);
        }
    }

    private synchronized static void hookTemplateClass(Class<?> cls) {
        if (sTemplateHooked) return;
        sTemplateHooked = true;

        try {
            XposedBridge.hookAllMethods(cls, "updateView", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    try {
                        if (param.args != null && param.args.length > 0 && param.args[0] != null) {
                            extractWaveColorsFromBean(param.args[0]);
                        }
                    } catch (Throwable ignored) {}
                }
            });
            XposedBridge.log(TAG + ": Hooked AtomMainIslandRightTemplate.updateView successfully!");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking AtomMainIslandRightTemplate: " + t);
        }
    }

    private synchronized static void hookDisplayControllerClass(Class<?> cls) {
        if (sDisplayControllerHooked) return;
        sDisplayControllerHooked = true;

        try {
            // Hook onInfoReceive(AtomIslandsBean main, AtomIslandsBean card, AtomIslandsBean side)
            XposedBridge.hookAllMethods(cls, "onInfoReceive", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    try {
                        if (param.args != null) {
                            for (Object arg : param.args) {
                                if (arg != null) {
                                    extractWaveColorsFromBean(arg);
                                }
                            }
                        }
                    } catch (Throwable ignored) {}
                }
            });

            // Hook updateRealToShow(ArrayList<AtomIslandsBean> list)
            XposedBridge.hookAllMethods(cls, "updateRealToShow", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    try {
                        if (param.args != null && param.args.length > 0 && param.args[0] instanceof Iterable) {
                            for (Object item : (Iterable<?>) param.args[0]) {
                                if (item != null) {
                                    extractWaveColorsFromBean(item);
                                }
                            }
                        }
                    } catch (Throwable ignored) {}
                }
            });

            XposedBridge.log(TAG + ": Hooked AtomIslandDisplayController successfully!");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking AtomIslandDisplayController: " + t);
        }
    }

    private static void extractWaveColorsFromBean(Object bean) {
        if (bean == null) return;
        try {
            // Check waveColor field or getWaveColor()
            Object waveColObj = null;
            try {
                waveColObj = XposedHelpers.callMethod(bean, "getWaveColor");
            } catch (Throwable ignored) {
                try {
                    waveColObj = XposedHelpers.getObjectField(bean, "waveColor");
                } catch (Throwable ignored2) {}
            }

            if (waveColObj instanceof Iterable) {
                for (Object c : (Iterable<?>) waveColObj) {
                    if (c instanceof Integer) {
                        int col = (Integer) c;
                        if (col != 0) {
                            updateMusicColor(col);
                            break;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    private static void drawEdgeGlow(Canvas canvas, Path bounds, int edgeStyle, float strokeWidth, int spotAlpha) {
        if (bounds == null || canvas == null) return;

        RectF rect = new RectF();
        bounds.computeBounds(rect, true);
        if (rect.isEmpty()) return;

        float cx = rect.centerX();
        float cy = rect.centerY();

        if (sEdgeGlowPaint == null) {
            sEdgeGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            sEdgeGlowPaint.setStyle(Paint.Style.STROKE);
            sEdgeGlowPaint.setStrokeCap(Paint.Cap.ROUND);
            sEdgeGlowPaint.setStrokeJoin(Paint.Join.ROUND);
        }

        sEdgeGlowPaint.setStrokeWidth(strokeWidth);
        float alphaScale = Math.max(0.0f, Math.min(1.0f, spotAlpha / 100.0f));
        if (alphaScale <= 0f) return;
        int targetAlpha = Math.round(255 * alphaScale);

        switch (edgeStyle) {
            case 1: { // Rainbow Sweep
                float rot = (SystemClock.uptimeMillis() / 7f) % 360f;
                Matrix m = new Matrix();
                m.postRotate(rot, cx, cy);
                SweepGradient sg = new SweepGradient(cx, cy, RAINBOW_COLORS, null);
                sg.setLocalMatrix(m);
                sEdgeGlowPaint.setShader(sg);
                sEdgeGlowPaint.setAlpha(targetAlpha);
                canvas.drawPath(bounds, sEdgeGlowPaint);
                break;
            }
            case 2: { // Chasing Comet
                float rot = (SystemClock.uptimeMillis() / 4.5f) % 360f;
                Matrix m = new Matrix();
                m.postRotate(rot, cx, cy);
                SweepGradient sg = new SweepGradient(cx, cy, COMET_COLORS, null);
                sg.setLocalMatrix(m);
                sEdgeGlowPaint.setShader(sg);
                sEdgeGlowPaint.setAlpha(targetAlpha);
                canvas.drawPath(bounds, sEdgeGlowPaint);
                break;
            }
            case 3: { // Neon Cyberpunk
                float rot = (SystemClock.uptimeMillis() / 9f) % 360f;
                Matrix m = new Matrix();
                m.postRotate(rot, cx, cy);
                SweepGradient sg = new SweepGradient(cx, cy, NEON_COLORS, null);
                sg.setLocalMatrix(m);
                sEdgeGlowPaint.setShader(sg);
                sEdgeGlowPaint.setAlpha(targetAlpha);
                canvas.drawPath(bounds, sEdgeGlowPaint);
                break;
            }
            case 4: { // Pulse Glow
                float phase = (float) ((Math.sin(SystemClock.uptimeMillis() / 200.0) + 1.0) / 2.0);
                int alpha = (int) ((110 + phase * 145) * alphaScale);
                sEdgeGlowPaint.setShader(null);
                sEdgeGlowPaint.setColor(0xFF00E5FF);
                sEdgeGlowPaint.setAlpha(alpha);
                canvas.drawPath(bounds, sEdgeGlowPaint);
                break;
            }
            case 5: { // Golden Aurora
                float rot = (SystemClock.uptimeMillis() / 11f) % 360f;
                Matrix m = new Matrix();
                m.postRotate(rot, cx, cy);
                SweepGradient sg = new SweepGradient(cx, cy, AURORA_COLORS, null);
                sg.setLocalMatrix(m);
                sEdgeGlowPaint.setShader(sg);
                sEdgeGlowPaint.setAlpha(targetAlpha);
                canvas.drawPath(bounds, sEdgeGlowPaint);
                break;
            }
            case 6: { // Music Chasing Comet (Бегающий импульс музыки)
                int baseCol = getAnimatedMusicColor();
                int r = Color.red(baseCol);
                int g = Color.green(baseCol);
                int b = Color.blue(baseCol);

                int headCol = 0xFFFFFFFF;
                int glowCol = Color.argb(0x88, r, g, b);
                int tailCol = Color.argb(0x22, r, g, b);
                int trans = Color.argb(0, r, g, b);

                int[] cometMusicColors = new int[] {
                        trans, trans, tailCol, glowCol, headCol, glowCol, trans
                };

                float rot = (SystemClock.uptimeMillis() / 4.5f) % 360f;
                Matrix m = new Matrix();
                m.postRotate(rot, cx, cy);
                SweepGradient sg = new SweepGradient(cx, cy, cometMusicColors, null);
                sg.setLocalMatrix(m);
                sEdgeGlowPaint.setShader(sg);
                sEdgeGlowPaint.setAlpha(targetAlpha);
                sEdgeGlowPaint.setStrokeWidth(strokeWidth);
                canvas.drawPath(bounds, sEdgeGlowPaint);
                break;
            }
            case 7: { // Dual Twin Comets (Cyan & Magenta orbiting 180° opposite)
                float rot = (SystemClock.uptimeMillis() / 4.0f) % 360f;
                Matrix m = new Matrix();
                m.postRotate(rot, cx, cy);
                int[] dualColors = new int[]{
                        0x00000000, 0x2200E5FF, 0xAA00E5FF, 0xFFFFFFFF, 0x8800E5FF, 0x00000000,
                        0x00000000, 0x22FF007F, 0xAAFF007F, 0xFFFFFFFF, 0x88FF007F, 0x00000000
                };
                SweepGradient sg = new SweepGradient(cx, cy, dualColors, null);
                sg.setLocalMatrix(m);
                sEdgeGlowPaint.setShader(sg);
                sEdgeGlowPaint.setAlpha(targetAlpha);
                sEdgeGlowPaint.setStrokeWidth(strokeWidth);
                canvas.drawPath(bounds, sEdgeGlowPaint);
                break;
            }
            case 8: { // Prism Crystal
                float rot = (SystemClock.uptimeMillis() / 8.0f) % 360f;
                Matrix m = new Matrix();
                m.postRotate(rot, cx, cy);
                int[] crystalColors = new int[]{
                        0xFFFFFFFF, 0xFF80D8FF, 0xFFEA80FC, 0xFFFFD180, 0xFFA7FFEB, 0xFFFFFFFF
                };
                SweepGradient sg = new SweepGradient(cx, cy, crystalColors, null);
                sg.setLocalMatrix(m);
                sEdgeGlowPaint.setShader(sg);
                sEdgeGlowPaint.setAlpha(targetAlpha);
                sEdgeGlowPaint.setStrokeWidth(strokeWidth);
                canvas.drawPath(bounds, sEdgeGlowPaint);
                break;
            }
            default:
                break;
        }
    }

    private static int scaleAlpha(int color, float scale) {
        int a = Math.round(Color.alpha(color) * scale);
        a = Math.max(0, Math.min(255, a));
        return (color & 0x00FFFFFF) | (a << 24);
    }

    /** Draws ambient light spots inside the Dynamic Island capsule. */
    private static void drawIslandSpotGlow(Canvas canvas, Path bounds, int spotStyle, int spotSize, int speedMode, int spotAlpha) {
        if (bounds == null || canvas == null || spotStyle <= 0) return;

        if (spotStyle >= 7) {
            drawAdvancedIslandVisuals(canvas, bounds, spotStyle, spotSize, speedMode, spotAlpha);
            return;
        }

        RectF rect = new RectF();
        bounds.computeBounds(rect, true);
        if (rect.isEmpty()) return;

        float width = rect.width();
        float height = rect.height();
        if (width <= 0 || height <= 0) return;

        long now = SystemClock.uptimeMillis();
        boolean isMusicActive = sMusicPlaying || (now - sLastMusicBeatTime < 2500);

        // Speed multiplier: 0: Smooth, 1: Bouncy Steam, 2: Turbo Beats
        float speedMul = 1.0f;
        if (speedMode == 1) speedMul = 2.8f;
        else if (speedMode == 2) speedMul = 4.2f;

        // Dynamic Beat factor: causes the spots to bounce rhythmically
        float energy = isMusicActive ? Math.max(0.2f, Math.min(1.0f, sBeatEnergy)) : 0.35f;
        float beatScale = 1.0f + energy * 0.40f;
        float beatBounceY = (energy - 0.35f) * height * 0.40f;

        // 1. Calculate radius filling a soft, noticeable region of the island
        float baseRadius;
        if (spotSize == 1) { // Medium
            baseRadius = Math.max(height * 1.35f, Math.min(width * 0.42f, 220f));
        } else if (spotSize == 2) { // Wide
            baseRadius = Math.max(height * 1.80f, Math.min(width * 0.55f, 300f));
        } else { // 0: Compact
            baseRadius = Math.max(height * 0.95f, Math.min(width * 0.32f, 150f));
        }

        // 2. Energetic non-linear floating positions + Beat bounce
        // Spot 1 (Left vapor blob)
        float t1 = (float) ((now * speedMul) / 1100.0);
        float t2 = (float) ((now * speedMul) / 720.0);
        float x1 = rect.left + width * (0.22f + 0.16f * (float) Math.sin(t1) + 0.08f * (float) Math.cos(t2));
        float y1 = rect.top + height * (0.50f + 0.30f * (float) Math.sin(t2)) - beatBounceY;
        float r1 = baseRadius * beatScale * (0.92f + 0.18f * (float) Math.sin((now * speedMul) / 600.0));

        // Spot 2 (Right vapor blob)
        float t4 = (float) ((now * speedMul) / 1250.0);
        float t5 = (float) ((now * speedMul) / 840.0);
        float x2 = rect.right - width * (0.20f + 0.15f * (float) Math.cos(t4) - 0.07f * (float) Math.sin(t5));
        float y2 = rect.top + height * (0.50f + 0.30f * (float) Math.cos(t5)) + beatBounceY;
        float r2 = baseRadius * 0.88f * beatScale * (0.90f + 0.20f * (float) Math.cos((now * speedMul) / 700.0));

        // Spot 3 (Central dancing steam puff)
        float t6 = (float) ((now * speedMul) / 950.0);
        float x3 = rect.centerX() + width * 0.10f * (float) Math.sin(t6);
        float y3 = rect.centerY() - beatBounceY * 1.25f;
        float r3 = baseRadius * 0.75f * (0.85f + 0.45f * energy);

        // 3. Resolve colors for chosen style (luminous ambient center: ~0xDD / ~87%, mid: ~0x55 / ~33%, outer: 0x00)
        int c1Center, c1Mid, c2Center, c2Mid, c3Center, c3Mid;

        switch (spotStyle) {
            case 1: // Northern Lights (Aurora) - Emerald & Violet
                c1Center = 0xDD00E676; // Emerald green
                c1Mid    = 0x5500BFA5;
                c2Center = 0xDDAA00FF; // Violet
                c2Mid    = 0x557C4DFF;
                c3Center = 0xDD00E5FF; // Electric cyan core
                c3Mid    = 0x4400E676;
                break;
            case 2: // Sunset Haze (Sunset Aura) - Peach & Rose Gold
                c1Center = 0xDDFF7043; // Warm peach
                c1Mid    = 0x55FF8A65;
                c2Center = 0xDDFF4081; // Rose pink
                c2Mid    = 0x55F48FB1;
                c3Center = 0xDDFFD54F; // Golden center
                c3Mid    = 0x44FF8A65;
                break;
            case 3: // Deep Space (Deep Nebula) - Cyan & Indigo
                c1Center = 0xDD00E5FF; // Electric cyan
                c1Mid    = 0x5500B0FF;
                c2Center = 0xDD536DFE; // Deep indigo
                c2Mid    = 0x553D5AFE;
                c3Center = 0xDD7C4DFF;
                c3Mid    = 0x4400E5FF;
                break;
            case 4: // Moonlight Opal - Silver Lunar & Lavender
                c1Center = 0xDDE0E0E0; // Lunar silver
                c1Mid    = 0x5590A4AE;
                c2Center = 0xDDD1C4E9; // Soft lavender
                c2Mid    = 0x55B39DDB;
                c3Center = 0xDDF5F5F5;
                c3Mid    = 0x44B0BEC5;
                break;
            case 5: // Dynamic Album Glow - Harmonious palette derived from album art
                int albumCol = getAnimatedMusicColor();
                if (albumCol == 0) {
                    albumCol = AodMusicCoverHook.getDominantColor();
                }
                if (albumCol == 0) {
                    albumCol = 0xFFFF7043; // Warm peach default
                }
                int red = Color.red(albumCol);
                int green = Color.green(albumCol);
                int blue = Color.blue(albumCol);
                c1Center = Color.argb(0xDD, red, green, blue);
                c1Mid    = Color.argb(0x55, red, green, blue);

                float[] hsv1 = new float[3];
                Color.colorToHSV(albumCol, hsv1);
                // Spot 2: Pure harmonic monochromatic shift (same hue, slightly deeper tone)
                hsv1[1] = Math.max(0.35f, Math.min(1.0f, hsv1[1] * 0.92f));
                hsv1[2] = Math.max(0.40f, Math.min(1.0f, hsv1[2] * 0.88f));
                int col2 = Color.HSVToColor(hsv1);
                c2Center = Color.argb(0xD0, Color.red(col2), Color.green(col2), Color.blue(col2));
                c2Mid    = Color.argb(0x50, Color.red(col2), Color.green(col2), Color.blue(col2));

                float[] hsv2 = new float[3];
                Color.colorToHSV(albumCol, hsv2);
                // Spot 3: Pure harmonic monochromatic shift (same hue, brighter highlight)
                hsv2[1] = Math.max(0.25f, Math.min(1.0f, hsv2[1] * 0.75f));
                hsv2[2] = Math.min(1.0f, hsv2[2] * 1.15f);
                int col3 = Color.HSVToColor(hsv2);
                c3Center = Color.argb(0xC8, Color.red(col3), Color.green(col3), Color.blue(col3));
                c3Mid    = Color.argb(0x40, Color.red(col3), Color.green(col3), Color.blue(col3));
                break;
            case 6: // Prism Mist - Spectral drift
                float hueA = (now / 28f) % 360f;
                float hueB = (hueA + 75f) % 360f;
                float hueC = (hueA + 150f) % 360f;
                int colA = Color.HSVToColor(new float[]{hueA, 0.85f, 1.0f});
                int colB = Color.HSVToColor(new float[]{hueB, 0.85f, 1.0f});
                int colC = Color.HSVToColor(new float[]{hueC, 0.85f, 1.0f});
                c1Center = Color.argb(0xD8, Color.red(colA), Color.green(colA), Color.blue(colA));
                c1Mid    = Color.argb(0x55, Color.red(colA), Color.green(colA), Color.blue(colA));
                c2Center = Color.argb(0xD0, Color.red(colB), Color.green(colB), Color.blue(colB));
                c2Mid    = Color.argb(0x50, Color.red(colB), Color.green(colB), Color.blue(colB));
                c3Center = Color.argb(0xC8, Color.red(colC), Color.green(colC), Color.blue(colC));
                c3Mid    = Color.argb(0x40, Color.red(colC), Color.green(colC), Color.blue(colC));
                break;
            default:
                return;
        }

        float alphaScale = Math.max(0.0f, Math.min(1.0f, spotAlpha / 100.0f));
        if (alphaScale <= 0f) return;
        c1Center = scaleAlpha(c1Center, alphaScale);
        c1Mid    = scaleAlpha(c1Mid, alphaScale);
        c2Center = scaleAlpha(c2Center, alphaScale);
        c2Mid    = scaleAlpha(c2Mid, alphaScale);
        c3Center = scaleAlpha(c3Center, alphaScale);
        c3Mid    = scaleAlpha(c3Mid, alphaScale);

        if (sSpotPaint == null) {
            sSpotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            sSpotPaint.setStyle(Paint.Style.FILL);
        }

        // Clip strictly within the island bounds path so the spots do not bleed outside the island!
        canvas.save();
        try {
            canvas.clipPath(bounds);

            // Draw Spot 1 (Left Blob)
            if (r1 > 4f) {
                RadialGradient rg1 = new RadialGradient(x1, y1, r1,
                        new int[]{c1Center, c1Mid, 0x00000000},
                        new float[]{0.0f, 0.55f, 1.0f},
                        Shader.TileMode.CLAMP);
                sSpotPaint.setShader(rg1);
                canvas.drawCircle(x1, y1, r1, sSpotPaint);
            }

            // Draw Spot 2 (Right Blob)
            if (r2 > 4f) {
                RadialGradient rg2 = new RadialGradient(x2, y2, r2,
                        new int[]{c2Center, c2Mid, 0x00000000},
                        new float[]{0.0f, 0.55f, 1.0f},
                        Shader.TileMode.CLAMP);
                sSpotPaint.setShader(rg2);
                canvas.drawCircle(x2, y2, r2, sSpotPaint);
            }

            // Draw Spot 3 (Central Dancing Steam Puff)
            if (r3 > 4f) {
                RadialGradient rg3 = new RadialGradient(x3, y3, r3,
                        new int[]{c3Center, c3Mid, 0x00000000},
                        new float[]{0.0f, 0.50f, 1.0f},
                        Shader.TileMode.CLAMP);
                sSpotPaint.setShader(rg3);
                canvas.drawCircle(x3, y3, r3, sSpotPaint);
            }
        } finally {
            canvas.restore();
        }
    }

    private static void drawAdvancedIslandVisuals(Canvas canvas, Path bounds, int spotStyle, int spotSize, int speedMode, int spotAlpha) {
        if (bounds == null || canvas == null) return;

        RectF rect = new RectF();
        bounds.computeBounds(rect, true);
        if (rect.isEmpty()) return;

        float width = rect.width();
        float height = rect.height();
        if (width <= 0 || height <= 0) return;

        long now = SystemClock.uptimeMillis();
        boolean isMusicActive = sMusicPlaying || (now - sLastMusicBeatTime < 2500);

        float speedMul = 1.0f;
        if (speedMode == 1) speedMul = 2.2f;
        else if (speedMode == 2) speedMul = 3.6f;

        float alphaScale = Math.max(0.0f, Math.min(1.0f, spotAlpha / 100.0f));
        if (alphaScale <= 0f) return;

        float energy = isMusicActive ? Math.max(0.2f, Math.min(1.0f, sBeatEnergy)) : 0.35f;

        if (sWavePaint == null) {
            sWavePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            sWavePaint.setStyle(Paint.Style.FILL);
        }
        if (sCrestPaint == null) {
            sCrestPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            sCrestPaint.setStyle(Paint.Style.STROKE);
            sCrestPaint.setStrokeCap(Paint.Cap.ROUND);
            sCrestPaint.setStrokeJoin(Paint.Join.ROUND);
        }
        if (sStardustPaint == null) {
            sStardustPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            sStardustPaint.setStyle(Paint.Style.FILL);
        }
        if (sBeamPaint == null) {
            sBeamPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            sBeamPaint.setStyle(Paint.Style.FILL);
        }
        if (sPrismPaint == null) {
            sPrismPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            sPrismPaint.setStyle(Paint.Style.FILL);
        }

        canvas.save();
        try {
            canvas.clipPath(bounds);

            switch (spotStyle) {
                case 7:   // Неоновая жидкая волна (Liquid Wave)
                case 8: { // Волна в цвет трека (Dynamic Music Wave)
                    int colGradTop, colGradMid, colGradBottom, colCrest;
                    if (spotStyle == 8) {
                        int musicCol = getAnimatedMusicColor();
                        if (musicCol == 0) musicCol = AodMusicCoverHook.getDominantColor();
                        if (musicCol == 0) musicCol = 0xFF00E5FF;
                        int r = Color.red(musicCol);
                        int g = Color.green(musicCol);
                        int b = Color.blue(musicCol);
                        colGradTop = scaleAlpha(Color.argb(0xDD, r, g, b), alphaScale);
                        colGradMid = scaleAlpha(Color.argb(0x66, r, g, b), alphaScale);
                        colGradBottom = 0x00000000;
                        colCrest = scaleAlpha(0xFFFFFFFF, alphaScale * 0.9f);
                    } else {
                        // Style 7: Electric Cyan to Neon Purple
                        colGradTop = scaleAlpha(0xDD00E5FF, alphaScale);
                        colGradMid = scaleAlpha(0x777C4DFF, alphaScale);
                        colGradBottom = 0x00000000;
                        colCrest = scaleAlpha(0xEE80D8FF, alphaScale * 0.95f);
                    }

                    float fillHeightPercent = 0.50f;
                    if (spotSize == 1) fillHeightPercent = 0.65f;
                    else if (spotSize == 2) fillHeightPercent = 0.85f;

                    float baseY = rect.bottom - height * fillHeightPercent;
                    float amp1 = (height * 0.18f) * (0.8f + 0.5f * energy);
                    float amp2 = amp1 * 0.65f;
                    float tWave1 = (now * speedMul) / 600.0f;
                    float tWave2 = (now * speedMul) / 450.0f;

                    // 1. Primary undulating wave
                    sWavePath1.reset();
                    sWaveCrest.reset();
                    sWavePath1.moveTo(rect.left, rect.bottom + 5f);
                    int steps = 28;
                    float dx = width / steps;

                    for (int i = 0; i <= steps; i++) {
                        float curX = rect.left + i * dx;
                        float normX = (float) i / steps;
                        float curY = baseY
                                + (float) Math.sin(normX * 6.28f * 1.5f + tWave1) * amp1
                                + (float) Math.cos(normX * 6.28f * 2.8f - tWave2) * (amp1 * 0.35f);
                        if (i == 0) {
                            sWavePath1.lineTo(curX, curY);
                            sWaveCrest.moveTo(curX, curY);
                        } else {
                            sWavePath1.lineTo(curX, curY);
                            sWaveCrest.lineTo(curX, curY);
                        }
                    }
                    sWavePath1.lineTo(rect.right, rect.bottom + 5f);
                    sWavePath1.close();

                    LinearGradient lg = new LinearGradient(
                            rect.left, baseY - amp1, rect.left, rect.bottom,
                            new int[]{colGradTop, colGradMid, colGradBottom},
                            new float[]{0.0f, 0.55f, 1.0f},
                            Shader.TileMode.CLAMP
                    );
                    sWavePaint.setShader(lg);
                    canvas.drawPath(sWavePath1, sWavePaint);

                    // Wave Crest glowing edge
                    sCrestPaint.setShader(null);
                    sCrestPaint.setColor(colCrest);
                    sCrestPaint.setStrokeWidth(3.5f * (1.0f + 0.3f * energy));
                    canvas.drawPath(sWaveCrest, sCrestPaint);

                    // Secondary layer wave (offset phase, translucent depth)
                    sWavePath2.reset();
                    sWavePath2.moveTo(rect.left, rect.bottom + 5f);
                    for (int i = 0; i <= steps; i++) {
                        float curX = rect.left + i * dx;
                        float normX = (float) i / steps;
                        float curY = baseY + height * 0.08f
                                + (float) Math.cos(normX * 6.28f * 2.0f - tWave1 * 1.3f) * amp2;
                        if (i == 0) sWavePath2.lineTo(curX, curY);
                        else sWavePath2.lineTo(curX, curY);
                    }
                    sWavePath2.lineTo(rect.right, rect.bottom + 5f);
                    sWavePath2.close();

                    int secColor = (spotStyle == 8)
                            ? scaleAlpha(0x55FFFFFF, alphaScale * 0.6f)
                            : scaleAlpha(0x66FF007F, alphaScale * 0.65f);
                    sWavePaint.setShader(null);
                    sWavePaint.setColor(secColor);
                    canvas.drawPath(sWavePath2, sWavePaint);
                    break;
                }

                case 9: { // Звёздная пыль / Светлячки (Cosmic Stardust)
                    int particleCount = 16;
                    for (int i = 0; i < particleCount; i++) {
                        float speedI = 0.55f + (i % 5) * 0.22f;
                        float t = ((now * speedMul * speedI) / 1000.0f) + i * 1.618f;

                        // Lissajous smooth orbital paths inside capsule
                        float px = rect.left + width * (0.08f + 0.84f * (0.5f + 0.46f * (float) Math.sin(t * 0.8f + i * 1.3f)));
                        float py = rect.top + height * (0.12f + 0.76f * (0.5f + 0.42f * (float) Math.cos(t * 1.25f + i * 0.7f)));

                        // Organic twinkling alpha
                        float twinkle = (float) (0.35f + 0.65f * Math.abs(Math.sin(t * 2.5f + i * 2.0f)));
                        int baseAlpha = Math.round(255 * alphaScale * twinkle);

                        // Particle radius (pulsates with energy)
                        float pr = (1.8f + (i % 4) * 1.3f) * (1.0f + 0.35f * energy);

                        int pColor;
                        switch (i % 4) {
                            case 0: pColor = 0xFF00E5FF; break; // Cyan
                            case 1: pColor = 0xFFFFD700; break; // Golden Starlight
                            case 2: pColor = 0xFFE040FB; break; // Neon Orchid
                            default: pColor = 0xFFFFFFFF; break; // Diamond White
                        }

                        // Soft outer halo
                        sStardustPaint.setShader(null);
                        sStardustPaint.setColor(pColor);
                        sStardustPaint.setAlpha(baseAlpha / 4);
                        canvas.drawCircle(px, py, pr * 2.6f, sStardustPaint);

                        // Bright core
                        sStardustPaint.setAlpha(baseAlpha);
                        canvas.drawCircle(px, py, pr, sStardustPaint);
                    }
                    break;
                }

                case 10: { // Кибер-лазер / Плазменный горизонт (Cyber Laser Beam)
                    float tScan = (now * speedMul) / 700.0f;
                    float beamY = rect.top + height * (0.28f + 0.44f * (0.5f + 0.5f * (float) Math.sin(tScan)));
                    float beamH = Math.max(14f, height * 0.35f);

                    // 1. Horizontal glowing beam slit
                    LinearGradient beamGrad = new LinearGradient(
                            rect.left, beamY - beamH / 2f, rect.left, beamY + beamH / 2f,
                            new int[]{0x00000000, scaleAlpha(0xBB00F0FF, alphaScale), 0x00000000},
                            new float[]{0.0f, 0.5f, 1.0f},
                            Shader.TileMode.CLAMP
                    );
                    sBeamPaint.setShader(beamGrad);
                    canvas.drawRect(rect.left, beamY - beamH / 2f, rect.right, beamY + beamH / 2f, sBeamPaint);

                    // 2. High-intensity traveling scanner lens flare
                    float tFlare = (now * speedMul) / 480.0f;
                    float flareX = rect.left + width * (0.12f + 0.76f * (0.5f + 0.5f * (float) Math.sin(tFlare)));
                    float flareR = Math.max(35f, height * 0.85f * (1.0f + 0.3f * energy));

                    RadialGradient flareGrad = new RadialGradient(
                            flareX, beamY, flareR,
                            new int[]{scaleAlpha(0xFFFFFFFF, alphaScale), scaleAlpha(0x8800E5FF, alphaScale), 0x00000000},
                            new float[]{0.0f, 0.45f, 1.0f},
                            Shader.TileMode.CLAMP
                    );
                    sBeamPaint.setShader(flareGrad);
                    canvas.drawCircle(flareX, beamY, flareR, sBeamPaint);

                    // 3. Sharp razor core laser line
                    sBeamPaint.setShader(null);
                    sBeamPaint.setColor(scaleAlpha(0xFFFFFFFF, alphaScale * 0.9f));
                    canvas.drawRect(rect.left, beamY - 1.2f, rect.right, beamY + 1.2f, sBeamPaint);
                    break;
                }

                case 11: { // Световые занавесы Авроры (Aurora Curtains)
                    int numCurtains = 5;
                    float curtainWidth = width * 0.28f;
                    for (int k = 0; k < numCurtains; k++) {
                        float tCurtain = (now * speedMul) / 800.0f + k * 1.15f;
                        float shiftX = (float) Math.sin(tCurtain) * (width * 0.12f);
                        float cx = rect.left + width * (0.10f + k * 0.20f) + shiftX;

                        int cTop, cMid, cBot;
                        if (k % 2 == 0) {
                            cTop = scaleAlpha(0xCC00E676, alphaScale); // Emerald
                            cMid = scaleAlpha(0x991DE9B6, alphaScale); // Teal
                            cBot = scaleAlpha(0x22AA00FF, alphaScale); // Violet fade
                        } else {
                            cTop = scaleAlpha(0xCC7C4DFF, alphaScale); // Violet
                            cMid = scaleAlpha(0x9900E5FF, alphaScale); // Electric cyan
                            cBot = scaleAlpha(0x1100E676, alphaScale);
                        }

                        LinearGradient lgCurtain = new LinearGradient(
                                cx, rect.top, cx, rect.bottom,
                                new int[]{cTop, cMid, cBot, 0x00000000},
                                new float[]{0.0f, 0.45f, 0.85f, 1.0f},
                                Shader.TileMode.CLAMP
                        );
                        sWavePaint.setShader(lgCurtain);
                        float halfW = (curtainWidth / 2f) * (0.85f + 0.25f * (float) Math.cos(tCurtain * 1.3f));
                        canvas.drawRoundRect(cx - halfW, rect.top, cx + halfW, rect.bottom, halfW, halfW, sWavePaint);
                    }
                    break;
                }

                case 12: { // Голографический спектр / Призма (Holographic Prism)
                    float span = width * 1.4f;
                    float shift = ((now * speedMul * 0.22f) % span) - (span * 0.2f);

                    int[] prismColors = new int[]{
                            0x00000000,
                            scaleAlpha(0x6680D8FF, alphaScale), // Soft Cyan
                            scaleAlpha(0x88EA80FC, alphaScale), // Soft Violet/Pink
                            scaleAlpha(0x99FFE57F, alphaScale), // Soft Gold
                            scaleAlpha(0x88B9F6CA, alphaScale), // Soft Mint
                            scaleAlpha(0xDDFFFFFF, alphaScale), // Crisp Specular Gleam
                            scaleAlpha(0x6680D8FF, alphaScale),
                            0x00000000
                    };
                    float[] positions = new float[]{0.0f, 0.18f, 0.35f, 0.50f, 0.65f, 0.78f, 0.88f, 1.0f};

                    Matrix rotMatrix = new Matrix();
                    rotMatrix.postRotate(32f, rect.centerX(), rect.centerY());
                    rotMatrix.postTranslate(shift - (width * 0.3f), 0);

                    LinearGradient prismGrad = new LinearGradient(
                            rect.left, rect.centerY(), rect.left + span, rect.centerY(),
                            prismColors, positions, Shader.TileMode.CLAMP
                    );
                    prismGrad.setLocalMatrix(rotMatrix);

                    sPrismPaint.setShader(prismGrad);
                    canvas.drawRect(rect, sPrismPaint);
                    break;
                }

                case 13: { // Огненная плазма (Solar Flare)
                    int plumes = 4;
                    float plumeWidth = width * 0.26f;
                    for (int j = 0; j < plumes; j++) {
                        float tPlume = (now * speedMul) / 500.0f + j * 1.4f;
                        float px = rect.left + width * (0.16f + j * 0.22f) + (float) Math.sin(tPlume * 1.2f) * (width * 0.05f);
                        float plumeH = (height * 0.78f) * (0.65f + 0.35f * (float) Math.sin(tPlume)) * (1.0f + 0.45f * energy);
                        float topY = rect.bottom - plumeH;

                        LinearGradient fireGrad = new LinearGradient(
                                px, rect.bottom, px, topY,
                                new int[]{
                                        scaleAlpha(0xDDB71C1C, alphaScale), // Deep Crimson base
                                        scaleAlpha(0xEEFF6D00, alphaScale), // Radiant Amber
                                        scaleAlpha(0xFFFFD600, alphaScale), // Solar Yellow
                                        0x00FFD600
                                },
                                new float[]{0.0f, 0.45f, 0.85f, 1.0f},
                                Shader.TileMode.CLAMP
                        );
                        sWavePaint.setShader(fireGrad);
                        float halfW = (plumeWidth / 2f) * (0.8f + 0.3f * (float) Math.cos(tPlume * 0.9f));
                        canvas.drawRoundRect(px - halfW, topY, px + halfW, rect.bottom, halfW, halfW, sWavePaint);
                    }
                    break;
                }
            }
        } finally {
            canvas.restore();
        }
    }

    // Dynamic Island expanded background image & opacity
    private static volatile Bitmap sIslandBgBitmap = null;
    private static volatile long sIslandBgLastModified = 0;
    private static volatile long sLastCheckTime = 0;

    private static Bitmap getIslandBgBitmap(Context context) {
        long now = SystemClock.uptimeMillis();
        if (sIslandBgBitmap != null && now - sLastCheckTime < 2500) {
            return sIslandBgBitmap;
        }
        sLastCheckTime = now;

        try {
            File f = new File(ConfigConstants.ISLAND_BG_GLOBAL_PATH);
            if (f.exists() && f.length() > 0) {
                long lastMod = f.lastModified();
                if (sIslandBgBitmap != null && sIslandBgLastModified == lastMod) {
                    return sIslandBgBitmap;
                }
                Bitmap bmp = BitmapFactory.decodeFile(f.getAbsolutePath());
                if (bmp != null) {
                    sIslandBgBitmap = bmp;
                    sIslandBgLastModified = lastMod;
                    return bmp;
                }
            } else if (context != null) {
                try (InputStream is = context.getContentResolver().openInputStream(ConfigConstants.URI_ISLAND_BG)) {
                    if (is != null) {
                        Bitmap bmp = BitmapFactory.decodeStream(is);
                        if (bmp != null) {
                            sIslandBgBitmap = bmp;
                            return bmp;
                        }
                    }
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}

        sIslandBgBitmap = null;
        return null;
    }

    private static void drawExpandedIslandBackground(Canvas canvas, Path bounds, RectF boundsRect, Bitmap bmp, int alphaPercent, float expandFraction) {
        if (canvas == null || bounds == null || bmp == null || bmp.isRecycled()) return;
        if (boundsRect.width() <= 0 || boundsRect.height() <= 0) return;

        canvas.save();
        try {
            canvas.clipPath(bounds);

            Matrix matrix = new Matrix();
            float bmpW = bmp.getWidth();
            float bmpH = bmp.getHeight();
            float scale;
            float dx = 0, dy = 0;

            if (bmpW * boundsRect.height() > boundsRect.width() * bmpH) {
                scale = boundsRect.height() / bmpH;
                dx = (boundsRect.width() - bmpW * scale) * 0.5f;
            } else {
                scale = boundsRect.width() / bmpW;
                dy = (boundsRect.height() - bmpH * scale) * 0.5f;
            }

            matrix.setScale(scale, scale);
            matrix.postTranslate(boundsRect.left + dx, boundsRect.top + dy);

            float animFactor = expandFraction > 0f ? Math.min(1.0f, expandFraction) : 1.0f;
            int alpha = (int) (255 * (alphaPercent / 100.0f) * animFactor);
            alpha = Math.max(0, Math.min(255, alpha));

            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            p.setAlpha(alpha);

            canvas.drawBitmap(bmp, matrix, p);
        } catch (Throwable ignored) {
        } finally {
            canvas.restore();
        }
    }
}
