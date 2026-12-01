package com.nefanizzz.neorigin.xposed.hooks;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.os.Bundle;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.nefanizzz.neorigin.ConfigConstants;
import com.nefanizzz.neorigin.xposed.ConfigReader;
import com.nefanizzz.neorigin.xposed.SoftRebootExecutor;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class PowerMenuHook {

    private static final String TAG = "NeOrigin-PowerMenu";
    private static final String TARGET_DIALOG_CLASS =
            "com.vivo.systemuiplugin.systemui.statusbar.globalactions.VivoShutdownActionDialog";

    private static volatile boolean sIsDialogHooked = false;

    public static void hook(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!"com.android.systemui".equals(lpparam.packageName) &&
            !"com.vivo.systemuiplugin".equals(lpparam.packageName)) {
            return;
        }

        Class<?> dialogCls = XposedHelpers.findClassIfExists(TARGET_DIALOG_CLASS, lpparam.classLoader);
        if (dialogCls != null) {
            hookShutdownDialog(dialogCls);
        } else {
            XposedHelpers.findAndHookMethod(ClassLoader.class, "loadClass", String.class, boolean.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    if (sIsDialogHooked) return;
                    String className = (String) param.args[0];
                    if (TARGET_DIALOG_CLASS.equals(className)) {
                        Class<?> loadedClass = (Class<?>) param.getResult();
                        if (loadedClass != null) {
                            hookShutdownDialog(loadedClass);
                        }
                    }
                }
            });
        }
    }

    private synchronized static void hookShutdownDialog(Class<?> dialogCls) {
        if (sIsDialogHooked) return;
        sIsDialogHooked = true;
        XposedBridge.log(TAG + ": VivoShutdownActionDialog detected. Installing Power Menu hooks...");

        try {
            // Hook enterAnimator to force mShowUpdate = true (reveals the 4th slider)
            XposedHelpers.findAndHookMethod(dialogCls, "enterAnimator", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    Bundle conf = ConfigReader.getConfig(null);
                    boolean powerMaster = conf == null || conf.getBoolean(ConfigConstants.KEY_POWER_ENABLED, true);
                    boolean sliderEnabled = conf == null || conf.getBoolean(ConfigConstants.KEY_POWER_SLIDER_ENABLED, true);
                    if (powerMaster && sliderEnabled) {
                        XposedHelpers.setBooleanField(param.thisObject, "mShowUpdate", true);
                    }
                }
            });

            // Hook initDialogView to configure appearance, spacing, and long-press
            XposedHelpers.findAndHookMethod(dialogCls, "initDialogView", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    Bundle conf = ConfigReader.getConfig(null);
                    boolean powerMaster = conf == null || conf.getBoolean(ConfigConstants.KEY_POWER_ENABLED, true);
                    if (!powerMaster) return;

                    boolean sliderEnabled = conf.getBoolean(ConfigConstants.KEY_POWER_SLIDER_ENABLED, true);
                    boolean longPressEnabled = conf.getBoolean(ConfigConstants.KEY_POWER_LONG_PRESS_ENABLED, true);
                    String sliderText = conf.getString(ConfigConstants.KEY_POWER_SLIDER_TEXT, ConfigConstants.DEFAULT_POWER_SLIDER_TEXT);

                    boolean belowReboot = conf.getBoolean(ConfigConstants.KEY_POWER_SLIDER_BELOW_REBOOT, false);
                    boolean spacingEnabled = conf.getBoolean("power_spacing_enabled", true);
                    boolean tintEnabled = conf.getBoolean("power_tint_enabled", true);

                    if (sliderEnabled) {
                        TextView updateDesc = (TextView) XposedHelpers.getObjectField(param.thisObject, "mUpdateDesc");
                        if (updateDesc != null) {
                            updateDesc.setText(sliderText);
                        }

                        ImageView updateImg = (ImageView) XposedHelpers.getObjectField(param.thisObject, "mUpdateImageView");
                        if (tintEnabled && updateImg != null) {
                            updateImg.setColorFilter(Color.parseColor("#00E5FF"), PorterDuff.Mode.SRC_ATOP);
                        }

                        // Align the 4th slider
                        View rootView = (View) XposedHelpers.getObjectField(param.thisObject, "mRootView");
                        LinearLayout updateRoot = (LinearLayout) XposedHelpers.getObjectField(param.thisObject, "mUpdateRoot");
                        LinearLayout shutdownRoot = (LinearLayout) XposedHelpers.getObjectField(param.thisObject, "mShutdownRoot");
                        LinearLayout rebootRoot = (LinearLayout) XposedHelpers.getObjectField(param.thisObject, "mRebootRoot");

                        if (rootView != null && updateRoot != null && shutdownRoot != null && rebootRoot != null) {
                            rootView.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
                                @Override
                                public void onGlobalLayout() {
                                    if (shutdownRoot.getHeight() > 0 && rebootRoot.getHeight() > 0 && updateRoot.getHeight() > 0) {
                                        int rebootGap = rebootRoot.getTop() - shutdownRoot.getBottom();
                                        if (belowReboot) {
                                            float deltaY = (rebootRoot.getBottom() + rebootGap) - updateRoot.getTop();
                                            updateRoot.setTranslationY(deltaY);
                                            if (updateDesc != null) {
                                                updateDesc.setTranslationY(deltaY);
                                            }
                                        } else if (spacingEnabled) {
                                            int currentUpdateGap = shutdownRoot.getTop() - updateRoot.getBottom();
                                            float deltaY = currentUpdateGap - rebootGap;
                                            if (deltaY > 0) {
                                                updateRoot.setTranslationY(deltaY);
                                                if (updateDesc != null) {
                                                    updateDesc.setTranslationY(deltaY);
                                                }
                                            }
                                        }
                                    }
                                }
                            });
                        }
                    }

                    if (longPressEnabled) {
                        ImageView rebootImg = (ImageView) XposedHelpers.getObjectField(param.thisObject, "mRebootImageView");
                        if (rebootImg != null) {
                            rebootImg.setOnLongClickListener(new View.OnLongClickListener() {
                                @Override
                                public boolean onLongClick(View v) {
                                    Toast.makeText(v.getContext(), "NeOrigin: Запуск Soft Reboot...", Toast.LENGTH_SHORT).show();
                                    SoftRebootExecutor.executeSoftReboot(v.getContext());
                                    return true;
                                }
                            });
                        }
                    }
                }
            });

            // Intercept updateAndShutdown when slider is pulled
            XposedHelpers.findAndHookMethod(dialogCls, "updateAndShutdown", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    Bundle conf = ConfigReader.getConfig(null);
                    boolean powerMaster = conf == null || conf.getBoolean(ConfigConstants.KEY_POWER_ENABLED, true);
                    boolean sliderEnabled = conf == null || conf.getBoolean(ConfigConstants.KEY_POWER_SLIDER_ENABLED, true);
                    if (!powerMaster || !sliderEnabled) return;

                    param.setResult(null); // Cancel system updater
                    XposedBridge.log(TAG + ": Soft Reboot slider pulled!");

                    Context srCtx = null;
                    try {
                        Dialog dialog = (Dialog) param.thisObject;
                        srCtx = dialog.getContext();
                        dialog.dismiss();
                    } catch (Throwable ignored) {}

                    SoftRebootExecutor.executeSoftReboot(srCtx);
                }
            });

            XposedBridge.log(TAG + ": Power Menu hooks successfully installed!");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed to install Power Menu hooks: " + t);
        }
    }
}
