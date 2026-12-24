package app.artframe.player;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Reads what a wallet holds from Alchemy's NFT API, and copies chosen pieces to the frame. Only public addresses are used. */
class Wallets {
    static final String[][] NETS = {{"eth-mainnet", "Ethereum"}, {"base-mainnet", "Base"}, {"arb-mainnet", "Arbitrum"},
        {"opt-mainnet", "Optimism"}, {"polygon-mainnet", "Polygon"}, {"zora-mainnet", "Zora"}, {"shape-mainnet", "Shape"},
        {"apechain-mainnet", "ApeChain"}, {"abstract-mainnet", "Abstract"}};
    /** Replaced in tests. */
    static String base = "https://%s.g.alchemy.com";

    private final Library lib;
    private final Runnable added;
    private final ExecutorService one = Executors.newFixedThreadPool(3);
    private final LinkedHashMap<String, JSONObject> jobs = new LinkedHashMap<String, JSONObject>();

    Wallets(Library lib, Runnable added) { this.lib = lib; this.added = added; }

    static class Refused extends IOException {
        final int code;
        Refused(int code, String m) { super(m); this.code = code; }
    }

    // ---- Talking to the service. Messages never include the address called, because it contains the key. ----

    private static volatile boolean inPath;

    /** The key goes in a header, as Alchemy recommends. Keys that only work inside the address are tried that way second. */
    private static JSONObject call(String key, String net, String api, String rest, String post) throws IOException {
        boolean first = inPath;
        try { return send(key, first, net, api, rest, post); }
        catch (Refused e) {
            if (e.code != 401 && e.code != 403) throw e;
            JSONObject r;
            try { r = send(key, !first, net, api, rest, post); } catch (Refused again) { throw e; }
            inPath = !first;
            return r;
        }
    }
    private static JSONObject send(String key, boolean path, String net, String api, String rest, String post) throws IOException {
        for (int tries = 0; ; tries++) {
            HttpURLConnection c = (HttpURLConnection) new URL(String.format(base, net) + api + (path ? "/" + key : "") + rest).openConnection();
            if (!path) c.setRequestProperty("Authorization", "Bearer " + key);
            c.setConnectTimeout(20000);
            c.setReadTimeout(60000);
            c.setRequestProperty("Accept", "application/json");
            try {
                if (post != null) {
                    c.setDoOutput(true);
                    c.setRequestProperty("Content-Type", "application/json");
                    c.getOutputStream().write(post.getBytes("UTF-8"));
                }
                int code = c.getResponseCode();
                if (code == 429 && tries < 4) { pause(700L << tries); continue; }
                InputStream in = code < 400 ? c.getInputStream() : c.getErrorStream();
                String body = in == null ? "" : Library.readText(in);
                if (code >= 400) {
                    String why = "";
                    try {
                        JSONObject o = new JSONObject(body), e = o.optJSONObject("error");
                        why = e != null ? e.optString("message") : o.optString("message", o.optString("error"));
                    } catch (JSONException e) { if (body.length() < 200 && !body.contains("<")) why = body.trim(); }
                    if (code == 429) why = "The NFT service is busy. Try again in a minute";
                    else if (code == 401) why = "Alchemy didn't accept the key";
                    throw new Refused(code, why.length() > 0 ? why : "The NFT service answered with error " + code);
                }
                return new JSONObject(body);
            } catch (JSONException e) { throw new IOException("The NFT service sent something unreadable"); }
            catch (UnknownHostException e) { throw new IOException("The frame can't reach the NFT service. Check its Wi-Fi"); }
            catch (SocketTimeoutException e) { throw new IOException("The NFT service took too long to answer"); }
            catch (javax.net.ssl.SSLException e) { throw new IOException("The frame couldn't make a secure connection. Check that its date and time are right"); }
            finally { c.disconnect(); }
        }
    }
    private static void pause(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
    private String key() throws IOException {
        if (lib.key().length() == 0) throw new IOException("Add your Alchemy key first");
        return lib.key();
    }

    private static String kind(JSONObject n) {
        JSONObject an = obj(n, "animation"), meta = obj(obj(n, "raw"), "metadata");
        String move = first(str(meta, "animation_url"), str(meta, "animation"), str(an, "originalUrl"), str(an, "orginalUrl")).toLowerCase(Locale.US);
        String mime = str(an, "contentType").toLowerCase(Locale.US), pic = str(obj(n, "image"), "contentType").toLowerCase(Locale.US);
        String path = move.replaceFirst("[?#].*$", "");
        if (mime.startsWith("video/") || path.matches(".*\\.(mp4|webm|mov|m4v)") || pic.startsWith("video/")) return "video";
        if (mime.equals("image/gif") || path.endsWith(".gif")) return "animated";
        if (move.length() > 0 && !mime.matches("(audio|model|image)/.*|application/(pdf|octet-stream).*") && !path.matches(".*\\.(mp3|wav|ogg|flac|m4a|glb|gltf|usdz|pdf|png|jpe?g|webp|svg|avif)")) return "live";
        return pic.equals("image/gif") ? "animated" : "still";
    }
    /** OpenSea's plain links are cropped square, which would hide a piece's true shape. */
    private static String thumb(JSONObject n, String usual) {
        JSONObject im = obj(n, "image");
        String own = str(im, "originalUrl");
        return own.matches("(?i)https://i2c\\.seadn\\.io/[^?]+\\.(png|jpe?g|webp|gif|avif)") ? own + "?w=400" : usual;
    }

    /** Accepts the key itself or any address from the dashboard that contains it, and tries it before keeping it. */
    void setKey(String typed) throws IOException {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("/v[23]/([^/?#\\s\"'`]+)").matcher(typed);
        String k = m.find() ? m.group(1) : typed.replaceAll("[\\s\"'`]", "");
        if (!k.matches("[A-Za-z0-9_.~-]{8,200}")) throw new IOException("That doesn't look like an Alchemy key");
        try { call(k, "eth-mainnet", "/nft/v3", "/getNFTsForOwner?owner=0xd8dA6BF26964aF9D7eEd9e03E53415D37aA96045&withMetadata=false&pageSize=1", null); }
        catch (Refused e) { throw new IOException("That key didn't work: " + e.getMessage() + ". Copy it again from Alchemy. A brand new key can take a few minutes to start working"); }
        lib.setKey(k);
    }

    void add(String typed) throws IOException {
        String a = typed.trim();
        if (a.matches("0x[0-9a-fA-F]{40}")) { lib.addWallet(a.toLowerCase(Locale.US), ""); return; }
        a = a.toLowerCase(Locale.US);
        if (!a.matches("[^\\s/:.]+(\\.[^\\s/:.]+)+")) throw new IOException("Enter a wallet address starting with 0x, or an ENS name");
        String node = Ens.node(a);
        // Registry: which resolver answers for this name? Then ask it for the address.
        String resolver = ethCall("0x00000000000c2e074ec69a0dfb2997ba6c7d2e1e", "0x0178b8bf" + node);
        String addr = resolver == null ? null : ethCall(resolver, "0x3b3b57de" + node);
        if (addr == null) throw new IOException("Couldn't look up " + a + ". Paste the 0x address instead");
        lib.addWallet(addr, a);
    }
    private String ethCall(String to, String data) throws IOException {
        try {
            JSONObject r = call(key(), "eth-mainnet", "/v2", "", new JSONObject().put("jsonrpc", "2.0").put("id", 1).put("method", "eth_call")
                .put("params", new JSONArray().put(new JSONObject().put("to", to).put("data", data)).put("latest")).toString());
            String s = r.optString("result", "");
            if (s.length() < 66 || s.substring(26, 66).matches("0+")) return null;
            return "0x" + s.substring(26, 66);
        } catch (JSONException e) { throw new IllegalStateException(e); }
    }

    /** One page of one wallet on one network, trimmed to what the phone needs. */
    JSONObject page(String wallet, String net, String next) throws IOException, JSONException {
        if (!wallet.matches("0x[0-9a-f]{40}") || name(net) == null) throw new IOException("Unknown wallet or network");
        JSONObject r = call(key(), net, "/nft/v3", "/getNFTsForOwner?owner=" + wallet + "&withMetadata=true&pageSize=100"
            + (next == null || next.length() == 0 ? "" : "&pageKey=" + URLEncoder.encode(next, "UTF-8")), null);
        JSONArray out = new JSONArray(), in = r.optJSONArray("ownedNfts");
        for (int i = 0; in != null && i < in.length(); i++) {
            JSONObject n = in.getJSONObject(i), c = obj(n, "contract"), im = obj(n, "image");
            String id = str(n, "tokenId"), at = str(c, "address").toLowerCase(Locale.US);
            if (id.length() == 0 || at.length() == 0) continue;
            String thumb = first(str(im, "thumbnailUrl"), str(im, "cachedUrl"), str(im, "pngUrl"), str(im, "originalUrl"), str(obj(obj(n, "raw"), "metadata"), "image"));
            if (thumb.length() > 0) { List<String> l = Fetcher.links(thumb); thumb = l.isEmpty() ? "" : l.get(0); }
            if (thumb.startsWith("data:") && thumb.length() > 150000) thumb = "";
            String title = title(n), col = collection(n);
            out.put(new JSONObject().put("key", net + ":" + at + ":" + id).put("name", title).put("collection", col).put("thumb", thumb(n, thumb)).put("kind", kind(n))
                .put("spam", "true".equals(str(c, "isSpam")) || (title + " " + col).matches(
                    "(?is).*(\\bclaim|airdrop|voucher|\\brewards?\\b|\\bvisit\\b|t\\.me/|https?:|www\\.|\\$\\s?\\d|\\.(com|xyz|org|net|app|site|online|live|gift|claims?)\\b).*")));
        }
        return new JSONObject().put("items", out).put("next", str(r, "pageKey"));
    }

    static String name(String net) {
        for (String[] n : NETS) if (n[0].equals(net)) return n[1];
        return null;
    }
    private static JSONObject obj(JSONObject o, String k) { JSONObject x = o.optJSONObject(k); return x == null ? new JSONObject() : x; }
    private static String str(JSONObject o, String k) { return o.isNull(k) ? "" : o.optString(k, "").trim(); }
    private static String first(String... s) { for (String x : s) if (x.length() > 0) return x; return ""; }
    private static String title(JSONObject n) {
        String id = str(n, "tokenId");
        return first(str(n, "name"), str(obj(obj(n, "raw"), "metadata"), "name"), collection(n) + " #" + (id.length() > 12 ? id.substring(0, 12) + "…" : id));
    }
    private static String collection(JSONObject n) {
        JSONObject c = obj(n, "contract");
        return first(str(obj(n, "collection"), "name"), str(obj(c, "openSeaMetadata"), "collectionName"), str(obj(c, "openseaMetadata"), "collectionName"), str(c, "name"), "Unnamed collection");
    }

    /** There is no standard place for the artist, so this looks where collections commonly put it. */
    static String artist(JSONObject meta, String collection) {
        String[] names = {"artist", "artist_name", "artistName", "created_by", "createdBy", "creator", "creators", "author"};
        for (JSONObject o : new JSONObject[]{meta, obj(meta, "properties")})
            for (String k : names) { String s = person(o.opt(k)); if (s.length() > 0) return s; }
        JSONArray a = meta.optJSONArray("attributes");
        if (a == null) a = meta.optJSONArray("traits");
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject t = a.optJSONObject(i);
            if (t != null && str(t, "trait_type").matches("(?i)(artist|creator|author)( name)?|created by")) {
                String s = person(t.opt("value"));
                if (s.length() > 0) return s;
            }
        }
        // Art Blocks and others name collections "Title by Artist".
        for (String c : new String[]{str(meta, "collection_name"), collection}) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("^.+? by (.+)$").matcher(c);
            if (m.find()) { String s = person(m.group(1)); if (s.length() > 0) return s; }
        }
        return "";
    }
    private static String person(Object v) {
        if (v instanceof JSONArray) {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < ((JSONArray) v).length() && i < 3; i++) {
                String s = person(((JSONArray) v).opt(i));
                if (s.length() > 0) b.append(b.length() > 0 ? ", " : "").append(s);
            }
            return b.toString();
        }
        if (v instanceof JSONObject) return person(first(str((JSONObject) v, "name"), str((JSONObject) v, "value"), str((JSONObject) v, "description")));
        String s = v instanceof String ? ((String) v).trim() : "";
        return s.length() > 80 || s.matches("(?is)0x[0-9a-f]{6,}.*|[a-z]+://.*|tz[123][a-z0-9]{20,}.*") ? "" : s;
    }

    // ---- Hanging chosen pieces. The frame does this by itself, so the phone can be put away. ----

    /** With a slideshow id, the pieces also join that slideshow, including ones already on the frame. */
    void hang(JSONArray keys, final String show) throws IOException, JSONException {
        key();
        for (int i = 0; i < keys.length() && i < 500; i++) {
            final String k = keys.getString(i);
            if (!k.matches("[a-z0-9-]+:0x[0-9a-f]{40}:[0-9a-zA-Z]+") || name(k.split(":")[0]) == null) throw new IOException("Unknown piece");
            synchronized (jobs) {
                JSONObject old = jobs.get(k);
                if (lib.hasNft(k)) { lib.addToShow(show, k); continue; }
                if ( old != null && old.optString("why").length() == 0) continue;
                jobs.put(k, new JSONObject().put("key", k).put("name", "").put("why", ""));
            }
            one.execute(new Runnable() { public void run() { work(k, show); } });
        }
    }
    JSONArray jobs() {
        synchronized (jobs) { return new JSONArray(jobs.values()); }
    }
    void clearFailed() {
        synchronized (jobs) {
            for (Iterator<JSONObject> i = jobs.values().iterator(); i.hasNext(); ) if (i.next().optString("why").length() > 0) i.remove();
        }
    }

    private void work(String k, String show) {
        String why = null;
        try { fetch(k); lib.addToShow(show, k); }
        catch (Exception e) { why = e.getMessage() == null ? "something went wrong" : e.getMessage(); }
        catch (OutOfMemoryError e) { why = "it's too large for this frame"; }
        synchronized (jobs) {
            JSONObject j = jobs.get(k);
            if (why == null) jobs.remove(k);
            else if (j != null) try { j.put("why", why); } catch (JSONException e) { }
        }
        added.run();
    }

    private void fetch(String k) throws IOException, JSONException {
        JSONObject n = record(k);
        String name = title(n);
        synchronized (jobs) { JSONObject j = jobs.get(k); if (j != null) j.put("name", name); }
        Best motion = new Best(), still = new Best();
        try {
            gather(n, motion, still);
            // An "animation" that is really a plain picture competes with the picture itself, and the larger wins.
            if (motion.got != null && motion.got.page == null && Library.IMAGE.equals(Library.typeFor("x." + motion.got.ext)) && still.got != null) {
                Best less = motion.pixels >= still.pixels ? still : motion;
                less.drop();
            }
            if (motion.got == null && still.got == null) throw still.last != null ? still.last : motion.last != null ? motion.last : new IOException("it has no picture on record");
            JSONObject meta = obj(obj(n, "raw"), "metadata");
            lib.addNft(k, name, artist(meta, collection(n)), collection(n), motion.got, still.got);
            motion.got = still.got = null;
        } finally { motion.drop(); still.drop(); }
    }
    private JSONObject record(String k) throws IOException {
        String[] p = k.split(":");
        return call(key(), p[0], "/nft/v3", "/getNFTMetadata?contractAddress=" + p[1] + "&tokenId=" + p[2] + "&refreshCache=false", null);
    }

    /** The sharpest file found so far. */
    private class Best {
        Fetcher.Got got;
        long pixels = -1, bytes;
        IOException last;

        void drop() { if (got != null) got.discard(); got = null; }
        /** Enough for a 4K screen, so there's no need to keep looking. */
        boolean plenty() { return pixels >= 3840L * 3840; }
        /** Downloads a link and keeps it if it has more detail than what's in hand. */
        boolean offer(String link, boolean film) {
            int tries = 0;
            for (String u : Fetcher.links(link)) {
                // With something in hand already, a slow gateway isn't worth a long wait.
                if (pixels >= 0 && tries++ > 1) break;
                try {
                    Fetcher.Got g = Fetcher.get(lib, u);
                    // A web page where a picture should be is a gateway's error page.
                    if (g.page != null || g.ext.startsWith("htm")) {
                        if (!film) { g.discard(); continue; }
                        if (got == null) { got = g; pixels = 0; } else g.discard();
                        return true;
                    }
                    Measure m = Measure.of(g.part, g.ext);
                    long p = m.pixels();
                    // A film the frame can't play counts for less than any that it can.
                    if (!m.playable) p = 0;
                    boolean more = p > pixels || (p == pixels && g.part.length() > bytes * 21 / 20 && film);
                    if (!more) { g.discard(); return true; }
                    drop();
                    got = g; pixels = p; bytes = g.part.length();
                    return true;
                } catch (Fetcher.NotArt e) { last = e; return false; }
                catch (IOException e) { last = e; }
            }
            return false;
        }
        /** Worth downloading: there's nothing usable yet, or this one may well be sharper. */
        boolean wants(String link, boolean film) {
            if (plenty()) return false;
            if (pixels <= 0) return true;
            List<String> at = Fetcher.links(link);
            if (at.isEmpty()) return false;
            long n = Fetcher.length(at.get(0));
            if (n >= 400000000L) return false;
            // Plain art can be bigger in pixels yet lighter as a file, so while a picture is short of a 4K
            // screen's detail, anything that isn't the very same file gets fetched and measured.
            if (!film && pixels < 2160L * 3840) return n != bytes;
            return n > bytes * 51 / 50;
        }
    }

    /**
     * Alchemy's copy usually matches the original, but some originals are themselves links to reduced or cropped copies.
     * So: fuller-size addresses first, then Alchemy's quick copy, then any other links on record that differ or report a bigger file.
     */
    private void gather(JSONObject n, Best motion, Best still) {
        JSONObject im = obj(n, "image"), an = obj(n, "animation"), meta = obj(obj(n, "raw"), "metadata"), props = obj(meta, "properties");
        // The docs spell one field "orginalUrl", so both spellings are read.
        List<String> films = new ArrayList<String>();
        for (String u : new String[]{str(meta, "original_animation_url"), str(meta, "animation_url"), str(meta, "animation"), str(an, "originalUrl"), str(an, "orginalUrl"), str(meta, "display_animation_url")}) keep(films, u);
        String mime = str(an, "contentType");
        if (mime.startsWith("video/") || mime.startsWith("image/")) {
            for (String u : films) for (String s : Fetcher.sharper(u)) if (motion.wants(s, true)) motion.offer(s, true);
            String copy = str(an, "cachedUrl");
            if (copy.length() > 0 && motion.wants(copy, true)) motion.offer(copy, true);
            for (String u : films) if (motion.wants(u, true)) motion.offer(u, true);
        } else {
            // A live piece: the first address that answers is the art. Something like audio means there is none.
            keep(films, str(an, "cachedUrl"));
            for (String u : films) { if (motion.offer(u, true)) break; if (motion.last instanceof Fetcher.NotArt) break; }
        }
        boolean picture = motion.got != null && motion.got.page == null && Library.IMAGE.equals(Library.typeFor("x." + motion.got.ext));
        if (motion.got == null && motion.pixels < 0 || motion.got != null && motion.got.page != null || picture) stills(im, meta, props, still);
    }
    private void stills(JSONObject im, JSONObject meta, JSONObject props, Best still) {
        String own = str(im, "originalUrl"), copy = str(im, "cachedUrl");
        List<String> urls = new ArrayList<String>();
        for (JSONObject o : new JSONObject[]{meta, props})
            for (String f : new String[]{"original_image_url", "image_original_url", "image_full", "hd_image", "image_hd", "high_res", "image_high_res", "primary_asset_url", "image", "image_url", "preview_asset_url", "display_image_url"})
                keep(urls, o.opt(f) instanceof JSONObject ? first(str(obj(o, f), "url"), str(obj(o, f), "uri"), str(obj(o, f), "description")) : str(o, f));
        List<String> all = new ArrayList<String>();
        keep(all, own);
        for (String u : urls) keep(all, u);
        for (String u : all) for (String s : Fetcher.sharper(u)) if (!still.plenty()) if (still.offer(s, false) && still.pixels > 0) break;
        // Alchemy says how big its original was, so an identical copy needn't be fetched twice.
        if (copy.length() > 0 && still.wants(copy, false)) still.offer(copy, false);
        for (String u : urls) {
            if (still.plenty()) break;
            if (Fetcher.same(u).equals(Fetcher.same(own)) || u.matches("(?i)https?://generator\\..*")) continue;
            if (u.startsWith("data:") || still.wants(u, false)) still.offer(u, false);
        }
        if (own.length() > 0 && still.wants(own, false)) still.offer(own, false);
        for (String u : new String[]{str(im, "pngUrl"), str(im, "thumbnailUrl")}) if (u.length() > 0 && still.pixels <= 0) still.offer(u, false);
    }
    private static void keep(List<String> l, String u) {
        if (u.length() == 0 || Fetcher.links(u).isEmpty()) return;
        for (String x : l) if (Fetcher.same(x).equals(Fetcher.same(u))) return;
        l.add(u);
    }

    // ---- Art hung by an earlier version, checked once in the background for a sharper file. ----

    private final ExecutorService quiet = Executors.newSingleThreadExecutor();

    void recheck() {
        if (lib.key().length() == 0) return;
        for (final String k : lib.unchecked()) {
            if (name(k.split(":")[0]) == null) continue;
            synchronized (jobs) {
                if (jobs.containsKey(k)) continue;
                try { jobs.put(k, new JSONObject().put("key", k).put("name", "").put("why", "").put("up", true)); } catch (JSONException e) { continue; }
            }
            quiet.execute(new Runnable() { public void run() {
                boolean swapped = false;
                try { swapped = sharpen(k); }
                // Left unmarked, so it's tried again after the next start.
                catch (Exception e) { }
                catch (OutOfMemoryError e) { }
                synchronized (jobs) { jobs.remove(k); }
                if (swapped) added.run();
            } });
        }
    }
    private boolean sharpen(String k) throws IOException, JSONException {
        Library.Item i = lib.byNft(k);
        if (i == null) return false;
        JSONObject n = record(k);
        Best motion = new Best(), still = new Best(), use = i.type.equals(Library.VIDEO) || i.type.equals(Library.ANIM) && !still(n) ? motion : still;
        File have = lib.shown(i);
        if (have == null || !have.isFile()) return false;
        Measure m = Measure.of(have);
        use.pixels = m.pixels();
        use.bytes = have.length();
        try {
            if (use == motion) {
                // Only the moving file is wanted here, so an empty picture record keeps the search to that.
                gather(new JSONObject().put("animation", obj(n, "animation")).put("raw", obj(n, "raw")), motion, still);
                if (motion.got != null && (motion.got.page != null || !fits(i, motion.got))) motion.drop();
            } else {
                JSONObject meta = obj(obj(n, "raw"), "metadata");
                stills(obj(n, "image"), meta, obj(meta, "properties"), still);
                if (still.got != null && !fits(i, still.got)) still.drop();
            }
            boolean swapped = lib.sharpen(k, use.got);
            if (swapped) use.got = null;
            return swapped;
        } finally { motion.drop(); still.drop(); }
    }
    /** Whether an NFT's art is its picture, with no separate moving file. */
    private static boolean still(JSONObject n) {
        String mime = str(obj(n, "animation"), "contentType");
        return !(mime.startsWith("image/") || mime.startsWith("video/"));
    }
    /** A moving piece must not be replaced by a plain picture, however large. */
    private static boolean fits(Library.Item i, Fetcher.Got g) {
        String t = Library.typeFor("x." + g.ext);
        if (t == null || t.equals(Library.WEB)) return false;
        if (i.type.equals(Library.WEB)) return !t.equals(Library.VIDEO);
        if (i.type.equals(Library.VIDEO)) return t.equals(Library.VIDEO);
        return !t.equals(Library.VIDEO) && (!i.moves || Measure.of(g.part, g.ext).moves);
    }
}
