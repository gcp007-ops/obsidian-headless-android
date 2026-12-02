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
        page(getString(R.string.tile_label));
        List<Permissions.Need> miss = Permissions.missing(this);
        if (!miss.isEmpty()) {
            card(getString(R.string.perm_card));
            hint(getString(R.string.perm_hint));
            for (Permissions.Need n : miss) listRow(Permissions.title(this, n), Permissions.why(this, n), v -> Permissions.request(this, n));
            end();
            return;
        }
        if (!ObInstaller.installed(this)) {
            card(getString(R.string.setup_engine));
            hint(getString(R.string.setup_engine_hint));
            end();
            work(getString(R.string.downloading_ob), () -> { ObInstaller.ensureInstalled(this); return true; }, v -> render());
            return;
        }
        if (!Prefs.configured(this)) {
            card(null);
            headline(getString(R.string.welcome_title));
            text(getString(R.string.welcome_text));
            hint(getString(R.string.welcome_need));
            if (!VaultScanner.obsidianInstalled(this)) hint(getString(R.string.welcome_no_obsidian));
            button(getString(R.string.get_started), v -> work(getString(R.string.checking_account), () -> Ob.isLoggedIn(this),
                logged -> startActivity(new Intent(this, logged ? VaultActivity.class : AccountActivity.class))));
            end();
            return;
        }
        if (!Prefs.paused(this)) SyncService.start(this);
        String vault = Prefs.vaultPath(this);
        boolean paused = Prefs.paused(this);
        shownPaused = paused;
        shownSafety = Prefs.safetyPath(this);

        card(null);
        View[] s = statusBlock();
        dot = s[0]; stateView = (TextView) s[1]; detail = (TextView) s[2];
        row();
        button(paused ? getString(R.string.resume) : getString(R.string.pause), v -> {
            Prefs.setPaused(this, !paused);
            if (paused) SyncService.start(this); else SyncService.pause(this);
            main.postDelayed(this::render, 500);
        });
        if (!paused) outlined(getString(R.string.restart), v -> SyncService.restart(this));
        end();
        end();

        String unsafe = Prefs.safetyPath(this);
        if (!unsafe.isEmpty()) {
            card(getString(R.string.safety_card)).setCardBackgroundColor(color(com.google.android.material.R.attr.colorErrorContainer));
            hint(getString(R.string.safety_hint, unsafe));
            row();
            button(getString(R.string.safety_resume), v -> confirm(getString(R.string.safety_resume_confirm), getString(R.string.safety_resume_msg),
                getString(R.string.resume), () -> { Prefs.setPaused(this, false); SyncService.start(this); main.postDelayed(this::render, 500); }));
            Intent ob = getPackageManager().getLaunchIntentForPackage(VaultScanner.OBSIDIAN_PKG);
            if (ob != null) outlined(getString(R.string.row_open_obsidian), v -> startActivity(ob));
            end();
            end();
        }
        if (CorePlugins.isSyncEnabled(new File(vault))) {
            card(getString(R.string.obsync_on_card)).setCardBackgroundColor(color(com.google.android.material.R.attr.colorErrorContainer));
            hint(getString(R.string.obsync_on_hint));
            button(getString(R.string.obsync_off_button), v -> confirm(getString(R.string.obsync_off_confirm),
                getString(R.string.obsync_off_msg), getString(R.string.turn_off),
                () -> work(getString(R.string.saving), () -> { CorePlugins.disableSync(new File(vault)); return true; }, x -> render())));
            end();
        }
        if (!Prefs.bidiConfirmed(this) && Prefs.lastSynced(this) > 0) {
            card(getString(R.string.first_load_done));
            hint(getString(R.string.first_load_hint));
            button(getString(R.string.enable_upload), v -> confirmBidi());
            end();
        }

        if (KeepAlive.samsung() && !Prefs.keepAliveDone(this)) {
            card(getString(R.string.keepalive_title));
            hint(getString(R.string.keepalive_hint));
            hint(KeepAlive.steps(this)).setPadding(0, dp(8), 0, 0);
            row();
            button(getString(R.string.keepalive_open), v -> KeepAlive.open(this));
            textButton(getString(R.string.keepalive_done), v -> { Prefs.setKeepAliveDone(this, true); render(); });
            end();
            end();
        }

        card(null);
        listRow(getString(R.string.row_settings), getString(R.string.row_settings_sub), v -> startActivity(new Intent(this, SettingsActivity.class)));
        listRow(getString(R.string.row_vault), Folders.pretty(this, vault), v -> startActivity(new Intent(this, VaultActivity.class)));
        listRow(getString(R.string.row_account), Prefs.account(this), v -> startActivity(new Intent(this, AccountActivity.class)));
        listRow(getString(R.string.row_activity), getString(R.string.row_activity_sub), v -> startActivity(new Intent(this, LogActivity.class)));
        Intent obs = getPackageManager().getLaunchIntentForPackage(VaultScanner.OBSIDIAN_PKG);
        if (KeepAlive.samsung() && Prefs.keepAliveDone(this))
            listRow(getString(R.string.keepalive_title), getString(R.string.keepalive_row_sub), v -> confirm(getString(R.string.keepalive_title), KeepAlive.steps(this), getString(R.string.keepalive_open), () -> KeepAlive.open(this)));
        if (obs != null) listRow(getString(R.string.row_open_obsidian), getString(R.string.row_open_obsidian_sub), v -> startActivity(obs));
        end();
        refresh();
        main.removeCallbacks(tick);
        main.postDelayed(tick, 2000);
    }

    private boolean shownPaused;
    private String shownSafety = "";

    private void refresh() {
        if (dot == null) return;
        // pausa ou trava mudaram fora desta tela (serviço, bloco, notificação): redesenha os cartões
        if (Prefs.paused(this) != shownPaused || !Prefs.safetyPath(this).equals(shownSafety)) { render(); return; }
        Status st = Prefs.status(this);
        boolean paused = Prefs.paused(this);
        int c;
        if (st.is(Status.Code.SAFETY) || !Prefs.safetyPath(this).isEmpty()) c = color(androidx.appcompat.R.attr.colorError);
        else if (paused) c = color(com.google.android.material.R.attr.colorOutline);
        else if (st.is(Status.Code.ERROR) || st.is(Status.Code.WAITING) || st.is(Status.Code.STOPPED)) c = color(androidx.appcompat.R.attr.colorError);
        else if (st.is(Status.Code.SYNCED)) c = 0xFF2E7D32;
        else c = color(androidx.appcompat.R.attr.colorPrimary);
        dotColor(dot, c);
        String extra = st.is(Status.Code.ERROR) && !st.detail.isEmpty() ? st.detail : null;
        stateView.setText(st.title(this));
        List<String> l = new ArrayList<>();
        if (extra != null) l.add(extra);
        long last = Prefs.lastSynced(this);
        l.add(last > 0 ? getString(R.string.last_sync, when(last)) : getString(R.string.no_first_sync));
        if (!Prefs.bidiConfirmed(this)) l.add(getString(R.string.download_only));
        if (Prefs.restarts(this) > 0) l.add(getString(R.string.engine_restarts, Prefs.restarts(this)));
        detail.setText(String.join("\n", l));
    }

    private String when(long t) {
        Calendar a = Calendar.getInstance(), b = Calendar.getInstance();
        b.setTimeInMillis(t);
        boolean today = a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
        Locale loc = getResources().getConfiguration().getLocales().get(0);
        String time = new SimpleDateFormat("HH:mm", loc).format(new Date(t));
        if (today) return getString(R.string.when_today, time);
        return getString(R.string.when_date, new SimpleDateFormat(getString(R.string.when_date_pattern), loc).format(new Date(t)), time);
    }

    private void confirmBidi() {
        confirm(getString(R.string.bidi_title),
            getString(R.string.bidi_msg),
            getString(R.string.turn_on), () -> work(getString(R.string.saving), () -> {
                Map<String, String> o = new LinkedHashMap<>(); o.put("mode", "bidirectional");
                Ob.setConfig(this, Prefs.vaultPath(this), o);
                Prefs.setBidiConfirmed(this, true); SyncService.restart(this); return true;
            }, v -> render()));
    }
}
