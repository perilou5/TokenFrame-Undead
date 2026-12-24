package app.artframe.player;

import android.graphics.*;
import android.media.ExifInterface;
import java.io.*;

/** Loads pictures at a size the screen and its memory can handle. */
class Pictures {
    static int[] size(File f) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        return new int[]{o.outWidth, o.outHeight};
    }

    /** Decodes with at least one picture dot for every screen dot where the picture allows, and never above 4096 a side. */
    static Bitmap load(File f, int w, int h, boolean fill) throws IOException {
        int[] s = size(f);
        if (s[0] <= 0 || s[1] <= 0) return null;
        int turn = turn(f);
        boolean side = turn == 90 || turn == 270;
        int iw = side ? s[1] : s[0], ih = side ? s[0] : s[1];
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = 1;
        double a = (double) w / iw, d = (double) h / ih, need = fill ? Math.max(a, d) : Math.min(a, d);
        // Halve only while no detail that the screen could show is lost, or when it's too big for the graphics chip.
        while (0.5 / o.inSampleSize >= need
            || (long) (iw / o.inSampleSize) * (ih / o.inSampleSize) > 34000000L) o.inSampleSize *= 2;
        Bitmap b = null;
        for (int t = 0; t < 4; t++) {
            try { b = BitmapFactory.decodeFile(f.getPath(), o); break; }
            catch (OutOfMemoryError e) { o.inSampleSize *= 2; }
        }
        if (b == null) return null;
        float scale = Math.min(1f, 4096f / Math.max(b.getWidth(), b.getHeight()));
        if (turn == 0 && scale == 1f) return b;
        Matrix m = new Matrix();
        m.postScale(scale, scale);
        m.postRotate(turn);
        return Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
    }

    private static int turn(File f) {
        String e = Library.ext(f.getName());
        if (!e.equals("jpg") && !e.equals("jpeg")) return 0;
        try {
            int o = new ExifInterface(f.getPath()).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1);
            return o == ExifInterface.ORIENTATION_ROTATE_90 ? 90 : o == ExifInterface.ORIENTATION_ROTATE_180 ? 180
                : o == ExifInterface.ORIENTATION_ROTATE_270 ? 270 : 0;
        } catch (IOException x) { return 0; }
    }
}
