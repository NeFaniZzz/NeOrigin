package com.nefanizzz.neorigin.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.nefanizzz.neorigin.R;

public class UiHelper {

    public static int dp(Context context, float value) {
        float density = context.getResources().getDisplayMetrics().density;
        return (int) (value * density + 0.5f);
    }

    public static LinearLayout createCard(Context context) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(context, 14));
        card.setLayoutParams(lp);
        return card;
    }

    public static LinearLayout createInsetCard(Context context) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card_inset);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        card.setLayoutParams(lp);
        return card;
    }

    public static void addSectionHeader(Context context, LinearLayout parent, String text) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextSize(12);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        tv.setLetterSpacing(0.04f);
        tv.setPadding(dp(context, 4), dp(context, 10), 0, dp(context, 6));
        parent.addView(tv);
    }

    public static void addDivider(Context context, LinearLayout parent) {
        View divider = new View(context);
        divider.setBackgroundColor(context.getResources().getColor(R.color.divider_color, null));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 1));
        lp.setMargins(dp(context, 16), 0, dp(context, 16), 0);
        parent.addView(divider, lp);
    }

    public static android.widget.CompoundButton createSwitchRow(Context context, LinearLayout card, String title, String subTitle,
                                         boolean initialChecked, CompoundButton.OnCheckedChangeListener listener) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(context, 16), dp(context, 13), dp(context, 16), dp(context, 13));

        LinearLayout textLayout = new LinearLayout(context);
        textLayout.setOrientation(LinearLayout.VERTICAL);

        TextView tvTitle = new TextView(context);
        tvTitle.setText(title);
        tvTitle.setTextSize(15);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        textLayout.addView(tvTitle);

        if (subTitle != null && !subTitle.isEmpty()) {
            TextView tvSub = new TextView(context);
            tvSub.setText(subTitle);
            tvSub.setTextSize(12);
            tvSub.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
            tvSub.setPadding(0, dp(context, 2), 0, 0);
            textLayout.addView(tvSub);
        }

        row.addView(textLayout, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        com.google.android.material.materialswitch.MaterialSwitch sw =
                new com.google.android.material.materialswitch.MaterialSwitch(context);
        sw.setChecked(initialChecked);
        if (listener != null) {
            sw.setOnCheckedChangeListener(listener);
        }
        row.addView(sw);

        card.addView(row);
        return sw;
    }

    /**
     * Material module card: rounded MaterialCardView with icon, title, description and either a
     * MaterialSwitch (modules list) or a chevron (navigation). Single source of truth for the
     * repeated module rows that used to be hand-duplicated in XML.
     */
    public static com.google.android.material.card.MaterialCardView createModuleCard(
            Context context, int iconRes, String title, String desc,
            boolean showSwitch, boolean switchChecked, boolean switchEnabled,
            View.OnClickListener onRowClick, CompoundButton.OnCheckedChangeListener onSwitchChange) {

        com.google.android.material.card.MaterialCardView card =
                new com.google.android.material.card.MaterialCardView(context);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, 0, 0, dp(context, 10));
        card.setLayoutParams(clp);
        card.setRadius(dp(context, 18));
        card.setCardElevation(0f);
        card.setStrokeWidth(dp(context, 1));
        card.setStrokeColor(context.getResources().getColor(R.color.card_stroke, null));
        card.setCardBackgroundColor(context.getResources().getColor(R.color.bg_surface_card, null));
        if (onRowClick != null) {
            card.setClickable(true);
            card.setFocusable(true);
            card.setRippleColor(context.getResources().getColorStateList(R.color.accent_mint_ripple, null));
            card.setOnClickListener(onRowClick);
        }

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(context, 16), dp(context, 16), dp(context, 16), dp(context, 16));

        android.widget.ImageView iv = new android.widget.ImageView(context);
        iv.setImageResource(iconRes);
        iv.setColorFilter(context.getResources().getColor(R.color.text_primary, null));
        row.addView(iv, new LinearLayout.LayoutParams(dp(context, 24), dp(context, 24)));

        LinearLayout textLayout = new LinearLayout(context);
        textLayout.setOrientation(LinearLayout.VERTICAL);
        textLayout.setPadding(dp(context, 14), 0, dp(context, 10), 0);

        TextView tvTitle = new TextView(context);
        tvTitle.setText(title);
        tvTitle.setTextSize(15);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        textLayout.addView(tvTitle);

        if (desc != null && !desc.isEmpty()) {
            TextView tvDesc = new TextView(context);
            tvDesc.setText(desc);
            tvDesc.setTextSize(12);
            tvDesc.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
            tvDesc.setPadding(0, dp(context, 2), 0, 0);
            textLayout.addView(tvDesc);
        }

        row.addView(textLayout, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (showSwitch) {
            com.google.android.material.materialswitch.MaterialSwitch sw =
                    new com.google.android.material.materialswitch.MaterialSwitch(context);
            sw.setChecked(switchChecked);
            sw.setEnabled(switchEnabled);
            if (onSwitchChange != null) {
                sw.setOnCheckedChangeListener(onSwitchChange);
            }
            row.addView(sw);
        } else {
            TextView chevron = new TextView(context);
            chevron.setText("›");
            chevron.setTextSize(22);
            chevron.setTypeface(Typeface.DEFAULT_BOLD);
            chevron.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
            row.addView(chevron);
        }

        card.addView(row);
        return card;
    }

    public static LinearLayout createCategoryRow(Context context, LinearLayout parentCard, String iconEmoji,
                                                  String title, String subTitle, View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(context, 16), dp(context, 14), dp(context, 16), dp(context, 14));
        row.setBackgroundResource(R.drawable.bg_drawer_item);
        row.setClickable(true);
        row.setFocusable(true);

        if (iconEmoji != null && !iconEmoji.isEmpty()) {
            TextView tvEmoji = new TextView(context);
            tvEmoji.setText(iconEmoji);
            tvEmoji.setTextSize(20);
            tvEmoji.setGravity(Gravity.CENTER);
            row.addView(tvEmoji, new LinearLayout.LayoutParams(dp(context, 34), dp(context, 34)));
        }

        LinearLayout textLayout = new LinearLayout(context);
        textLayout.setOrientation(LinearLayout.VERTICAL);
        textLayout.setPadding(dp(context, 10), 0, 0, 0);

        TextView tvTitle = new TextView(context);
        tvTitle.setText(title);
        tvTitle.setTextSize(15);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        textLayout.addView(tvTitle);

        if (subTitle != null && !subTitle.isEmpty()) {
            TextView tvSub = new TextView(context);
            tvSub.setText(subTitle);
            tvSub.setTextSize(12);
            tvSub.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
            tvSub.setPadding(0, dp(context, 2), 0, 0);
            textLayout.addView(tvSub);
        }

        row.addView(textLayout, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvArrow = new TextView(context);
        tvArrow.setText("›");
        tvArrow.setTextSize(22);
        tvArrow.setTypeface(Typeface.DEFAULT_BOLD);
        tvArrow.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        row.addView(tvArrow);

        if (onClick != null) {
            row.setOnClickListener(onClick);
        }

        parentCard.addView(row);
        return row;
    }

    public static LinearLayout createCategoryRow(Context context, LinearLayout parentCard, int iconRes,
                                                  String title, String subTitle, View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(context, 16), dp(context, 14), dp(context, 16), dp(context, 14));
        row.setBackgroundResource(R.drawable.bg_drawer_item);
        row.setClickable(true);
        row.setFocusable(true);

        if (iconRes != 0) {
            android.widget.ImageView iv = new android.widget.ImageView(context);
            iv.setImageResource(iconRes);
            iv.setColorFilter(context.getResources().getColor(R.color.text_primary, null));
            iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(context, 24), dp(context, 24));
            LinearLayout iconWrap = new LinearLayout(context);
            iconWrap.setGravity(Gravity.CENTER);
            iconWrap.addView(iv, ilp);
            row.addView(iconWrap, new LinearLayout.LayoutParams(dp(context, 34), dp(context, 34)));
        }

        LinearLayout textLayout = new LinearLayout(context);
        textLayout.setOrientation(LinearLayout.VERTICAL);
        textLayout.setPadding(dp(context, 10), 0, 0, 0);

        TextView tvTitle = new TextView(context);
        tvTitle.setText(title);
        tvTitle.setTextSize(15);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        textLayout.addView(tvTitle);

        if (subTitle != null && !subTitle.isEmpty()) {
            TextView tvSub = new TextView(context);
            tvSub.setText(subTitle);
            tvSub.setTextSize(12);
            tvSub.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
            tvSub.setPadding(0, dp(context, 2), 0, 0);
            textLayout.addView(tvSub);
        }

        row.addView(textLayout, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvArrow = new TextView(context);
        tvArrow.setText("›");
        tvArrow.setTextSize(22);
        tvArrow.setTypeface(Typeface.DEFAULT_BOLD);
        tvArrow.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        row.addView(tvArrow);

        if (onClick != null) {
            row.setOnClickListener(onClick);
        }

        parentCard.addView(row);
        return row;
    }

    public static LinearLayout createSelectableRow(Context context, LinearLayout parentCard, String title,
                                                    String subTitle, boolean isSelected, View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(context, 16), dp(context, 14), dp(context, 16), dp(context, 14));
        row.setBackgroundResource(R.drawable.bg_drawer_item);
        row.setClickable(true);
        row.setFocusable(true);

        LinearLayout textLayout = new LinearLayout(context);
        textLayout.setOrientation(LinearLayout.VERTICAL);

        TextView tvTitle = new TextView(context);
        tvTitle.setText(title);
        tvTitle.setTextSize(15);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setTextColor(isSelected ? context.getResources().getColor(R.color.accent_mint, null)
                                        : context.getResources().getColor(R.color.text_primary, null));
        textLayout.addView(tvTitle);

        if (subTitle != null && !subTitle.isEmpty()) {
            TextView tvSub = new TextView(context);
            tvSub.setText(subTitle);
            tvSub.setTextSize(12);
            tvSub.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
            tvSub.setPadding(0, dp(context, 2), 0, 0);
            textLayout.addView(tvSub);
        }

        row.addView(textLayout, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (isSelected) {
            TextView tvCheck = new TextView(context);
            tvCheck.setText("✓");
            tvCheck.setTextSize(18);
            tvCheck.setTypeface(Typeface.DEFAULT_BOLD);
            tvCheck.setTextColor(context.getResources().getColor(R.color.accent_mint, null));
            row.addView(tvCheck);
        }

        if (onClick != null) {
            row.setOnClickListener(onClick);
        }

        parentCard.addView(row);
        return row;
    }

    public static LinearLayout createBackButton(Context context, String label, Runnable onClick) {
        LinearLayout btn = new LinearLayout(context);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER_VERTICAL);
        btn.setPadding(0, 0, 0, dp(context, 14));
        btn.setClickable(true);
        btn.setFocusable(true);

        TextView tvArrow = new TextView(context);
        tvArrow.setText("‹");
        tvArrow.setTextSize(24);
        tvArrow.setTypeface(Typeface.DEFAULT_BOLD);
        tvArrow.setTextColor(context.getResources().getColor(R.color.accent_mint, null));
        btn.addView(tvArrow);

        TextView tv = new TextView(context);
        tv.setText(" " + label);
        tv.setTextSize(15);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(context.getResources().getColor(R.color.accent_mint, null));
        btn.addView(tv);

        if (onClick != null) {
            btn.setOnClickListener(v -> onClick.run());
        }
        return btn;
    }

    public interface OnSliderChangeListener {
        void onProgressChanged(int value);
    }

    public static void createSliderRow(Context context, LinearLayout card, String title, String subTitle,
                                        int value, int min, int max, String unit, OnSliderChangeListener listener) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(context, 16), dp(context, 12), dp(context, 16), dp(context, 12));

        LinearLayout topLayout = new LinearLayout(context);
        topLayout.setOrientation(LinearLayout.HORIZONTAL);
        topLayout.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout textLayout = new LinearLayout(context);
        textLayout.setOrientation(LinearLayout.VERTICAL);

        TextView tvTitle = new TextView(context);
        tvTitle.setText(title);
        tvTitle.setTextSize(15);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        textLayout.addView(tvTitle);

        if (subTitle != null && !subTitle.isEmpty()) {
            TextView tvSub = new TextView(context);
            tvSub.setText(subTitle);
            tvSub.setTextSize(12);
            tvSub.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
            tvSub.setPadding(0, dp(context, 2), 0, 0);
            textLayout.addView(tvSub);
        }

        topLayout.addView(textLayout, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvVal = new TextView(context);
        tvVal.setText(value + unit);
        tvVal.setTextSize(14);
        tvVal.setTypeface(Typeface.DEFAULT_BOLD);
        tvVal.setTextColor(context.getResources().getColor(R.color.accent_mint, null));
        topLayout.addView(tvVal);

        row.addView(topLayout);

        com.google.android.material.slider.Slider slider = new com.google.android.material.slider.Slider(context);
        slider.setValueFrom(min);
        slider.setValueTo(max);
        slider.setStepSize(1f);
        int clamped = Math.max(min, Math.min(max, value));
        slider.setValue(clamped);
        slider.setPadding(dp(context, 4), dp(context, 8), dp(context, 4), dp(context, 4));

        slider.addOnChangeListener((s, val, fromUser) -> {
            int actual = Math.round(val);
            tvVal.setText(actual + unit);
            if (fromUser && listener != null) {
                listener.onProgressChanged(actual);
            }
        });

        row.addView(slider);
        card.addView(row);
    }
}
