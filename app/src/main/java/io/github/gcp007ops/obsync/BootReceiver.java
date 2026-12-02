package io.github.gcp007ops.obsync;

import android.content.*;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()) && Prefs.configured(c) && !Prefs.paused(c)) SyncService.start(c);
    }
}
