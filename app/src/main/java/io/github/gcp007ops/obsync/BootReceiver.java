package io.github.gcp007ops.obsync;

import android.content.*;

/** Religa o sync depois de reiniciar o aparelho e depois de atualizar o app (a atualização encerra o serviço). */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        boolean ours = Intent.ACTION_BOOT_COMPLETED.equals(a) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a);
        if (ours && Prefs.configured(c) && !Prefs.paused(c)) SyncService.start(c);
    }
}
