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
        page("Cofre e pasta");
        if (demo()) {
            try {
                if (getIntent().getBooleanExtra("linked", false)) renderLinked(Demo.config());
                else renderPick(Demo.remote(), VaultScanner.scan());
            } catch (Exception e) { alert("Demonstração", message(e)); }
            return;
        }
        if (Prefs.configured(this)) {
            work("Lendo a configuração…", () -> Ob.config(this, Prefs.vaultPath(this)), this::renderLinked);
            return;
        }
        work("Buscando seus cofres remotos…", () -> new Object[]{Ob.listRemote(this), VaultScanner.scan()},
            r -> renderPick((JSONObject) r[0], cast(r[1])));
    }

    @SuppressWarnings("unchecked") private static List<VaultScanner.Local> cast(Object o) { return (List<VaultScanner.Local>) o; }

    private void renderLinked(JSONObject cfg) {
        page("Cofre e pasta");
        card("Conectado");
        listInfo("Cofre remoto", cfg.optString("vaultName"));
        listInfo("Pasta neste aparelho", Folders.pretty(cfg.optString("vaultPath")));
        listInfo("Nome deste aparelho", cfg.optString("deviceName"));
        end();
        card("Desconectar");
        hint("O sync para e a ligação entre a pasta e o cofre remoto é desfeita. Nenhum arquivo é apagado, nem aqui nem no servidor.");
        outlined("Desconectar esta vault", v -> {
            if (demo()) { alert("Demonstração", "Ações desligadas nesta visualização."); return; }
            confirm("Desconectar?", "Nenhum arquivo é apagado.", "Desconectar",
                () -> work("Desconectando…", () -> { SyncService.stopAndWait(this); Ob.unlink(this, Prefs.vaultPath(this)); return true; }, x -> {
                    Prefs.setVaultPath(this, ""); Prefs.setStatus(this, "Não configurado", 0, 0); load();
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
        page("Configurar o sync");
        chosen = null;
        List<JSONObject> vaults = new ArrayList<>();
        for (String key : new String[]{"vaults", "shared"}) {
            JSONArray a = remote.optJSONArray(key);
            if (a != null) for (int i = 0; i < a.length(); i++) vaults.add(a.optJSONObject(i));
        }

        card("1. Cofre remoto");
        hint("O cofre do Obsidian Sync que este aparelho vai acompanhar.");
        String[] labels = new String[vaults.size()];
        for (int i = 0; i < labels.length; i++) {
            JSONObject v = vaults.get(i);
            labels[i] = v.optString("name") + (v.has("region") ? "  ·  " + v.optString("region") : "");
        }
        if (vaults.isEmpty()) text("Nenhum cofre remoto nesta conta.");
        RadioGroup rv = radios(labels, vaults.size() == 1 ? 0 : -1);
        textButton("Criar novo cofre remoto…", v -> createRemote());
        end();

        card("2. Pasta neste aparelho");
        hint("Onde as notas ficam. Pode ser uma vault que o Obsidian já usa ou uma pasta vazia.");
        chosenView = text("Nenhuma pasta escolhida");
        androidx.core.widget.TextViewCompat.setTextAppearance(chosenView, com.google.android.material.R.style.TextAppearance_Material3_TitleMedium);
        chosenHint = hint("");
        chosenHint.setVisibility(android.view.View.GONE);
        row();
        button("Escolher pasta…", v -> pickTree(DocumentsContract.buildDocumentUri(Folders.EXTERNAL, "primary:" + Environment.DIRECTORY_DOCUMENTS), this::fromTree));
        outlined("Nova pasta…", v -> newFolder());
        end();
        if (!locals.isEmpty()) {
            hint("Vaults do Obsidian encontradas neste aparelho:").setPadding(0, dp(16), 0, 0);
            for (VaultScanner.Local l : locals) listRow(l.name, Folders.pretty(l.path), v -> choose(new File(l.path)));
        }
        end();

        card("3. Este aparelho");
        EditText dev = field("Nome deste aparelho", false, "Aparece no histórico de versões do Obsidian.");
        dev.setText(Build.MODEL);
        EditText pw = field("Senha de criptografia do cofre", true, "Só para cofre com criptografia de ponta a ponta. Vai direto ao obsidian-headless; o app não guarda.");
        end();

        wide(button("Conectar e começar", v -> {
            int iv = sel(rv);
            if (iv < 0) { alert("Falta o cofre", "Escolha o cofre remoto."); return; }
            if (chosen == null) { alert("Falta a pasta", "Escolha ou crie a pasta deste aparelho."); return; }
            if (demo()) { alert("Demonstração", "Ações desligadas nesta visualização."); return; }
            JSONObject vault = vaults.get(iv);
            String path = chosen;
            Runnable go = () -> connect(vault.optString("id"), path, dev.getText().toString().trim(), pw.getText().toString());
            if (CorePlugins.isSyncEnabled(new File(path))) {
                confirm("Sync do Obsidian ligado nessa vault", "Dois sincronizadores na mesma pasta geram conflitos. Desligar o Sync do Obsidian nela? (Feche o Obsidian antes.)", "Desligar e continuar",
                    () -> work("Gravando…", () -> { CorePlugins.disableSync(new File(path)); return true; }, x -> go.run()));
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
        if (path == null) { alert("Pasta não suportada", "Escolha uma pasta do armazenamento do aparelho (ou do cartão de memória), não de um serviço de nuvem."); return; }
        choose(new File(path));
    }

    private void choose(File f) {
        switch (Folders.classify(f)) {
            case UNUSABLE:
                alert("Pasta inacessível", f.getAbsolutePath() + "\n\nO app não consegue gravar nela. Confira se o acesso a todos os arquivos está liberado ou escolha outra pasta.");
                return;
            case OTHER:
                alert("Pasta com outros arquivos", f.getAbsolutePath() + "\n\nEla tem arquivos mas não é uma vault do Obsidian. Escolha uma vault existente ou uma pasta vazia.");
                return;
            case VAULT:
                confirm("Usar esta vault?", f.getAbsolutePath() + "\n\nEla já tem arquivos. O conteúdo dela será mesclado com o cofre remoto. Na primeira carga o app só baixa do servidor: nada daqui sobe até você liberar.",
                    "Usar esta vault", () -> setChosen(f, "Vault existente: o conteúdo será mesclado"));
                return;
            default:
                setChosen(f, "Pasta vazia: as notas serão baixadas do servidor");
        }
    }

    private void setChosen(File f, String note) {
        chosen = f.getAbsolutePath();
        chosenView.setText(Folders.pretty(chosen));
        chosenHint.setText(note);
        chosenHint.setVisibility(android.view.View.VISIBLE);
    }

    private void newFolder() {
        File docs = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS);
        TextInputLayout til = new TextInputLayout(this);
        til.setHint("Nome da pasta");
        til.setHelperText("Será criada em " + Folders.pretty(docs.getAbsolutePath()));
        TextInputEditText e = new TextInputEditText(til.getContext());
        e.setSingleLine(true);
        til.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        til.addView(e);
        FrameLayout wrap = new FrameLayout(this);
        wrap.setPadding(dp(24), dp(8), dp(24), 0);
        wrap.addView(til);
        new MaterialAlertDialogBuilder(this).setTitle("Criar pasta nova").setView(wrap)
            .setPositiveButton("Criar", (d, w) -> {
                String n = e.getText() == null ? "" : e.getText().toString().trim();
                if (!Folders.simpleName(n)) { alert("Nome inválido", "Use um nome simples, sem barras e sem começar com ponto."); return; }
                File f = new File(docs, n);
                if (!f.exists() && !f.mkdirs()) { alert("Não deu certo", "Não foi possível criar " + f.getAbsolutePath()); return; }
                choose(f);
            })
            .setNegativeButton("Cancelar", null).show();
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
        card("Novo cofre remoto");
        EditText name = field("Nome do cofre", false);
        section("Criptografia").setPadding(0, dp(16), 0, 0);
        RadioGroup enc = radios(new String[]{"Padrão (gerenciada pelo Obsidian)", "Ponta a ponta (só você tem a senha)"}, 1);
        EditText pw = field("Senha de criptografia", true, "Obrigatória na criptografia de ponta a ponta. Sem ela não há como recuperar o cofre.");
        EditText reg = field("Região (opcional)", false, "Vazio escolhe automaticamente. Nome inválido é recusado e os válidos aparecem no erro.");
        row();
        button("Criar", v -> {
            String n = name.getText().toString().trim();
            boolean e2ee = sel(enc) == 1;
            if (n.isEmpty() || (e2ee && pw.getText().length() == 0)) { alert("Faltam dados", "Informe o nome e, se ponta a ponta, a senha."); return; }
            if (demo()) { alert("Demonstração", "Ações desligadas nesta visualização."); return; }
            work("Criando…", () -> { Ob.createRemote(this, n, e2ee, pw.getText().toString(), reg.getText().toString().trim()); return true; }, x -> load());
        });
        textButton("Voltar", v -> load());
        end();
        end();
    }
}
