package io.github.gcp007ops.obsync;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;

/** Tela inicial: permissões, preparo do motor, situação do sync e atalhos. */
public class MainActivity extends Ui {
    private View dot;
    private TextView stateView, detail;
    private final Runnable tick = new Runnable() { @Override public void run() { refresh(); main.postDelayed(this, 2000); } };

    @Override boolean isRoot() { return true; }
    @Override protected void onResume() { super.onResume(); render(); }
    @Override protected void onPause() { super.onPause(); main.removeCallbacks(tick); }

    private void render() {
        main.removeCallbacks(tick);
        dot = null;
        page("Obsidian Sync");
        List<Permissions.Need> miss = Permissions.missing(this);
        if (!miss.isEmpty()) {
            card("Permissões necessárias");
            hint("O sync em segundo plano depende destas autorizações. Toque em cada uma e volte para cá.");
            for (Permissions.Need n : miss) listRow(Permissions.title(n), Permissions.why(n), v -> Permissions.request(this, n));
            end();
            return;
        }
        if (!ObInstaller.installed(this)) {
            card("Preparando o motor de sync");
            hint("Download único do obsidian-headless (alguns MB).");
            end();
            work("Baixando o obsidian-headless…", () -> { ObInstaller.ensureInstalled(this); return true; }, v -> render());
            return;
        }
        if (!Prefs.configured(this)) {
            card(null);
            headline("Sync do Obsidian em segundo plano");
            text("Mantém uma vault deste aparelho sincronizada com o Obsidian Sync o tempo todo, mesmo com o Obsidian fechado.");
            hint("Você vai precisar da conta Obsidian com assinatura do Sync e, se o cofre for criptografado de ponta a ponta, da senha de criptografia.");
            if (!VaultScanner.obsidianInstalled(this)) hint("O app Obsidian não está instalado. O sync funciona sem ele, mas você não verá as notas.");
            button("Começar", v -> work("Verificando a conta…", () -> Ob.isLoggedIn(this),
                logged -> startActivity(new Intent(this, logged ? VaultActivity.class : AccountActivity.class))));
            end();
            return;
        }
        if (!Prefs.paused(this)) SyncService.start(this);
        String vault = Prefs.vaultPath(this);
        boolean paused = Prefs.paused(this);

        card(null);
        View[] s = statusBlock();
        dot = s[0]; stateView = (TextView) s[1]; detail = (TextView) s[2];
        row();
        button(paused ? "Retomar" : "Pausar", v -> {
            Prefs.setPaused(this, !paused);
            if (paused) SyncService.start(this); else SyncService.pause(this);
            main.postDelayed(this::render, 500);
        });
        if (!paused) outlined("Reiniciar", v -> SyncService.restart(this));
        end();
        end();

        if (CorePlugins.isSyncEnabled(new File(vault))) {
            card("Sync do Obsidian ligado nesta vault").setCardBackgroundColor(color(com.google.android.material.R.attr.colorErrorContainer));
            hint("Dois sincronizadores na mesma pasta geram conflitos e duplicatas. Feche o Obsidian antes de desligar: ele pode regravar a opção.");
            button("Desligar o Sync do Obsidian", v -> confirm("Desligar o Sync do Obsidian?",
                "Este app passa a ser o único sincronizador desta vault.", "Desligar",
                () -> work("Gravando…", () -> { CorePlugins.disableSync(new File(vault)); return true; }, x -> render())));
            end();
        }
        if (!Prefs.bidiConfirmed(this) && Prefs.lastSynced(this) > 0) {
            card("Primeira carga concluída");
            hint("Até agora este aparelho só baixou do servidor. Para que as mudanças feitas aqui também subam, ative o envio.");
            button("Ativar envio deste aparelho", v -> confirmBidi());
            end();
        }

        if (KeepAlive.samsung() && !Prefs.keepAliveDone(this)) {
            card("Manter o sync ativo");
            hint("A Samsung pode suspender apps em segundo plano por conta própria. Coloque o Obsidian Sync na lista dos que nunca entram em suspensão.");
            hint(KeepAlive.STEPS).setPadding(0, dp(8), 0, 0);
            row();
            button("Abrir Bateria", v -> KeepAlive.open(this));
            textButton("Já fiz", v -> { Prefs.setKeepAliveDone(this, true); render(); });
            end();
            end();
        }

        card(null);
        listRow("Configurações do sync", "Sentido, conflitos, pastas excluídas, tipos de arquivo", v -> startActivity(new Intent(this, SettingsActivity.class)));
        listRow("Cofre e pasta", Folders.pretty(vault), v -> startActivity(new Intent(this, VaultActivity.class)));
        listRow("Conta", Prefs.account(this), v -> startActivity(new Intent(this, AccountActivity.class)));
        listRow("Atividade", "O que o motor de sync está fazendo", v -> startActivity(new Intent(this, LogActivity.class)));
        Intent obs = getPackageManager().getLaunchIntentForPackage(VaultScanner.OBSIDIAN_PKG);
        if (KeepAlive.samsung() && Prefs.keepAliveDone(this))
            listRow("Manter o sync ativo", "Apps que nunca entram em suspensão (Samsung)", v -> confirm("Manter o sync ativo", KeepAlive.STEPS, "Abrir Bateria", () -> KeepAlive.open(this)));
        if (obs != null) listRow("Abrir o Obsidian", "Histórico de versões e arquivos excluídos ficam lá", v -> startActivity(obs));
        end();
        refresh();
        main.postDelayed(tick, 2000);
    }

    private void refresh() {
        if (dot == null) return;
        String st = Prefs.state(this);
        boolean paused = Prefs.paused(this);
        int c;
        if (paused) c = color(com.google.android.material.R.attr.colorOutline);
        else if (st.startsWith("Erro") || st.startsWith("Aguardando") || st.equals("Parado")) c = color(androidx.appcompat.R.attr.colorError);
        else if (st.equals("Sincronizado")) c = 0xFF2E7D32;
        else c = color(androidx.appcompat.R.attr.colorPrimary);
        dotColor(dot, c);
        String title = st, extra = null;
        int colon = st.indexOf(": ");
        if (st.startsWith("Erro") && colon > 0) { title = "Erro"; extra = st.substring(colon + 2); }
        stateView.setText(title);
        List<String> l = new ArrayList<>();
        if (extra != null) l.add(extra);
        long last = Prefs.lastSynced(this);
        l.add(last > 0 ? "Último sync completo: " + when(last) : "Ainda não completou o primeiro sync");
        if (!Prefs.bidiConfirmed(this)) l.add("Só baixando do servidor (primeira carga)");
        if (Prefs.restarts(this) > 0) l.add("Reinícios do motor: " + Prefs.restarts(this));
        detail.setText(String.join("\n", l));
    }

    static String when(long t) {
        Calendar a = Calendar.getInstance(), b = Calendar.getInstance();
        b.setTimeInMillis(t);
        boolean today = a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
        return new SimpleDateFormat(today ? "'hoje às' HH:mm" : "dd/MM 'às' HH:mm", Locale.ROOT).format(new Date(t));
    }

    private void confirmBidi() {
        confirm("Sincronizar nos dois sentidos?",
            "A partir de agora as mudanças feitas neste aparelho, inclusive exclusões, vão para o servidor e para os outros aparelhos. Conflitos geram arquivo de conflito, sem perda.",
            "Ativar", () -> work("Gravando…", () -> {
                Map<String, String> o = new LinkedHashMap<>(); o.put("mode", "bidirectional");
                Ob.setConfig(this, Prefs.vaultPath(this), o);
                Prefs.setBidiConfirmed(this, true); SyncService.restart(this); return true;
            }, v -> render()));
    }
}
