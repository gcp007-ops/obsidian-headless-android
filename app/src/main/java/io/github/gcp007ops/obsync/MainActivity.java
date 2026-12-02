package io.github.gcp007ops.obsync;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.widget.TextView;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;

/** Tela de estado: permissões, preparo do motor, situação do sync e atividade recente. */
public class MainActivity extends Ui {
    private TextView status, log;
    private final Runnable tick = new Runnable() { @Override public void run() { refresh(); main.postDelayed(this, 2000); } };

    @Override protected void onResume() { super.onResume(); render(); }
    @Override protected void onPause() { super.onPause(); main.removeCallbacks(tick); }

    private void render() {
        main.removeCallbacks(tick);
        page("Obsidian Sync");
        List<Permissions.Need> miss = Permissions.missing(this);
        if (!miss.isEmpty()) {
            section("Permissões necessárias");
            text("O sync em segundo plano precisa destas autorizações. Toque em cada uma e volte para cá.");
            for (Permissions.Need n : miss) button(Permissions.label(n), v -> Permissions.request(this, n));
            return;
        }
        if (!ObInstaller.installed(this)) {
            text("Preparando o motor de sync (download único do obsidian-headless)…");
            work("Baixando o obsidian-headless…", () -> { ObInstaller.ensureInstalled(this); return true; }, v -> render());
            return;
        }
        if (!VaultScanner.obsidianInstalled(this)) text("Aviso: o app Obsidian não está instalado neste aparelho. O sync funciona sem ele, mas você não verá as notas.");
        if (!Prefs.configured(this)) {
            section("Nenhuma vault configurada");
            button("Configurar conta e vault", v -> work("Verificando a conta…", () -> Ob.isLoggedIn(this),
                logged -> startActivity(new Intent(this, logged ? VaultActivity.class : AccountActivity.class))));
            button("Conta", v -> startActivity(new Intent(this, AccountActivity.class)));
            return;
        }
        if (!Prefs.paused(this)) SyncService.start(this);
        String vault = Prefs.vaultPath(this);
        section("Situação");
        status = text("");
        if (CorePlugins.isSyncEnabled(new File(vault))) {
            text("⚠ O Sync do próprio Obsidian está ligado nesta vault. Dois clientes na mesma pasta geram conflitos e duplicatas.");
            button("Desligar o Sync do Obsidian nesta vault", v -> confirm("Desligar o Sync do Obsidian?",
                "Feche o Obsidian antes (ele pode regravar a opção). O ObSync passa a ser o único sincronizador desta vault.", "Desligar",
                () -> work("Gravando…", () -> { CorePlugins.disableSync(new File(vault)); return true; }, x -> render())));
        }
        if (!Prefs.bidiConfirmed(this)) {
            if (Prefs.lastSynced(this) == 0) text("Primeira carga: por segurança o app só baixa do servidor até ficar sincronizado.");
            else button("Ativar envio das mudanças deste aparelho (sync nos dois sentidos)", v -> confirmBidi());
        }
        boolean paused = Prefs.paused(this);
        button(paused ? "Retomar sync" : "Pausar sync", v -> {
            Prefs.setPaused(this, !paused);
            if (paused) SyncService.start(this); else SyncService.pause(this);
            main.postDelayed(this::render, 500);
        });
        button("Reiniciar sync", v -> SyncService.restart(this));
        button("Configurações do sync", v -> startActivity(new Intent(this, SettingsActivity.class)));
        button("Vault", v -> startActivity(new Intent(this, VaultActivity.class)));
        button("Conta", v -> startActivity(new Intent(this, AccountActivity.class)));
        Intent obs = getPackageManager().getLaunchIntentForPackage(VaultScanner.OBSIDIAN_PKG);
        if (obs != null) button("Abrir no Obsidian (histórico de versões e arquivos excluídos)", v -> startActivity(obs));
        section("Atividade recente");
        log = text("");
        log.setTypeface(Typeface.MONOSPACE);
        log.setTextSize(11);
        log.setTextIsSelectable(true);
        refresh();
        main.postDelayed(tick, 2000);
    }

    private void refresh() {
        if (status == null) return;
        long last = Prefs.lastSynced(this);
        String s = Prefs.state(this);
        if (last > 0) s += "\nÚltimo sync completo: " + new SimpleDateFormat("dd/MM HH:mm:ss", Locale.ROOT).format(new Date(last));
        if (Prefs.restarts(this) > 0) s += "\nReinícios do motor: " + Prefs.restarts(this);
        s += "\nVault: " + Prefs.vaultPath(this) + (Prefs.bidiConfirmed(this) ? "" : "\nModo inicial: só baixar");
        status.setText(s);
        if (log != null) log.setText(SyncService.tail(this, 200));
    }

    private void confirmBidi() {
        confirm("Sincronizar nos dois sentidos?",
            "A partir de agora as mudanças feitas neste aparelho (inclusive exclusões) vão para o servidor e para os outros aparelhos. Conflitos geram arquivo de conflito, sem perda.",
            "Ativar", () -> work("Gravando…", () -> {
                Map<String, String> o = new LinkedHashMap<>(); o.put("mode", "bidirectional");
                Ob.setConfig(this, Prefs.vaultPath(this), o);
                Prefs.setBidiConfirmed(this, true); SyncService.restart(this); return true;
            }, v -> render()));
    }
}
