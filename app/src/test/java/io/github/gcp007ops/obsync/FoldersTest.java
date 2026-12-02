package io.github.gcp007ops.obsync;

import static org.junit.Assert.*;
import org.junit.Test;

public class FoldersTest {
    static final String ROOT = "/storage/emulated/0";

    @Test public void primaryTreeMapsToInternalStorage() {
        assertEquals(ROOT + "/Documents/ob-mvp", Folders.treeToPath(Folders.EXTERNAL, "primary:Documents/ob-mvp", ROOT));
        assertEquals(ROOT, Folders.treeToPath(Folders.EXTERNAL, "primary:", ROOT));
    }

    @Test public void sdCardTreeMapsToVolume() {
        assertEquals("/storage/1A2B-3C4D/Notas", Folders.treeToPath(Folders.EXTERNAL, "1A2B-3C4D:Notas/", ROOT));
    }

    @Test public void otherProvidersAndTraversalAreRejected() {
        assertNull(Folders.treeToPath("com.google.android.apps.docs.storage", "primary:Documents", ROOT));
        assertNull(Folders.treeToPath(Folders.EXTERNAL, "primary:Documents/../Android", ROOT));
        assertNull(Folders.treeToPath(Folders.EXTERNAL, "semdoispontos", ROOT));
        assertNull(Folders.treeToPath(Folders.EXTERNAL, null, ROOT));
    }

    @Test public void prettyAndSimpleName() {
        assertEquals("Documents/ob-mvp", Folders.pretty(ROOT + "/Documents/ob-mvp"));
        assertTrue(Folders.simpleName("ob-mvp"));
        assertFalse(Folders.simpleName(".oculta"));
        assertFalse(Folders.simpleName("a/b"));
        assertFalse(Folders.simpleName(""));
    }
}
