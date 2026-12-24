package app.artframe.player;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Small web server for the phone page, reachable only on the home network. No Android classes here. */
public class WebServer {
    public interface Player {
        void command(String action, String id);
        JSONObject status() throws JSONException;
        void changed();
        /** JPEG bytes, or null when no preview can be made. */
        byte[] thumb(Library.Item item);
        /** Checks a received app file and opens the installer. Returns why not, or null. */
        String update(File apk);
    }

    private static class Fail extends Exception {
        final int code;
        Fail(int code, String message) { super(message); this.code = code; }
    }
    private static class Request {
        String method, path;
        Map<String, String> query = new HashMap<String, String>(), head = new HashMap<String, String>();
        long length;
        InputStream in;
    }

    private final Library lib;
    private final Player player;
    final Wallets wallets;
    private final byte[] page;
    private final ExecutorService pool = Executors.newFixedThreadPool(8);
    private ServerSocket socket;
    private int misses;
    private long lockedUntil;

    public WebServer(Library lib, Player player, byte[] page) {
        this.lib = lib; this.player = player; this.page = page;
        this.wallets = new Wallets(lib, new Runnable() { public void run() { WebServer.this.player.changed(); } });
    }

    /** Starts listening and returns the port. */
    public int start(int first) throws IOException {
        IOException last = null;
        for (int port = first; port < first + 10; port++) {
            try {
                ServerSocket s = new ServerSocket();
                s.setReuseAddress(true);
                s.bind(new InetSocketAddress(port));
                socket = s;
                Thread t = new Thread(new Runnable() { public void run() { accept(); } }, "web");
                t.setDaemon(true);
                t.start();
                return port;
            } catch (IOException e) { last = e; }
        }
        throw last;
    }

    /** Background upkeep after start-up: sizes for older art first, then sharper files. */
    public void tidy(final long wait) {
        Thread t = new Thread(new Runnable() { public void run() {
            try {
                Thread.sleep(wait);
                if (lib.measureAll()) player.changed();
                wallets.recheck();
            } catch (Exception e) { }
        } }, "tidy");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    private void accept() {
        while (!socket.isClosed()) {
            try {
                final Socket s = socket.accept();
                pool.execute(new Runnable() { public void run() { serve(s); } });
            } catch (IOException e) {
                try { Thread.sleep(200); } catch (InterruptedException x) { return; }
            }
        }
    }

    private void serve(Socket s) {
        try {
            s.setSoTimeout(30000);
            OutputStream out = new BufferedOutputStream(s.getOutputStream());
            try {
                Request r = read(new BufferedInputStream(s.getInputStream(), 65536));
                if (r != null) handle(r, out);
            } catch (Fail e) {
                send(out, e.code, "application/json", error(e.getMessage()), null);
            } catch (SocketException e) {
                return;
            } catch (Exception e) {
                String m = e.getMessage();
                if (e instanceof UnknownHostException) m = "The frame can't find that site. Check the link and the frame's Wi-Fi";
                send(out, 400, "application/json", error(m == null ? e.toString() : m), null);
            }
            out.flush();
            // Let the phone read an early answer before unread upload data closes the line.
            s.shutdownOutput();
            s.setSoTimeout(1000);
            InputStream in = s.getInputStream();
            byte[] junk = new byte[65536];
            long stop = System.currentTimeMillis() + 2000;
            while (System.currentTimeMillis() < stop && in.read(junk) > 0) { }
        } catch (IOException e) {
            // The phone went away.
        } finally {
            try { s.close(); } catch (IOException e) { }
        }
    }

    private static byte[] error(String m) throws IOException {
        try { return new JSONObject().put("error", m).toString().getBytes("UTF-8"); }
        catch (JSONException e) { return "{}".getBytes("UTF-8"); }
    }

    private static Request read(InputStream in) throws IOException, Fail {
        String line = line(in);
        if (line == null) return null;
        String[] p = line.split(" ");
        if (p.length < 2) throw new Fail(400, "Bad request");
        Request r = new Request();
        r.in = in;
        r.method = p[0];
        int q = p[1].indexOf('?');
        r.path = q < 0 ? p[1] : p[1].substring(0, q);
        if (q >= 0) for (String kv : p[1].substring(q + 1).split("&")) {
            int e = kv.indexOf('=');
            try { if (e > 0) r.query.put(kv.substring(0, e), URLDecoder.decode(kv.substring(e + 1), "UTF-8")); }
            catch (IllegalArgumentException x) { throw new Fail(400, "Bad request"); }
        }
        for (int n = 0; (line = line(in)) != null && line.length() > 0; n++) {
            if (n > 100) throw new Fail(400, "Bad request");
            int c = line.indexOf(':');
            if (c > 0) r.head.put(line.substring(0, c).trim().toLowerCase(Locale.US), line.substring(c + 1).trim());
        }
        String len = r.head.get("content-length");
        try { r.length = len == null ? 0 : Long.parseLong(len); } catch (NumberFormatException e) { r.length = -1; }
        if (r.length < 0) throw new Fail(400, "Bad request");
        return r;
    }
    private static String line(InputStream in) throws IOException, Fail {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        int c;
        while ((c = in.read()) >= 0 && c != '\n') {
            if (b.size() > 16384) throw new Fail(400, "Bad request");
            if (c != '\r') b.write(c);
        }
        return c < 0 && b.size() == 0 ? null : b.toString("UTF-8");
    }

    private void handle(Request r, OutputStream out) throws Exception {
        boolean get = r.method.equals("GET");
        if (get && (r.path.equals("/") || r.path.equals("/index.html"))) {
            send(out, 200, "text/html; charset=utf-8", page, null);
            return;
        }
        if (get && r.path.equals("/favicon.ico")) { send(out, 404, "text/plain", new byte[0], null); return; }
        // Other web sites can't set this header, so they can't drive the frame through a signed-in phone.
        if (!get && !"1".equals(r.head.get("x-art-frame"))) throw new Fail(403, "Not allowed");
        boolean ask = lib.settings().optBoolean("askCode");
        // Without a code, only the frame's number address is answered, so an outside site can't pose as it.
        if (!ask && !localHost(r.head.get("host"))) throw new Fail(403, "Open the frame by its number address, such as http://192.168.1.20:8080");
        if (r.path.equals("/api/login") && !get) { login(r, out); return; }
        boolean signed = lib.validToken(cookie(r));
        if (ask && !signed) throw new Fail(401, "Enter the code shown on the frame");

        if (get && r.path.equals("/api/state")) { send(out, 200, "application/json", state(), null); return; }
        if (get && r.path.startsWith("/thumb/")) {
            Library.Item i = lib.get(r.path.substring(7));
            byte[] t = i == null ? null : player.thumb(i);
            if (t == null) throw new Fail(404, "No preview");
            send(out, 200, "image/jpeg", t, "Cache-Control: private, max-age=604800\r\n");
            return;
        }
        if (get && r.path.equals("/api/nfts")) {
            send(out, 200, "application/json", wallets.page(q(r, "wallet"), q(r, "net"), q(r, "next")).toString().getBytes("UTF-8"), null);
            return;
        }
        if (get) throw new Fail(404, "Not found");

        if (r.path.equals("/api/update")) {
            if (r.length == 0 || r.length > 200000000L) throw new Fail(400, "That file can't be an app update");
            File part = lib.newPart();
            long got;
            try { got = copy(r.in, part, r.length); } catch (IOException e) { part.delete(); throw e; }
            if (got != r.length) { part.delete(); throw new Fail(400, "The upload was cut off"); }
            String why = player.update(part);
            if (why != null) { part.delete(); throw new Fail(400, why); }
            send(out, 200, "application/json", state(), null);
            return;
        }
        if (r.path.equals("/api/upload")) {
            String name = r.query.get("name");
            if (name == null || Library.typeFor(name) == null)
                throw new Fail(415, "This kind of file can't be shown. Use JPG, PNG, GIF, WebP, SVG, MP4, WebM, MOV or HTML");
            if (r.length == 0) throw new Fail(400, "That file is empty");
            File part = lib.newPart();
            if (r.length > part.getParentFile().getUsableSpace() - 50000000L)
                throw new Fail(507, "The frame doesn't have enough free space for this file");
            long got;
            try { got = copy(r.in, part, r.length); } catch (IOException e) { part.delete(); throw e; }
            if (got != r.length) { part.delete(); throw new Fail(400, "The upload was cut off"); }
            lib.addFile(part, name);
        } else {
            if (r.length > 8000000) throw new Fail(413, "Too much text");
            byte[] b = new byte[(int) r.length];
            new DataInputStream(r.in).readFully(b);
            JSONObject o = b.length == 0 ? new JSONObject() : new JSONObject(new String(b, "UTF-8"));
            if (r.path.equals("/api/link")) Fetcher.add(lib, o.getString("url"), o.optString("name"));
            else if (r.path.equals("/api/setup")) {
                JSONArray in = o.optJSONArray("items");
                if (in != null && in.length() > 0 && lib.key().length() == 0) throw new Fail(400, "Add your Alchemy key first, then load the setup");
                wallets.hang(lib.load(o), "");
            }
            else if (r.path.equals("/api/key")) wallets.setKey(o.getString("key"));
            else if (r.path.equals("/api/wallet")) {
                if (o.has("add")) wallets.add(o.getString("add")); else lib.removeWallet(o.getString("remove"));
            } else if (r.path.equals("/api/hang")) wallets.hang(o.getJSONArray("keys"), o.optString("show"));
            else if (r.path.equals("/api/show")) {
                if (o.has("save")) {
                    String id = lib.saveShow(o.getJSONObject("save"));
                    if (o.optBoolean("play")) lib.play(id);
                } else if (o.has("delete")) lib.deleteShow(o.getString("delete"));
                else lib.play(o.getString("play"));
            }
            else if (r.path.equals("/api/clear")) wallets.clearFailed();
            else if (r.path.equals("/api/item")) lib.change(o.getString("id"), o.getString("action"), o.optString("value"));
            else if (r.path.equals("/api/settings")) {
                lib.updateSettings(o);
                // Turning the code on from a browser that never needed one keeps that browser signed in.
                if (o.optBoolean("askCode") && !signed) {
                    player.changed();
                    send(out, 200, "application/json", state(), "Set-Cookie: frame=" + lib.newToken() + "; Path=/; Max-Age=31536000; HttpOnly; SameSite=Strict\r\nCache-Control: no-store\r\n");
                    return;
                }
            }
            else if (r.path.equals("/api/control")) {
                player.command(o.getString("action"), o.optString("id"));
                send(out, 200, "application/json", state(), null);
                return;
            } else throw new Fail(404, "Not found");
        }
        player.changed();
        send(out, 200, "application/json", state(), null);
    }

    private void login(Request r, OutputStream out) throws Exception {
        synchronized (this) {
            if (System.currentTimeMillis() < lockedUntil) throw new Fail(429, "Too many wrong codes. Wait a minute and try again");
        }
        if (r.length > 1000) throw new Fail(400, "Bad request");
        byte[] b = new byte[(int) r.length];
        new DataInputStream(r.in).readFully(b);
        String pin = new JSONObject(new String(b, "UTF-8")).optString("pin").replaceAll("[^0-9]", "");
        synchronized (this) {
            if (!pin.equals(lib.pin())) {
                if (++misses >= 5) { misses = 0; lockedUntil = System.currentTimeMillis() + 60000; }
                throw new Fail(401, "That code doesn't match the one on the frame");
            }
            misses = 0;
        }
        send(out, 200, "application/json", "{\"ok\":true}".getBytes("UTF-8"),
            "Set-Cookie: frame=" + lib.newToken() + "; Path=/; Max-Age=31536000; HttpOnly; SameSite=Strict\r\n");
    }
    static boolean localHost(String h) {
        return h != null && h.matches("(?i)(\\d{1,3}(\\.\\d{1,3}){3}|\\[[0-9a-f:.]+\\]|localhost|[a-z0-9-]+\\.local)(:\\d{1,5})?");
    }
    private static String q(Request r, String k) { String v = r.query.get(k); return v == null ? "" : v; }
    private static String cookie(Request r) {
        String c = r.head.get("cookie");
        if (c != null) for (String p : c.split(";")) if (p.trim().startsWith("frame=")) return p.trim().substring(6);
        return null;
    }

    private byte[] state() throws Exception {
        JSONObject o = new JSONObject();
        JSONArray a = new JSONArray();
        for (Library.Item i : lib.all()) a.put(i.json());
        o.put("items", a);
        o.put("settings", lib.settings());
        o.put("player", player.status());
        o.put("shows", lib.shows());
        o.put("active", lib.active());
        o.put("jobs", wallets.jobs());
        o.put("wallets", lib.wallets());
        // The key itself never leaves the frame.
        o.put("hasKey", lib.key().length() > 0);
        JSONArray nets = new JSONArray();
        for (String[] n : Wallets.NETS) nets.put(new JSONObject().put("id", n[0]).put("name", n[1]));
        o.put("nets", nets);
        o.put("free", lib.dir.getUsableSpace());
        Calendar c = Calendar.getInstance();
        o.put("clock", String.format(Locale.US, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE)));
        return o.toString().getBytes("UTF-8");
    }

    private static void send(OutputStream out, int code, String type, byte[] body, String extra) throws IOException {
        String h = "HTTP/1.1 " + code + (code < 300 ? " OK" : " Error") + "\r\nContent-Type: " + type
            + "\r\nContent-Length: " + body.length + "\r\nConnection: close\r\nX-Content-Type-Options: nosniff\r\nX-Frame-Options: DENY\r\n"
            + (extra == null ? "Cache-Control: no-store\r\n" : extra) + "\r\n";
        out.write(h.getBytes("UTF-8"));
        out.write(body);
        out.flush();
    }

    /** Copies up to limit bytes (or everything when limit is negative) and returns the count. */
    static long copy(InputStream in, File to, long limit) throws IOException {
        long total = 0;
        byte[] buf = new byte[65536];
        FileOutputStream out = new FileOutputStream(to);
        boolean ok = false;
        try {
            int n;
            while ((limit < 0 || total < limit)
                && (n = in.read(buf, 0, limit < 0 ? buf.length : (int) Math.min(buf.length, limit - total))) > 0) {
                out.write(buf, 0, n);
                total += n;
            }
            ok = true;
        } finally {
            out.close();
            if (!ok) to.delete();
        }
        return total;
    }
}
