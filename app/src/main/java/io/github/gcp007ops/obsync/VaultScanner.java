package io.github.gcp007ops.obsync;

import android.content.Context;
import android.os.Environment;
import java.io.File;
import java.util.*;

/** Acha vaults do Obsidian no armazenamento compartilhado (a lista do próprio Obsidian fica em área privada dele). */
final class VaultScanner {
    static final String OBSIDIAN_PKG = "md.obsidian";

    static final class Local {
        final String path, name;
        Local(String path, String name) { this.path = path; this.name = name; }
        @Override public String toString() { return name + "  (" + path.replace("/storage/emulated/0/", "") + ")"; }
    }

    private VaultScanner() {}

    static boolean obsidianInstalled(Context c) {
        try { c.getPackageManager().getPackageInfo(OBSIDIAN_PKG, 0); return true; } catch (Exception e) { return false; }
    }

    static List<Local> scan() { return scan(Environment.getExternalStorageDirectory(), 3); }

    static List<Local> scan(File root, int depth) {
        List<Local> out = new ArrayList<>();
        walk(root, depth, out);
        out.sort(Comparator.comparing(l -> l.name.toLowerCase(Locale.ROOT)));
        return out;
    }

    private static void walk(File dir, int depth, List<Local> out) {
        if (new File(dir, ".obsidian").isDirectory()) { out.add(new Local(dir.getAbsolutePath(), dir.getName())); return; }
        if (depth == 0) return;
        File[] kids = dir.listFiles(File::isDirectory);
        if (kids == null) return;
        for (File k : kids) {
            String n = k.getName();
            if (n.startsWith(".") || n.equals("Android")) continue;
            walk(k, depth - 1, out);
        }
    }

    /** Pastas de 1º nível da vault, para o seletor de pastas excluídas. */
    static List<String> topFolders(String vault) {
        List<String> l = new ArrayList<>();
        File[] kids = new File(vault).listFiles(File::isDirectory);
        if (kids != null) for (File k : kids) if (!k.getName().startsWith(".")) l.add(k.getName());
        Collections.sort(l, String.CASE_INSENSITIVE_ORDER);
        return l;
    }
}
