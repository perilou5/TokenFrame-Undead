package app.artframe.player;

import java.io.*;
import java.net.*;
import java.util.*;

/** Turns a link into art: picture and video files are saved on the frame, web pages are shown live. */
class Fetcher {
    private static final String[] GATEWAYS = {"https://ipfs.io/ipfs/", "https://dweb.link/ipfs/", "https://gateway.pinata.cloud/ipfs/"};

    /** Reached fine, but it's something a screen can't show, such as audio or a 3D model. */
    static class NotArt extends IOException { NotArt(String m) { super(m); } }

    /** Either a saved file (part, ext) or a web page address. */
    static class Got {
        File part;
        String ext = "", page, title = "";
        void discard() { if (part != null) part.delete(); }
    }

    /** Places to try for one link. IPFS files are tried through several gateways. */
    static List<String> links(String link) {
        link = link.trim();
        List<String> out = new ArrayList<String>();
        String cid = null;
        if (link.startsWith("ipfs://")) cid = link.substring(7).replaceFirst("^(ipfs/)+", "");
        else if (link.matches("https?://[^/]+/ipfs/.+")) { out.add(link); cid = link.replaceFirst("^https?://[^/]+/ipfs/", ""); }
        else if (link.startsWith("ar://")) out.add("https://arweave.net/" + link.substring(5));
        else if (link.regionMatches(true, 0, "data:", 0, 5) || link.matches("(?i)https?://.+")) out.add(link);
        if (cid != null) for (String g : GATEWAYS) if (!out.contains(g + cid)) out.add(g + cid);
        return out;
    }

    /** Addresses of a fuller-size copy, for hosts known to hand out reduced or cropped ones. */
    static List<String> sharper(String link) {
        List<String> out = new ArrayList<String>();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)^(https?://)([^/?#]+)(/[^?#]*)(\\?[^#]*)?.*$").matcher(link.trim());
        if (!m.matches()) return out;
        String host = m.group(2).toLowerCase(Locale.US), path = m.group(3), query = m.group(4) == null ? "" : m.group(4).substring(1);
        if (host.equals("i2c.seadn.io")) { out.add("https://raw2.seadn.io" + path); out.add("https://" + host + path + "?w=3840"); }
        else if (host.equals("i.seadn.io")) out.add("https://" + host + path + "?w=3840");
        else if (host.endsWith(".googleusercontent.com")) out.add("https://" + host + path.replaceFirst("=[a-z]\\d*[^/=]*$", "") + "=s0");
        else if (host.equals("res.cloudinary.com") && path.matches(".*/upload/[a-z]{1,3}_[^/]+/.+")) out.add("https://" + host + path.replaceFirst("/upload/([a-z]{1,3}_[^/]+/)+", "/upload/") + (query.length() > 0 ? "?" + query : ""));
        else if (query.length() > 0) {
            StringBuilder q = new StringBuilder();
            for (String kv : query.split("&")) if (!kv.matches("(?i)(w|h|width|height|img-width|img-height|resize|size)=\\d+.*")) q.append(q.length() > 0 ? "&" : "?").append(kv);
            String u = m.group(1) + host + path + q;
            if (q.length() < query.length() + 1) out.add(u);
        }
        out.remove(link.trim());
        return out;
    }

    /** What a link is, however it's written, so the same file isn't fetched twice through different doors. */
    static String same(String link) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(?:ipfs://(?:ipfs/)*|https?://[^/]+/ipfs/)(.+)$").matcher(link.trim());
        if (m.matches()) return "ipfs:" + m.group(1).replaceFirst("[?#].*$", "");
        m = java.util.regex.Pattern.compile("^https?://([a-z0-9]{40,})\\.ipfs\\.[^/]+/(.*)$").matcher(link.trim());
        if (m.matches()) return "ipfs:" + (m.group(1) + "/" + m.group(2)).replaceFirst("/$", "");
        return link.trim().replaceFirst("^ar://", "https://arweave.net/");
    }

    /** The size a site reports for a file, or -1. */
    static long length(String link) {
        if (!link.matches("(?i)https?://.+")) return -1;
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(link.replace(" ", "%20")).openConnection();
            c.setRequestMethod("HEAD");
            c.setConnectTimeout(8000);
            c.setReadTimeout(12000);
            c.setRequestProperty("User-Agent", AGENT);
            c.setRequestProperty("Accept", ACCEPT);
            c.setRequestProperty("Accept-Encoding", "identity");
            try { return c.getResponseCode() == 200 && c.getHeaderField("Content-Length") != null ? Long.parseLong(c.getHeaderField("Content-Length")) : -1; }
            finally { c.disconnect(); }
        } catch (IOException e) { return -1; }
        catch (RuntimeException e) { return -1; }
    }
    private static final String AGENT = "Mozilla/5.0 (Linux; Android) ArtFrame/2.2";
    // Leaves out formats that older Android can't draw, which some sites would otherwise send.
    private static final String ACCEPT = "image/png,image/jpeg,image/webp,image/gif,image/svg+xml,video/*,text/html,*/*;q=0.5";

    /** Adds a link that a person pasted. */
    static Library.Item add(Library lib, String link, String name) throws IOException {
        link = link.trim();
        if (!link.matches("(?is)^[a-z][a-z0-9+.-]*:.*")) link = "https://" + link;
        List<String> tries = links(link);
        if (tries.isEmpty()) throw new IOException("Only web links work here");
        IOException last = null;
        for (String t : tries) {
            try {
                Got g = get(lib, t);
                String title = name != null && name.trim().length() > 0 ? name.trim() : g.title;
                if (g.page != null) return lib.addWeb(g.page, name);
                return lib.addFile(g.part, title.replace('/', ' ') + "." + g.ext);
            } catch (NotArt e) { throw e; }
            catch (IOException e) { last = e; }
        }
        throw last;
    }

    static Got get(Library lib, String link) throws IOException {
        if (link.regionMatches(true, 0, "data:", 0, 5)) return data(lib, link);
        String at = link.replace(" ", "%20");
        for (int hop = 0; hop < 8; hop++) {
            URL u = new URL(at);
            String p = u.getProtocol();
            if (!p.equals("http") && !p.equals("https")) throw new IOException("Only web links work here");
            HttpURLConnection c = (HttpURLConnection) u.openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(20000);
            c.setReadTimeout(60000);
            c.setRequestProperty("User-Agent", AGENT);
            c.setRequestProperty("Accept", ACCEPT);
            try {
                int code = c.getResponseCode();
                if (code >= 300 && code < 400 && c.getHeaderField("Location") != null) {
                    at = new URL(u, c.getHeaderField("Location")).toString();
                    continue;
                }
                if (code >= 400) throw new IOException(u.getHost() + " answered with error " + code);
                Got g = new Got();
                InputStream in = new BufferedInputStream(c.getInputStream(), 8192);
                String mime = c.getContentType();
                String path = u.getPath();
                g.ext = Library.extForMime(mime);
                boolean html = mime != null && mime.toLowerCase(Locale.US).contains("html");
                // Gateways often label files vaguely, so look at the first bytes, then the name.
                if (g.ext == null && !html) {
                    in.mark(600);
                    byte[] head = new byte[512];
                    int n = 0, r;
                    while (n < head.length && (r = in.read(head, n, head.length - n)) > 0) n += r;
                    in.reset();
                    g.ext = sniff(head, n);
                    if ("html".equals(g.ext)) html = true;
                    else if (g.ext == null && Library.typeFor(path) != null && (mime == null || mime.contains("octet-stream") || mime.startsWith("binary/"))) g.ext = Library.ext(path);
                }
                if (html) { g.ext = ""; g.page = link; return g; }
                if (g.ext == null) throw new NotArt("This isn't a picture, video or web page" + (mime == null ? "" : " (" + mime + ")"));
                g.title = Library.baseName(decode(path));
                if (g.title.length() == 0) g.title = u.getHost();
                long want = -1;
                try { want = Long.parseLong(c.getHeaderField("Content-Length")); } catch (NumberFormatException e) { }
                if (want > lib.dir.getUsableSpace() - 50000000L) throw new IOException("The frame doesn't have enough free space for this piece");
                g.part = lib.newPart();
                long got = WebServer.copy(in, g.part, -1);
                if (got == 0 || (want >= 0 && got != want && c.getContentEncoding() == null)) {
                    g.discard();
                    throw new IOException("The download was cut off. Try again");
                }
                return g;
            } finally { c.disconnect(); }
        }
        throw new IOException("That link redirects too many times");
    }

    static String sniff(byte[] b, int n) {
        StringBuilder t = new StringBuilder();
        for (int i = 0; i < n; i++) t.append((char) (b[i] & 255));
        String s = t.toString(), low = s.trim().toLowerCase(Locale.US);
        if (s.startsWith("\u0089PNG")) return "png";
        if (s.startsWith("ÿØÿ")) return "jpg";
        if (s.startsWith("GIF8")) return "gif";
        if (s.startsWith("RIFF") && s.startsWith("WEBP", 8)) return "webp";
        if (s.startsWith("\u001aEß£")) return "webm";
        if (s.startsWith("ftyp", 4)) return s.startsWith("qt", 8) ? "mov" : s.startsWith("M4A", 8) || s.startsWith("avif", 8) || s.startsWith("hei", 8) ? null : "mp4";
        if (low.startsWith("<svg") || (low.startsWith("<?xml") && low.contains("<svg"))) return "svg";
        if (low.startsWith("<!doctype html") || low.startsWith("<html")) return "html";
        return null;
    }
    private static String decode(String path) {
        try { return URLDecoder.decode(path.replace("+", "%2B"), "UTF-8"); } catch (Exception e) { return path; }
    }

    private static Got data(Library lib, String link) throws IOException {
        int comma = link.indexOf(',');
        if (comma < 0) throw new IOException("That data link is incomplete");
        String head = link.substring(5, comma).toLowerCase(Locale.US);
        Got g = new Got();
        g.title = "On-chain piece";
        g.ext = head.startsWith("text/html") ? "html" : Library.extForMime(head);
        if (g.ext == null) throw new NotArt("This isn't a picture, video or web page");
        byte[] body;
        if (head.endsWith(";base64")) body = base64(link.substring(comma + 1));
        else {
            // Some contracts write raw SVG here, where a stray % is just a percent sign.
            String s = link.substring(comma + 1);
            body = s.replace("+", "%2B").replaceAll("%(?![0-9a-fA-F]{2})", "%25").getBytes("UTF-8");
            body = URLDecoder.decode(new String(body, "UTF-8"), "UTF-8").getBytes("UTF-8");
        }
        g.part = lib.newPart();
        FileOutputStream out = new FileOutputStream(g.part);
        try { out.write(body); } finally { out.close(); }
        return g;
    }

    /** Small decoder, because java.util.Base64 needs Android 8. */
    static byte[] base64(String s) throws IOException {
        s = s.replace("%2B", "+").replace("%2F", "/").replace("%3D", "=");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int acc = 0, bits = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            int v = c >= 'A' && c <= 'Z' ? c - 'A' : c >= 'a' && c <= 'z' ? c - 'a' + 26 : c >= '0' && c <= '9' ? c - '0' + 52
                : c == '+' || c == '-' ? 62 : c == '/' || c == '_' ? 63 : -1;
            if (c == '=') break;
            if (v < 0) { if (Character.isWhitespace(c)) continue; throw new IOException("That data link is damaged"); }
            acc = (acc << 6 | v) & 0xFFFFFF;
            bits += 6;
            if (bits >= 8) { bits -= 8; out.write(acc >> bits & 255); }
        }
        return out.toByteArray();
    }
}
