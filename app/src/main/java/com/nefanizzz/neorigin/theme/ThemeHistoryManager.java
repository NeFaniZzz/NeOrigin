package com.nefanizzz.neorigin.theme;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Manages saved themes history so users can quickly re-apply or delete them.
 */
public class ThemeHistoryManager {

    private static final String TAG = "ThemeHistory";
    private static final String HISTORY_DIR = "theme_history";
    private static final String HISTORY_JSON = "history.json";

    public static class HistoryItem {
        public String id;
        public String title;
        public String author;
        public String version;
        public String description;
        public String previewFileName;
        public String themeFileName;
        public long timestamp;
        public Bitmap cachedPreview;
        public boolean hasIcons = true;
        public boolean hasWallpaper = true;
        public boolean hasLockscreen = true;
        public boolean hasSystemUi = true;
        public boolean hasFont = true;

        public File getThemeFile(Context context) {
            File dir = new File(context.getFilesDir(), HISTORY_DIR);
            return new File(dir, themeFileName != null ? themeFileName : "");
        }

        public File getPreviewFile(Context context) {
            File dir = new File(context.getFilesDir(), HISTORY_DIR);
            return new File(dir, previewFileName != null ? previewFileName : "");
        }
    }

    public static synchronized List<HistoryItem> getHistory(Context context) {
        List<HistoryItem> list = new ArrayList<>();
        if (context == null) return list;
        File dir = new File(context.getFilesDir(), HISTORY_DIR);
        File jsonFile = new File(dir, HISTORY_JSON);
        if (!jsonFile.exists()) {
            return list;
        }

        try (FileInputStream fis = new FileInputStream(jsonFile)) {
            byte[] b = new byte[(int) jsonFile.length()];
            fis.read(b);
            String jsonStr = new String(b, StandardCharsets.UTF_8);
            JSONArray arr = new JSONArray(jsonStr);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                HistoryItem item = new HistoryItem();
                item.id = obj.optString("id");
                item.title = obj.optString("title", "Unknown Theme");
                item.author = obj.optString("author", "Unknown");
                item.version = obj.optString("version", "1.0");
                item.description = obj.optString("description", "");
                item.previewFileName = obj.optString("previewFileName");
                item.themeFileName = obj.optString("themeFileName");
                item.timestamp = obj.optLong("timestamp");
                item.hasIcons = obj.optBoolean("hasIcons", true);
                item.hasWallpaper = obj.optBoolean("hasWallpaper", true);
                item.hasLockscreen = obj.optBoolean("hasLockscreen", true);
                item.hasSystemUi = obj.optBoolean("hasSystemUi", true);
                item.hasFont = obj.optBoolean("hasFont", true);

                File previewFile = item.getPreviewFile(context);
                if (previewFile.exists()) {
                    try {
                        item.cachedPreview = BitmapFactory.decodeFile(previewFile.getAbsolutePath());
                    } catch (Throwable ignored) {}
                }

                if (item.getThemeFile(context).exists()) {
                    list.add(item);
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "Failed reading theme history", t);
        }
        return list;
    }

    public static synchronized HistoryItem saveThemeToHistory(Context context, ThemeInstaller.ThemeInfo info, File sourceFile) {
        if (context == null || info == null || sourceFile == null || !sourceFile.exists()) return null;
        File dir = new File(context.getFilesDir(), HISTORY_DIR);
        dir.mkdirs();

        String id = String.valueOf(System.currentTimeMillis());
        String themeFileName = "theme_" + id + ".itz";
        String previewFileName = "preview_" + id + ".jpg";

        File destThemeFile = new File(dir, themeFileName);
        File destPreviewFile = new File(dir, previewFileName);

        try {
            copyFile(sourceFile, destThemeFile);
            if (info.previewBitmap != null) {
                try (FileOutputStream fos = new FileOutputStream(destPreviewFile)) {
                    info.previewBitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos);
                }
            }

            List<HistoryItem> current = getHistory(context);
            // If already exists with same title, delete old copy
            for (int i = 0; i < current.size(); i++) {
                HistoryItem h = current.get(i);
                if (h.title != null && h.title.equals(info.title)) {
                    h.getThemeFile(context).delete();
                    h.getPreviewFile(context).delete();
                    current.remove(i);
                    break;
                }
            }

            HistoryItem item = new HistoryItem();
            item.id = id;
            item.title = info.title;
            item.author = info.author;
            item.version = info.version;
            item.description = info.description;
            item.previewFileName = previewFileName;
            item.themeFileName = themeFileName;
            item.timestamp = System.currentTimeMillis();
            item.cachedPreview = info.previewBitmap;
            item.hasIcons = info.hasIcons;
            item.hasWallpaper = info.hasWallpaper;
            item.hasLockscreen = info.hasLockscreen;
            item.hasSystemUi = info.hasSystemUi;
            item.hasFont = info.hasFont;

            current.add(0, item);
            writeHistoryList(context, current);
            return item;
        } catch (Throwable t) {
            Log.e(TAG, "Failed saving theme to history", t);
            return null;
        }
    }

    public static synchronized boolean removeThemeFromHistory(Context context, String id) {
        if (context == null || id == null) return false;
        List<HistoryItem> current = getHistory(context);
        boolean removed = false;
        for (int i = 0; i < current.size(); i++) {
            HistoryItem h = current.get(i);
            if (h.id != null && h.id.equals(id)) {
                h.getThemeFile(context).delete();
                h.getPreviewFile(context).delete();
                current.remove(i);
                removed = true;
                break;
            }
        }
        if (removed) {
            writeHistoryList(context, current);
        }
        return removed;
    }

    private static void writeHistoryList(Context context, List<HistoryItem> list) {
        File dir = new File(context.getFilesDir(), HISTORY_DIR);
        dir.mkdirs();
        File jsonFile = new File(dir, HISTORY_JSON);
        try {
            JSONArray arr = new JSONArray();
            for (HistoryItem item : list) {
                JSONObject obj = new JSONObject();
                obj.put("id", item.id);
                obj.put("title", item.title);
                obj.put("author", item.author);
                obj.put("version", item.version);
                obj.put("description", item.description);
                obj.put("previewFileName", item.previewFileName);
                obj.put("themeFileName", item.themeFileName);
                obj.put("timestamp", item.timestamp);
                obj.put("hasIcons", item.hasIcons);
                obj.put("hasWallpaper", item.hasWallpaper);
                obj.put("hasLockscreen", item.hasLockscreen);
                obj.put("hasSystemUi", item.hasSystemUi);
                obj.put("hasFont", item.hasFont);
                arr.put(obj);
            }
            try (FileOutputStream fos = new FileOutputStream(jsonFile)) {
                fos.write(arr.toString(2).getBytes(StandardCharsets.UTF_8));
            }
        } catch (Throwable t) {
            Log.e(TAG, "Failed writing theme history json", t);
        }
    }

    private static void copyFile(File src, File dest) throws Exception {
        try (InputStream in = new FileInputStream(src);
             FileOutputStream out = new FileOutputStream(dest)) {
            byte[] buf = new byte[16384];
            int r;
            while ((r = in.read(buf)) > 0) {
                out.write(buf, 0, r);
            }
        }
    }
}
