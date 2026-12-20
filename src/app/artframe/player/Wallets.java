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
            out.put(new JSONObject().put("key", net + ":" + at + ":" + id).put("name", title).put("collection", col).put("thumb", thumb)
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
        String[] p = k.split(":");
        JSONObject n = call(key(), p[0], "/nft/v3", "/getNFTMetadata?contractAddress=" + p[1] + "&tokenId=" + p[2] + "&refreshCache=false", null);
        String name = title(n);
        synchronized (jobs) { JSONObject j = jobs.get(k); if (j != null) j.put("name", name); }
        JSONObject im = obj(n, "image"), an = obj(n, "animation"), meta = obj(obj(n, "raw"), "metadata");
        // The docs spell one field "orginalUrl", so both spellings are read.
        String moving = first(str(meta, "animation_url"), str(meta, "animation"), str(an, "originalUrl"), str(an, "orginalUrl"));
        String mime = str(an, "contentType");
        boolean media = mime.startsWith("video/") || mime.startsWith("image/");
        Fetcher.Got motion = null, still = null;
        IOException last = null;
        try {
            for (String u : media ? list(str(an, "cachedUrl"), moving) : list(moving, str(an, "cachedUrl"))) {
                try { motion = Fetcher.get(lib, u); break; }
                catch (Fetcher.NotArt e) { last = e; break; }
                catch (IOException e) { last = e; }
            }
            if (motion == null || motion.page != null) {
                for (String u : list(str(im, "cachedUrl"), str(im, "originalUrl"), str(meta, "image"), str(meta, "image_url"), str(im, "pngUrl"), str(im, "thumbnailUrl"))) {
                    try {
                        Fetcher.Got g = Fetcher.get(lib, u);
                        // A web page where a picture should be is a gateway's error page.
                        if (g.page != null || g.ext.startsWith("htm")) { g.discard(); continue; }
                        still = g;
                        break;
                    } catch (IOException e) { last = e; }
                }
            }
            if (motion == null && still == null) throw last != null ? last : new IOException("it has no picture on record");
            lib.addNft(k, name, artist(meta, collection(n)), collection(n), motion, still);
            motion = still = null;
        } finally {
            if (motion != null) motion.discard();
            if (still != null) still.discard();
        }
    }
    private static List<String> list(String... links) {
        Set<String> s = new LinkedHashSet<String>();
        for (String l : links) if (l.length() > 0) s.addAll(Fetcher.links(l));
        return new ArrayList<String>(s);
    }
}
