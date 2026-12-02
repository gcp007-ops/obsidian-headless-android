package io.github.gcp007ops.obsync;

import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.widget.*;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import java.io.File;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;

/** Escolher, criar e desconectar o cofre remoto e a pasta local. */
public class VaultActivity extends Ui {
    private String chosen;
    private TextView chosenView, chosenHint;

    @Override protected void onCreate(Bundle b) { super.onCreate(b); load(); }

    private void load() {
        page(getString(R.string.vault_title));
        if (demo()) {
            try {
                if (getIntent().getBooleanExtra("linked", false)) renderLinked(Demo.config());
                else renderPick(Demo.remote(), VaultScanner.scan());
            } catch (Exception e) { alert(getString(R.string.demo_title), message(e)); }
            return;
        }
        if (Prefs.configured(this)) {
            work(getString(R.string.reading_settings), () -> Ob.config(this, Prefs.vaultPath(this)), this::renderLinked);
            return;
        }
        work(getString(R.string.finding_remote), () -> new Object[]{Ob.listRemote(this), VaultScanner.scan()},
            r -> renderPick((JSONObject) r[0], cast(r[1])));
    }

    @SuppressWarnings("unchecked") private static List<VaultScanner.Local> cast(Object o) { return (List<VaultScanner.Local>) o; }

    private void renderLinked(JSONObject cfg) {
        page(getString(R.string.vault_title));
        card(getString(R.string.connected));
        listInfo(getString(R.string.remote_vault), cfg.optString("vaultName"));
        listInfo(getString(R.string.folder_on_device), Folders.pretty(this, cfg.optString("vaultPath")));
        listInfo(getString(R.string.this_device_name), cfg.optString("deviceName"));
        end();
        card(getString(R.string.disconnect_card));
        hint(getString(R.string.disconnect_hint));
        outlined(getString(R.string.disconnect_button), v -> {
            if (demo()) { alert(getString(R.string.demo_title), getString(R.string.demo_disabled)); return; }
            confirm(getString(R.string.disconnect_confirm), getString(R.string.disconnect_msg), getString(R.string.disconnect_card),
                () -> work(getString(R.string.disconnecting), () -> { SyncService.stopAndWait(this); Ob.unlink(this, Prefs.vaultPath(this)); return true; }, x -> {
                    Prefs.setVaultPath(this, ""); Prefs.setStatus(this, Status.of(Status.Code.UNCONFIGURED), 0, 0); load();
                }));
        });
        end();
    }

    private void listInfo(String label, String value) {
        hint(label);
        TextView t = text(value);
        t.setPadding(0, 0, 0, dp(8));
    }

    private void renderPick(JSONObject remote, List<VaultScanner.Local> locals) {
        page(getString(R.string.setup_title));
        chosen = null;
        List<JSONObject> vaults = new ArrayList<>();
        for (String key : new String[]{"vaults", "shared"}) {
            JSONArray a = remote.optJSONArray(key);
            if (a != null) for (int i = 0; i < a.length(); i++) vaults.add(a.optJSONObject(i));
        }

        card(getString(R.string.step1));
        hint(getString(R.string.step1_hint));
        String[] labels = new String[vaults.size()];
        for (int i = 0; i < labels.length; i++) {
            JSONObject v = vaults.get(i);
            labels[i] = v.optString("name") + (v.has("region") ? "  ·  " + v.optString("region") : "");
        }
        if (vaults.isEmpty()) text(getString(R.string.no_remote));
        RadioGroup rv = radios(labels, vaults.size() == 1 ? 0 : -1);
        textButton(getString(R.string.create_remote_link), v -> createRemote());
        end();

        card(getString(R.string.step2));
        hint(getString(R.string.step2_hint));
        chosenView = text(getString(R.string.no_folder));
        androidx.core.widget.TextViewCompat.setTextAppearance(chosenView, com.google.android.material.R.style.TextAppearance_Material3_TitleMedium);
        chosenHint = hint("");
        chosenHint.setVisibility(android.view.View.GONE);
        row();
        button(getString(R.string.pick_folder), v -> pickTree(DocumentsContract.buildDocumentUri(Folders.EXTERNAL, "primary:" + Environment.DIRECTORY_DOCUMENTS), this::fromTree));
        outlined(getString(R.string.new_folder_button), v -> newFolder());
        end();
        if (!locals.isEmpty()) {
            hint(getString(R.string.found_vaults)).setPadding(0, dp(16), 0, 0);
            for (VaultScanner.Local l : locals) listRow(l.name, Folders.pretty(this, l.path), v -> choose(new File(l.path)));
        }
        end();

        card(getString(R.string.step3));
        EditText dev = field(getString(R.string.this_device_name), false, getString(R.string.device_name_helper));
        dev.setText(Build.MODEL);
        EditText pw = field(getString(R.string.e2ee_password), true, getString(R.string.e2ee_password_helper));
        end();

        wide(button(getString(R.string.connect_start), v -> {
            int iv = sel(rv);
            if (iv < 0) { alert(getString(R.string.missing_vault), getString(R.string.choose_remote)); return; }
            if (chosen == null) { alert(getString(R.string.missing_folder), getString(R.string.choose_folder)); return; }
            if (demo()) { alert(getString(R.string.demo_title), getString(R.string.demo_disabled)); return; }
            JSONObject vault = vaults.get(iv);
            String path = chosen;
            Runnable go = () -> connect(vault.optString("id"), path, dev.getText().toString().trim(), pw.getText().toString());
            if (CorePlugins.isSyncEnabled(new File(path))) {
                confirm(getString(R.string.obsync_on_vault), getString(R.string.obsync_on_vault_msg), getString(R.string.turn_off_continue),
                    () -> work(getString(R.string.saving), () -> { CorePlugins.disableSync(new File(path)); return true; }, x -> go.run()));
            } else go.run();
        })).setLayoutParams(spaced());
    }

    private LinearLayout.LayoutParams spaced() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, WRAP);
        p.topMargin = dp(20);
        return p;
    }

    private void fromTree(Uri u) {
        String path = Folders.treeToPath(u.getAuthority(), DocumentsContract.getTreeDocumentId(u), Environment.getExternalStorageDirectory().getAbsolutePath());
        if (path == null) { alert(getString(R.string.folder_unsupported), getString(R.string.folder_unsupported_msg)); return; }
        choose(new File(path));
    }

    private void choose(File f) {
        switch (Folders.classify(f)) {
            case UNUSABLE:
                alert(getString(R.string.folder_unusable), f.getAbsolutePath() + getString(R.string.folder_unusable_msg));
                return;
            case OTHER:
                alert(getString(R.string.folder_other), f.getAbsolutePath() + getString(R.string.folder_other_msg));
                return;
            case VAULT:
                confirm(getString(R.string.use_vault), f.getAbsolutePath() + getString(R.string.use_vault_msg),
                    getString(R.string.use_vault_yes), () -> setChosen(f, getString(R.string.note_existing)));
                return;
            default:
                setChosen(f, getString(R.string.note_empty));
        }
    }

    private void setChosen(File f, String note) {
        chosen = f.getAbsolutePath();
        chosenView.setText(Folders.pretty(this, chosen));
        chosenHint.setText(note);
        chosenHint.setVisibility(android.view.View.VISIBLE);
    }

    private void newFolder() {
        File docs = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS);
        TextInputLayout til = new TextInputLayout(this);
        til.setHint(getString(R.string.folder_name));
        til.setHelperText(getString(R.string.folder_created_in, Folders.pretty(this, docs.getAbsolutePath())));
        TextInputEditText e = new TextInputEditText(til.getContext());
        e.setSingleLine(true);
        til.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        til.addView(e);
        FrameLayout wrap = new FrameLayout(this);
        wrap.setPadding(dp(24), dp(8), dp(24), 0);
        wrap.addView(til);
        new MaterialAlertDialogBuilder(this).setTitle(getString(R.string.create_folder_title)).setView(wrap)
            .setPositiveButton(getString(R.string.create), (d, w) -> {
                String n = e.getText() == null ? "" : e.getText().toString().trim();
                if (!Folders.simpleName(n)) { alert(getString(R.string.invalid_name), getString(R.string.invalid_name_msg)); return; }
                File f = new File(docs, n);
                if (!f.exists() && !f.mkdirs()) { alert(getString(R.string.err_title), getString(R.string.mkdir_failed, f.getAbsolutePath())); return; }
                choose(f);
            })
            .setNegativeButton(getString(R.string.cancel), null).show();
    }

    private void connect(String vaultId, String path, String device, String password) {
        work(getString(R.string.connecting_vault), () -> {
            new File(path).mkdirs();
            if (!Ob.setup(this, vaultId, path, device.isEmpty() ? Build.MODEL : device, password)) return false;
            Map<String, String> o = new LinkedHashMap<>();
            o.put("mode", "pull-only");          // primeira carga só baixa; o envio é liberado depois, com confirmação
            o.put("conflict-strategy", "conflict");
            o.put("configs", "");                 // .obsidian fica por conta de cada aparelho
            Ob.setConfig(this, path, o);
            Prefs.setVaultPath(this, path);
            Prefs.setPaused(this, false);
            SyncService.start(this);
            return true;
        }, ok -> {
            if (!ok) { alert(getString(R.string.password_needed), getString(R.string.password_needed_msg)); return; }
            finish();
        });
    }

    private void createRemote() {
        page(getString(R.string.new_remote_title));
        card(getString(R.string.new_remote_title));
        EditText name = field(getString(R.string.vault_name), false);
        section(getString(R.string.encryption)).setPadding(0, dp(16), 0, 0);
        RadioGroup enc = radios(new String[]{getString(R.string.enc_standard), getString(R.string.enc_e2ee)}, 1);
        EditText pw = field(getString(R.string.enc_password), true, getString(R.string.enc_password_helper));
        EditText reg = field(getString(R.string.region), false, getString(R.string.region_helper));
        row();
        button(getString(R.string.create), v -> {
            String n = name.getText().toString().trim();
            boolean e2ee = sel(enc) == 1;
            if (n.isEmpty() || (e2ee && pw.getText().length() == 0)) { alert(getString(R.string.missing_info), getString(R.string.need_name_pw)); return; }
            if (demo()) { alert(getString(R.string.demo_title), getString(R.string.demo_disabled)); return; }
            work(getString(R.string.creating), () -> { Ob.createRemote(this, n, e2ee, pw.getText().toString(), reg.getText().toString().trim()); return true; }, x -> load());
        });
        textButton(getString(R.string.nav_back), v -> load());
        end();
        end();
    }
}
