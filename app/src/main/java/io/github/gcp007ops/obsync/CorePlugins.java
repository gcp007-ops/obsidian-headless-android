package io.github.gcp007ops.obsync;

import java.io.*;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONObject;

/** Lê e desliga o plugin core "sync" do Obsidian em .obsidian/core-plugins.json (formato lista ou mapa). */
final class CorePlugins {
    private CorePlugins() {}

    static File file(File vault) { return new File(vault, ".obsidian/core-plugins.json"); }

    static boolean isSyncEnabled(File vault) {
        try {
            String s = read(file(vault)).trim();
            if (s.startsWith("[")) { JSONArray a = new JSONArray(s); for (int i = 0; i < a.length(); i++) if ("sync".equals(a.optString(i))) return true; return false; }
            return new JSONObject(s).optBoolean("sync", false);
        } catch (Exception e) { return false; }
    }

    static void disableSync(File vault) throws Exception {
        File f = file(vault);
        String s = read(f).trim();
        String out;
        if (s.startsWith("[")) {
            JSONArray a = new JSONArray(s), b = new JSONArray();
            for (int i = 0; i < a.length(); i++) if (!"sync".equals(a.optString(i))) b.put(a.get(i));
            out = b.toString(2);
        } else {
            JSONObject o = new JSONObject(s); o.put("sync", false); out = o.toString(2);
        }
        try (Writer w = new OutputStreamWriter(new FileOutputStream(f), StandardCharsets.UTF_8)) { w.write(out); }
    }

    private static String read(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) { return new String(Io.bytes(in), StandardCharsets.UTF_8); }
    }
}
