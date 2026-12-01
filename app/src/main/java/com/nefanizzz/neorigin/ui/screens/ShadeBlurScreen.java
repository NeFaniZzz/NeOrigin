package com.nefanizzz.neorigin.ui.screens;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.nefanizzz.neorigin.ConfigConstants;
import com.nefanizzz.neorigin.MainActivity;
import com.nefanizzz.neorigin.R;
import com.nefanizzz.neorigin.ui.Localization;
import com.nefanizzz.neorigin.ui.UiHelper;

/** Control Center / Notification Shade blur radius settings. */
public final class ShadeBlurScreen {

    private ShadeBlurScreen() {}

    public static void build(MainActivity activity, LinearLayout container, SharedPreferences prefs, Runnable onSettingsChanged) {
        container.removeAllViews();
        Context context = activity;

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, UiHelper.dp(context, 18));

        ImageView icon = new ImageView(context);
        icon.setImageResource(R.drawable.ic_liquid_glass);
        icon.setBackgroundResource(R.drawable.bg_circle_badge);
        icon.setPadding(UiHelper.dp(context, 10), UiHelper.dp(context, 10), UiHelper.dp(context, 10), UiHelper.dp(context, 10));
        header.addView(icon, new LinearLayout.LayoutParams(UiHelper.dp(context, 48), UiHelper.dp(context, 48)));

        LinearLayout headerText = new LinearLayout(context);
        headerText.setOrientation(LinearLayout.VERTICAL);
        headerText.setPadding(UiHelper.dp(context, 14), 0, 0, 0);

        TextView title = new TextView(context);
        title.setText(Localization.get("shade_title"));
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        headerText.addView(title);

        TextView subtitle = new TextView(context);
        subtitle.setText(Localization.get("shade_subtitle"));
        subtitle.setTextSize(13);
        subtitle.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        subtitle.setPadding(0, UiHelper.dp(context, 2), 0, 0);
        headerText.addView(subtitle);

        header.addView(headerText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        container.addView(header);

        LinearLayout warnCard = UiHelper.createCard(context);
        warnCard.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 14), UiHelper.dp(context, 16), UiHelper.dp(context, 14));

        TextView warnTitle = new TextView(context);
        warnTitle.setText(Localization.get("shade_unstable_title"));
        warnTitle.setTextSize(14);
        warnTitle.setTypeface(null, Typeface.BOLD);
        warnTitle.setTextColor(0xFFF59E0B);
        warnCard.addView(warnTitle);

        TextView warnDesc = new TextView(context);
        warnDesc.setText(Localization.get("shade_unstable_desc"));
        warnDesc.setTextSize(12);
        warnDesc.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        warnDesc.setPadding(0, UiHelper.dp(context, 4), 0, 0);
        warnCard.addView(warnDesc);
        container.addView(warnCard);

        UiHelper.addSectionHeader(context, container, Localization.get("shade_sec_general"));
        LinearLayout card = UiHelper.createCard(context);

        boolean enabled = prefs.getBoolean(ConfigConstants.KEY_SHADE_BLUR_ENABLED, false);
        UiHelper.createSwitchRow(context, card,
                Localization.get("shade_enable_title"),
                Localization.get("shade_enable_desc"),
                enabled,
                (btn, checked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_SHADE_BLUR_ENABLED, checked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        UiHelper.addDivider(context, card);

        int radius = prefs.getInt(ConfigConstants.KEY_SHADE_BLUR_RADIUS, 150);
        UiHelper.createSliderRow(context, card,
                Localization.get("shade_radius_title"),
                Localization.get("shade_radius_desc"),
                radius, 0, 200, "%",
                value -> {
                    prefs.edit().putInt(ConfigConstants.KEY_SHADE_BLUR_RADIUS, value).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });

        container.addView(card);

        TextView note = new TextView(context);
        note.setText(Localization.get("shade_note"));
        note.setTextSize(12);
        note.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        note.setPadding(UiHelper.dp(context, 4), UiHelper.dp(context, 12), UiHelper.dp(context, 4), 0);
        note.setLineSpacing(UiHelper.dp(context, 3), 1f);
        container.addView(note);
    }
}
