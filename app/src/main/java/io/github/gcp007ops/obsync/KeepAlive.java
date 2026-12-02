package io.github.gcp007ops.obsync;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;

/**
 * A lista "Apps que nunca entram em suspensão" da Samsung não tem API: o app só abre a tela de bateria e explica o passo.
 * O resto (sem restrição de bateria, serviço em primeiro plano) já vem das permissões.
 */
final class KeepAlive {
    private KeepAlive() {}

    static boolean samsung() { return "samsung".equalsIgnoreCase(Build.MANUFACTURER); }

    static final String STEPS = "Na tela que abrir: Limites de uso em segundo plano → Apps que nunca entram em suspensão → + → Obsidian Sync.";

    static void open(Context c) {
        Intent i = new Intent().setComponent(new ComponentName("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { c.startActivity(i); }
        catch (Exception e) { c.startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
    }
}
