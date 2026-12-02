package io.github.gcp007ops.obsync;

import android.graphics.Typeface;
import android.os.Bundle;
import android.widget.TextView;

/** Atividade recente do motor de sync (fim do log), atualizada a cada 2 s. */
public class LogActivity extends Ui {
    private TextView log;
    private final Runnable tick = new Runnable() { @Override public void run() { log.setText(SyncService.tail(LogActivity.this, 300)); main.postDelayed(this, 2000); } };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        page("Atividade");
        card(null);
        hint("Últimas linhas do obsidian-headless. Mantenha pressionado para copiar.");
        log = text("");
        log.setTypeface(Typeface.MONOSPACE);
        log.setTextSize(12);
        log.setTextIsSelectable(true);
        end();
    }
    @Override protected void onResume() { super.onResume(); main.post(tick); }
    @Override protected void onPause() { super.onPause(); main.removeCallbacks(tick); }
}
