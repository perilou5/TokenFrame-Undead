package app.artframe.player;
import java.io.*; import java.nio.file.*; import org.json.*;
/** Power-cut and slow-storage cases for the art list. */
public class LibTest {
  static void ok(String n, boolean c) { System.out.println((c ? "PASS " : "FAIL ") + n); }
  static Library.Item add(Library l, String name) throws Exception {
    File p = l.newPart(); Files.write(p.toPath(), ("img" + name).getBytes()); return l.addFile(p, name + ".png");
  }
  public static void main(String[] a) throws Exception {
    File d = new File(a[0]);
    Library l = new Library(d);
    Library.Item x = add(l, "One"), y = add(l, "Two"), z = add(l, "Three");
    String show = l.saveShow(new JSONObject().put("name", "Evening").put("seconds", 300).put("ids", new JSONArray().put(z.id).put(x.id)));
    l.play(show); l.setLast(x.id);
    String pin = l.pin();
    File idx = new File(d, "library.json");
    // 1. Reopened: everything comes back.
    Library r = new Library(d);
    ok("reopen keeps pin, slideshow, playing, last piece", r.pin().equals(pin) && r.active().equals(show) && r.last().equals(x.id) && r.visible().size() == 2);
    // 2. A file not visible yet: kept, skipped, list not rewritten.
    File fx = new File(d, r.get(x.id).file), hid = new File(d, "hidden.tmp"); fx.renameTo(hid);
    long before = idx.lastModified(); String text = new String(Files.readAllBytes(idx.toPath()));
    Thread.sleep(20); Library s = new Library(d);
    ok("missing file kept but not played", s.get(x.id) != null && s.visible().size() == 1 && s.visible().get(0).id.equals(z.id));
    ok("list untouched at start-up", idx.lastModified() == before && new String(Files.readAllBytes(idx.toPath())).equals(text));
    hid.renameTo(fx); ok("file back, plays again", new Library(d).visible().size() == 2);
    // 3. Main list cut short by a power cut: the previous copy is used.
    Files.write(idx.toPath(), "{\"items\":[".getBytes());
    Library t = new Library(d);
    ok("damaged list falls back to previous copy", t.get(x.id) != null && t.active().equals(show) && t.pin().equals(pin));
    // 4. Main list missing entirely: previous copy used.
    idx.delete(); Library u = new Library(d); ok("missing list uses previous copy", u.get(z.id) != null && u.shows().length() == 1);
    // 5. Deleting a piece still works and survives reopening.
    u.change(y.id, "delete", ""); ok("delete persists", new Library(d).get(y.id) == null);
    // 6. The code: on for a new frame, kept off for a frame set up before it existed.
    File n = new File(a[0] + "-new"); ok("new frame asks for a code", new Library(n).settings().optBoolean("askCode"));
    File old = new File(a[0] + "-old"); old.mkdirs();
    Files.write(new File(old, "library.json").toPath(), "{\"pin\":\"123456\",\"settings\":{\"seconds\":60},\"items\":[]}".getBytes());
    ok("older frame keeps no code", !new Library(old).settings().optBoolean("askCode"));
    File kept = new File(a[0] + "-kept"); kept.mkdirs();
    Files.write(new File(kept, "library.json").toPath(), "{\"pin\":\"123456\",\"settings\":{\"askCode\":true},\"items\":[]}".getBytes());
    ok("a frame that turned it on keeps it on", new Library(kept).settings().optBoolean("askCode"));
  }
}
