package app.artframe.player;

import java.io.UnsupportedEncodingException;
import java.util.Locale;

/** The hashing that ENS names need. */
class Ens {
    private static final long[] RC = {
        0x0000000000000001L, 0x0000000000008082L, 0x800000000000808aL, 0x8000000080008000L, 0x000000000000808bL, 0x0000000080000001L,
        0x8000000080008081L, 0x8000000000008009L, 0x000000000000008aL, 0x0000000000000088L, 0x0000000080008009L, 0x000000008000000aL,
        0x000000008000808bL, 0x800000000000008bL, 0x8000000000008089L, 0x8000000000008003L, 0x8000000000008002L, 0x8000000000000080L,
        0x000000000000800aL, 0x800000008000000aL, 0x8000000080008081L, 0x8000000000008080L, 0x0000000080000001L, 0x8000000080008008L};

    static byte[] keccak(byte[] in) {
        int rate = 136;
        byte[] p = java.util.Arrays.copyOf(in, (in.length / rate + 1) * rate);
        p[in.length] ^= 1;
        p[p.length - 1] ^= (byte) 0x80;
        long[] a = new long[25];
        for (int off = 0; off < p.length; off += rate) {
            for (int i = 0; i < rate; i++) a[i / 8] ^= (p[off + i] & 255L) << 8 * (i % 8);
            for (int r = 0; r < 24; r++) {
                long[] c = new long[5], b = new long[25];
                for (int x = 0; x < 5; x++) c[x] = a[x] ^ a[x + 5] ^ a[x + 10] ^ a[x + 15] ^ a[x + 20];
                for (int i = 0; i < 25; i++) a[i] ^= c[(i + 4) % 5] ^ Long.rotateLeft(c[(i + 1) % 5], 1);
                int x = 1, y = 0;
                b[0] = a[0];
                for (int t = 0; t < 24; t++) {
                    int nx = y, ny = (2 * x + 3 * y) % 5;
                    b[nx + 5 * ny] = Long.rotateLeft(a[x + 5 * y], (t + 1) * (t + 2) / 2 % 64);
                    x = nx; y = ny;
                }
                for (int i = 0; i < 25; i++) { int row = i / 5 * 5; a[i] = b[i] ^ (~b[row + (i + 1) % 5] & b[row + (i + 2) % 5]); }
                a[0] ^= RC[r];
            }
        }
        byte[] out = new byte[32];
        for (int i = 0; i < 32; i++) out[i] = (byte) (a[i / 8] >>> 8 * (i % 8));
        return out;
    }

    static String node(String name) {
        try {
            byte[] n = new byte[64];
            String[] parts = name.toLowerCase(Locale.US).split("\\.");
            for (int i = parts.length - 1; i >= 0; i--) {
                System.arraycopy(keccak(parts[i].getBytes("UTF-8")), 0, n, 32, 32);
                System.arraycopy(keccak(n), 0, n, 0, 32);
            }
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < 32; i++) s.append(String.format(Locale.US, "%02x", n[i] & 255));
            return s.toString();
        } catch (UnsupportedEncodingException e) { throw new IllegalStateException(e); }
    }
}
