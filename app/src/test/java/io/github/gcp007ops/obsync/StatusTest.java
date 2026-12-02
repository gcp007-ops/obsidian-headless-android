package io.github.gcp007ops.obsync;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class StatusTest {
    @Test public void legacyPortugueseMapsToCodes() {
        assertEquals(Status.Code.SYNCED, Status.fromStored("Sincronizado", "").code);
        assertEquals(Status.Code.SYNCING, Status.fromStored("Sincronizando…", "").code);
        assertEquals(Status.Code.PAUSED, Status.fromStored("Pausado", "").code);
        assertEquals(Status.Code.STOPPED, Status.fromStored("Parado", "").code);
        assertEquals(Status.Code.UNCONFIGURED, Status.fromStored("Não configurado", "").code);
        assertEquals(Status.Code.CONNECTING, Status.fromStored("Conectando…", "").code);
        assertEquals(Status.Code.RESTARTING, Status.fromStored("Reiniciando…", "").code);
        assertEquals(Status.Code.STARTING, Status.fromStored("Iniciando…", "").code);
        assertEquals(Status.Code.NO_ACCOUNT, Status.fromStored("Sem conta", "").code);
    }

    @Test public void legacyDetailIsSplitOut() {
        Status e = Status.fromStored("Erro: Sync error: boom", "");
        assertEquals(Status.Code.ERROR, e.code);
        assertEquals("Sync error: boom", e.detail);
        Status w = Status.fromStored("Aguardando: sem acesso a todos os arquivos", "");
        assertEquals(Status.Code.WAITING, w.code);
        assertEquals("sem acesso a todos os arquivos", w.detail);
        assertEquals("", Status.fromStored("Erro", "").detail);
    }

    @Test public void storedCodesRoundTrip() {
        for (Status.Code c : Status.Code.values()) assertEquals(c, Status.fromStored(c.id, "").code);
        Status e = Status.fromStored("error", "falha x");
        assertEquals(Status.Code.ERROR, e.code);
        assertEquals("falha x", e.detail);
    }

    @Test public void unknownIsNeutralAndNeverThrows() {
        assertEquals(Status.Code.UNKNOWN, Status.fromStored("algo estranho", "").code);
        assertEquals(Status.Code.UNKNOWN, Status.fromStored("", "").code);
        assertEquals(Status.Code.STOPPED, Status.fromStored(null, null).code);
        assertEquals("", Status.of(Status.Code.ERROR, null).detail);
    }
}
