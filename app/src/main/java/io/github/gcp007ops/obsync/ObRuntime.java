package io.github.gcp007ops.obsync;

import android.content.Context;
import android.system.Os;
import java.io.File;
import java.nio.file.Files;
import java.util.Map;

/** Monta o ambiente do Node empacotado como libnode_exec.so e o processo do CLI "ob". */
final class ObRuntime {
    /** soname exigido pelo Node -> nome com que o arquivo vai em jniLibs (o APK só aceita lib*.so). */
    static final String[][] LIBS = {
        {"libz.so.1", "libz_1.so"}, {"libcares.so", "libcares.so"}, {"libsqlite3.so", "libsqlite3.so"},
        {"libcrypto.so.3", "libcrypto_3.so"}, {"libssl.so.3", "libssl_3.so"}, {"libicui18n.so.79", "libicui18n_79.so"},
        {"libicuuc.so.79", "libicuuc_79.so"}, {"libicudata.so.79", "libicudata_79.so"}, {"libc++_shared.so", "libc++_shared.so"}};

    private ObRuntime() {}

    static synchronized void prepareLibs(Context c) throws Exception {
        File libDir = new File(c.getFilesDir(), "lib");
        libDir.mkdirs();
        String nat = c.getApplicationInfo().nativeLibraryDir;
        for (String[] l : LIBS) {
            File link = new File(libDir, l[0]);
            String target = nat + "/" + l[1];
            if (Files.isSymbolicLink(link.toPath()) && target.equals(Files.readSymbolicLink(link.toPath()).toString())) continue;
            link.delete();
            Os.symlink(target, link.getAbsolutePath());
        }
    }

    static ProcessBuilder processBuilder(Context c, String... args) throws Exception {
        prepareLibs(c);
        File files = c.getFilesDir(), rt = ObInstaller.rt(c), home = new File(files, "home");
        home.mkdirs();
        String[] cmd = new String[args.length + 3];
        cmd[0] = c.getApplicationInfo().nativeLibraryDir + "/libnode_exec.so";
        cmd[1] = "--no-warnings";
        cmd[2] = new File(rt, "node_modules/obsidian-headless/cli.js").getAbsolutePath();
        System.arraycopy(args, 0, cmd, 3, args.length);
        ProcessBuilder pb = new ProcessBuilder(cmd);
        Map<String, String> env = pb.environment();
        env.put("LD_LIBRARY_PATH", new File(files, "lib").getAbsolutePath());
        env.put("HOME", home.getAbsolutePath());
        env.put("TMPDIR", c.getCacheDir().getAbsolutePath());
        env.put("SSL_CERT_FILE", new File(rt, "cert.pem").getAbsolutePath());
        env.put("NO_COLOR", "1");
        pb.redirectErrorStream(true);
        pb.directory(files);
        return pb;
    }
}
