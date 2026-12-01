package com.nefanizzz.neorigin.ui.screens;

import android.content.Context;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.nefanizzz.neorigin.R;
import com.nefanizzz.neorigin.SoftRebootExecutor;
import com.nefanizzz.neorigin.ui.Localization;
import com.nefanizzz.neorigin.ui.UiHelper;

public class RootActionsScreen {

    public static void build(Context context, LinearLayout container) {
        container.removeAllViews();

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, UiHelper.dp(context, 18));

        ImageView icon = new ImageView(context);
        icon.setImageResource(R.drawable.ic_terminal);
        icon.setBackgroundResource(R.drawable.bg_circle_badge);
        icon.setPadding(UiHelper.dp(context, 10), UiHelper.dp(context, 10), UiHelper.dp(context, 10), UiHelper.dp(context, 10));
        header.addView(icon, new LinearLayout.LayoutParams(UiHelper.dp(context, 48), UiHelper.dp(context, 48)));

        LinearLayout headerText = new LinearLayout(context);
        headerText.setOrientation(LinearLayout.VERTICAL);
        headerText.setPadding(UiHelper.dp(context, 14), 0, 0, 0);

        TextView title = new TextView(context);
        title.setText(Localization.get("actions_title"));
        title.setTextSize(20);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        headerText.addView(title);

        TextView subTitle = new TextView(context);
        subTitle.setText(Localization.get("actions_subtitle"));
        subTitle.setTextSize(12);
        subTitle.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        headerText.addView(subTitle);

        header.addView(headerText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        container.addView(header);

        UiHelper.addSectionHeader(context, container, Localization.get("actions_sec_reboot"));
        LinearLayout cardReboot = UiHelper.createCard(context);
        cardReboot.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16));

        TextView tvRebootDesc = new TextView(context);
        tvRebootDesc.setText(Localization.get("actions_reboot_desc"));
        tvRebootDesc.setTextSize(13);
        tvRebootDesc.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        tvRebootDesc.setLineSpacing(0, 1.2f);
        cardReboot.addView(tvRebootDesc);

        Button btnReboot = new Button(context);
        btnReboot.setText(Localization.get("actions_reboot_btn"));
        btnReboot.setTextSize(14);
        btnReboot.setTypeface(null, android.graphics.Typeface.BOLD);
        btnReboot.setTextColor(context.getResources().getColor(R.color.accent_mint_dark, null));
        btnReboot.setBackgroundResource(R.drawable.bg_btn_primary);
        LinearLayout.LayoutParams btnLp1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(context, 46));
        btnLp1.topMargin = UiHelper.dp(context, 14);
        btnReboot.setLayoutParams(btnLp1);
        btnReboot.setOnClickListener(v -> {
            new AlertDialog.Builder(context)
                    .setTitle(Localization.get("actions_reboot_confirm_title"))
                    .setMessage(Localization.get("actions_reboot_confirm_msg"))
                    .setPositiveButton(Localization.get("actions_reboot_btn"), (dialog, which) -> SoftRebootExecutor.softReboot(context))
                    .setNegativeButton(Localization.get("btn_cancel"), null)
                    .show();
        });
        cardReboot.addView(btnReboot);
        container.addView(cardReboot);

        UiHelper.addSectionHeader(context, container, Localization.get("actions_sec_systemui"));
        LinearLayout cardSystemUI = UiHelper.createCard(context);
        cardSystemUI.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16));

        TextView tvSysDesc = new TextView(context);
        tvSysDesc.setText(Localization.get("actions_systemui_desc"));
        tvSysDesc.setTextSize(13);
        tvSysDesc.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        tvSysDesc.setLineSpacing(0, 1.2f);
        cardSystemUI.addView(tvSysDesc);

        Button btnSys = new Button(context);
        btnSys.setText(Localization.get("actions_systemui_btn"));
        btnSys.setTextSize(14);
        btnSys.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        btnSys.setBackgroundResource(R.drawable.bg_btn_secondary);
        LinearLayout.LayoutParams btnLp2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(context, 46));
        btnLp2.topMargin = UiHelper.dp(context, 14);
        btnSys.setLayoutParams(btnLp2);
        btnSys.setOnClickListener(v -> {
            SoftRebootExecutor.restartSystemUI(context);
            Toast.makeText(context, Localization.get("actions_systemui_toast"), Toast.LENGTH_SHORT).show();
        });
        cardSystemUI.addView(btnSys);
        container.addView(cardSystemUI);

        UiHelper.addSectionHeader(context, container, Localization.get("actions_sec_music"));
        LinearLayout cardMusic = UiHelper.createCard(context);
        cardMusic.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16));

        TextView tvMusicDesc = new TextView(context);
        tvMusicDesc.setText(Localization.get("actions_music_desc"));
        tvMusicDesc.setTextSize(13);
        tvMusicDesc.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        tvMusicDesc.setLineSpacing(0, 1.2f);
        cardMusic.addView(tvMusicDesc);

        Button btnMusic = new Button(context);
        btnMusic.setText(Localization.get("actions_music_btn"));
        btnMusic.setTextSize(14);
        btnMusic.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        btnMusic.setBackgroundResource(R.drawable.bg_btn_secondary);
        LinearLayout.LayoutParams btnLp3 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(context, 46));
        btnLp3.topMargin = UiHelper.dp(context, 14);
        btnMusic.setLayoutParams(btnLp3);
        btnMusic.setOnClickListener(v -> {
            SoftRebootExecutor.restartProcess("com.vivo.musicwidgetmix", context);
            Toast.makeText(context, Localization.get("actions_music_toast"), Toast.LENGTH_SHORT).show();
        });
        cardMusic.addView(btnMusic);
        container.addView(cardMusic);
    }
}
