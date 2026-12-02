package io.github.gcp007ops.obsync;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.PowerManager;
import android.provider.Settings;
import android.widget.*;

public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(48, 96, 48, 48);
        TextView t = new TextView(this);
        t.setText("ObSync (protótipo)\nVault: " + SyncService.vaultPath(this));
        l.addView(t);
        Button start = new Button(this); start.setText("Iniciar sync");
        start.setOnClickListener(v -> startForegroundService(new Intent(this, SyncService.class)));
        l.addView(start);
        Button stop = new Button(this); stop.setText("Parar sync");
        stop.setOnClickListener(v -> stopService(new Intent(this, SyncService.class)));
        l.addView(stop);
        setContentView(l);
        if (checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        if (!Environment.isExternalStorageManager()) {
            startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + getPackageName())));
        } else if (!getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName())) {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
        } else {
            startForegroundService(new Intent(this, SyncService.class));
        }
    }
}
