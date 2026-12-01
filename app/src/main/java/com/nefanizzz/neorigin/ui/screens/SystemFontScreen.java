package com.nefanizzz.neorigin.ui.screens;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.nefanizzz.neorigin.ConfigConstants;
import com.nefanizzz.neorigin.MainActivity;
import com.nefanizzz.neorigin.R;
import com.nefanizzz.neorigin.ShellUtils;
import com.nefanizzz.neorigin.SoftRebootExecutor;
import com.nefanizzz.neorigin.ui.Localization;
import com.nefanizzz.neorigin.ui.UiHelper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** System font picker, preview, and history management screen. */
public class SystemFontScreen {

    public static class FontItem {
        public String name;
        public String path;
        public long timestamp;

        public FontItem(String name, String path, long timestamp) {
            this.name = name;
            this.path = path;
            this.timestamp = timestamp;
        }
    }

    public static void build(MainActivity activity, LinearLayout container, SharedPreferences prefs, Runnable onSettingsChanged) {
        container.removeAllViews();
        Context context = activity;

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, UiHelper.dp(context, 18));

        ImageView icon = new ImageView(context);
        icon.setImageResource(R.drawable.ic_font);
        icon.setBackgroundResource(R.drawable.bg_circle_badge);
        icon.setPadding(UiHelper.dp(context, 10), UiHelper.dp(context, 10), UiHelper.dp(context, 10), UiHelper.dp(context, 10));
        header.addView(icon, new LinearLayout.LayoutParams(UiHelper.dp(context, 48), UiHelper.dp(context, 48)));

        LinearLayout headerText = new LinearLayout(context);
        headerText.setOrientation(LinearLayout.VERTICAL);
        headerText.setPadding(UiHelper.dp(context, 14), 0, 0, 0);

        TextView title = new TextView(context);
        title.setText(Localization.get("font_title"));
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        headerText.addView(title);

        TextView subtitle = new TextView(context);
        subtitle.setText(Localization.get("font_subtitle"));
        subtitle.setTextSize(13);
        subtitle.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        subtitle.setPadding(0, UiHelper.dp(context, 2), 0, 0);
        headerText.addView(subtitle);

        header.addView(headerText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        container.addView(header);

        LinearLayout warnCard = UiHelper.createCard(context);
        warnCard.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 14), UiHelper.dp(context, 16), UiHelper.dp(context, 14));

        TextView warnTitle = new TextView(context);
        warnTitle.setText(Localization.get("font_unstable_title"));
        warnTitle.setTextSize(14);
        warnTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        warnTitle.setTextColor(0xFFF59E0B);
        warnCard.addView(warnTitle);

        TextView warnDesc = new TextView(context);
        warnDesc.setText(Localization.get("font_unstable_desc"));
        warnDesc.setTextSize(12);
        warnDesc.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        warnDesc.setPadding(0, UiHelper.dp(context, 4), 0, 0);
        warnCard.addView(warnDesc);

        container.addView(warnCard);

        UiHelper.addSectionHeader(context, container, Localization.get("font_sec_general"));
        LinearLayout cardGeneral = UiHelper.createCard(context);

        boolean isEnabled = prefs.getBoolean(ConfigConstants.KEY_SYSTEM_FONT_ENABLED, false);
        UiHelper.createSwitchRow(context, cardGeneral,
                Localization.get("font_enable_title"),
                Localization.get("font_enable_desc"),
                isEnabled,
                (btn, checked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_SYSTEM_FONT_ENABLED, checked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        UiHelper.addDivider(context, cardGeneral);

        // Current Font Row & File Picker Button
        String currentFontName = prefs.getString(ConfigConstants.KEY_SYSTEM_FONT_NAME, Localization.get("font_none_selected"));
        String currentFontPath = prefs.getString(ConfigConstants.KEY_SYSTEM_FONT_PATH, "");

        LinearLayout curFontRow = new LinearLayout(context);
        curFontRow.setOrientation(LinearLayout.VERTICAL);
        curFontRow.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 14), UiHelper.dp(context, 16), UiHelper.dp(context, 14));

        TextView tvCurLabel = new TextView(context);
        tvCurLabel.setText(Localization.get("font_current_label"));
        tvCurLabel.setTextSize(11);
        tvCurLabel.setTypeface(Typeface.DEFAULT_BOLD);
        tvCurLabel.setTextColor(context.getResources().getColor(R.color.accent_mint, null));
        tvCurLabel.setLetterSpacing(0.05f);
        curFontRow.addView(tvCurLabel);

        TextView tvCurName = new TextView(context);
        tvCurName.setText(currentFontName);
        tvCurName.setTextSize(16);
        tvCurName.setTypeface(Typeface.DEFAULT_BOLD);
        tvCurName.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        tvCurName.setPadding(0, UiHelper.dp(context, 4), 0, UiHelper.dp(context, 10));
        curFontRow.addView(tvCurName);

        // Pick File Button (styled mint outline/pill)
        TextView btnPick = createActionButton(context, Localization.get("font_btn_pick"), false, () -> {
            activity.pickFontFile(uri -> {
                handleFontPicked(activity, container, prefs, uri, onSettingsChanged);
            });
        });
        curFontRow.addView(btnPick);

        cardGeneral.addView(curFontRow);
        container.addView(cardGeneral);

        Typeface previewTypeface = loadPreviewTypeface(currentFontPath);
        if (previewTypeface != null) {
            UiHelper.addSectionHeader(context, container, Localization.get("font_sec_preview"));
            LinearLayout cardPreview = UiHelper.createCard(context);
            cardPreview.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16));

            // Regular sample
            TextView tvRegularHdr = new TextView(context);
            tvRegularHdr.setText(Localization.get("font_preview_regular"));
            tvRegularHdr.setTextSize(11);
            tvRegularHdr.setTypeface(Typeface.DEFAULT_BOLD);
            tvRegularHdr.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
            cardPreview.addView(tvRegularHdr);

            TextView tvSampleRu = new TextView(context);
            tvSampleRu.setText(Localization.get("font_preview_sample_ru"));
            tvSampleRu.setTextSize(15);
            tvSampleRu.setTextColor(context.getResources().getColor(R.color.text_primary, null));
            tvSampleRu.setTypeface(previewTypeface);
            tvSampleRu.setPadding(0, UiHelper.dp(context, 4), 0, UiHelper.dp(context, 10));
            cardPreview.addView(tvSampleRu);

            TextView tvSampleEn = new TextView(context);
            tvSampleEn.setText(Localization.get("font_preview_sample_en"));
            tvSampleEn.setTextSize(14);
            tvSampleEn.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
            tvSampleEn.setTypeface(previewTypeface);
            tvSampleEn.setPadding(0, 0, 0, UiHelper.dp(context, 14));
            cardPreview.addView(tvSampleEn);

            // Bold sample
            TextView tvBoldHdr = new TextView(context);
            tvBoldHdr.setText(Localization.get("font_preview_bold"));
            tvBoldHdr.setTextSize(11);
            tvBoldHdr.setTypeface(Typeface.DEFAULT_BOLD);
            tvBoldHdr.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
            cardPreview.addView(tvBoldHdr);

            TextView tvSampleBold = new TextView(context);
            tvSampleBold.setText("NeOrigin System Font • 120 FPS Typography • 0123456789");
            tvSampleBold.setTextSize(16);
            tvSampleBold.setTypeface(Typeface.create(previewTypeface, Typeface.BOLD));
            tvSampleBold.setTextColor(context.getResources().getColor(R.color.text_primary, null));
            tvSampleBold.setPadding(0, UiHelper.dp(context, 4), 0, 0);
            cardPreview.addView(tvSampleBold);

            container.addView(cardPreview);
        }

        UiHelper.addSectionHeader(context, container, Localization.get("font_sec_history"));
        LinearLayout cardHistory = UiHelper.createCard(context);

        List<FontItem> history = loadFontHistory(prefs);
        if (history.isEmpty()) {
            TextView tvEmpty = new TextView(context);
            tvEmpty.setText(Localization.get("font_history_empty"));
            tvEmpty.setTextSize(13);
            tvEmpty.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
            tvEmpty.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16));
            cardHistory.addView(tvEmpty);
        } else {
            SimpleDateFormat sdf = new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault());
            for (int i = 0; i < history.size(); i++) {
                if (i > 0) {
                    UiHelper.addDivider(context, cardHistory);
                }
                FontItem item = history.get(i);
                boolean isCurrent = item.path.equals(currentFontPath);

                LinearLayout row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 12), UiHelper.dp(context, 16), UiHelper.dp(context, 12));

                LinearLayout textCol = new LinearLayout(context);
                textCol.setOrientation(LinearLayout.VERTICAL);

                TextView tvName = new TextView(context);
                tvName.setText(item.name);
                tvName.setTextSize(14);
                tvName.setTypeface(Typeface.DEFAULT_BOLD);
                tvName.setTextColor(isCurrent ? context.getResources().getColor(R.color.accent_mint, null)
                        : context.getResources().getColor(R.color.text_primary, null));
                textCol.addView(tvName);

                TextView tvDate = new TextView(context);
                tvDate.setText(sdf.format(new Date(item.timestamp)) + (isCurrent ? " • Активен" : ""));
                tvDate.setTextSize(11);
                tvDate.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
                tvDate.setPadding(0, UiHelper.dp(context, 2), 0, 0);
                textCol.addView(tvDate);

                row.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                // Action buttons: Apply & Delete
                if (!isCurrent) {
                    TextView btnApply = createSmallButton(context, Localization.get("font_apply_btn"), context.getResources().getColor(R.color.accent_mint, null), () -> {
                        applyExistingFont(activity, container, prefs, item, onSettingsChanged);
                    });
                    row.addView(btnApply);
                }

                TextView btnDelete = createSmallButton(context, Localization.get("font_delete_btn"), context.getResources().getColor(R.color.accent_red, null), () -> {
                    deleteFontFromHistory(activity, container, prefs, item, onSettingsChanged);
                });
                LinearLayout.LayoutParams delLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                delLp.setMarginStart(UiHelper.dp(context, 8));
                row.addView(btnDelete, delLp);

                cardHistory.addView(row);
            }
        }
        container.addView(cardHistory);

        UiHelper.addSectionHeader(context, container, Localization.get("font_sec_apply"));
        LinearLayout cardApply = UiHelper.createCard(context);
        cardApply.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16));

        TextView tvRestartDesc = new TextView(context);
        tvRestartDesc.setText(Localization.get("font_restart_desc"));
        tvRestartDesc.setTextSize(13);
        tvRestartDesc.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        cardApply.addView(tvRestartDesc);

        LinearLayout btnsRow = new LinearLayout(context);
        btnsRow.setOrientation(LinearLayout.HORIZONTAL);
        btnsRow.setPadding(0, UiHelper.dp(context, 14), 0, 0);

        TextView btnRestartSystemUi = createActionButton(context, Localization.get("font_restart_systemui"), true, () -> {
            SoftRebootExecutor.restartSystemUI();
        });
        btnsRow.addView(btnRestartSystemUi, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        cardApply.addView(btnsRow);
        container.addView(cardApply);
    }

    private static Typeface loadPreviewTypeface(String path) {
        if (TextUtils.isEmpty(path)) return null;
        try {
            File f = new File(path);
            if (f.exists() && f.canRead()) {
                return Typeface.createFromFile(f);
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static void handleFontPicked(MainActivity activity, LinearLayout container, SharedPreferences prefs, Uri uri, Runnable onSettingsChanged) {
        if (uri == null) return;
        new Thread(() -> {
            try {
                Context context = activity;
                String fileName = queryFileName(context, uri);
                if (TextUtils.isEmpty(fileName)) {
                    fileName = "font_" + System.currentTimeMillis() + ".ttf";
                }

                File fontsDir = new File(context.getFilesDir(), "fonts");
                if (!fontsDir.exists()) fontsDir.mkdirs();

                File destFile = new File(fontsDir, fileName);
                InputStream is = context.getContentResolver().openInputStream(uri);
                if (is == null) throw new Exception("Cannot open stream for URI");

                OutputStream os = new FileOutputStream(destFile);
                byte[] buf = new byte[8192];
                int len;
                while ((len = is.read(buf)) > 0) {
                    os.write(buf, 0, len);
                }
                os.flush();
                os.close();
                is.close();

                // Test if valid typeface
                Typeface tf = Typeface.createFromFile(destFile);
                if (tf == null) {
                    destFile.delete();
                    activity.runOnUiThread(() -> Toast.makeText(context, Localization.get("font_invalid_file"), Toast.LENGTH_LONG).show());
                    return;
                }

                // Copy to global path: /data/local/tmp/neorigin_system_font.ttf
                exportFontGlobally(destFile);

                // Add to history and update preferences
                final String finalFileName = fileName;
                activity.runOnUiThread(() -> {
                    addFontToHistory(prefs, finalFileName, destFile.getAbsolutePath());
                    prefs.edit()
                            .putBoolean(ConfigConstants.KEY_SYSTEM_FONT_ENABLED, true)
                            .putString(ConfigConstants.KEY_SYSTEM_FONT_NAME, finalFileName)
                            .putString(ConfigConstants.KEY_SYSTEM_FONT_PATH, destFile.getAbsolutePath())
                            .apply();

                    if (onSettingsChanged != null) onSettingsChanged.run();
                    Toast.makeText(context, Localization.get("font_success_applied"), Toast.LENGTH_SHORT).show();
                    build(activity, container, prefs, onSettingsChanged);
                });
            } catch (Throwable t) {
                activity.runOnUiThread(() -> {
                    Toast.makeText(activity, Localization.get("font_invalid_file") + " (" + t.getMessage() + ")", Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private static void applyExistingFont(MainActivity activity, LinearLayout container, SharedPreferences prefs, FontItem item, Runnable onSettingsChanged) {
        new Thread(() -> {
            File fontFile = new File(item.path);
            if (!fontFile.exists() || !fontFile.canRead()) {
                activity.runOnUiThread(() -> Toast.makeText(activity, Localization.get("font_invalid_file"), Toast.LENGTH_SHORT).show());
                return;
            }

            exportFontGlobally(fontFile);

            activity.runOnUiThread(() -> {
                prefs.edit()
                        .putBoolean(ConfigConstants.KEY_SYSTEM_FONT_ENABLED, true)
                        .putString(ConfigConstants.KEY_SYSTEM_FONT_NAME, item.name)
                        .putString(ConfigConstants.KEY_SYSTEM_FONT_PATH, item.path)
                        .apply();

                if (onSettingsChanged != null) onSettingsChanged.run();
                Toast.makeText(activity, Localization.get("font_success_applied"), Toast.LENGTH_SHORT).show();
                build(activity, container, prefs, onSettingsChanged);
            });
        }).start();
    }

    private static void deleteFontFromHistory(MainActivity activity, LinearLayout container, SharedPreferences prefs, FontItem item, Runnable onSettingsChanged) {
        List<FontItem> list = loadFontHistory(prefs);
        List<FontItem> updated = new ArrayList<>();
        for (FontItem f : list) {
            if (!f.path.equals(item.path)) {
                updated.add(f);
            }
        }
        saveFontHistory(prefs, updated);

        // Delete file
        try {
            File f = new File(item.path);
            if (f.exists()) f.delete();
        } catch (Throwable ignored) {}

        // If current active font was deleted, reset to default
        String currentPath = prefs.getString(ConfigConstants.KEY_SYSTEM_FONT_PATH, "");
        if (item.path.equals(currentPath)) {
            prefs.edit()
                    .putBoolean(ConfigConstants.KEY_SYSTEM_FONT_ENABLED, false)
                    .putString(ConfigConstants.KEY_SYSTEM_FONT_NAME, Localization.get("font_none_selected"))
                    .putString(ConfigConstants.KEY_SYSTEM_FONT_PATH, "")
                    .apply();

            ShellUtils.runRootCommand("rm -f " + ConfigConstants.FONT_GLOBAL_PATH);
            if (onSettingsChanged != null) onSettingsChanged.run();
        }

        build(activity, container, prefs, onSettingsChanged);
    }

    private static void exportFontGlobally(File srcFile) {
        try {
            // Copy to the shared path, make it world-readable (DAC) AND relabel it with an
            // SELinux context that every app domain (untrusted_app, system_app, platform_app)
            // is allowed to read. Without the chcon, /data/local/tmp keeps the shell_data_file
            // label and third-party apps get an SELinux denial when loading the font.
            String path = ConfigConstants.FONT_GLOBAL_PATH;
            String cmd = "chmod 755 /data/local/tmp 2>/dev/null; "
                    + "cp -f \"" + srcFile.getAbsolutePath() + "\" \"" + path + "\" && "
                    + "chmod 644 \"" + path + "\"; "
                    + "chcon u:object_r:system_file:s0 \"" + path + "\" 2>/dev/null";
            boolean success = ShellUtils.runRootCommand(cmd);
            if (!success) {
                // Direct file copy fallback
                File target = new File(path);
                copyDirect(srcFile, target);
                target.setReadable(true, false);
            }
        } catch (Throwable ignored) {}
    }

    private static void copyDirect(File src, File dst) {
        try {
            InputStream in = new FileInputStream(src);
            OutputStream out = new FileOutputStream(dst);
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) > 0) {
                out.write(buf, 0, len);
            }
            out.flush();
            out.close();
            in.close();
        } catch (Throwable ignored) {}
    }

    private static String queryFileName(Context context, Uri uri) {
        String result = null;
        if ("content".equals(uri.getScheme())) {
            try (android.database.Cursor cursor = context.getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                    if (index >= 0) {
                        result = cursor.getString(index);
                    }
                }
            } catch (Throwable ignored) {}
        }
        if (result == null) {
            String path = uri.getPath();
            if (path != null) {
                int cut = path.lastIndexOf('/');
                if (cut != -1) result = path.substring(cut + 1);
            }
        }
        return result;
    }

    public static List<FontItem> loadFontHistory(SharedPreferences prefs) {
        List<FontItem> list = new ArrayList<>();
        String raw = prefs.getString(ConfigConstants.KEY_SYSTEM_FONT_HISTORY, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                list.add(new FontItem(
                        obj.optString("name"),
                        obj.optString("path"),
                        obj.optLong("timestamp")
                ));
            }
        } catch (Throwable ignored) {}
        return list;
    }

    public static void saveFontHistory(SharedPreferences prefs, List<FontItem> list) {
        try {
            JSONArray arr = new JSONArray();
            for (FontItem item : list) {
                JSONObject obj = new JSONObject();
                obj.put("name", item.name);
                obj.put("path", item.path);
                obj.put("timestamp", item.timestamp);
                arr.put(obj);
            }
            prefs.edit().putString(ConfigConstants.KEY_SYSTEM_FONT_HISTORY, arr.toString()).apply();
        } catch (Throwable ignored) {}
    }

    private static void addFontToHistory(SharedPreferences prefs, String name, String path) {
        List<FontItem> list = loadFontHistory(prefs);
        // Remove existing item with same path
        List<FontItem> updated = new ArrayList<>();
        for (FontItem item : list) {
            if (!item.path.equals(path)) {
                updated.add(item);
            }
        }
        // Prepend new item
        updated.add(0, new FontItem(name, path, System.currentTimeMillis()));
        saveFontHistory(prefs, updated);
    }

    private static TextView createActionButton(Context context, String label, boolean filled, Runnable onClick) {
        TextView tv = new TextView(context);
        tv.setText(label);
        tv.setTextSize(14);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 12), UiHelper.dp(context, 16), UiHelper.dp(context, 12));
        tv.setClickable(true);
        tv.setFocusable(true);

        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(UiHelper.dp(context, 12));
        if (filled) {
            gd.setColor(context.getResources().getColor(R.color.accent_mint, null));
            tv.setTextColor(Color.BLACK);
        } else {
            gd.setColor(Color.TRANSPARENT);
            gd.setStroke(UiHelper.dp(context, 1.5f), context.getResources().getColor(R.color.accent_mint, null));
            tv.setTextColor(context.getResources().getColor(R.color.accent_mint, null));
        }
        tv.setBackground(gd);

        if (onClick != null) {
            tv.setOnClickListener(v -> onClick.run());
        }
        return tv;
    }

    private static TextView createSmallButton(Context context, String label, int color, Runnable onClick) {
        TextView tv = new TextView(context);
        tv.setText(label);
        tv.setTextSize(12);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(color);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(UiHelper.dp(context, 12), UiHelper.dp(context, 6), UiHelper.dp(context, 12), UiHelper.dp(context, 6));
        tv.setClickable(true);
        tv.setFocusable(true);

        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(UiHelper.dp(context, 8));
        gd.setColor(Color.TRANSPARENT);
        gd.setStroke(UiHelper.dp(context, 1f), color);
        tv.setBackground(gd);

        if (onClick != null) {
            tv.setOnClickListener(v -> onClick.run());
        }
        return tv;
    }
}
