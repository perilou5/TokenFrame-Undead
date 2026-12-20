package app.artframe.player;

import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import java.io.*;
import java.util.*;

/** Copies art from a USB stick or the system file picker into the library. */
class UsbImport {
    static List<File> find(Context c) {
        Set<String> roots = new LinkedHashSet<String>();
        for (File f : c.getExternalFilesDirs(null)) if (f != null) {
            int at = f.getPath().indexOf("/Android/");
            if (at > 0 && !f.getPath().startsWith("/storage/emulated")) roots.add(f.getPath().substring(0, at));
        }
        try {
            Object sm = c.getSystemService(Context.STORAGE_SERVICE);
            for (String p : (String[]) sm.getClass().getMethod("getVolumePaths").invoke(sm)) if (!p.startsWith("/storage/emulated")) roots.add(p);
        } catch (Exception e) { App.log("Volumes: " + e); }
        // Display boards mount USB in all sorts of places.
        for (String base : new String[]{"/storage", "/mnt/media_rw", "/mnt/usb_storage", "/mnt/usbhost", "/mnt/udisk", "/mnt"}) {
            File[] kids = new File(base).listFiles();
            if (kids != null) for (File k : kids) {
                String n = k.getName().toLowerCase(Locale.US);
                boolean skip = n.equals("emulated") || n.equals("self") || n.equals("sdcard") || n.equals("runtime") || n.equals("user")
                    || n.equals("media_rw") || n.equals("usb_storage") || n.equals("internal_sd");
                if (!skip && (!base.equals("/mnt") || n.startsWith("usb") || n.startsWith("udisk")) && k.isDirectory()) roots.add(k.getPath());
            }
        }
        List<File> out = new ArrayList<File>();
        Set<String> seen = new HashSet<String>();
        for (String r : roots) walk(new File(r), 0, out, seen);
        return out;
    }
    private static void walk(File d, int depth, List<File> out, Set<String> seen) {
        File[] fs = d.listFiles();
        if (fs == null || depth > 6 || out.size() > 2000) return;
        Arrays.sort(fs);
        for (File f : fs) {
            String n = f.getName();
            if (n.startsWith(".") || n.equals("Android") || n.equals("LOST.DIR") || n.equals("System Volume Information")) continue;
            if (f.isDirectory()) walk(f, depth + 1, out, seen);
            else if (Library.typeFor(n) != null && seen.add(n + "|" + f.length())) out.add(f);
        }
    }

    /** Returns {added, already there, failed}. */
    static int[] copyFiles(Library lib, List<File> files) {
        int[] r = new int[3];
        for (File f : files) {
            if (lib.hasCopy(f.getName(), f.length())) { r[1]++; continue; }
            try { take(lib, new FileInputStream(f), f.getName(), f.length()); r[0]++; }
            catch (Exception e) { App.log("Import " + f + ": " + e); r[2]++; }
        }
        return r;
    }
    static int[] copyUris(Context c, Library lib, List<Uri> uris) {
        int[] r = new int[3];
        for (Uri u : uris) {
            try {
                String name = u.getLastPathSegment();
                Cursor q = c.getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
                if (q != null) { if (q.moveToFirst() && q.getString(0) != null) name = q.getString(0); q.close(); }
                if (Library.typeFor(name) == null) {
                    String e = Library.extForMime(c.getContentResolver().getType(u));
                    if (e != null) name += "." + e;
                }
                take(lib, c.getContentResolver().openInputStream(u), name, 0);
                r[0]++;
            } catch (Exception e) { App.log("Import " + u + ": " + e); r[2]++; }
        }
        return r;
    }
    private static void take(Library lib, InputStream in, String name, long size) throws IOException {
        try {
            if (Library.typeFor(name) == null) throw new IOException("Not art: " + name);
            if (size > lib.dir.getUsableSpace() - 50000000L) throw new IOException("Not enough space");
            File part = lib.newPart();
            WebServer.copy(in, part, -1);
            lib.addFile(part, name);
        } finally { in.close(); }
    }
}
