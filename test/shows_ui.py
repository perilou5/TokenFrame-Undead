"""Slideshows on the real app server (arg 'frame') or in the preview (arg 'preview')."""
import re,sys,json,pathlib
from playwright.sync_api import sync_playwright
frame=sys.argv[1]=='frame'
with sync_playwright() as p:
    b=p.chromium.launch(); c=b.new_context(viewport={'width':390,'height':844},device_scale_factor=2)
    c.add_init_script("window.TEST_BASE=n=>'http://127.0.0.1:9292/'+n"); g=c.new_page(); e=[]; g.on('pageerror',lambda x:e.append(str(x)))
    W=g.wait_for_timeout
    if frame:
        g.goto('http://127.0.0.1:8080/'); g.fill('#pin',re.search(r'pin (\d+)',open('/tmp/dev.log').read()).group(1)); g.click('#login button'); g.wait_for_selector('main:visible'); g.click('#wallet')
    else: g.goto(pathlib.Path('preview/Art Frame with my wallet.html').resolve().as_uri())
    g.fill('#key','alch_goodkey123'); g.click('#keyform button.key'); g.wait_for_selector('#own:visible')
    g.fill('#addr','0x'+'ab'*20); g.click('#addwallet button'); g.wait_for_function("/158 NFTs found/.test(document.querySelector('#progress').textContent)"); W(300)
    g.click('#more'); W(200)
    for n in ['Live Lines #0','Live Lines #1','Loop in Blue','Track One']: g.locator(f'#nfts button[title="{n}"]').click()
    g.click('#hang'); g.wait_for_function("S.items.length==4&&!S.jobs.length",timeout=20000); g.click('#back')
    g.click('#newshow'); print('default',g.locator('#esec option:checked').inner_text(),'| save off when empty',g.is_disabled('#eplay'))
    g.fill('#ename','Evening <i>'); T=lambda n:g.locator('#epicks button',has_text=n).click()
    T('Track One');T('Live Lines #0');T('Loop in Blue');T('Live Lines #0');T('Live Lines #0'); W(200)
    if not frame: g.screenshot(path='/tmp/s1.png')
    g.click('#eplay'); W(700); print(g.locator('#shows li').all_inner_texts())
    names=lambda:g.evaluate("S.shows[0].ids.map(i=>S.items.find(x=>x.id==i).name)"); print('order',names(),'active',g.evaluate("S.active==S.shows[0].id"))
    g.evaluate("document.querySelector('#showbox').scrollIntoView()"); W(200)
    if not frame: g.screenshot(path='/tmp/s2.png')
    g.locator('#shows li').nth(1).get_by_text('Edit').click(); g.click('#ewallet'); W(400)
    if g.is_visible('#more'): g.click('#more'); W(200)
    print('already in / not in:',g.locator('#nfts button[title="Track One"] .tag').inner_text(),'/',g.locator('#nfts button[title="Live Lines #1"] .tag').count())
    for n in ['Live Lines #1','Unlabelled']: g.locator(f'#nfts button[title="{n}"]').click()
    print(g.inner_text('#hang')); g.click('#hang'); g.wait_for_function("S.items.length==5&&!S.jobs.length",timeout=15000); W(1700); g.click('#back'); W(300)
    print('editor numbers',g.locator('#epicks .num').all_inner_texts()); g.select_option('#esec','10'); g.click('#esave'); W(500); print('order',names(),g.evaluate("S.shows[0].seconds"))
    if not frame:
        seen=[];g.evaluate("D.fetch('/api/show',{body:JSON.stringify({play:S.shows[0].id})})")
        for _ in range(4): seen.append(g.evaluate("D.fetch('/api/state').then(r=>r.json()).then(s=>s.items.find(i=>i.id==s.player.showing).name)")); W(10300)
        print('every 10s:',seen)
    g.locator('#grid li',has_text='Track One').locator('button').click(); g.click('[data-a=delete]'); g.click('[data-a=delete]'); W(400); print('after removing a piece',names())
    if frame: print('file',[ (s['name'],len(s['ids']),s['seconds']) for s in json.load(open('/tmp/lib2/library.json'))['shows']])
    g.locator('#shows li').nth(1).get_by_text('Edit').click(); g.click('#edel'); g.click('#edel'); W(400); print('deleted',g.evaluate("[S.shows.length,S.active,S.items.length]"),'errors',e)
