package app.artframe.player;

import android.app.Activity;
import android.view.*;

/** The screen's own resolutions. Android 6 and up only. */
class Screen {
    /** {current width, height, best mode's id, width, height}, long side first. Best id is 0 when nothing sharper exists. */
    static int[] modes(Activity a) {
        Display d = a.getWindowManager().getDefaultDisplay();
        Display.Mode now = d.getMode(), best = now;
        for (Display.Mode m : d.getSupportedModes()) {
            // Same shape only, and never slower than 24 pictures a second.
            boolean shape = Math.abs((double) m.getPhysicalWidth() / m.getPhysicalHeight() - (double) now.getPhysicalWidth() / now.getPhysicalHeight()) < 0.02;
            long p = (long) m.getPhysicalWidth() * m.getPhysicalHeight(), b = (long) best.getPhysicalWidth() * best.getPhysicalHeight();
            if (shape && m.getRefreshRate() > 23 && (p > b || (p == b && best != now && m.getRefreshRate() > best.getRefreshRate()))) best = m;
        }
        return new int[]{Math.max(now.getPhysicalWidth(), now.getPhysicalHeight()), Math.min(now.getPhysicalWidth(), now.getPhysicalHeight()),
            best == now ? 0 : best.getModeId(), Math.max(best.getPhysicalWidth(), best.getPhysicalHeight()), Math.min(best.getPhysicalWidth(), best.getPhysicalHeight())};
    }
    static void use(Activity a, int id) {
        WindowManager.LayoutParams p = a.getWindow().getAttributes();
        p.preferredDisplayModeId = id;
        a.getWindow().setAttributes(p);
    }
}
