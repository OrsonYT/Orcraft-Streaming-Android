package com.limelight.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.LruCache;

import com.limelight.R;
import com.limelight.nvstream.http.ComputerDetails;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;

public class OrcraftPcCardPrefs {
    private static final String PREFS_NAME = "orcraft_pc_cards";
    private static final String KEY_NAME_PREFIX = "name_";
    private static final String KEY_SPECS_PREFIX = "specs_";
    private static final String KEY_WP_PREFIX = "wp_";
    private static final String KEY_PINNED_PREFIX = "pinned_";

    public static final int[] PRESET_DRAWABLES = new int[] {
            R.drawable.orcraft_wp_1,
            R.drawable.orcraft_wp_2,
            R.drawable.orcraft_wp_3,
            R.drawable.orcraft_wp_4,
            R.drawable.orcraft_wp_5,
            R.drawable.orcraft_wp_6
    };

    private static final LruCache<String, Bitmap> sCustomBitmapCache = new LruCache<>(8);

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static String getDisplayName(Context ctx, ComputerDetails details) {
        if (details == null) return "";
        if (details.uuid != null && !details.uuid.isEmpty()) {
            String custom = prefs(ctx).getString(KEY_NAME_PREFIX + details.uuid, null);
            if (custom != null && !custom.trim().isEmpty()) {
                return custom.trim();
            }
        }
        return details.name != null ? details.name : "";
    }

    public static void setCustomName(Context ctx, String uuid, String name) {
        if (uuid == null || uuid.isEmpty()) return;
        SharedPreferences.Editor ed = prefs(ctx).edit();
        if (name == null || name.trim().isEmpty()) {
            ed.remove(KEY_NAME_PREFIX + uuid);
        } else {
            ed.putString(KEY_NAME_PREFIX + uuid, name.trim());
        }
        ed.apply();
    }

    public static String getSpecs(Context ctx, ComputerDetails details) {
        if (details == null) return "";
        if (details.hardwareSpecs != null && !details.hardwareSpecs.trim().isEmpty()) {
            if (details.uuid != null && !details.uuid.isEmpty()) {
                prefs(ctx).edit().putString(KEY_SPECS_PREFIX + details.uuid, details.hardwareSpecs.trim()).apply();
            }
            return details.hardwareSpecs.trim();
        }
        if (details.uuid != null && !details.uuid.isEmpty()) {
            String cached = prefs(ctx).getString(KEY_SPECS_PREFIX + details.uuid, "");
            if (cached != null) return cached;
        }
        return "";
    }

    public static String getWallpaper(Context ctx, String uuid) {
        if (uuid != null && !uuid.isEmpty()) {
            String wp = prefs(ctx).getString(KEY_WP_PREFIX + uuid, null);
            if (wp != null && !wp.isEmpty()) {
                return wp;
            }
        }
        return "preset:1";
    }

    public static void setPresetWallpaper(Context ctx, String uuid, int presetIndex1Based) {
        if (uuid == null || uuid.isEmpty()) return;
        int idx = Math.max(1, Math.min(PRESET_DRAWABLES.length, presetIndex1Based));
        prefs(ctx).edit().putString(KEY_WP_PREFIX + uuid, "preset:" + idx).apply();
        sCustomBitmapCache.remove(uuid);
    }

    public static boolean saveCustomWallpaperFromUri(Context ctx, String uuid, Uri uri) {
        if (uuid == null || uuid.isEmpty() || uri == null) return false;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream is = ctx.getContentResolver().openInputStream(uri)) {
                if (is == null) return false;
                BitmapFactory.decodeStream(is, null, bounds);
            }

            int maxDim = 960;
            int sampleSize = 1;
            while (bounds.outWidth / sampleSize > maxDim * 2 || bounds.outHeight / sampleSize > maxDim * 2) {
                sampleSize *= 2;
            }

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sampleSize;
            Bitmap bmp;
            try (InputStream is = ctx.getContentResolver().openInputStream(uri)) {
                if (is == null) return false;
                bmp = BitmapFactory.decodeStream(is, null, opts);
            }
            if (bmp == null) return false;

            if (bmp.getWidth() > maxDim || bmp.getHeight() > maxDim) {
                float scale = Math.min((float) maxDim / bmp.getWidth(), (float) maxDim / bmp.getHeight());
                int newW = Math.max(1, Math.round(bmp.getWidth() * scale));
                int newH = Math.max(1, Math.round(bmp.getHeight() * scale));
                Bitmap scaled = Bitmap.createScaledBitmap(bmp, newW, newH, true);
                if (scaled != bmp) {
                    bmp.recycle();
                    bmp = scaled;
                }
            }

            File dir = new File(ctx.getFilesDir(), "orcraft_wallpapers");
            if (!dir.exists()) {
                dir.mkdirs();
            }
            File outFile = new File(dir, uuid + ".jpg");
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                bmp.compress(Bitmap.CompressFormat.JPEG, 85, fos);
            }

            prefs(ctx).edit().putString(KEY_WP_PREFIX + uuid, outFile.getAbsolutePath()).apply();
            sCustomBitmapCache.put(uuid, bmp);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static int getPresetDrawableRes(String wpValue) {
        if (wpValue != null && wpValue.startsWith("preset:")) {
            try {
                int idx = Integer.parseInt(wpValue.substring(7)) - 1;
                if (idx >= 0 && idx < PRESET_DRAWABLES.length) {
                    return PRESET_DRAWABLES[idx];
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return PRESET_DRAWABLES[0];
    }

    public static Bitmap loadCustomWallpaperBitmap(Context ctx, String uuid, String wpValue) {
        if (wpValue == null || wpValue.startsWith("preset:")) {
            return null;
        }
        Bitmap cached = sCustomBitmapCache.get(uuid);
        if (cached != null && !cached.isRecycled()) {
            return cached;
        }
        File f = new File(wpValue);
        if (!f.exists()) {
            return null;
        }
        Bitmap decoded = BitmapFactory.decodeFile(wpValue);
        if (decoded != null) {
            sCustomBitmapCache.put(uuid, decoded);
        }
        return decoded;
    }

    public static boolean isDesktopAppName(String appName) {
        if (appName == null) return false;
        String lower = appName.trim().toLowerCase();
        return lower.equals("desktop") || lower.equals("bureau") ||
                lower.equals("bureau windows") || lower.equals("mstsc.exe");
    }

    public static Set<Integer> getPinnedAppIds(Context ctx, String uuid) {
        Set<Integer> result = new HashSet<>();
        if (uuid == null || uuid.isEmpty()) return result;
        Set<String> raw = prefs(ctx).getStringSet(KEY_PINNED_PREFIX + uuid, null);
        if (raw != null) {
            for (String s : raw) {
                try {
                    result.add(Integer.parseInt(s));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return result;
    }

    public static boolean isAppPinned(Context ctx, String uuid, int appId) {
        return getPinnedAppIds(ctx, uuid).contains(appId);
    }

    public static void setAppPinned(Context ctx, String uuid, int appId, boolean pinned) {
        if (uuid == null || uuid.isEmpty()) return;
        Set<Integer> ids = getPinnedAppIds(ctx, uuid);
        if (pinned) {
            ids.add(appId);
        } else {
            ids.remove(appId);
        }
        Set<String> out = new HashSet<>();
        for (Integer id : ids) {
            out.add(String.valueOf(id));
        }
        prefs(ctx).edit().putStringSet(KEY_PINNED_PREFIX + uuid, out).apply();
    }

    public static void clearForComputer(Context ctx, String uuid) {
        if (uuid == null || uuid.isEmpty()) return;
        prefs(ctx).edit()
                .remove(KEY_NAME_PREFIX + uuid)
                .remove(KEY_SPECS_PREFIX + uuid)
                .remove(KEY_WP_PREFIX + uuid)
                .remove(KEY_PINNED_PREFIX + uuid)
                .apply();
        sCustomBitmapCache.remove(uuid);
        File f = new File(new File(ctx.getFilesDir(), "orcraft_wallpapers"), uuid + ".jpg");
        if (f.exists()) {
            f.delete();
        }
    }
}
