package com.nefanizzz.neorigin.xposed.hooks;

import android.app.Activity;
import android.app.AndroidAppHelper;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;

import com.nefanizzz.neorigin.ConfigConstants;
import com.nefanizzz.neorigin.xposed.ConfigReader;

import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Method;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Applies custom background wallpaper to Settings, Contacts, Dialer, and InCallUI. */
public class AppBackgroundHook {

    private static final String TAG = "NeOrigin-AppBg";
    private static final String FALLBACK_BG_PATH = "/data/local/tmp/neorigin_app_bg.png";

    private static volatile Bitmap sCachedBitmap = null;
    private static volatile long sLastCheckTime = 0;

    public static void hook(XC_LoadPackage.LoadPackageParam lpparam) {
        final String pkg = lpparam.packageName;
        if (pkg == null) return;

        boolean isSettings = "com.android.settings".equals(pkg);
        boolean isContacts = pkg.contains("contact") || pkg.contains("dialer") || pkg.contains("incallui") || pkg.contains("phone");
        boolean isMms = pkg.contains("mms") || pkg.contains("messaging");
        boolean isSystemUi = "com.android.systemui".equals(pkg) || "com.vivo.systemuiplugin".equals(pkg);

        if (!isSettings && !isContacts && !isMms && !isSystemUi && !pkg.startsWith("com.vivo.") && !pkg.startsWith("com.bbk.")) {
            return;
        }

        ClassLoader cl = lpparam.classLoader;

        // 1. Hook Activity lifecycle to set window background
        try {
            XposedHelpers.findAndHookMethod(Activity.class, "onPostCreate", Bundle.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        Activity act = (Activity) param.thisObject;
                        applyActivityBackground(act, pkg);
                    } catch (Throwable ignored) {}
                }
            });

            XposedHelpers.findAndHookMethod(Activity.class, "onResume", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        Activity act = (Activity) param.thisObject;
                        applyActivityBackground(act, pkg);
                    } catch (Throwable ignored) {}
                }
            });

            XposedBridge.hookAllMethods(Activity.class, "setContentView", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        Activity act = (Activity) param.thisObject;
                        applyActivityBackground(act, pkg);
                    } catch (Throwable ignored) {}
                }
            });

            XposedHelpers.findAndHookMethod(Activity.class, "onAttachedToWindow", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        Activity act = (Activity) param.thisObject;
                        applyActivityBackground(act, pkg);
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking Activity lifecycle: " + t);
        }

        // 2. Hook Fragment onResume to clear container backgrounds when switching tabs (e.g. Dialpad tab)
        try {
            Class<?> fragCls = XposedHelpers.findClassIfExists("androidx.fragment.app.Fragment", cl);
            if (fragCls == null) {
                fragCls = XposedHelpers.findClassIfExists("android.app.Fragment", cl);
            }
            if (fragCls != null) {
                XposedHelpers.findAndHookMethod(fragCls, "onResume", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            if (!isFeatureEnabledForPackage(pkg)) return;
                            Object frag = param.thisObject;
                            View root = (View) XposedHelpers.callMethod(frag, "getView");
                            if (root != null) {
                                clearLayoutBackgrounds(root);
                            }
                        } catch (Throwable ignored) {}
                    }
                });
            }
        } catch (Throwable ignored) {}

        // 3. Hook View.setBackgroundResource to intercept solid window / dialpad drawables
        try {
            XposedHelpers.findAndHookMethod(View.class, "setBackgroundResource", int.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        if (!isFeatureEnabledForPackage(pkg)) return;
                        int resId = (Integer) param.args[0];
                        if (resId <= 0) return;
                        View v = (View) param.thisObject;
                        if (v instanceof android.widget.Button || v instanceof android.widget.ImageButton || v instanceof android.widget.EditText) {
                            return;
                        }
                        Resources res = v.getResources();
                        if (res != null) {
                            String name = res.getResourceEntryName(resId).toLowerCase();
                            if (name.contains("vigour_window_bg")
                                    || name.contains("vigour_window_settting_background")
                                    || name.contains("dialpad_bg")
                                    || name.contains("dialpad_background")
                                    || name.contains("dialer_background")
                                    || name.contains("contacts_background")
                                    || name.contains("origin_settings_bg")
                                    || name.contains("settings_window_background")
                                    || name.contains("settings_background")
                                    || name.contains("mms_background")
                                    || name.contains("message_background")) {
                                v.setBackground(null);
                                param.setResult(null);
                            }
                        }
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable ignored) {}

        // 4. Hook header, coordinator, and dialer widget classes to ensure transparency
        hookHeaderWidgetClasses(cl, pkg);

        // 5. Hook ResourcesImpl.getColor for specific background color resource IDs
        try {
            Class<?> implCls = XposedHelpers.findClass("android.content.res.ResourcesImpl", cl);
            XposedHelpers.findAndHookMethod(implCls, "getColor",
                    int.class, Resources.Theme.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                int id = (Integer) param.args[0];
                                if (id <= 0) return;
                                if (!isFeatureEnabledForPackage(pkg)) return;

                                String name = (String) XposedHelpers.callMethod(param.thisObject, "getResourceEntryName", id);
                                if (name != null) {
                                    String lower = name.toLowerCase();
                                    if (lower.contains("origin_settings_bg")
                                            || lower.contains("settings_background")
                                            || lower.contains("settings_window_background")
                                            || lower.contains("top_level_settings_background")
                                            || lower.contains("homepage_header_background")
                                            || lower.contains("dialer_background")
                                            || lower.contains("dialpad_background")
                                            || lower.contains("dialpad_bg")
                                            || lower.contains("contacts_background")
                                            || lower.contains("mms_background")
                                            || lower.contains("message_background")
                                            || lower.contains("vigour_window_bg")
                                            || lower.contains("action_bar_background")
                                            || lower.contains("action_bar_bg")) {
                                        param.setResult(Color.TRANSPARENT);
                                    }
                                }
                            } catch (Throwable ignored) {}
                        }
                    });
        } catch (Throwable ignored) {}
    }

    private static boolean isSettingsBgColorId(int id, Resources res) {
        if (res == null) return false;
        try {
            String name = res.getResourceEntryName(id).toLowerCase();
            return name.equals("origin_settings_bg_rom13")
                    || name.equals("settings_background")
                    || name.equals("settings_window_background")
                    || name.equals("top_level_settings_background")
                    || name.equals("homepage_header_background")
                    || name.equals("dialer_background_color")
                    || name.equals("action_bar_background")
                    || name.equals("action_bar_bg_light");
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean isFeatureEnabledForPackage(String pkg) {
        try {
            Bundle config = ConfigReader.getConfig();
            if (config == null) return false;
            boolean global = config.getBoolean(ConfigConstants.KEY_APP_BG_ENABLED, false);
            if (!global) return false;

            boolean isSettings = "com.android.settings".equals(pkg);
            boolean isContacts = pkg.contains("contact") || pkg.contains("dialer") || pkg.contains("incallui") || pkg.contains("phone");
            boolean isMms = pkg.contains("mms") || pkg.contains("messaging");

            if (isSettings) {
                return config.getBoolean(ConfigConstants.KEY_APP_BG_TARGET_SETTINGS, true);
            }
            if (isContacts) {
                return config.getBoolean(ConfigConstants.KEY_APP_BG_TARGET_CONTACTS, true);
            }
            if (isMms) {
                return config.getBoolean(ConfigConstants.KEY_APP_BG_TARGET_MMS, true);
            }
            return config.getBoolean(ConfigConstants.KEY_APP_BG_TARGET_SYSTEM, false);
        } catch (Throwable t) {
            return false;
        }
    }

    private static Bitmap getCustomBitmap(Context context) {
        long now = System.currentTimeMillis();
        if (sCachedBitmap != null && !sCachedBitmap.isRecycled() && (now - sLastCheckTime < 5000)) {
            return sCachedBitmap;
        }
        sLastCheckTime = now;

        if (context == null) {
            context = AndroidAppHelper.currentApplication();
        }
        if (context == null) return sCachedBitmap;

        // 1. Try reading via ConfigProvider IPC (bypasses SELinux restrictions)
        try {
            InputStream is = context.getContentResolver().openInputStream(ConfigConstants.URI_APP_BG);
            if (is != null) {
                Bitmap bmp = BitmapFactory.decodeStream(is);
                is.close();
                if (bmp != null) {
                    sCachedBitmap = bmp;
                    return bmp;
                }
            }
        } catch (Throwable ignored) {}

        // 2. Fallback to /data/local/tmp if readable
        try {
            File f = new File(FALLBACK_BG_PATH);
            if (f.exists() && f.length() > 0 && f.canRead()) {
                Bitmap bmp = BitmapFactory.decodeFile(f.getAbsolutePath());
                if (bmp != null) {
                    sCachedBitmap = bmp;
                    return bmp;
                }
            }
        } catch (Throwable ignored) {}

        return sCachedBitmap;
    }

    private static void applyActivityBackground(Activity activity, String pkg) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        boolean enabled = isFeatureEnabledForPackage(pkg);
        if (!enabled) return;

        Bitmap bmp = getCustomBitmap(activity);
        if (bmp == null) return;

        try {
            Window window = activity.getWindow();
            if (window == null) return;

            Drawable bgDrawable = new BitmapDrawable(activity.getResources(), bmp);
            window.setBackgroundDrawable(bgDrawable);
            window.setStatusBarColor(Color.TRANSPARENT);
            window.setNavigationBarColor(Color.TRANSPARENT);

            if (activity.getActionBar() != null) {
                activity.getActionBar().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                activity.getActionBar().setElevation(0f);
            }

            View decor = window.getDecorView();
            if (decor != null) {
                decor.setBackground(bgDrawable);

                if (decor instanceof ViewGroup && ((ViewGroup) decor).getChildCount() > 0) {
                    View directChild = ((ViewGroup) decor).getChildAt(0);
                    if (directChild != null) {
                        directChild.setBackground(null);
                        directChild.setBackgroundColor(Color.TRANSPARENT);
                    }
                }

                View content = decor.findViewById(android.R.id.content);
                if (content != null) {
                    content.setBackground(null);
                    content.setBackgroundColor(Color.TRANSPARENT);
                }

                // Recursively clear container and header backgrounds
                clearLayoutBackgrounds(decor);
                decor.post(() -> clearLayoutBackgrounds(decor));
                decor.postDelayed(() -> clearLayoutBackgrounds(decor), 200);
                decor.postDelayed(() -> clearLayoutBackgrounds(decor), 600);

                decor.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
                    private int count = 0;
                    @Override
                    public void onGlobalLayout() {
                        clearLayoutBackgrounds(decor);
                        count++;
                        if (count >= 5) {
                            try {
                                decor.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                            } catch (Throwable ignored) {}
                        }
                    }
                });
            }
        } catch (Throwable ignored) {}
    }

    private static void hookHeaderWidgetClasses(ClassLoader cl, String pkg) {
        String[] widgetClasses = {
                "com.originui.widget.vcoordinatorlayout.VAppBarLayout",
                "com.originui.widget.vcoordinatorlayout.VCollapsingToolbarLayout",
                "com.originui.widget.commonlayout.VCommonLayoutCoordinator",
                "com.originui.widget.commonlayout.CommFrameLayout",
                "com.originui.widget.smartrefreshlayout.VSmartRefreshLayout",
                "com.scwang.smartrefresh.layout.SmartRefreshLayout",
                "com.originui.widget.search.VSearchView",
                "com.originui.widget.toolbar.VToolbar",
                "com.originui.widget.titlebar.VTitleBar",
                "com.vivo.common.widget.VivoTitleBar",
                "com.vivo.settings.widget.VivoTitleBar",
                "com.vivo.settings.widget.VivoSettingsTitleBar",
                "com.vivo.settings.widget.VivoSubSettingsTitleBar",
                "com.vivo.settings.widget.SearchLayout",
                "com.vivo.settings.search.SearchLayout",
                "com.vivo.settings.search.VivoSettingsSearchBar",
                "com.vivo.settings.search.SearchFrameLayout",
                "com.vivo.settings.homepage.HomepageTopLayout",
                "com.vivo.settings.homepage.TopLevelSettingsLayout",
                "com.google.android.material.appbar.AppBarLayout",
                "com.google.android.material.appbar.CollapsingToolbarLayout",
                "androidx.appcompat.widget.Toolbar",
                "android.widget.Toolbar",
                // Dialer & Dialpad widget containers
                "com.android.dialer.dialpadview.DialpadView",
                "com.vivo.dialer.dialpad.DialpadView",
                "com.android.contacts.dialpad.DialpadView",
                "com.android.dialer.app.dialpad.DialpadView",
                "com.android.dialer.dialpad.DialpadView",
                "com.vivo.dialer.widget.DialpadView",
                // Tabs & Bottom Navigation
                "com.originui.widget.vbottomnavigation.VBottomNavigationView",
                "com.vivo.common.widget.VBottomNavigationView",
                "com.google.android.material.bottomnavigation.BottomNavigationView",
                "com.originui.widget.tablayout.VTabLayout",
                "com.google.android.material.tabs.TabLayout"
        };

        for (String wName : widgetClasses) {
            Class<?> wCls = XposedHelpers.findClassIfExists(wName, cl);
            if (wCls != null) {
                try {
                    XposedBridge.hookAllMethods(wCls, "setBackgroundColor", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (isFeatureEnabledForPackage(pkg)) param.args[0] = Color.TRANSPARENT;
                        }
                    });
                    XposedBridge.hookAllMethods(wCls, "setBackgroundDrawable", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (isFeatureEnabledForPackage(pkg)) param.args[0] = null;
                        }
                    });
                    XposedBridge.hookAllMethods(wCls, "setBackground", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (isFeatureEnabledForPackage(pkg)) param.args[0] = null;
                        }
                    });
                    XposedBridge.hookAllMethods(wCls, "setBackgroundResource", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (isFeatureEnabledForPackage(pkg)) param.setResult(null);
                        }
                    });
                    XposedBridge.hookAllMethods(wCls, "onFinishInflate", new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            try {
                                if (!isFeatureEnabledForPackage(pkg)) return;
                                View v = (View) param.thisObject;
                                v.setBackground(null);
                                clearLayoutBackgrounds(v);
                            } catch (Throwable ignored) {}
                        }
                    });
                } catch (Throwable ignored) {}
            }
        }

        // CollapsingToolbarLayout scrims
        Class<?> ctlClass = XposedHelpers.findClassIfExists("com.google.android.material.appbar.CollapsingToolbarLayout", cl);
        if (ctlClass != null) {
            try {
                XposedBridge.hookAllMethods(ctlClass, "setContentScrimColor", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (isFeatureEnabledForPackage(pkg)) param.args[0] = Color.TRANSPARENT;
                    }
                });
                XposedBridge.hookAllMethods(ctlClass, "setStatusBarScrimColor", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (isFeatureEnabledForPackage(pkg)) param.args[0] = Color.TRANSPARENT;
                    }
                });
                XposedBridge.hookAllMethods(ctlClass, "setContentScrim", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (isFeatureEnabledForPackage(pkg)) param.args[0] = null;
                    }
                });
                XposedBridge.hookAllMethods(ctlClass, "setStatusBarScrim", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (isFeatureEnabledForPackage(pkg)) param.args[0] = null;
                    }
                });
            } catch (Throwable ignored) {}
        }
    }

    /**
     * Recursively clears background of all page containers, coordinators, dialpad layouts, and headers,
     * while STRICTLY PROTECTING card items inside RecyclerView, key buttons, and the search input box.
     */
    private static void clearLayoutBackgrounds(View view) {
        if (view == null) return;
        boolean isDecor = view.getClass().getName().contains("DecorView");

        if (!isDecor) {
            if (isHeaderView(view)) {
                stripBackground(view);
            } else if (isPageContainer(view)) {
                if (view.getBackground() != null) {
                    view.setBackground(null);
                    view.setBackgroundColor(Color.TRANSPARENT);
                }
            }
        }

        if (view instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) view;
            String vgCls = view.getClass().getName().toLowerCase();

            // For RecyclerView / ListView / ScrollView: clear the container's own background so wallpaper shines through,
            // BUT DO NOT STRIP THE PREFERENCE CARD ITEMS INSIDE IT!
            if (vgCls.contains("recyclerview") || vgCls.contains("listview") || vgCls.contains("scrollview")) {
                if (view.getBackground() != null) {
                    view.setBackground(null);
                    view.setBackgroundColor(Color.TRANSPARENT);
                }
                return; // Stop traversal here to protect card backgrounds
            }

            for (int i = 0; i < vg.getChildCount(); i++) {
                clearLayoutBackgrounds(vg.getChildAt(i));
            }
        }
    }

    private static boolean isPageContainer(View view) {
        if (view == null) return false;
        if (view instanceof android.widget.EditText) return false;
        if (view instanceof android.widget.Button || view instanceof android.widget.ImageButton) return false;
        if (view.getClass().getName().contains("DecorView")) return false;

        String cls = view.getClass().getName().toLowerCase();
        // Strictly protect interactive buttons, dial keys, chips, cards
        if (cls.contains("button")
                || cls.contains("dialpadkey")
                || cls.contains("keyview")
                || cls.contains("floatingaction")
                || cls.contains("fab")
                || cls.contains("cardview")
                || cls.contains("chip")
                || cls.contains("badge")) {
            return false;
        }

        String idName = "";
        try {
            if (view.getId() != View.NO_ID && view.getResources() != null) {
                idName = view.getResources().getResourceEntryName(view.getId()).toLowerCase();
            }
        } catch (Throwable ignored) {}

        // Protect specific interactive button IDs
        if (idName.contains("key_button")
                || idName.contains("dialpad_key")
                || idName.contains("call_button")
                || idName.contains("dial_button")
                || idName.contains("search_src_text")
                || idName.contains("search_edit")
                || idName.contains("search_box")
                || idName.contains("search_content")) {
            return false;
        }

        // Match container layouts in Settings, Dialer, Contacts, and MMS
        return cls.contains("coordinator")
                || cls.contains("commonlayout")
                || cls.contains("smartrefresh")
                || cls.contains("refreshlayout")
                || cls.contains("fitwindows")
                || cls.contains("contentframe")
                || cls.contains("dialpad")
                || cls.contains("dialer")
                || cls.contains("keypad")
                || cls.contains("viewpager")
                || cls.contains("tabhost")
                || cls.contains("tablayout")
                || cls.contains("bottomnavigation")
                || cls.contains("tablelayout")
                || cls.contains("tablerow")
                || cls.contains("contentlayout")
                || cls.contains("mms")
                || cls.contains("conversation")
                || idName.contains("homepage_container")
                || idName.contains("home_dashboard_rootview")
                || idName.contains("main_content")
                || idName.contains("content_frame")
                || idName.contains("content_parent")
                || idName.contains("dashboard_container")
                || idName.contains("preferences_detail")
                || idName.contains("fragment_container")
                || idName.contains("dialpad")
                || idName.contains("keypad")
                || idName.contains("dialer")
                || idName.contains("digits_container")
                || idName.contains("root")
                || idName.contains("container")
                || idName.contains("layout")
                || idName.contains("view_pager")
                || idName.contains("tab_host");
    }

    private static boolean isHeaderView(View view) {
        if (view == null) return false;
        if (view instanceof android.widget.EditText) return false;
        if (view instanceof android.widget.Button || view instanceof android.widget.ImageButton) return false;

        String cls = view.getClass().getName().toLowerCase();
        String idName = "";
        try {
            if (view.getId() != View.NO_ID && view.getResources() != null) {
                idName = view.getResources().getResourceEntryName(view.getId()).toLowerCase();
            }
        } catch (Throwable ignored) {}

        // Preserve search input pill (EditText / search_src_text / search_edit_text / search_box / search_content)
        if (idName.contains("search_src_text")
                || idName.contains("search_edit")
                || idName.contains("search_box")
                || idName.contains("search_content")
                || idName.contains("search_view_box")
                || idName.contains("key_button")
                || idName.contains("call_button")
                || cls.contains("searchedit")
                || cls.contains("searchcontent")
                || cls.contains("button")
                || cls.contains("dialpadkey")) {
            return false;
        }

        return cls.contains("appbar")
                || cls.contains("collapsing")
                || cls.contains("toolbar")
                || cls.contains("titlebar")
                || cls.contains("actionbar")
                || cls.contains("vivotitle")
                || cls.contains("vsearchview")
                || cls.contains("searchlayout")
                || cls.contains("searchframe")
                || cls.contains("searchbar")
                || cls.contains("bottomnavigation")
                || cls.contains("tablayout")
                || idName.contains("app_bar")
                || idName.contains("appbar")
                || idName.contains("toolbar")
                || idName.contains("action_bar")
                || idName.contains("actionbar")
                || idName.contains("title_bar")
                || idName.contains("titlebar")
                || idName.contains("top_bar")
                || idName.contains("topbar")
                || idName.contains("top_panel")
                || idName.contains("search_container")
                || idName.contains("search_view_container")
                || idName.contains("search_bar_container")
                || idName.contains("search_layout")
                || idName.contains("search_frame")
                || idName.contains("bottom_nav")
                || idName.contains("bottom_bar")
                || idName.contains("pinned_header");
    }

    private static void stripBackground(View view) {
        if (view == null) return;
        view.setBackground(null);
        view.setBackgroundColor(Color.TRANSPARENT);
        view.setElevation(0f);
        try {
            Method m1 = view.getClass().getMethod("setContentScrimColor", int.class);
            m1.invoke(view, Color.TRANSPARENT);
        } catch (Throwable ignored) {}
        try {
            Method m2 = view.getClass().getMethod("setStatusBarScrimColor", int.class);
            m2.invoke(view, Color.TRANSPARENT);
        } catch (Throwable ignored) {}
        try {
            Method m3 = view.getClass().getMethod("setContentScrim", Drawable.class);
            m3.invoke(view, (Drawable) null);
        } catch (Throwable ignored) {}
        try {
            Method m4 = view.getClass().getMethod("setStatusBarScrim", Drawable.class);
            m4.invoke(view, (Drawable) null);
        } catch (Throwable ignored) {}
    }
}
