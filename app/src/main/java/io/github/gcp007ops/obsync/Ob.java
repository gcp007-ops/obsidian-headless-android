package io.github.gcp007ops.obsync;

import android.content.Context;
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.json.JSONObject;

/** Chamadas avulsas ao CLI "ob" (conta, vaults, configuração). O sync contínuo fica no SyncService. */
final class Ob {
    static final class Result {
        final int code; final String out;
        Result(int code, String out) { this.code = code; this.out = out; }
        String lastLine() { String[] l = out.trim().split("\n"); return l.length == 0 ? "" : l[l.length - 1].trim(); }
    }

    static final class ObException extends Exception {
        final Result result;
        ObException(String msg, Result r) { super(msg); result = r; }
    }

    private Ob() {}

    static Result run(Context c, long timeoutMs, String... args) throws Exception {
        ObInstaller.ensureInstalled(c);
        Process p = ObRuntime.processBuilder(c, args).start();
        p.getOutputStream().close();
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        Thread reader = new Thread(() -> { try (InputStream in = p.getInputStream()) { Io.copy(in, buf); } catch (IOException ignored) {} });
        reader.start();
        if (!p.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) { p.destroyForcibly(); reader.join(2000); throw new ObException(Lang.str(c, R.string.ob_timeout), new Result(-1, buf.toString())); }
        reader.join(5000);
        return new Result(p.exitValue(), buf.toString("UTF-8"));
    }

    private static Result ok(Context c, long t, String... args) throws Exception {
        Result r = run(c, t, args);
        if (r.code != 0) throw new ObException(clean(r.lastLine()), r);
        return r;
    }

    static JSONObject json(Context c, Result r) throws ObException {
        String s = r.out; int i = s.indexOf('{');
        if (i < 0) throw new ObException(clean(r.lastLine()), r);
        try { return new JSONObject(s.substring(i)); } catch (Exception e) { throw new ObException(Lang.str(c, R.string.ob_unexpected, clean(r.lastLine())), r); }
    }

    static String clean(String s) { return s.replaceAll("\u001B\\[[;\\d]*m", ""); }

    static JSONObject listRemote(Context c) throws Exception { return json(c, ok(c, 60000, "sync-list-remote", "--json")); }
    static JSONObject listLocal(Context c) throws Exception { return json(c, ok(c, 30000, "sync-list-local", "--json")); }
    static JSONObject config(Context c, String path) throws Exception { return json(c, ok(c, 30000, "sync-config", "--path", path, "--json")); }

    /** Logado = consegue listar os cofres remotos. */
    static boolean isLoggedIn(Context c) {
        try { return run(c, 60000, "sync-list-remote", "--json").code == 0; } catch (Exception e) { return false; }
    }

    static String login(Context c, String email, String password, String mfa) throws Exception {
        List<String> a = new ArrayList<>(Arrays.asList("login", "--email", email, "--password", password));
        if (mfa != null && !mfa.isEmpty()) { a.add("--mfa"); a.add(mfa); }
        Result r = run(c, 60000, a.toArray(new String[0]));
        String out = clean(r.out);
        if (r.code != 0 || !out.contains("Logged in")) {
            if (out.toLowerCase(Locale.ROOT).contains("mfa") || out.toLowerCase(Locale.ROOT).contains("2fa")) throw new ObException("MFA", r);
            throw new ObException(clean(r.lastLine()), r);
        }
        return r.lastLine();
    }

    static void logout(Context c) throws Exception { ok(c, 30000, "logout"); }

    /** Devolve false quando o cofre é ponta a ponta e a senha não veio. */
    static boolean setup(Context c, String vault, String path, String device, String password) throws Exception {
        List<String> a = new ArrayList<>(Arrays.asList("sync-setup", "--vault", vault, "--path", path, "--device-name", device, "--json"));
        if (password != null && !password.isEmpty()) { a.add("--password"); a.add(password); }
        Result r = run(c, 120000, a.toArray(new String[0]));
        if (r.code == 0) return true;
        if (r.out.contains("Password not provided")) return false;
        throw new ObException(clean(r.lastLine()), r);
    }

    static void createRemote(Context c, String name, boolean e2ee, String password, String region) throws Exception {
        List<String> a = new ArrayList<>(Arrays.asList("sync-create-remote", "--name", name, "--encryption", e2ee ? "end-to-end" : "standard"));
        if (e2ee) { a.add("--password"); a.add(password); }
        if (region != null && !region.isEmpty()) { a.add("--region"); a.add(region); }
        ok(c, 120000, a.toArray(new String[0]));
    }

    /** opts: nome da opção sem "--" -> valor ("" limpa a lista). */
    static void setConfig(Context c, String path, Map<String, String> opts) throws Exception {
        if (opts.isEmpty()) return;
        List<String> a = new ArrayList<>(Arrays.asList("sync-config", "--path", path));
        for (Map.Entry<String, String> e : opts.entrySet()) { a.add("--" + e.getKey()); a.add(e.getValue()); }
        ok(c, 30000, a.toArray(new String[0]));
    }

    static void unlink(Context c, String path) throws Exception { ok(c, 30000, "sync-unlink", "--path", path); }
}
