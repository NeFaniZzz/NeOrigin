package com.nefanizzz.neorigin.ui.screens;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import com.nefanizzz.neorigin.MainActivity;
import com.nefanizzz.neorigin.ModuleStatus;
import com.nefanizzz.neorigin.R;
import com.nefanizzz.neorigin.ui.Localization;
import com.nefanizzz.neorigin.ui.UiHelper;

public class SettingsScreen {

    public static final String PREF_THEME = "pref_theme"; // "dark", "light", "system"
    public static final String PREF_LANG = "pref_lang";   // "ru", "en"

    public static void build(MainActivity activity, LinearLayout container, SharedPreferences prefs, Runnable onAboutClick) {
        container.removeAllViews();

        boolean isActive = ModuleStatus.isCoreActive(activity);
        boolean isInstalled = ModuleStatus.isCoreInstalled(activity);
        String ver = ModuleStatus.getCoreVersion(activity);

        LinearLayout heroCard = UiHelper.createCard(activity);
        heroCard.setPadding(UiHelper.dp(activity, 20), UiHelper.dp(activity, 20), UiHelper.dp(activity, 20), UiHelper.dp(activity, 20));

        TextView appTitle = new TextView(activity);
        appTitle.setText("NeOrigin");
        appTitle.setTextSize(22);
        appTitle.setTypeface(null, Typeface.BOLD);
        appTitle.setTextColor(activity.getResources().getColor(R.color.text_primary, null));
        heroCard.addView(appTitle);

        TextView appSub = new TextView(activity);
        appSub.setText("OriginOS 6");
        appSub.setTextSize(13);
        appSub.setTextColor(activity.getResources().getColor(R.color.text_secondary, null));
        appSub.setPadding(0, UiHelper.dp(activity, 2), 0, 0);
        heroCard.addView(appSub);

        container.addView(heroCard);

        UiHelper.addSectionHeader(activity, container, Localization.get("settings_theme_section"));
        LinearLayout themeCard = UiHelper.createCard(activity);
        themeCard.setPadding(UiHelper.dp(activity, 16), UiHelper.dp(activity, 14), UiHelper.dp(activity, 16), UiHelper.dp(activity, 14));

        RadioGroup rgTheme = new RadioGroup(activity);
        rgTheme.setOrientation(RadioGroup.VERTICAL);
        rgTheme.setSaveEnabled(false);

        String currentTheme = prefs.getString(PREF_THEME, "dark");
        RadioButton rbDark = createRadio(activity, Localization.get("theme_dark"), "dark");
        RadioButton rbLight = createRadio(activity, Localization.get("theme_light"), "light");
        RadioButton rbSystem = createRadio(activity, Localization.get("theme_system"), "system");

        rgTheme.addView(rbDark);
        rgTheme.addView(rbLight);
        rgTheme.addView(rbSystem);

        rgTheme.clearCheck();
        if ("light".equals(currentTheme)) {
            rgTheme.check(rbLight.getId());
        } else if ("system".equals(currentTheme)) {
            rgTheme.check(rbSystem.getId());
        } else {
            rgTheme.check(rbDark.getId());
        }

        rgTheme.setOnCheckedChangeListener((group, checkedId) -> {
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child instanceof RadioButton) {
                    ((RadioButton) child).setChecked(child.getId() == checkedId);
                }
            }
            RadioButton checked = group.findViewById(checkedId);
            if (checked != null && checked.getTag() != null) {
                String themeVal = checked.getTag().toString();
                if (!themeVal.equals(prefs.getString(PREF_THEME, "dark"))) {
                    prefs.edit().putString(PREF_THEME, themeVal).apply();
                    prefs.edit().putInt("last_screen", 2).apply();
                    applyTheme(themeVal);
                    activity.recreate();
                }
            }
        });
        themeCard.addView(rgTheme);
        container.addView(themeCard);

        UiHelper.addSectionHeader(activity, container, Localization.get("settings_lang_section"));
        LinearLayout langCard = UiHelper.createCard(activity);
        langCard.setPadding(UiHelper.dp(activity, 16), UiHelper.dp(activity, 14), UiHelper.dp(activity, 16), UiHelper.dp(activity, 14));

        RadioGroup rgLang = new RadioGroup(activity);
        rgLang.setOrientation(RadioGroup.VERTICAL);
        rgLang.setSaveEnabled(false);

        String currentLang = prefs.getString(PREF_LANG, Localization.LANG_RU);
        RadioButton rbRu = createRadio(activity, Localization.get("lang_ru"), Localization.LANG_RU);
        RadioButton rbEn = createRadio(activity, Localization.get("lang_en"), Localization.LANG_EN);
        RadioButton rbVi = createRadio(activity, Localization.get("lang_vi"), Localization.LANG_VI);

        rgLang.addView(rbRu);
        rgLang.addView(rbEn);
        rgLang.addView(rbVi);

        rgLang.clearCheck();
        if (Localization.LANG_EN.equals(currentLang)) {
            rgLang.check(rbEn.getId());
        } else if (Localization.LANG_VI.equals(currentLang)) {
            rgLang.check(rbVi.getId());
        } else {
            rgLang.check(rbRu.getId());
        }

        rgLang.setOnCheckedChangeListener((group, checkedId) -> {
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child instanceof RadioButton) {
                    ((RadioButton) child).setChecked(child.getId() == checkedId);
                }
            }
            RadioButton checked = group.findViewById(checkedId);
            if (checked != null && checked.getTag() != null) {
                String langVal = checked.getTag().toString();
                if (!langVal.equals(prefs.getString(PREF_LANG, Localization.LANG_RU))) {
                    prefs.edit().putString(PREF_LANG, langVal).apply();
                    prefs.edit().putInt("last_screen", 2).apply();
                    Localization.setLanguage(activity, langVal);
                    applyLanguage(langVal);
                    activity.onLanguageChanged();
                }
            }
        });
        langCard.addView(rgLang);
        container.addView(langCard);

        UiHelper.addSectionHeader(activity, container, Localization.get("settings_system_section"));
        LinearLayout sysCard = UiHelper.createCard(activity);

        // Core status row
        LinearLayout rowCore = new LinearLayout(activity);
        rowCore.setOrientation(LinearLayout.HORIZONTAL);
        rowCore.setGravity(Gravity.CENTER_VERTICAL);
        rowCore.setPadding(UiHelper.dp(activity, 16), UiHelper.dp(activity, 14), UiHelper.dp(activity, 16), UiHelper.dp(activity, 14));

        TextView tvCoreTitle = new TextView(activity);
        tvCoreTitle.setText(Localization.get("settings_core_title"));
        tvCoreTitle.setTextColor(activity.getResources().getColor(R.color.text_primary, null));
        tvCoreTitle.setTextSize(14);
        tvCoreTitle.setTypeface(null, Typeface.BOLD);
        rowCore.addView(tvCoreTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvCoreStatus = new TextView(activity);
        if (isActive) {
            tvCoreStatus.setText(Localization.get("core_active", ver));
            tvCoreStatus.setTextColor(activity.getResources().getColor(R.color.accent_mint, null));
        } else if (isInstalled) {
            tvCoreStatus.setText(Localization.get("core_pending") + " (" + ver + ")");
            tvCoreStatus.setTextColor(activity.getResources().getColor(R.color.accent_amber, null));
        } else {
            tvCoreStatus.setText(Localization.get("core_not_installed"));
            tvCoreStatus.setTextColor(activity.getResources().getColor(R.color.accent_red, null));
        }
        tvCoreStatus.setTextSize(13);
        rowCore.addView(tvCoreStatus);

        sysCard.addView(rowCore);
        UiHelper.addDivider(activity, sysCard);

        // About row
        LinearLayout rowAbout = new LinearLayout(activity);
        rowAbout.setOrientation(LinearLayout.HORIZONTAL);
        rowAbout.setGravity(Gravity.CENTER_VERTICAL);
        rowAbout.setPadding(UiHelper.dp(activity, 16), UiHelper.dp(activity, 14), UiHelper.dp(activity, 16), UiHelper.dp(activity, 14));
        rowAbout.setClickable(true);
        rowAbout.setFocusable(true);
        rowAbout.setOnClickListener(v -> {
            if (onAboutClick != null) onAboutClick.run();
        });

        TextView tvAboutTitle = new TextView(activity);
        tvAboutTitle.setText(Localization.get("settings_about_title"));
        tvAboutTitle.setTextColor(activity.getResources().getColor(R.color.text_primary, null));
        tvAboutTitle.setTextSize(14);
        tvAboutTitle.setTypeface(null, Typeface.BOLD);
        rowAbout.addView(tvAboutTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView ivChevron = new ImageView(activity);
        ivChevron.setImageResource(R.drawable.ic_chevron_right);
        rowAbout.addView(ivChevron, new LinearLayout.LayoutParams(UiHelper.dp(activity, 20), UiHelper.dp(activity, 20)));

        sysCard.addView(rowAbout);
        container.addView(sysCard);

        UiHelper.addSectionHeader(activity, container, Localization.get("settings_backup_section"));
        LinearLayout backupCard = UiHelper.createCard(activity);

        LinearLayout rowExport = createActionRow(activity, Localization.get("backup_export_title"),
                Localization.get("backup_export_desc"), v -> activity.exportSettings());
        backupCard.addView(rowExport);
        UiHelper.addDivider(activity, backupCard);

        LinearLayout rowImport = createActionRow(activity, Localization.get("backup_import_title"),
                Localization.get("backup_import_desc"), v -> activity.importSettings());
        backupCard.addView(rowImport);

        container.addView(backupCard);
    }

    private static LinearLayout createActionRow(Context context, String title, String desc, android.view.View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 14), UiHelper.dp(context, 16), UiHelper.dp(context, 14));
        row.setBackgroundResource(R.drawable.bg_drawer_item);
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(onClick);

        LinearLayout textCol = new LinearLayout(context);
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView tvTitle = new TextView(context);
        tvTitle.setText(title);
        tvTitle.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        tvTitle.setTextSize(14);
        tvTitle.setTypeface(null, Typeface.BOLD);
        textCol.addView(tvTitle);

        if (desc != null && !desc.isEmpty()) {
            TextView tvDesc = new TextView(context);
            tvDesc.setText(desc);
            tvDesc.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
            tvDesc.setTextSize(12);
            tvDesc.setPadding(0, UiHelper.dp(context, 2), 0, 0);
            textCol.addView(tvDesc);
        }

        row.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView iv = new ImageView(context);
        iv.setImageResource(R.drawable.ic_chevron_right);
        row.addView(iv, new LinearLayout.LayoutParams(UiHelper.dp(context, 20), UiHelper.dp(context, 20)));

        return row;
    }

    private static RadioButton createRadio(Context context, String label, String tag) {
        RadioButton rb = new RadioButton(context);
        rb.setId(View.generateViewId());
        rb.setSaveEnabled(false);
        rb.setText(label);
        rb.setTag(tag);
        rb.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        rb.setTextSize(14);
        rb.setPadding(UiHelper.dp(context, 8), UiHelper.dp(context, 10), 0, UiHelper.dp(context, 10));
        return rb;
    }

    public static void applyTheme(String theme) {
        if ("light".equals(theme)) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        } else if ("system".equals(theme)) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        }
    }

    public static void applyLanguage(String lang) {
        try {
            LocaleListCompat appLocales = LocaleListCompat.forLanguageTags(lang);
            AppCompatDelegate.setApplicationLocales(appLocales);
        } catch (Throwable ignored) {}
    }
}
