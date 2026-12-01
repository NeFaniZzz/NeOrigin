package com.nefanizzz.neorigin.ui.screens;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.nefanizzz.neorigin.ConfigConstants;
import com.nefanizzz.neorigin.R;
import com.nefanizzz.neorigin.ui.LaunchActivity;
import com.nefanizzz.neorigin.ui.Localization;
import com.nefanizzz.neorigin.ui.UiHelper;

public class GoogleSearchScreen {

    public static void build(Context context, LinearLayout container, SharedPreferences prefs, Runnable onSettingsChanged) {
        container.removeAllViews();

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, UiHelper.dp(context, 18));

        ImageView icon = new ImageView(context);
        icon.setImageResource(R.drawable.ic_search);
        icon.setBackgroundResource(R.drawable.bg_circle_badge);
        icon.setPadding(UiHelper.dp(context, 10), UiHelper.dp(context, 10), UiHelper.dp(context, 10), UiHelper.dp(context, 10));
        header.addView(icon, new LinearLayout.LayoutParams(UiHelper.dp(context, 48), UiHelper.dp(context, 48)));

        LinearLayout headerText = new LinearLayout(context);
        headerText.setOrientation(LinearLayout.VERTICAL);
        headerText.setPadding(UiHelper.dp(context, 14), 0, 0, 0);

        TextView title = new TextView(context);
        title.setText(Localization.get("google_title"));
        title.setTextSize(20);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        headerText.addView(title);

        TextView subTitle = new TextView(context);
        subTitle.setText(Localization.get("google_subtitle"));
        subTitle.setTextSize(12);
        subTitle.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        headerText.addView(subTitle);

        header.addView(headerText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        container.addView(header);

        UiHelper.addSectionHeader(context, container, Localization.get("google_sec_cts"));
        LinearLayout ctsCard = UiHelper.createCard(context);

        // Main CTS enable
        boolean ctsEnabled = prefs.getBoolean(ConfigConstants.KEY_GOOGLE_CTS_ENABLED, true);
        UiHelper.createSwitchRow(context, ctsCard, Localization.get("google_cts_master"),
                Localization.get("google_cts_master_desc"), ctsEnabled, (buttonView, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_GOOGLE_CTS_ENABLED, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });
        UiHelper.addDivider(context, ctsCard);

        // Home key hold
        boolean homeHold = prefs.getBoolean(ConfigConstants.KEY_GOOGLE_CTS_HOME_HOLD, true);
        UiHelper.createSwitchRow(context, ctsCard, Localization.get("google_cts_home"),
                Localization.get("google_cts_home_desc"), homeHold, (buttonView, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_GOOGLE_CTS_HOME_HOLD, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });
        UiHelper.addDivider(context, ctsCard);

        // Bottom gesture bar hold
        boolean gestureHold = prefs.getBoolean(ConfigConstants.KEY_GOOGLE_CTS_GESTURE_HOLD, true);
        UiHelper.createSwitchRow(context, ctsCard, Localization.get("google_cts_gesture"),
                Localization.get("google_cts_gesture_desc"), gestureHold, (buttonView, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_GOOGLE_CTS_GESTURE_HOLD, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        container.addView(ctsCard);

        UiHelper.addSectionHeader(context, container, Localization.get("google_sec_assistant"));
        LinearLayout assistantCard = UiHelper.createCard(context);

        boolean powerAssistant = prefs.getBoolean(ConfigConstants.KEY_GOOGLE_POWER_ASSISTANT, true);
        UiHelper.createSwitchRow(context, assistantCard, Localization.get("google_power_assistant"),
                Localization.get("google_power_assistant_desc"), powerAssistant, (buttonView, isChecked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_GOOGLE_POWER_ASSISTANT, isChecked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        container.addView(assistantCard);

        UiHelper.addSectionHeader(context, container, Localization.get("google_sec_actions"));
        LinearLayout actionsCard = UiHelper.createCard(context);
        actionsCard.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 14), UiHelper.dp(context, 16), UiHelper.dp(context, 14));

        Button btnTest = new Button(context);
        btnTest.setText(Localization.get("google_btn_launch_cts"));
        btnTest.setBackgroundResource(R.drawable.bg_btn_primary);
        btnTest.setTextColor(0xFF000000);
        btnTest.setTypeface(null, android.graphics.Typeface.BOLD);
        btnTest.setOnClickListener(v -> {
            Intent intent = new Intent(context, LaunchActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        });
        actionsCard.addView(btnTest, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(context, 48)
        ));

        container.addView(actionsCard);

        UiHelper.addSectionHeader(context, container, Localization.get("google_sec_info"));
        LinearLayout infoCard = UiHelper.createCard(context);
        infoCard.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16));

        TextView tvInfo = new TextView(context);
        tvInfo.setText(Localization.get("google_info_text"));
        tvInfo.setTextSize(13);
        tvInfo.setLineSpacing(UiHelper.dp(context, 4), 1.0f);
        tvInfo.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        infoCard.addView(tvInfo);

        container.addView(infoCard);
    }
}
