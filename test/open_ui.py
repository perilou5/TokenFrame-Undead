"""No code by default; outside names refused; switching the code on keeps this browser in and asks new ones."""
import http.client,json,re
from playwright.sync_api import sync_playwright
def rq(m,p,b=None,h=None):
    c=http.client.HTTPConnection('127.0.0.1',8080,timeout=10);c.request(m,p,b,h or {});r=c.getresponse();return r.status,r.read()
print('state, no sign-in:',rq('GET','/api/state')[0],'| change without header:',rq('POST','/api/control','{"action":"next"}')[0],
  '| posing as a website:',rq('GET','/api/state',None,{'Host':'evil.example.com'})[0],rq('POST','/api/item','{}',{'Host':'evil.example.com:8080','X-Art-Frame':'1'})[0],
  '| .local name:',rq('GET','/api/state',None,{'Host':'frame.local:8080'})[0])
with sync_playwright() as p:
    b=p.chromium.launch(); c=b.new_context(viewport={'width':390,'height':844}); g=c.new_page(); e=[]; g.on('pageerror',lambda x:e.append(str(x)))
    g.goto('http://127.0.0.1:8080/'); g.wait_for_selector('main:visible',timeout=8000); print('opens straight to dashboard:',g.is_visible('main'),'login hidden:',g.is_hidden('#login'))
    print('checkbox off:',not g.is_checked('[data-k=askCode]')); g.check('[data-k=askCode]'); g.wait_for_timeout(700)
    g.reload(); g.wait_for_timeout(1500); print('after turning code on, this browser still in:',g.is_visible('main'))
    h=b.new_context().new_page(); h.goto('http://127.0.0.1:8080/'); h.wait_for_timeout(1500); print('a new browser is asked for the code:',h.is_visible('#login'))
    g.uncheck('[data-k=askCode]'); g.wait_for_timeout(700); h.reload(); h.wait_for_timeout(1500); print('code off again, new browser goes straight in:',h.is_visible('main'),'errors',e)
