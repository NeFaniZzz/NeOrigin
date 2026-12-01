package com.nefanizzz.neorigin.ui.screens;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.nefanizzz.neorigin.ModuleStatus;
import com.nefanizzz.neorigin.R;
import com.nefanizzz.neorigin.ui.UiHelper;

public class AboutScreen {

    public static void build(Context context, LinearLayout container) {
        container.removeAllViews();

        boolean isActive = ModuleStatus.isCoreActive(context);
        boolean isInstalled = ModuleStatus.isCoreInstalled(context);
        String coreVer = ModuleStatus.getCoreVersion(context);

        FrameLayout heroCard = new FrameLayout(context);
        heroCard.setClipToOutline(true);
        heroCard.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(android.view.View view, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), UiHelper.dp(context, 22));
            }
        });

        // Dark tech gradient background
        GradientDrawable heroBg = new GradientDrawable();
        heroBg.setShape(GradientDrawable.RECTANGLE);
        heroBg.setCornerRadius(UiHelper.dp(context, 22));
        heroBg.setColors(new int[]{Color.parseColor("#141A22"), Color.parseColor("#0C1015")});
        heroBg.setOrientation(GradientDrawable.Orientation.TL_BR);
        heroBg.setStroke(UiHelper.dp(context, 1), Color.parseColor("#263238"));
        heroCard.setBackground(heroBg);

        // Right side: NeOrigin "NO" Badge Emblem (Replacing anime mascot)
        ImageView noEmblemImg = new ImageView(context);
        noEmblemImg.setImageResource(R.drawable.ic_neorigin_badge);
        noEmblemImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
        noEmblemImg.setAdjustViewBounds(true);
        noEmblemImg.setAlpha(1.0f);

        FrameLayout.LayoutParams emblemLp = new FrameLayout.LayoutParams(
                UiHelper.dp(context, 130),
                UiHelper.dp(context, 130)
        );
        emblemLp.gravity = Gravity.CENTER_VERTICAL | Gravity.END;
        emblemLp.rightMargin = UiHelper.dp(context, 14);
        heroCard.addView(noEmblemImg, emblemLp);

        // Left side: Text & Info Content Container
        LinearLayout textContent = new LinearLayout(context);
        textContent.setOrientation(LinearLayout.VERTICAL);
        textContent.setPadding(
                UiHelper.dp(context, 22),
                UiHelper.dp(context, 22),
                UiHelper.dp(context, 140), // leave room for right emblem
                UiHelper.dp(context, 22)
        );

        // Title: NeOrigin
        TextView titleTv = new TextView(context);
        titleTv.setText("NeOrigin");
        titleTv.setTextSize(22);
        titleTv.setTextColor(Color.WHITE);
        titleTv.setTypeface(null, android.graphics.Typeface.BOLD);
        textContent.addView(titleTv);

        TextView versionTv = new TextView(context);
        String versionName = "0.6.6 beta";
        try {
            versionName = context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
        } catch (Throwable ignored) {}
        versionTv.setText(String.format(com.nefanizzz.neorigin.ui.Localization.get("about_version_format"), versionName));
        versionTv.setTextSize(13);
        versionTv.setTextColor(context.getResources().getColor(R.color.accent_mint, null));
        versionTv.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams verLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        verLp.topMargin = UiHelper.dp(context, 4);
        verLp.bottomMargin = UiHelper.dp(context, 8);
        textContent.addView(versionTv, verLp);

        // Subtitle: localized
        TextView subtitleTv = new TextView(context);
        subtitleTv.setText(com.nefanizzz.neorigin.ui.Localization.get("about_hero_subtitle"));
        subtitleTv.setTextSize(12);
        subtitleTv.setTextColor(Color.parseColor("#90A4AE"));
        textContent.addView(subtitleTv);

        FrameLayout.LayoutParams contentLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        contentLp.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
        heroCard.addView(textContent, contentLp);

        LinearLayout.LayoutParams heroCardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                UiHelper.dp(context, 205)
        );
        heroCardLp.bottomMargin = UiHelper.dp(context, 14);
        container.addView(heroCard, heroCardLp);

        UiHelper.addSectionHeader(context, container, com.nefanizzz.neorigin.ui.Localization.get("about_sec_info"));
        LinearLayout detailsCard = UiHelper.createCard(context);

        // Author
        createRow(context, detailsCard, com.nefanizzz.neorigin.ui.Localization.get("about_author_label"), "TG - NeFaniZzz", context.getResources().getColor(R.color.accent_mint, null), null);
        UiHelper.addDivider(context, detailsCard);

        // GitHub
        createRow(context, detailsCard, com.nefanizzz.neorigin.ui.Localization.get("about_github"), "github.com/NeFaniZzz/NeOrigin", context.getResources().getColor(R.color.text_secondary, null), () -> {
            openUrl(context, "https://github.com/NeFaniZzz/NeOrigin");
        });
        UiHelper.addDivider(context, detailsCard);

        // Telegram
        createRow(context, detailsCard, com.nefanizzz.neorigin.ui.Localization.get("about_telegram"), "t.me/NeOriginTool", context.getResources().getColor(R.color.text_secondary, null), () -> {
            openUrl(context, "https://t.me/NeOriginTool");
        });
        UiHelper.addDivider(context, detailsCard);

        // LSPosed module status
        String statusText;
        int statusColor;
        if (isActive) {
            statusText = com.nefanizzz.neorigin.ui.Localization.get("about_core_active_val", coreVer);
            statusColor = context.getResources().getColor(R.color.accent_mint, null);
        } else {
            statusText = com.nefanizzz.neorigin.ui.Localization.get("core_pending");
            statusColor = context.getResources().getColor(R.color.accent_amber, null);
        }
        createRow(context, detailsCard, com.nefanizzz.neorigin.ui.Localization.get("about_core_status"),
                statusText, statusColor, null);

        container.addView(detailsCard);
    }

    private static void createRow(Context context, LinearLayout parent, String label, String value, int valueColor, Runnable onClick) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 14), UiHelper.dp(context, 16), UiHelper.dp(context, 14));

        TextView tvLabel = new TextView(context);
        tvLabel.setText(label);
        tvLabel.setTextSize(14);
        tvLabel.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        tvLabel.setTypeface(null, android.graphics.Typeface.BOLD);
        row.addView(tvLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvValue = new TextView(context);
        tvValue.setText(value);
        tvValue.setTextSize(13);
        tvValue.setTextColor(valueColor);
        row.addView(tvValue);

        if (onClick != null) {
            row.setOnClickListener(v -> onClick.run());
            row.setBackgroundResource(android.R.drawable.list_selector_background);
        }

        parent.addView(row);
    }

    private static void openUrl(Context context, String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            context.startActivity(intent);
        } catch (Throwable t) {
            Toast.makeText(context, "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show();
        }
    }
}
