package app.artframe.player;

import android.graphics.*;
import android.media.*;
import java.io.*;

class Thumbs {
    static synchronized byte[] get(Library lib, Library.Item i) {
        String use = i.type.equals(Library.WEB) ? i.still : i.file;
        if (use.length() == 0) return null;
        File art = new File(lib.dir, use);
        File cache = new File(lib.dir, i.id + ".thumb");
        try {
            if (cache.isFile()) {
                byte[] b = new byte[(int) cache.length()];
                DataInputStream in = new DataInputStream(new FileInputStream(cache));
                try { in.readFully(b); } finally { in.close(); }
                return b;
            }
            Bitmap bm = Library.VIDEO.equals(Library.typeFor(use)) ? video(art) : Pictures.load(art, 240, 240, true);
            if (bm == null) return null;
            float s = Math.min(1f, 360f / Math.max(bm.getWidth(), bm.getHeight()));
            Bitmap out = Bitmap.createBitmap(Math.max(1, Math.round(bm.getWidth() * s)), Math.max(1, Math.round(bm.getHeight() * s)), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            c.drawColor(Color.BLACK);
            c.drawBitmap(bm, null, new Rect(0, 0, out.getWidth(), out.getHeight()), new Paint(Paint.FILTER_BITMAP_FLAG));
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            out.compress(Bitmap.CompressFormat.JPEG, 82, b);
            FileOutputStream f = new FileOutputStream(cache);
            try { f.write(b.toByteArray()); } finally { f.close(); }
            return b.toByteArray();
        } catch (Exception e) { App.log("Preview " + i.name + ": " + e); return null; }
        catch (OutOfMemoryError e) { return null; }
    }
    private static Bitmap video(File f) {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(f.getPath());
            return r.getFrameAtTime(500000);
        } finally { try { r.release(); } catch (Exception e) { } }
    }
}
