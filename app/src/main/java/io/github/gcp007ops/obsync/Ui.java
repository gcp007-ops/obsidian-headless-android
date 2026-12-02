package io.github.gcp007ops.obsync;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.*;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.TextViewCompat;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.color.DynamicColors;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.radiobutton.MaterialRadioButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import java.io.File;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Telas em código sobre Material 3: barra superior, coluna centralizada de largura limitada, cartões e tarefas em segundo plano. */
abstract class Ui extends AppCompatActivity {
    static final ExecutorService BG = Executors.newSingleThreadExecutor();
    static final int MAX_WIDTH_DP = 640;
    static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    final Handler main = new Handler(Looper.getMainLooper());
    LinearLayout col;
    private final Deque<LinearLayout> stack = new ArrayDeque<>();
    private Consumer<Uri> treeDone;
    private final ActivityResultLauncher<Uri> tree = registerForActivityResult(new ActivityResultContracts.OpenDocumentTree(), u -> {
        Consumer<Uri> d = treeDone; treeDone = null;
        if (d != null && u != null) d.accept(u);
    });

    @Override protected void onCreate(Bundle b) {
        DynamicColors.applyToActivityIfAvailable(this);
        super.onCreate(b);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(!night);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightNavigationBars(!night);
    }

    /** A tela inicial não tem seta de voltar. */
    boolean isRoot() { return false; }

    /** Só em build de depuração: telas alimentadas por dados de exemplo, para conferência visual sem conta. */
    /** Na demonstração, as telas abertas daqui também ficam em demonstração. */
    @Override public void startActivity(android.content.Intent i) {
        if (demo() && i.getComponent() != null && getPackageName().equals(i.getComponent().getPackageName())) i.putExtra("demo", true);
        super.startActivity(i);
    }

    boolean demo() { return (getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0 && getIntent().getBooleanExtra("demo", false); }

    void page(String title) {
        stack.clear();
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(color(com.google.android.material.R.attr.colorSurface));
        MaterialToolbar bar = new MaterialToolbar(this);
        bar.setTitle(title);
        if (!isRoot()) {
            bar.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material);
            bar.setNavigationIconTint(color(com.google.android.material.R.attr.colorOnSurface));
            bar.setNavigationContentDescription(getString(R.string.nav_back));
            bar.setNavigationOnClickListener(v -> finish());
        }
        FrameLayout barFrame = new FrameLayout(this);
        Column barCol = new Column(this, dp(MAX_WIDTH_DP));
        barCol.addView(bar, new LinearLayout.LayoutParams(MATCH, WRAP));
        barFrame.addView(barCol, new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.CENTER_HORIZONTAL));
        root.addView(barFrame, new LinearLayout.LayoutParams(MATCH, WRAP));
        ScrollView sv = new ScrollView(this);
        sv.setClipToPadding(false);
        FrameLayout frame = new FrameLayout(this);
        col = new Column(this, dp(MAX_WIDTH_DP));
        col.setPadding(dp(16), dp(4), dp(16), dp(32));
        frame.addView(col, new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.CENTER_HORIZONTAL));
        sv.addView(frame);
        root.addView(sv, new LinearLayout.LayoutParams(MATCH, 0, 1));
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, ins) -> {
            Insets s = ins.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets ime = ins.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(s.left, s.top, s.right, Math.max(s.bottom, ime.bottom));
            return WindowInsetsCompat.CONSUMED;
        });
        setContentView(root);
        ViewCompat.requestApplyInsets(root);
        setTitle(title);
    }

    /** Coluna que não passa de uma largura máxima: em tablet o conteúdo fica centralizado, não esticado. */
    static final class Column extends LinearLayout {
        final int max;
        Column(Context c, int max) { super(c); this.max = max; setOrientation(VERTICAL); }
        @Override protected void onMeasure(int w, int h) {
            if (MeasureSpec.getSize(w) > max) w = MeasureSpec.makeMeasureSpec(max, MeasureSpec.EXACTLY);
            super.onMeasure(w, h);
        }
    }

    int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    int color(int attr) { return MaterialColors.getColor(this, attr, Color.GRAY); }

    <T extends View> T add(T v, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, WRAP);
        p.topMargin = dp(top);
        col.addView(v, p);
        return v;
    }

    TextView styled(String s, int appearance, int top) {
        TextView t = new TextView(this);
        TextViewCompat.setTextAppearance(t, appearance);
        t.setText(s);
        return add(t, top);
    }
    TextView headline(String s) { return styled(s, com.google.android.material.R.style.TextAppearance_Material3_HeadlineSmall, 8); }
    TextView section(String s) { return styled(s, com.google.android.material.R.style.TextAppearance_Material3_TitleMedium, 0); }
    TextView text(String s) { return styled(s, com.google.android.material.R.style.TextAppearance_Material3_BodyLarge, 8); }
    TextView hint(String s) {
        TextView t = styled(s, com.google.android.material.R.style.TextAppearance_Material3_BodyMedium, 4);
        t.setTextColor(color(com.google.android.material.R.attr.colorOnSurfaceVariant));
        return t;
    }

    /** Abre um cartão: o que vier depois entra nele até end(). */
    MaterialCardView card(String title) {
        MaterialCardView c = new MaterialCardView(this);
        add(c, 12);
        LinearLayout in = new LinearLayout(this);
        in.setOrientation(LinearLayout.VERTICAL);
        in.setPadding(dp(16), dp(16), dp(16), dp(16));
        c.addView(in);
        stack.push(col);
        col = in;
        if (title != null) section(title);
        return c;
    }
    void end() { col = stack.pop(); }

    /** Linha horizontal de botões até end(). */
    void row() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        add(r, 8);
        stack.push(col);
        col = r;
    }

    private MaterialButton btn(String s, View.OnClickListener l, int style) {
        MaterialButton b = style == 0 ? new MaterialButton(this) : new MaterialButton(this, null, style);
        b.setText(s);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(WRAP, WRAP);
        if (col.getOrientation() == LinearLayout.HORIZONTAL) p.setMarginEnd(dp(8)); else p.topMargin = dp(8);
        col.addView(b, p);
        return b;
    }
    MaterialButton button(String s, View.OnClickListener l) { return btn(s, l, 0); }
    MaterialButton outlined(String s, View.OnClickListener l) { return btn(s, l, com.google.android.material.R.attr.materialButtonOutlinedStyle); }
    MaterialButton textButton(String s, View.OnClickListener l) { return btn(s, l, androidx.appcompat.R.attr.borderlessButtonStyle); }
    MaterialButton wide(MaterialButton b) { b.getLayoutParams().width = MATCH; return b; }

    EditText field(String label, boolean secret) { return field(label, secret, null); }
    EditText field(String label, boolean secret, String helper) {
        TextInputLayout til = new TextInputLayout(this);
        til.setHint(label);
        if (helper != null) til.setHelperText(helper);
        TextInputEditText e = new TextInputEditText(til.getContext());
        e.setSingleLine(true);
        e.setInputType(secret ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD : InputType.TYPE_CLASS_TEXT);
        e.setTypeface(Typeface.DEFAULT);   // a variação de senha troca a fonte por monoespaçada
        til.addView(e, new LinearLayout.LayoutParams(MATCH, WRAP));
        if (secret) til.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
        add(til, 12);
        return e;
    }
    static TextInputLayout box(EditText e) {
        for (ViewParent p = e.getParent(); p != null; p = p.getParent()) if (p instanceof TextInputLayout) return (TextInputLayout) p;
        return null;
    }

    CompoundButton toggle(String label, boolean v) {
        MaterialSwitch s = new MaterialSwitch(this);
        s.setText(label);
        s.setChecked(v);
        TextViewCompat.setTextAppearance(s, com.google.android.material.R.style.TextAppearance_Material3_BodyLarge);
        s.setMinHeight(dp(48));
        return add(s, 0);
    }
    CompoundButton check(String label, boolean v) {
        MaterialCheckBox c = new MaterialCheckBox(this);
        c.setText(label);
        c.setChecked(v);
        return add(c, 0);
    }
    RadioGroup radios(String[] labels, int selected) {
        RadioGroup g = new RadioGroup(this);
        for (int i = 0; i < labels.length; i++) {
            MaterialRadioButton r = new MaterialRadioButton(this);
            r.setId(View.generateViewId());   // id único por tela: ids repetidos entre grupos confundem a restauração ao recriar
            r.setTag(i);
            r.setSaveEnabled(false);          // a seleção vem da configuração, não do estado salvo
            int nl = labels[i].indexOf('\n');
            if (nl < 0) r.setText(labels[i]);
            else {   // segunda linha = descrição, menor e em cor secundária
                android.text.SpannableString sp = new android.text.SpannableString(labels[i]);
                sp.setSpan(new android.text.style.ForegroundColorSpan(color(com.google.android.material.R.attr.colorOnSurfaceVariant)), nl, labels[i].length(), 0);
                sp.setSpan(new android.text.style.RelativeSizeSpan(0.88f), nl, labels[i].length(), 0);
                r.setText(sp);
            }
            r.setPadding(r.getPaddingLeft(), dp(10), r.getPaddingRight(), dp(10));
            g.addView(r, new RadioGroup.LayoutParams(MATCH, WRAP));
        }
        if (selected >= 0 && selected < labels.length) g.check(g.getChildAt(selected).getId());
        g.setSaveEnabled(false);
        return add(g, 4);
    }
    static int sel(RadioGroup g) {
        int id = g.getCheckedRadioButtonId();
        View v = id < 0 ? null : g.findViewById(id);
        return v == null || !(v.getTag() instanceof Integer) ? -1 : (Integer) v.getTag();
    }

    /** Linha de lista tocável, com título, subtítulo e seta. */
    View listRow(String title, String sub, View.OnClickListener l) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(56));
        r.setPadding(dp(4), dp(8), dp(4), dp(8));
        TypedValue tv = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true);
        r.setBackgroundResource(tv.resourceId);
        r.setOnClickListener(l);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        TextViewCompat.setTextAppearance(t, com.google.android.material.R.style.TextAppearance_Material3_BodyLarge);
        t.setText(title);
        texts.addView(t);
        if (sub != null && !sub.isEmpty()) {
            TextView s = new TextView(this);
            TextViewCompat.setTextAppearance(s, com.google.android.material.R.style.TextAppearance_Material3_BodyMedium);
            s.setTextColor(color(com.google.android.material.R.attr.colorOnSurfaceVariant));
            s.setText(sub);
            texts.addView(s);
        }
        r.addView(texts, new LinearLayout.LayoutParams(0, WRAP, 1));
        TextView chev = new TextView(this);
        chev.setText("›");
        chev.setTextSize(24);
        chev.setTextColor(color(com.google.android.material.R.attr.colorOnSurfaceVariant));
        r.addView(chev);
        return add(r, 0);
    }

    /** Ponto colorido + título grande + linhas de detalhe; devolve [ponto, título, detalhe]. */
    View[] statusBlock() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        dot.setBackground(g);
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(dp(14), dp(14));
        dp.setMarginEnd(dp(12));
        r.addView(dot, dp);
        TextView t = new TextView(this);
        TextViewCompat.setTextAppearance(t, com.google.android.material.R.style.TextAppearance_Material3_HeadlineSmall);
        r.addView(t, new LinearLayout.LayoutParams(0, WRAP, 1));
        add(r, 0);
        TextView d = hint("");
        d.setPadding(dp(26), 0, 0, 0);
        return new View[]{dot, t, d};
    }
    static void dotColor(View dot, int c) { ((GradientDrawable) dot.getBackground()).setColor(c); }

    interface Job<T> { T run() throws Exception; }
    interface Done<T> { void ok(T v); }

    /** Roda no fundo com diálogo de espera; erro vira alerta legível. */
    <T> void work(String waiting, Job<T> job, Done<T> done) {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(dp(24), dp(24), dp(24), dp(8));
        CircularProgressIndicator pi = new CircularProgressIndicator(this);
        pi.setIndeterminate(true);
        l.addView(pi);
        TextView t = new TextView(this);
        TextViewCompat.setTextAppearance(t, com.google.android.material.R.style.TextAppearance_Material3_BodyLarge);
        t.setText(waiting);
        t.setPadding(dp(20), 0, 0, 0);
        l.addView(t);
        androidx.appcompat.app.AlertDialog pd = new MaterialAlertDialogBuilder(this).setView(l).setCancelable(false).show();
        BG.execute(() -> {
            try { T v = job.run(); main.post(() -> { dismiss(pd); if (!isFinishing()) done.ok(v); }); }
            catch (Exception e) { main.post(() -> { dismiss(pd); if (!isFinishing()) alert(getString(R.string.err_title), message(e)); }); }
        });
    }
    private static void dismiss(androidx.appcompat.app.AlertDialog d) { try { d.dismiss(); } catch (Exception ignored) {} }

    static String message(Exception e) {
        String m = e.getMessage();
        return m == null || m.isEmpty() ? e.getClass().getSimpleName() : m;
    }

    void alert(String title, String msg) { new MaterialAlertDialogBuilder(this).setTitle(title).setMessage(msg).setPositiveButton(getString(R.string.ok), null).show(); }

    void confirm(String title, String msg, String yes, Runnable onYes) {
        new MaterialAlertDialogBuilder(this).setTitle(title).setMessage(msg).setPositiveButton(yes, (d, w) -> onYes.run()).setNegativeButton(getString(R.string.cancel), null).show();
    }

    /** Seletor de pastas do sistema (armazenamento compartilhado). */
    void pickTree(Uri initial, Consumer<Uri> done) {
        treeDone = done;
        tree.launch(initial);
    }

    /** Navegador de subpastas dentro de root; devolve o caminho relativo escolhido. */
    void browse(File root, String title, String action, Consumer<String> picked) { browseAt(root, root, title, action, picked); }
    private void browseAt(File root, File cur, String title, String action, Consumer<String> picked) {
        List<String> subs = Folders.subfolders(cur);
        String rel = Folders.relative(root, cur);
        MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(this).setTitle(rel.isEmpty() ? title : rel);
        if (subs.isEmpty()) b.setMessage(getString(R.string.no_subfolders));
        else {
            String[] items = new String[subs.size()];
            for (int i = 0; i < items.length; i++) items[i] = "\uD83D\uDCC1  " + subs.get(i);
            b.setItems(items, (d, w) -> browseAt(root, new File(cur, subs.get(w)), title, action, picked));
        }
        if (!rel.isEmpty()) {
            b.setPositiveButton(action, (d, w) -> picked.accept(rel));
            b.setNeutralButton(getString(R.string.up), (d, w) -> browseAt(root, cur.getParentFile(), title, action, picked));
        }
        b.setNegativeButton(getString(R.string.cancel), null).show();
    }
}
