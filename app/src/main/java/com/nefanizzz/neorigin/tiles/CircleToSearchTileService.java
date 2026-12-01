package com.nefanizzz.neorigin.tiles;

import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import com.nefanizzz.neorigin.ui.LaunchActivity;
import com.nefanizzz.neorigin.ui.Localization;

public final class CircleToSearchTileService extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        Localization.init(this);
        Tile tile = getQsTile();
        if (tile != null) {
            tile.setState(Tile.STATE_INACTIVE);
            tile.setLabel(Localization.get("cts_tile_label"));
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.setSubtitle(Localization.get("cts_tile_subtitle"));
            }
            tile.updateTile();
        }
    }

    @Override
    public void onClick() {
        super.onClick();
        unlockAndRun(() -> {
            Intent intent = new Intent(this, LaunchActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                flags |= PendingIntent.FLAG_IMMUTABLE;
            }
            PendingIntent pendingIntent = PendingIntent.getActivity(this, 0, intent, flags);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startActivityAndCollapse(pendingIntent);
            } else {
                startActivityAndCollapse(intent);
            }
        });
    }
}
