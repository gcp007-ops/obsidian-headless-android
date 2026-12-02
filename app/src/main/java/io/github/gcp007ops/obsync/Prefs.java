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
    static void setPaused(Context c, boolean v) {
        SharedPreferences.Editor e = p(c).edit().putBoolean("paused", v);
        if (!v) e.remove("safetyPath");   // retomar, por qualquer caminho, encerra a pausa de segurança
        e.apply();
    }

    /** Arquivo que o motor tentou apagar no servidor embora exista aqui; vazio = sem pausa de segurança. */
    static String safetyPath(Context c) { return p(c).getString("safetyPath", ""); }
    static void setSafetyStop(Context c, String path) { p(c).edit().putBoolean("paused", true).putString("safetyPath", path).apply(); }

    static boolean bidiConfirmed(Context c) { return p(c).getBoolean("bidiConfirmed", false); }
    static void setBidiConfirmed(Context c, boolean v) { p(c).edit().putBoolean("bidiConfirmed", v).apply(); }

    static boolean keepAliveDone(Context c) { return p(c).getBoolean("keepAliveDone", false); }
    static void setKeepAliveDone(Context c, boolean v) { p(c).edit().putBoolean("keepAliveDone", v).apply(); }

    static String account(Context c) { return p(c).getString("account", ""); }
    static void setAccount(Context c, String v) { p(c).edit().putString("account", v).apply(); }

    /** Estado como código estável + detalhe; gravação antiga em português é reconhecida (ver {@link Status#fromStored}). */
    static Status status(Context c) { return Status.fromStored(p(c).getString("state", Status.Code.STOPPED.id), p(c).getString("stateDetail", "")); }
    static String lang(Context c) { return p(c).getString("lang", ""); }
    static void setLang(Context c, String tag) { p(c).edit().putString("lang", tag).apply(); }
    static long lastSynced(Context c) { return p(c).getLong("lastSynced", 0); }
    static int restarts(Context c) { return p(c).getInt("restarts", 0); }
    static void setStatus(Context c, Status state, long lastSynced, int restarts) {
        p(c).edit().putString("state", state.code.id).putString("stateDetail", state.detail).putLong("lastSynced", lastSynced).putInt("restarts", restarts).apply();
    }
}
