package io.github.gcp007ops.obsync;

import android.content.Intent;
import android.os.Bundle;
import android.widget.EditText;

/** Entrar e sair da conta Obsidian. O app não guarda a senha: o ob guarda só o token. */
public class AccountActivity extends Ui {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        page("Conta Obsidian");
        text("Verificando…");
        work("Verificando a conta…", () -> Ob.isLoggedIn(this), this::render);
    }

    private void render(boolean logged) {
        page("Conta Obsidian");
        if (logged) {
            String acc = Prefs.account(this);
            text(acc.isEmpty() ? "Conectado." : acc);
            button("Sair da conta", v -> confirm("Sair da conta?", "O sync para neste aparelho até você entrar de novo.", "Sair",
                () -> work("Saindo…", () -> { SyncService.stopAndWait(this); Ob.logout(this); return true; }, x -> {
                    Prefs.setAccount(this, ""); Prefs.setStatus(this, "Sem conta", Prefs.lastSynced(this), 0); render(false);
                })));
            return;
        }
        text("Entre com a conta que tem a assinatura do Obsidian Sync.");
        EditText email = field("E-mail", false);
        email.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText pw = field("Senha", true);
        EditText mfa = field("Código de verificação em duas etapas (se ativado)", false);
        mfa.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        button("Entrar", v -> {
            String e = email.getText().toString().trim(), p = pw.getText().toString(), m = mfa.getText().toString().trim();
            if (e.isEmpty() || p.isEmpty()) { alert("Faltam dados", "Informe e-mail e senha."); return; }
            work("Entrando…", () -> {
                try { return Ob.login(this, e, p, m); }
                catch (Ob.ObException ex) { if ("MFA".equals(ex.getMessage())) throw new Exception("Esta conta usa verificação em duas etapas: informe o código do autenticador."); throw ex; }
            }, who -> {
                Prefs.setAccount(this, who);
                if (Prefs.configured(this)) { if (!Prefs.paused(this)) SyncService.start(this); finish(); }
                else { startActivity(new Intent(this, VaultActivity.class)); finish(); }
            });
        });
    }
}
