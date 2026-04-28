package ohi.andre.consolelauncher.movies;

import android.content.Context;
import android.content.SharedPreferences;

public final class Prefs {

    private static final String PREFS = "movie_slider_prefs";
    private static final String KEY_ENABLED = "enabled";

    private Prefs() {
    }

    public static boolean isEnabled(Context context) {
        return prefs(context).getBoolean(KEY_ENABLED, false);
    }

    public static void setEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
