package io.github.gcp007ops.obsync;

import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.widget.*;
import java.io.File;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;

/** Escolher, criar e desconectar o cofre remoto e a pasta local. */
public class VaultActivity extends Ui {
    @Override protected void onCreate(Bundle b) { super.onCreate(b); load(); }

    private void load() {
        page("Vault");
        if (Prefs.configured(this)) {
            work("Lendo a configuração…", () -> Ob.config(this, Prefs.vaultPath(this)), this::renderLinked);
            return;
        }
        work("Buscando seus cofres remotos…", () -> {
            Object[] r = {Ob.listRemote(this), VaultScanner.scan()};
            return r;
        }, r -> renderPick((JSONObject) r[0], cast(r[1])));
    }

    @SuppressWarnings("unchecked") private static List<VaultScanner.Local> cast(Object o) { return (List<VaultScanner.Local>) o; }

    private void renderLinked(JSONObject cfg) {
        page("Vault");
        text("Cofre remoto: " + cfg.optString("vaultName") + "\nPasta: " + cfg.optString("vaultPath") + "\nDispositivo: " + cfg.optString("deviceName"));
        button("Desconectar esta vault", v -> confirm("Desconectar?",
            "O sync para e a ligação entre a pasta e o cofre remoto é desfeita. Nenhum arquivo é apagado, nem aqui nem no servidor.", "Desconectar",
            () -> work("Desconectando…", () -> { SyncService.stopAndWait(this); Ob.unlink(this, Prefs.vaultPath(this)); return true; }, x -> {
                Prefs.setVaultPath(this, ""); Prefs.setStatus(this, "Não configurado", 0, 0); load();
            })));
    }

    private void renderPick(JSONObject remote, List<VaultScanner.Local> locals) {
        page("Vault");
        section("1. Cofre remoto");
        List<JSONObject> vaults = new ArrayList<>();
        for (String key : new String[]{"vaults", "shared"}) {
            JSONArray a = remote.optJSONArray(key);
            if (a != null) for (int i = 0; i < a.length(); i++) vaults.add(a.optJSONObject(i));
        }
        if (vaults.isEmpty()) text("Nenhum cofre remoto nesta conta.");
        String[] labels = new String[vaults.size()];
        for (int i = 0; i < labels.length; i++) labels[i] = vaults.get(i).optString("name") + (vaults.get(i).has("region") ? "  ·  " + vaults.get(i).optString("region") : "");
        RadioGroup rv = radios(labels, vaults.size() == 1 ? 0 : -1);
        button("Criar novo cofre remoto…", v -> createRemote());

        section("2. Pasta neste aparelho");
        text("Vaults do Obsidian encontradas no armazenamento:");
        String[] lab = new String[locals.size() + 1];
        for (int i = 0; i < locals.size(); i++) lab[i] = locals.get(i).toString();
        lab[locals.size()] = "Nova pasta em Documents/:";
        RadioGroup rl = radios(lab, -1);
        EditText newName = field("Nome da nova pasta", false);
        rv.setOnCheckedChangeListener((g, id) -> {
            String n = vaults.get(sel(g)).optString("name");
            newName.setText(n);
            for (int i = 0; i < locals.size(); i++) if (locals.get(i).name.equalsIgnoreCase(n)) { rl.check(1000 + i); return; }
            rl.check(1000 + locals.size());
        });
        if (vaults.size() == 1) rv.check(1000);

        section("3. Identificação e senha");
        EditText dev = field("Nome deste aparelho", false);
        dev.setText(Build.MODEL);
        EditText pw = field("Senha de criptografia do cofre (só se for ponta a ponta)", true);
        text("A senha vai direto ao obsidian-headless e não é guardada pelo app.");

        button("Conectar e começar", v -> {
            int iv = sel(rv), il = sel(rl);
            if (iv < 0 || il < 0) { alert("Falta escolher", "Escolha o cofre remoto e a pasta."); return; }
            JSONObject vault = vaults.get(iv);
            String path;
            if (il < locals.size()) path = locals.get(il).path;
            else {
                String nn = newName.getText().toString().trim();
                if (nn.isEmpty() || nn.contains("/") || nn.startsWith(".")) { alert("Nome inválido", "Informe um nome de pasta simples."); return; }
                File nf = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), nn);
                String[] inside = nf.list();
                if (inside != null && inside.length > 0) { alert("Pasta já existe", "Documents/" + nn + " já existe e não está vazia. Escolha-a na lista acima (se for uma vault) ou use outro nome."); return; }
                path = nf.getAbsolutePath();
            }
            Runnable go = () -> connect(vault.optString("id"), path, dev.getText().toString().trim(), pw.getText().toString());
            if (CorePlugins.isSyncEnabled(new File(path))) {
                confirm("Sync do Obsidian ligado nessa vault", "Dois sincronizadores na mesma pasta geram conflitos. Desligar o Sync do Obsidian nela? (Feche o Obsidian antes.)", "Desligar e continuar",
                    () -> work("Gravando…", () -> { CorePlugins.disableSync(new File(path)); return true; }, x -> go.run()));
            } else go.run();
        });
    }

    private void connect(String vaultId, String path, String device, String password) {
        work("Conectando ao cofre…", () -> {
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
            if (!ok) { alert("Senha necessária", "Este cofre usa criptografia de ponta a ponta. Informe a senha de criptografia e toque em Conectar de novo."); return; }
            finish();
        });
    }

    private void createRemote() {
        page("Novo cofre remoto");
        EditText name = field("Nome do cofre", false);
        RadioGroup enc = radios(new String[]{"Criptografia padrão (gerenciada pelo Obsidian)", "Ponta a ponta (só você tem a senha)"}, 1);
        EditText pw = field("Senha de criptografia (ponta a ponta)", true);
        EditText reg = field("Região (vazio = automática; o ob recusa nome inválido e lista os válidos)", false);
        button("Criar", v -> {
            String n = name.getText().toString().trim();
            boolean e2ee = sel(enc) == 1;
            if (n.isEmpty() || (e2ee && pw.getText().length() == 0)) { alert("Faltam dados", "Informe o nome e, se ponta a ponta, a senha."); return; }
            work("Criando…", () -> { Ob.createRemote(this, n, e2ee, pw.getText().toString(), reg.getText().toString().trim()); return true; }, x -> load());
        });
        button("Voltar", v -> load());
    }
}
