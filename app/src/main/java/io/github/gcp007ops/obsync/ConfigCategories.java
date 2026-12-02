package io.github.gcp007ops.obsync;

import java.util.*;

/**
 * Categorias de .obsidian que o app deixa sincronizar. "core-plugin" (core-plugins.json) fica de fora: ele leva o
 * liga/desliga do próprio Sync do Obsidian, que precisa ficar desligado aqui e ligado nos outros aparelhos.
 */
final class ConfigCategories {
    static final String BLOCKED = "core-plugin";

    private ConfigCategories() {}

    /** Valor para --configs sem a categoria bloqueada, ou null se nada precisa mudar. "" desliga tudo. */
    static String withoutBlocked(Collection<String> current) {
        if (!current.contains(BLOCKED)) return null;
        List<String> keep = new ArrayList<>();
        for (String c : current) if (!BLOCKED.equals(c)) keep.add(c);
        return String.join(",", keep);
    }
}
