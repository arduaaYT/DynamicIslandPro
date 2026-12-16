package com.dynamicisland.samsung;

import android.app.ActivityManager;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.DisplayCutout;
import android.view.WindowInsets;
import android.view.WindowManager;

public class DeviceProfiler {

    public static class DeviceProfile {
        public String deviceName;
        public String manufacturer;
        public String model;
        public boolean isSamsung;
        public boolean isTablet;
        public boolean isFoldableLike;
        public String formFactorLabel;
        public int screenWidthPx;
        public int screenHeightPx;
        public int screenWidthDp;
        public int screenHeightDp;
        public int smallestWidthDp;
        public float density;
        public int densityDpi;
        public float refreshRateHz;
        public int totalRamMb;
        public int availRamMb;
        public int cpuCores;
        public String androidVersion;

        // Cutout & auto-sizing metrics (in dp)
        public boolean hasCutout;
        public int cutoutHeightDp;
        public int cutoutWidthDp;
        public int cutoutCenterOffsetDp; // 0 = center, negative = left, positive = right
        public int autoCollapsedWidthDp;
        public int autoCollapsedHeightDp;
        public int autoExpandedWidthDp;
        public int autoExpandedHeightDp;
        public int autoTopMarginDp;
        public float autoFontScale;
    }

    public static DeviceProfile analyze(Context context, WindowInsets rootInsets) {
        DeviceProfile p = new DeviceProfile();
        p.manufacturer = capitalize(Build.MANUFACTURER != null ? Build.MANUFACTURER : "Android");
        p.model = Build.MODEL != null ? Build.MODEL : "Device";
        p.isSamsung = p.manufacturer.toLowerCase().contains("samsung");
        p.androidVersion = "Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")";
        p.cpuCores = Runtime.getRuntime().availableProcessors();

        // Read user-visible device name (works great on Samsung One UI & modern Android)
        String resolvedName = null;
        try {
            resolvedName = Settings.Global.getString(context.getContentResolver(), "device_name");
        } catch (Exception ignored) {}
        if (resolvedName == null || resolvedName.trim().isEmpty()) {
            try {
                resolvedName = Settings.Secure.getString(context.getContentResolver(), "bluetooth_name");
            } catch (Exception ignored) {}
        }
        if (resolvedName == null || resolvedName.trim().isEmpty()) {
            if (p.model.toLowerCase().startsWith(p.manufacturer.toLowerCase())) {
                resolvedName = p.model;
            } else {
                resolvedName = p.manufacturer + " " + p.model;
            }
        }
        p.deviceName = resolvedName.trim();

        // Display metrics
        WindowManager wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        DisplayMetrics dm = new DisplayMetrics();
        Display display = wm != null ? wm.getDefaultDisplay() : null;
        if (display != null) {
            display.getRealMetrics(dm);
            p.refreshRateHz = display.getRefreshRate();
        } else {
            dm = context.getResources().getDisplayMetrics();
            p.refreshRateHz = 60f;
        }
        p.density = dm.density;
        p.densityDpi = dm.densityDpi;
        p.screenWidthPx = dm.widthPixels;
        p.screenHeightPx = dm.heightPixels;
        p.screenWidthDp = Math.round(dm.widthPixels / dm.density);
        p.screenHeightDp = Math.round(dm.heightPixels / dm.density);

        Configuration cfg = context.getResources().getConfiguration();
        p.smallestWidthDp = cfg.smallestScreenWidthDp;
        p.isTablet = p.smallestWidthDp >= 600;
        p.isFoldableLike = !p.isTablet && p.smallestWidthDp >= 520;

        if (p.isSamsung) {
            if (p.isTablet) {
                p.formFactorLabel = "Samsung Galaxy Tablet (One UI)";
            } else if (p.isFoldableLike) {
                p.formFactorLabel = "Samsung Galaxy Foldable";
            } else {
                p.formFactorLabel = "Samsung Galaxy Telefon (One UI)";
            }
        } else {
            if (p.isTablet) {
                p.formFactorLabel = p.manufacturer + " Tablet";
            } else {
                p.formFactorLabel = p.manufacturer + " Telefon";
            }
        }

        // RAM info
        try {
            ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                p.totalRamMb = (int) (mi.totalMem / (1024L * 1024L));
                p.availRamMb = (int) (mi.availMem / (1024L * 1024L));
            }
        } catch (Exception ignored) {}

        // DisplayCutout inspection (API 28+)
        p.hasCutout = false;
        p.cutoutHeightDp = 0;
        p.cutoutWidthDp = 0;
        p.cutoutCenterOffsetDp = 0;

        if (Build.VERSION.SDK_INT >= 28 && rootInsets != null) {
            DisplayCutout cutout = rootInsets.getDisplayCutout();
            if (cutout != null && !cutout.getBoundingRects().isEmpty()) {
                p.hasCutout = true;
                int topPx = cutout.getSafeInsetTop();
                p.cutoutHeightDp = Math.round(topPx / p.density);
                android.graphics.Rect r = cutout.getBoundingRects().get(0);
                p.cutoutWidthDp = Math.round(r.width() / p.density);
                int cutoutCenterPx = (r.left + r.right) / 2;
                int screenCenterPx = p.screenWidthPx / 2;
                p.cutoutCenterOffsetDp = Math.round((cutoutCenterPx - screenCenterPx) / p.density);
            }
        }

        // Auto-sizing algorithm based on device class, screen width, and cutout
        int wDp = p.screenWidthDp;
        if (p.isTablet) {
            // Samsung Galaxy Tab & other Android tablets: wider, sleeker pill
            p.autoCollapsedWidthDp = clamp(Math.round(wDp * 0.30f), 220, 340);
            p.autoCollapsedHeightDp = 36;
            p.autoExpandedWidthDp = clamp(Math.round(wDp * 0.48f), 340, 480);
            p.autoExpandedHeightDp = 168;
            p.autoTopMarginDp = p.hasCutout ? Math.max(8, p.cutoutHeightDp / 4) : 10;
            p.autoFontScale = 1.08f;
        } else if (p.isFoldableLike) {
            p.autoCollapsedWidthDp = clamp(Math.round(wDp * 0.34f), 190, 280);
            p.autoCollapsedHeightDp = 34;
            p.autoExpandedWidthDp = clamp(Math.round(wDp * 0.65f), 310, 420);
            p.autoExpandedHeightDp = 160;
            p.autoTopMarginDp = 8;
            p.autoFontScale = 1.02f;
        } else {
            // Standard phone (Samsung Infinity-O or other Android)
            int minForCutout = p.hasCutout ? Math.max(150, p.cutoutWidthDp + 96) : 156;
            p.autoCollapsedWidthDp = clamp(Math.max(minForCutout, Math.round(wDp * 0.44f)), 156, 230);
            p.autoCollapsedHeightDp = p.hasCutout ? clamp(Math.max(32, p.cutoutHeightDp + 4), 32, 42) : 34;
            p.autoExpandedWidthDp = clamp(Math.round(wDp * 0.90f), 290, 400);
            p.autoExpandedHeightDp = 164;
            p.autoTopMarginDp = p.hasCutout ? 6 : 10;
            p.autoFontScale = 1.0f;
        }

        return p;
    }

    private static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) return "Android";
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
