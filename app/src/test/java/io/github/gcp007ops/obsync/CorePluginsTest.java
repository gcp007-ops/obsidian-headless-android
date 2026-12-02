package io.github.gcp007ops.obsync;

import static org.junit.Assert.*;
import java.io.*;
import java.nio.file.Files;
import org.junit.Test;

public class CorePluginsTest {
    private File vault(String json) throws IOException {
        File v = Files.createTempDirectory("vault").toFile();
        new File(v, ".obsidian").mkdirs();
        try (Writer w = new FileWriter(CorePlugins.file(v))) { w.write(json); }
        return v;
    }

    @Test public void formatoMapa() throws Exception {
        File v = vault("{\"file-explorer\": true, \"sync\": true, \"graph\": false}");
        assertTrue(CorePlugins.isSyncEnabled(v));
        CorePlugins.disableSync(v);
        assertFalse(CorePlugins.isSyncEnabled(v));
        String s = new String(Files.readAllBytes(CorePlugins.file(v).toPath()));
        assertTrue(s.contains("file-explorer"));
        assertTrue(s.contains("graph"));
    }

    @Test public void formatoLista() throws Exception {
        File v = vault("[\"file-explorer\", \"sync\"]");
        assertTrue(CorePlugins.isSyncEnabled(v));
        CorePlugins.disableSync(v);
        assertFalse(CorePlugins.isSyncEnabled(v));
        assertTrue(new String(Files.readAllBytes(CorePlugins.file(v).toPath())).contains("file-explorer"));
    }

    @Test public void semArquivo() throws Exception {
        assertFalse(CorePlugins.isSyncEnabled(Files.createTempDirectory("vazia").toFile()));
    }
}
