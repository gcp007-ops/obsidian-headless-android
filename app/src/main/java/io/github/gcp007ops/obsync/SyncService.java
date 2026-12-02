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
    static final long BACKOFF_MS = 10_000, BACKOFF_MAX_MS = 10L * 60 * 1000;
    /** Um único processo ob por app, mesmo entre instâncias do serviço. */
    private static final Object LOCK = new Object();
    private static Process current;

    private volatile boolean running, restartRequested;
    private volatile Process proc;
    private volatile Status state = Status.of(Status.Code.STARTING);
    private volatile long lastSynced, lastLine;
    private volatile int restarts;
    private PowerManager.WakeLock wl;
    private Thread loopThread;
    private final SimpleDateFormat hm = new SimpleDateFormat("HH:mm", Locale.ROOT);
    private final SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT);

    static void start(Context c) { c.startForegroundService(new Intent(c, SyncService.class)); }
    /** Pausa pelo próprio serviço (evita stopService antes do startForeground). */
    static void pause(Context c) { c.startForegroundService(new Intent(c, SyncService.class).setAction(ACTION_PAUSE)); }
    /** Para o serviço e espera o ob morrer; chamar fora da thread principal (antes de unlink/logout). */
    static void stopAndWait(Context c) {
        c.stopService(new Intent(c, SyncService.class));
        synchronized (LOCK) { terminate(current); current = null; }
    }
    static void terminate(Process p) {
        if (p == null || !p.isAlive()) return;
        p.destroy();
        try { if (!p.waitFor(5, java.util.concurrent.TimeUnit.SECONDS)) p.destroyForcibly().waitFor(5, java.util.concurrent.TimeUnit.SECONDS); }
        catch (InterruptedException ignored) { p.destroyForcibly(); }
    }
    /** Reinicia o processo ob (ex.: depois de mudar a configuração). */
    static void restart(Context c) { c.startForegroundService(new Intent(c, SyncService.class).setAction(ACTION_RESTART)); }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CH, Lang.str(this, R.string.channel_name), NotificationManager.IMPORTANCE_LOW));
        lastSynced = Prefs.lastSynced(this);
        startForeground(NID, build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        String action = intent == null ? null : intent.getAction();
        if (ACTION_PAUSE.equals(action)) { Prefs.setPaused(this, true); publish(Status.of(Status.Code.PAUSED)); stopSelf(); return START_NOT_STICKY; }
        if (!Prefs.configured(this) || Prefs.paused(this)) {
            String sp = Prefs.safetyPath(this);
            publish(!sp.isEmpty() ? Status.of(Status.Code.SAFETY, sp) : Status.of(Prefs.paused(this) ? Status.Code.PAUSED : Status.Code.UNCONFIGURED));
            stopSelf(); return START_NOT_STICKY;
        }
        if (ACTION_RESTART.equals(action) && running) { log("restart requested"); restartRequested = true; Process p = proc; new Thread(() -> terminate(p)).start(); return START_STICKY; }
        if (!running) {
            running = true;
            if (wl == null) wl = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "obsync:sync");
            if (!wl.isHeld()) wl.acquire();
            loopThread = new Thread(this::loop, "ob-loop");
            loopThread.start();
            new Thread(this::watchdog, "ob-watchdog").start();
        }
        return START_STICKY;
    }

    @Override public void onDestroy() {
        running = false;
        Process p = proc;
        new Thread(() -> { synchronized (LOCK) { terminate(p); if (current == p) current = null; } }).start();
        if (wl != null && wl.isHeld()) wl.release();
        if (!state.is(Status.Code.ERROR) && !state.is(Status.Code.SAFETY)) publish(Status.of(Prefs.paused(this) ? Status.Code.PAUSED : Status.Code.STOPPED));
        log("service destroyed");
        super.onDestroy();
    }

    private Notification build() {
        String text = state.text(this);
        if (lastSynced > 0) text += Lang.str(this, R.string.notif_last_sync, hm.format(new Date(lastSynced)));
        if (restarts > 0) text += Lang.str(this, R.string.notif_restarts, restarts);
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent pause = PendingIntent.getForegroundService(this, 1, new Intent(this, SyncService.class).setAction(ACTION_PAUSE), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent again = PendingIntent.getForegroundService(this, 2, new Intent(this, SyncService.class).setAction(ACTION_RESTART), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CH)
            .setSmallIcon(android.R.drawable.ic_popup_sync)
            .setContentTitle(Lang.str(this, R.string.tile_label))
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(new Notification.Action.Builder(null, Lang.str(this, R.string.pause), pause).build())
            .addAction(new Notification.Action.Builder(null, Lang.str(this, R.string.restart), again).build())
            .build();
    }

    private long lastNotify = 0;
    private Status lastPublished;
    private void publish(Status s) {
        state = s;
        long now = System.currentTimeMillis();
        boolean changed = !s.equals(lastPublished);
        if (!changed && now - lastNotify < 30000) return;
        lastPublished = s; lastNotify = now;
        Prefs.setStatus(this, s, lastSynced, restarts);
        if (running) getSystemService(NotificationManager.class).notify(NID, build());
        TileService.requestListeningState(this, new ComponentName(this, SyncTile.class));
    }

    /** Recusa iniciar o ob em condição que ele poderia ler como "tudo foi apagado aqui". */
    private String preflight(String vault) throws Exception {
        if (!android.os.Environment.isExternalStorageManager()) return Lang.str(this, R.string.wait_no_storage);
        File d = new File(vault);
        if (!d.isDirectory() || !d.canRead() || d.list() == null) return Lang.str(this, R.string.wait_vault_unreachable, vault);
        org.json.JSONObject cfg = Ob.config(this, vault);
        if ("bidirectional".equals(cfg.optString("syncMode")) && !Prefs.bidiConfirmed(this)) {
            Map<String, String> o = new LinkedHashMap<>(); o.put("mode", "pull-only");
            Ob.setConfig(this, vault, o);
            log("bidirectional sem confirmação: rebaixado para pull-only");
        }
        List<String> cats = new ArrayList<>();
        org.json.JSONArray ca = cfg.optJSONArray("configs");
        if (ca != null) for (int i = 0; i < ca.length(); i++) cats.add(ca.optString(i));
        String fixed = ConfigCategories.withoutBlocked(cats);
        if (fixed != null) {
            Map<String, String> o = new LinkedHashMap<>(); o.put("configs", fixed);
            Ob.setConfig(this, vault, o);
            log("categoria core-plugin retirada do sync (levaria o liga/desliga do Sync do Obsidian)");
        }
        return null;
    }

    private void loop() {
        String vault = Prefs.vaultPath(this);
        long backoff = BACKOFF_MS;
        while (running) {
            long started = System.currentTimeMillis();
            boolean fatal = false;
            try {
                ObInstaller.ensureInstalled(this);
                String why = preflight(vault);
                if (why != null) {
                    publish(Status.of(Status.Code.WAITING, why));
                    log("preflight: " + why);
                } else {
                    Process p;
                    synchronized (LOCK) {
                        if (!running) break;
                        terminate(current);
                        p = ObRuntime.processBuilder(this, "sync", "--path", vault, "--continuous").start();
                        current = p; proc = p;
                    }
                    lastLine = System.currentTimeMillis();
                    log("ob started");
                    publish(Status.of(Status.Code.CONNECTING));
                    String unsafe = null;
                    try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                        String line;
                        while ((line = r.readLine()) != null) {
                            lastLine = System.currentTimeMillis();
                            obLog(line);
                            String gone = Safety.remoteDeletion(line);
                            if (gone != null && Safety.stillHere(new File(vault), gone)) {
                                p.destroyForcibly();   // o ob anuncia antes de enviar: derrubar já evita a exclusão
                                unsafe = gone;
                                break;
                            }
                            LogParser.State s = LogParser.parse(line);
                            if (s == null) continue;
                            switch (s) {
                                case SYNCED: lastSynced = lastLine; publish(Status.of(Status.Code.SYNCED)); break;
                                case SYNCING: publish(Status.of(Status.Code.SYNCING)); break;
                                case ERROR: publish(Status.of(Status.Code.ERROR, Ob.clean(line))); break;
                                case FATAL: fatal = true; publish(Status.of(Status.Code.ERROR, Ob.clean(line))); break;
                            }
                        }
                    }
                    int rc = p.waitFor();
                    log("ob exited rc=" + rc + " after " + (System.currentTimeMillis() - started) / 1000 + "s");
                    if (unsafe != null) { safetyStop(unsafe); break; }
                }
            } catch (Exception e) {
                log("loop " + e);
                publish(Status.of(Status.Code.ERROR, e.getMessage()));
            }
            proc = null;
            if (!running) break;
            if (fatal) { log("fatal, stopping"); stopSelf(); break; }
            if (restartRequested) {           // pedido pelo usuário (configuração salva): volta logo, sem contar como falha
                restartRequested = false;
                backoff = BACKOFF_MS;
                publish(Status.of(Status.Code.RESTARTING));
                try { Thread.sleep(1000); } catch (InterruptedException ignored) {}
                continue;
            }
            // reinício rápido se o ob rodou bastante; senão espera cada vez mais (rede ruim, integridade, pasta ausente)
            backoff = System.currentTimeMillis() - started > 10L * 60 * 1000 ? BACKOFF_MS : Math.min(backoff * 2, BACKOFF_MAX_MS);
            restarts++;
            publish(Status.of(Status.Code.RESTARTING));
            try { Thread.sleep(backoff); } catch (InterruptedException ignored) {}
        }
    }

    /** Pausa de segurança: grava, avisa com notificação de alta prioridade e encerra o serviço. */
    private void safetyStop(String path) {
        log("safety: ob tentou apagar no servidor " + path + ", que existe aqui; sync pausado");
        Prefs.setSafetyStop(this, path);
        publish(Status.of(Status.Code.SAFETY, path));
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("alerts", Lang.str(this, R.string.channel_alerts), NotificationManager.IMPORTANCE_HIGH));
        PendingIntent open = PendingIntent.getActivity(this, 3, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        nm.notify(NID + 1, new Notification.Builder(this, "alerts")
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle(Lang.str(this, R.string.safety_notif_title))
            .setContentText(Lang.str(this, R.string.safety_notif_text, path))
            .setStyle(new Notification.BigTextStyle().bigText(Lang.str(this, R.string.safety_notif_text, path)))
            .setContentIntent(open).setAutoCancel(true).build());
        running = false;
        stopSelf();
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
            if (now - lastLine > SILENCE_MS) { log("watchdog: silent " + (now - lastLine) / 1000 + "s, restarting"); terminate(p); }
            else if (now - procStart > MAX_AGE_MS) { log("preventive restart"); terminate(p); }
            else if (state.is(Status.Code.SYNCED)) publish(state); // renova a notificação/tile a cada ~30 s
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
