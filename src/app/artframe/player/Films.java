package app.artframe.player;

import android.media.*;
import java.io.File;

/** Reads a video's size and asks Android whether this device can play it. */
class Films {
    static int[] read(File f) {
        MediaExtractor x = new MediaExtractor();
        try {
            x.setDataSource(f.getPath());
            for (int i = 0; i < x.getTrackCount(); i++) {
                MediaFormat t = x.getTrackFormat(i);
                if (!t.getString(MediaFormat.KEY_MIME).startsWith("video/")) continue;
                int w = t.getInteger(MediaFormat.KEY_WIDTH), h = t.getInteger(MediaFormat.KEY_HEIGHT);
                int turn = t.containsKey("rotation-degrees") ? t.getInteger("rotation-degrees") : 0;
                MediaFormat ask = MediaFormat.createVideoFormat(t.getString(MediaFormat.KEY_MIME), w, h);
                boolean plays = new MediaCodecList(MediaCodecList.REGULAR_CODECS).findDecoderForFormat(ask) != null;
                return turn % 180 == 0 ? new int[]{w, h, plays ? 1 : 0} : new int[]{h, w, plays ? 1 : 0};
            }
            return null;
        } catch (Exception e) { return null; }
        finally { x.release(); }
    }
}
