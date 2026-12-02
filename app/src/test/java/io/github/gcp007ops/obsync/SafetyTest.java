package io.github.gcp007ops.obsync;

import static org.junit.Assert.*;
import java.io.File;
import java.nio.file.Files;
import org.junit.Test;

public class SafetyTest {
    @Test public void readsRemoteDeletion() {
        assertEquals("Pasta/Nota 1.md", Safety.remoteDeletion("Deleting remote file Pasta/Nota 1.md"));
        assertNull(Safety.remoteDeletion("Deleting Pasta/Nota.md"));          // exclusão local vinda do servidor
        assertNull(Safety.remoteDeletion("Push: Pasta/Nota.md (updated)"));
        assertNull(Safety.remoteDeletion("Deleting remote file "));
        assertNull(Safety.remoteDeletion(null));
    }

    @Test public void stillHereOnlyWithExactName() throws Exception {
        File v = Files.createTempDirectory("safety").toFile();
        try {
            new File(v, "Pasta").mkdirs();
            assertTrue(new File(v, "Pasta/Nota.md").createNewFile());
            assertTrue(Safety.stillHere(v, "Pasta/Nota.md"));
            assertTrue(Safety.stillHere(v, "Pasta"));
            assertFalse(Safety.stillHere(v, "Pasta/nota.md"));               // renomeação só de maiúsculas
            assertFalse(Safety.stillHere(v, "Pasta/Outra.md"));              // apagada de fato aqui
            assertFalse(Safety.stillHere(v, "Sumiu/Nota.md"));
            assertFalse(Safety.stillHere(v, "../x"));
        } finally {
            new File(v, "Pasta/Nota.md").delete(); new File(v, "Pasta").delete(); v.delete();
        }
    }
}
