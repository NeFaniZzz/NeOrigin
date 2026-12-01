package com.nefanizzz.neorigin.ui.screens;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ImageDecoder;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.nefanizzz.neorigin.ConfigConstants;
import com.nefanizzz.neorigin.MainActivity;
import com.nefanizzz.neorigin.R;
import com.nefanizzz.neorigin.ui.Localization;
import com.nefanizzz.neorigin.ui.UiHelper;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;

public class AboutPhoneScreen {

    private static final int BANNER_W = 1248;
    private static final int BANNER_H = 824;

    private static Bitmap sSrcBitmap;
    private static ImageView sPreview;
    private static SeekBar sSbZoom;
    private static SeekBar sSbX;
    private static SeekBar sSbY;

    private static EditText sEditDevice;
    private static EditText sEditCpu;
    private static EditText sEditRam;
    private static EditText sEditStorage;
    private static EditText sEditBattery;
    private static EditText sEditChip;

    public static void build(MainActivity activity, LinearLayout container) {
        container.removeAllViews();

        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, UiHelper.dp(activity, 18));

        ImageView icon = new ImageView(activity);
        icon.setImageResource(R.drawable.ic_banner);
        icon.setBackgroundResource(R.drawable.bg_circle_badge);
        icon.setPadding(UiHelper.dp(activity, 10), UiHelper.dp(activity, 10), UiHelper.dp(activity, 10), UiHelper.dp(activity, 10));
        header.addView(icon, new LinearLayout.LayoutParams(UiHelper.dp(activity, 48), UiHelper.dp(activity, 48)));

        LinearLayout headerText = new LinearLayout(activity);
        headerText.setOrientation(LinearLayout.VERTICAL);
        headerText.setPadding(UiHelper.dp(activity, 14), 0, 0, 0);

        TextView title = new TextView(activity);
        title.setText(Localization.get("banner_title"));
        title.setTextSize(20);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(activity.getResources().getColor(R.color.text_primary, null));
        headerText.addView(title);

        TextView subTitle = new TextView(activity);
        subTitle.setText(Localization.get("banner_subtitle"));
        subTitle.setTextSize(12);
        subTitle.setTextColor(activity.getResources().getColor(R.color.text_secondary, null));
        headerText.addView(subTitle);

        header.addView(headerText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        container.addView(header);

        UiHelper.addSectionHeader(activity, container, Localization.get("banner_sec_banner"));
        LinearLayout bannerCard = UiHelper.createCard(activity);
        bannerCard.setPadding(UiHelper.dp(activity, 16), UiHelper.dp(activity, 16), UiHelper.dp(activity, 16), UiHelper.dp(activity, 16));

        Button btnPick = new Button(activity);
        btnPick.setText(Localization.get("banner_btn_pick"));
        btnPick.setTextSize(14);
        btnPick.setTextColor(0xFF000000);
        btnPick.setBackgroundResource(R.drawable.bg_btn_primary);
        btnPick.setOnClickListener(v -> activity.pickImage(uri -> onImageSelected(activity, uri)));
        bannerCard.addView(btnPick, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(activity, 46)));

        sPreview = new ImageView(activity);
        sPreview.setAdjustViewBounds(true);
        sPreview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        sPreview.setBackgroundColor(0xFF1E232B);
        sPreview.setMinimumHeight(UiHelper.dp(activity, 160));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = UiHelper.dp(activity, 14);
        plp.bottomMargin = UiHelper.dp(activity, 10);
        bannerCard.addView(sPreview, plp);

        bannerCard.addView(createLabel(activity, Localization.get("banner_label_zoom")));
        sSbZoom = createSeek(activity, 300, 0);
        bannerCard.addView(sSbZoom);

        bannerCard.addView(createLabel(activity, Localization.get("banner_label_x")));
        sSbX = createSeek(activity, 1000, 500);
        bannerCard.addView(sSbX);

        bannerCard.addView(createLabel(activity, Localization.get("banner_label_y")));
        sSbY = createSeek(activity, 1000, 500);
        bannerCard.addView(sSbY);

        container.addView(bannerCard);

        UiHelper.addSectionHeader(activity, container,
                Localization.get("banner_sec_specs") + " · " + Localization.get("not_working"));
        LinearLayout specsCard = UiHelper.createCard(activity);
        specsCard.setPadding(UiHelper.dp(activity, 16), UiHelper.dp(activity, 16), UiHelper.dp(activity, 16), UiHelper.dp(activity, 16));

        // 1. Device model / Name
        specsCard.addView(createLabel(activity, Localization.get("banner_label_device")));
        sEditDevice = createInput(activity, Build.MODEL);
        specsCard.addView(sEditDevice);

        // 2. Processor / CPU
        specsCard.addView(createLabel(activity, Localization.get("banner_label_cpu")));
        sEditCpu = createInput(activity, Localization.get("banner_hint_new_cpu"));
        specsCard.addView(sEditCpu);

        // 3. RAM
        specsCard.addView(createLabel(activity, Localization.get("banner_label_ram")));
        sEditRam = createInput(activity, Localization.get("banner_hint_new_ram"));
        specsCard.addView(sEditRam);

        // 4. Storage / ROM
        specsCard.addView(createLabel(activity, Localization.get("banner_label_storage")));
        sEditStorage = createInput(activity, Localization.get("banner_hint_new_storage"));
        specsCard.addView(sEditStorage);

        // 5. Battery
        specsCard.addView(createLabel(activity, Localization.get("banner_label_battery")));
        sEditBattery = createInput(activity, Localization.get("banner_hint_new_battery"));
        specsCard.addView(sEditBattery);

        // 6. Chip / Graphic Chip
        specsCard.addView(createLabel(activity, Localization.get("banner_label_chip")));
        sEditChip = createInput(activity, Localization.get("banner_hint_new_chip"));
        specsCard.addView(sEditChip);

        container.addView(specsCard);

        // Load existing saved banner & texts
        loadSavedData(activity);

        UiHelper.addSectionHeader(activity, container, Localization.get("banner_sec_actions"));
        LinearLayout actionsCard = UiHelper.createCard(activity);
        actionsCard.setPadding(UiHelper.dp(activity, 16), UiHelper.dp(activity, 16), UiHelper.dp(activity, 16), UiHelper.dp(activity, 16));

        Button btnSave = new Button(activity);
        btnSave.setText(Localization.get("banner_btn_save"));
        btnSave.setTextSize(14);
        btnSave.setTextColor(0xFF000000);
        btnSave.setBackgroundResource(R.drawable.bg_btn_primary);
        btnSave.setOnClickListener(v -> saveAll(activity));
        actionsCard.addView(btnSave, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(activity, 46)));

        Button btnReset = new Button(activity);
        btnReset.setText(Localization.get("banner_btn_reset"));
        btnReset.setTextSize(14);
        btnReset.setTextColor(activity.getResources().getColor(R.color.text_primary, null));
        btnReset.setBackgroundResource(R.drawable.bg_btn_secondary);
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(activity, 46));
        rLp.topMargin = UiHelper.dp(activity, 10);
        btnReset.setLayoutParams(rLp);
        btnReset.setOnClickListener(v -> resetAll(activity));
        actionsCard.addView(btnReset);

        container.addView(actionsCard);
    }

    private static TextView createLabel(Context context, String text) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextSize(12);
        tv.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        tv.setPadding(0, UiHelper.dp(context, 8), 0, UiHelper.dp(context, 4));
        return tv;
    }

    private static EditText createInput(Context context, String hint) {
        EditText et = new EditText(context);
        et.setHint(hint);
        et.setSingleLine(true);
        et.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        et.setHintTextColor(context.getResources().getColor(R.color.text_muted, null));
        et.setBackgroundResource(R.drawable.bg_input);
        et.setTextSize(13);
        et.setPadding(UiHelper.dp(context, 12), UiHelper.dp(context, 10), UiHelper.dp(context, 12), UiHelper.dp(context, 10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(context, 44));
        lp.bottomMargin = UiHelper.dp(context, 8);
        et.setLayoutParams(lp);
        return et;
    }

    private static SeekBar createSeek(Context context, int max, int progress) {
        SeekBar sb = new SeekBar(context);
        sb.setMax(max);
        sb.setProgress(progress);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean fromUser) { updatePreview(); }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        return sb;
    }

    private static void onImageSelected(Activity activity, Uri uri) {
        new Thread(() -> {
            try {
                Bitmap bmp;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.Source s = ImageDecoder.createSource(activity.getContentResolver(), uri);
                    bmp = ImageDecoder.decodeBitmap(s, (decoder, info, source) -> {
                        decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                        int w = info.getSize().getWidth();
                        int h = info.getSize().getHeight();
                        int sample = Math.max(1, Math.min(w / (BANNER_W * 2), h / (BANNER_H * 2)));
                        decoder.setTargetSampleSize(sample);
                    });
                } else {
                    bmp = BitmapFactory.decodeStream(activity.getContentResolver().openInputStream(uri));
                }

                activity.runOnUiThread(() -> {
                    sSrcBitmap = bmp;
                    sSbZoom.setProgress(0);
                    sSbX.setProgress(500);
                    sSbY.setProgress(500);
                    updatePreview();
                });
            } catch (Throwable t) {
                activity.runOnUiThread(() -> Toast.makeText(activity, "Ошибка: " + t.getMessage(), Toast.LENGTH_SHORT).show());
            }
        }).start();
    }

    private static void updatePreview() {
        if (sSrcBitmap == null || sPreview == null) return;
        Bitmap preview = renderBitmap(sPreview.getWidth() > 0 ? sPreview.getWidth() : BANNER_W / 2,
                sPreview.getHeight() > 0 ? sPreview.getHeight() : BANNER_H / 2);
        sPreview.setImageBitmap(preview);
    }

    private static Bitmap renderBitmap(int targetW, int targetH) {
        Bitmap out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);

        float baseScale = Math.max((float) targetW / sSrcBitmap.getWidth(), (float) targetH / sSrcBitmap.getHeight());
        float zoom = 1.0f + (sSbZoom != null ? sSbZoom.getProgress() : 0) / 100.0f;
        float scale = baseScale * zoom;

        float scaledW = sSrcBitmap.getWidth() * scale;
        float scaledH = sSrcBitmap.getHeight() * scale;

        float xOffsetRatio = (sSbX != null ? sSbX.getProgress() : 500) / 1000.0f;
        float yOffsetRatio = (sSbY != null ? sSbY.getProgress() : 500) / 1000.0f;

        float left = (targetW - scaledW) * xOffsetRatio;
        float top = (targetH - scaledH) * yOffsetRatio;

        Matrix m = new Matrix();
        m.postScale(scale, scale);
        m.postTranslate(left, top);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        c.drawBitmap(sSrcBitmap, m, p);
        return out;
    }

    private static void loadSavedData(Context context) {
        // Load texts
        try {
            File f = new File(context.getFilesDir(), ConfigConstants.FILE_BANNER_TEXTS);
            if (f.exists()) {
                BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
                String line;
                while ((line = r.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty() || line.startsWith("#")) continue;
                    String[] p = line.split("==", 2);
                    if (p.length < 2) continue;
                    String k = p[0].trim(), v = p[1].trim();

                    if ("device".equalsIgnoreCase(k) || k.startsWith("device_")) {
                        sEditDevice.setText(v);
                    } else if ("cpu".equalsIgnoreCase(k) || k.startsWith("cpu_")) {
                        sEditCpu.setText(v);
                    } else if ("ram".equalsIgnoreCase(k) || k.startsWith("ram_")) {
                        sEditRam.setText(v);
                    } else if ("storage".equalsIgnoreCase(k)) {
                        sEditStorage.setText(v);
                    } else if ("battery".equalsIgnoreCase(k)) {
                        sEditBattery.setText(v);
                    } else if ("chip".equalsIgnoreCase(k)) {
                        sEditChip.setText(v);
                    }
                }
                r.close();
            }
        } catch (Throwable ignored) {}

        // Load existing banner image
        try {
            File img = new File(context.getFilesDir(), ConfigConstants.FILE_BANNER);
            if (img.exists()) {
                Bitmap bmp = BitmapFactory.decodeFile(img.getAbsolutePath());
                if (bmp != null) {
                    sSrcBitmap = bmp;
                    sPreview.setImageBitmap(bmp);
                }
            }
        } catch (Throwable ignored) {}
    }

    private static void saveAll(Context context) {
        try {
            File dir = context.getFilesDir();

            // Save texts
            StringBuilder sb = new StringBuilder();
            if (sEditDevice != null && !TextUtils.isEmpty(sEditDevice.getText())) {
                String val = sEditDevice.getText().toString().trim();
                sb.append("device==").append(val).append("\n");
                sb.append(Build.MODEL).append("==").append(val).append("\n");
            }
            if (sEditCpu != null && !TextUtils.isEmpty(sEditCpu.getText())) {
                String val = sEditCpu.getText().toString().trim();
                sb.append("cpu==").append(val).append("\n");
                sb.append(Build.HARDWARE).append("==").append(val).append("\n");
                sb.append("Snapdragon® 8s Gen 3 Mobile Platform").append("==").append(val).append("\n");
                sb.append("Snapdragon 8s Gen 3").append("==").append(val).append("\n");
            }
            if (sEditRam != null && !TextUtils.isEmpty(sEditRam.getText())) {
                String val = sEditRam.getText().toString().trim();
                sb.append("ram==").append(val).append("\n");
            }
            if (sEditStorage != null && !TextUtils.isEmpty(sEditStorage.getText())) {
                String val = sEditStorage.getText().toString().trim();
                sb.append("storage==").append(val).append("\n");
            }
            if (sEditBattery != null && !TextUtils.isEmpty(sEditBattery.getText())) {
                String val = sEditBattery.getText().toString().trim();
                sb.append("battery==").append(val).append("\n");
            }
            if (sEditChip != null && !TextUtils.isEmpty(sEditChip.getText())) {
                String val = sEditChip.getText().toString().trim();
                sb.append("chip==").append(val).append("\n");
            }

            File fTexts = new File(dir, ConfigConstants.FILE_BANNER_TEXTS);
            try (FileOutputStream fos = new FileOutputStream(fTexts)) {
                fos.write(sb.toString().getBytes("UTF-8"));
            }

            // Save banner webp
            if (sSrcBitmap != null) {
                Bitmap out = renderBitmap(BANNER_W, BANNER_H);
                File tmp = new File(dir, "banner.tmp");
                File dst = new File(dir, ConfigConstants.FILE_BANNER);
                try (FileOutputStream fo = new FileOutputStream(tmp)) {
                    out.compress(Bitmap.CompressFormat.WEBP, 100, fo);
                    fo.getFD().sync();
                }
                if (!tmp.renameTo(dst)) {
                    throw new java.io.IOException("Rename banner failed");
                }
            }

            Toast.makeText(context, Localization.get("banner_toast_saved"), Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Toast.makeText(context, "Error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private static void resetAll(Context context) {
        new File(context.getFilesDir(), ConfigConstants.FILE_BANNER).delete();
        new File(context.getFilesDir(), ConfigConstants.FILE_BANNER_TEXTS).delete();
        sSrcBitmap = null;
        if (sPreview != null) sPreview.setImageDrawable(null);
        if (sEditDevice != null) sEditDevice.setText("");
        if (sEditCpu != null) sEditCpu.setText("");
        if (sEditRam != null) sEditRam.setText("");
        if (sEditStorage != null) sEditStorage.setText("");
        if (sEditBattery != null) sEditBattery.setText("");
        if (sEditChip != null) sEditChip.setText("");
        Toast.makeText(context, Localization.get("banner_toast_reset"), Toast.LENGTH_SHORT).show();
    }
}
