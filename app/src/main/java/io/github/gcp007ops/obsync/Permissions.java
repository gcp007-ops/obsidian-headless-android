package io.github.gcp007ops.obsync;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Environment;
import android.os.PowerManager;
import android.provider.Settings;
import java.util.ArrayList;
import java.util.List;

/** As três permissões de que o sync em segundo plano depende. */
final class Permissions {
    static final String NOTIF = "android.permission.POST_NOTIFICATIONS";
    enum Need { NOTIFICATIONS, ALL_FILES, BATTERY }

    private Permissions() {}

    static List<Need> missing(Context c) {
        List<Need> l = new ArrayList<>();
        if (c.checkSelfPermission(NOTIF) != 0) l.add(Need.NOTIFICATIONS);
        if (!Environment.isExternalStorageManager()) l.add(Need.ALL_FILES);
        if (!c.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(c.getPackageName())) l.add(Need.BATTERY);
        return l;
    }

    static String title(Need n) {
        switch (n) {
            case NOTIFICATIONS: return "Notificações";
            case ALL_FILES: return "Acesso a todos os arquivos";
            default: return "Sem restrição de bateria";
        }
    }

    static String why(Need n) {
        switch (n) {
            case NOTIFICATIONS: return "Para mostrar o estado do sync";
            case ALL_FILES: return "Para ler e gravar a vault";
            default: return "Para o sync não ser suspenso em segundo plano";
        }
    }

    static String label(Need n) {
        switch (n) {
            case NOTIFICATIONS: return "Notificações (para mostrar o estado do sync)";
            case ALL_FILES: return "Acesso a todos os arquivos (para ler e gravar a vault)";
            default: return "Sem restrição de bateria (para o sync não ser suspenso)";
        }
    }

    static void request(Activity a, Need n) {
        Uri pkg = Uri.parse("package:" + a.getPackageName());
        switch (n) {
            case NOTIFICATIONS: a.requestPermissions(new String[]{NOTIF}, 1); break;
            case ALL_FILES: a.startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, pkg)); break;
            default: a.startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg));
        }
    }
}
