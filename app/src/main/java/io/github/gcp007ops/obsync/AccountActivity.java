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
        page(getString(R.string.account_title));
        if (demo()) { render(getIntent().getBooleanExtra("logged", false)); return; }
        work(getString(R.string.checking_account), () -> Ob.isLoggedIn(this), this::render);
    }

    private void render(boolean logged) {
        page(getString(R.string.account_title));
        if (logged) {
            card(getString(R.string.signed_in));
            String acc = Prefs.account(this);
            text(acc.isEmpty() ? getString(R.string.account_active) : acc);
            hint(getString(R.string.signout_hint));
            outlined(getString(R.string.signout_button), v -> confirm(getString(R.string.signout_confirm), getString(R.string.signout_msg), getString(R.string.signout_yes),
                () -> work(getString(R.string.signing_out), () -> { SyncService.stopAndWait(this); Ob.logout(this); return true; }, x -> {
                    Prefs.setAccount(this, ""); Prefs.setStatus(this, Status.of(Status.Code.NO_ACCOUNT), Prefs.lastSynced(this), 0); render(false);
                })));
            end();
            return;
        }
        card(getString(R.string.sign_in));
        hint(getString(R.string.signin_hint));
        EditText email = field(getString(R.string.email), false);
        email.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText pw = field(getString(R.string.password), true);
        EditText mfa = field(getString(R.string.mfa_code), false);
        mfa.setInputType(InputType.TYPE_CLASS_NUMBER);
        TextInputLayout mfaBox = box(mfa);
        mfaBox.setVisibility(View.GONE);
        wide(button(getString(R.string.sign_in), v -> {
            String e = email.getText().toString().trim(), p = pw.getText().toString(), m = mfa.getText().toString().trim();
            if (e.isEmpty() || p.isEmpty()) { alert(getString(R.string.missing_info), getString(R.string.need_email_pw)); return; }
            if (demo()) { alert(getString(R.string.demo_title), getString(R.string.demo_disabled)); return; }
            work(getString(R.string.signing_in), () -> {
                try { return Ob.login(this, e, p, m); }
                catch (Ob.ObException ex) { if ("MFA".equals(ex.getMessage())) return NEED_MFA; throw ex; }
            }, who -> {
                if (NEED_MFA.equals(who)) {
                    mfaBox.setVisibility(View.VISIBLE);
                    mfaBox.setError(m.isEmpty() ? getString(R.string.mfa_needed) : getString(R.string.mfa_rejected));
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
