package com.nefanizzz.neorigin.xposed;

import android.content.Context;
import android.content.res.Resources;
import android.os.Build;
import android.os.LocaleList;

import java.util.Locale;

public class IslandLocale {

    public static final String LANG_RU = "ru";
    public static final String LANG_EN = "en";
    public static final String LANG_VI = "vi";

    public static String getLanguage(Context context) {
        try {
            Locale locale = null;
            if (context != null) {
                try {
                    Resources res = context.getResources();
                    if (res != null && res.getConfiguration() != null) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                            LocaleList locales = res.getConfiguration().getLocales();
                            if (locales != null && !locales.isEmpty()) {
                                locale = locales.get(0);
                            }
                        }
                        if (locale == null) {
                            locale = res.getConfiguration().locale;
                        }
                    }
                } catch (Throwable ignored) {}
            }

            if (locale == null) {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        LocaleList sysLocales = Resources.getSystem().getConfiguration().getLocales();
                        if (sysLocales != null && !sysLocales.isEmpty()) {
                            locale = sysLocales.get(0);
                        }
                    }
                } catch (Throwable ignored) {}
            }

            if (locale == null) {
                locale = Locale.getDefault();
            }

            if (locale != null) {
                String lang = locale.getLanguage();
                if (lang != null) {
                    lang = lang.toLowerCase(Locale.ROOT);
                    if (LANG_VI.equals(lang)) return LANG_VI;
                    if (LANG_RU.equals(lang) || "be".equals(lang) || "uk".equals(lang) || "kk".equals(lang)) return LANG_RU;
                    if (LANG_EN.equals(lang)) return LANG_EN;
                }
            }
        } catch (Throwable ignored) {}
        return LANG_EN;
    }

    // Flashlight strings
    public static String getFlashlightIslandContent(Context ctx) {
        String lang = getLanguage(ctx);
        if (LANG_VI.equals(lang)) return "BẬT";
        if (LANG_RU.equals(lang)) return "ВКЛ";
        return "ON";
    }

    public static String getFlashlightTitle(Context ctx) {
        String lang = getLanguage(ctx);
        if (LANG_VI.equals(lang)) return "Đèn pin đang bật";
        if (LANG_RU.equals(lang)) return "Фонарик активен";
        return "Flashlight active";
    }

    public static String getFlashlightDesc(Context ctx) {
        String lang = getLanguage(ctx);
        if (LANG_VI.equals(lang)) return "Chạm vào đảo để tắt";
        if (LANG_RU.equals(lang)) return "Нажмите на островок для выключения";
        return "Tap island to turn off";
    }

    public static String getFlashlightOffToast(Context ctx) {
        String lang = getLanguage(ctx);
        if (LANG_VI.equals(lang)) return "Đã tắt đèn pin";
        if (LANG_RU.equals(lang)) return "Фонарик выключен";
        return "Flashlight turned off";
    }

    // Privacy (Camera / Microphone)
    public static String getPrivacyText(Context ctx, boolean mic, boolean cam) {
        String lang = getLanguage(ctx);
        if (mic && cam) {
            if (LANG_RU.equals(lang)) return "Камера·микро";
            return "Camera · Mic";
        } else if (cam) {
            if (LANG_RU.equals(lang)) return "Камера";
            return "Camera";
        } else {
            if (LANG_VI.equals(lang)) return "Micro";
            if (LANG_RU.equals(lang)) return "Микрофон";
            return "Microphone";
        }
    }

    // Module installed (LSPosed)
    public static String getModuleInstalledText(Context ctx, String moduleName) {
        String lang = getLanguage(ctx);
        boolean hasName = moduleName != null && !moduleName.trim().isEmpty();
        String name = hasName ? moduleName.trim() : "";
        if (LANG_VI.equals(lang)) {
            return hasName ? ("Đã cài đặt mô-đun " + name) : "Đã cài đặt mô-đun";
        }
        if (LANG_RU.equals(lang)) {
            return hasName ? ("Установлен модуль " + name) : "Установлен модуль";
        }
        return hasName ? ("Installed module " + name) : "Module installed";
    }

    // Charging
    public static String getChargingWirelessTitle(Context ctx, int percent) {
        String lang = getLanguage(ctx);
        if (LANG_VI.equals(lang)) return "Sạc không dây • " + percent + "%";
        if (LANG_RU.equals(lang)) return "Беспроводная • " + percent + "%";
        return "Wireless • " + percent + "%";
    }

    public static String getChargingNormalTitle(Context ctx, int percent) {
        String lang = getLanguage(ctx);
        if (LANG_VI.equals(lang)) return "Đang sạc • " + percent + "%";
        if (LANG_RU.equals(lang)) return "Зарядка • " + percent + "%";
        return "Charging • " + percent + "%";
    }

    public static String getChargingPercentText(Context ctx, int percent) {
        String lang = getLanguage(ctx);
        if (LANG_VI.equals(lang)) return percent + "% đã sạc";
        if (LANG_RU.equals(lang)) return percent + "% заряжено";
        return percent + "% charged";
    }

    // Bluetooth
    public static String getBluetoothDefaultName(Context ctx) {
        String lang = getLanguage(ctx);
        if (LANG_VI.equals(lang)) return "Tai nghe";
        if (LANG_RU.equals(lang)) return "Наушники";
        return "Headphones";
    }

    public static String getBluetoothConnectedText(Context ctx) {
        String lang = getLanguage(ctx);
        if (LANG_VI.equals(lang)) return "Đã kết nối";
        if (LANG_RU.equals(lang)) return "Подключено";
        return "Connected";
    }

    // OTP Code
    public static String getOtpCopiedToast(Context ctx, String code) {
        String lang = getLanguage(ctx);
        if (LANG_VI.equals(lang)) return "Đã sao chép mã " + code + "!";
        if (LANG_RU.equals(lang)) return "Код " + code + " скопирован!";
        return "Code " + code + " copied!";
    }

    public static String getOtpIslandContent(Context ctx, String code) {
        String lang = getLanguage(ctx);
        if (LANG_VI.equals(lang)) return "Mã: " + code;
        if (LANG_RU.equals(lang)) return "Код: " + code;
        return "Code: " + code;
    }
}
