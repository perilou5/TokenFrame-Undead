"""Build a setup in the preview, reopen a different copy of it, save the file, and load that on the real app server."""
import re,json,pathlib,shutil,subprocess,time
from playwright.sync_api import sync_playwright
src=pathlib.Path('preview/Art Frame with my wallet.html').resolve(); other=pathlib.Path('/tmp/newer/Art Frame with my wallet (1).html'); other.parent.mkdir(exist_ok=True); shutil.copy(src,other); shutil.rmtree('/tmp/prof',ignore_errors=True)
T="window.TEST_BASE=n=>'http://127.0.0.1:9292/'+n"
with sync_playwright() as p:
    def opn(f):
        c=p.chromium.launch_persistent_context('/tmp/prof',viewport={'width':390,'height':844}); c.add_init_script(T); g=c.new_page(); g.errs=[]; g.on('pageerror',lambda x:g.errs.append(str(x))); g.goto(f.as_uri()); g.wait_for_timeout(700); return c,g
    c,g=opn(src)
    g.fill('#key','alch_goodkey123'); g.click('#keyform button.key'); g.wait_for_selector('#own:visible'); g.fill('#addr','vitalik.eth'); g.click('#addwallet button'); g.wait_for_function("/158 NFTs found/.test(document.querySelector('#progress').textContent)"); g.wait_for_timeout(300); g.click('#more'); g.wait_for_timeout(200)
    for n in ['Live Lines #0','Live Lines #1','Loop in Blue','Track One']: g.locator(f'#nfts button[title="{n}"]').click()
    g.click('#hang'); g.wait_for_function("S.items.length==4&&!S.jobs.length",timeout=20000); g.click('#back')
    g.locator('#grid li',has_text='Loop in Blue').locator('button').click(); g.click('[data-a=tag]'); g.fill('#tartist','Sam O'); g.click('#tsave'); g.wait_for_timeout(300)
    g.click('#newshow'); g.fill('#ename','Evening')
    for n in ['Track One','Loop in Blue','Live Lines #0']: g.locator('#epicks button',has_text=n).click()
    g.click('#eplay'); g.wait_for_timeout(500); g.select_option('[data-k=tag]','change'); g.wait_for_timeout(400); print(g.errs); c.close()
    c,g=opn(other); print('newer copy, browser restarted:',g.evaluate("[S.items.length,S.wallets[0].name,S.hasKey,S.shows[0].name,S.shows[0].seconds,S.shows[0].ids.length,S.active==S.shows[0].id,S.settings.tag,S.items.find(i=>i.name=='Loop in Blue').artist]"),'opens on dashboard',g.is_visible('main'))
    g.wait_for_timeout(600); print('pictures back',g.evaluate("document.querySelectorAll('#grid img').length"))
    with g.expect_download() as d: g.click('#savesetup')
    d.value.save_as('/tmp/setup.json'); t=open('/tmp/setup.json').read(); print(d.value.suggested_filename,'key inside:','goodkey' in t)
    f=c.new_page(); e=[]; f.on('pageerror',lambda x:e.append(str(x))); f.goto('http://127.0.0.1:8080/'); f.fill('#pin',re.search(r'pin (\d+)',open('/tmp/dev.log').read()).group(1)); f.click('#login button'); f.wait_for_selector('main:visible')
    f.click('#loadsetup'); f.wait_for_selector('#keyform:visible'); f.fill('#key','alch_goodkey123'); f.click('#keyform button.key'); f.wait_for_selector('#own:visible'); f.click('#back')
    f.set_input_files('#setupfile','/tmp/setup.json'); f.wait_for_function("S.items.length==4&&!S.jobs.length",timeout=20000); f.wait_for_timeout(300)
    L=json.load(open('/tmp/lib2/library.json')); nm={i['id']:i['name'] for i in L['items']}; s=L['shows'][0]
    print('on the frame:',s['name'],s['seconds'],[nm.get(x,x) for x in s['ids']],'playing',L['active']==s['id'],'| tag',L['settings']['tag'],'| artist',[i['artist'] for i in L['items'] if i['name']=='Loop in Blue'],'| wallets',L['wallets'],'| waiting',L['edits'])
    f.set_input_files('#setupfile','/tmp/setup.json'); f.wait_for_timeout(700); L=json.load(open('/tmp/lib2/library.json')); print('loaded twice:',len(L['items']),len(L['shows']),len(L['shows'][0]['ids']))
    open('/tmp/bad.json','w').write('{"a":1}'); f.set_input_files('#setupfile','/tmp/bad.json'); f.wait_for_timeout(400); print(f.inner_text('#toast'),e)
    g.bring_to_front(); g.click('#forget'); g.click('#forget'); g.wait_for_timeout(900); print('forgot:',g.evaluate("[S.items.length,S.wallets.length,S.hasKey]"),g.errs); c.close()
