package com.nefanizzz.neorigin.ui.screens;

import android.app.Dialog;
import android.app.ProgressDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.nefanizzz.neorigin.MainActivity;
import com.nefanizzz.neorigin.R;
import com.nefanizzz.neorigin.SoftRebootExecutor;
import com.nefanizzz.neorigin.theme.AppBackgroundInstaller;
import com.nefanizzz.neorigin.theme.ThemeHistoryManager;
import com.nefanizzz.neorigin.theme.ThemeInstaller;
import com.nefanizzz.neorigin.ui.Localization;
import com.nefanizzz.neorigin.ui.UiHelper;

import java.io.File;
import java.io.InputStream;
import java.util.List;

/** Customization screen: NeThemes (.itz/.zip installer) and custom app backgrounds. */
public class NeCustomizationScreen {

    private static final int BG_TARGET_W = 1080;
    private static final int BG_TARGET_H = 2400;

    private static int sSelectedTab = 0; // 0 = Themes, 1 = App Background

    // App Background state
    private static Bitmap sBgSrcBitmap = null;
    private static ImageView sBgPreview = null;
    private static SeekBar sBgSbZoom = null;
    private static SeekBar sBgSbX = null;
    private static SeekBar sBgSbY = null;

    private static boolean sTargetSettings = true;
    private static boolean sTargetContacts = true;
    private static boolean sTargetMms = true;
    private static boolean sTargetSystem = true;

    public static void build(MainActivity activity, LinearLayout container, SharedPreferences prefs, Runnable onSettingsChanged) {
        container.removeAllViews();
        Handler mainHandler = new Handler(Looper.getMainLooper());

        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, UiHelper.dp(activity, 16));

        ImageView icon = new ImageView(activity);
        icon.setImageResource(R.drawable.ic_theme);
        icon.setBackgroundResource(R.drawable.bg_circle_badge);
        icon.setPadding(UiHelper.dp(activity, 10), UiHelper.dp(activity, 10), UiHelper.dp(activity, 10), UiHelper.dp(activity, 10));
        header.addView(icon, new LinearLayout.LayoutParams(UiHelper.dp(activity, 48), UiHelper.dp(activity, 48)));

        LinearLayout headerText = new LinearLayout(activity);
        headerText.setOrientation(LinearLayout.VERTICAL);
        headerText.setPadding(UiHelper.dp(activity, 14), 0, 0, 0);

        TextView title = new TextView(activity);
        title.setText(Localization.get("customization_title"));
        title.setTextSize(20);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(activity.getResources().getColor(R.color.text_primary, null));
        headerText.addView(title);

        TextView subTitle = new TextView(activity);
        subTitle.setText(Localization.get("customization_subtitle"));
        subTitle.setTextSize(12);
        subTitle.setTextColor(activity.getResources().getColor(R.color.text_secondary, null));
        headerText.addView(subTitle);

        header.addView(headerText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        container.addView(header);

        LinearLayout tabRow = new LinearLayout(activity);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        tabRow.setPadding(0, 0, 0, UiHelper.dp(activity, 14));

        Button btnTabThemes = createTabButton(activity, Localization.get("customization_tab_themes"), sSelectedTab == 0);
        Button btnTabBg = createTabButton(activity, Localization.get("customization_tab_app_bg"), sSelectedTab == 1);

        LinearLayout.LayoutParams tlp1 = new LinearLayout.LayoutParams(0, UiHelper.dp(activity, 42), 1f);
        tlp1.rightMargin = UiHelper.dp(activity, 6);
        tabRow.addView(btnTabThemes, tlp1);

        LinearLayout.LayoutParams tlp2 = new LinearLayout.LayoutParams(0, UiHelper.dp(activity, 42), 1f);
        tlp2.leftMargin = UiHelper.dp(activity, 6);
        tabRow.addView(btnTabBg, tlp2);

        container.addView(tabRow);

        LinearLayout warnCard = UiHelper.createCard(activity);
        warnCard.setPadding(UiHelper.dp(activity, 16), UiHelper.dp(activity, 14), UiHelper.dp(activity, 16), UiHelper.dp(activity, 14));

        TextView warnTitle = new TextView(activity);
        warnTitle.setText(Localization.get("customization_unstable_title"));
        warnTitle.setTextSize(14);
        warnTitle.setTypeface(null, Typeface.BOLD);
        warnTitle.setTextColor(0xFFF59E0B);
        warnCard.addView(warnTitle);

        TextView warnDesc = new TextView(activity);
        warnDesc.setText(Localization.get("customization_unstable_desc"));
        warnDesc.setTextSize(12);
        warnDesc.setTextColor(activity.getResources().getColor(R.color.text_secondary, null));
        warnDesc.setPadding(0, UiHelper.dp(activity, 4), 0, 0);
        warnCard.addView(warnDesc);

        LinearLayout.LayoutParams warnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        warnLp.bottomMargin = UiHelper.dp(activity, 14);
        container.addView(warnCard, warnLp);

        LinearLayout contentThemes = new LinearLayout(activity);
        contentThemes.setOrientation(LinearLayout.VERTICAL);
        contentThemes.setVisibility(sSelectedTab == 0 ? View.VISIBLE : View.GONE);

        LinearLayout contentBg = new LinearLayout(activity);
        contentBg.setOrientation(LinearLayout.VERTICAL);
        contentBg.setVisibility(sSelectedTab == 1 ? View.VISIBLE : View.GONE);

        btnTabThemes.setOnClickListener(v -> {
            sSelectedTab = 0;
            updateTabButtons(activity, btnTabThemes, btnTabBg, 0);
            contentThemes.setVisibility(View.VISIBLE);
            contentBg.setVisibility(View.GONE);
        });

        btnTabBg.setOnClickListener(v -> {
            sSelectedTab = 1;
            updateTabButtons(activity, btnTabThemes, btnTabBg, 1);
            contentThemes.setVisibility(View.GONE);
            contentBg.setVisibility(View.VISIBLE);
        });

        // Build both sections
        buildThemesSection(activity, contentThemes, mainHandler);
        buildAppBgSection(activity, contentBg, mainHandler);

        container.addView(contentThemes);
        container.addView(contentBg);
    }

    // SECTION 1: THEMES (NeThemes)
    private static void buildThemesSection(MainActivity activity, LinearLayout parent, Handler mainHandler) {
        parent.removeAllViews();

        // 1. Pick Theme Card
        UiHelper.addSectionHeader(activity, parent, Localization.get("themes_sec_import"));
        LinearLayout cardPick = UiHelper.createCard(activity);
        cardPick.setPadding(UiHelper.dp(activity, 16), UiHelper.dp(activity, 16), UiHelper.dp(activity, 16), UiHelper.dp(activity, 16));

        TextView btnPick = createActionButton(activity, Localization.get("themes_btn_pick"), true, () -> {
            activity.pickThemeFile(uri -> onThemePicked(activity, uri, () -> buildThemesSection(activity, parent, mainHandler)));
        });
        cardPick.addView(btnPick);
        parent.addView(cardPick);

        // 2. Theme History Card
        UiHelper.addSectionHeader(activity, parent, Localization.get("themes_history_title"));
        LinearLayout cardHistory = UiHelper.createCard(activity);
        cardHistory.setPadding(UiHelper.dp(activity, 16), UiHelper.dp(activity, 14), UiHelper.dp(activity, 16), UiHelper.dp(activity, 14));

        List<ThemeHistoryManager.HistoryItem> history = ThemeHistoryManager.getHistory(activity);
        if (history.isEmpty()) {
            TextView tvEmpty = new TextView(activity);
            tvEmpty.setText(Localization.get("themes_history_empty"));
            tvEmpty.setTextSize(13);
            tvEmpty.setTextColor(activity.getResources().getColor(R.color.text_secondary, null));
            tvEmpty.setPadding(0, UiHelper.dp(activity, 8), 0, UiHelper.dp(activity, 8));
            cardHistory.addView(tvEmpty);
        } else {
            for (int i = 0; i < history.size(); i++) {
                final ThemeHistoryManager.HistoryItem item = history.get(i);
                View row = createHistoryItemRow(activity, item, () -> {
                    // Re-apply tapped
                    onHistoryItemClicked(activity, item, () -> buildThemesSection(activity, parent, mainHandler));
                }, () -> {
                    // Delete tapped
                    new android.app.AlertDialog.Builder(activity)
                            .setTitle(Localization.get("themes_history_delete_btn"))
                            .setMessage(String.format(Localization.get("themes_history_delete_confirm"), item.title))
                            .setPositiveButton(Localization.get("btn_apply"), (dialog, which) -> {
                                ThemeHistoryManager.removeThemeFromHistory(activity, item.id);
                                buildThemesSection(activity, parent, mainHandler);
                            })
                            .setNegativeButton(Localization.get("btn_cancel"), null)
                            .show();
                });
                cardHistory.addView(row);
                if (i < history.size() - 1) {
                    UiHelper.addDivider(activity, cardHistory);
                }
            }
        }
        parent.addView(cardHistory);

        // 3. Actions Card
        UiHelper.addSectionHeader(activity, parent, Localization.get("themes_sec_actions"));
        LinearLayout cardActions = UiHelper.createCard(activity);
        cardActions.setPadding(UiHelper.dp(activity, 16), UiHelper.dp(activity, 14), UiHelper.dp(activity, 16), UiHelper.dp(activity, 14));

        TextView tvNote = new TextView(activity);
        tvNote.setText(Localization.get("themes_note"));
        tvNote.setTextSize(12);
        tvNote.setTextColor(activity.getResources().getColor(R.color.text_secondary, null));
        tvNote.setPadding(0, 0, 0, UiHelper.dp(activity, 12));
        cardActions.addView(tvNote);

        TextView btnRestartLauncher = createActionButton(activity, Localization.get("themes_restart_launcher"), false, () -> {
            new Thread(() -> {
                SoftRebootExecutor.runAsRoot("pkill -9 -f com.bbk.launcher2 || killall -9 com.bbk.launcher2 || true");
                mainHandler.post(() -> Toast.makeText(activity, Localization.get("themes_restart_launcher"), Toast.LENGTH_SHORT).show());
            }).start();
        });
        cardActions.addView(btnRestartLauncher);

        View spacer = new View(activity);
        cardActions.addView(spacer, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(activity, 10)));

        TextView btnResetTheme = createActionButton(activity, Localization.get("themes_btn_reset_all"), false, () -> {
            new android.app.AlertDialog.Builder(activity)
                    .setTitle(Localization.get("themes_btn_reset_all"))
                    .setMessage(Localization.get("themes_reset_confirm"))
                    .setPositiveButton(Localization.get("btn_apply"), (dialog, which) -> {
                        ProgressDialog pd = new ProgressDialog(activity);
                        pd.setMessage(Localization.get("themes_applying"));
                        pd.setCancelable(false);
                        pd.show();
                        new Thread(() -> {
                            boolean ok = ThemeInstaller.resetToDefault(activity, true, true);
                            mainHandler.post(() -> {
                                pd.dismiss();
                                Toast.makeText(activity, ok ? Localization.get("themes_reset_success") : Localization.get("themes_reset_fail"), Toast.LENGTH_LONG).show();
                            });
                        }).start();
                    })
                    .setNegativeButton(Localization.get("btn_cancel"), null)
                    .show();
        });
        cardActions.addView(btnResetTheme);
        parent.addView(cardActions);
    }

    private static void onThemePicked(MainActivity activity, Uri uri, Runnable onRefresh) {
        if (uri == null) return;
        ProgressDialog pd = new ProgressDialog(activity);
        pd.setMessage("Чтение файла темы...");
        pd.setCancelable(false);
        pd.show();

        new Thread(() -> {
            try {
                ThemeInstaller.ThemeInfo info = ThemeInstaller.parseTheme(activity, uri);
                activity.runOnUiThread(() -> {
                    pd.dismiss();
                    if (info != null) {
                        showThemeDialog(activity, info, onRefresh);
                    }
                });
            } catch (Throwable t) {
                activity.runOnUiThread(() -> {
                    pd.dismiss();
                    Toast.makeText(activity, "Ошибка открытия темы: " + t.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private static void onHistoryItemClicked(MainActivity activity, ThemeHistoryManager.HistoryItem item, Runnable onRefresh) {
        File f = item.getThemeFile(activity);
        if (!f.exists()) {
            Toast.makeText(activity, "Файл темы не найден", Toast.LENGTH_SHORT).show();
            return;
        }
        ProgressDialog pd = new ProgressDialog(activity);
        pd.setMessage("Загрузка темы...");
        pd.setCancelable(false);
        pd.show();

        new Thread(() -> {
            try {
                ThemeInstaller.ThemeInfo info = ThemeInstaller.parseTheme(activity, Uri.fromFile(f));
                activity.runOnUiThread(() -> {
                    pd.dismiss();
                    if (info != null) {
                        showThemeDialog(activity, info, onRefresh);
                    }
                });
            } catch (Throwable t) {
                activity.runOnUiThread(() -> {
                    pd.dismiss();
                    Toast.makeText(activity, "Ошибка: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        }).start();
    }

    /**
     * Small modal dialog with preview image and toggle switches for components.
     */
    private static void showThemeDialog(MainActivity activity, ThemeInstaller.ThemeInfo info, Runnable onRefresh) {
        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        ScrollView sv = new ScrollView(activity);
        sv.setBackgroundResource(R.drawable.bg_card);

        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(UiHelper.dp(activity, 20), UiHelper.dp(activity, 18), UiHelper.dp(activity, 20), UiHelper.dp(activity, 20));

        // Header Title
        TextView tvTitle = new TextView(activity);
        tvTitle.setText(info.title != null ? info.title : "Тема");
        tvTitle.setTextSize(18);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextColor(activity.getResources().getColor(R.color.text_primary, null));
        content.addView(tvTitle);

        TextView tvMeta = new TextView(activity);
        tvMeta.setText("Автор: " + (info.author != null ? info.author : "—") + " · Версия: " + (info.version != null ? info.version : "1.0"));
        tvMeta.setTextSize(12);
        tvMeta.setTextColor(activity.getResources().getColor(R.color.text_secondary, null));
        tvMeta.setPadding(0, UiHelper.dp(activity, 2), 0, UiHelper.dp(activity, 12));
        content.addView(tvMeta);

        // Theme Preview
        if (info.previewBitmap != null) {
            ImageView ivPreview = new ImageView(activity);
            ivPreview.setAdjustViewBounds(true);
            ivPreview.setScaleType(ImageView.ScaleType.FIT_CENTER);
            ivPreview.setImageBitmap(info.previewBitmap);
            ivPreview.setBackgroundColor(0xFF1E232B);
            LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(activity, 180));
            ivLp.bottomMargin = UiHelper.dp(activity, 14);
            content.addView(ivPreview, ivLp);
        }

        // Component Selection State
        ThemeInstaller.ComponentSelection sel = new ThemeInstaller.ComponentSelection();
        sel.applyIcons = info.hasIcons;
        sel.applyWallpaper = info.hasWallpaper;
        sel.applyLockscreen = info.hasLockscreen;
        sel.applySystemUi = info.hasSystemUi;
        sel.applyFont = info.hasFont;

        UiHelper.addSectionHeader(activity, content, Localization.get("themes_sec_components"));

        addDialogSwitchRow(activity, content, Localization.get("themes_comp_icons"), info.hasIcons, sel.applyIcons, isChecked -> sel.applyIcons = isChecked);
        addDialogSwitchRow(activity, content, Localization.get("themes_comp_wallpaper"), info.hasWallpaper, sel.applyWallpaper, isChecked -> sel.applyWallpaper = isChecked);
        addDialogSwitchRow(activity, content, Localization.get("themes_comp_lockscreen"), info.hasLockscreen, sel.applyLockscreen, isChecked -> sel.applyLockscreen = isChecked);
        addDialogSwitchRow(activity, content, Localization.get("themes_comp_system_ui"), info.hasSystemUi, sel.applySystemUi, isChecked -> sel.applySystemUi = isChecked);
        addDialogSwitchRow(activity, content, Localization.get("themes_comp_font"), info.hasFont, sel.applyFont, isChecked -> sel.applyFont = isChecked);

        // Buttons row
        LinearLayout btnRow = new LinearLayout(activity);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setPadding(0, UiHelper.dp(activity, 18), 0, 0);

        Button btnCancel = new Button(activity);
        btnCancel.setText(Localization.get("themes_dialog_btn_cancel"));
        btnCancel.setTextSize(14);
        btnCancel.setTextColor(activity.getResources().getColor(R.color.text_primary, null));
        btnCancel.setBackgroundResource(R.drawable.bg_btn_secondary);
        btnCancel.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, UiHelper.dp(activity, 46), 1f);
        clp.rightMargin = UiHelper.dp(activity, 8);
        btnRow.addView(btnCancel, clp);

        Button btnApply = new Button(activity);
        btnApply.setText(Localization.get("themes_dialog_btn_apply"));
        btnApply.setTextSize(14);
        btnApply.setTypeface(null, Typeface.BOLD);
        btnApply.setTextColor(0xFF000000);
        btnApply.setBackgroundResource(R.drawable.bg_btn_primary);
        btnApply.setOnClickListener(v -> {
            if (!sel.applyIcons && !sel.applyWallpaper && !sel.applyLockscreen && !sel.applySystemUi && !sel.applyFont) {
                Toast.makeText(activity, Localization.get("themes_no_components_selected"), Toast.LENGTH_SHORT).show();
                return;
            }
            if (!SoftRebootExecutor.hasRoot()) {
                Toast.makeText(activity, Localization.get("themes_root_required"), Toast.LENGTH_LONG).show();
                return;
            }

            dialog.dismiss();
            ProgressDialog pd = new ProgressDialog(activity);
            pd.setMessage(Localization.get("themes_applying"));
            pd.setCancelable(false);
            pd.show();

            new Thread(() -> {
                boolean ok = ThemeInstaller.applyTheme(activity, info, sel);
                if (ok && info.localZipFile != null) {
                    ThemeHistoryManager.saveThemeToHistory(activity, info, info.localZipFile);
                }
                activity.runOnUiThread(() -> {
                    pd.dismiss();
                    if (ok) {
                        Toast.makeText(activity, Localization.get("themes_apply_success"), Toast.LENGTH_LONG).show();
                        if (onRefresh != null) onRefresh.run();
                    } else {
                        Toast.makeText(activity, Localization.get("themes_apply_fail"), Toast.LENGTH_LONG).show();
                    }
                });
            }).start();
        });
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(0, UiHelper.dp(activity, 46), 1.2f);
        btnRow.addView(btnApply, alp);

        content.addView(btnRow);
        sv.addView(content);

        dialog.setContentView(sv);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout(UiHelper.dp(activity, 340), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    private interface BoolConsumer {
        void accept(boolean isChecked);
    }

    private static void addDialogSwitchRow(Context context, LinearLayout parent, String title, boolean enabled, boolean checked,
                                           BoolConsumer listener) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, UiHelper.dp(context, 8), 0, UiHelper.dp(context, 8));

        TextView tv = new TextView(context);
        tv.setText(title);
        tv.setTextSize(14);
        tv.setTextColor(enabled ? context.getResources().getColor(R.color.text_primary, null) : context.getResources().getColor(R.color.text_secondary, null));
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        com.google.android.material.materialswitch.MaterialSwitch sw = new com.google.android.material.materialswitch.MaterialSwitch(context);
        sw.setChecked(enabled && checked);
        sw.setEnabled(enabled);
        if (listener != null) {
            sw.setOnCheckedChangeListener((buttonView, isChecked) -> listener.accept(isChecked));
        }
        row.addView(sw);

        parent.addView(row);
    }

    private static View createHistoryItemRow(Context context, ThemeHistoryManager.HistoryItem item, Runnable onClick, Runnable onDelete) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, UiHelper.dp(context, 10), 0, UiHelper.dp(context, 10));

        // Thumbnail
        ImageView ivThumb = new ImageView(context);
        ivThumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        ivThumb.setBackgroundColor(0xFF1E232B);
        if (item.cachedPreview != null) {
            ivThumb.setImageBitmap(item.cachedPreview);
        } else {
            ivThumb.setImageResource(R.drawable.ic_theme);
        }
        row.addView(ivThumb, new LinearLayout.LayoutParams(UiHelper.dp(context, 48), UiHelper.dp(context, 64)));

        // Title & metadata layout
        LinearLayout textLayout = new LinearLayout(context);
        textLayout.setOrientation(LinearLayout.VERTICAL);
        textLayout.setPadding(UiHelper.dp(context, 12), 0, UiHelper.dp(context, 8), 0);

        TextView tvTitle = new TextView(context);
        tvTitle.setText(item.title);
        tvTitle.setTextSize(15);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        textLayout.addView(tvTitle);

        TextView tvSub = new TextView(context);
        tvSub.setText("Автор: " + item.author + " · v" + item.version);
        tvSub.setTextSize(12);
        tvSub.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        textLayout.addView(tvSub);

        row.addView(textLayout, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        textLayout.setOnClickListener(v -> onClick.run());
        ivThumb.setOnClickListener(v -> onClick.run());

        // Delete button
        Button btnDelete = new Button(context);
        btnDelete.setText("✕");
        btnDelete.setTextSize(14);
        btnDelete.setTextColor(0xFFE57373);
        btnDelete.setBackgroundResource(R.drawable.bg_btn_secondary);
        btnDelete.setOnClickListener(v -> onDelete.run());
        row.addView(btnDelete, new LinearLayout.LayoutParams(UiHelper.dp(context, 40), UiHelper.dp(context, 40)));

        return row;
    }

    // SECTION 2: CUSTOM APP BACKGROUND (Фон приложений)
    private static void buildAppBgSection(MainActivity activity, LinearLayout parent, Handler mainHandler) {
        parent.removeAllViews();

        if (sBgSrcBitmap == null) {
            File bgFile = new File(activity.getFilesDir(), com.nefanizzz.neorigin.ConfigConstants.FILE_APP_BG);
            if (bgFile.exists()) {
                try {
                    sBgSrcBitmap = BitmapFactory.decodeFile(bgFile.getAbsolutePath());
                } catch (Throwable ignored) {}
            }
        }

        UiHelper.addSectionHeader(activity, parent, Localization.get("app_bg_sec_preview"));
        LinearLayout cardCrop = UiHelper.createCard(activity);
        cardCrop.setPadding(UiHelper.dp(activity, 16), UiHelper.dp(activity, 16), UiHelper.dp(activity, 16), UiHelper.dp(activity, 16));

        // Pick photo & Rotate buttons row
        LinearLayout btnRow = new LinearLayout(activity);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        Button btnPick = new Button(activity);
        btnPick.setText(Localization.get("app_bg_btn_pick"));
        btnPick.setTextSize(14);
        btnPick.setTextColor(0xFF000000);
        btnPick.setBackgroundResource(R.drawable.bg_btn_primary);
        btnPick.setOnClickListener(v -> activity.pickImage(uri -> onBgImageSelected(activity, uri)));
        LinearLayout.LayoutParams lpPick = new LinearLayout.LayoutParams(0, UiHelper.dp(activity, 46), 1.4f);
        lpPick.rightMargin = UiHelper.dp(activity, 8);
        btnRow.addView(btnPick, lpPick);

        Button btnRotate = new Button(activity);
        btnRotate.setText(Localization.get("app_bg_btn_rotate"));
        btnRotate.setTextSize(14);
        btnRotate.setTextColor(activity.getResources().getColor(R.color.text_primary, null));
        btnRotate.setBackgroundResource(R.drawable.bg_btn_secondary);
        btnRotate.setOnClickListener(v -> rotateBgImage(activity));
        LinearLayout.LayoutParams lpRotate = new LinearLayout.LayoutParams(0, UiHelper.dp(activity, 46), 1.0f);
        btnRow.addView(btnRotate, lpRotate);

        cardCrop.addView(btnRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Centered portrait preview container
        LinearLayout previewCenter = new LinearLayout(activity);
        previewCenter.setGravity(Gravity.CENTER);
        previewCenter.setPadding(0, UiHelper.dp(activity, 14), 0, UiHelper.dp(activity, 14));

        sBgPreview = new ImageView(activity);
        sBgPreview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        sBgPreview.setBackgroundColor(0xFF1E232B);
        LinearLayout.LayoutParams previewLp = new LinearLayout.LayoutParams(UiHelper.dp(activity, 135), UiHelper.dp(activity, 280));
        previewCenter.addView(sBgPreview, previewLp);
        cardCrop.addView(previewCenter);

        // Sliders
        cardCrop.addView(createLabel(activity, Localization.get("app_bg_label_zoom")));
        sBgSbZoom = createSeek(activity, 300, 0, () -> updateBgPreview());
        cardCrop.addView(sBgSbZoom);

        cardCrop.addView(createLabel(activity, Localization.get("app_bg_label_x")));
        sBgSbX = createSeek(activity, 1000, 500, () -> updateBgPreview());
        cardCrop.addView(sBgSbX);

        cardCrop.addView(createLabel(activity, Localization.get("app_bg_label_y")));
        sBgSbY = createSeek(activity, 1000, 500, () -> updateBgPreview());
        cardCrop.addView(sBgSbY);

        updateBgPreview();

        parent.addView(cardCrop);

        // Target Apps Card
        UiHelper.addSectionHeader(activity, parent, Localization.get("app_bg_sec_targets"));
        LinearLayout cardTargets = UiHelper.createCard(activity);
        cardTargets.setPadding(UiHelper.dp(activity, 16), UiHelper.dp(activity, 12), UiHelper.dp(activity, 16), UiHelper.dp(activity, 12));

        CheckBox cbSettings = createCheckBox(activity, Localization.get("app_bg_target_settings"), sTargetSettings, isChecked -> sTargetSettings = isChecked);
        cardTargets.addView(cbSettings);

        CheckBox cbContacts = createCheckBox(activity, Localization.get("app_bg_target_contacts"), sTargetContacts, isChecked -> sTargetContacts = isChecked);
        cardTargets.addView(cbContacts);

        CheckBox cbMms = createCheckBox(activity, Localization.get("app_bg_target_mms"), sTargetMms, isChecked -> sTargetMms = isChecked);
        cardTargets.addView(cbMms);

        CheckBox cbSystem = createCheckBox(activity, Localization.get("app_bg_target_system"), sTargetSystem, isChecked -> sTargetSystem = isChecked);
        cardTargets.addView(cbSystem);

        parent.addView(cardTargets);

        // Apply / Reset Card
        LinearLayout cardApply = UiHelper.createCard(activity);
        cardApply.setPadding(UiHelper.dp(activity, 16), UiHelper.dp(activity, 14), UiHelper.dp(activity, 16), UiHelper.dp(activity, 14));

        TextView btnApply = createActionButton(activity, Localization.get("app_bg_btn_apply"), true, () -> {
            if (sBgSrcBitmap == null) {
                Toast.makeText(activity, Localization.get("app_bg_no_image"), Toast.LENGTH_SHORT).show();
                return;
            }
            if (!SoftRebootExecutor.hasRoot()) {
                Toast.makeText(activity, Localization.get("themes_root_required"), Toast.LENGTH_LONG).show();
                return;
            }

            ProgressDialog pd = new ProgressDialog(activity);
            pd.setMessage(Localization.get("app_bg_applying"));
            pd.setCancelable(false);
            pd.show();

            new Thread(() -> {
                Bitmap rendered = renderPortraitBitmap(BG_TARGET_W, BG_TARGET_H);
                boolean ok = AppBackgroundInstaller.applyCustomBackground(activity, rendered, sTargetSettings, sTargetContacts, sTargetMms, sTargetSystem);
                mainHandler.post(() -> {
                    pd.dismiss();
                    Toast.makeText(activity, ok ? Localization.get("app_bg_toast_applied") : Localization.get("themes_apply_fail"), Toast.LENGTH_LONG).show();
                });
            }).start();
        });
        cardApply.addView(btnApply);

        View spacer = new View(activity);
        cardApply.addView(spacer, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(activity, 10)));

        TextView btnReset = createActionButton(activity, Localization.get("app_bg_btn_reset"), false, () -> {
            ProgressDialog pd = new ProgressDialog(activity);
            pd.setMessage(Localization.get("themes_applying"));
            pd.setCancelable(false);
            pd.show();

            new Thread(() -> {
                boolean ok = AppBackgroundInstaller.resetCustomBackground(activity);
                mainHandler.post(() -> {
                    pd.dismiss();
                    if (ok) {
                        sBgSrcBitmap = null;
                        if (sBgPreview != null) {
                            sBgPreview.setImageDrawable(null);
                        }
                    }
                    Toast.makeText(activity, ok ? Localization.get("app_bg_toast_reset") : Localization.get("themes_reset_fail"), Toast.LENGTH_LONG).show();
                });
            }).start();
        });
        cardApply.addView(btnReset);

        parent.addView(cardApply);
    }

    private static void onBgImageSelected(MainActivity activity, Uri uri) {
        if (uri == null) return;
        new Thread(() -> {
            try (InputStream in = activity.getContentResolver().openInputStream(uri)) {
                Bitmap bmp = BitmapFactory.decodeStream(in);
                activity.runOnUiThread(() -> {
                    sBgSrcBitmap = bmp;
                    if (sBgSbZoom != null) sBgSbZoom.setProgress(0);
                    if (sBgSbX != null) sBgSbX.setProgress(500);
                    if (sBgSbY != null) sBgSbY.setProgress(500);
                    updateBgPreview();
                });
            } catch (Throwable t) {
                activity.runOnUiThread(() -> Toast.makeText(activity, "Ошибка: " + t.getMessage(), Toast.LENGTH_SHORT).show());
            }
        }).start();
    }

    private static void rotateBgImage(MainActivity activity) {
        if (sBgSrcBitmap == null) {
            Toast.makeText(activity, Localization.get("app_bg_no_image"), Toast.LENGTH_SHORT).show();
            return;
        }
        new Thread(() -> {
            try {
                Matrix matrix = new Matrix();
                matrix.postRotate(90);
                Bitmap rotated = Bitmap.createBitmap(
                        sBgSrcBitmap, 0, 0, sBgSrcBitmap.getWidth(), sBgSrcBitmap.getHeight(), matrix, true
                );
                activity.runOnUiThread(() -> {
                    sBgSrcBitmap = rotated;
                    updateBgPreview();
                });
            } catch (Throwable t) {
                activity.runOnUiThread(() -> Toast.makeText(activity, "Ошибка: " + t.getMessage(), Toast.LENGTH_SHORT).show());
            }
        }).start();
    }

    private static void updateBgPreview() {
        if (sBgSrcBitmap == null || sBgPreview == null) return;
        Bitmap preview = renderPortraitBitmap(UiHelper.dp(sBgPreview.getContext(), 135), UiHelper.dp(sBgPreview.getContext(), 280));
        sBgPreview.setImageBitmap(preview);
    }

    private static Bitmap renderPortraitBitmap(int targetW, int targetH) {
        if (sBgSrcBitmap == null) return null;
        Bitmap out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);

        float baseScale = Math.max((float) targetW / sBgSrcBitmap.getWidth(), (float) targetH / sBgSrcBitmap.getHeight());
        float zoom = 1.0f + (sBgSbZoom != null ? sBgSbZoom.getProgress() : 0) / 100.0f;
        float scale = baseScale * zoom;

        float scaledW = sBgSrcBitmap.getWidth() * scale;
        float scaledH = sBgSrcBitmap.getHeight() * scale;

        float xOffsetRatio = (sBgSbX != null ? sBgSbX.getProgress() : 500) / 1000.0f;
        float yOffsetRatio = (sBgSbY != null ? sBgSbY.getProgress() : 500) / 1000.0f;

        float left = (targetW - scaledW) * xOffsetRatio;
        float top = (targetH - scaledH) * yOffsetRatio;

        Matrix m = new Matrix();
        m.postScale(scale, scale);
        m.postTranslate(left, top);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        c.drawBitmap(sBgSrcBitmap, m, p);
        return out;
    }

    // UI HELPERS
    private static Button createTabButton(Context context, String text, boolean selected) {
        Button btn = new Button(context);
        btn.setText(text);
        btn.setTextSize(13);
        btn.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        btn.setTextColor(selected ? 0xFF000000 : context.getResources().getColor(R.color.text_secondary, null));
        btn.setBackgroundResource(selected ? R.drawable.bg_btn_primary : R.drawable.bg_btn_secondary);
        return btn;
    }

    private static void updateTabButtons(Context context, Button b1, Button b2, int activeIndex) {
        b1.setTypeface(null, activeIndex == 0 ? Typeface.BOLD : Typeface.NORMAL);
        b1.setTextColor(activeIndex == 0 ? 0xFF000000 : context.getResources().getColor(R.color.text_secondary, null));
        b1.setBackgroundResource(activeIndex == 0 ? R.drawable.bg_btn_primary : R.drawable.bg_btn_secondary);

        b2.setTypeface(null, activeIndex == 1 ? Typeface.BOLD : Typeface.NORMAL);
        b2.setTextColor(activeIndex == 1 ? 0xFF000000 : context.getResources().getColor(R.color.text_secondary, null));
        b2.setBackgroundResource(activeIndex == 1 ? R.drawable.bg_btn_primary : R.drawable.bg_btn_secondary);
    }

    private static TextView createActionButton(Context context, String text, boolean isPrimary, Runnable onClick) {
        TextView btn = new TextView(context);
        btn.setText(text);
        btn.setTextSize(14);
        btn.setGravity(Gravity.CENTER);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 12), UiHelper.dp(context, 16), UiHelper.dp(context, 12));

        if (isPrimary) {
            btn.setTextColor(0xFF000000);
            btn.setBackgroundResource(R.drawable.bg_btn_primary);
        } else {
            btn.setTextColor(context.getResources().getColor(R.color.text_primary, null));
            btn.setBackgroundResource(R.drawable.bg_btn_secondary);
        }

        btn.setOnClickListener(v -> onClick.run());
        return btn;
    }

    private static TextView createLabel(Context context, String text) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextSize(13);
        tv.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        tv.setPadding(0, UiHelper.dp(context, 10), 0, UiHelper.dp(context, 4));
        return tv;
    }

    private static SeekBar createSeek(Context context, int max, int progress, Runnable onChange) {
        SeekBar sb = new SeekBar(context);
        sb.setMax(max);
        sb.setProgress(progress);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && onChange != null) onChange.run();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        return sb;
    }

    private static CheckBox createCheckBox(Context context, String text, boolean initial, BoolConsumer listener) {
        CheckBox cb = new CheckBox(context);
        cb.setText(text);
        cb.setTextSize(14);
        cb.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        cb.setChecked(initial);
        if (listener != null) {
            cb.setOnCheckedChangeListener((buttonView, isChecked) -> listener.accept(isChecked));
        }
        cb.setPadding(UiHelper.dp(context, 8), UiHelper.dp(context, 8), 0, UiHelper.dp(context, 8));
        return cb;
    }
}
