package io.github.gcp007ops.obsync;

import android.content.Context;
import android.content.res.AssetManager;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Base64;

/** Baixa o obsidian-headless (UNLICENSED, não redistribuído) do npm no próprio aparelho, com versão e integridade fixadas. */
final class ObInstaller {
    static final String[][] PKGS = {
        {"obsidian-headless", "0.0.14", "sha512-S1d/hxLKvCUG2g5tRyXFkzPqMs3Ntw1tDyzoF2yfHGRuB4B+Mi3X2vgT8LbfQKrkEEi3LfJRdXtYzAVHcbpccw=="},
        {"commander", "14.0.3", "sha512-H+y0Jo/T1RZ9qPP4Eh1pkcQcLRglraJaSLoyOtHxu6AapkjWVCy2Sit1QQ4x3Dng8qDlSsZEet7g5Pq06MvTgw=="}};
    static final String STAMP = "obsidian-headless@0.0.14+commander@14.0.3+shim1";

    private ObInstaller() {}

    static File rt(Context c) { return new File(c.getFilesDir(), "rt"); }

    static boolean installed(Context c) {
        try { return STAMP.equals(readAll(new FileInputStream(new File(rt(c), ".installed"))).trim()); } catch (IOException e) { return false; }
    }

    static synchronized void ensureInstalled(Context c) throws Exception {
        if (installed(c)) return;
        File tmp = new File(c.getFilesDir(), "rt.tmp");
        deleteTree(tmp);
        File nm = new File(tmp, "node_modules");
        for (String[] p : PKGS) {
            byte[] tgz = download(c, "https://registry.npmjs.org/" + p[0] + "/-/" + p[0] + "-" + p[1] + ".tgz");
            try { verify(tgz, p[2]); }
            catch (IntegrityException e) { throw new SecurityException(e.got == null ? Lang.str(c, R.string.integrity_no_sha512) : Lang.str(c, R.string.integrity_mismatch, e.got)); }
            TarGz.extract(new ByteArrayInputStream(tgz), new File(nm, p[0]), "package/");
        }
        AssetManager am = c.getAssets();
        copyAsset(am, "runtime/shim/better-sqlite3/index.js", new File(nm, "better-sqlite3/index.js"));
        copyAsset(am, "runtime/shim/better-sqlite3/package.json", new File(nm, "better-sqlite3/package.json"));
        copyAsset(am, "runtime/cert.pem", new File(tmp, "cert.pem"));
        try (Writer w = new FileWriter(new File(tmp, ".installed"))) { w.write(STAMP); }
        File rt = rt(c), old = new File(c.getFilesDir(), "rt.old");
        deleteTree(old);
        if (rt.exists() && !rt.renameTo(old)) throw new IOException(Lang.str(c, R.string.rt_swap_failed));
        if (!tmp.renameTo(rt)) throw new IOException(Lang.str(c, R.string.rt_install_failed));
        deleteTree(old);
    }

    static final class IntegrityException extends SecurityException {
        final String got;
        IntegrityException(String got) { super(got == null ? "integrity without sha512" : "package integrity mismatch: " + got); this.got = got; }
    }

    static void verify(byte[] data, String integrity) throws Exception {
        if (!integrity.startsWith("sha512-")) throw new IntegrityException(null);
        String got = "sha512-" + Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-512").digest(data));
        if (!got.equals(integrity)) throw new IntegrityException(got);
    }

    private static byte[] download(Context c, String url) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(20000); h.setReadTimeout(60000);
        try {
            if (h.getResponseCode() != 200) throw new IOException(Lang.str(c, R.string.http_error, h.getResponseCode(), url));
            try (InputStream in = h.getInputStream()) { ByteArrayOutputStream b = new ByteArrayOutputStream(); Io.copy(in, b); return b.toByteArray(); }
        } finally { h.disconnect(); }
    }

    private static void copyAsset(AssetManager am, String name, File out) throws IOException {
        out.getParentFile().mkdirs();
        try (InputStream in = am.open(name); OutputStream o = new FileOutputStream(out)) { Io.copy(in, o); }
    }

    static String readAll(InputStream in) throws IOException {
        try (in) { return new String(Io.bytes(in), java.nio.charset.StandardCharsets.UTF_8); }
    }

    static void deleteTree(File f) {
        if (!f.exists() && !isLink(f)) return;
        if (f.isDirectory() && !isLink(f)) { File[] k = f.listFiles(); if (k != null) for (File x : k) deleteTree(x); }
        f.delete();
    }
    private static boolean isLink(File f) { return java.nio.file.Files.isSymbolicLink(f.toPath()); }
}
