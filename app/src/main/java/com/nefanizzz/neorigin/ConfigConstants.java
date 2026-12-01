package com.nefanizzz.neorigin;

import android.net.Uri;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

public final class ConfigConstants {
    private ConfigConstants() {}

    public static final String AUTHORITY = "com.nefanizzz.neorigin.provider";
    public static final Uri CONTENT_URI = Uri.parse("content://" + AUTHORITY + "/settings");
    public static final String ACTION_SETTINGS_CHANGED = "com.nefanizzz.neorigin.ACTION_SETTINGS_CHANGED";

    public static final String PREFS_NAME = "neorigin_settings";

    // Master Module Switches
    public static final String KEY_ISLAND_ENABLED = "island_enabled";
    public static final String KEY_POWER_ENABLED = "power_menu_enabled";
    public static final String KEY_CENTER_ENABLED = "center_menu_enabled";
    public static final String KEY_ABOUT_PHONE_ENABLED = "about_phone_enabled";
    public static final String KEY_ACTIONS_ENABLED = "root_actions_enabled";
    public static final String KEY_GOOGLE_SEARCH_ENABLED = "google_search_enabled";
    public static final String KEY_SYSTEM_FONT_ENABLED = "system_font_enabled";
    public static final String KEY_SYSTEM_FONT_PATH = "system_font_path";
    public static final String KEY_SYSTEM_FONT_NAME = "system_font_name";
    public static final String KEY_SYSTEM_FONT_HISTORY = "system_font_history";
    public static final String FONT_GLOBAL_PATH = "/data/local/tmp/neorigin_system_font.ttf";

    // Power Menu Settings
    public static final String KEY_POWER_SLIDER_ENABLED = "power_slider_enabled";
    public static final String KEY_POWER_SLIDER_TEXT = "power_slider_text";
    public static final String KEY_POWER_SLIDER_BELOW_REBOOT = "power_slider_below_reboot"; // boolean (default false)
    public static final String KEY_POWER_LONG_PRESS_ENABLED = "power_long_press_enabled";
    public static final String DEFAULT_POWER_SLIDER_TEXT = "soft reboot";

    // Dynamic Island Settings
    public static final String KEY_ISLAND_ALLOW_ALL = "island_allow_all";
    public static final String KEY_ISLAND_ALLOW_LOCKSCREEN = "island_allow_lockscreen";
    public static final String KEY_ISLAND_ENABLED_PACKAGES = "island_enabled_packages";
    public static final String KEY_ISLAND_CUSTOM_PACKAGES = "island_custom_packages";
    public static final String KEY_ISLAND_MUSIC_BLACKLIST = "island_music_blacklist";

    // Dynamic Island Download Progress Settings
    public static final String KEY_ISLAND_DOWNLOADS_ENABLED = "island_downloads_enabled";
    public static final String KEY_ISLAND_DOWNLOAD_ALL = "island_download_all";
    public static final String KEY_ISLAND_DOWNLOAD_PACKAGES = "island_download_packages";
    public static final String KEY_ISLAND_DOWNLOAD_CUSTOM = "island_download_custom";
    public static final String KEY_ISLAND_DOWNLOAD_BLACKLIST = "island_download_blacklist";
    public static final String KEY_ISLAND_DOWNLOAD_PERCENT_OUTSIDE = "island_download_percent_outside"; // boolean (default false)
    public static final String KEY_ISLAND_DOWNLOAD_SPEED_PILL = "island_download_speed_pill"; // boolean (default true)
    public static final String KEY_ISLAND_DOWNLOAD_EXIT_ANIM = "island_download_exit_anim"; // boolean (default true)

    // Dynamic Island Ring Customization
    public static final String KEY_ISLAND_RING_STYLE = "island_ring_style"; // 0: Default, 1: Rainbow, 2: Comet, 3: Neon, 4: Pulse
    public static final String KEY_ISLAND_RING_THICKNESS = "island_ring_thickness"; // 0: Normal, 1: Thin, 2: Thick

    // Dynamic Island Border / Edge Glow Customization
    public static final String KEY_ISLAND_EDGE_GLOW_STYLE = "island_edge_glow_style"; // 0: Off, 1: Rainbow, 2: Comet, 3: Neon, 4: Pulse, 5: Aurora, 6: Music, 7: Dual Comets, 8: Prism Crystal
    public static final String KEY_ISLAND_EDGE_GLOW_WIDTH = "island_edge_glow_width"; // 0: Normal (3.5dp), 1: Thin (2dp), 2: Bold (5.5dp)
    public static final String KEY_ISLAND_EDGE_GLOW_EXPANDED = "island_edge_glow_expanded"; // boolean (default true)

    // Dynamic Island Ambient Spot Glow (Мягкое переливание пятнами)
    public static final String KEY_ISLAND_SPOT_GLOW_STYLE = "island_spot_glow_style"; // 0: Off, 1: Aurora, 2: Sunset, 3: Nebula, 4: Opal, 5: Dynamic Art, 6: Prism, 7: Liquid Wave, 8: Music Wave, 9: Stardust, 10: Laser Beam, 11: Aurora Curtains, 12: Holo Prism, 13: Solar Flare
    public static final String KEY_ISLAND_SPOT_GLOW_SIZE = "island_spot_glow_size"; // 0: Compact (~30%), 1: Medium (~42%), 2: Wide (~55%)
    public static final String KEY_ISLAND_SPOT_GLOW_SPEED = "island_spot_glow_speed"; // 0: Normal, 1: Bouncy Steam (Ритмичный пар), 2: Turbo Beats
    public static final String KEY_ISLAND_SPOT_GLOW_ONLY_MUSIC = "island_spot_glow_only_music"; // boolean (default false)
    public static final String KEY_ISLAND_SPOT_GLOW_EXPANDED = "island_spot_glow_expanded"; // boolean (default true)
    public static final String KEY_ISLAND_SPOT_GLOW_ALPHA = "island_spot_glow_alpha"; // int: 25, 50, 75, 100 (default 75)

    // Dynamic Island Expanded Background Image & Opacity
    public static final String KEY_ISLAND_EXPANDED_BG_ENABLED = "island_expanded_bg_enabled"; // boolean (default false)
    public static final String KEY_ISLAND_EXPANDED_BG_ALPHA = "island_expanded_bg_alpha"; // int 10-100 (default 80)
    public static final String FILE_ISLAND_BG = "island_expanded_bg.png";
    public static final Uri URI_ISLAND_BG = Uri.parse("content://" + AUTHORITY + "/island_bg");
    public static final String ISLAND_BG_GLOBAL_PATH = "/data/local/tmp/neorigin_island_bg.png";

    // Custom App Background
    public static final String KEY_APP_BG_ENABLED = "app_bg_enabled"; // boolean (default false)
    public static final String KEY_APP_BG_TARGET_SETTINGS = "app_bg_target_settings"; // boolean (default true)
    public static final String KEY_APP_BG_TARGET_CONTACTS = "app_bg_target_contacts"; // boolean (default true)
    public static final String KEY_APP_BG_TARGET_MMS = "app_bg_target_mms"; // boolean (default true)
    public static final String KEY_APP_BG_TARGET_SYSTEM = "app_bg_target_system"; // boolean (default false)
    public static final String FILE_APP_BG = "custom_app_bg.png";
    public static final Uri URI_APP_BG = Uri.parse("content://" + AUTHORITY + "/app_bg");

    // AOD & Lockscreen Music Art
    public static final String KEY_AOD_MUSIC_COVER = "aod_music_cover"; // boolean (default false)
    public static final String KEY_ISLAND_COVER_FLIP_ANIMATION = "island_cover_flip_animation"; // boolean (default true)

    // Liquid Glass Notification Shade & Blur Style Controller (LiquidVivo compatible)
    public static final String KEY_LIQUID_GLASS_ENABLED = "liquid_glass_enabled"; // boolean (default false)
    public static final String KEY_ENABLE_BLUR = "enable_blur"; // boolean (default false)
    public static final String KEY_ENABLE_LIQUID_GLASS = "enable_liquidglass"; // boolean (default false)
    public static final String KEY_ENABLE_ISLAND_BLUR = "enable_islandblur"; // boolean (default false)

    public static final String KEY_RADIUS_SCALE = "blur_radius_scale"; // int (0-200, default 100)
    public static final String KEY_ALPHA_SCALE = "blur_alpha_scale"; // int (0-200, default 100)
    public static final String KEY_RADIUS_PREFIX = "blur_radius_scale_";
    public static final String KEY_ALPHA_PREFIX = "blur_alpha_scale_";

    public static final String KEY_BLUR_GLASS_OPACITY = "blur_glass_opacity"; // int (0-100, default 40)
    public static final String KEY_GLASS_BLUR_RADIUS_PX = "blur_glass_radius_px"; // int (0-32, default 8)

    // Legacy NeOrigin keys for backwards compatibility
    public static final String KEY_LIQUID_GLASS_RADIUS = "liquid_glass_radius";
    public static final String KEY_LIQUID_GLASS_SPECULAR = "liquid_glass_specular";
    public static final String KEY_LIQUID_GLASS_MATERIAL = "liquidglass_material";
    public static final String KEY_SHADE_BACKDROP_BLUR = "shade_backdrop_blur_percent";
    public static final String KEY_HEADS_UP_BLUR = "heads_up_blur_percent";
    public static final String KEY_SIDEBAR_BLUR = "sidebar_blur_percent";
    public static final String KEY_ISLAND_GLASS_TRANSPARENCY = "island_glass_transparency_percent";

    public static String getRadiusKey(String sceneSuffix) {
        return KEY_RADIUS_PREFIX + sceneSuffix;
    }

    public static String getAlphaKey(String sceneSuffix) {
        return KEY_ALPHA_PREFIX + sceneSuffix;
    }

    // Dynamic Island Additional Features
    public static final String KEY_ISLAND_TIMERS_ENABLED = "island_timers_enabled";
    public static final String KEY_ISLAND_BLUETOOTH_ENABLED = "island_bluetooth_enabled";
    public static final String KEY_ISLAND_FLASHLIGHT_ENABLED = "island_flashlight_enabled";
    public static final String KEY_ISLAND_CHARGING_ENABLED = "island_charging_enabled";
    public static final String KEY_ISLAND_CALLS_ENABLED = "island_calls_enabled";
    public static final String KEY_ISLAND_TAXI_ENABLED = "island_taxi_enabled";
    public static final String KEY_ISLAND_SMS_OTP_ENABLED = "island_sms_otp_enabled";
    public static final String KEY_ISLAND_LSPOSED_ENABLED = "island_lsposed_enabled";
    public static final String KEY_ISLAND_PRIVACY_ENABLED = "island_privacy_enabled";

    // Status bar clock with seconds
    public static final String KEY_CLOCK_SECONDS_ENABLED = "clock_seconds_enabled";

    // NeThemes module
    public static final String KEY_THEMES_ENABLED = "themes_enabled";

    // Standalone Control Center / Notification Shade blur radius
    public static final String KEY_SHADE_BLUR_ENABLED = "shade_blur_enabled";
    public static final String KEY_SHADE_BLUR_RADIUS = "shade_blur_radius";

    // Google Search & Circle to Search Settings
    public static final String KEY_GOOGLE_CTS_ENABLED = "google_cts_enabled";
    public static final String KEY_GOOGLE_CTS_HOME_HOLD = "google_cts_home_hold";
    public static final String KEY_GOOGLE_CTS_GESTURE_HOLD = "google_cts_gesture_hold";
    public static final String KEY_GOOGLE_POWER_ASSISTANT = "google_power_assistant";

    // About Banner Settings
    public static final Uri URI_BANNER = Uri.parse("content://" + AUTHORITY + "/banner");
    public static final Uri URI_BANNER_TEXTS = Uri.parse("content://" + AUTHORITY + "/texts");
    public static final String FILE_BANNER = "banner.webp";
    public static final String FILE_BANNER_TEXTS = "banner_texts.txt";
    public static final String RES_ABOUT_PHONE_ORIGIN = "about_phone_origin_os_rom16";

    // System font delivered through the ContentProvider (SELinux-safe cross-process access)
    public static final Uri URI_SYSTEM_FONT = Uri.parse("content://" + AUTHORITY + "/font");

    // Default player list
    public static final String[] DEFAULT_PLAYERS = new String[] {
            "com.spotify.music",                // Spotify
            "com.spotify.lite",                 // Spotify Lite
            "com.apple.android.music",          // Apple Music
            "ru.yandex.music",                  // Яндекс Музыка
            "com.soundcloud.android",           // SoundCloud
            "com.google.android.apps.youtube.music", // YouTube Music (Official)
            "app.revanced.android.apps.youtube.music", // YouTube Music ReVanced
            "com.vanced.android.apps.youtube.music", // YouTube Music Vanced
            "com.google.android.youtube",             // YouTube (Official)
            "app.revanced.android.youtube",           // YouTube ReVanced
            "app.rvx.android.youtube",                // YouTube RVX
            "app.morphe.android.youtube",             // YouTube Morphe
            "app.morphe.youtube",                     // YouTube Morphe alternative
            "com.vanced.android.youtube",             // YouTube Vanced
            "it.vfsfitvnm.vimusic",             // ViMusic
            "com.zionhuang.music",              // InnerTune
            "com.swn.sberzvuk",                 // СберЗвук / Звук
            "com.vkontakte.android",            // VK Музыка
            "com.vk.vkclient",                  // VK
            "com.maxmpz.audioplayer",           // Poweramp
            "com.aimp.player",                  // AIMP
            "deezer.android.app",               // Deezer
            "com.tidal.mobile",                 // Tidal
            "com.amazon.mp3",                   // Amazon Music
            "org.videolan.vlc",                 // VLC
            "com.stellio.music",                // Stellio
            "com.foobar2000.foobar2000",        // foobar2000
            "in.krosbits.musicolet",            // Musicolet
            "com.jetappfactory.jetaudio",       // jetAudio
            "com.jetappfactory.jetaudioplus",   // jetAudio Plus
            "com.audiomack",                    // Audiomack
            "com.neutroncode.mp",               // Neutron
            "com.anghami",                      // Anghami
            "com.pandora.android",              // Pandora
            "radiotime.player",                 // TuneIn Radio
            "com.qobuz.music"                   // Qobuz
    };

    public static Set<String> getDefaultPlayersSet() {
        return new LinkedHashSet<>(Arrays.asList(DEFAULT_PLAYERS));
    }

    // Known default download packages (browsers, Google Play, store, download manager)
    public static final String[] DEFAULT_DOWNLOAD_PACKAGES = new String[] {
            "com.android.vending",              // Google Play Маркет
            "com.android.chrome",               // Google Chrome
            "com.chrome.beta",                  // Chrome Beta
            "com.chrome.dev",                   // Chrome Dev
            "com.chrome.canary",                // Chrome Canary
            "com.android.providers.downloads",  // Диспетчер загрузок (Download Manager)
            "com.vivo.browser",                 // Браузер Vivo
            "com.vivo.browser.intl",            // Браузер Vivo (International)
            "com.yandex.browser",               // Яндекс Браузер
            "org.mozilla.firefox",              // Firefox
            "org.mozilla.firefox_beta",         // Firefox Beta
            "org.mozilla.fenix",                // Fenix (Firefox)
            "com.opera.browser",                // Opera
            "com.opera.mini.native",            // Opera Mini
            "com.opera.touch",                  // Opera Touch
            "com.opera.gx",                     // Opera GX
            "com.kiwibrowser.browser",          // Kiwi Browser
            "com.brave.browser",                // Brave Browser
            "com.brave.browser_beta",           // Brave Beta
            "com.brave.browser_nightly",        // Brave Nightly
            "com.microsoft.emmx",               // Microsoft Edge
            "com.sec.android.app.sbrowser",     // Samsung Internet
            "com.sec.android.app.sbrowser.beta",// Samsung Internet Beta
            "mark.via.gp",                      // Via Browser
            "com.vivaldi.browser",              // Vivaldi
            "com.mi.globalbrowser",             // Mi Browser
            "org.telegram.messenger",           // Telegram
            "idm.internet.download.manager",    // 1DM
            "idm.internet.download.manager.plus",// 1DM+
            "com.dv.adm"                        // ADM
    };

    public static Set<String> getDefaultDownloadPackagesSet() {
        return new LinkedHashSet<>(Arrays.asList(DEFAULT_DOWNLOAD_PACKAGES));
    }
}
