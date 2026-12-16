package com.dynamicisland.samsung;

import android.content.Context;
import android.content.SharedPreferences;

public class Lang {
    public static boolean isEn(Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences(IslandOverlayService.PREFS_NAME, Context.MODE_PRIVATE);
        return "en".equals(prefs.getString("app_lang", "tr"));
    }

    public static void setLang(Context ctx, String code) {
        SharedPreferences prefs = ctx.getSharedPreferences(IslandOverlayService.PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putString("app_lang", code).apply();
    }

    public static String t(Context ctx, String tr, String en) {
        return isEn(ctx) ? en : tr;
    }
}
