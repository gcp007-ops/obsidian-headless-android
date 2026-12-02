package io.github.gcp007ops.obsync;

import static org.junit.Assert.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.zip.GZIPOutputStream;
import org.junit.Test;

public class TarGzTest {
    static void entry(OutputStream o, String name, byte[] data) throws IOException {
        byte[] h = new byte[512];
        byte[] n = name.getBytes(StandardCharsets.UTF_8);
        System.arraycopy(n, 0, h, 0, n.length);
        byte[] size = String.format("%011o", data.length).getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(size, 0, h, 124, size.length);
        h[156] = '0';
        o.write(h);
        o.write(data);
        o.write(new byte[(512 - data.length % 512) % 512]);
    }

    static byte[] tgz(String[][] files) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        try (GZIPOutputStream gz = new GZIPOutputStream(b)) {
            for (String[] f : files) entry(gz, f[0], f[1].getBytes(StandardCharsets.UTF_8));
            gz.write(new byte[1024]);
        }
        return b.toByteArray();
    }

    @Test public void extraiTirandoPrefixo() throws Exception {
        File d = Files.createTempDirectory("tgz").toFile();
        TarGz.extract(new ByteArrayInputStream(tgz(new String[][]{{"package/cli.js", "console.log(1)"}, {"package/lib/a.txt", "a"}})), d, "package/");
        assertEquals("console.log(1)", new String(Files.readAllBytes(new File(d, "cli.js").toPath()), StandardCharsets.UTF_8));
        assertTrue(new File(d, "lib/a.txt").isFile());
    }

    @Test(expected = IOException.class) public void recusaCaminhoQueSobe() throws Exception {
        File d = Files.createTempDirectory("tgz").toFile();
        TarGz.extract(new ByteArrayInputStream(tgz(new String[][]{{"package/../evil", "x"}})), d, "package/");
    }

    @Test public void integridadeConfere() throws Exception {
        byte[] data = "abc".getBytes(StandardCharsets.UTF_8);
        String ok = "sha512-" + Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-512").digest(data));
        ObInstaller.verify(data, ok);
    }

    @Test(expected = SecurityException.class) public void integridadeDivergenteFalha() throws Exception {
        ObInstaller.verify("abc".getBytes(StandardCharsets.UTF_8), "sha512-AAAA");
    }
}
