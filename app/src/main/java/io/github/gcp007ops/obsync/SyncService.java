package io.github.gcp007ops.obsync;

import android.app.*;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.IBinder;
import android.os.PowerManager;
import android.system.Os;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

/** Spike: roda "ob sync --continuous" como processo filho e publica o estado numa notificação fixa. */
public class SyncService extends Service {
    static final String CH = "sync";
    static final int NID = 1;
    static final long MAX_AGE_MS = 6L * 3600 * 1000;
    static final String[][] LIBS = {
        {"libz.so.1", "libz_1.so"}, {"libcares.so", "libcares.so"}, {"libsqlite3.so", "libsqlite3.so"},
        {"libcrypto.so.3", "libcrypto_3.so"}, {"libssl.so.3", "libssl_3.so"}, {"libicui18n.so.79", "libicui18n_79.so"},
        {"libicuuc.so.79", "libicuuc_79.so"}, {"libicudata.so.79", "libicudata_79.so"}, {"libc++_shared.so", "libc++_shared.so"}};

    private volatile boolean running;
    private volatile Process proc;
    private volatile String state = "Iniciando…";
    private volatile long lastSynced = 0;
    private volatile int restarts = 0;
    private PowerManager.WakeLock wl;
    private final SimpleDateFormat hm = new SimpleDateFormat("HH:mm:ss", Locale.ROOT);
    private final SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT);

    public static String vaultPath(Context c) {
        return c.getSharedPreferences("cfg", MODE_PRIVATE).getString("vault", "/storage/emulated/0/Documents/ob-spike");
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && intent.hasExtra("vault")) {
            getSharedPreferences("cfg", MODE_PRIVATE).edit().putString("vault", intent.getStringExtra("vault")).apply();
        }
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CH, "Estado do sync", NotificationManager.IMPORTANCE_LOW));
        startForeground(NID, build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        if (!running) {
            running = true;
            wl = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "obsync:sync");
            wl.acquire();
            new Thread(this::loop, "ob-loop").start();
            new Thread(this::heartbeat, "ob-heartbeat").start();
        }
        return START_STICKY;
    }

    @Override public void onDestroy() {
        running = false;
        if (proc != null) proc.destroy();
        if (wl != null && wl.isHeld()) wl.release();
        log("service destroyed");
        super.onDestroy();
    }

    private Notification build() {
        String text = state;
        if (lastSynced > 0) text += " · último sync " + hm.format(new Date(lastSynced));
        if (restarts > 0) text += " · reinícios " + restarts;
        return new Notification.Builder(this, CH)
            .setSmallIcon(android.R.drawable.ic_popup_sync)
            .setContentTitle("Obsidian Sync")
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
            .build();
    }

    private long lastNotify = 0;
    private void setState(String s) {
        state = s;
        long now = System.currentTimeMillis();
        if (now - lastNotify > 3000) { lastNotify = now; getSystemService(NotificationManager.class).notify(NID, build()); }
    }

    private void prepareLibs(File libDir) throws Exception {
        libDir.mkdirs();
        String nat = getApplicationInfo().nativeLibraryDir;
        for (String[] l : LIBS) {
            File link = new File(libDir, l[0]);
            if (link.exists() || isSymlink(link)) link.delete();
            Os.symlink(nat + "/" + l[1], link.getAbsolutePath());
        }
    }

    private static boolean isSymlink(File f) {
        try { return !f.getCanonicalPath().equals(f.getAbsolutePath()); } catch (IOException e) { return false; }
    }

    private void loop() {
        File files = getFilesDir();
        File libDir = new File(files, "lib"), home = new File(files, "home"), rt = new File(files, "rt");
        try { prepareLibs(libDir); } catch (Exception e) { setState("Erro preparando bibliotecas: " + e); log("prep " + e); return; }
        home.mkdirs();
        while (running) {
            long started = System.currentTimeMillis();
            try {
                ProcessBuilder pb = new ProcessBuilder(getApplicationInfo().nativeLibraryDir + "/libnode_exec.so", "--no-warnings",
                    new File(rt, "node_modules/obsidian-headless/cli.js").getAbsolutePath(), "sync", "--path", vaultPath(this), "--continuous");
                Map<String, String> env = pb.environment();
                env.put("LD_LIBRARY_PATH", libDir.getAbsolutePath());
                env.put("HOME", home.getAbsolutePath());
                env.put("TMPDIR", getCacheDir().getAbsolutePath());
                env.put("SSL_CERT_FILE", new File(rt, "cert.pem").getAbsolutePath());
                pb.redirectErrorStream(true);
                proc = pb.start();
                log("ob started");
                setState("Sincronizando…");
                Process p = proc;
                Thread killer = new Thread(() -> {
                    try { Thread.sleep(MAX_AGE_MS); log("preventive restart"); p.destroy(); } catch (InterruptedException ignored) {}
                });
                killer.start();
                try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                    String line;
                    while ((line = r.readLine()) != null) {
                        obLog(line);
                        if (line.contains("Fully synced")) { lastSynced = System.currentTimeMillis(); setState("Sincronizado"); }
                        else if (line.startsWith("Download") || line.startsWith("Upload") || line.startsWith("Push")) setState("Sincronizando…");
                        else if (line.toLowerCase(Locale.ROOT).contains("error")) setState("Erro: " + line);
                    }
                }
                int rc = p.waitFor();
                killer.interrupt();
                log("ob exited rc=" + rc + " after " + (System.currentTimeMillis() - started) / 1000 + "s");
            } catch (Exception e) {
                log("loop " + e);
                setState("Erro: " + e.getMessage());
            }
            if (!running) break;
            restarts++;
            setState("Reiniciando…");
            try { Thread.sleep(10000); } catch (InterruptedException ignored) {}
        }
    }

    private void heartbeat() {
        while (running) {
            appendLine(new File(getFilesDir(), "heartbeat.log"), iso.format(new Date()) + " " + state + " last=" + (lastSynced > 0 ? iso.format(new Date(lastSynced)) : "-") + " restarts=" + restarts);
            try { Thread.sleep(60000); } catch (InterruptedException ignored) {}
        }
    }

    private void log(String s) { appendLine(new File(getFilesDir(), "service.log"), iso.format(new Date()) + " " + s); }

    private void obLog(String s) {
        File f = new File(getFilesDir(), "ob.log");
        if (f.length() > 5_000_000) f.renameTo(new File(getFilesDir(), "ob.log.1"));
        appendLine(f, iso.format(new Date()) + " " + s);
    }

    private static synchronized void appendLine(File f, String s) {
        try (FileWriter w = new FileWriter(f, true)) { w.write(s + "\n"); } catch (IOException ignored) {}
    }
}
