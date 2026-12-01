package com.nefanizzz.neorigin.ui.screens;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.nefanizzz.neorigin.ConfigConstants;
import com.nefanizzz.neorigin.R;
import com.nefanizzz.neorigin.SoftRebootExecutor;
import com.nefanizzz.neorigin.ui.Localization;
import com.nefanizzz.neorigin.ui.UiHelper;

public class PowerMenuScreen {

    public static void build(Context context, LinearLayout container, SharedPreferences prefs, Runnable onSettingsChanged) {
        container.removeAllViews();

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, UiHelper.dp(context, 18));

        ImageView icon = new ImageView(context);
        icon.setImageResource(R.drawable.ic_power);
        icon.setBackgroundResource(R.drawable.bg_circle_badge);
        icon.setPadding(UiHelper.dp(context, 10), UiHelper.dp(context, 10), UiHelper.dp(context, 10), UiHelper.dp(context, 10));
        header.addView(icon, new LinearLayout.LayoutParams(UiHelper.dp(context, 48), UiHelper.dp(context, 48)));

        LinearLayout headerText = new LinearLayout(context);
        headerText.setOrientation(LinearLayout.VERTICAL);
        headerText.setPadding(UiHelper.dp(context, 14), 0, 0, 0);

        TextView title = new TextView(context);
        title.setText(Localization.get("power_title"));
        title.setTextSize(20);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        headerText.addView(title);

        TextView subTitle = new TextView(context);
        subTitle.setText(Localization.get("power_subtitle"));
        subTitle.setTextSize(12);
        subTitle.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        headerText.addView(subTitle);

        header.addView(headerText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        container.addView(header);

        LinearLayout masterCard = UiHelper.createCard(context);
        UiHelper.createSwitchRow(context, masterCard, Localization.get("power_master"), Localization.get("power_master_desc"),
                prefs.getBoolean(ConfigConstants.KEY_POWER_SLIDER_ENABLED, true),
                (btn, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_POWER_SLIDER_ENABLED, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });
        container.addView(masterCard);

        UiHelper.addSectionHeader(context, container, Localization.get("power_sec_params"));
        LinearLayout settingsCard = UiHelper.createCard(context);

        UiHelper.createSwitchRow(context, settingsCard, Localization.get("power_spacing"),
                Localization.get("power_spacing_desc"),
                prefs.getBoolean("power_spacing_enabled", true),
                (btn, isChecked) -> {
                    prefs.edit().putBoolean("power_spacing_enabled", isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        UiHelper.addDivider(context, settingsCard);

        UiHelper.createSwitchRow(context, settingsCard, Localization.get("power_longpress"),
                Localization.get("power_longpress_desc"),
                prefs.getBoolean(ConfigConstants.KEY_POWER_LONG_PRESS_ENABLED, true),
                (btn, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_POWER_LONG_PRESS_ENABLED, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        UiHelper.addDivider(context, settingsCard);

        UiHelper.createSwitchRow(context, settingsCard, Localization.get("power_slider_below_reboot"),
                Localization.get("power_slider_below_reboot_desc"),
                prefs.getBoolean(ConfigConstants.KEY_POWER_SLIDER_BELOW_REBOOT, false),
                (btn, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_POWER_SLIDER_BELOW_REBOOT, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        UiHelper.addDivider(context, settingsCard);

        // Text on slider
        LinearLayout textInputLayout = new LinearLayout(context);
        textInputLayout.setOrientation(LinearLayout.VERTICAL);
        textInputLayout.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 14), UiHelper.dp(context, 16), UiHelper.dp(context, 14));

        TextView label = new TextView(context);
        label.setText(Localization.get("power_slider_label"));
        label.setTextSize(12);
        label.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        textInputLayout.addView(label);

        LinearLayout rowInput = new LinearLayout(context);
        rowInput.setOrientation(LinearLayout.HORIZONTAL);
        rowInput.setGravity(Gravity.CENTER_VERTICAL);
        rowInput.setPadding(0, UiHelper.dp(context, 8), 0, 0);

        EditText etText = new EditText(context);
        etText.setText(prefs.getString(ConfigConstants.KEY_POWER_SLIDER_TEXT, ConfigConstants.DEFAULT_POWER_SLIDER_TEXT));
        etText.setTextSize(13);
        etText.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        etText.setBackgroundResource(R.drawable.bg_input);
        etText.setPadding(UiHelper.dp(context, 12), UiHelper.dp(context, 10), UiHelper.dp(context, 12), UiHelper.dp(context, 10));
        etText.setSingleLine(true);
        rowInput.addView(etText, new LinearLayout.LayoutParams(0, UiHelper.dp(context, 44), 1f));

        Button btnSave = new Button(context);
        btnSave.setText(Localization.get("btn_save"));
        btnSave.setTextSize(13);
        btnSave.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        btnSave.setBackgroundResource(R.drawable.bg_btn_secondary);
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, UiHelper.dp(context, 44));
        btnLp.setMargins(UiHelper.dp(context, 10), 0, 0, 0);
        btnSave.setLayoutParams(btnLp);
        btnSave.setOnClickListener(v -> {
            String val = etText.getText().toString().trim();
            if (!TextUtils.isEmpty(val)) {
                prefs.edit().putString(ConfigConstants.KEY_POWER_SLIDER_TEXT, val).apply();
                if (onSettingsChanged != null) onSettingsChanged.run();
                Toast.makeText(context, Localization.get("power_saved_toast"), Toast.LENGTH_SHORT).show();
            }
        });
        rowInput.addView(btnSave);
        textInputLayout.addView(rowInput);
        settingsCard.addView(textInputLayout);

        container.addView(settingsCard);

        UiHelper.addSectionHeader(context, container, Localization.get("cm_actions_section"));
        LinearLayout actionsCard = UiHelper.createCard(context);
        actionsCard.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16));

        Button btnTest = new Button(context);
        btnTest.setText(Localization.get("actions_reboot_btn"));
        btnTest.setTextSize(14);
        btnTest.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        btnTest.setBackgroundResource(R.drawable.bg_btn_secondary);
        btnTest.setOnClickListener(v -> {
            new AlertDialog.Builder(context)
                    .setTitle(Localization.get("actions_reboot_confirm_title"))
                    .setMessage(Localization.get("actions_reboot_confirm_msg"))
                    .setPositiveButton(Localization.get("actions_reboot_btn"), (dialog, which) -> SoftRebootExecutor.softReboot(context))
                    .setNegativeButton(Localization.get("btn_cancel"), null)
                    .show();
        });
        actionsCard.addView(btnTest, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(context, 46)));

        container.addView(actionsCard);
    }
}
