package io.github.gcp007ops.obsync;

/** Lê uma linha do log do ob e diz que estado ela indica (null = não muda o estado). */
final class LogParser {
    enum State { SYNCED, SYNCING, ERROR, FATAL }

    private static final String[] BUSY = {"Push:", "Download", "Upload", "Accepted", "Deleting", "Merging", "Renam",
        "Scanning for changes", "Starting sync", "Connecting", "Syncing"};

    private LogParser() {}

    static State parse(String line) {
        if (line == null) return null;
        String l = line.trim();
        if (l.contains("Fully synced")) return State.SYNCED;
        if (l.contains("subscription to Obsidian Sync has expired") || l.contains("remote vault no longer exists")
            || l.startsWith("No sync configuration found") || l.startsWith("No account logged in") || l.startsWith("Not logged in")) return State.FATAL;
        if (l.startsWith("Sync error") || l.startsWith("Error:") || l.startsWith("Error ") || l.startsWith("Failed to")
            || l.startsWith("Server JSON failed")) return State.ERROR;
        for (String p : BUSY) if (l.startsWith(p)) return State.SYNCING;
        return null;
    }
}
