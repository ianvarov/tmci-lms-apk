package uz.tmci.lms;

import android.content.Context;
import android.content.SharedPreferences;

public class Lang {
    private static final String PREFS = "tmci_lang_prefs";
    private static final String KEY = "lang_code";

    public static String get(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return p.getString(KEY, "uz");
    }

    public static boolean isEn(Context ctx) {
        return "en".equals(get(ctx));
    }

    public static void toggle(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String next = isEn(ctx) ? "uz" : "en";
        p.edit().putString(KEY, next).apply();
    }

    public static String t(Context ctx, String uz, String en) {
        return isEn(ctx) ? en : uz;
    }
}