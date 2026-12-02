package io.github.gcp007ops.obsync;

import android.app.*;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.IBinder;
import android.os.PowerManager;
import android.service.quicksettings.TileService;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

/** Mantém "ob sync --continuous" vivo como processo filho e publica o estado (notificação, tile, Prefs). */
public class SyncService extends Service {
    static final String CH = "sync", ACTION_PAUSE = "pause", ACTION_RESTART = "restart";
    static final int NID = 1;
    static final long MAX_AGE_MS = 6L * 3600 * 1000;      // reinício preventivo (issue #50)
    static final long SILENCE_MS = 5L * 60 * 1000;        // sem nenhuma linha por 5 min = travado
    static final long BACKOFF_MS = 10_000;

    private volatile boolean running;
    private volatile Process proc;
    private volatile String state = "Iniciando…";
    private volatile long lastSynced, lastLine;
    private volatile int restarts;
    private PowerManager.WakeLock wl;
    private Thread loopThread;
    private final SimpleDateFormat hm = new SimpleDateFormat("HH:mm", Locale.ROOT);
    private final SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT);

    static void start(Context c) { c.startForegroundService(new Intent(c, SyncService.class)); }
    static void stop(Context c) { c.stopService(new Intent(c, SyncService.class)); }
    /** Reinicia o processo ob (ex.: depois de mudar a configuração). */
    static void restart(Context c) { c.startForegroundService(new Intent(c, SyncService.class).setAction(ACTION_RESTART)); }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CH, "Estado do sync", NotificationManager.IMPORTANCE_LOW));
        lastSynced = Prefs.lastSynced(this);
        startForeground(NID, build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        String action = intent == null ? null : intent.getAction();
        if (ACTION_PAUSE.equals(action)) { Prefs.setPaused(this, true); publish("Pausado"); stopSelf(); return START_NOT_STICKY; }
        if (!Prefs.configured(this) || Prefs.paused(this)) { publish(Prefs.paused(this) ? "Pausado" : "Não configurado"); stopSelf(); return START_NOT_STICKY; }
        if (ACTION_RESTART.equals(action) && running) { log("restart requested"); Process p = proc; if (p != null) p.destroy(); return START_STICKY; }
        if (!running) {
            running = true;
            wl = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "obsync:sync");
            wl.acquire();
            loopThread = new Thread(this::loop, "ob-loop");
            loopThread.start();
            new Thread(this::watchdog, "ob-watchdog").start();
        }
        return START_STICKY;
    }

    @Override public void onDestroy() {
        running = false;
        Process p = proc;
        if (p != null) p.destroy();
        if (wl != null && wl.isHeld()) wl.release();
        if (!state.startsWith("Erro")) publish(Prefs.paused(this) ? "Pausado" : "Parado");
        log("service destroyed");
        super.onDestroy();
    }

    private Notification build() {
        String text = state;
        if (lastSynced > 0) text += " · último sync " + hm.format(new Date(lastSynced));
        if (restarts > 0) text += " · reinícios " + restarts;
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent pause = PendingIntent.getService(this, 1, new Intent(this, SyncService.class).setAction(ACTION_PAUSE), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent again = PendingIntent.getService(this, 2, new Intent(this, SyncService.class).setAction(ACTION_RESTART), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CH)
            .setSmallIcon(android.R.drawable.ic_popup_sync)
            .setContentTitle("Obsidian Sync")
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(new Notification.Action.Builder(null, "Pausar", pause).build())
            .addAction(new Notification.Action.Builder(null, "Reiniciar", again).build())
            .build();
    }

    private long lastNotify = 0;
    private String lastPublished = "";
    private void publish(String s) {
        state = s;
        long now = System.currentTimeMillis();
        boolean changed = !s.equals(lastPublished);
        if (!changed && now - lastNotify < 30000) return;
        lastPublished = s; lastNotify = now;
        Prefs.setStatus(this, s, lastSynced, restarts);
        if (running) getSystemService(NotificationManager.class).notify(NID, build());
        TileService.requestListeningState(this, new ComponentName(this, SyncTile.class));
    }

    private void loop() {
        String vault = Prefs.vaultPath(this);
        while (running) {
            long started = System.currentTimeMillis();
            boolean fatal = false;
            try {
                ObInstaller.ensureInstalled(this);
                Process p = ObRuntime.processBuilder(this, "sync", "--path", vault, "--continuous").start();
                proc = p;
                lastLine = System.currentTimeMillis();
                log("ob started");
                publish("Conectando…");
                try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                    String line;
                    while ((line = r.readLine()) != null) {
                        lastLine = System.currentTimeMillis();
                        obLog(line);
                        LogParser.State s = LogParser.parse(line);
                        if (s == null) continue;
                        switch (s) {
                            case SYNCED: lastSynced = lastLine; publish("Sincronizado"); break;
                            case SYNCING: publish("Sincronizando…"); break;
                            case ERROR: publish("Erro: " + Ob.clean(line)); break;
                            case FATAL: fatal = true; publish("Erro: " + Ob.clean(line)); break;
                        }
                    }
                }
                int rc = p.waitFor();
                log("ob exited rc=" + rc + " after " + (System.currentTimeMillis() - started) / 1000 + "s");
            } catch (Exception e) {
                log("loop " + e);
                publish("Erro: " + e.getMessage());
            }
            proc = null;
            if (!running) break;
            if (fatal) { log("fatal, stopping"); running = false; stopSelf(); break; }
            restarts++;
            publish("Reiniciando…");
            try { Thread.sleep(BACKOFF_MS); } catch (InterruptedException ignored) {}
        }
    }

    /** Derruba o processo travado (sem saída por SILENCE_MS) ou velho (MAX_AGE_MS); o loop o reinicia. */
    private void watchdog() {
        long procStart = 0; Process seen = null;
        while (running) {
            try { Thread.sleep(60000); } catch (InterruptedException ignored) {}
            Process p = proc;
            if (p == null) continue;
            if (p != seen) { seen = p; procStart = System.currentTimeMillis(); }
            long now = System.currentTimeMillis();
            if (now - lastLine > SILENCE_MS) { log("watchdog: silent " + (now - lastLine) / 1000 + "s, restarting"); p.destroy(); }
            else if (now - procStart > MAX_AGE_MS) { log("preventive restart"); p.destroy(); }
            else if (state.equals("Sincronizado")) publish("Sincronizado"); // renova a notificação/tile a cada ~30 s
        }
    }

    private void log(String s) { appendLine(new File(getFilesDir(), "service.log"), iso.format(new Date()) + " " + s); }

    private void obLog(String s) {
        File f = new File(getFilesDir(), "ob.log");
        if (f.length() > 5_000_000) f.renameTo(new File(getFilesDir(), "ob.log.1"));
        appendLine(f, iso.format(new Date()) + " " + s);
    }

    static synchronized void appendLine(File f, String s) {
        try (FileWriter w = new FileWriter(f, true)) { w.write(s + "\n"); } catch (IOException ignored) {}
    }

    /** Últimas n linhas do log do ob, para a tela de estado. */
    static String tail(Context c, int n) {
        File f = new File(c.getFilesDir(), "ob.log");
        ArrayDeque<String> q = new ArrayDeque<>();
        try (BufferedReader r = new BufferedReader(new FileReader(f))) {
            String l; while ((l = r.readLine()) != null) { q.addLast(l); if (q.size() > n) q.removeFirst(); }
        } catch (IOException ignored) {}
        StringBuilder b = new StringBuilder();
        Iterator<String> it = q.descendingIterator();
        while (it.hasNext()) b.append(it.next()).append('\n');
        return b.toString();
    }
}
