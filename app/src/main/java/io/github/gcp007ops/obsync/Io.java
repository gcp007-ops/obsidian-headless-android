package io.github.gcp007ops.obsync;

import java.io.*;

/** InputStream.transferTo/readAllBytes só existem a partir da API 33; o minSdk do app é 30. */
final class Io {
    private Io() {}
    static long copy(InputStream in, OutputStream out) throws IOException {
        byte[] b = new byte[65536]; long n = 0; int r;
        while ((r = in.read(b)) > 0) { out.write(b, 0, r); n += r; }
        return n;
    }
    static byte[] bytes(InputStream in) throws IOException { ByteArrayOutputStream o = new ByteArrayOutputStream(); copy(in, o); return o.toByteArray(); }
}
