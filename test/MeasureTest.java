package app.artframe.player;
import java.io.*; import java.util.*;
/** Sizes read from real files (named letter_WxH_moves.ext), and the rules for fuller-size links. */
public class MeasureTest {
  static int bad;
  static void ok(String n, boolean c, Object got) { if (!c) { bad++; System.out.println("FAIL " + n + " got " + got); } }
  public static void main(String[] a) throws Exception {
    Measure.video = new Ffprobe(); File[] fs = new File(a[0]).listFiles(); Arrays.sort(fs);
    for (File f : fs) { Measure m = Measure.of(f); String[] p = f.getName().replaceFirst("\\..*", "").split("_"); String got = m.w + "x" + m.h + "_" + (m.moves ? 1 : 0); ok(f.getName(), got.equals(p[1] + "_" + p[2]), got); }
    String o = "https://i2c.seadn.io/base/0xab/12.png";
    ok("opensea", Fetcher.sharper(o).equals(Arrays.asList("https://raw2.seadn.io/base/0xab/12.png", o + "?w=3840")), Fetcher.sharper(o));
    ok("opensea w", Fetcher.sharper(o + "?w=500&auto=format").get(0).equals("https://raw2.seadn.io/base/0xab/12.png"), Fetcher.sharper(o + "?w=500"));
    ok("google", Fetcher.sharper("https://lh3.googleusercontent.com/abc-D_e=w600").equals(Arrays.asList("https://lh3.googleusercontent.com/abc-D_e=s0")), Fetcher.sharper("https://lh3.googleusercontent.com/abc-D_e=w600"));
    ok("google bare", Fetcher.sharper("https://lh3.googleusercontent.com/abc").equals(Arrays.asList("https://lh3.googleusercontent.com/abc=s0")), Fetcher.sharper("https://lh3.googleusercontent.com/abc"));
    ok("cloudinary", Fetcher.sharper("https://res.cloudinary.com/x/image/upload/w_400,h_400/c_fill/v1/a.png").equals(Arrays.asList("https://res.cloudinary.com/x/image/upload/v1/a.png")), Fetcher.sharper("https://res.cloudinary.com/x/image/upload/w_400,h_400/c_fill/v1/a.png"));
    ok("size in query", Fetcher.sharper("http://h.io/a.png?w=500&k=1").equals(Arrays.asList("http://h.io/a.png?k=1")), Fetcher.sharper("http://h.io/a.png?w=500&k=1"));
    for (String s : new String[]{"https://media-proxy.artblocks.io/1/0xa/78.png", "ipfs://Qm/1.png", "data:image/png;base64,AA?w=5", "https://h.io/a.png?token=5"}) ok("left alone " + s, Fetcher.sharper(s).isEmpty(), Fetcher.sharper(s));
    ok("same ipfs", Fetcher.same("ipfs://ipfs/Qma/1.png").equals(Fetcher.same("https://gateway.pinata.cloud/ipfs/Qma/1.png")), "");
    ok("inject head", new String(LivePage.inject("<!DOCTYPE html><html><head lang=x><meta name='viewport' content='width=device-width'><title>\u00e9</title>".getBytes("UTF-8"), 1080), "UTF-8").matches("(?s)<!DOCTYPE html><html><head lang=x><meta name=viewport content=\"width=1080\"><script>.*</script><title>\u00e9</title>"), "");
    ok("inject bare", new String(LivePage.inject("<canvas>".getBytes(), 9)).startsWith("<meta name=viewport"), "");
    System.out.println(bad == 0 ? "PASS measuring and links" : bad + " failed");
  }
}
