package io.github.gcp007ops.obsync;

import static org.junit.Assert.*;
import org.junit.Test;

public class LogParserTest {
    @Test public void caminhoComErrorNaoEhErro() { assertEquals(LogParser.State.SYNCING, LogParser.parse("Push: notas/error-handling.md (updated)")); }
    @Test public void downloadDeArquivoChamadoError() { assertEquals(LogParser.State.SYNCING, LogParser.parse("Downloading Errors/error.md")); }
    @Test public void fullySynced() { assertEquals(LogParser.State.SYNCED, LogParser.parse("Fully synced")); }
    @Test public void syncError() { assertEquals(LogParser.State.ERROR, LogParser.parse("Sync error: Error: socket hang up")); }
    @Test public void assinaturaVencidaEhFatal() { assertEquals(LogParser.State.FATAL, LogParser.parse("Your subscription to Obsidian Sync has expired")); }
    @Test public void semConta() { assertEquals(LogParser.State.FATAL, LogParser.parse("No account logged in. Run 'ob login' first.")); }
    @Test public void linhaNeutra() { assertNull(LogParser.parse("  Vault: ThinkBox (81f6)")); }
}
