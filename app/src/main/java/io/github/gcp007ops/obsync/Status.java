package io.github.gcp007ops.obsync;

import android.content.Context;
import java.util.Objects;

/**
 * Estado do sync como código estável mais detalhe, separado do rótulo. O Prefs grava o código (ASCII) e o detalhe;
 * o texto só aparece na exibição, no idioma vigente. Valor gravado por versão antiga (texto em português) é
 * reconhecido por {@link #fromStored}; o que não se reconhece vira UNKNOWN, neutro.
 */
final class Status {
    enum Code {
        STOPPED("stopped"), SYNCED("synced"), SYNCING("syncing"), PAUSED("paused"), UNCONFIGURED("unconfigured"),
        CONNECTING("connecting"), RESTARTING("restarting"), STARTING("starting"), NO_ACCOUNT("no_account"),
        WAITING("waiting"), ERROR("error"), SAFETY("safety"), UNKNOWN("unknown");
        final String id;
        Code(String id) { this.id = id; }
    }

    final Code code;
    final String detail;

    private Status(Code code, String detail) { this.code = code; this.detail = detail == null ? "" : detail; }

    static Status of(Code c) { return new Status(c, ""); }
    static Status of(Code c, String detail) { return new Status(c, detail); }

    /** Lê o par gravado no Prefs; texto antigo em português (sem detalhe separado) é traduzido para código. */
    static Status fromStored(String state, String detail) {
        if (state == null) return of(Code.STOPPED);
        for (Code c : Code.values()) if (c.id.equals(state)) return new Status(c, detail);
        return fromLegacy(state);
    }

    /** Textos que as versões anteriores gravavam ("Sincronizado", "Erro: ...", "Aguardando: ..."). */
    static Status fromLegacy(String raw) {
        if (raw == null) return of(Code.STOPPED);
        String s = raw.trim();
        switch (s) {
            case "Sincronizado": return of(Code.SYNCED);
            case "Sincronizando…": return of(Code.SYNCING);
            case "Pausado": return of(Code.PAUSED);
            case "Parado": return of(Code.STOPPED);
            case "Não configurado": return of(Code.UNCONFIGURED);
            case "Conectando…": return of(Code.CONNECTING);
            case "Reiniciando…": return of(Code.RESTARTING);
            case "Iniciando…": return of(Code.STARTING);
            case "Sem conta": return of(Code.NO_ACCOUNT);
            default: break;
        }
        if (s.startsWith("Erro")) return new Status(Code.ERROR, afterColon(s));
        if (s.startsWith("Aguardando")) return new Status(Code.WAITING, afterColon(s));
        return of(Code.UNKNOWN);
    }

    private static String afterColon(String s) {
        int i = s.indexOf(": ");
        return i > 0 ? s.substring(i + 2) : "";
    }

    boolean is(Code c) { return code == c; }

    /** Título curto: erro não leva o detalhe (a tela o mostra à parte). */
    String title(Context c) {
        switch (code) {
            case SYNCED: return Lang.str(c, R.string.state_synced);
            case SYNCING: return Lang.str(c, R.string.state_syncing);
            case PAUSED: return Lang.str(c, R.string.state_paused);
            case STOPPED: return Lang.str(c, R.string.state_stopped);
            case UNCONFIGURED: return Lang.str(c, R.string.state_unconfigured);
            case CONNECTING: return Lang.str(c, R.string.state_connecting);
            case RESTARTING: return Lang.str(c, R.string.state_restarting);
            case STARTING: return Lang.str(c, R.string.state_starting);
            case NO_ACCOUNT: return Lang.str(c, R.string.state_no_account);
            case WAITING: return Lang.str(c, R.string.state_waiting_fmt, detail);
            case ERROR: return Lang.str(c, R.string.state_error);
            case SAFETY: return Lang.str(c, R.string.state_safety);
            default: return Lang.str(c, R.string.state_unknown);
        }
    }

    /** Texto completo (notificação, bloco): erro leva o detalhe. */
    String text(Context c) {
        return code == Code.ERROR && !detail.isEmpty() ? Lang.str(c, R.string.state_error_fmt, detail) : title(c);
    }

    @Override public boolean equals(Object o) {
        return o instanceof Status && ((Status) o).code == code && ((Status) o).detail.equals(detail);
    }
    @Override public int hashCode() { return Objects.hash(code, detail); }
    @Override public String toString() { return code.id + (detail.isEmpty() ? "" : ": " + detail); }
}
