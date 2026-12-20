package app.artframe.player;

import android.content.*;

public class BootReceiver extends BroadcastReceiver {
    /** Runs at power-on, and right after an update so the art comes back by itself. */
    @Override public void onReceive(Context c, Intent i) {
        try { c.startActivity(new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (RuntimeException e) { App.log("Boot start: " + e); }
    }
}
