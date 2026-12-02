package io.github.gcp007ops.obsync;

import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Bloco nas Configurações Rápidas: mostra o estado e alterna pausa. */
public class SyncTile extends TileService {
    @Override public void onStartListening() { refresh(); }

    @Override public void onClick() {
        if (!Prefs.configured(this)) return;
        boolean pause = !Prefs.paused(this);
        Prefs.setPaused(this, pause);
        if (pause) SyncService.pause(this); else SyncService.start(this);
        Prefs.setStatus(this, pause ? "Pausado" : "Iniciando…", Prefs.lastSynced(this), Prefs.restarts(this));
        refresh();
    }

    private void refresh() {
        Tile t = getQsTile();
        if (t == null) return;
        t.setLabel("Obsidian Sync");
        String st = Prefs.state(this);
        long last = Prefs.lastSynced(this);
        if (!Prefs.configured(this)) { t.setState(Tile.STATE_UNAVAILABLE); t.setSubtitle("Não configurado"); }
        else if (Prefs.paused(this)) { t.setState(Tile.STATE_INACTIVE); t.setSubtitle("Pausado"); }
        else {
            t.setState(Tile.STATE_ACTIVE);
            t.setSubtitle(st.startsWith("Sincronizado") && last > 0 ? "Sincronizado " + new SimpleDateFormat("HH:mm", Locale.ROOT).format(new Date(last)) : st);
        }
        t.updateTile();
    }
}
