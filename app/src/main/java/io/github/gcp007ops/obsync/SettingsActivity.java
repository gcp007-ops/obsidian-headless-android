package io.github.gcp007ops.obsync;

import android.os.Bundle;
import android.widget.*;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;

/** As opções do Sync do Obsidian que o obsidian-headless expõe (sync-config). */
public class SettingsActivity extends Ui {
    static final String[][] FILE_TYPES = {{"image", "Imagens"}, {"audio", "Áudio"}, {"video", "Vídeos"}, {"pdf", "PDFs"}, {"unsupported", "Todos os outros tipos"}};
    static final String[][] CONFIGS = {
        {"app", "Configurações principais"}, {"appearance", "Configurações de aparência"}, {"appearance-data", "Temas e snippets"},
        {"hotkey", "Atalhos de teclado"}, {"core-plugin", "Lista de plugins core ativos"}, {"core-plugin-data", "Configurações dos plugins core"},
        {"community-plugin", "Lista de plugins da comunidade ativos"}, {"community-plugin-data", "Plugins da comunidade instalados"}};
    static final String[] MODES = {"bidirectional", "pull-only", "mirror-remote"};
    static final String[] CONFLICTS = {"merge", "conflict"};

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        page("Configurações do sync");
        if (!Prefs.configured(this)) { text("Configure uma vault primeiro."); return; }
        work("Lendo a configuração…", () -> Ob.config(this, Prefs.vaultPath(this)), this::render);
    }

    private static Set<String> set(JSONArray a) {
        Set<String> s = new LinkedHashSet<>();
        if (a != null) for (int i = 0; i < a.length(); i++) s.add(a.optString(i));
        return s;
    }

    private void render(JSONObject cfg) {
        page("Configurações do sync");
        String path = Prefs.vaultPath(this);
        text("Cofre: " + cfg.optString("vaultName") + "\nPasta: " + path);

        section("Nome do dispositivo");
        EditText dev = field("Nome que aparece no histórico de versões", false);
        dev.setText(cfg.optString("deviceName"));

        section("Sentido do sync");
        RadioGroup mode = radios(new String[]{"Nos dois sentidos", "Só baixar (ignora mudanças locais)", "Espelhar o servidor (desfaz mudanças locais)"},
            Arrays.asList(MODES).indexOf(cfg.optString("syncMode", "bidirectional")));

        section("Conflitos");
        RadioGroup conflict = radios(new String[]{"Mesclar automaticamente", "Criar arquivo de conflito"},
            Arrays.asList(CONFLICTS).indexOf(cfg.optString("conflictStrategy", "merge")));

        section("Pastas excluídas");
        Set<String> excluded = set(cfg.optJSONArray("excludedFolders"));
        Map<String, CheckBox> folderBoxes = new LinkedHashMap<>();
        for (String f : VaultScanner.topFolders(path)) folderBoxes.put(f, check(f, excluded.contains(f)));
        List<String> others = new ArrayList<>();
        for (String f : excluded) if (!folderBoxes.containsKey(f)) others.add(f);
        EditText extra = field("Subpastas (ex.: Pasta/Sub), separadas por vírgula", false);
        extra.setText(String.join(", ", others));

        section("Sincronização seletiva (tipos de arquivo além de notas)");
        Set<String> types = set(cfg.optJSONArray("fileTypes"));
        Map<String, CheckBox> typeBoxes = new LinkedHashMap<>();
        for (String[] t : FILE_TYPES) typeBoxes.put(t[0], check(t[1], types.contains(t[0])));

        section("Sincronizar configurações da vault (.obsidian)");
        text("Com o Obsidian aberto neste aparelho, ele pode regravar estes arquivos. Deixe desligado se não precisar.");
        Set<String> configs = set(cfg.optJSONArray("configs"));
        Map<String, CheckBox> cfgBoxes = new LinkedHashMap<>();
        for (String[] t : CONFIGS) cfgBoxes.put(t[0], check(t[1], configs.contains(t[0])));

        button("Salvar", v -> {
            Map<String, String> o = new LinkedHashMap<>();
            String d = dev.getText().toString().trim();
            if (!d.isEmpty() && !d.equals(cfg.optString("deviceName"))) o.put("device-name", d);
            String m = sel(mode) >= 0 ? MODES[sel(mode)] : cfg.optString("syncMode");
            if (!m.equals(cfg.optString("syncMode"))) o.put("mode", m);
            String c = sel(conflict) >= 0 ? CONFLICTS[sel(conflict)] : cfg.optString("conflictStrategy");
            if (!c.equals(cfg.optString("conflictStrategy"))) o.put("conflict-strategy", c);
            Set<String> ex = new LinkedHashSet<>();
            for (Map.Entry<String, CheckBox> e : folderBoxes.entrySet()) if (e.getValue().isChecked()) ex.add(e.getKey());
            for (String s : extra.getText().toString().split(",")) { s = s.trim().replaceAll("^/+|/+$", ""); if (!s.isEmpty()) ex.add(s); }
            if (!ex.equals(excluded)) o.put("excluded-folders", String.join(",", ex));
            Set<String> ft = checked(typeBoxes);
            if (!ft.equals(types)) o.put("file-types", String.join(",", ft));
            Set<String> cf = checked(cfgBoxes);
            if (!cf.equals(configs)) o.put("configs", String.join(",", cf));
            if (o.isEmpty()) { finish(); return; }
            Runnable save = () -> work("Gravando…", () -> {
                Ob.setConfig(this, path, o);
                if ("bidirectional".equals(o.get("mode"))) Prefs.setBidiConfirmed(this, true);
                SyncService.restart(this);
                return true;
            }, x -> {
                Toast.makeText(this, "Configuração salva; o sync foi reiniciado.", Toast.LENGTH_SHORT).show();
                finish();
            });
            if ("bidirectional".equals(o.get("mode")) && !Prefs.bidiConfirmed(this))
                confirm("Sincronizar nos dois sentidos?", "As mudanças deste aparelho, inclusive exclusões, passam a ir para o servidor e para os outros aparelhos.", "Ativar", save);
            else if ("mirror-remote".equals(o.get("mode")))
                confirm("Espelhar o servidor?", "Qualquer mudança feita neste aparelho será desfeita para ficar igual ao servidor.", "Usar espelho", save);
            else save.run();
        });
    }

    private static Set<String> checked(Map<String, CheckBox> m) {
        Set<String> s = new LinkedHashSet<>();
        for (Map.Entry<String, CheckBox> e : m.entrySet()) if (e.getValue().isChecked()) s.add(e.getKey());
        return s;
    }
}
