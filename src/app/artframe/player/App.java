package app.artframe.player;

import android.app.*;
import android.content.*;
import android.os.*;
import android.util.Log;
import java.io.*;

/** Holds the art library, and restarts the player if it ever crashes. */
public class App extends Application {
    private static App self;
    private static Library library;

    @Override public void onCreate() {
        super.onCreate();
        self = this;
        // A finished update leaves its file behind.
        updateFile(this).delete();
        final long born = SystemClock.elapsedRealtime();
        final Thread.UncaughtExceptionHandler old = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override public void uncaughtException(Thread t, Throwable e) {
                StringWriter w = new StringWriter();
                e.printStackTrace(new PrintWriter(w));
                log("CRASH " + w);
                // No restart loop: only come back if the player had been running for a while.
                if (SystemClock.elapsedRealtime() - born > 30000) {
                    PendingIntent p = PendingIntent.getActivity(App.this, 1,
                        new Intent(App.this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_CANCEL_CURRENT);
                    ((AlarmManager) getSystemService(ALARM_SERVICE)).set(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + 3000, p);
                }
                if (old != null) old.uncaughtException(t, e);
            }
        });
    }

    static File updateFile(android.content.Context c) {
        File base = c.getExternalFilesDir(null);
        return new File(base == null ? c.getFilesDir() : base, "update.apk");
    }

    /** Storage isn't ready yet. At power-on it can take a while. */
    static class NotReady extends IOException { NotReady(String m) { super(m); } }

    /**
     * Opens the art list where it was last used. Storage can still be waking up at power-on,
     * and opening a second, empty list there is what made the frame forget everything, so it waits instead.
     * Only after waiting a long time, or on a frame that has never had that storage, is the built-in folder used.
     */
    static synchronized Library library(boolean waitedLong) throws IOException {
        if (library != null) return library;
        android.content.SharedPreferences p = self.getSharedPreferences("where", MODE_PRIVATE);
        String where = p.getString("art", "");
        File inside = new File(self.getFilesDir(), "art");
        if (where.equals("inside")) return library = new Library(inside);
        File ext = self.getExternalFilesDir(null);
        boolean up = ext != null && android.os.Environment.MEDIA_MOUNTED.equals(android.os.Environment.getExternalStorageState());
        File list = ext == null ? null : new File(ext, "art");
        // A list that was there before but can't be seen yet means storage is only half awake.
        if (up && where.equals("outside") && !waitedLong && !new File(list, "library.json").isFile() && !new File(list, "library.bak.json").isFile())
            throw new NotReady("the art list isn't visible yet");
        if (up) {
            Library l = new Library(list);
            p.edit().putString("art", "outside").commit();
            return library = l;
        }
        // Only a frame that has always kept its art in the built-in folder skips the wait.
        boolean hadInside = false;
        try { org.json.JSONArray a = new org.json.JSONObject(Library.readText(new FileInputStream(new File(inside, "library.json")))).optJSONArray("items"); hadInside = a != null && a.length() > 0; }
        catch (Exception e) { }
        if (!waitedLong && !(where.length() == 0 && hadInside)) throw new NotReady("storage is still starting");
        log("Storage never came up; using the built-in folder");
        return library = new Library(inside);
    }
    static Library library() { return library; }


    static synchronized void log(String s) {
        Log.i("ArtFrame", s);
        if (self == null) return;
        try {
            File f = new File(self.getFilesDir(), "log.txt");
            FileWriter w = new FileWriter(f, f.length() < 200000);
            w.write(new java.util.Date() + " " + s + "\n");
            w.close();
        } catch (IOException e) { }
    }
}
