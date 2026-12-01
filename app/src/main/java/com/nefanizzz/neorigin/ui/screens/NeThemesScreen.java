package com.nefanizzz.neorigin.ui.screens;

import android.app.ProgressDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.nefanizzz.neorigin.MainActivity;
import com.nefanizzz.neorigin.R;
import com.nefanizzz.neorigin.SoftRebootExecutor;
import com.nefanizzz.neorigin.theme.ThemeInstaller;
import com.nefanizzz.neorigin.ui.Localization;
import com.nefanizzz.neorigin.ui.UiHelper;

/** Theme installer screen for .itz/.zip packages with component toggles. */
public class NeThemesScreen {

    private static ThemeInstaller.ThemeInfo sCurrentThemeInfo = null;
    private static final ThemeInstaller.ComponentSelection sSelection = new ThemeInstaller.ComponentSelection();

    public static void build(MainActivity activity, LinearLayout container, SharedPreferences prefs, Runnable onSettingsChanged) {
        container.removeAllViews();
        Context context = activity;
        Handler mainHandler = new Handler(Looper.getMainLooper());

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, UiHelper.dp(context, 18));

        ImageView icon = new ImageView(context);
        icon.setImageResource(R.drawable.ic_theme);
        icon.setBackgroundResource(R.drawable.bg_circle_badge);
        icon.setPadding(UiHelper.dp(context, 10), UiHelper.dp(context, 10), UiHelper.dp(context, 10), UiHelper.dp(context, 10));
        header.addView(icon, new LinearLayout.LayoutParams(UiHelper.dp(context, 48), UiHelper.dp(context, 48)));

        LinearLayout headerText = new LinearLayout(context);
        headerText.setOrientation(LinearLayout.VERTICAL);
        headerText.setPadding(UiHelper.dp(context, 14), 0, 0, 0);

        TextView title = new TextView(context);
        title.setText(Localization.get("themes_title"));
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        headerText.addView(title);

        TextView subtitle = new TextView(context);
        subtitle.setText(Localization.get("themes_subtitle"));
        subtitle.setTextSize(13);
        subtitle.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        subtitle.setPadding(0, UiHelper.dp(context, 2), 0, 0);
        headerText.addView(subtitle);

        header.addView(headerText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        container.addView(header);

        UiHelper.addSectionHeader(context, container, Localization.get("themes_sec_import"));
        LinearLayout cardImport = UiHelper.createCard(context);

        LinearLayout rowPick = new LinearLayout(context);
        rowPick.setOrientation(LinearLayout.VERTICAL);
        rowPick.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 14), UiHelper.dp(context, 16), UiHelper.dp(context, 14));

        TextView tvFileLabel = new TextView(context);
        tvFileLabel.setText(Localization.get("themes_selected_file"));
        tvFileLabel.setTextSize(11);
        tvFileLabel.setTypeface(Typeface.DEFAULT_BOLD);
        tvFileLabel.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        rowPick.addView(tvFileLabel);

        TextView tvThemeTitle = new TextView(context);
        tvThemeTitle.setText(sCurrentThemeInfo != null ? sCurrentThemeInfo.title : Localization.get("themes_none_selected"));
        tvThemeTitle.setTextSize(16);
        tvThemeTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvThemeTitle.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        tvThemeTitle.setPadding(0, UiHelper.dp(context, 4), 0, UiHelper.dp(context, 2));
        rowPick.addView(tvThemeTitle);

        if (sCurrentThemeInfo != null) {
            TextView tvAuthor = new TextView(context);
            tvAuthor.setText(String.format(Localization.get("themes_author"), sCurrentThemeInfo.author) + " • " + String.format(Localization.get("themes_version"), sCurrentThemeInfo.version));
            tvAuthor.setTextSize(13);
            tvAuthor.setTextColor(context.getResources().getColor(R.color.accent_mint, null));
            tvAuthor.setPadding(0, 0, 0, UiHelper.dp(context, 6));
            rowPick.addView(tvAuthor);

            if (sCurrentThemeInfo.previewBitmap != null) {
                ImageView ivPreview = new ImageView(context);
                ivPreview.setImageBitmap(sCurrentThemeInfo.previewBitmap);
                ivPreview.setScaleType(ImageView.ScaleType.FIT_CENTER);
                ivPreview.setAdjustViewBounds(true);
                LinearLayout.LayoutParams lpPreview = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(context, 180));
                lpPreview.setMargins(0, UiHelper.dp(context, 8), 0, UiHelper.dp(context, 12));
                ivPreview.setLayoutParams(lpPreview);
                rowPick.addView(ivPreview);
            }
        }

        TextView btnPick = createActionButton(context, Localization.get("themes_btn_pick"), false, () -> {
            activity.pickThemeFile(uri -> {
                handleThemePicked(activity, container, prefs, uri, onSettingsChanged);
            });
        });
        rowPick.addView(btnPick);

        cardImport.addView(rowPick);
        container.addView(cardImport);

        UiHelper.addSectionHeader(context, container, Localization.get("themes_sec_components"));
        LinearLayout cardComponents = UiHelper.createCard(context);

        // Icons
        addCheckboxRow(context, cardComponents, Localization.get("themes_comp_icons"),
                sCurrentThemeInfo == null || sCurrentThemeInfo.hasIcons,
                sSelection.applyIcons, isChecked -> sSelection.applyIcons = isChecked);
        UiHelper.addDivider(context, cardComponents);

        // Wallpaper
        addCheckboxRow(context, cardComponents, Localization.get("themes_comp_wallpaper"),
                sCurrentThemeInfo == null || sCurrentThemeInfo.hasWallpaper,
                sSelection.applyWallpaper, isChecked -> sSelection.applyWallpaper = isChecked);
        UiHelper.addDivider(context, cardComponents);

        // Lockscreen
        addCheckboxRow(context, cardComponents, Localization.get("themes_comp_lockscreen"),
                sCurrentThemeInfo == null || sCurrentThemeInfo.hasLockscreen,
                sSelection.applyLockscreen, isChecked -> sSelection.applyLockscreen = isChecked);
        UiHelper.addDivider(context, cardComponents);

        // System UI & Settings
        addCheckboxRow(context, cardComponents, Localization.get("themes_comp_system_ui"),
                sCurrentThemeInfo == null || sCurrentThemeInfo.hasSystemUi,
                sSelection.applySystemUi, isChecked -> sSelection.applySystemUi = isChecked);
        UiHelper.addDivider(context, cardComponents);

        // Font
        addCheckboxRow(context, cardComponents, Localization.get("themes_comp_font"),
                sCurrentThemeInfo == null || sCurrentThemeInfo.hasFont,
                sSelection.applyFont, isChecked -> sSelection.applyFont = isChecked);

        container.addView(cardComponents);

        if (sCurrentThemeInfo != null) {
            LinearLayout applyCard = UiHelper.createCard(context);
            applyCard.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 14), UiHelper.dp(context, 16), UiHelper.dp(context, 14));

            TextView btnApply = createActionButton(context, Localization.get("themes_btn_apply"), true, () -> {
                if (!sSelection.applyIcons && !sSelection.applyWallpaper && !sSelection.applyLockscreen && !sSelection.applySystemUi && !sSelection.applyFont) {
                    Toast.makeText(context, Localization.get("themes_no_components_selected"), Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!SoftRebootExecutor.hasRoot()) {
                    Toast.makeText(context, Localization.get("themes_root_required"), Toast.LENGTH_LONG).show();
                    return;
                }

                ProgressDialog pd = new ProgressDialog(context);
                pd.setMessage(Localization.get("themes_applying"));
                pd.setCancelable(false);
                pd.show();

                new Thread(() -> {
                    boolean ok = ThemeInstaller.applyTheme(context, sCurrentThemeInfo, sSelection);
                    mainHandler.post(() -> {
                        pd.dismiss();
                        if (ok) {
                            Toast.makeText(context, Localization.get("themes_apply_success"), Toast.LENGTH_LONG).show();
                        } else {
                            Toast.makeText(context, Localization.get("themes_apply_fail"), Toast.LENGTH_LONG).show();
                        }
                    });
                }).start();
            });
            applyCard.addView(btnApply);
            container.addView(applyCard);
        }

        UiHelper.addSectionHeader(context, container, Localization.get("themes_sec_actions"));
        LinearLayout cardActions = UiHelper.createCard(context);

        LinearLayout rowLauncher = new LinearLayout(context);
        rowLauncher.setOrientation(LinearLayout.VERTICAL);
        rowLauncher.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 14), UiHelper.dp(context, 16), UiHelper.dp(context, 14));

        TextView tvNote = new TextView(context);
        tvNote.setText(Localization.get("themes_note"));
        tvNote.setTextSize(12);
        tvNote.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        tvNote.setPadding(0, 0, 0, UiHelper.dp(context, 12));
        rowLauncher.addView(tvNote);

        TextView btnRestartLauncher = createActionButton(context, Localization.get("themes_restart_launcher"), false, () -> {
            new Thread(() -> {
                SoftRebootExecutor.runAsRoot("pkill -9 -f com.bbk.launcher2 || killall -9 com.bbk.launcher2 || true");
                mainHandler.post(() -> Toast.makeText(context, Localization.get("themes_restart_launcher"), Toast.LENGTH_SHORT).show());
            }).start();
        });
        rowLauncher.addView(btnRestartLauncher);

        // Reset Theme Button
        View spacer1 = new View(context);
        rowLauncher.addView(spacer1, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(context, 10)));

        TextView btnResetTheme = createActionButton(context, Localization.get("themes_btn_reset_all"), false, () -> {
            new android.app.AlertDialog.Builder(context)
                    .setTitle(Localization.get("themes_btn_reset_all"))
                    .setMessage(Localization.get("themes_reset_confirm"))
                    .setPositiveButton(Localization.get("btn_apply"), (dialog, which) -> {
                        ProgressDialog pd = new ProgressDialog(context);
                        pd.setMessage(Localization.get("themes_applying"));
                        pd.setCancelable(false);
                        pd.show();
                        new Thread(() -> {
                            boolean ok = ThemeInstaller.resetToDefault(context, true, true);
                            mainHandler.post(() -> {
                                pd.dismiss();
                                Toast.makeText(context, ok ? Localization.get("themes_reset_success") : Localization.get("themes_reset_fail"), Toast.LENGTH_LONG).show();
                            });
                        }).start();
                    })
                    .setNegativeButton(Localization.get("btn_cancel"), null)
                    .show();
        });
        rowLauncher.addView(btnResetTheme);

        // Reset Font Only Button
        View spacer2 = new View(context);
        rowLauncher.addView(spacer2, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(context, 10)));

        TextView btnResetFont = createActionButton(context, Localization.get("themes_btn_reset_font"), false, () -> {
            ProgressDialog pd = new ProgressDialog(context);
            pd.setMessage(Localization.get("themes_applying"));
            pd.setCancelable(false);
            pd.show();
            new Thread(() -> {
                boolean ok = ThemeInstaller.resetToDefault(context, true, false);
                mainHandler.post(() -> {
                    pd.dismiss();
                    Toast.makeText(context, ok ? Localization.get("themes_reset_font_success") : Localization.get("themes_reset_fail"), Toast.LENGTH_SHORT).show();
                });
            }).start();
        });
        rowLauncher.addView(btnResetFont);

        cardActions.addView(rowLauncher);
        container.addView(cardActions);
    }

    private static void addCheckboxRow(Context context, LinearLayout container, String title, boolean enabled, boolean checked, OnCheckedChangeListener listener) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 12), UiHelper.dp(context, 16), UiHelper.dp(context, 12));

        TextView tv = new TextView(context);
        tv.setText(title);
        tv.setTextSize(14);
        tv.setTextColor(enabled ? context.getResources().getColor(R.color.text_primary, null)
                : context.getResources().getColor(R.color.text_secondary, null));
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        CheckBox cb = new CheckBox(context);
        cb.setChecked(checked && enabled);
        cb.setEnabled(enabled);
        cb.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (listener != null) listener.onCheckedChanged(isChecked);
        });
        row.addView(cb);

        row.setOnClickListener(v -> {
            if (enabled) {
                cb.setChecked(!cb.isChecked());
            }
        });

        container.addView(row);
    }

    private interface OnCheckedChangeListener {
        void onCheckedChanged(boolean isChecked);
    }

    private static void handleThemePicked(MainActivity activity, LinearLayout container, SharedPreferences prefs, Uri uri, Runnable onSettingsChanged) {
        ProgressDialog pd = new ProgressDialog(activity);
        pd.setMessage(Localization.get("themes_applying"));
        pd.setCancelable(false);
        pd.show();

        new Thread(() -> {
            try {
                ThemeInstaller.ThemeInfo info = ThemeInstaller.parseTheme(activity, uri);
                sCurrentThemeInfo = info;
                sSelection.applyIcons = info.hasIcons;
                sSelection.applyWallpaper = info.hasWallpaper;
                sSelection.applyLockscreen = info.hasLockscreen;
                sSelection.applySystemUi = info.hasSystemUi;
                sSelection.applyFont = info.hasFont;

                activity.runOnUiThread(() -> {
                    pd.dismiss();
                    build(activity, container, prefs, onSettingsChanged);
                });
            } catch (Throwable t) {
                activity.runOnUiThread(() -> {
                    pd.dismiss();
                    Toast.makeText(activity, "Error parsing theme: " + t.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private static TextView createActionButton(Context context, String text, boolean isPrimary, Runnable onClick) {
        TextView btn = new TextView(context);
        btn.setText(text);
        btn.setTextSize(14);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 12), UiHelper.dp(context, 16), UiHelper.dp(context, 12));

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(UiHelper.dp(context, 20));
        if (isPrimary) {
            bg.setColor(context.getResources().getColor(R.color.accent_mint, null));
            btn.setTextColor(Color.parseColor("#0A0E14"));
        } else {
            bg.setColor(Color.parseColor("#142230"));
            bg.setStroke(UiHelper.dp(context, 1), context.getResources().getColor(R.color.accent_mint, null));
            btn.setTextColor(context.getResources().getColor(R.color.accent_mint, null));
        }
        btn.setBackground(bg);
        btn.setOnClickListener(v -> {
            if (onClick != null) onClick.run();
        });
        return btn;
    }
}
