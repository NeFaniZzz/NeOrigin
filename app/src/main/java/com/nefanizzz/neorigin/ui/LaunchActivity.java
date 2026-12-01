package com.nefanizzz.neorigin.ui;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.widget.Toast;

public final class LaunchActivity extends Activity {

    private boolean requested = false;
    private boolean resumed = false;

    @Override
    public void onCreate(Bundle bundle) {
        super.onCreate(bundle);
    }

    @Override
    protected void onResume() {
        super.onResume();
        this.resumed = true;
        finishAndRemoveTask();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (!this.resumed || this.requested) {
            return;
        }
        this.requested = true;
        final Context appContext = getApplicationContext();
        try {
            Intent intent = new Intent("com.nefanizzz.neorigin.START_CTS")
                    .setPackage("com.android.systemui")
                    .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                    .putExtra("requested_at", SystemClock.uptimeMillis());

            appContext.sendOrderedBroadcast(intent, null, new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent i) {
                    if (getResultCode() != -1) {
                        // Also try fallback to legacy action
                        tryFallbackLegacy(appContext);
                    }
                }
            }, null, 0, "SystemUI is not connected. Check LSPosed scope and active modules.", null);
        } catch (Exception e) {
            Toast.makeText(appContext, "Could not trigger CTS: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void tryFallbackLegacy(Context appContext) {
        try {
            Intent legacyIntent = new Intent("io.github.origincts.START_CTS")
                    .setPackage("com.android.systemui")
                    .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                    .putExtra("requested_at", SystemClock.uptimeMillis());
            appContext.sendOrderedBroadcast(legacyIntent, null, new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    if (getResultCode() != -1) {
                        String resultData = getResultData();
                        if (resultData == null) resultData = "CTS is not ready.";
                        Toast.makeText(appContext, resultData, Toast.LENGTH_SHORT).show();
                    }
                }
            }, null, 0, "SystemUI is not connected. Check LSPosed scope.", null);
        } catch (Exception ignored) {}
    }
}
