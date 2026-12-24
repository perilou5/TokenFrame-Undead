package app.artframe.player;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import io.nayuki.qrcodegen.QrCode;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;

/** The wall display: shows the art, and an on-screen menu for a mouse, keyboard, remote or touch. */
public class MainActivity extends Activity implements Piece.Host, WebServer.Player {
    private static final int FADE = 900;
    private static volatile WebServer server;
    private static volatile int port;
    private static volatile MainActivity front;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private Library lib;
    private FrameLayout root, stage, art;
    private LinearLayout panel;
    private TextView note, tagTitle, tagArtist;
    private LinearLayout tag;
    private String tagged = "";
    private Piece now, next;
    private JSONObject set;
    private List<String> deck = new ArrayList<String>();
    private boolean held, asleep, visible, setupShown;
    private int failures;
    private volatile int stageW, stageH;
    private long awakeUntil;
    private String shownAs = "";
    private volatile String showing = "", trouble = "";
    private volatile boolean heldCopy, asleepCopy;

    private final Runnable advance = new Runnable() { public void run() { step(1); } };
    private final Runnable clock = new Runnable() { public void run() { checkSleep(); main.postDelayed(this, 15000); } };
    private final Runnable closePanel = new Runnable() { public void run() { hidePanel(); if (now == null) step(1); } };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
            | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD);
        root = new FrameLayout(this);
        root.setClipChildren(false);
        stage = new FrameLayout(this);
        art = new FrameLayout(this);
        stage.addView(art, new FrameLayout.LayoutParams(-1, -1));
        root.addView(stage, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        tag = new LinearLayout(this);
        tag.setOrientation(LinearLayout.VERTICAL);
        tag.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        tag.setAlpha(0f);
        tagTitle = line(20);
        tagArtist = line(15);
        tag.addView(tagTitle);
        tag.addView(tagArtist);
        stage.addView(tag);
        note = new TextView(this);
        note.setTextColor(0xFFF2EFE8);
        note.setPadding(dp(18), dp(10), dp(18), dp(10));
        note.setBackground(box(0xE6201E1B, 8));
        note.setVisibility(View.GONE);
        FrameLayout.LayoutParams np = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        np.bottomMargin = dp(28);
        stage.addView(note, np);
        setContentView(root);
        open();
    }

    private final long born = SystemClock.elapsedRealtime();
    /** Waits quietly for storage at power-on, then starts playing. */
    private void open() {
        boolean longWait = SystemClock.elapsedRealtime() - born > 180000;
        try { lib = App.library(longWait); }
        catch (IOException e) {
            App.log("Waiting for storage: " + e.getMessage());
            if (longWait) say("The art folder can't be opened yet: " + e.getMessage() + ". Still trying", 40000);
            else if (SystemClock.elapsedRealtime() - born > 8000) say("Starting up\u2026", 4000);
            main.postDelayed(new Runnable() { public void run() { open(); } }, longWait ? 30000 : 2000);
            return;
        }
        note.setVisibility(View.GONE);
        set = lib.playSettings();
        front = this;
        Measure.video = new Measure.Video() { public int[] read(File f) { return Films.read(f); } };
        if (set.optBoolean("hires")) sharpScreen(true);
        startServer();
        root.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            public void onLayoutChange(View v, int l, int t, int r, int bt, int ol, int ot, int or, int ob) {
                if (r - l != or - ol || bt - t != ob - ot) main.post(new Runnable() { public void run() { layoutStage(); } });
            }
        });
        if (root.getWidth() > 0) layoutStage();
        if (visible) { main.removeCallbacks(clock); main.post(clock); }
    }

    private void startServer() {
        if (server != null) return;
        try {
            if (Build.VERSION.SDK_INT < 29) try { Roots.install(getAssets().open("roots.pem")); } catch (Exception e) { App.log("Roots: " + e); }
            byte[] page = Library.readText(getAssets().open("index.html")).getBytes("UTF-8");
            // Looks the activity up each time, because Android may replace it while the server keeps running.
            final WebServer s = new WebServer(lib, new WebServer.Player() {
                public void command(String a, String id) { if (front != null) front.command(a, id); }
                public JSONObject status() throws JSONException { return front == null ? new JSONObject() : front.status(); }
                public void changed() { if (front != null) front.changed(); }
                public byte[] thumb(Library.Item i) { return Thumbs.get(lib, i); }
                public String update(File f) { return front == null ? "The frame app isn't on screen right now" : front.update(f); }
            }, page);
            // Off the main thread, where some Android versions forbid opening network connections.
            Thread t = new Thread(new Runnable() { public void run() {
                try { port = s.start(8080); server = s; s.tidy(45000); }
                catch (IOException e) { App.log("Server: " + e); trouble = "Phone control couldn't start: " + e.getMessage(); }
            } }, "start");
            t.start();
            t.join(3000);
        } catch (Exception e) { App.log("Server: " + e); trouble = "Phone control couldn't start: " + e.getMessage(); }
    }

    @Override protected void onResume() {
        super.onResume();
        visible = true;
        immersive();
        if (modes == null && Build.VERSION.SDK_INT >= 23) try { modes = Screen.modes(this); } catch (RuntimeException e) { App.log("Screen modes: " + e); }
        main.removeCallbacks(clock);
        if (lib == null) return;
        main.post(clock);
        if (now != null) { now.resume(); schedule(); }
        if (stageW > 0 && (now == null || next != null)) { drop(next); next = null; step(1); }
    }
    @Override protected void onPause() {
        visible = false;
        main.removeCallbacks(clock);
        main.removeCallbacks(advance);
        if (now != null) now.pause();
        super.onPause();
    }
    @Override protected void onDestroy() {
        if (front == this) front = null;
        main.removeCallbacksAndMessages(null);
        drop(next); drop(now);
        next = now = null;
        super.onDestroy();
    }
    @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) immersive(); }
    private void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    // ---- Playing ----

    private void layoutStage() {
        int w = root.getWidth(), h = root.getHeight(), r = set.optInt("rotation");
        if (w == 0 || h == 0) return;
        boolean side = r == 90 || r == 270;
        stageW = side ? h : w;
        stageH = side ? w : h;
        stage.setLayoutParams(new FrameLayout.LayoutParams(stageW, stageH, Gravity.CENTER));
        stage.setRotation(r);
        root.setBackgroundColor(asleep ? Color.BLACK : bg());
        layoutTag();
        boolean open = panel != null;
        hidePanel();
        replay();
        if (open) showMenu();
    }
    private int bg() { return Color.parseColor(set.optString("background", "#000000")); }

    // ---- Title tag ----

    private TextView line(int size) {
        TextView t = new TextView(this);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setGravity(Gravity.RIGHT);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, dp(size));
        return t;
    }
    private final Runnable fadeTag = new Runnable() { public void run() { tag.animate().alpha(0f).setDuration(FADE); } };

    /** "always" gives the tag its own strip below the art. "change" lays it over the art for a moment. */
    private void layoutTag() {
        boolean strip = set.optString("tag").equals("always");
        int high = dp(64);
        FrameLayout.LayoutParams a = new FrameLayout.LayoutParams(-1, -1);
        a.bottomMargin = strip ? high : 0;
        art.setLayoutParams(a);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(strip ? -1 : -2, strip ? high : -2, Gravity.BOTTOM | Gravity.RIGHT);
        p.leftMargin = p.rightMargin = dp(24);
        p.bottomMargin = strip ? 0 : dp(26);
        tag.setLayoutParams(p);
        tag.setPadding(strip ? 0 : dp(20), strip ? 0 : dp(10), strip ? 0 : dp(20), strip ? 0 : dp(10));
        tag.setBackground(strip ? null : box(0xCC151311, 6));
        int b = bg();
        boolean light = strip && Color.red(b) * 299 + Color.green(b) * 587 + Color.blue(b) * 114 > 140000;
        tagTitle.setTextColor(light ? 0xFF1B1A18 : 0xFFF2EFE8);
        tagArtist.setTextColor(light ? 0xFF55514A : 0xFFBDB7AB);
        tagged = "";
    }
    private void showTag() {
        Library.Item i = now == null ? null : lib.get(now.item.id);
        boolean on = i != null && i.tag && !set.optString("tag").equals("off") && i.name.length() > 0;
        // With no artist on record, name the collection unless the title already does.
        String by = !on ? "" : i.artist.length() > 0 ? i.artist : i.name.toLowerCase(Locale.getDefault()).contains(i.collection.toLowerCase(Locale.getDefault())) ? "" : i.collection;
        String want = on ? i.id + "\n" + i.name + "\n" + by : "-";
        if (want.equals(tagged)) return;
        tagged = want;
        main.removeCallbacks(fadeTag);
        tag.animate().cancel();
        tag.setAlpha(0f);
        if (!on) return;
        tagTitle.setText(i.name);
        tagArtist.setText(by);
        tagArtist.setVisibility(by.length() > 0 ? View.VISIBLE : View.GONE);
        tag.animate().alpha(1f).setDuration(FADE);
        if (set.optString("tag").equals("change")) main.postDelayed(fadeTag, 12000);
    }

    private void replay() {
        Library.Item i = lib.get(now == null ? lib.last() : now.item.id);
        if (now == null && i != null) { boolean in = false; for (Library.Item x : lib.visible()) if (x.id.equals(i.id)) in = true; if (!in) i = null; }
        if (i == null) step(1); else show(i);
    }

    private void step(int by) {
        main.removeCallbacks(advance);
        if (!visible || asleep || stageW == 0) return;
        List<Library.Item> v = lib.visible();
        if (v.isEmpty()) { clearArt(); showSetup(); return; }
        int at = -1;
        String cur = next != null ? next.item.id : now != null ? now.item.id : "";
        for (int k = 0; k < v.size(); k++) if (v.get(k).id.equals(cur)) at = k;
        if (set.optBoolean("shuffle") && by > 0 && v.size() > 2) {
            // Deal every piece once before any repeats.
            Library.Item pick = null;
            while (pick == null) {
                if (deck.isEmpty()) for (Library.Item i : v) if (!i.id.equals(cur)) deck.add(random.nextInt(deck.size() + 1), i.id);
                Library.Item c = lib.get(deck.remove(0));
                if (c != null) for (Library.Item x : v) if (x.id.equals(c.id)) pick = c;
            }
            show(pick);
        } else show(v.get(((at < 0 && by < 0 ? 0 : at) + by + v.size()) % v.size()));
    }

    private void show(Library.Item i) { show(i, false); }
    private void show(Library.Item i, boolean still) {
        main.removeCallbacks(advance);
        if (asleep || !visible) return;
        if (setupShown) hidePanel();
        if (next != null) { drop(next); next = null; }
        if (now != null && i.type.equals(Library.VIDEO)) now.freeze();
        try {
            next = Piece.create(this, lib, i, this, stageW, stageH, set.optBoolean("fill"), bg(), set.optBoolean("sound"),
                set.optInt("seconds", 60) * 1000L, held || lib.visible().size() == 1, still);
            shownAs = as(i);
        } catch (RuntimeException e) {
            // For example, the system browser is missing or being updated.
            App.log("Show " + i.name + ": " + e);
            trouble = i.name + ": " + e.getMessage();
            next = null;
            retry();
            return;
        }
        next.view.setAlpha(0f);
        art.addView(next.view, new FrameLayout.LayoutParams(-1, -1));
        final Piece mine = next;
        main.postDelayed(new Runnable() { public void run() { if (next == mine && visible) failed(mine, "it took too long to open"); } }, 45000);
    }

    @Override public void ready(Piece p) {
        if (p != next) return;
        final Piece old = now;
        now = p;
        next = null;
        failures = 0;
        trouble = "";
        showing = p.item.id;
        final String id = p.item.id;
        new Thread(new Runnable() { public void run() { try { lib.setLast(id); } catch (IOException e) { App.log("Last: " + e); } } }, "last").start();
        p.view.animate().alpha(1f).setDuration(FADE);
        if (old != null) old.view.animate().alpha(0f).setDuration(FADE).withEndAction(new Runnable() { public void run() { drop(old); } });
        showTag();
        schedule();
    }
    private void schedule() {
        main.removeCallbacks(advance);
        if (now != null && now.stay > 0 && !held && lib.visible().size() > 1) main.postDelayed(advance, now.stay);
    }
    @Override public void finished(Piece p) { if (p == now) step(1); }
    @Override public void failed(Piece p, String why) {
        App.log("Skipped " + p.item.name + ": " + why);
        if (p == next && !p.still && p.item.type.equals(Library.WEB) && p.item.still.length() > 0 && p.item.live) {
            // The live version can't load right now, so hang its still picture instead.
            drop(next);
            next = null;
            show(p.item, true);
            return;
        }
        trouble = p.item.name + ": " + why;
        if (p == next) { drop(next); next = null; retry(); }
        else if (p == now) { main.removeCallbacks(advance); retry(); }
    }
    private static String as(Library.Item i) { return i.id + i.live + i.fit + i.file + i.still; }
    private void retry() {
        failures++;
        main.removeCallbacks(advance);
        final boolean all = failures >= Math.max(1, lib.visible().size());
        if (all) say("Trouble showing " + trouble, 8000);
        main.postDelayed(advance, all ? 20000 : 500);
    }
    private void drop(Piece p) {
        if (p == null || p.released) return;
        p.view.animate().cancel();
        art.removeView(p.view);
        p.release();
    }
    private void clearArt() {
        drop(next); drop(now);
        next = now = null;
        showing = "";
        showTag();
    }

    private void checkSleep() {
        Calendar c = Calendar.getInstance();
        boolean want = set.optBoolean("sleep") && SystemClock.elapsedRealtime() > awakeUntil
            && Library.inRange(c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE), set.optString("sleepFrom"), set.optString("sleepTo"));
        if (want == asleep) return;
        asleep = asleepCopy = want;
        WindowManager.LayoutParams p = getWindow().getAttributes();
        p.screenBrightness = want ? 0f : -1f;
        getWindow().setAttributes(p);
        root.setBackgroundColor(want ? Color.BLACK : bg());
        main.removeCallbacks(advance);
        if (want) { hidePanel(); clearArt(); } else step(1);
    }
    private void wake() {
        awakeUntil = SystemClock.elapsedRealtime() + 300000;
        checkSleep();
    }
    private void setHeld(boolean on) {
        held = heldCopy = on;
        if (now != null) now.hold(on || lib.visible().size() == 1);
        schedule();
    }

    // ---- Called by the phone page, on the server's threads ----

    @Override public void command(final String action, final String id) {
        main.post(new Runnable() { public void run() {
            if (action.equals("next") || action.equals("previous") || action.equals("show")) wake();
            if (action.equals("next")) step(1);
            else if (action.equals("previous")) step(-1);
            else if (action.equals("sharp-try") && modes != null && modes[2] != 0) {
                // Goes back by itself unless someone confirms the picture is still there.
                trying = true;
                sharpScreen(true);
                main.removeCallbacks(undo);
                main.postDelayed(undo, 25000);
            } else if (action.equals("sharp-keep") || action.equals("sharp-off")) {
                boolean on = action.equals("sharp-keep") && trying;
                main.removeCallbacks(undo);
                trying = false;
                sharpScreen(on);
                try { lib.updateSettings(new JSONObject().put("hires", on)); } catch (Exception e) { say("Couldn't save: " + e.getMessage(), 5000); }
                changed();
            }
            else if (action.equals("hold")) setHeld(true);
            else if (action.equals("play")) setHeld(false);
            else if (action.equals("show")) { Library.Item i = lib.get(id); if (i != null) show(i); }
        } });
    }
    @Override public JSONObject status() throws JSONException {
        return new JSONObject().put("showing", showing).put("held", heldCopy).put("asleep", asleepCopy).put("trouble", trouble).put("w", stageW).put("h", stageH).put("version", version()).put("screen", screen());
    }
    @Override public byte[] thumb(Library.Item i) { return Thumbs.get(lib, i); }
    // ---- Screen resolution ----

    private volatile int[] modes;
    private volatile boolean trying;
    private final Runnable undo = new Runnable() { public void run() { trying = false; sharpScreen(false); } };

    /** What the art is drawn at, what the panel reports, and a sharper mode when the screen offers one. */
    private JSONObject screen() throws JSONException {
        int[] m = modes;
        JSONObject o = new JSONObject().put("trying", trying).put("on", set != null && set.optBoolean("hires"));
        String panel = panel();
        if (panel.length() > 0) o.put("panel", panel);
        if (m != null && m[2] != 0) o.put("best", m[3] + "x" + m[4]);
        return o;
    }
    /** Many display boards note their panel's real size here even when Android itself runs smaller. */
    private static String panel() {
        for (String k : new String[]{"sys.display-size", "vendor.display-size"}) try {
            String v = (String) Class.forName("android.os.SystemProperties").getMethod("get", String.class).invoke(null, k);
            if (v != null && v.trim().matches("\\d{3,5}x\\d{3,5}")) return v.trim();
        } catch (Exception e) { }
        return "";
    }
    private void sharpScreen(boolean on) {
        if (Build.VERSION.SDK_INT < 23) return;
        try {
            if (modes == null) modes = Screen.modes(this);
            Screen.use(this, on ? modes[2] : 0);
        } catch (RuntimeException e) { App.log("Screen mode: " + e); }
    }

    private String version() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { return ""; }
    }
    /** Only a newer Art Frame is accepted. Android itself also refuses one signed by anyone else. */
    @Override public String update(File f) {
        android.content.pm.PackageInfo p = getPackageManager().getPackageArchiveInfo(f.getPath(), 0);
        if (p == null) return "That file isn't an Android app";
        if (!getPackageName().equals(p.packageName)) return "That's a different app, not an Art Frame update";
        int mine = 0;
        try { mine = getPackageManager().getPackageInfo(getPackageName(), 0).versionCode; } catch (Exception e) { }
        if (p.versionCode < mine) return "That's an older version (" + p.versionName + ") than the one on the frame (" + version() + ")";
        final File dest = App.updateFile(this);
        dest.delete();
        if (!f.renameTo(dest)) {
            try { FileInputStream in = new FileInputStream(f); try { WebServer.copy(in, dest, -1); } finally { in.close(); } f.delete(); }
            catch (IOException e) { return "The frame couldn't store the update: " + e.getMessage(); }
        }
        final String name = p.versionName;
        main.post(new Runnable() { public void run() {
            try {
                Uri u = Build.VERSION.SDK_INT >= 24 ? Uri.parse("content://app.artframe.player.apk/update.apk") : Uri.fromFile(dest);
                Intent i = new Intent(Intent.ACTION_INSTALL_PACKAGE).setData(u)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                hidePanel();
                startActivity(i);
                App.log("Update to " + name + " offered");
            } catch (RuntimeException e) { say("This frame couldn't open the installer: " + e.getMessage(), 15000); }
        } });
        return null;
    }
    @Override public void changed() {
        main.post(new Runnable() { public void run() {
            JSONObject old = set;
            set = lib.playSettings();
            if (!visible) return;
            boolean redraw = false;
            for (String k : new String[]{"fill", "rotation", "background", "sound", "tag"}) if (!old.opt(k).equals(set.opt(k))) redraw = true;
            checkSleep();
            Library.Item i = now == null ? null : lib.get(now.item.id);
            if (!redraw) showTag();
            if (!old.optString("active").equals(set.optString("active"))) {
                // A slideshow was started or stopped: begin at its first piece.
                deck.clear();
                held = heldCopy = false;
                List<Library.Item> v = lib.visible();
                if (redraw) layoutStage();
                if (!v.isEmpty()) show(v.get(set.optBoolean("shuffle") ? random.nextInt(v.size()) : 0)); else step(1);
                return;
            }
            boolean member = false;
            for (Library.Item x : lib.visible()) if (i != null && x.id.equals(i.id)) member = true;
            if (redraw) layoutStage();
            else if (i != null && next == null && shownAs.startsWith(i.id) && !shownAs.equals(as(i))) show(i);
            else if (i == null || (i.hidden && !member)) { if (next == null || lib.visible().isEmpty()) step(1); }
            else {
                now.hold(held || lib.visible().size() == 1);
                if (old.optInt("seconds") != set.optInt("seconds") && !(now instanceof Piece.Video)) now.stay = set.optInt("seconds") * 1000L;
                schedule();
            }
        } });
    }

    // ---- On-screen menu ----

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (lib != null && panel == null) {
            if (e.getAction() == MotionEvent.ACTION_UP) { wake(); showMenu(); }
            return true;
        }
        keepPanel();
        return super.dispatchTouchEvent(e);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        if (lib == null || k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_DOWN) return super.dispatchKeyEvent(e);
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0;
        if (panel != null && !setupShown) {
            if (k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_ESCAPE) { if (down) hidePanel(); return true; }
            keepPanel();
            return super.dispatchKeyEvent(e);
        }
        if (KeyEvent.isModifierKey(k)) return super.dispatchKeyEvent(e);
        if (down) {
            wake();
            if (k == KeyEvent.KEYCODE_R) put("rotation", (set.optInt("rotation") + 90) % 360);
            else if (k == KeyEvent.KEYCODE_DPAD_RIGHT || k == KeyEvent.KEYCODE_MEDIA_NEXT) step(1);
            else if (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_MEDIA_PREVIOUS) step(-1);
            else showMenu();
        }
        return true;
    }

    private void keepPanel() {
        main.removeCallbacks(closePanel);
        if (panel != null && !setupShown) main.postDelayed(closePanel, 90000);
    }
    private void hidePanel() {
        main.removeCallbacks(closePanel);
        if (panel != null) stage.removeView(panel);
        panel = null;
        setupShown = false;
    }
    private LinearLayout newPanel() {
        hidePanel();
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(26), dp(22), dp(26), dp(22));
        panel.setBackground(box(0xF2201E1B, 14));
        panel.setClickable(true);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Math.min(dp(440), stageW - dp(24)), -2, Gravity.CENTER);
        stage.addView(panel, p);
        return panel;
    }

    /** First screen, and "Connect a phone": address, code and a QR to scan. */
    private void showSetup() {
        if (setupShown) return;
        newPanel();
        setupShown = true;
        fillSetup(true);
    }
    private void fillSetup(final boolean first) {
        panel.removeAllViews();
        final String ip = address();
        panel.addView(text(first ? "Ready for art" : "Connect a phone", 26, true));
        if (ip == null || server == null) {
            panel.addView(text(server == null ? trouble : "This frame isn't on Wi-Fi yet. Open Android settings, join your home Wi-Fi, then come back here.", 16, false));
        } else {
            String url = "http://" + ip + ":" + port;
            panel.addView(text("On a phone or computer using the same Wi-Fi, scan this or type the address into a browser.", 16, false));
            ImageView q = new ImageView(this);
            q.setImageDrawable(qr(url));
            LinearLayout.LayoutParams qp = new LinearLayout.LayoutParams(dp(170), dp(170));
            qp.gravity = Gravity.CENTER_HORIZONTAL;
            qp.topMargin = qp.bottomMargin = dp(12);
            panel.addView(q, qp);
            panel.addView(text(url, 20, true));
            if (lib.settings().optBoolean("askCode")) panel.addView(text("Code: " + lib.pin().substring(0, 3) + " " + lib.pin().substring(3), 20, true));
        }
        button("Turn the screen", new Runnable() { public void run() { turnSetup(first); } });
        button(first ? "More options" : "Back to menu", new Runnable() { public void run() { showMenu(); } }).requestFocus();
        final LinearLayout mine = panel;
        main.postDelayed(new Runnable() { public void run() {
            // Wi-Fi often joins a little after boot.
            if (panel == mine) { String n = address(); if (ip == null ? n != null : !ip.equals(n)) fillSetup(first); else main.postDelayed(this, 3000); }
        } }, 3000);
    }

    private void turnSetup(final boolean first) {
        try { lib.updateSettings(new JSONObject().put("rotation", (set.optInt("rotation") + 90) % 360)); } catch (Exception e) { say("Couldn't save: " + e.getMessage(), 5000); }
        hidePanel();
        changed();
        main.postDelayed(new Runnable() { public void run() {
            if (first && lib.visible().isEmpty()) showSetup(); else { newPanel(); fillSetup(false); keepPanel(); }
        } }, 200);
    }

    private void showMenu() {
        newPanel();
        keepPanel();
        final int count = lib.visible().size();
        panel.addView(text("Art Frame", 24, true));
        LinearLayout row = new LinearLayout(this);
        panel.addView(row, new LinearLayout.LayoutParams(-1, -2));
        Button f = small(row, "Previous", new Runnable() { public void run() { step(-1); } });
        small(row, held ? "Play" : "Hold", new Runnable() { public void run() { setHeld(!held); if (panel != null) showMenu(); } });
        small(row, "Next", new Runnable() { public void run() { step(1); } });
        f.requestFocus();
        if (lib.shows().length() > 0) button("Slideshow: " + (set.optString("active").length() == 0 ? "Everything" : set.optString("activeName")), new Runnable() { public void run() { nextShow(); } });
        button("Connect a phone", new Runnable() { public void run() { newPanel(); fillSetup(false); keepPanel(); } });
        button("Copy art from USB", new Runnable() { public void run() { importUsb(); } });
        button("Turn picture (" + set.optInt("rotation") + "°)", new Runnable() { public void run() { put("rotation", (set.optInt("rotation") + 90) % 360); } });
        button(set.optBoolean("fill") ? "Show whole picture" : "Fill the screen", new Runnable() { public void run() { put("fill", !set.optBoolean("fill")); } });
        button("Android settings", new Runnable() { public void run() { open(new Intent(Settings.ACTION_SETTINGS)); } });
        button("Choose what opens at startup", new Runnable() { public void run() { home(); } });
        button("Close menu", new Runnable() { public void run() { hidePanel(); if (count == 0) step(1); } });
    }
    /** Steps through: everything, then each slideshow. */
    private void nextShow() {
        JSONArray a = lib.shows();
        int at = -1;
        for (int i = 0; i < a.length(); i++) if (a.optJSONObject(i).optString("id").equals(set.optString("active"))) at = i;
        try { lib.play(at + 1 < a.length() ? a.optJSONObject(at + 1).optString("id") : ""); } catch (IOException e) { say("Couldn't start it: " + e.getMessage(), 5000); }
        changed();
        main.post(new Runnable() { public void run() { if (panel != null) showMenu(); } });
    }
    private void put(String k, Object v) {
        try { lib.updateSettings(new JSONObject().put(k, v)); } catch (Exception e) { say("Couldn't save: " + e.getMessage(), 5000); }
        changed();
        if (panel != null) main.post(new Runnable() { public void run() { if (panel != null) showMenu(); } });
    }
    private void home() {
        Intent i = new Intent(Settings.ACTION_HOME_SETTINGS);
        if (i.resolveActivity(getPackageManager()) == null) i = new Intent(Settings.ACTION_SETTINGS);
        open(i);
    }
    private void open(Intent i) {
        try { hidePanel(); startActivity(i); } catch (RuntimeException e) { say("This frame doesn't offer that screen", 5000); }
    }

    private void importUsb() {
        say("Looking for art on the USB stick…", 600000);
        new Thread(new Runnable() { public void run() {
            final List<File> found = UsbImport.find(MainActivity.this);
            if (found.isEmpty()) {
                main.post(new Runnable() { public void run() { say("No stick found directly. Opening the file picker", 5000); pick(); } });
                return;
            }
            main.post(new Runnable() { public void run() { say("Copying " + found.size() + " files…", 3600000); } });
            report(UsbImport.copyFiles(lib, found));
        } }, "usb").start();
    }
    private void pick() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true).putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "video/*", "text/html"});
        try { startActivityForResult(i, 7); }
        catch (RuntimeException e) { say("No art found on a USB stick, and this frame has no file picker. Use a phone instead", 10000); }
    }
    @Override protected void onActivityResult(int code, int result, Intent d) {
        if (code != 7 || result != RESULT_OK || d == null) { note.setVisibility(View.GONE); return; }
        final List<Uri> us = new ArrayList<Uri>();
        if (d.getClipData() != null) for (int k = 0; k < d.getClipData().getItemCount(); k++) us.add(d.getClipData().getItemAt(k).getUri());
        else if (d.getData() != null) us.add(d.getData());
        say("Copying " + us.size() + " files…", 3600000);
        new Thread(new Runnable() { public void run() { report(UsbImport.copyUris(MainActivity.this, lib, us)); } }, "pick").start();
    }
    private void report(final int[] r) {
        main.post(new Runnable() { public void run() {
            say(r[0] + " added" + (r[1] > 0 ? ", " + r[1] + " already here" : "") + (r[2] > 0 ? ", " + r[2] + " couldn't be copied" : ""), 8000);
            if (r[0] > 0 && panel != null) hidePanel();
            changed();
        } });
    }

    // ---- Small helpers ----

    private final Runnable hush = new Runnable() { public void run() { note.setVisibility(View.GONE); } };
    private void say(String s, long ms) {
        note.setText(s);
        note.setTextSize(TypedValue.COMPLEX_UNIT_PX, dp(16));
        note.setVisibility(View.VISIBLE);
        note.bringToFront();
        main.removeCallbacks(hush);
        main.postDelayed(hush, ms);
    }
    /** Sized from the screen itself, since display boards often report the wrong density. */
    private int dp(float v) {
        Point p = new Point();
        getWindowManager().getDefaultDisplay().getRealSize(p);
        return Math.max(1, Math.round(v * Math.min(p.x, p.y) / 620f));
    }
    private GradientDrawable box(int color, int r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(r));
        return g;
    }
    private TextView text(String s, int size, boolean strong) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, dp(size));
        t.setTextColor(strong ? 0xFFF2EFE8 : 0xFFC9C3B8);
        t.setPadding(0, 0, 0, dp(8));
        return t;
    }
    private Button make(String s, final Runnable r) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_PX, dp(16));
        b.setTextColor(0xFFF2EFE8);
        b.setStateListAnimator(null);
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setPadding(dp(10), dp(9), dp(10), dp(9));
        StateListDrawable d = new StateListDrawable();
        d.addState(new int[]{android.R.attr.state_pressed}, box(0xFF8A6A3A, 8));
        d.addState(new int[]{android.R.attr.state_focused}, box(0xFF8A6A3A, 8));
        d.addState(new int[]{android.R.attr.state_hovered}, box(0xFF5A5045, 8));
        d.addState(new int[]{}, box(0xFF3A3631, 8));
        b.setBackground(d);
        b.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { r.run(); } });
        return b;
    }
    private Button button(String s, Runnable r) {
        Button b = make(s, r);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(8);
        panel.addView(b, p);
        return b;
    }
    private Button small(LinearLayout row, String s, Runnable r) {
        Button b = make(s, r);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
        if (row.getChildCount() > 0) p.leftMargin = dp(8);
        row.addView(b, p);
        return b;
    }
    private Drawable qr(String s) {
        QrCode q = QrCode.encodeText(s, QrCode.Ecc.MEDIUM);
        int n = q.size + 8;
        Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) b.setPixel(x, y, q.getModule(x - 4, y - 4) ? Color.BLACK : Color.WHITE);
        BitmapDrawable d = new BitmapDrawable(getResources(), b);
        d.setFilterBitmap(false);
        return d;
    }
    private static String address() {
        String any = null;
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!n.isUp() || n.isLoopback()) continue;
                for (InetAddress a : Collections.list(n.getInetAddresses())) if (a instanceof Inet4Address && !a.isLinkLocalAddress()) {
                    if (n.getName().startsWith("wlan") || n.getName().startsWith("eth")) return a.getHostAddress();
                    if (a.isSiteLocalAddress()) any = a.getHostAddress();
                }
            }
        } catch (Exception e) { App.log("Address: " + e); }
        return any;
    }
}
