package io.github.gcp007ops.obsync;

import java.io.*;
import java.util.zip.GZIPInputStream;

/** Extrator mínimo de .tgz (ustar) para os pacotes do npm. */
final class TarGz {
    private TarGz() {}

    static void extract(InputStream in, File dest, String stripPrefix) throws IOException {
        String root = dest.getCanonicalPath() + File.separator;
        try (InputStream gz = new BufferedInputStream(new GZIPInputStream(in))) {
            byte[] h = new byte[512];
            while (true) {
                if (!readFully(gz, h)) return;
                if (isZero(h)) return;
                String name = str(h, 0, 100), prefix = str(h, 345, 155);
                if (!prefix.isEmpty()) name = prefix + "/" + name;
                long size = Long.parseLong(str(h, 124, 12).trim().isEmpty() ? "0" : str(h, 124, 12).trim(), 8);
                char type = (char) h[156];
                long padded = (size + 511) / 512 * 512;
                boolean file = type == '0' || type == 0, dir = type == '5';
                if (stripPrefix != null && name.startsWith(stripPrefix)) name = name.substring(stripPrefix.length());
                if ((file || dir) && !name.isEmpty()) {
                    if (name.startsWith("/") || ("/" + name + "/").contains("/../")) throw new IOException("caminho inseguro no pacote: " + name);
                    File out = new File(dest, name);
                    if (!out.getCanonicalPath().startsWith(root)) throw new IOException("caminho fora do destino: " + name);
                    if (dir) { out.mkdirs(); skip(gz, padded); continue; }
                    out.getParentFile().mkdirs();
                    try (OutputStream o = new FileOutputStream(out)) { copy(gz, o, size); }
                    skip(gz, padded - size);
                } else {
                    skip(gz, padded);
                }
            }
        }
    }

    private static boolean readFully(InputStream in, byte[] b) throws IOException {
        int off = 0;
        while (off < b.length) { int n = in.read(b, off, b.length - off); if (n < 0) { if (off == 0) return false; throw new EOFException(); } off += n; }
        return true;
    }
    private static boolean isZero(byte[] b) { for (byte x : b) if (x != 0) return false; return true; }
    private static String str(byte[] b, int off, int len) {
        int end = off; while (end < off + len && b[end] != 0) end++;
        return new String(b, off, end - off, java.nio.charset.StandardCharsets.UTF_8);
    }
    private static void copy(InputStream in, OutputStream out, long n) throws IOException {
        byte[] buf = new byte[65536];
        while (n > 0) { int r = in.read(buf, 0, (int) Math.min(buf.length, n)); if (r < 0) throw new EOFException(); out.write(buf, 0, r); n -= r; }
    }
    private static void skip(InputStream in, long n) throws IOException {
        while (n > 0) { long s = in.skip(n); if (s <= 0) { if (in.read() < 0) throw new EOFException(); s = 1; } n -= s; }
    }
}
