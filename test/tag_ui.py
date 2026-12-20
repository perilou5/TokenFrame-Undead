import re,sys,json,pathlib
from playwright.sync_api import sync_playwright
frame=sys.argv[1]=='frame'
with sync_playwright() as p:
    b=p.chromium.launch(); c=b.new_context(viewport={'width':390,'height':844},device_scale_factor=3)
    c.add_init_script("window.TEST_BASE=n=>'http://127.0.0.1:9292/'+n"); g=c.new_page(); e=[]; g.on('pageerror',lambda x:e.append(str(x))); W=g.wait_for_timeout
    if frame: g.goto('http://127.0.0.1:8080/'); g.fill('#pin',re.search(r'pin (\d+)',open('/tmp/dev.log').read()).group(1)); g.click('#login button'); g.wait_for_selector('main:visible'); g.click('#wallet')
    else: g.goto(pathlib.Path('preview/Art Frame with my wallet.html').resolve().as_uri())
    g.fill('#key','alch_goodkey123'); g.click('#keyform button.key'); g.wait_for_selector('#own:visible')
    g.fill('#addr','0x'+'ab'*20); g.click('#addwallet button'); g.wait_for_function("/158 NFTs found/.test(document.querySelector('#progress').textContent)"); W(300); g.click('#more'); W(200)
    for n in ['Live Lines #0','Live Lines #1','Loop in Blue','Track One','On-chain Shapes #9']: g.locator(f'#nfts button[title="{n}"]').click()
    g.click('#hang'); g.wait_for_function("S.items.length==5&&!S.jobs.length",timeout=20000); g.click('#back'); W(600)
    print(sorted(g.evaluate("S.items.map(i=>i.name+' | '+byline(i))")))
    g.locator('#grid li',has_text='Loop in Blue').locator('button').click(); g.click('[data-a=show]'); W(600)
    g.locator('#grid li',has_text='Loop in Blue').locator('button').click(); g.click('[data-a=tag]'); W(200); g.screenshot(path=f'/tmp/t2.png')
    g.fill('#ttitle','Loop in <Blue>'); g.fill('#tartist','Sam "S" O\'Neil'); g.click('#tsave'); W(500); print('edited:',g.locator('#nowtag').inner_text().replace('\n',' | ')); g.evaluate('scrollTo(0,0)'); W(300); g.screenshot(path='/tmp/t1.png')
    g.select_option('[data-k=background]' if False else '[data-k=tag]','change'); W(500); print('over',g.get_attribute('#nowtag','class')); g.evaluate('scrollTo(0,0)'); W(300); g.screenshot(path='/tmp/t3.png'); W(12800); print('faded',g.get_attribute('#nowtag','class'))
    g.select_option('[data-k=tag]','off'); W(400); print('off hidden',g.is_hidden('#nowtag')); g.select_option('[data-k=tag]','always'); W(300)
    g.evaluate("api('/api/settings',{background:'#f4efe6'}).then(draw)") if frame else g.evaluate("D.fetch('/api/settings',{body:JSON.stringify({background:'#f4efe6'})}).then(r=>r.json()).then(draw)"); W(500); g.screenshot(path='/tmp/t4.png')
    print('color',g.evaluate("document.querySelector('#nowtag').style.color"),'errors',e)
    if frame: print([(i['name'],i['artist']) for i in json.load(open('/tmp/lib2/library.json'))['items'] if 'Blue' in i['name']])
