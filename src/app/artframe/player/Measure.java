package app.artframe.player;

import java.io.*;
import java.util.regex.*;

/** Reads a file's size in pixels, and whether it moves, from the file itself. No Android classes here. */
class Measure {
    /** Set by the app. Returns {width, height, 1 if this frame can play it}, or null. */
    interface Video { int[] read(File f); }
    static volatile Video video;

    int w, h;
    boolean moves, vector, playable = true;

    /** How much detail there is. Drawings made of lines are sharp at any size. */
    long pixels() { return vector ? Long.MAX_VALUE : (long) w * h; }

    static Measure of(File f) { return of(f, Library.ext(f.getName())); }
    /** The extension is given apart, because a file being downloaded doesn't have its real name yet. */
    static Measure of(File f, String ext) {
        Measure m = new Measure();
        try {
            RandomAccessFile r = new RandomAccessFile(f, "r");
            try { m.read(r, f, ext); } finally { r.close(); }
        } catch (IOException e) { m.w = m.h = 0; }
        catch (RuntimeException e) { m.w = m.h = 0; }
        if (m.w <= 0 || m.h <= 0) m.w = m.h = 0;
        return m;
    }

    private void read(RandomAccessFile r, File f, String ext) throws IOException {
        byte[] b = new byte[(int) Math.min(64, r.length())];
        r.readFully(b);
        String s = new String(b, "ISO-8859-1");
        if (s.startsWith("\u0089PNG")) { w = be(b, 16, 4); h = be(b, 20, 4); moves = pngMoves(r); }
        else if (s.startsWith("GIF8")) { w = le(b, 6, 2); h = le(b, 8, 2); moves = gifMoves(f); }
        else if (s.startsWith("\u00ff\u00d8")) jpeg(r);
        else if (s.startsWith("BM")) { w = Math.abs(le(b, 18, 4)); h = Math.abs(le(b, 22, 4)); }
        else if (s.startsWith("RIFF") && s.startsWith("WEBP", 8)) {
            if (s.startsWith("VP8X", 12)) { w = 1 + le(b, 24, 3); h = 1 + le(b, 27, 3); moves = (b[20] & 2) != 0; }
            else if (s.startsWith("VP8L", 12)) { int v = le(b, 21, 4); w = 1 + (v & 0x3FFF); h = 1 + (v >>> 14 & 0x3FFF); }
            else { w = le(b, 26, 2) & 0x3FFF; h = le(b, 28, 2) & 0x3FFF; }
        } else {
            String type = Library.typeFor("x." + ext);
            boolean film = Library.VIDEO.equals(type) || s.startsWith("ftyp", 4) || s.startsWith("\u001aE\u00df\u00a3");
            if (film) {
                moves = true;
                int[] v = video == null ? null : video.read(f);
                if (v != null) { w = v[0]; h = v[1]; playable = v[2] == 1; }
            } else if (!Library.WEB.equals(type)) svg(f);
        }
    }

    private void jpeg(RandomAccessFile r) throws IOException {
        long at = 2;
        int turn = 1;
        while (at + 4 < r.length()) {
            r.seek(at);
            if (r.read() != 0xFF) return;
            int mark = r.read();
            while (mark == 0xFF) { mark = r.read(); at++; }
            if (mark == 0xD9 || mark == 0xDA) return;
            if (mark >= 0xD0 && mark <= 0xD8 || mark == 1) { at += 2; continue; }
            int len = r.readUnsignedShort();
            if (mark == 0xE1 && turn == 1 && len > 20) { byte[] e = new byte[Math.min(len - 2, 65533)]; r.readFully(e); turn = exif(e); }
            else if (mark >= 0xC0 && mark <= 0xCF && mark != 0xC4 && mark != 0xC8 && mark != 0xCC) {
                r.read();
                h = r.readUnsignedShort();
                w = r.readUnsignedShort();
                if (turn >= 5) { int t = w; w = h; h = t; }
                return;
            }
            at += 2 + len;
        }
    }
    /** Phones store sideways photos with a note saying which way is up. */
    private static int exif(byte[] e) {
        if (e.length < 16 || e[0] != 'E' || e[1] != 'x' || e[2] != 'i' || e[3] != 'f') return 1;
        boolean big = e[6] == 'M';
        int dir = 6 + num(e, 10, 4, big);
        if (dir < 6 || dir + 2 > e.length) return 1;
        int n = num(e, dir, 2, big);
        for (int i = 0; i < n && dir + 14 + i * 12 <= e.length; i++)
            if (num(e, dir + 2 + i * 12, 2, big) == 0x0112) return num(e, dir + 10 + i * 12, 2, big);
        return 1;
    }

    private static boolean pngMoves(RandomAccessFile r) throws IOException {
        long at = 8;
        byte[] t = new byte[4];
        while (at + 12 < r.length()) {
            r.seek(at);
            int len = r.readInt();
            r.readFully(t);
            String k = new String(t, "ISO-8859-1");
            if (k.equals("acTL")) return true;
            if (k.equals("IDAT") || len < 0) return false;
            at += 12L + len;
        }
        return false;
    }
    /** Moves when a second frame's timing block turns up. */
    private static boolean gifMoves(File f) throws IOException {
        InputStream in = new BufferedInputStream(new FileInputStream(f), 65536);
        try {
            int c, last = 0, n = 0;
            while ((c = in.read()) >= 0) {
                last = last << 8 | c;
                if (last == 0x0021F904 && ++n == 2) return true;
            }
            return false;
        } finally { in.close(); }
    }

    private void svg(File f) throws IOException {
        byte[] b = new byte[(int) Math.min(400000, f.length())];
        DataInputStream in = new DataInputStream(new FileInputStream(f));
        try { in.readFully(b); } finally { in.close(); }
        String s = new String(b, "UTF-8");
        Matcher tag = Pattern.compile("(?is)<svg\\b[^>]*>").matcher(s);
        if (!tag.find()) return;
        vector = true;
        moves = Pattern.compile("(?i)<animate|<set\\b|@keyframes|<script").matcher(s).find();
        double sw = attr(tag.group(), "width"), sh = attr(tag.group(), "height");
        Matcher v = Pattern.compile("(?is)viewBox\\s*=\\s*[\"']\\s*[-\\d.e]+[\\s,]+[-\\d.e]+[\\s,]+([\\d.e]+)[\\s,]+([\\d.e]+)").matcher(tag.group());
        if (sw <= 0 || sh <= 0) { if (!v.find()) return; sw = Double.parseDouble(v.group(1)); sh = Double.parseDouble(v.group(2)); }
        double up = Math.max(1, 1000 / Math.max(sw, sh));
        w = (int) Math.round(sw * up);
        h = (int) Math.round(sh * up);
    }
    private static double attr(String tag, String name) {
        Matcher m = Pattern.compile("(?is)\\s" + name + "\\s*=\\s*[\"']\\s*([\\d.]+)\\s*(px)?\\s*[\"']").matcher(tag);
        return m.find() ? Double.parseDouble(m.group(1)) : 0;
    }

    private static int be(byte[] b, int at, int n) { return num(b, at, n, true); }
    private static int le(byte[] b, int at, int n) { return num(b, at, n, false); }
    private static int num(byte[] b, int at, int n, boolean big) {
        int v = 0;
        for (int i = 0; i < n; i++) v |= (b[at + i] & 255) << 8 * (big ? n - 1 - i : i);
        return v;
    }
}
