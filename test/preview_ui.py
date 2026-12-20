import pathlib
from playwright.sync_api import sync_playwright
with sync_playwright() as p:
    b=p.chromium.launch(); c=b.new_context(viewport={'width':1280,'height':860}); c.add_init_script("window.TEST_BASE=n=>'http://127.0.0.1:9292/'+n"); g=c.new_page()
    e=[]; g.on('pageerror',lambda x:e.append(str(x)))
    g.goto(pathlib.Path('preview/Art Frame with my wallet.html').resolve().as_uri()); g.wait_for_selector('#keyform:visible'); g.screenshot(path='/tmp/q1.png')
    print('ens', g.evaluate("D.node('vitalik.eth')=='ee6c4522aab0003e8d14cd40a6af439055fd2577951148c14b6cea9a53475835'"))
    g.fill('#key','badkeybadkey'); g.click('#keyform button.key'); g.wait_for_selector('#toast:visible'); g.wait_for_function("document.querySelector('#toast').textContent.includes('Copy it again')"); print(g.inner_text('#toast'))
    g.click('#demokey'); g.wait_for_selector('#own:visible'); print('demo key ok')
    g.fill('#addr','vitalik.eth'); g.click('#addwallet button'); g.wait_for_function("document.querySelector('#toast').textContent.includes('demo key')"); print(g.inner_text('#toast'))
    for k in ('pathkey123',' alch_goodkey123\n'):
        g.click('#rekey'); g.fill('#key',k); g.click('#keyform button.key'); g.wait_for_selector('#own:visible'); print('accepted',k.strip())
    g.fill('#addr','nobody.eth'); g.click('#addwallet button'); g.wait_for_function("document.querySelector('#toast').textContent.includes('nobody')"); print(g.inner_text('#toast'))
    g.fill('#addr','Vitalik.eth'); g.click('#addwallet button'); g.wait_for_function("/NFTs found/.test(document.querySelector('#progress').textContent)&&document.querySelector('#chips li')"); g.wait_for_timeout(500)
    print(g.inner_text('#progress'),'|',g.inner_text('#spamrow'))
    g.click('#more')
    for n in ['Live Lines #0','Loop in Blue','On-chain Shapes #9','Blank']: g.locator(f'#nfts button[title="{n}"]').click()
    g.click('#hang'); g.wait_for_timeout(4500); g.click('#back'); g.wait_for_timeout(500); print(g.inner_text('#jobs').replace('\n',' '),'|',g.locator('#grid li').all_inner_texts(),'|',g.inner_text('#nowname'))
    g.click('#jobs button'); g.evaluate("scrollTo(0,0)"); g.wait_for_timeout(300); g.screenshot(path='/tmp/q2.png')
    for _ in range(3):
        g.locator('#grid li button').first.click(); g.click('[data-a=delete]'); g.click('[data-a=delete]'); g.wait_for_timeout(300)
    print('emptied',g.inner_text('#nowname'),g.is_visible('#empty'))
    g.reload(); g.wait_for_selector('#own:visible'); print('wallet kept on reload',g.inner_text('#chips').replace('\n',' ')); print('errors',e)
    g.goto(pathlib.Path('preview/Art Frame preview.html').resolve().as_uri()); g.wait_for_timeout(1500); print('sample page still works',g.locator('#nfts button').count())
