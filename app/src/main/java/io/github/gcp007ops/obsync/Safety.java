package io.github.gcp007ops.obsync;

import java.io.File;

/**
 * Trava contra exclusão indevida no servidor (issues #19 e #28 do obsidian-headless): o ob registra
 * "Deleting remote file X" antes de enviar a exclusão. Exclusão legítima é de arquivo que já não existe aqui;
 * se X ainda está na pasta, o motor errou e o serviço o derruba antes do envio. Não há limite de quantidade:
 * apagar uma pasta inteira continua livre.
 */
final class Safety {
    static final String MARK = "Deleting remote file ";

    private Safety() {}

    /** Caminho relativo da exclusão remota anunciada na linha, ou null. */
    static String remoteDeletion(String line) {
        if (line == null) return null;
        String l = line.trim();
        if (!l.startsWith(MARK)) return null;
        String p = l.substring(MARK.length()).trim();
        return p.isEmpty() ? null : p;
    }

    /** O arquivo (ou pasta) ainda está na vault, com o nome exato (o armazenamento do Android ignora maiúsculas). */
    static boolean stillHere(File vault, String rel) {
        if (rel == null || rel.isEmpty()) return false;
        for (String part : rel.split("/")) if (part.equals("..")) return false;
        File f = new File(vault, rel);
        File parent = f.getParentFile();
        String[] names = parent == null ? null : parent.list();
        if (names == null) return false;
        for (String n : names) if (n.equals(f.getName())) return true;
        return false;
    }
}
