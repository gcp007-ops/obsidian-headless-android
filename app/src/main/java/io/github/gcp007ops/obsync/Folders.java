package io.github.gcp007ops.obsync;

import java.io.File;
import java.util.*;

/** Pastas: caminho a partir do seletor do sistema, classificação para uso como vault e navegação. */
final class Folders {
    static final String EXTERNAL = "com.android.externalstorage.documents";
    enum Kind { EMPTY, VAULT, OTHER, UNUSABLE }

    private Folders() {}

    /** "primary:Documents/x" do provedor de armazenamento vira /storage/emulated/0/Documents/x; null fora dele. */
    static String treeToPath(String authority, String docId, String primaryRoot) {
        if (!EXTERNAL.equals(authority) || docId == null) return null;
        int i = docId.indexOf(':');
        if (i <= 0) return null;
        String vol = docId.substring(0, i), rel = docId.substring(i + 1).replaceAll("^/+|/+$", "");
        if (vol.contains("/")) return null;
        for (String seg : rel.split("/")) if (seg.equals("..") || seg.equals(".")) return null;
        String base = "primary".equals(vol) ? primaryRoot : "/storage/" + vol;
        return rel.isEmpty() ? base : base + "/" + rel;
    }

    static Kind classify(File f) {
        if (!f.isDirectory() || !f.canWrite()) return Kind.UNUSABLE;
        String[] l = f.list();
        if (l == null) return Kind.UNUSABLE;
        if (l.length == 0) return Kind.EMPTY;
        return new File(f, ".obsidian").isDirectory() ? Kind.VAULT : Kind.OTHER;
    }

    /** Caminho curto para mostrar: sem o prefixo do armazenamento interno. */
    static String pretty(String path) { return pretty(path, ""); }

    static String pretty(String path, String internalLabel) {
        return path.replaceFirst("^/storage/emulated/0/?", "").replaceFirst("^$", java.util.regex.Matcher.quoteReplacement(internalLabel));
    }

    static String pretty(android.content.Context c, String path) { return pretty(path, Lang.str(c, R.string.internal_storage)); }

    static String relative(File root, File f) {
        String r = root.getAbsolutePath(), p = f.getAbsolutePath();
        return p.equals(r) ? "" : p.startsWith(r + "/") ? p.substring(r.length() + 1) : p;
    }

    static List<String> subfolders(File dir) {
        List<String> l = new ArrayList<>();
        File[] kids = dir.listFiles(File::isDirectory);
        if (kids != null) for (File k : kids) if (!k.getName().startsWith(".")) l.add(k.getName());
        l.sort(String.CASE_INSENSITIVE_ORDER);
        return l;
    }

    /** Nome simples para pasta nova: sem barra, sem ponto inicial, não vazio. */
    static boolean simpleName(String n) { return !n.isEmpty() && !n.contains("/") && !n.startsWith(".") && !n.equals(".."); }
}
