package io.github.gcp007ops.obsync;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Telas em código, sem dependências: coluna rolável e utilitários de tarefa em segundo plano. */
abstract class Ui extends Activity {
    static final ExecutorService BG = Executors.newSingleThreadExecutor();
    final Handler main = new Handler(Looper.getMainLooper());
    LinearLayout col;

    void page(String title) {
        ScrollView sv = new ScrollView(this);
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        col.setPadding(pad, dp(32), pad, pad);
        sv.addView(col);
        setContentView(sv);
        setTitle(title);
        TextView h = text(title); h.setTextSize(22); h.setTypeface(Typeface.DEFAULT_BOLD);
    }

    int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    TextView text(String s) { TextView t = new TextView(this); t.setText(s); t.setTextSize(15); t.setPadding(0, dp(6), 0, dp(6)); col.addView(t); return t; }
    TextView section(String s) { TextView t = text(s); t.setTypeface(Typeface.DEFAULT_BOLD); t.setTextSize(17); t.setPadding(0, dp(18), 0, dp(4)); return t; }
    Button button(String s, View.OnClickListener l) { Button b = new Button(this); b.setText(s); b.setAllCaps(false); b.setOnClickListener(l); col.addView(b); return b; }
    EditText field(String hint, boolean secret) {
        EditText e = new EditText(this); e.setHint(hint); e.setSingleLine(true);
        e.setInputType(secret ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD : InputType.TYPE_CLASS_TEXT);
        col.addView(e); return e;
    }
    CheckBox check(String s, boolean v) { CheckBox c = new CheckBox(this); c.setText(s); c.setChecked(v); col.addView(c); return c; }
    RadioGroup radios(String[] labels, int selected) {
        RadioGroup g = new RadioGroup(this);
        for (int i = 0; i < labels.length; i++) { RadioButton r = new RadioButton(this); r.setId(1000 + i); r.setText(labels[i]); g.addView(r); }
        if (selected >= 0) g.check(1000 + selected);
        col.addView(g); return g;
    }
    static int sel(RadioGroup g) { return g.getCheckedRadioButtonId() - 1000; }

    interface Job<T> { T run() throws Exception; }
    interface Done<T> { void ok(T v); }

    /** Roda no fundo com diálogo de espera; erro vira alerta legível. */
    <T> void work(String waiting, Job<T> job, Done<T> done) {
        ProgressDialogLite pd = new ProgressDialogLite(this, waiting);
        BG.execute(() -> {
            try { T v = job.run(); main.post(() -> { pd.dismiss(); if (!isFinishing()) done.ok(v); }); }
            catch (Exception e) { main.post(() -> { pd.dismiss(); if (!isFinishing()) alert("Não deu certo", message(e)); }); }
        });
    }

    static String message(Exception e) {
        String m = e.getMessage();
        return m == null || m.isEmpty() ? e.getClass().getSimpleName() : m;
    }

    void alert(String title, String msg) { new AlertDialog.Builder(this).setTitle(title).setMessage(msg).setPositiveButton("OK", null).show(); }

    void confirm(String title, String msg, String yes, Runnable onYes) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(msg).setPositiveButton(yes, (d, w) -> onYes.run()).setNegativeButton("Cancelar", null).show();
    }

    static final class ProgressDialogLite {
        final AlertDialog d;
        ProgressDialogLite(Activity a, String msg) {
            LinearLayout l = new LinearLayout(a); l.setPadding(48, 48, 48, 48);
            l.addView(new ProgressBar(a));
            TextView t = new TextView(a); t.setText(msg); t.setPadding(32, 0, 0, 0); l.addView(t);
            d = new AlertDialog.Builder(a).setView(l).setCancelable(false).show();
        }
        void dismiss() { try { d.dismiss(); } catch (Exception ignored) {} }
    }
}
