package com.nefanizzz.neorigin.ui.screens;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;

import com.nefanizzz.neorigin.ConfigConstants;
import com.nefanizzz.neorigin.MainActivity;
import com.nefanizzz.neorigin.R;
import com.nefanizzz.neorigin.SoftRebootExecutor;
import com.nefanizzz.neorigin.ui.Localization;
import com.nefanizzz.neorigin.ui.UiHelper;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

public class DynamicIslandScreen {

    public static final int SUB_HUB = 0;
    public static final int SUB_DOWNLOADS = 1;
    public static final int SUB_RING_STYLE = 2;
    public static final int SUB_MUSIC = 3;
    public static final int SUB_TIMERS = 4;
    public static final int SUB_BLUETOOTH = 5;
    public static final int SUB_FLASHLIGHT = 6;
    public static final int SUB_CHARGING = 7;
    public static final int SUB_CALLS = 8;
    public static final int SUB_TAXI = 9;
    public static final int SUB_SMS = 10;
    public static final int SUB_EDGE_GLOW = 11;
    public static final int SUB_SPOT_GLOW = 12;
    public static final int SUB_EXPANDED_BG = 13;

    private static int sSubScreen = SUB_HUB;
    private static Bitmap sLoadedBgBitmap = null;
    private static ImageView sPreviewBg = null;

    public static boolean handleBackPressed(Context context, LinearLayout container, SharedPreferences prefs, Runnable onSettingsChanged) {
        if (sSubScreen != SUB_HUB) {
            sSubScreen = SUB_HUB;
            build(context, container, prefs, onSettingsChanged);
            return true;
        }
        return false;
    }

    public static void resetSubScreen() {
        sSubScreen = SUB_HUB;
    }

    private static final String[][] POPULAR_PLAYERS = new String[][] {
            {"Poweramp", "com.maxmpz.audioplayer"},
            {"YouTube Music", "com.google.android.apps.youtube.music"},
            {"Spotify", "com.spotify.music"},
            {"Яндекс Музыка", "ru.yandex.music"},
            {"VK Музыка", "com.vkontakte.android"},
            {"Telegram", "org.telegram.messenger"},
            {"SoundCloud", "com.soundcloud.android"},
            {"AIMP", "com.aimp.player"},
            {"Deezer", "deezer.android.app"},
            {"Apple Music", "com.apple.android.music"},
            {"Neutron Player", "com.neutroncode.mp"},
            {"VLC", "org.videolan.vlc"}
    };

    private static final String[][] POPULAR_DOWNLOAD_APPS = new String[][] {
            {"Google Play Маркет", "com.android.vending"},
            {"Google Chrome", "com.android.chrome"},
            {"Диспетчер загрузок", "com.android.providers.downloads"},
            {"Браузер Vivo", "com.vivo.browser"},
            {"Яндекс Браузер", "com.yandex.browser"},
            {"Mozilla Firefox", "org.mozilla.firefox"},
            {"Opera", "com.opera.browser"},
            {"Kiwi Browser", "com.kiwibrowser.browser"},
            {"Brave Browser", "com.brave.browser"},
            {"Telegram", "org.telegram.messenger"},
            {"1DM Загрузчик", "idm.internet.download.manager"}
    };

    private static String getPlayerDisplayName(String ruName) {
        if (Localization.isRussian()) return ruName;
        if ("Яндекс Музыка".equals(ruName)) return "Yandex Music";
        if ("VK Музыка".equals(ruName)) return "VK Music";
        return ruName;
    }

    private static String getDownloadAppDisplayName(String ruName) {
        if (Localization.isRussian()) return ruName;
        if ("Google Play Маркет".equals(ruName)) return "Google Play Store";
        if ("Диспетчер загрузок".equals(ruName)) return "Download Manager";
        if ("Браузер Vivo".equals(ruName)) return "Vivo Browser";
        if ("Яндекс Браузер".equals(ruName)) return "Yandex Browser";
        if ("1DM Загрузчик".equals(ruName)) return "1DM Downloader";
        return ruName;
    }

    public static void build(Context context, LinearLayout container, SharedPreferences prefs, Runnable onSettingsChanged) {
        container.removeAllViews();

        switch (sSubScreen) {
            case SUB_DOWNLOADS:
                buildDownloadsScreen(context, container, prefs, onSettingsChanged);
                break;
            case SUB_RING_STYLE:
                buildRingStyleScreen(context, container, prefs, onSettingsChanged);
                break;
            case SUB_MUSIC:
                buildMusicScreen(context, container, prefs, onSettingsChanged);
                break;
            case SUB_TIMERS:
                buildTimersScreen(context, container, prefs, onSettingsChanged);
                break;
            case SUB_BLUETOOTH:
                buildBluetoothScreen(context, container, prefs, onSettingsChanged);
                break;
            case SUB_FLASHLIGHT:
                buildFlashlightScreen(context, container, prefs, onSettingsChanged);
                break;
            case SUB_CHARGING:
                buildChargingScreen(context, container, prefs, onSettingsChanged);
                break;
            case SUB_CALLS:
                buildCallsScreen(context, container, prefs, onSettingsChanged);
                break;
            case SUB_TAXI:
                buildTaxiScreen(context, container, prefs, onSettingsChanged);
                break;
            case SUB_SMS:
                buildSmsScreen(context, container, prefs, onSettingsChanged);
                break;
            case SUB_EDGE_GLOW:
                buildEdgeGlowScreen(context, container, prefs, onSettingsChanged);
                break;
            case SUB_SPOT_GLOW:
                buildSpotGlowScreen(context, container, prefs, onSettingsChanged);
                break;
            case SUB_EXPANDED_BG:
                buildExpandedBgScreen(context, container, prefs, onSettingsChanged);
                break;
            case SUB_HUB:
            default:
                buildHubScreen(context, container, prefs, onSettingsChanged);
                break;
        }
    }

    // 0. MAIN HUB SCREEN
    private static void buildHubScreen(Context context, LinearLayout container, SharedPreferences prefs, Runnable onSettingsChanged) {
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, UiHelper.dp(context, 18));

        ImageView icon = new ImageView(context);
        icon.setImageResource(R.drawable.ic_island);
        icon.setBackgroundResource(R.drawable.bg_circle_badge);
        icon.setPadding(UiHelper.dp(context, 10), UiHelper.dp(context, 10), UiHelper.dp(context, 10), UiHelper.dp(context, 10));
        header.addView(icon, new LinearLayout.LayoutParams(UiHelper.dp(context, 48), UiHelper.dp(context, 48)));

        LinearLayout headerText = new LinearLayout(context);
        headerText.setOrientation(LinearLayout.VERTICAL);
        headerText.setPadding(UiHelper.dp(context, 14), 0, 0, 0);

        TextView title = new TextView(context);
        title.setText(Localization.get("island_title"));
        title.setTextSize(20);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        headerText.addView(title);

        TextView subTitle = new TextView(context);
        subTitle.setText(Localization.get("island_subtitle"));
        subTitle.setTextSize(12);
        subTitle.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        headerText.addView(subTitle);

        header.addView(headerText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        container.addView(header);

        UiHelper.addSectionHeader(context, container, Localization.get("island_sec_media"));
        LinearLayout cardMedia = UiHelper.createCard(context);

        boolean dlOn = prefs.getBoolean(ConfigConstants.KEY_ISLAND_DOWNLOADS_ENABLED, true);
        UiHelper.createCategoryRow(context, cardMedia, R.drawable.ic_cat_download, Localization.get("island_cat_downloads"),
                (dlOn ? Localization.get("status_enabled") : Localization.get("status_disabled")) + " • " + Localization.get("island_cat_downloads_sub"),
                v -> { sSubScreen = SUB_DOWNLOADS; build(context, container, prefs, onSettingsChanged); });

        UiHelper.addDivider(context, cardMedia);

        int ringStyle = prefs.getInt(ConfigConstants.KEY_ISLAND_RING_STYLE, 0);
        String styleName = getRingStyleName(ringStyle);
        UiHelper.createCategoryRow(context, cardMedia, R.drawable.ic_cat_ring, Localization.get("island_cat_ring"),
                Localization.get("effect_label", styleName) + " • " + Localization.get("island_cat_ring_sub"),
                v -> { sSubScreen = SUB_RING_STYLE; build(context, container, prefs, onSettingsChanged); });

        UiHelper.addDivider(context, cardMedia);

        int edgeStyle = prefs.getInt(ConfigConstants.KEY_ISLAND_EDGE_GLOW_STYLE, 0);
        String edgeStyleName = getEdgeGlowStyleName(edgeStyle);
        UiHelper.createCategoryRow(context, cardMedia, R.drawable.ic_cat_edge_glow, Localization.get("island_cat_edge_glow"),
                edgeStyleName + " • " + Localization.get("island_cat_edge_glow_sub"),
                v -> { sSubScreen = SUB_EDGE_GLOW; build(context, container, prefs, onSettingsChanged); });

        UiHelper.addDivider(context, cardMedia);

        int spotStyle = prefs.getInt(ConfigConstants.KEY_ISLAND_SPOT_GLOW_STYLE, 0);
        String spotStyleName = getSpotGlowStyleName(spotStyle);
        UiHelper.createCategoryRow(context, cardMedia, R.drawable.ic_cat_spot_glow, Localization.get("island_cat_spot_glow"),
                spotStyleName + " • " + Localization.get("island_cat_spot_glow_sub"),
                v -> { sSubScreen = SUB_SPOT_GLOW; build(context, container, prefs, onSettingsChanged); });

        UiHelper.addDivider(context, cardMedia);

        boolean bgOn = prefs.getBoolean(ConfigConstants.KEY_ISLAND_EXPANDED_BG_ENABLED, false);
        int bgAlpha = prefs.getInt(ConfigConstants.KEY_ISLAND_EXPANDED_BG_ALPHA, 80);
        UiHelper.createCategoryRow(context, cardMedia, R.drawable.ic_cat_wallpaper, Localization.get("island_cat_expanded_bg"),
                (bgOn ? (Localization.get("status_enabled") + " (" + bgAlpha + "%)") : Localization.get("status_disabled")) + " • " + Localization.get("island_cat_expanded_bg_sub"),
                v -> { sSubScreen = SUB_EXPANDED_BG; build(context, container, prefs, onSettingsChanged); });

        UiHelper.addDivider(context, cardMedia);

        boolean musicOn = prefs.getBoolean(ConfigConstants.KEY_ISLAND_ALLOW_ALL, true);
        UiHelper.createCategoryRow(context, cardMedia, R.drawable.ic_cat_music, Localization.get("island_cat_music"),
                (musicOn ? Localization.get("status_all_players") : Localization.get("status_selective")) + " • " + Localization.get("island_cat_music_sub"),
                v -> { sSubScreen = SUB_MUSIC; build(context, container, prefs, onSettingsChanged); });

        container.addView(cardMedia);

        UiHelper.addSectionHeader(context, container, Localization.get("island_sec_live"));
        LinearLayout cardLive = UiHelper.createCard(context);

        boolean timersOn = prefs.getBoolean(ConfigConstants.KEY_ISLAND_TIMERS_ENABLED, true);
        UiHelper.createCategoryRow(context, cardLive, R.drawable.ic_cat_timer, Localization.get("island_cat_timers"),
                (timersOn ? Localization.get("status_enabled") : Localization.get("status_disabled")) + " • " + Localization.get("island_cat_timers_sub"),
                v -> { sSubScreen = SUB_TIMERS; build(context, container, prefs, onSettingsChanged); });

        UiHelper.addDivider(context, cardLive);

        boolean callsOn = prefs.getBoolean(ConfigConstants.KEY_ISLAND_CALLS_ENABLED, true);
        UiHelper.createCategoryRow(context, cardLive, R.drawable.ic_cat_call, Localization.get("island_cat_calls"),
                (callsOn ? Localization.get("status_enabled") : Localization.get("status_disabled")) + " • " + Localization.get("island_cat_calls_sub"),
                v -> { sSubScreen = SUB_CALLS; build(context, container, prefs, onSettingsChanged); });

        UiHelper.addDivider(context, cardLive);

        boolean taxiOn = prefs.getBoolean(ConfigConstants.KEY_ISLAND_TAXI_ENABLED, true);
        UiHelper.createCategoryRow(context, cardLive, R.drawable.ic_cat_taxi, Localization.get("island_cat_taxi"),
                (taxiOn ? Localization.get("status_enabled") : Localization.get("status_disabled")) + " • " + Localization.get("island_cat_taxi_sub"),
                v -> { sSubScreen = SUB_TAXI; build(context, container, prefs, onSettingsChanged); });

        container.addView(cardLive);

        UiHelper.addSectionHeader(context, container, Localization.get("island_sec_system"));
        LinearLayout cardSystem = UiHelper.createCard(context);

        boolean btOn = prefs.getBoolean(ConfigConstants.KEY_ISLAND_BLUETOOTH_ENABLED, true);
        UiHelper.createCategoryRow(context, cardSystem, R.drawable.ic_cat_headphones, Localization.get("island_cat_bluetooth"),
                (btOn ? Localization.get("status_enabled") : Localization.get("status_disabled")) + " • " + Localization.get("island_cat_bluetooth_sub"),
                v -> { sSubScreen = SUB_BLUETOOTH; build(context, container, prefs, onSettingsChanged); });

        UiHelper.addDivider(context, cardSystem);

        boolean flashOn = prefs.getBoolean(ConfigConstants.KEY_ISLAND_FLASHLIGHT_ENABLED, true);
        UiHelper.createCategoryRow(context, cardSystem, R.drawable.ic_cat_flashlight, Localization.get("island_cat_flashlight"),
                (flashOn ? Localization.get("status_enabled") : Localization.get("status_disabled")) + " • " + Localization.get("island_cat_flashlight_sub"),
                v -> { sSubScreen = SUB_FLASHLIGHT; build(context, container, prefs, onSettingsChanged); });

        UiHelper.addDivider(context, cardSystem);

        boolean chargeOn = prefs.getBoolean(ConfigConstants.KEY_ISLAND_CHARGING_ENABLED, true);
        UiHelper.createCategoryRow(context, cardSystem, R.drawable.ic_cat_charging, Localization.get("island_cat_charging"),
                (chargeOn ? Localization.get("status_enabled") : Localization.get("status_disabled")) + " • " + Localization.get("island_cat_charging_sub"),
                v -> { sSubScreen = SUB_CHARGING; build(context, container, prefs, onSettingsChanged); });

        UiHelper.addDivider(context, cardSystem);

        boolean smsOn = prefs.getBoolean(ConfigConstants.KEY_ISLAND_SMS_OTP_ENABLED, true);
        UiHelper.createCategoryRow(context, cardSystem, R.drawable.ic_cat_sms, Localization.get("island_cat_sms"),
                (smsOn ? Localization.get("status_enabled") : Localization.get("status_disabled")) + " • " + Localization.get("island_cat_sms_sub"),
                v -> { sSubScreen = SUB_SMS; build(context, container, prefs, onSettingsChanged); });

        UiHelper.addDivider(context, cardSystem);

        boolean lsposedOn = prefs.getBoolean(ConfigConstants.KEY_ISLAND_LSPOSED_ENABLED, true);
        UiHelper.createSwitchRow(context, cardSystem, Localization.get("island_lsposed_title"),
                Localization.get("island_lsposed_sub"), lsposedOn,
                (btn, checked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_ISLAND_LSPOSED_ENABLED, checked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        UiHelper.addDivider(context, cardSystem);

        boolean privacyOn = prefs.getBoolean(ConfigConstants.KEY_ISLAND_PRIVACY_ENABLED, true);
        UiHelper.createSwitchRow(context, cardSystem, Localization.get("island_privacy_title"),
                Localization.get("island_privacy_sub"), privacyOn,
                (btn, checked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_ISLAND_PRIVACY_ENABLED, checked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        container.addView(cardSystem);

        LinearLayout rebootBtn = new LinearLayout(context);
        rebootBtn.setOrientation(LinearLayout.HORIZONTAL);
        rebootBtn.setGravity(Gravity.CENTER);
        rebootBtn.setBackgroundResource(R.drawable.bg_pill_active);
        rebootBtn.setPadding(0, UiHelper.dp(context, 14), 0, UiHelper.dp(context, 14));
        rebootBtn.setClickable(true);
        rebootBtn.setFocusable(true);

        TextView tvReboot = new TextView(context);
        tvReboot.setText(Localization.get("btn_restart_systemui"));
        tvReboot.setTextColor(android.graphics.Color.WHITE);
        tvReboot.setTypeface(null, android.graphics.Typeface.BOLD);
        tvReboot.setTextSize(15);
        rebootBtn.addView(tvReboot);

        rebootBtn.setOnClickListener(v -> SoftRebootExecutor.restartSystemUI());

        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnLp.setMargins(0, UiHelper.dp(context, 10), 0, UiHelper.dp(context, 20));
        rebootBtn.setLayoutParams(btnLp);
        container.addView(rebootBtn);
    }

    // 1. DOWNLOADS SCREEN
    private static void buildDownloadsScreen(Context context, LinearLayout container, SharedPreferences prefs, Runnable onSettingsChanged) {
        container.addView(UiHelper.createBackButton(context, Localization.get("island_title"), () -> {
            sSubScreen = SUB_HUB;
            build(context, container, prefs, onSettingsChanged);
        }));

        UiHelper.addSectionHeader(context, container, Localization.get("dl_sec_params"));
        LinearLayout card = UiHelper.createCard(context);

        UiHelper.createSwitchRow(context, card, Localization.get("dl_enable_title"),
                Localization.get("dl_enable_desc"),
                prefs.getBoolean(ConfigConstants.KEY_ISLAND_DOWNLOADS_ENABLED, true),
                (btn, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_ISLAND_DOWNLOADS_ENABLED, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        UiHelper.addDivider(context, card);

        UiHelper.createSwitchRow(context, card, Localization.get("dl_all_title"),
                Localization.get("dl_all_desc"),
                prefs.getBoolean(ConfigConstants.KEY_ISLAND_DOWNLOAD_ALL, true),
                (btn, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_ISLAND_DOWNLOAD_ALL, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        UiHelper.addDivider(context, card);

        UiHelper.createSwitchRow(context, card, Localization.get("dl_percent_outside_title"),
                Localization.get("dl_percent_outside_desc"),
                prefs.getBoolean(ConfigConstants.KEY_ISLAND_DOWNLOAD_PERCENT_OUTSIDE, false),
                (btn, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_ISLAND_DOWNLOAD_PERCENT_OUTSIDE, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        UiHelper.addDivider(context, card);

        UiHelper.createSwitchRow(context, card, Localization.get("dl_exit_anim_title"),
                Localization.get("dl_exit_anim_desc"),
                prefs.getBoolean(ConfigConstants.KEY_ISLAND_DOWNLOAD_EXIT_ANIM, true),
                (btn, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_ISLAND_DOWNLOAD_EXIT_ANIM, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        container.addView(card);

        // Popular download apps
        UiHelper.addSectionHeader(context, container, Localization.get("dl_sec_apps"));
        LinearLayout dlAppsCard = UiHelper.createCard(context);

        Set<String> enabledDlPackages = new HashSet<>(prefs.getStringSet(
                ConfigConstants.KEY_ISLAND_DOWNLOAD_PACKAGES, ConfigConstants.getDefaultDownloadPackagesSet()));

        for (int i = 0; i < POPULAR_DOWNLOAD_APPS.length; i++) {
            final String appName = getDownloadAppDisplayName(POPULAR_DOWNLOAD_APPS[i][0]);
            final String pkgName = POPULAR_DOWNLOAD_APPS[i][1];
            boolean isChecked = enabledDlPackages.contains(pkgName);

            UiHelper.createSwitchRow(context, dlAppsCard, appName, pkgName, isChecked, (btn, checked) -> {
                Set<String> current = new HashSet<>(prefs.getStringSet(
                        ConfigConstants.KEY_ISLAND_DOWNLOAD_PACKAGES, ConfigConstants.getDefaultDownloadPackagesSet()));
                if (checked) current.add(pkgName);
                else current.remove(pkgName);
                prefs.edit().putStringSet(ConfigConstants.KEY_ISLAND_DOWNLOAD_PACKAGES, current).apply();
                if (onSettingsChanged != null) onSettingsChanged.run();
            });

            if (i < POPULAR_DOWNLOAD_APPS.length - 1) {
                UiHelper.addDivider(context, dlAppsCard);
            }
        }
        container.addView(dlAppsCard);

        // Custom packages
        buildCustomPackagesCard(context, container, prefs, ConfigConstants.KEY_ISLAND_DOWNLOAD_CUSTOM,
                Localization.get("dl_custom_packages"), onSettingsChanged);

        // Blacklist packages
        buildCustomPackagesCard(context, container, prefs, ConfigConstants.KEY_ISLAND_DOWNLOAD_BLACKLIST,
                Localization.get("dl_blacklist_packages"), onSettingsChanged);
    }

    // 2. RING STYLE & CUSTOMIZATION SCREEN
    private static void buildRingStyleScreen(Context context, LinearLayout container, SharedPreferences prefs, Runnable onSettingsChanged) {
        container.addView(UiHelper.createBackButton(context, Localization.get("island_title"), () -> {
            sSubScreen = SUB_HUB;
            build(context, container, prefs, onSettingsChanged);
        }));

        UiHelper.addSectionHeader(context, container, Localization.get("ring_sec_style"));
        LinearLayout styleCard = UiHelper.createCard(context);

        int currentStyle = prefs.getInt(ConfigConstants.KEY_ISLAND_RING_STYLE, 0);

        String[][] styles = new String[][] {
                {"0", Localization.get("ring_style_default"), Localization.get("ring_style_default_desc")},
                {"1", Localization.get("ring_style_rainbow"), Localization.get("ring_style_rainbow_desc")},
                {"2", Localization.get("ring_style_comet"), Localization.get("ring_style_comet_desc")},
                {"3", Localization.get("ring_style_neon"), Localization.get("ring_style_neon_desc")},
                {"4", Localization.get("ring_style_pulse"), Localization.get("ring_style_pulse_desc")}
        };

        for (int i = 0; i < styles.length; i++) {
            final int styleId = Integer.parseInt(styles[i][0]);
            String title = styles[i][1];
            String desc = styles[i][2];
            boolean selected = (currentStyle == styleId);

            UiHelper.createSelectableRow(context, styleCard, title, desc, selected, v -> {
                prefs.edit().putInt(ConfigConstants.KEY_ISLAND_RING_STYLE, styleId).apply();
                if (onSettingsChanged != null) onSettingsChanged.run();
                build(context, container, prefs, onSettingsChanged);
            });

            if (i < styles.length - 1) {
                UiHelper.addDivider(context, styleCard);
            }
        }
        container.addView(styleCard);

        UiHelper.addSectionHeader(context, container, Localization.get("ring_sec_thick"));
        LinearLayout thickCard = UiHelper.createCard(context);

        int currentThick = prefs.getInt(ConfigConstants.KEY_ISLAND_RING_THICKNESS, 0);

        String[][] thicks = new String[][] {
                {"1", Localization.get("ring_thick_thin"), Localization.get("ring_thick_thin_desc")},
                {"0", Localization.get("ring_thick_normal"), Localization.get("ring_thick_normal_desc")},
                {"2", Localization.get("ring_thick_thick"), Localization.get("ring_thick_thick_desc")}
        };

        for (int i = 0; i < thicks.length; i++) {
            final int thickId = Integer.parseInt(thicks[i][0]);
            String title = thicks[i][1];
            String desc = thicks[i][2];
            boolean selected = (currentThick == thickId);

            UiHelper.createSelectableRow(context, thickCard, title, desc, selected, v -> {
                prefs.edit().putInt(ConfigConstants.KEY_ISLAND_RING_THICKNESS, thickId).apply();
                if (onSettingsChanged != null) onSettingsChanged.run();
                build(context, container, prefs, onSettingsChanged);
            });

            if (i < thicks.length - 1) {
                UiHelper.addDivider(context, thickCard);
            }
        }
        container.addView(thickCard);
    }

    // 3. MUSIC SCREEN
    private static void buildMusicScreen(Context context, LinearLayout container, SharedPreferences prefs, Runnable onSettingsChanged) {
        container.addView(UiHelper.createBackButton(context, Localization.get("island_title"), () -> {
            sSubScreen = SUB_HUB;
            build(context, container, prefs, onSettingsChanged);
        }));

        // 1. Music Parameters
        UiHelper.addSectionHeader(context, container, Localization.get("music_sec_params"));
        LinearLayout card = UiHelper.createCard(context);

        UiHelper.createSwitchRow(context, card, Localization.get("music_allow_all"),
                Localization.get("music_allow_all_desc"),
                prefs.getBoolean(ConfigConstants.KEY_ISLAND_ALLOW_ALL, true),
                (btn, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_ISLAND_ALLOW_ALL, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        UiHelper.addDivider(context, card);

        UiHelper.createSwitchRow(context, card, Localization.get("music_lockscreen"),
                Localization.get("music_lockscreen_desc"),
                prefs.getBoolean(ConfigConstants.KEY_ISLAND_ALLOW_LOCKSCREEN, true),
                (btn, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_ISLAND_ALLOW_LOCKSCREEN, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        UiHelper.addDivider(context, card);

        UiHelper.createSwitchRow(context, card, Localization.get("music_aod_cover"),
                Localization.get("music_aod_cover_desc"),
                prefs.getBoolean(ConfigConstants.KEY_AOD_MUSIC_COVER, false),
                (btn, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_AOD_MUSIC_COVER, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        UiHelper.addDivider(context, card);

        UiHelper.createSwitchRow(context, card, Localization.get("music_cover_flip"),
                Localization.get("music_cover_flip_desc"),
                prefs.getBoolean(ConfigConstants.KEY_ISLAND_COVER_FLIP_ANIMATION, true),
                (btn, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_ISLAND_COVER_FLIP_ANIMATION, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        container.addView(card);

        // Popular players
        UiHelper.addSectionHeader(context, container, Localization.get("music_sec_players"));
        LinearLayout musicAppsCard = UiHelper.createCard(context);

        Set<String> enabledMusicPackages = new HashSet<>(prefs.getStringSet(
                ConfigConstants.KEY_ISLAND_ENABLED_PACKAGES, ConfigConstants.getDefaultPlayersSet()));

        for (int i = 0; i < POPULAR_PLAYERS.length; i++) {
            final String appName = getPlayerDisplayName(POPULAR_PLAYERS[i][0]);
            final String pkgName = POPULAR_PLAYERS[i][1];
            boolean isChecked = enabledMusicPackages.contains(pkgName);

            UiHelper.createSwitchRow(context, musicAppsCard, appName, pkgName, isChecked, (btn, checked) -> {
                Set<String> current = new HashSet<>(prefs.getStringSet(
                        ConfigConstants.KEY_ISLAND_ENABLED_PACKAGES, ConfigConstants.getDefaultPlayersSet()));
                if (checked) current.add(pkgName);
                else current.remove(pkgName);
                prefs.edit().putStringSet(ConfigConstants.KEY_ISLAND_ENABLED_PACKAGES, current).apply();
                if (onSettingsChanged != null) onSettingsChanged.run();
            });

            if (i < POPULAR_PLAYERS.length - 1) {
                UiHelper.addDivider(context, musicAppsCard);
            }
        }
        container.addView(musicAppsCard);

        buildCustomPackagesCard(context, container, prefs, ConfigConstants.KEY_ISLAND_CUSTOM_PACKAGES,
                Localization.get("music_custom_packages"), onSettingsChanged);

        // Blacklist packages
        buildCustomPackagesCard(context, container, prefs, ConfigConstants.KEY_ISLAND_MUSIC_BLACKLIST,
                Localization.get("music_blacklist_packages"), onSettingsChanged);
    }

    // 4. TIMERS SCREEN
    private static void buildTimersScreen(Context context, LinearLayout container, SharedPreferences prefs, Runnable onSettingsChanged) {
        container.addView(UiHelper.createBackButton(context, Localization.get("island_title"), () -> {
            sSubScreen = SUB_HUB;
            build(context, container, prefs, onSettingsChanged);
        }));

        UiHelper.addSectionHeader(context, container, Localization.get("timers_sec_params"));
        LinearLayout card = UiHelper.createCard(context);

        UiHelper.createSwitchRow(context, card, Localization.get("timers_enable"),
                Localization.get("timers_enable_desc"),
                prefs.getBoolean(ConfigConstants.KEY_ISLAND_TIMERS_ENABLED, true),
                (btn, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_ISLAND_TIMERS_ENABLED, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        container.addView(card);
    }

    // 5. BLUETOOTH SCREEN
    private static void buildBluetoothScreen(Context context, LinearLayout container, SharedPreferences prefs, Runnable onSettingsChanged) {
        container.addView(UiHelper.createBackButton(context, Localization.get("island_title"), () -> {
            sSubScreen = SUB_HUB;
            build(context, container, prefs, onSettingsChanged);
        }));

        UiHelper.addSectionHeader(context, container, Localization.get("bt_sec_params"));
        LinearLayout card = UiHelper.createCard(context);

        UiHelper.createSwitchRow(context, card, Localization.get("bt_enable"),
                Localization.get("bt_enable_desc"),
                prefs.getBoolean(ConfigConstants.KEY_ISLAND_BLUETOOTH_ENABLED, true),
                (btn, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_ISLAND_BLUETOOTH_ENABLED, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        container.addView(card);
    }

    // 6. FLASHLIGHT SCREEN
    private static void buildFlashlightScreen(Context context, LinearLayout container, SharedPreferences prefs, Runnable onSettingsChanged) {
        container.addView(UiHelper.createBackButton(context, Localization.get("island_title"), () -> {
            sSubScreen = SUB_HUB;
            build(context, container, prefs, onSettingsChanged);
        }));

        UiHelper.addSectionHeader(context, container, Localization.get("flash_sec_params"));
        LinearLayout card = UiHelper.createCard(context);

        UiHelper.createSwitchRow(context, card, Localization.get("flash_enable"),
                Localization.get("flash_enable_desc"),
                prefs.getBoolean(ConfigConstants.KEY_ISLAND_FLASHLIGHT_ENABLED, true),
                (btn, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_ISLAND_FLASHLIGHT_ENABLED, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        container.addView(card);
    }

    // 7. CHARGING SCREEN
    private static void buildChargingScreen(Context context, LinearLayout container, SharedPreferences prefs, Runnable onSettingsChanged) {
        container.addView(UiHelper.createBackButton(context, Localization.get("island_title"), () -> {
            sSubScreen = SUB_HUB;
            build(context, container, prefs, onSettingsChanged);
        }));

        UiHelper.addSectionHeader(context, container, Localization.get("charge_sec_params"));
        LinearLayout card = UiHelper.createCard(context);

        UiHelper.createSwitchRow(context, card, Localization.get("charge_enable"),
                Localization.get("charge_enable_desc"),
                prefs.getBoolean(ConfigConstants.KEY_ISLAND_CHARGING_ENABLED, true),
                (btn, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_ISLAND_CHARGING_ENABLED, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        container.addView(card);
    }

    // 8. CALLS SCREEN
    private static void buildCallsScreen(Context context, LinearLayout container, SharedPreferences prefs, Runnable onSettingsChanged) {
        container.addView(UiHelper.createBackButton(context, Localization.get("island_title"), () -> {
            sSubScreen = SUB_HUB;
            build(context, container, prefs, onSettingsChanged);
        }));

        UiHelper.addSectionHeader(context, container, Localization.get("calls_sec_params"));
        LinearLayout card = UiHelper.createCard(context);

        UiHelper.createSwitchRow(context, card, Localization.get("calls_enable"),
                Localization.get("calls_enable_desc"),
                prefs.getBoolean(ConfigConstants.KEY_ISLAND_CALLS_ENABLED, true),
                (btn, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_ISLAND_CALLS_ENABLED, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        container.addView(card);
    }

    // 9. TAXI SCREEN
    private static void buildTaxiScreen(Context context, LinearLayout container, SharedPreferences prefs, Runnable onSettingsChanged) {
        container.addView(UiHelper.createBackButton(context, Localization.get("island_title"), () -> {
            sSubScreen = SUB_HUB;
            build(context, container, prefs, onSettingsChanged);
        }));

        UiHelper.addSectionHeader(context, container, Localization.get("taxi_sec_params"));
        LinearLayout card = UiHelper.createCard(context);

        UiHelper.createSwitchRow(context, card, Localization.get("taxi_enable"),
                Localization.get("taxi_enable_desc"),
                prefs.getBoolean(ConfigConstants.KEY_ISLAND_TAXI_ENABLED, true),
                (btn, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_ISLAND_TAXI_ENABLED, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        container.addView(card);
    }

    // 10. SMS OTP SCREEN
    private static void buildSmsScreen(Context context, LinearLayout container, SharedPreferences prefs, Runnable onSettingsChanged) {
        container.addView(UiHelper.createBackButton(context, Localization.get("island_title"), () -> {
            sSubScreen = SUB_HUB;
            build(context, container, prefs, onSettingsChanged);
        }));

        UiHelper.addSectionHeader(context, container, Localization.get("sms_sec_params"));
        LinearLayout card = UiHelper.createCard(context);

        UiHelper.createSwitchRow(context, card, Localization.get("sms_enable"),
                Localization.get("sms_enable_desc"),
                prefs.getBoolean(ConfigConstants.KEY_ISLAND_SMS_OTP_ENABLED, true),
                (btn, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_ISLAND_SMS_OTP_ENABLED, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        container.addView(card);
    }

    // CUSTOM PACKAGES HELPER
    private static void buildCustomPackagesCard(Context context, LinearLayout container, SharedPreferences prefs,
                                                String prefKey, String headerTitle, Runnable onSettingsChanged) {
        UiHelper.addSectionHeader(context, container, headerTitle);
        LinearLayout card = UiHelper.createCard(context);

        String customStr = prefs.getString(prefKey, "");
        Set<String> customPackages = new LinkedHashSet<>();
        if (!customStr.trim().isEmpty()) {
            for (String raw : customStr.split("[,;\\s\\n\\r]+")) {
                String clean = raw.trim().replaceAll("^[\"']+|[\"']+$", "");
                if (!clean.isEmpty()) {
                    customPackages.add(clean);
                }
            }
        }

        LinearLayout inputRow = new LinearLayout(context);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        inputRow.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 12), UiHelper.dp(context, 16), UiHelper.dp(context, 12));

        EditText etPackage = new EditText(context);
        etPackage.setHint("com.example.app");
        etPackage.setHintTextColor(context.getResources().getColor(R.color.text_secondary, null));
        etPackage.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        etPackage.setTextSize(14);
        etPackage.setSingleLine(true);
        etPackage.setBackground(null);
        inputRow.addView(etPackage, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button btnAdd = new Button(context);
        btnAdd.setText("+");
        btnAdd.setTextSize(18);
        btnAdd.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        btnAdd.setBackgroundResource(R.drawable.bg_btn_secondary);
        btnAdd.setOnClickListener(v -> {
            String input = etPackage.getText().toString().trim();
            if (!TextUtils.isEmpty(input)) {
                for (String part : input.split("[,;\\s\\n\\r]+")) {
                    String clean = part.trim().replaceAll("^[\"']+|[\"']+$", "");
                    if (!clean.isEmpty()) {
                        customPackages.add(clean);
                    }
                }
                prefs.edit().putString(prefKey, TextUtils.join(",", customPackages)).commit();
                if (onSettingsChanged != null) onSettingsChanged.run();
                etPackage.setText("");
                build(context, container, prefs, onSettingsChanged);
            }
        });
        inputRow.addView(btnAdd, new LinearLayout.LayoutParams(UiHelper.dp(context, 44), UiHelper.dp(context, 44)));
        card.addView(inputRow);

        if (!customPackages.isEmpty()) {
            UiHelper.addDivider(context, card);
            for (String pkg : customPackages) {
                LinearLayout itemRow = new LinearLayout(context);
                itemRow.setOrientation(LinearLayout.HORIZONTAL);
                itemRow.setGravity(Gravity.CENTER_VERTICAL);
                itemRow.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 10), UiHelper.dp(context, 16), UiHelper.dp(context, 10));

                TextView tvPkg = new TextView(context);
                tvPkg.setText(pkg);
                tvPkg.setTextSize(13);
                tvPkg.setTextColor(context.getResources().getColor(R.color.text_primary, null));
                itemRow.addView(tvPkg, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView tvRemove = new TextView(context);
                tvRemove.setText("✕");
                tvRemove.setTextSize(14);
                tvRemove.setTextColor(context.getResources().getColor(R.color.accent_red, null));
                tvRemove.setPadding(UiHelper.dp(context, 8), UiHelper.dp(context, 8), UiHelper.dp(context, 8), UiHelper.dp(context, 8));
                tvRemove.setOnClickListener(v -> {
                    customPackages.remove(pkg);
                    prefs.edit().putString(prefKey, TextUtils.join(",", customPackages)).commit();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                    build(context, container, prefs, onSettingsChanged);
                });
                itemRow.addView(tvRemove);
                card.addView(itemRow);
            }
        }

        container.addView(card);
    }

    private static void buildEdgeGlowScreen(Context context, LinearLayout container, SharedPreferences prefs, Runnable onSettingsChanged) {
        container.addView(UiHelper.createBackButton(context, Localization.get("island_title"), () -> {
            sSubScreen = SUB_HUB;
            build(context, container, prefs, onSettingsChanged);
        }));

        // 1. Style Selection
        UiHelper.addSectionHeader(context, container, Localization.get("edge_sec_style"));
        LinearLayout styleCard = UiHelper.createCard(context);

        int currentStyle = prefs.getInt(ConfigConstants.KEY_ISLAND_EDGE_GLOW_STYLE, 0);

        String[][] styles = new String[][] {
                {"0", Localization.get("edge_style_off"), Localization.get("edge_style_off_desc")},
                {"1", Localization.get("edge_style_rainbow"), Localization.get("edge_style_rainbow_desc")},
                {"2", Localization.get("edge_style_comet"), Localization.get("edge_style_comet_desc")},
                {"3", Localization.get("edge_style_neon"), Localization.get("edge_style_neon_desc")},
                {"4", Localization.get("edge_style_pulse"), Localization.get("edge_style_pulse_desc")},
                {"5", Localization.get("edge_style_aurora"), Localization.get("edge_style_aurora_desc")},
                {"6", Localization.get("edge_style_music"), Localization.get("edge_style_music_desc")},
                {"7", Localization.get("edge_style_dual_comets"), Localization.get("edge_style_dual_comets_desc")},
                {"8", Localization.get("edge_style_prism_crystal"), Localization.get("edge_style_prism_crystal_desc")}
        };

        for (int i = 0; i < styles.length; i++) {
            final int styleId = Integer.parseInt(styles[i][0]);
            String title = styles[i][1];
            String desc = styles[i][2];
            boolean selected = (currentStyle == styleId);

            UiHelper.createSelectableRow(context, styleCard, title, desc, selected, v -> {
                prefs.edit().putInt(ConfigConstants.KEY_ISLAND_EDGE_GLOW_STYLE, styleId).apply();
                if (onSettingsChanged != null) onSettingsChanged.run();
                build(context, container, prefs, onSettingsChanged);
            });

            if (i < styles.length - 1) {
                UiHelper.addDivider(context, styleCard);
            }
        }
        container.addView(styleCard);

        // 2. Stroke Width Selection
        UiHelper.addSectionHeader(context, container, Localization.get("edge_sec_width"));
        LinearLayout thickCard = UiHelper.createCard(context);

        int currentThick = prefs.getInt(ConfigConstants.KEY_ISLAND_EDGE_GLOW_WIDTH, 0);

        String[][] thicks = new String[][] {
                {"1", Localization.get("edge_width_thin"), Localization.get("edge_width_thin_desc")},
                {"0", Localization.get("edge_width_normal"), Localization.get("edge_width_normal_desc")},
                {"2", Localization.get("edge_width_bold"), Localization.get("edge_width_bold_desc")}
        };

        for (int i = 0; i < thicks.length; i++) {
            final int thickId = Integer.parseInt(thicks[i][0]);
            String title = thicks[i][1];
            String desc = thicks[i][2];
            boolean selected = (currentThick == thickId);

            UiHelper.createSelectableRow(context, thickCard, title, desc, selected, v -> {
                prefs.edit().putInt(ConfigConstants.KEY_ISLAND_EDGE_GLOW_WIDTH, thickId).apply();
                if (onSettingsChanged != null) onSettingsChanged.run();
                build(context, container, prefs, onSettingsChanged);
            });

            if (i < thicks.length - 1) {
                UiHelper.addDivider(context, thickCard);
            }
        }
        container.addView(thickCard);

        // 3. Keep on Expanded Switch
        UiHelper.addSectionHeader(context, container, Localization.get("edge_sec_options"));
        LinearLayout expandCard = UiHelper.createCard(context);

        boolean expandPersist = prefs.getBoolean(ConfigConstants.KEY_ISLAND_EDGE_GLOW_EXPANDED, true);
        UiHelper.createSwitchRow(context, expandCard,
                Localization.get("edge_opt_persist"),
                Localization.get("edge_opt_persist_desc"),
                expandPersist,
                (btn, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_ISLAND_EDGE_GLOW_EXPANDED, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });
        container.addView(expandCard);
    }

    private static void buildSpotGlowScreen(Context context, LinearLayout container, SharedPreferences prefs, Runnable onSettingsChanged) {
        container.addView(UiHelper.createBackButton(context, Localization.get("island_title"), () -> {
            sSubScreen = SUB_HUB;
            build(context, container, prefs, onSettingsChanged);
        }));

        // 1. Style Selection
        UiHelper.addSectionHeader(context, container, Localization.get("spot_sec_style"));
        LinearLayout styleCard = UiHelper.createCard(context);

        int currentStyle = prefs.getInt(ConfigConstants.KEY_ISLAND_SPOT_GLOW_STYLE, 0);

        String[][] styles = new String[][] {
                {"0", Localization.get("spot_style_off"), Localization.get("spot_style_off_desc")},
                {"1", Localization.get("spot_style_aurora"), Localization.get("spot_style_aurora_desc")},
                {"2", Localization.get("spot_style_sunset"), Localization.get("spot_style_sunset_desc")},
                {"3", Localization.get("spot_style_nebula"), Localization.get("spot_style_nebula_desc")},
                {"4", Localization.get("spot_style_opal"), Localization.get("spot_style_opal_desc")},
                {"5", Localization.get("spot_style_music"), Localization.get("spot_style_music_desc")},
                {"6", Localization.get("spot_style_prism"), Localization.get("spot_style_prism_desc")},
                {"7", Localization.get("spot_style_liquid_wave"), Localization.get("spot_style_liquid_wave_desc")},
                {"8", Localization.get("spot_style_music_wave"), Localization.get("spot_style_music_wave_desc")},
                {"9", Localization.get("spot_style_stardust"), Localization.get("spot_style_stardust_desc")},
                {"10", Localization.get("spot_style_laser_beam"), Localization.get("spot_style_laser_beam_desc")},
                {"11", Localization.get("spot_style_aurora_curtains"), Localization.get("spot_style_aurora_curtains_desc")},
                {"12", Localization.get("spot_style_holo_prism"), Localization.get("spot_style_holo_prism_desc")},
                {"13", Localization.get("spot_style_solar_flare"), Localization.get("spot_style_solar_flare_desc")}
        };

        for (int i = 0; i < styles.length; i++) {
            final int styleId = Integer.parseInt(styles[i][0]);
            String title = styles[i][1];
            String desc = styles[i][2];
            boolean selected = (currentStyle == styleId);

            UiHelper.createSelectableRow(context, styleCard, title, desc, selected, v -> {
                prefs.edit().putInt(ConfigConstants.KEY_ISLAND_SPOT_GLOW_STYLE, styleId).apply();
                if (onSettingsChanged != null) onSettingsChanged.run();
                build(context, container, prefs, onSettingsChanged);
            });

            if (i < styles.length - 1) {
                UiHelper.addDivider(context, styleCard);
            }
        }
        container.addView(styleCard);

        // 2. Size / Coverage Selection
        UiHelper.addSectionHeader(context, container, Localization.get("spot_sec_size"));
        LinearLayout sizeCard = UiHelper.createCard(context);

        int currentSize = prefs.getInt(ConfigConstants.KEY_ISLAND_SPOT_GLOW_SIZE, 0);

        String[][] sizes = new String[][] {
                {"0", Localization.get("spot_size_compact"), Localization.get("spot_size_compact_desc")},
                {"1", Localization.get("spot_size_medium"), Localization.get("spot_size_medium_desc")},
                {"2", Localization.get("spot_size_wide"), Localization.get("spot_size_wide_desc")}
        };

        for (int i = 0; i < sizes.length; i++) {
            final int sizeId = Integer.parseInt(sizes[i][0]);
            String title = sizes[i][1];
            String desc = sizes[i][2];
            boolean selected = (currentSize == sizeId);

            UiHelper.createSelectableRow(context, sizeCard, title, desc, selected, v -> {
                prefs.edit().putInt(ConfigConstants.KEY_ISLAND_SPOT_GLOW_SIZE, sizeId).apply();
                if (onSettingsChanged != null) onSettingsChanged.run();
                build(context, container, prefs, onSettingsChanged);
            });

            if (i < sizes.length - 1) {
                UiHelper.addDivider(context, sizeCard);
            }
        }
        container.addView(sizeCard);

        // 3. Dynamics / Steam Beat Speed Selection
        UiHelper.addSectionHeader(context, container, Localization.get("spot_sec_speed"));
        LinearLayout speedCard = UiHelper.createCard(context);

        int currentSpeed = prefs.getInt(ConfigConstants.KEY_ISLAND_SPOT_GLOW_SPEED, 1);

        String[][] speeds = new String[][] {
                {"0", Localization.get("spot_speed_smooth"), Localization.get("spot_speed_smooth_desc")},
                {"1", Localization.get("spot_speed_bouncy"), Localization.get("spot_speed_bouncy_desc")},
                {"2", Localization.get("spot_speed_turbo"), Localization.get("spot_speed_turbo_desc")}
        };

        for (int i = 0; i < speeds.length; i++) {
            final int speedId = Integer.parseInt(speeds[i][0]);
            String title = speeds[i][1];
            String desc = speeds[i][2];
            boolean selected = (currentSpeed == speedId);

            UiHelper.createSelectableRow(context, speedCard, title, desc, selected, v -> {
                prefs.edit().putInt(ConfigConstants.KEY_ISLAND_SPOT_GLOW_SPEED, speedId).apply();
                if (onSettingsChanged != null) onSettingsChanged.run();
                build(context, container, prefs, onSettingsChanged);
            });

            if (i < speeds.length - 1) {
                UiHelper.addDivider(context, speedCard);
            }
        }
        container.addView(speedCard);

        // 4. Alpha / Opacity Selection
        UiHelper.addSectionHeader(context, container, Localization.get("spot_sec_alpha"));
        LinearLayout alphaCard = UiHelper.createCard(context);

        int currentAlpha = prefs.getInt(ConfigConstants.KEY_ISLAND_SPOT_GLOW_ALPHA, 75);
        UiHelper.createSliderRow(context, alphaCard,
                Localization.get("spot_sec_alpha"),
                Localization.get("spot_alpha_slider_desc"),
                currentAlpha, 0, 100, "%",
                newVal -> {
                    prefs.edit().putInt(ConfigConstants.KEY_ISLAND_SPOT_GLOW_ALPHA, newVal).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });
        container.addView(alphaCard);

        // 5. Display Conditions
        UiHelper.addSectionHeader(context, container, Localization.get("spot_sec_conditions"));
        LinearLayout condCard = UiHelper.createCard(context);

        boolean onlyMusic = prefs.getBoolean(ConfigConstants.KEY_ISLAND_SPOT_GLOW_ONLY_MUSIC, false);
        UiHelper.createSwitchRow(context, condCard,
                Localization.get("spot_only_music"),
                Localization.get("spot_only_music_desc"),
                onlyMusic,
                (btn, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_ISLAND_SPOT_GLOW_ONLY_MUSIC, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        UiHelper.addDivider(context, condCard);

        boolean persistExpanded = prefs.getBoolean(ConfigConstants.KEY_ISLAND_SPOT_GLOW_EXPANDED, true);
        UiHelper.createSwitchRow(context, condCard,
                Localization.get("spot_opt_persist"),
                Localization.get("spot_opt_persist_desc"),
                persistExpanded,
                (btn, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_ISLAND_SPOT_GLOW_EXPANDED, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        container.addView(condCard);
    }

    private static String getSpotGlowStyleName(int style) {
        switch (style) {
            case 1: return Localization.get("spot_style_aurora");
            case 2: return Localization.get("spot_style_sunset");
            case 3: return Localization.get("spot_style_nebula");
            case 4: return Localization.get("spot_style_opal");
            case 5: return Localization.get("spot_style_music");
            case 6: return Localization.get("spot_style_prism");
            case 7: return Localization.get("spot_style_liquid_wave");
            case 8: return Localization.get("spot_style_music_wave");
            case 9: return Localization.get("spot_style_stardust");
            case 10: return Localization.get("spot_style_laser_beam");
            case 11: return Localization.get("spot_style_aurora_curtains");
            case 12: return Localization.get("spot_style_holo_prism");
            case 13: return Localization.get("spot_style_solar_flare");
            default: return Localization.get("spot_style_off");
        }
    }

    private static String getEdgeGlowStyleName(int style) {
        switch (style) {
            case 1: return Localization.get("edge_style_rainbow");
            case 2: return Localization.get("edge_style_comet");
            case 3: return Localization.get("edge_style_neon");
            case 4: return Localization.get("edge_style_pulse");
            case 5: return Localization.get("edge_style_aurora");
            case 6: return Localization.get("edge_style_music");
            case 7: return Localization.get("edge_style_dual_comets");
            case 8: return Localization.get("edge_style_prism_crystal");
            default: return Localization.get("edge_style_off");
        }
    }

    private static String getRingStyleName(int style) {
        switch (style) {
            case 1: return Localization.get("ring_style_rainbow");
            case 2: return Localization.get("ring_style_comet");
            case 3: return Localization.get("ring_style_neon");
            case 4: return Localization.get("ring_style_pulse");
            default: return Localization.get("ring_style_default");
        }
    }

    // 13. EXPANDED ISLAND BACKGROUND SCREEN
    private static void buildExpandedBgScreen(Context context, LinearLayout container, SharedPreferences prefs, Runnable onSettingsChanged) {
        container.addView(UiHelper.createBackButton(context, Localization.get("island_title"), () -> {
            sSubScreen = SUB_HUB;
            build(context, container, prefs, onSettingsChanged);
        }));

        loadSavedBgImage(context);

        // 1. Master switch
        UiHelper.addSectionHeader(context, container, Localization.get("island_bg_master"));
        LinearLayout cardMaster = UiHelper.createCard(context);
        UiHelper.createSwitchRow(context, cardMaster, Localization.get("island_bg_master"),
                Localization.get("island_bg_master_desc"),
                prefs.getBoolean(ConfigConstants.KEY_ISLAND_EXPANDED_BG_ENABLED, false),
                (btn, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_ISLAND_EXPANDED_BG_ENABLED, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });
        container.addView(cardMaster);

        // 2. Preview and Image picker
        UiHelper.addSectionHeader(context, container, Localization.get("island_bg_sec_preview"));
        LinearLayout cardPreview = UiHelper.createCard(context);
        cardPreview.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16));

        // Expanded Island Mockup Frame
        FrameLayout previewFrame = new FrameLayout(context);
        previewFrame.setClipToOutline(true);
        previewFrame.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), UiHelper.dp(context, 26));
            }
        });

        GradientDrawable frameBg = new GradientDrawable();
        frameBg.setShape(GradientDrawable.RECTANGLE);
        frameBg.setCornerRadius(UiHelper.dp(context, 26));
        frameBg.setColor(Color.parseColor("#0C1015"));
        frameBg.setStroke(UiHelper.dp(context, 1), Color.parseColor("#263238"));
        previewFrame.setBackground(frameBg);

        int currentAlpha = prefs.getInt(ConfigConstants.KEY_ISLAND_EXPANDED_BG_ALPHA, 80);

        // Background Image View
        sPreviewBg = new ImageView(context);
        sPreviewBg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        sPreviewBg.setAlpha(currentAlpha / 100.0f);
        if (sLoadedBgBitmap != null && !sLoadedBgBitmap.isRecycled()) {
            sPreviewBg.setImageBitmap(sLoadedBgBitmap);
        }
        previewFrame.addView(sPreviewBg, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Dark tint overlay to ensure mockup controls stand out
        View tintOverlay = new View(context);
        tintOverlay.setBackgroundColor(Color.parseColor("#4D000000"));
        previewFrame.addView(tintOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Mock Media Player Layout
        LinearLayout mockContent = new LinearLayout(context);
        mockContent.setOrientation(LinearLayout.VERTICAL);
        mockContent.setPadding(UiHelper.dp(context, 14), UiHelper.dp(context, 12), UiHelper.dp(context, 14), UiHelper.dp(context, 12));

        LinearLayout topRow = new LinearLayout(context);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        // Mock Album Art
        FrameLayout albumArt = new FrameLayout(context);
        GradientDrawable artBg = new GradientDrawable();
        artBg.setShape(GradientDrawable.RECTANGLE);
        artBg.setCornerRadius(UiHelper.dp(context, 10));
        artBg.setColor(Color.parseColor("#1E293B"));
        albumArt.setBackground(artBg);

        ImageView albumIcon = new ImageView(context);
        albumIcon.setImageResource(R.drawable.ic_cat_music);
        albumIcon.setColorFilter(Color.WHITE);
        albumIcon.setPadding(UiHelper.dp(context, 8), UiHelper.dp(context, 8), UiHelper.dp(context, 8), UiHelper.dp(context, 8));
        albumArt.addView(albumIcon, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        topRow.addView(albumArt, new LinearLayout.LayoutParams(UiHelper.dp(context, 44), UiHelper.dp(context, 44)));

        // Track Title & Artist
        LinearLayout textCol = new LinearLayout(context);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setPadding(UiHelper.dp(context, 12), 0, UiHelper.dp(context, 8), 0);

        TextView tvTrack = new TextView(context);
        tvTrack.setText(Localization.get("island_bg_mock_title"));
        tvTrack.setTextSize(13);
        tvTrack.setTypeface(Typeface.DEFAULT_BOLD);
        tvTrack.setTextColor(Color.WHITE);
        tvTrack.setSingleLine(true);
        tvTrack.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(tvTrack);

        TextView tvArtist = new TextView(context);
        tvArtist.setText(Localization.get("island_bg_mock_artist"));
        tvArtist.setTextSize(11);
        tvArtist.setTextColor(Color.parseColor("#90A4AE"));
        tvArtist.setSingleLine(true);
        tvArtist.setPadding(0, UiHelper.dp(context, 2), 0, 0);
        textCol.addView(tvArtist);

        topRow.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // Mock Play Controls (⏮ ⏸ ⏭)
        LinearLayout controlsRow = new LinearLayout(context);
        controlsRow.setOrientation(LinearLayout.HORIZONTAL);
        controlsRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvPrev = new TextView(context);
        tvPrev.setText("⏮");
        tvPrev.setTextSize(16);
        tvPrev.setTextColor(Color.WHITE);
        tvPrev.setPadding(UiHelper.dp(context, 6), UiHelper.dp(context, 4), UiHelper.dp(context, 6), UiHelper.dp(context, 4));
        controlsRow.addView(tvPrev);

        FrameLayout playBtn = new FrameLayout(context);
        GradientDrawable playBg = new GradientDrawable();
        playBg.setShape(GradientDrawable.OVAL);
        playBg.setColor(Color.WHITE);
        playBtn.setBackground(playBg);

        TextView tvPlay = new TextView(context);
        tvPlay.setText("⏸");
        tvPlay.setTextSize(13);
        tvPlay.setTextColor(Color.BLACK);
        tvPlay.setGravity(Gravity.CENTER);
        playBtn.addView(tvPlay, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        controlsRow.addView(playBtn, new LinearLayout.LayoutParams(UiHelper.dp(context, 32), UiHelper.dp(context, 32)));

        TextView tvNext = new TextView(context);
        tvNext.setText("⏭");
        tvNext.setTextSize(16);
        tvNext.setTextColor(Color.WHITE);
        tvNext.setPadding(UiHelper.dp(context, 6), UiHelper.dp(context, 4), UiHelper.dp(context, 6), UiHelper.dp(context, 4));
        controlsRow.addView(tvNext);

        topRow.addView(controlsRow);
        mockContent.addView(topRow);

        // Mock Progress Bar
        View progressBg = new View(context);
        GradientDrawable pbDraw = new GradientDrawable();
        pbDraw.setShape(GradientDrawable.RECTANGLE);
        pbDraw.setCornerRadius(UiHelper.dp(context, 2));
        pbDraw.setColor(Color.parseColor("#455A64"));
        progressBg.setBackground(pbDraw);
        LinearLayout.LayoutParams pblp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(context, 3));
        pblp.topMargin = UiHelper.dp(context, 10);
        mockContent.addView(progressBg, pblp);

        previewFrame.addView(mockContent, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_VERTICAL));

        cardPreview.addView(previewFrame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(context, 96)));

        // Action Buttons under preview
        View spacer1 = new View(context);
        cardPreview.addView(spacer1, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(context, 14)));

        Button btnPick = new Button(context);
        btnPick.setText(Localization.get("island_bg_btn_pick"));
        btnPick.setTextSize(14);
        btnPick.setTextColor(0xFF000000);
        btnPick.setBackgroundResource(R.drawable.bg_btn_primary);
        btnPick.setOnClickListener(v -> {
            if (context instanceof MainActivity) {
                ((MainActivity) context).pickImage(uri -> onBgImageSelected(context, uri, prefs, onSettingsChanged));
            }
        });
        cardPreview.addView(btnPick, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(context, 44)));

        View spacer2 = new View(context);
        cardPreview.addView(spacer2, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(context, 8)));

        Button btnReset = new Button(context);
        btnReset.setText(Localization.get("island_bg_btn_reset"));
        btnReset.setTextSize(14);
        btnReset.setTextColor(0xFFFF5252);
        btnReset.setBackgroundResource(R.drawable.bg_btn_secondary);
        btnReset.setOnClickListener(v -> resetBgImage(context, prefs, onSettingsChanged));
        cardPreview.addView(btnReset, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(context, 44)));

        container.addView(cardPreview);

        // 3. Opacity Slider
        UiHelper.addSectionHeader(context, container, Localization.get("island_bg_sec_alpha"));
        LinearLayout cardAlpha = UiHelper.createCard(context);
        UiHelper.createSliderRow(context, cardAlpha,
                String.format(Localization.get("island_bg_alpha_label"), currentAlpha),
                Localization.get("island_bg_alpha_desc"),
                currentAlpha, 10, 100, "%",
                newAlpha -> {
                    prefs.edit().putInt(ConfigConstants.KEY_ISLAND_EXPANDED_BG_ALPHA, newAlpha).apply();
                    if (sPreviewBg != null) {
                        sPreviewBg.setAlpha(newAlpha / 100.0f);
                    }
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });
        container.addView(cardAlpha);
    }

    private static void onBgImageSelected(Context context, Uri uri, SharedPreferences prefs, Runnable onSettingsChanged) {
        if (uri == null) return;
        new Thread(() -> {
            try (InputStream in = context.getContentResolver().openInputStream(uri)) {
                Bitmap bmp = BitmapFactory.decodeStream(in);
                if (bmp == null) return;

                int maxDim = 1080;
                if (bmp.getWidth() > maxDim || bmp.getHeight() > maxDim) {
                    float ratio = Math.min((float) maxDim / bmp.getWidth(), (float) maxDim / bmp.getHeight());
                    bmp = Bitmap.createScaledBitmap(bmp, Math.round(bmp.getWidth() * ratio), Math.round(bmp.getHeight() * ratio), true);
                }

                File dst = new File(context.getFilesDir(), ConfigConstants.FILE_ISLAND_BG);
                File tmp = new File(context.getFilesDir(), "island_bg.tmp");
                try (FileOutputStream fos = new FileOutputStream(tmp)) {
                    bmp.compress(Bitmap.CompressFormat.PNG, 95, fos);
                    fos.getFD().sync();
                }
                tmp.renameTo(dst);

                SoftRebootExecutor.runAsRoot("cp -f '" + dst.getAbsolutePath() + "' /data/local/tmp/neorigin_island_bg.png\n" +
                        "chmod 644 /data/local/tmp/neorigin_island_bg.png\n" +
                        "chcon u:object_r:system_file:s0 /data/local/tmp/neorigin_island_bg.png 2>/dev/null || true\n");

                final Bitmap finalBmp = bmp;
                if (context instanceof android.app.Activity) {
                    ((android.app.Activity) context).runOnUiThread(() -> {
                        sLoadedBgBitmap = finalBmp;
                        if (sPreviewBg != null) {
                            sPreviewBg.setImageBitmap(finalBmp);
                        }
                        prefs.edit().putBoolean(ConfigConstants.KEY_ISLAND_EXPANDED_BG_ENABLED, true).apply();
                        if (onSettingsChanged != null) onSettingsChanged.run();
                        Toast.makeText(context, Localization.get("island_bg_toast_saved"), Toast.LENGTH_SHORT).show();
                    });
                }
            } catch (Throwable t) {
                if (context instanceof android.app.Activity) {
                    ((android.app.Activity) context).runOnUiThread(() ->
                            Toast.makeText(context, "Error: " + t.getMessage(), Toast.LENGTH_SHORT).show()
                    );
                }
            }
        }).start();
    }

    private static void resetBgImage(Context context, SharedPreferences prefs, Runnable onSettingsChanged) {
        new Thread(() -> {
            new File(context.getFilesDir(), ConfigConstants.FILE_ISLAND_BG).delete();
            SoftRebootExecutor.runAsRoot("rm -f /data/local/tmp/neorigin_island_bg.png\n");
            prefs.edit().putBoolean(ConfigConstants.KEY_ISLAND_EXPANDED_BG_ENABLED, false).apply();
            if (context instanceof android.app.Activity) {
                ((android.app.Activity) context).runOnUiThread(() -> {
                    sLoadedBgBitmap = null;
                    if (sPreviewBg != null) {
                        sPreviewBg.setImageDrawable(null);
                    }
                    if (onSettingsChanged != null) onSettingsChanged.run();
                    Toast.makeText(context, Localization.get("island_bg_toast_reset"), Toast.LENGTH_SHORT).show();
                });
            }
        }).start();
    }

    private static void loadSavedBgImage(Context context) {
        if (sLoadedBgBitmap != null && !sLoadedBgBitmap.isRecycled()) return;
        try {
            File f = new File(context.getFilesDir(), ConfigConstants.FILE_ISLAND_BG);
            if (f.exists()) {
                sLoadedBgBitmap = BitmapFactory.decodeFile(f.getAbsolutePath());
            }
        } catch (Throwable ignored) {}
    }
}
