package io.github.gcp007ops.obsync;

import android.content.Context;
import android.content.SharedPreferences;

/** Estado local do app. A configuração do sync em si é do ob (sync-config --json). */
final class Prefs {
    private Prefs() {}
    static SharedPreferences p(Context c) { return c.getSharedPreferences("cfg", Context.MODE_PRIVATE); }

    static String vaultPath(Context c) { return p(c).getString("vaultPath", ""); }
    static void setVaultPath(Context c, String v) { p(c).edit().putString("vaultPath", v).putBoolean("bidiConfirmed", false).putLong("lastSynced", 0).apply(); }
    static boolean configured(Context c) { return !vaultPath(c).isEmpty(); }

    static boolean paused(Context c) { return p(c).getBoolean("paused", false); }
    static void setPaused(Context c, boolean v) { p(c).edit().putBoolean("paused", v).apply(); }

    static boolean bidiConfirmed(Context c) { return p(c).getBoolean("bidiConfirmed", false); }
    static void setBidiConfirmed(Context c, boolean v) { p(c).edit().putBoolean("bidiConfirmed", v).apply(); }

    static boolean keepAliveDone(Context c) { return p(c).getBoolean("keepAliveDone", false); }
    static void setKeepAliveDone(Context c, boolean v) { p(c).edit().putBoolean("keepAliveDone", v).apply(); }

    static String account(Context c) { return p(c).getString("account", ""); }
    static void setAccount(Context c, String v) { p(c).edit().putString("account", v).apply(); }

    static String state(Context c) { return p(c).getString("state", "Parado"); }
    static long lastSynced(Context c) { return p(c).getLong("lastSynced", 0); }
    static int restarts(Context c) { return p(c).getInt("restarts", 0); }
    static void setStatus(Context c, String state, long lastSynced, int restarts) {
        p(c).edit().putString("state", state).putLong("lastSynced", lastSynced).putInt("restarts", restarts).apply();
    }
}
