package io.github.gcp007ops.obsync;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import com.google.android.material.textfield.TextInputLayout;

/** Entrar e sair da conta Obsidian. O app não guarda a senha: o obsidian-headless guarda só o token. */
public class AccountActivity extends Ui {
    static final String NEED_MFA = "\u0000MFA";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        page("Conta Obsidian");
        if (demo()) { render(getIntent().getBooleanExtra("logged", false)); return; }
        work("Verificando a conta…", () -> Ob.isLoggedIn(this), this::render);
    }

    private void render(boolean logged) {
        page("Conta Obsidian");
        if (logged) {
            card("Conectado");
            String acc = Prefs.account(this);
            text(acc.isEmpty() ? "Conta Obsidian ativa neste aparelho." : acc);
            hint("Sair interrompe o sync neste aparelho até você entrar de novo. Nenhum arquivo é apagado.");
            outlined("Sair da conta", v -> confirm("Sair da conta?", "O sync para neste aparelho até você entrar de novo.", "Sair",
                () -> work("Saindo…", () -> { SyncService.stopAndWait(this); Ob.logout(this); return true; }, x -> {
                    Prefs.setAccount(this, ""); Prefs.setStatus(this, "Sem conta", Prefs.lastSynced(this), 0); render(false);
                })));
            end();
            return;
        }
        card("Entrar");
        hint("Use a conta Obsidian que tem a assinatura do Sync. A senha vai direto ao obsidian-headless e não fica guardada.");
        EditText email = field("E-mail", false);
        email.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText pw = field("Senha", true);
        EditText mfa = field("Código de verificação (autenticador)", false);
        mfa.setInputType(InputType.TYPE_CLASS_NUMBER);
        TextInputLayout mfaBox = box(mfa);
        mfaBox.setVisibility(View.GONE);
        wide(button("Entrar", v -> {
            String e = email.getText().toString().trim(), p = pw.getText().toString(), m = mfa.getText().toString().trim();
            if (e.isEmpty() || p.isEmpty()) { alert("Faltam dados", "Informe e-mail e senha."); return; }
            if (demo()) { alert("Demonstração", "Ações desligadas nesta visualização."); return; }
            work("Entrando…", () -> {
                try { return Ob.login(this, e, p, m); }
                catch (Ob.ObException ex) { if ("MFA".equals(ex.getMessage())) return NEED_MFA; throw ex; }
            }, who -> {
                if (NEED_MFA.equals(who)) {
                    mfaBox.setVisibility(View.VISIBLE);
                    mfaBox.setError(m.isEmpty() ? "Esta conta usa verificação em duas etapas: informe o código." : "Código recusado. Confira e tente de novo.");
                    mfa.requestFocus();
                    return;
                }
                Prefs.setAccount(this, who);
                if (Prefs.configured(this)) { if (!Prefs.paused(this)) SyncService.start(this); finish(); }
                else { startActivity(new Intent(this, VaultActivity.class)); finish(); }
            });
        }));
        end();
    }
}
