package app.artframe.player;

import java.io.*;
import java.security.SecureRandom;
import java.util.*;
import org.json.*;

/** The art list, settings and sign-in codes, kept in one JSON file beside the art. No Android classes here. */
public class Library {
    public static final String IMAGE = "image", ANIM = "anim", VIDEO = "video", WEB = "web";

    public static class Item {
        public String id, type, name, file, url;
        /** For NFTs: network:contract:token, the collection, and a still picture to stand in for a live page. */
        public String nft = "", collection = "", still = "", artist = "";
        /** Whether the title tag appears for this piece. */
        public boolean tag = true;
        /** "" follows the Display setting; "fill" or "whole" is for this piece only. */
        public String fit = "";
        public boolean hidden, live = true;
        /** Pixels of the file (or of a live piece's still), whether it moves, and the person's own shape if they corrected it. */
        public int w, h;
        public boolean moves, measured;
        public String shape = "";
        /** Which round of looking for the sharpest file this NFT has been through. */
        public int quality;
        public long size;
        JSONObject json() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id); o.put("type", type); o.put("name", name);
            o.put("file", file == null ? "" : file); o.put("url", url == null ? "" : url);
            o.put("hidden", hidden); o.put("size", size);
            o.put("nft", nft); o.put("collection", collection); o.put("still", still); o.put("live", live); o.put("fit", fit);
            o.put("artist", artist); o.put("tag", tag);
            o.put("w", w); o.put("h", h); o.put("moves", moves); o.put("measured", measured); o.put("shape", shape); o.put("quality", quality);
            return o;
        }
        static Item from(JSONObject o) {
            Item i = new Item();
            i.id = o.optString("id"); i.type = o.optString("type"); i.name = o.optString("name");
            i.file = o.optString("file"); i.url = o.optString("url");
            i.hidden = o.optBoolean("hidden"); i.size = o.optLong("size");
            i.nft = o.optString("nft"); i.collection = o.optString("collection"); i.still = o.optString("still");
            i.live = o.optBoolean("live", true); i.fit = o.optString("fit");
            i.artist = o.optString("artist"); i.tag = o.optBoolean("tag", true);
            i.w = o.optInt("w"); i.h = o.optInt("h"); i.moves = o.optBoolean("moves"); i.measured = o.optBoolean("measured");
            i.shape = o.optString("shape"); i.quality = o.optInt("quality");
            return i;
        }
    }

    /** A named slideshow: its pieces in order, with its own timing. */
    public static class Show {
        public String id, name;
        public int seconds = 300;
        public boolean shuffle;
        public final List<String> ids = new ArrayList<String>();
        JSONObject json() throws JSONException {
            return new JSONObject().put("id", id).put("name", name).put("seconds", seconds).put("shuffle", shuffle).put("ids", new JSONArray(ids));
        }
        void read(JSONObject o) {
            String n = o.optString("name").trim();
            name = n.length() == 0 ? "Slideshow" : n.length() > 60 ? n.substring(0, 60) : n;
            seconds = Math.max(5, Math.min(86400, o.optInt("seconds", 300)));
            shuffle = o.optBoolean("shuffle");
            ids.clear();
            JSONArray a = o.optJSONArray("ids");
            for (int i = 0; a != null && i < a.length(); i++) if (!ids.contains(a.optString(i))) ids.add(a.optString(i));
        }
    }

    public final File dir;
    private final File index;
    private final SecureRandom rnd = new SecureRandom();
    private final List<Item> items = new ArrayList<Item>();
    private final List<String> tokens = new ArrayList<String>();
    private JSONObject settings = new JSONObject();
    private String pin, key = "", active = "", last = "";
    private final List<Show> shows = new ArrayList<Show>();
    /** Titles and choices from a loaded setup, waiting for their pieces to arrive. Keyed by NFT. */
    private JSONObject edits = new JSONObject();
    private final LinkedHashMap<String, String> wallets = new LinkedHashMap<String, String>();

    public Library(File dir) throws IOException {
        this.dir = dir;
        this.index = new File(dir, "library.json");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Can't create " + dir);
        File[] left = dir.listFiles();
        if (left != null) for (File f : left) if (f.getName().endsWith(".part")) f.delete();
        load();
    }

    private void load() throws IOException {
        JSONObject o = null;
        File bak = new File(dir, "library.bak.json");
        boolean dirty = false;
        // The previous copy covers a list cut short by a power cut. A list that can't be read at all is an error, never a fresh start.
        for (File f : new File[]{index, bak}) {
            if (o != null || !f.isFile()) continue;
            try { o = new JSONObject(readText(new FileInputStream(f))); dirty = f == bak; }
            catch (JSONException e) { copyAside(f, new File(dir, "library.bad.json")); if (f == index) index.delete(); }
        }
        if (o == null) { o = new JSONObject(); dirty = true; }
        JSONObject s = o.optJSONObject("settings");
        settings = defaults();
        // Frames set up before the code became optional went without one, and keep that.
        try { if (s != null && !s.has("askCode")) settings.put("askCode", false); } catch (JSONException e) { throw new IllegalStateException(e); }
        if (s != null) applySettings(s);
        pin = o.optString("pin", "");
        if (pin.length() != 6) { pin = String.format(Locale.US, "%06d", rnd.nextInt(1000000)); dirty = true; }
        key = o.optString("key", "");
        JSONArray w = o.optJSONArray("wallets");
        if (w != null) for (int i = 0; i < w.length(); i++) wallets.put(w.optJSONObject(i).optString("address"), w.optJSONObject(i).optString("name"));
        JSONArray t = o.optJSONArray("tokens");
        if (t != null) for (int i = 0; i < t.length(); i++) tokens.add(t.optString(i));
        JSONArray a = o.optJSONArray("items");
        Set<String> known = new HashSet<String>();
        if (a != null) for (int i = 0; i < a.length(); i++) {
            Item it = Item.from(a.optJSONObject(i));
            // Kept even when its file can't be seen right now: it may only be storage still waking up.
            items.add(it);
            known.add(it.file);
            known.add(it.still);
        }
        JSONArray ss = o.optJSONArray("shows");
        for (int i = 0; ss != null && i < ss.length(); i++) {
            Show w2 = new Show();
            w2.id = ss.optJSONObject(i).optString("id");
            w2.read(ss.optJSONObject(i));
            shows.add(w2);
        }
        active = o.optString("active", "");
        last = o.optString("last", "");
        if (o.optJSONObject("edits") != null) edits = o.optJSONObject("edits");
        // Art files present but missing from the list (e.g. the list was damaged) are picked back up.
        File[] all = dir.listFiles();
        if (all != null) {
            Arrays.sort(all);
            for (File f : all) {
                String type = typeFor(f.getName());
                if (f.isFile() && type != null && !known.contains(f.getName())) {
                    Item it = new Item();
                    it.id = newId(); it.type = type; it.file = f.getName(); it.url = ""; it.size = f.length();
                    it.name = "Recovered " + f.getName();
                    items.add(it);
                    dirty = true;
                }
            }
        }
        // Rewritten only when something changed, so a bad moment at power-on can't replace a good list.
        if (dirty) save();
    }

    static JSONObject defaults() {
        JSONObject o = new JSONObject();
        try {
            o.put("seconds", 60); o.put("shuffle", false); o.put("fill", false); o.put("rotation", 0);
            o.put("background", "#000000"); o.put("sound", false); o.put("tag", "always");
            // New installs ask for the code on the frame's screen, once per browser.
            o.put("askCode", true);
            // On only after a person has seen the sharper screen mode work.
            o.put("hires", false);
            o.put("sleep", false); o.put("sleepFrom", "23:00"); o.put("sleepTo", "07:00");
        } catch (JSONException e) { throw new IllegalStateException(e); }
        return o;
    }

    private void applySettings(JSONObject s) {
        try {
            if (s.has("seconds")) settings.put("seconds", Math.max(5, Math.min(86400, s.optInt("seconds", 60))));
            for (String k : new String[]{"shuffle", "fill", "sound", "sleep", "askCode", "hires"})
                if (s.has(k)) settings.put(k, s.optBoolean(k));
            int r = s.optInt("rotation", -1);
            if (r == 0 || r == 90 || r == 180 || r == 270) settings.put("rotation", r);
            String tag = s.optString("tag", "");
            if (tag.equals("off") || tag.equals("change") || tag.equals("always")) settings.put("tag", tag);
            String bg = s.optString("background", "");
            if (bg.matches("#[0-9a-fA-F]{6}")) settings.put("background", bg);
            for (String k : new String[]{"sleepFrom", "sleepTo"})
                if (s.optString(k, "").matches("([01][0-9]|2[0-3]):[0-5][0-9]")) settings.put(k, s.optString(k));
        } catch (JSONException e) { throw new IllegalStateException(e); }
    }

    private void save() throws IOException {
        try {
            JSONObject o = new JSONObject();
            o.put("settings", settings); o.put("pin", pin); o.put("key", key); o.put("wallets", wallets());
            o.put("shows", shows()); o.put("active", active); o.put("last", last); o.put("edits", edits);
            o.put("tokens", new JSONArray(tokens));
            JSONArray a = new JSONArray();
            for (Item i : items) a.put(i.json());
            o.put("items", a);
            File tmp = new File(dir, "library.tmp");
            FileOutputStream out = new FileOutputStream(tmp);
            try { out.write(o.toString(1).getBytes("UTF-8")); out.getFD().sync(); } finally { out.close(); }
            File bak = new File(dir, "library.bak.json");
            if (index.isFile()) { bak.delete(); index.renameTo(bak); }
            if (!tmp.renameTo(index)) throw new IOException("Can't save the art list");
        } catch (JSONException e) { throw new IOException(e.toString()); }
    }

    public synchronized JSONObject settings() {
        try { return new JSONObject(settings.toString()); } catch (JSONException e) { throw new IllegalStateException(e); }
    }
    public synchronized void updateSettings(JSONObject s) throws IOException { applySettings(s); save(); }
    public synchronized String pin() { return pin; }

    public synchronized String key() { return key; }
    public synchronized void setKey(String k) throws IOException { key = k; save(); }
    public synchronized JSONArray wallets() {
        JSONArray a = new JSONArray();
        try { for (Map.Entry<String, String> e : wallets.entrySet()) a.put(new JSONObject().put("address", e.getKey()).put("name", e.getValue())); }
        catch (JSONException e) { throw new IllegalStateException(e); }
        return a;
    }
    public synchronized void addWallet(String address, String name) throws IOException {
        if (name.length() > 0 || !wallets.containsKey(address)) wallets.put(address, name);
        save();
    }
    public synchronized void removeWallet(String address) throws IOException { wallets.remove(address); save(); }

    public synchronized boolean hasNft(String nft) {
        for (Item i : items) if (i.nft.equals(nft)) return true;
        return false;
    }
    /** Either part may be missing. A live page keeps the still beside it for when the page can't load. */
    public synchronized Item addNft(String nft, String name, String artist, String collection, Fetcher.Got motion, Fetcher.Got still) throws IOException {
        Item i = new Item();
        i.id = newId(); i.nft = nft; i.name = name; i.artist = artist; i.collection = collection; i.url = ""; i.file = "";
        Fetcher.Got main = motion != null ? motion : still;
        if (main.page != null) { i.type = WEB; i.url = main.page; }
        else { i.type = typeFor("x." + main.ext); i.file = place(main, i.id); i.size = new File(dir, i.file).length(); }
        if (i.type.equals(WEB) && still != null && still != main) i.still = place(still, i.id + "s");
        i.quality = QUALITY;
        measure(i);
        items.add(i);
        JSONObject e = edits.optJSONObject(nft);
        if (e != null) { edit(i, e); edits.remove(nft); }
        // Slideshows from a loaded setup hold the NFT's own name until it arrives.
        for (Show s : shows) { int at = s.ids.indexOf(nft); if (at >= 0) s.ids.set(at, i.id); }
        save();
        return i;
    }
    /** Raised when the search for sharper files improves, so older pieces get checked again. */
    static final int QUALITY = 1;

    private static void shape(Item i, JSONObject o) {
        String s = o.optString("shape");
        if (s.equals("") || s.equals("portrait") || s.equals("landscape") || s.equals("square")) i.shape = s;
    }
    File shown(Item i) {
        String f = i.type.equals(WEB) ? i.still : i.file;
        return f.length() == 0 ? null : new File(dir, f);
    }
    private void measure(Item i) {
        File f = shown(i);
        if (f != null && !f.isFile()) return;
        Measure m = f == null ? new Measure() : Measure.of(f);
        i.w = m.w; i.h = m.h; i.moves = m.moves; i.measured = true;
    }
    /** Measures art that was hung before sizes were kept. Reads files without holding up the frame. */
    boolean measureAll() throws IOException {
        boolean any = false;
        for (Item i : all()) if (!i.measured) { measure(i); any |= i.measured; }
        if (any) synchronized (this) { save(); }
        return any;
    }
    public synchronized List<String> unchecked() {
        List<String> l = new ArrayList<String>();
        for (Item i : items) if (i.nft.length() > 0 && i.quality < QUALITY) l.add(i.nft);
        return l;
    }
    public synchronized Item byNft(String nft) {
        for (Item i : items) if (i.nft.equals(nft)) return i;
        return null;
    }
    /** Swaps in a sharper file for a piece already on the frame. Null means nothing better was found. */
    public synchronized boolean sharpen(String nft, Fetcher.Got better) throws IOException {
        Item i = byNft(nft);
        if (i == null) return false;
        if (better != null) {
            boolean web = i.type.equals(WEB);
            String old = web ? i.still : i.file, type = typeFor("x." + better.ext);
            // A new name each time, so nothing on screen or in a browser's memory gets mixed up.
            String now = place(better, i.id + (web ? "s" : "") + Integer.toString(rnd.nextInt(46656), 36));
            if (web) i.still = now; else { i.file = now; i.type = type; i.size = new File(dir, now).length(); }
            measure(i);
            new File(dir, i.id + ".thumb").delete();
            i.quality = QUALITY;
            save();
            if (old.length() > 0) new File(dir, old).delete();
            return true;
        }
        i.quality = QUALITY;
        save();
        return false;
    }

    private static void edit(Item i, JSONObject o) {
        String n = o.optString("name").trim(), a = o.optString("artist").trim(), f = o.optString("fit");
        if (n.length() > 0) i.name = n.length() > 200 ? n.substring(0, 200) : n;
        i.artist = a.length() > 200 ? a.substring(0, 200) : a;
        i.tag = o.optBoolean("tag", true);
        i.live = o.optBoolean("live", true);
        i.hidden = o.optBoolean("hidden");
        shape(i, o);
        i.fit = f.equals("fill") || f.equals("whole") ? f : "";
    }
    /** Applies a saved setup and returns the NFTs it needs that aren't here yet. */
    public synchronized JSONArray load(JSONObject o) throws IOException {
        if (o.optInt("artframe") != 1) throw new IOException("That isn't an Art Frame setup file");
        JSONArray need = new JSONArray(), a = o.optJSONArray("items");
        Map<String, String> here = new HashMap<String, String>();
        for (Item i : items) if (i.nft.length() > 0) here.put(i.nft, i.id);
        try {
            for (int k = 0; a != null && k < a.length() && k < 500; k++) {
                JSONObject e = a.optJSONObject(k);
                String nft = e == null ? "" : e.optString("nft");
                if (!nft.matches("[a-z0-9-]+:0x[0-9a-f]{40}:[0-9a-zA-Z]+")) continue;
                if (here.containsKey(nft)) edit(get(here.get(nft)), e);
                else { edits.put(nft, e); need.put(nft); }
            }
        } catch (JSONException e) { throw new IOException("That setup file is damaged"); }
        a = o.optJSONArray("shows");
        for (int k = 0; a != null && k < a.length() && k < 100; k++) {
            JSONObject e = a.optJSONObject(k);
            if (e == null) continue;
            Show s = null;
            for (Show x : shows) if (x.name.equals(e.optString("name"))) s = x;
            if (s == null) { s = new Show(); s.id = newId(); shows.add(s); }
            s.read(e);
            JSONArray n = e.optJSONArray("nfts");
            for (int j = 0; n != null && j < n.length(); j++) {
                String nft = n.optString(j), id = here.containsKey(nft) ? here.get(nft) : nft;
                if (nft.contains(":") && !s.ids.contains(id)) s.ids.add(id);
            }
            if (e.optBoolean("playing")) active = s.id;
        }
        a = o.optJSONArray("wallets");
        for (int k = 0; a != null && k < a.length(); k++) {
            JSONObject w = a.optJSONObject(k);
            if (w != null && w.optString("address").matches("0x[0-9a-f]{40}")) wallets.put(w.optString("address"), w.optString("name"));
        }
        if (o.optJSONObject("settings") != null) applySettings(o.optJSONObject("settings"));
        save();
        return need;
    }
    private String place(Fetcher.Got g, String as) throws IOException {
        String f = as + "." + g.ext;
        if (!g.part.renameTo(new File(dir, f))) throw new IOException("Can't store the file");
        g.part = null;
        return f;
    }

    public synchronized String newToken() throws IOException {
        byte[] b = new byte[24];
        rnd.nextBytes(b);
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format(Locale.US, "%02x", x & 255));
        tokens.add(s.toString());
        while (tokens.size() > 20) tokens.remove(0);
        save();
        return s.toString();
    }
    public synchronized boolean validToken(String t) { return t != null && tokens.contains(t); }

    public synchronized List<Item> all() { return new ArrayList<Item>(items); }
    public synchronized List<Item> visible() {
        List<Item> v = new ArrayList<Item>();
        Show s = show(active);
        if (s != null) for (String id : s.ids) { Item i = get(id); if (i != null && present(i)) v.add(i); }
        // An empty slideshow would leave a blank wall, so everything plays instead.
        if (v.isEmpty()) for (Item i : items) if (!i.hidden && present(i)) v.add(i);
        return v;
    }

    private static void copyAside(File from, File to) {
        try { FileInputStream in = new FileInputStream(from); try { WebServer.copy(in, to, -1); } finally { in.close(); } }
        catch (IOException e) { }
    }
    private boolean present(Item i) { return i.file.length() == 0 || new File(dir, i.file).isFile(); }
    /** The piece on screen, so a power cut resumes on it. */
    public synchronized String last() { return last; }
    public synchronized void setLast(String id) throws IOException { if (!id.equals(last)) { last = id; save(); } }

    private Show show(String id) {
        for (Show s : shows) if (s.id.equals(id)) return s;
        return null;
    }
    public synchronized JSONArray shows() {
        JSONArray a = new JSONArray();
        try { for (Show s : shows) a.put(s.json()); } catch (JSONException e) { throw new IllegalStateException(e); }
        return a;
    }
    public synchronized String active() { return show(active) == null ? "" : active; }
    public synchronized String saveShow(JSONObject o) throws IOException {
        Show s = show(o.optString("id"));
        if (s == null) {
            if (shows.size() >= 100) throw new IOException("That's a lot of slideshows. Delete one first");
            s = new Show();
            s.id = newId();
            shows.add(s);
        }
        s.read(o);
        for (Iterator<String> i = s.ids.iterator(); i.hasNext(); ) if (get(i.next()) == null) i.remove();
        save();
        return s.id;
    }
    public synchronized void deleteShow(String id) throws IOException {
        Show s = show(id);
        if (s != null) shows.remove(s);
        if (active.equals(id)) active = "";
        save();
    }
    /** An empty id plays everything on the frame. */
    public synchronized void play(String id) throws IOException {
        if (id.length() > 0 && show(id) == null) throw new IOException("That slideshow was deleted");
        active = id;
        save();
    }
    public synchronized void addToShow(String show, String nft) throws IOException {
        Show s = show(show);
        if (s == null) return;
        for (Item i : items) if (i.nft.equals(nft) && !s.ids.contains(i.id)) { s.ids.add(i.id); save(); return; }
    }
    /** Settings as the screen should use them: a slideshow brings its own timing. */
    public synchronized JSONObject playSettings() {
        JSONObject o = settings();
        Show s = show(active);
        try {
            o.put("active", active());
            o.put("activeName", s == null ? "" : s.name);
            if (s != null) o.put("seconds", s.seconds).put("shuffle", s.shuffle);
        } catch (JSONException e) { throw new IllegalStateException(e); }
        return o;
    }
    public synchronized Item get(String id) {
        for (Item i : items) if (i.id.equals(id)) return i;
        return null;
    }
    public File fileOf(Item i) { return new File(dir, i.file); }
    public File newPart() { return new File(dir, newId() + ".part"); }

    /** Moves a finished file into the library. */
    public synchronized Item addFile(File part, String name) throws IOException {
        String type = typeFor(name);
        if (type == null) { part.delete(); throw new IOException("This kind of file can't be shown: " + name); }
        Item i = new Item();
        i.id = newId(); i.type = type; i.url = "";
        i.name = baseName(name); i.file = i.id + "." + ext(name); i.size = part.length();
        if (!part.renameTo(new File(dir, i.file))) { part.delete(); throw new IOException("Can't store the file"); }
        measure(i);
        items.add(i);
        save();
        return i;
    }
    public synchronized Item addWeb(String url, String name) throws IOException {
        Item i = new Item();
        i.id = newId(); i.type = WEB; i.url = url; i.file = "";
        i.name = name == null || name.trim().length() == 0 ? url.replaceFirst("^https?://", "") : name.trim();
        items.add(i);
        save();
        return i;
    }
    public synchronized boolean hasCopy(String name, long size) {
        for (Item i : items) if (i.size == size && i.name.equals(baseName(name))) return true;
        return false;
    }
    public synchronized void change(String id, String action, String value) throws IOException {
        int at = -1;
        for (int k = 0; k < items.size(); k++) if (items.get(k).id.equals(id)) at = k;
        if (at < 0) throw new IOException("That piece is no longer on the frame");
        Item i = items.get(at);
        if (action.equals("delete")) {
            items.remove(at);
            for (Show s : shows) s.ids.remove(i.id);
            if (i.file.length() > 0) fileOf(i).delete();
            if (i.still.length() > 0) new File(dir, i.still).delete();
            new File(dir, i.id + ".thumb").delete();
        } else if (action.equals("hide")) i.hidden = true;
        else if (action.equals("unhide")) i.hidden = false;
        else if (action.equals("tag")) {
            try {
                JSONObject o = new JSONObject(value);
                String n = o.optString("name").trim(), a = o.optString("artist").trim();
                if (n.length() > 0) i.name = n.length() > 200 ? n.substring(0, 200) : n;
                i.artist = a.length() > 200 ? a.substring(0, 200) : a;
                i.tag = o.optBoolean("tag", true);
                shape(i, o);
            } catch (JSONException e) { throw new IOException("Unreadable title"); }
        }
        else if (action.equals("live")) i.live = true;
        else if (action.equals("still")) i.live = false;
        else if (action.equals("fit")) { if (value.equals("") || value.equals("fill") || value.equals("whole")) i.fit = value; }
        else if (action.equals("rename")) { if (value.trim().length() > 0) i.name = value.trim(); }
        else if (action.equals("earlier")) { if (at > 0) Collections.swap(items, at, at - 1); }
        else if (action.equals("later")) { if (at < items.size() - 1) Collections.swap(items, at, at + 1); }
        else if (action.equals("first")) { items.remove(at); items.add(0, i); }
        else throw new IOException("Unknown action");
        save();
    }

    private String newId() {
        return Long.toString(System.currentTimeMillis(), 36) + Integer.toString(rnd.nextInt(1679616) + 1679616, 36);
    }

    static String ext(String name) {
        int d = name.lastIndexOf('.');
        return d < 0 ? "" : name.substring(d + 1).toLowerCase(Locale.US);
    }
    static String baseName(String name) {
        name = name.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1);
        int d = name.lastIndexOf('.');
        return d > 0 ? name.substring(0, d) : name;
    }
    static String typeFor(String name) {
        String e = "," + ext(name) + ",";
        if (e.length() < 4) return null;
        if (",jpg,jpeg,png,bmp,".contains(e)) return IMAGE;
        if (",gif,webp,svg,apng,".contains(e)) return ANIM;
        if (",mp4,m4v,webm,mov,mkv,3gp,".contains(e)) return VIDEO;
        if (",html,htm,".contains(e)) return WEB;
        return null;
    }
    static String extForMime(String mime) {
        String m = mime == null ? "" : mime.toLowerCase(Locale.US).split(";")[0].trim();
        String[][] t = {{"image/jpeg","jpg"},{"image/jpg","jpg"},{"image/png","png"},{"image/bmp","bmp"},{"image/gif","gif"},
            {"image/webp","webp"},{"image/svg+xml","svg"},{"image/apng","apng"},{"video/mp4","mp4"},{"video/webm","webm"},
            {"video/quicktime","mov"},{"video/x-m4v","m4v"},{"video/x-matroska","mkv"},{"video/3gpp","3gp"}};
        for (String[] r : t) if (r[0].equals(m)) return r[1];
        return null;
    }
    static String readText(InputStream in) throws IOException {
        try {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            return b.toString("UTF-8");
        } finally { in.close(); }
    }

    /** True when minute-of-day "now" falls between from and to, including ranges that cross midnight. */
    static boolean inRange(int now, String from, String to) {
        int a = mins(from), b = mins(to);
        if (a == b) return false;
        return a < b ? now >= a && now < b : now >= a || now < b;
    }
    private static int mins(String hhmm) {
        return Integer.parseInt(hhmm.substring(0, 2)) * 60 + Integer.parseInt(hhmm.substring(3, 5));
    }
}
