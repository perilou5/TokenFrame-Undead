package app.artframe.player;
import java.io.*; import java.nio.file.*; import org.json.*;
/** Runs the real library and web server on a PC, with a stand-in for the screen. */
public class Dev {
  public static void main(String[] a) throws Exception {
    if (a.length > 1) Wallets.base = a[1] + "/%s";
    final Library lib = new Library(new File(a[0]));
    final String[] now = {"", "0"};
    WebServer s = new WebServer(lib, new WebServer.Player() {
      public void command(String c, String id) {
        if (c.equals("show")) now[0] = id; if (c.equals("hold")) now[1] = "1"; if (c.equals("play")) now[1] = "0";
        java.util.List<Library.Item> v = lib.visible(); int k = 0; for (int i = 0; i < v.size(); i++) if (v.get(i).id.equals(now[0])) k = i;
        if (c.equals("next")) now[0] = v.get((k + 1) % v.size()).id; }
      public JSONObject status() throws JSONException { return new JSONObject().put("showing", now[0]).put("held", now[1].equals("1")).put("asleep", false).put("trouble", ""); }
      public void changed() { if (lib.get(now[0]) == null) now[0] = lib.visible().isEmpty() ? "" : lib.visible().get(0).id; }
      public String update(File f) { return f.length() < 1000 ? "That file isn't an Android app" : null; }
      public byte[] thumb(Library.Item i) { try { return i.still.length() > 0 ? Files.readAllBytes(new File(lib.dir, i.still).toPath()) : i.type.equals("image") || i.type.equals("anim") ? Files.readAllBytes(lib.fileOf(i).toPath()) : null; } catch (IOException e) { return null; } }
    }, Files.readAllBytes(Paths.get("assets/index.html")));
    lib.updateSettings(new JSONObject().put("askCode", System.getenv("ASK") != null));
    System.out.println("port " + s.start(8080) + " pin " + lib.pin());
    Thread.sleep(Long.MAX_VALUE);
  }
}
