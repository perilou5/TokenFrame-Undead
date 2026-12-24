package app.artframe.player;

import java.io.*;
import java.net.*;
import java.util.Locale;
import java.util.regex.*;
import org.json.JSONObject;

/**
 * Opens a generative piece so that it draws one dot for every dot on the screen.
 * Left alone, Android's browser lays pages out smaller and enlarges them, which blurs the art.
 */
class LivePage {
    byte[] body;
    String charset;
    boolean hop;

    /** Null means: let the browser open it in its own way. */
    static LivePage open(String url, int width, String agent) {
        try {
            LivePage p = new LivePage();
            if (url.startsWith("file:")) {
                p.body = all(new FileInputStream(new File(new URI(url).getPath())));
            } else {
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setInstanceFollowRedirects(false);
                c.setConnectTimeout(15000);
                c.setReadTimeout(30000);
                if (agent != null) c.setRequestProperty("User-Agent", agent);
                c.setRequestProperty("Accept", "text/html,*/*;q=0.8");
                try {
                    int code = c.getResponseCode();
                    String to = c.getHeaderField("Location"), mime = c.getContentType();
                    if (code >= 300 && code < 400 && to != null) {
                        p.hop = true;
                        p.charset = "utf-8";
                        p.body = ("<!DOCTYPE html><script>location.replace(" + JSONObject.quote(new URL(new URL(url), to).toString()).replace("<", "\\u003c") + ")</script>").getBytes("UTF-8");
                        return p;
                    }
                    if (code != 200 || mime == null || !mime.toLowerCase(Locale.US).contains("text/html")) return null;
                    Matcher m = Pattern.compile("(?i)charset=[\"']?([\\w-]+)").matcher(mime);
                    if (m.find()) p.charset = m.group(1);
                    p.body = all(c.getInputStream());
                } finally { c.disconnect(); }
            }
            p.body = inject(p.body, width);
            return p.body == null ? null : p;
        } catch (Exception e) { return null; }
    }
    private static byte[] all(InputStream in) throws IOException {
        try {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) { b.write(buf, 0, n); if (b.size() > 40000000) throw new IOException("too large"); }
            return b.toByteArray();
        } finally { in.close(); }
    }

    /** Works on raw bytes, so the page's own text is never disturbed. */
    static byte[] inject(byte[] html, int width) throws IOException {
        if (html.length > 1 && (html[0] & 255) >= 0xFE) return null;
        String s = new String(html, "ISO-8859-1");
        Matcher old = Pattern.compile("(?is)<meta\\b[^>]*\\bname\\s*=\\s*[\"']?viewport\\b[^>]*>").matcher(s);
        s = old.replaceAll("");
        String add = "<meta name=viewport content=\"width=" + width + "\"><script>Object.defineProperty(window,'devicePixelRatio',{get:function(){return 1}})</script>";
        int at = 0;
        for (String p : new String[]{"(?is)<head\\b[^>]*>", "(?is)<html\\b[^>]*>", "(?is)<!doctype[^>]*>"}) {
            Matcher m = Pattern.compile(p).matcher(s);
            if (m.find()) { at = m.end(); break; }
        }
        return (s.substring(0, at) + add + s.substring(at)).getBytes("ISO-8859-1");
    }
}
