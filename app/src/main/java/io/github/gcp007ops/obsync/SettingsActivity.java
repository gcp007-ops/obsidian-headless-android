package io.github.gcp007ops.obsync;

import android.os.Bundle;
import android.view.View;
import android.widget.*;
import java.io.File;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;

/** As opções do Sync do Obsidian que o obsidian-headless expõe (sync-config). */
public class SettingsActivity extends Ui {
    static final String[][] FILE_TYPES = {{"image", "Imagens"}, {"audio", "Áudio"}, {"video", "Vídeos"}, {"pdf", "PDFs"}, {"unsupported", "Todos os outros tipos"}};
    static final String[][] CONFIGS = {
        {"app", "Configurações principais"}, {"appearance", "Configurações de aparência"}, {"appearance-data", "Temas e snippets"},
        {"hotkey", "Atalhos de teclado"}, {"core-plugin-data", "Configurações dos plugins core"},
        {"community-plugin", "Lista de plugins da comunidade ativos"}, {"community-plugin-data", "Plugins da comunidade instalados"}};
    static final String[] MODES = {"bidirectional", "pull-only", "mirror-remote"};
    static final String[] CONFLICTS = {"merge", "conflict"};

    private final Set<String> excludedNow = new LinkedHashSet<>();
    private LinearLayout exBox;
    private String path;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        page("Configurações do sync");
        if (demo()) { try { render(Demo.config()); } catch (Exception e) { alert("Demonstração", message(e)); } return; }
        if (!Prefs.configured(this)) { card(null); text("Configure uma vault primeiro."); end(); return; }
        work("Lendo a configuração…", () -> Ob.config(this, Prefs.vaultPath(this)), this::render);
    }

    private static Set<String> set(JSONArray a) {
        Set<String> s = new LinkedHashSet<>();
        if (a != null) for (int i = 0; i < a.length(); i++) s.add(a.optString(i));
        return s;
    }

    private void render(JSONObject cfg) {
        page("Configurações do sync");
        path = demo() ? Demo.VAULT : Prefs.vaultPath(this);
        hint(cfg.optString("vaultName") + "  →  " + Folders.pretty(path)).setPadding(dp(4), dp(8), 0, 0);

        card("Este aparelho");
        EditText dev = field("Nome do aparelho", false, "Aparece no histórico de versões do Obsidian.");
        dev.setText(cfg.optString("deviceName"));
        end();

        card("Sentido do sync");
        RadioGroup mode = radios(new String[]{
                "Nos dois sentidos\nO que muda aqui sobe; o que muda nos outros aparelhos desce.",
                "Só baixar\nMudanças feitas aqui não sobem para o servidor.",
                "Espelhar o servidor\nDesfaz mudanças feitas aqui para ficar igual ao servidor."},
            Arrays.asList(MODES).indexOf(cfg.optString("syncMode", "bidirectional")));
        end();

        card("Conflitos");
        hint("Quando a mesma nota muda em dois aparelhos antes do sync.");
        RadioGroup conflict = radios(new String[]{"Mesclar automaticamente", "Criar arquivo de conflito (nada se perde)"},
            Arrays.asList(CONFLICTS).indexOf(cfg.optString("conflictStrategy", "merge")));
        end();

        Set<String> excluded = set(cfg.optJSONArray("excludedFolders"));
        excludedNow.clear();
        excludedNow.addAll(excluded);
        card("Pastas excluídas");
        hint("Não são sincronizadas neste aparelho.");
        exBox = new LinearLayout(this);
        exBox.setOrientation(LinearLayout.VERTICAL);
        add(exBox, 8);
        fillExcluded();
        outlined("Adicionar pasta…", v -> browse(new File(path), "Excluir qual pasta?", "Excluir esta", rel -> { excludedNow.add(rel); fillExcluded(); }));
        end();

        card("Tipos de arquivo");
        hint("Notas (.md) e pastas sempre sincronizam. Escolha o que mais entra.");
        Set<String> types = set(cfg.optJSONArray("fileTypes"));
        Map<String, CompoundButton> typeBoxes = new LinkedHashMap<>();
        for (String[] t : FILE_TYPES) typeBoxes.put(t[0], toggle(t[1], types.contains(t[0])));
        end();

        card("Configurações da vault (.obsidian)");
        hint("Com o Obsidian aberto neste aparelho, ele pode regravar estes arquivos. Deixe desligado se não precisar.");
        Set<String> configs = set(cfg.optJSONArray("configs"));
        Map<String, CompoundButton> cfgBoxes = new LinkedHashMap<>();
        for (String[] t : CONFIGS) cfgBoxes.put(t[0], toggle(t[1], configs.contains(t[0])));
        hint("A lista de plugins core ativos não é sincronizada: ela inclui o próprio Sync do Obsidian, que fica desligado neste aparelho e ligado nos outros.").setPadding(0, dp(8), 0, 0);
        end();

        Button save = wide(button("Salvar", v -> {
            Map<String, String> o = new LinkedHashMap<>();
            String d = dev.getText().toString().trim();
            if (!d.isEmpty() && !d.equals(cfg.optString("deviceName"))) o.put("device-name", d);
            String m = sel(mode) >= 0 ? MODES[sel(mode)] : cfg.optString("syncMode");
            if (!m.equals(cfg.optString("syncMode"))) o.put("mode", m);
            String c = sel(conflict) >= 0 ? CONFLICTS[sel(conflict)] : cfg.optString("conflictStrategy");
            if (!c.equals(cfg.optString("conflictStrategy"))) o.put("conflict-strategy", c);
            if (!excludedNow.equals(excluded)) o.put("excluded-folders", String.join(",", excludedNow));
            Set<String> ft = checked(typeBoxes);
            if (!ft.equals(types)) o.put("file-types", String.join(",", ft));
            Set<String> cf = checked(cfgBoxes);
            Set<String> was = new LinkedHashSet<>(configs);
            was.remove(ConfigCategories.BLOCKED);
            if (!cf.equals(was)) o.put("configs", String.join(",", cf));
            if (o.isEmpty()) { finish(); return; }
            if (demo()) { alert("Demonstração", "Mudanças: " + o); return; }
            Runnable doSave = () -> work("Gravando…", () -> {
                Ob.setConfig(this, path, o);
                if ("bidirectional".equals(o.get("mode"))) Prefs.setBidiConfirmed(this, true);
                SyncService.restart(this);
                return true;
            }, x -> {
                Toast.makeText(this, "Configuração salva; o sync foi reiniciado.", Toast.LENGTH_SHORT).show();
                finish();
            });
            if ("bidirectional".equals(o.get("mode")) && !Prefs.bidiConfirmed(this))
                confirm("Sincronizar nos dois sentidos?", "As mudanças deste aparelho, inclusive exclusões, passam a ir para o servidor e para os outros aparelhos.", "Ativar", doSave);
            else if ("mirror-remote".equals(o.get("mode")))
                confirm("Espelhar o servidor?", "Qualquer mudança feita neste aparelho será desfeita para ficar igual ao servidor.", "Usar espelho", doSave);
            else doSave.run();
        }));
        ((LinearLayout.LayoutParams) save.getLayoutParams()).topMargin = dp(20);
    }

    private void fillExcluded() {
        exBox.removeAllViews();
        if (excludedNow.isEmpty()) {
            TextView t = new TextView(this);
            t.setText("Nenhuma pasta excluída.");
            t.setTextColor(color(com.google.android.material.R.attr.colorOnSurfaceVariant));
            exBox.addView(t);
            return;
        }
        for (String f : excludedNow) {
            LinearLayout r = new LinearLayout(this);
            r.setGravity(android.view.Gravity.CENTER_VERTICAL);
            TextView t = new TextView(this);
            androidx.core.widget.TextViewCompat.setTextAppearance(t, com.google.android.material.R.style.TextAppearance_Material3_BodyLarge);
            t.setText("\uD83D\uDCC1  " + f);
            r.addView(t, new LinearLayout.LayoutParams(0, WRAP, 1));
            Button rm = new com.google.android.material.button.MaterialButton(this, null, androidx.appcompat.R.attr.borderlessButtonStyle);
            rm.setText("Remover");
            rm.setOnClickListener(v -> { excludedNow.remove(f); fillExcluded(); });
            r.addView(rm);
            exBox.addView(r);
        }
    }

    private static Set<String> checked(Map<String, CompoundButton> m) {
        Set<String> s = new LinkedHashSet<>();
        for (Map.Entry<String, CompoundButton> e : m.entrySet()) if (e.getValue().isChecked()) s.add(e.getKey());
        return s;
    }
}
