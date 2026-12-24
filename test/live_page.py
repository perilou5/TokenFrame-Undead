"""Live pieces: the page a frame shows should be laid out at the panel's true pixels, not Android's scaled ones."""
import subprocess,http.server,threading
from playwright.sync_api import sync_playwright
PAGE=b'<!DOCTYPE html><html><head><meta name="viewport" content="width=device-width"></head><body style="margin:0"><canvas></canvas><script>const c=document.querySelector("canvas");c.width=innerWidth*devicePixelRatio;c.height=innerHeight*devicePixelRatio;c.style.width=innerWidth+"px";window.R=[innerWidth,innerHeight,devicePixelRatio,c.width,c.height]</script>'
java='''package app.artframe.player; public class Inj { public static void main(String[] a) throws Exception { System.out.write(LivePage.inject(Library.readText(System.in).getBytes("UTF-8"), 1080)); System.out.flush(); } }'''
open('/tmp/Inj.java','w').write(java);subprocess.run(['javac','-nowarn','-d','/tmp/t','-cp','/tmp/t:/usr/share/java/json-latest.jar','/tmp/Inj.java'],check=True)
OUT=subprocess.run(['java','-cp','/tmp/t:/usr/share/java/json-latest.jar','app.artframe.player.Inj'],input=PAGE,stdout=subprocess.PIPE,stderr=subprocess.DEVNULL).stdout
class H(http.server.BaseHTTPRequestHandler):
    def do_GET(s):
        s.send_response(200);s.send_header('Content-Type','text/html');s.end_headers();s.wfile.write(OUT if s.path=='/new' else PAGE)
    def log_message(s,*a):pass
h=http.server.ThreadingHTTPServer(('127.0.0.1',9393),H);threading.Thread(target=h.serve_forever,daemon=True).start()
with sync_playwright() as p:
    g=p.chromium.launch().new_context(viewport={'width':540,'height':960},device_scale_factor=2,is_mobile=True).new_page()
    g.goto('http://127.0.0.1:9393/old');old=g.evaluate('R');g.goto('http://127.0.0.1:9393/new');new=g.evaluate('R')
    print('before',old,'after',new);print('PASS' if new[0]==1080 and new[2]==1 and new[3]==1080 and new[4]==1920 else 'FAIL','live page at true pixels')
