package app.artframe.player;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.BitmapDrawable;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.ImageView;
import java.io.ByteArrayInputStream;
import java.io.File;

/** One artwork on screen. Every method runs on the main thread. */
abstract class Piece {
    interface Host {
        void ready(Piece p);
        void failed(Piece p, String why);
        /** A video reached its end and may be followed by the next piece. */
        void finished(Piece p);
    }

    final Library.Item item;
    final Host host;
    View view;
    /** How long to stay up; 0 means until finished() is called. */
    long stay;
    boolean released;
    /** Showing the still picture of a piece that can also run live. */
    boolean still;

    Piece(Library.Item item, Host host, long stay) { this.item = item; this.host = host; this.stay = stay; }
    /** Frees the video chip for the next piece; the last frame stays visible. */
    void freeze() { }
    void hold(boolean on) { }
    void pause() { }
    void resume() { }
    void release() { released = true; }

    static Piece create(Context c, Library lib, Library.Item i, Host h, int w, int ht, boolean fill, int bg, boolean sound, long stay, boolean hold, boolean still) {
        if (i.fit.length() > 0) fill = i.fit.equals("fill");
        boolean swap = i.type.equals(Library.WEB) && i.still.length() > 0 && (still || !i.live);
        String type = swap ? Library.typeFor(i.still) : i.type;
        File f = swap ? new File(lib.dir, i.still) : lib.fileOf(i);
        Piece p = type.equals(Library.IMAGE) ? new Picture(c, f, i, h, w, ht, fill, stay)
            : type.equals(Library.VIDEO) ? new Video(c, f, i, h, fill, sound, stay, hold)
            : new Web(c, f, type, i, h, w, fill, bg, stay);
        p.still = swap;
        return p;
    }

    static class Picture extends Piece {
        Picture(final Context c, final File f, Library.Item i, Host h, final int w, final int ht, final boolean fill, long stay) {
            super(i, h, stay);
            final ImageView v = new ImageView(c);
            v.setScaleType(fill ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER);
            view = v;
            final Handler main = new Handler(Looper.getMainLooper());
            new Thread(new Runnable() { public void run() {
                Bitmap b = null;
                String why = "the picture couldn't be read";
                try { b = Pictures.load(f, w, ht, fill); } catch (Exception e) { why = e.toString(); } catch (OutOfMemoryError e) { why = "the picture is too large"; }
                final Bitmap bm = b;
                final String reason = why;
                main.post(new Runnable() { public void run() {
                    if (released) return;
                    if (bm == null) { host.failed(Picture.this, reason); return; }
                    BitmapDrawable d = new BitmapDrawable(c.getResources(), bm);
                    // Pixel art stays crisp instead of going blurry.
                    d.setFilterBitmap(Math.max(bm.getWidth(), bm.getHeight()) > 256);
                    v.setImageDrawable(d);
                    host.ready(Picture.this);
                } });
            } }, "picture").start();
        }
        @Override void release() { super.release(); ((ImageView) view).setImageDrawable(null); }
    }

    static class Video extends Piece implements TextureView.SurfaceTextureListener {
        private final File file;
        private final boolean fill, sound;
        private final long wanted;
        private boolean held, loops, told, prepared;
        private MediaPlayer mp;
        private Surface surface;

        Video(Context c, File f, Library.Item i, Host h, boolean fill, boolean sound, long stay, boolean hold) {
            super(i, h, 0);
            this.file = f; this.fill = fill; this.sound = sound; this.wanted = stay; this.held = hold;
            TextureView t = new TextureView(c);
            t.setSurfaceTextureListener(this);
            view = t;
        }
        @Override public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) {
            if (released || mp != null) return;
            surface = new Surface(st);
            mp = new MediaPlayer();
            try {
                mp.setDataSource(file.getPath());
                mp.setSurface(surface);
                mp.setOnErrorListener(new MediaPlayer.OnErrorListener() { public boolean onError(MediaPlayer m, int a, int b) {
                    if (!released) host.failed(Video.this, "the frame can't play this video (" + a + ", " + b + ")");
                    return true;
                } });
                mp.setOnVideoSizeChangedListener(new MediaPlayer.OnVideoSizeChangedListener() {
                    public void onVideoSizeChanged(MediaPlayer m, int w, int h) { fit(w, h); } });
                mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() { public void onCompletion(MediaPlayer m) {
                    if (released || mp == null) return;
                    if (held) { mp.seekTo(0); mp.start(); } else host.finished(Video.this);
                } });
                mp.setOnInfoListener(new MediaPlayer.OnInfoListener() { public boolean onInfo(MediaPlayer m, int what, int x) {
                    if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) tell();
                    return false;
                } });
                mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() { public void onPrepared(MediaPlayer m) {
                    if (released || mp == null) return;
                    prepared = true;
                    fit(mp.getVideoWidth(), mp.getVideoHeight());
                    float v = sound ? 1f : 0f;
                    mp.setVolume(v, v);
                    long len = mp.getDuration();
                    // Short loops repeat until the piece has had its time, then stop on a loop boundary.
                    if (len > 0 && len < wanted) {
                        loops = true;
                        stay = (wanted + len - 1) / len * len;
                    }
                    mp.setLooping(loops || held);
                    mp.start();
                    view.postDelayed(new Runnable() { public void run() { tell(); } }, 1500);
                } });
                mp.prepareAsync();
            } catch (Exception e) { host.failed(this, e.toString()); }
        }
        private void tell() { if (!told && prepared) { told = true; host.ready(this); } }
        private void fit(int vw, int vh) {
            int w = view.getWidth(), h = view.getHeight();
            if (vw <= 0 || vh <= 0 || w <= 0 || h <= 0) return;
            float a = (float) w / vw, b = (float) h / vh, s = fill ? Math.max(a, b) : Math.min(a, b);
            Matrix m = new Matrix();
            m.setScale(vw * s / w, vh * s / h, w / 2f, h / 2f);
            ((TextureView) view).setTransform(m);
            view.invalidate();
        }
        @Override void hold(boolean on) { held = on; if (prepared) mp.setLooping(loops || on); }
        @Override void pause() { if (prepared && mp.isPlaying()) mp.pause(); }
        @Override void resume() { if (prepared) mp.start(); }
        @Override void freeze() {
            prepared = false;
            if (mp != null) { mp.release(); mp = null; }
            if (surface != null) { surface.release(); surface = null; }
        }
        @Override void release() { super.release(); freeze(); }
        @Override public void onSurfaceTextureSizeChanged(SurfaceTexture s, int w, int h) { if (prepared) fit(mp.getVideoWidth(), mp.getVideoHeight()); }
        @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture s) { freeze(); return true; }
        @Override public void onSurfaceTextureUpdated(SurfaceTexture s) { }
    }

    /** Live web pages, generative HTML files, and the formats the system browser animates best: GIF, WebP and SVG. */
    static class Web extends Piece {
        private boolean told;
        private volatile int hops;
        private volatile String hopFrom = "";
        Web(Context c, File f, String type, final Library.Item i, Host h, final int wide, boolean fill, int bg, long stay) {
            super(i, h, stay);
            WebView v = new WebView(c);
            view = v;
            v.setBackgroundColor(bg);
            v.setVerticalScrollBarEnabled(false);
            v.setHorizontalScrollBarEnabled(false);
            v.setFocusable(false);
            WebSettings s = v.getSettings();
            final boolean picture = type.equals(Library.ANIM), local = picture || i.file.length() > 0;
            s.setJavaScriptEnabled(!picture);
            s.setDomStorageEnabled(!picture);
            s.setAllowFileAccess(local);
            s.setAllowContentAccess(false);
            s.setMediaPlaybackRequiresUserGesture(false);
            s.setUseWideViewPort(true);
            s.setLoadWithOverviewMode(true);
            v.setWebViewClient(new WebViewClient() {
                @Override public void onPageFinished(WebView x, String url) { if (!url.equals(hopFrom)) tell(); }
                /** Art made to be shown on its own is opened at the screen's true size. Pasted web pages are left alone. */
                @Override public WebResourceResponse shouldInterceptRequest(WebView x, WebResourceRequest r) {
                    if (picture || !(local || i.nft.length() > 0) || !r.isForMainFrame() || !"GET".equals(r.getMethod()) || hops > 5) return null;
                    LivePage p = LivePage.open(r.getUrl().toString(), wide, r.getRequestHeaders().get("User-Agent"));
                    if (p == null) return null;
                    if (p.hop) { hops++; hopFrom = r.getUrl().toString(); }
                    return new WebResourceResponse("text/html", p.charset, new ByteArrayInputStream(p.body));
                }
                @Override public boolean shouldOverrideUrlLoading(WebView x, String url) {
                    return !(url.startsWith("http://") || url.startsWith("https://"));
                }
                @Override public void onReceivedSslError(WebView x, SslErrorHandler s, android.net.http.SslError e) {
                    s.cancel();
                    if (e.getUrl() != null && e.getUrl().startsWith("https://" + Uri.parse(i.url).getHost())) fail("no secure connection");
                }
                // Called on Android 6 and up.
                public void onReceivedHttpError(WebView x, WebResourceRequest r, WebResourceResponse a) {
                    if (r.isForMainFrame()) fail("the site answered with an error");
                }
                @SuppressWarnings("deprecation")
                @Override public void onReceivedError(WebView x, int code, String why, String url) { fail(why); }
                private void fail(String why) {
                    if (picture) return;
                    final String reason = why;
                    // Posted, because the page can't be destroyed from inside its own callback.
                    view.post(new Runnable() { public void run() { if (!released) host.failed(Web.this, reason); } });
                }
            });
            v.setWebChromeClient(new WebChromeClient());
            if (picture) {
                int[] d = Pictures.size(f);
                boolean pixels = d[0] > 0 && Math.max(d[0], d[1]) <= 256;
                String col = String.format("#%06x", bg & 0xFFFFFF);
                v.loadDataWithBaseURL("file:///", "<!DOCTYPE html><meta name=viewport content='width=device-width'><style>html,body{margin:0;height:100%;overflow:hidden;background:" + col
                    + "}img{display:block;width:100vw;height:100vh;object-fit:" + (fill ? "cover" : "contain") + (pixels ? ";image-rendering:pixelated" : "")
                    + "}</style><img src=\"" + Uri.fromFile(f) + "\">", "text/html", "utf-8", null);
            } else v.loadUrl(local ? Uri.fromFile(f).toString() : i.url);
            // A slow page still gets its turn.
            v.postDelayed(new Runnable() { public void run() { tell(); } }, 15000);
        }
        private void tell() { if (!told && !released) { told = true; host.ready(this); } }
        @Override void pause() { ((WebView) view).onPause(); }
        @Override void resume() { ((WebView) view).onResume(); }
        @Override void release() {
            super.release();
            WebView v = (WebView) view;
            v.stopLoading();
            v.setWebViewClient(new WebViewClient());
            v.loadUrl("about:blank");
            v.destroy();
        }
    }
}
