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
    /** Chave do ob e rótulo (recurso). */
    static final Object[][] FILE_TYPES = {{"image", R.string.ft_image}, {"audio", R.string.ft_audio}, {"video", R.string.ft_video}, {"pdf", R.string.ft_pdf}, {"unsupported", R.string.ft_other}};
    static final Object[][] CONFIGS = {
        {"app", R.string.cfg_app}, {"appearance", R.string.cfg_appearance}, {"appearance-data", R.string.cfg_appearance_data},
        {"hotkey", R.string.cfg_hotkey}, {"core-plugin-data", R.string.cfg_core_plugin_data},
        {"community-plugin", R.string.cfg_community_plugin}, {"community-plugin-data", R.string.cfg_community_plugin_data}};
    static final String[] MODES = {"bidirectional", "pull-only", "mirror-remote"};
    static final String[] CONFLICTS = {"merge", "conflict"};

    private final Set<String> excludedNow = new LinkedHashSet<>();
    private LinearLayout exBox;
    private String path;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        page(getString(R.string.settings_title));
        if (demo()) { try { render(Demo.config()); } catch (Exception e) { alert(getString(R.string.demo_title), message(e)); } return; }
        if (!Prefs.configured(this)) { card(null); text(getString(R.string.set_up_vault_first)); end(); return; }
        work(getString(R.string.reading_settings), () -> Ob.config(this, Prefs.vaultPath(this)), this::render);
    }

    private static Set<String> set(JSONArray a) {
        Set<String> s = new LinkedHashSet<>();
        if (a != null) for (int i = 0; i < a.length(); i++) s.add(a.optString(i));
        return s;
    }

    private void render(JSONObject cfg) {
        page(getString(R.string.settings_title));
        path = demo() ? Demo.VAULT : Prefs.vaultPath(this);
        hint(cfg.optString("vaultName") + "  →  " + Folders.pretty(this, path)).setPadding(dp(4), dp(8), 0, 0);

        card(getString(R.string.lang_card));
        RadioGroup lang = radios(new String[]{getString(R.string.lang_system), getString(R.string.lang_en), getString(R.string.lang_pt)}, Lang.index());
        lang.setOnCheckedChangeListener((gr, id) -> { int i = sel(gr); if (i >= 0 && i != Lang.index()) Lang.apply(this, i); });
        end();

        card(getString(R.string.card_device));
        EditText dev = field(getString(R.string.device_name), false, getString(R.string.device_name_helper));
        dev.setText(cfg.optString("deviceName"));
        end();

        card(getString(R.string.card_direction));
        RadioGroup mode = radios(new String[]{
                getString(R.string.mode_bidi), getString(R.string.mode_pull), getString(R.string.mode_mirror)},
            Arrays.asList(MODES).indexOf(cfg.optString("syncMode", "bidirectional")));
        end();

        card(getString(R.string.card_conflicts));
        hint(getString(R.string.conflicts_hint));
        RadioGroup conflict = radios(new String[]{getString(R.string.conflict_merge), getString(R.string.conflict_file)},
            Arrays.asList(CONFLICTS).indexOf(cfg.optString("conflictStrategy", "merge")));
        end();

        Set<String> excluded = set(cfg.optJSONArray("excludedFolders"));
        excludedNow.clear();
        excludedNow.addAll(excluded);
        card(getString(R.string.card_excluded));
        hint(getString(R.string.excluded_hint));
        exBox = new LinearLayout(this);
        exBox.setOrientation(LinearLayout.VERTICAL);
        add(exBox, 8);
        fillExcluded();
        outlined(getString(R.string.add_folder), v -> browse(new File(path), getString(R.string.exclude_which), getString(R.string.exclude_this), rel -> { excludedNow.add(rel); fillExcluded(); }));
        end();

        card(getString(R.string.card_filetypes));
        hint(getString(R.string.filetypes_hint));
        Set<String> types = set(cfg.optJSONArray("fileTypes"));
        Map<String, CompoundButton> typeBoxes = new LinkedHashMap<>();
        for (Object[] t : FILE_TYPES) typeBoxes.put((String) t[0], toggle(getString((Integer) t[1]), types.contains((String) t[0])));
        end();

        card(getString(R.string.card_vaultcfg));
        hint(getString(R.string.vaultcfg_hint));
        Set<String> configs = set(cfg.optJSONArray("configs"));
        Map<String, CompoundButton> cfgBoxes = new LinkedHashMap<>();
        for (Object[] t : CONFIGS) cfgBoxes.put((String) t[0], toggle(getString((Integer) t[1]), configs.contains((String) t[0])));
        hint(getString(R.string.cfg_core_note)).setPadding(0, dp(8), 0, 0);
        end();

        Button save = wide(button(getString(R.string.save), v -> {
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
            if (demo()) { alert(getString(R.string.demo_title), getString(R.string.changes_fmt, String.valueOf(o))); return; }
            Runnable doSave = () -> work(getString(R.string.saving), () -> {
                Ob.setConfig(this, path, o);
                if ("bidirectional".equals(o.get("mode"))) Prefs.setBidiConfirmed(this, true);
                SyncService.restart(this);
                return true;
            }, x -> {
                Toast.makeText(this, getString(R.string.saved_toast), Toast.LENGTH_SHORT).show();
                finish();
            });
            if ("bidirectional".equals(o.get("mode")) && !Prefs.bidiConfirmed(this))
                confirm(getString(R.string.bidi_title), getString(R.string.bidi_msg2), getString(R.string.turn_on), doSave);
            else if ("mirror-remote".equals(o.get("mode")))
                confirm(getString(R.string.mirror_title), getString(R.string.mirror_msg), getString(R.string.mirror_yes), doSave);
            else doSave.run();
        }));
        ((LinearLayout.LayoutParams) save.getLayoutParams()).topMargin = dp(20);
    }

    private void fillExcluded() {
        exBox.removeAllViews();
        if (excludedNow.isEmpty()) {
            TextView t = new TextView(this);
            t.setText(getString(R.string.no_excluded));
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
            rm.setText(getString(R.string.remove));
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
