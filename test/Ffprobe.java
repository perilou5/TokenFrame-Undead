package app.artframe.player;
import java.io.*;
/** Stands in for Android's video reader on a PC. */
class Ffprobe implements Measure.Video {
  public int[] read(File f) {
    try { Process p = new ProcessBuilder("ffprobe", "-v", "error", "-select_streams", "v:0", "-show_entries", "stream=width,height", "-of", "csv=p=0", f.getPath()).start();
      String[] s = Library.readText(p.getInputStream()).trim().split(","); return new int[]{Integer.parseInt(s[0]), Integer.parseInt(s[1].trim()), 1}; }
    catch (Exception e) { return null; }
  }
}
