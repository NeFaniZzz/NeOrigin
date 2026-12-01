package com.nefanizzz.neorigin.tiles;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.provider.Settings;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;

import com.nefanizzz.neorigin.ConfigConstants;
import com.nefanizzz.neorigin.ShellUtils;
import com.nefanizzz.neorigin.ui.Localization;

public class RefreshRateTileService extends TileService {

    public static final String PREF_TILE_ACTIVE = "tile_144hz_active";

    private static final String CMD_ENABLE_144 =
            "settings put system peak_refresh_rate 144.0; " +
            "settings put system min_refresh_rate 144.0; " +
            "settings put system user_refresh_rate 3; " +
            "settings put system vivo_screen_refresh_rate_mode 3; " +
            "settings put global vivo_screen_refresh_rate_mode 3; " +
            "settings put system gamecube_frame_interpolation 1:1:0:48:144; " +
            "settings put system nova_memc_status 1; " +
            "settings put global game_memc_request_touch_rate 180";

    private static final String CMD_DISABLE_144 =
            "settings put system peak_refresh_rate 144.0; " +
            "settings put system min_refresh_rate 60.0; " +
            "settings put system user_refresh_rate 0; " +
            "settings put system vivo_screen_refresh_rate_mode 0; " +
            "settings put global vivo_screen_refresh_rate_mode 0; " +
            "settings put system gamecube_frame_interpolation 0:-1:0:0:0; " +
            "settings put system nova_memc_status 0; " +
            "settings put global game_memc_request_touch_rate 60";

    @Override
    public void onStartListening() {
        super.onStartListening();
        Localization.init(this);
        Tile tile = getQsTile();
        if (tile == null) return;

        SharedPreferences prefs = getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE);
        boolean isActive = prefs.getBoolean(PREF_TILE_ACTIVE, false);
        applyTileUI(tile, isActive);
    }

    @Override
    public void onClick() {
        super.onClick();
        Localization.init(this);
        Tile tile = getQsTile();
        if (tile == null) return;

        SharedPreferences prefs = getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE);
        boolean isCurrentlyActive = prefs.getBoolean(PREF_TILE_ACTIVE, false);
        final boolean newState = !isCurrentlyActive;

        // 1. Immediately persist synchronously to disk and update UI
        prefs.edit().putBoolean(PREF_TILE_ACTIVE, newState).commit();
        applyTileUI(tile, newState);

        // 2. Execute root commands
        String cmd = newState ? CMD_ENABLE_144 : CMD_DISABLE_144;
        ShellUtils.runRootCommandAsync(cmd, (success, output) -> {
            getMainExecutor().execute(() -> {
                Toast.makeText(this, newState ? Localization.get("tile_on_toast") : Localization.get("tile_off_toast"), Toast.LENGTH_SHORT).show();
            });
        });
    }

    private void applyTileUI(Tile tile, boolean active) {
        tile.setState(active ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setLabel("144 Hz");
        try {
            tile.setIcon(android.graphics.drawable.Icon.createWithResource(this, com.nefanizzz.neorigin.R.drawable.ic_display_hz));
        } catch (Throwable ignored) {}
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.setSubtitle(active ? Localization.get("tile_sub_on") : Localization.get("tile_sub_off"));
        }
        tile.updateTile();
    }
}
