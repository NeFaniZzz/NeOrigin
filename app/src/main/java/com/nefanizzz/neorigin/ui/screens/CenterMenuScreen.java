package com.nefanizzz.neorigin.ui.screens;

import android.app.StatusBarManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.nefanizzz.neorigin.R;
import com.nefanizzz.neorigin.ShellUtils;
import com.nefanizzz.neorigin.tiles.RefreshRateTileService;
import com.nefanizzz.neorigin.ui.Localization;
import com.nefanizzz.neorigin.ui.UiHelper;

public class CenterMenuScreen {

    private static final String PREF_HZ_MODE = "centermenu_hz_mode"; // 144, 120, 60, 0
    private static final String PREF_TOUCH_RATE = "centermenu_touch_rate"; // 180, 300
    private static final String PREF_TOUCH_BOOST = "centermenu_touch_boost"; // ultra, normal

    public static void build(Context context, LinearLayout container, SharedPreferences prefs) {
        container.removeAllViews();

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, UiHelper.dp(context, 18));

        ImageView icon = new ImageView(context);
        icon.setImageResource(R.drawable.ic_center_menu);
        icon.setBackgroundResource(R.drawable.bg_circle_badge);
        icon.setPadding(UiHelper.dp(context, 10), UiHelper.dp(context, 10), UiHelper.dp(context, 10), UiHelper.dp(context, 10));
        header.addView(icon, new LinearLayout.LayoutParams(UiHelper.dp(context, 48), UiHelper.dp(context, 48)));

        LinearLayout headerText = new LinearLayout(context);
        headerText.setOrientation(LinearLayout.VERTICAL);
        headerText.setPadding(UiHelper.dp(context, 14), 0, 0, 0);

        TextView title = new TextView(context);
        title.setText(Localization.get("cm_title"));
        title.setTextSize(20);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        headerText.addView(title);

        TextView subTitle = new TextView(context);
        subTitle.setText(Localization.get("cm_subtitle"));
        subTitle.setTextSize(12);
        subTitle.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        headerText.addView(subTitle);

        header.addView(headerText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        container.addView(header);

        UiHelper.addSectionHeader(context, container, Localization.get("cm_qs_section"));
        LinearLayout tileCard = UiHelper.createCard(context);
        tileCard.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16));

        TextView tileTitle = new TextView(context);
        tileTitle.setText(Localization.get("cm_tile_title"));
        tileTitle.setTextSize(15);
        tileTitle.setTypeface(null, Typeface.BOLD);
        tileTitle.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        tileCard.addView(tileTitle);

        TextView tileDesc = new TextView(context);
        tileDesc.setText(Localization.get("cm_tile_desc"));
        tileDesc.setTextSize(12);
        tileDesc.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        tileDesc.setPadding(0, UiHelper.dp(context, 6), 0, UiHelper.dp(context, 14));
        tileCard.addView(tileDesc);

        Button btnAddTile = new Button(context);
        btnAddTile.setText(Localization.get("cm_tile_add_btn"));
        btnAddTile.setTextSize(14);
        btnAddTile.setTextColor(0xFF000000);
        btnAddTile.setBackgroundResource(R.drawable.bg_btn_primary);
        btnAddTile.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                StatusBarManager sbm = context.getSystemService(StatusBarManager.class);
                if (sbm != null) {
                    ComponentName comp = new ComponentName(context, RefreshRateTileService.class);
                    sbm.requestAddTileService(
                            comp,
                            "144 Hz",
                            Icon.createWithResource(context, R.drawable.ic_display_hz),
                            context.getMainExecutor(),
                            result -> {
                                if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED) {
                                    Toast.makeText(context, Localization.get("cm_tile_added"), Toast.LENGTH_SHORT).show();
                                } else if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) {
                                    Toast.makeText(context, Localization.get("cm_tile_exists"), Toast.LENGTH_SHORT).show();
                                }
                            }
                    );
                    return;
                }
            }
            new AlertDialog.Builder(context)
                    .setTitle("144 Hz")
                    .setMessage(Localization.get("cm_tile_desc"))
                    .setPositiveButton("OK", null)
                    .show();
        });
        tileCard.addView(btnAddTile, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(context, 46)));
        container.addView(tileCard);

        UiHelper.addSectionHeader(context, container, Localization.get("cm_hz_section"));
        LinearLayout hzCard = UiHelper.createCard(context);
        hzCard.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 14), UiHelper.dp(context, 16), UiHelper.dp(context, 14));

        RadioGroup rgHz = new RadioGroup(context);
        rgHz.setOrientation(RadioGroup.VERTICAL);
        rgHz.setSaveEnabled(false);

        String currentHz = prefs.getString(PREF_HZ_MODE, "144");
        RadioButton rb144 = createRadio(context, Localization.get("cm_hz_144"), "144");
        RadioButton rb120 = createRadio(context, Localization.get("cm_hz_120"), "120");
        RadioButton rb60 = createRadio(context, Localization.get("cm_hz_60"), "60");
        RadioButton rbReset = createRadio(context, Localization.get("cm_hz_reset"), "0");

        rgHz.addView(rb144);
        rgHz.addView(rb120);
        rgHz.addView(rb60);
        rgHz.addView(rbReset);

        rgHz.clearCheck();
        if ("120".equals(currentHz)) {
            rgHz.check(rb120.getId());
        } else if ("60".equals(currentHz)) {
            rgHz.check(rb60.getId());
        } else if ("0".equals(currentHz)) {
            rgHz.check(rbReset.getId());
        } else {
            rgHz.check(rb144.getId());
        }

        rgHz.setOnCheckedChangeListener((group, checkedId) -> {
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child instanceof RadioButton) {
                    ((RadioButton) child).setChecked(child.getId() == checkedId);
                }
            }
            RadioButton checked = group.findViewById(checkedId);
            if (checked != null && checked.getTag() != null) {
                prefs.edit().putString(PREF_HZ_MODE, checked.getTag().toString()).apply();
            }
        });
        hzCard.addView(rgHz);
        container.addView(hzCard);

        UiHelper.addSectionHeader(context, container, Localization.get("cm_touch_section"));
        LinearLayout touchCard = UiHelper.createCard(context);
        touchCard.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 14), UiHelper.dp(context, 16), UiHelper.dp(context, 14));

        RadioGroup rgTouch = new RadioGroup(context);
        rgTouch.setOrientation(RadioGroup.VERTICAL);
        rgTouch.setSaveEnabled(false);

        String currentTouch = prefs.getString(PREF_TOUCH_RATE, "180");
        RadioButton rbTouch180 = createRadio(context, Localization.get("cm_touch_180"), "180");
        RadioButton rbTouch300 = createRadio(context, Localization.get("cm_touch_300"), "300");

        rgTouch.addView(rbTouch180);
        rgTouch.addView(rbTouch300);

        rgTouch.clearCheck();
        if ("300".equals(currentTouch)) {
            rgTouch.check(rbTouch300.getId());
        } else {
            rgTouch.check(rbTouch180.getId());
        }

        rgTouch.setOnCheckedChangeListener((group, checkedId) -> {
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child instanceof RadioButton) {
                    ((RadioButton) child).setChecked(child.getId() == checkedId);
                }
            }
            RadioButton checked = group.findViewById(checkedId);
            if (checked != null && checked.getTag() != null) {
                prefs.edit().putString(PREF_TOUCH_RATE, checked.getTag().toString()).apply();
            }
        });
        touchCard.addView(rgTouch);
        container.addView(touchCard);

        UiHelper.addSectionHeader(context, container, Localization.get("cm_boost_section"));
        LinearLayout boostCard = UiHelper.createCard(context);
        boostCard.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 14), UiHelper.dp(context, 16), UiHelper.dp(context, 14));

        RadioGroup rgBoost = new RadioGroup(context);
        rgBoost.setOrientation(RadioGroup.VERTICAL);
        rgBoost.setSaveEnabled(false);

        String currentBoost = prefs.getString(PREF_TOUCH_BOOST, "ultra");
        RadioButton rbBoostUltra = createRadio(context, Localization.get("cm_boost_ultra"), "ultra");
        RadioButton rbBoostNorm = createRadio(context, Localization.get("cm_boost_norm"), "normal");

        rgBoost.addView(rbBoostUltra);
        rgBoost.addView(rbBoostNorm);

        rgBoost.clearCheck();
        if ("normal".equals(currentBoost)) {
            rgBoost.check(rbBoostNorm.getId());
        } else {
            rgBoost.check(rbBoostUltra.getId());
        }

        rgBoost.setOnCheckedChangeListener((group, checkedId) -> {
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child instanceof RadioButton) {
                    ((RadioButton) child).setChecked(child.getId() == checkedId);
                }
            }
            RadioButton checked = group.findViewById(checkedId);
            if (checked != null && checked.getTag() != null) {
                prefs.edit().putString(PREF_TOUCH_BOOST, checked.getTag().toString()).apply();
            }
        });
        boostCard.addView(rgBoost);
        container.addView(boostCard);

        UiHelper.addSectionHeader(context, container, Localization.get("cm_actions_section"));
        LinearLayout actionsCard = UiHelper.createCard(context);
        actionsCard.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16));

        Button btnApply = new Button(context);
        btnApply.setText(Localization.get("cm_apply_btn"));
        btnApply.setTextSize(14);
        btnApply.setTextColor(0xFF000000);
        btnApply.setBackgroundResource(R.drawable.bg_btn_primary);
        btnApply.setOnClickListener(v -> applySettings(context, prefs));
        actionsCard.addView(btnApply, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(context, 46)));

        Button btnResetAll = new Button(context);
        btnResetAll.setText(Localization.get("cm_reset_btn"));
        btnResetAll.setTextSize(14);
        btnResetAll.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        btnResetAll.setBackgroundResource(R.drawable.bg_btn_secondary);
        LinearLayout.LayoutParams resetLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(context, 46));
        resetLp.topMargin = UiHelper.dp(context, 10);
        btnResetAll.setLayoutParams(resetLp);
        btnResetAll.setOnClickListener(v -> resetSettings(context, prefs));
        actionsCard.addView(btnResetAll);

        container.addView(actionsCard);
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

    private static void applySettings(Context context, SharedPreferences prefs) {
        String hz = prefs.getString(PREF_HZ_MODE, "144");
        String touch = prefs.getString(PREF_TOUCH_RATE, "180");
        String boost = prefs.getString(PREF_TOUCH_BOOST, "ultra");

        // Sync QS Tile state
        prefs.edit().putBoolean(RefreshRateTileService.PREF_TILE_ACTIVE, "144".equals(hz)).commit();

        StringBuilder cmd = new StringBuilder();

        if ("144".equals(hz)) {
            cmd.append("settings put system peak_refresh_rate 144.0; ");
            cmd.append("settings put system min_refresh_rate 144.0; ");
            cmd.append("settings put system user_refresh_rate 3; ");
            cmd.append("settings put system vivo_screen_refresh_rate_mode 3; ");
            cmd.append("settings put global vivo_screen_refresh_rate_mode 3; ");
            cmd.append("settings put system gamecube_frame_interpolation 1:1:0:48:144; ");
            cmd.append("settings put system nova_memc_status 1; ");
            cmd.append("settings put global game_memc_request_touch_rate ").append(touch).append("; ");
        } else if ("120".equals(hz)) {
            cmd.append("settings put system peak_refresh_rate 120.0; ");
            cmd.append("settings put system min_refresh_rate 120.0; ");
            cmd.append("settings put system user_refresh_rate 2; ");
            cmd.append("settings put system vivo_screen_refresh_rate_mode 2; ");
            cmd.append("settings put global vivo_screen_refresh_rate_mode 2; ");
            cmd.append("settings put system gamecube_frame_interpolation 1:1:0:30:120; ");
            cmd.append("settings put system nova_memc_status 1; ");
            cmd.append("settings put global game_memc_request_touch_rate ").append(touch).append("; ");
        } else if ("60".equals(hz)) {
            cmd.append("settings put system peak_refresh_rate 60.0; ");
            cmd.append("settings put system min_refresh_rate 60.0; ");
            cmd.append("settings put system user_refresh_rate 1; ");
            cmd.append("settings put system vivo_screen_refresh_rate_mode 1; ");
            cmd.append("settings put global vivo_screen_refresh_rate_mode 1; ");
            cmd.append("settings put system gamecube_frame_interpolation 0:-1:0:0:0; ");
            cmd.append("settings put system nova_memc_status 0; ");
            cmd.append("settings put global game_memc_request_touch_rate 60; ");
        } else {
            // Auto / Default
            cmd.append("settings put system peak_refresh_rate 144.0; ");
            cmd.append("settings put system min_refresh_rate 60.0; ");
            cmd.append("settings put system user_refresh_rate 0; ");
            cmd.append("settings put system vivo_screen_refresh_rate_mode 0; ");
            cmd.append("settings put global vivo_screen_refresh_rate_mode 0; ");
            cmd.append("settings put system gamecube_frame_interpolation 0:-1:0:0:0; ");
            cmd.append("settings put system nova_memc_status 0; ");
            cmd.append("settings put global game_memc_request_touch_rate 60; ");
        }

        if ("ultra".equals(boost)) {
            cmd.append("settings put system game_touch_control_profile 1,7,7,7");
        } else {
            cmd.append("settings put system game_touch_control_profile 0,3,3,3");
        }

        ShellUtils.runRootCommandAsync(cmd.toString(), (success, output) -> {
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                if (success) {
                    Toast.makeText(context, Localization.get("cm_applied_toast"), Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(context, Localization.get("cm_err_root"), Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    private static void resetSettings(Context context, SharedPreferences prefs) {
        prefs.edit()
                .putString(PREF_HZ_MODE, "0")
                .putString(PREF_TOUCH_RATE, "180")
                .putString(PREF_TOUCH_BOOST, "normal")
                .putBoolean(RefreshRateTileService.PREF_TILE_ACTIVE, false)
                .commit();

        String cmd = "settings put system peak_refresh_rate 144.0; " +
                     "settings put system min_refresh_rate 60.0; " +
                     "settings put system user_refresh_rate 0; " +
                     "settings put system vivo_screen_refresh_rate_mode 0; " +
                     "settings put global vivo_screen_refresh_rate_mode 0; " +
                     "settings put system gamecube_frame_interpolation 0:-1:0:0:0; " +
                     "settings put system nova_memc_status 0; " +
                     "settings put global game_memc_request_touch_rate 60; " +
                     "settings put system game_touch_control_profile 0,3,3,3";

        ShellUtils.runRootCommandAsync(cmd, (success, output) -> {
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                Toast.makeText(context, Localization.get("cm_reset_toast"), Toast.LENGTH_SHORT).show();
                // Rebuild UI
                if (context instanceof android.app.Activity) {
                    LinearLayout parent = ((android.app.Activity) context).findViewById(R.id.container_center_detail);
                    if (parent != null) {
                        build(context, parent, prefs);
                    }
                }
            });
        });
    }
}
