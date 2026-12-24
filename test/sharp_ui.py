"""Sharpest-file search, the background recheck of older art, and the shape and kind filters, on the real app server."""
import re,json,os,subprocess,time,glob,shutil
from playwright.sync_api import sync_playwright
L='/tmp/lib3';CP='/tmp/t:/usr/share/java/json-latest.jar'
def start(**env):
    subprocess.run(['pkill','-f','player.De[v]']);time.sleep(1)
    subprocess.Popen(['java','-cp',CP,'app.artframe.player.Dev',L,'http://127.0.0.1:9292'],stdout=open('/tmp/dev.log','w'),stderr=subprocess.DEVNULL,env={**os.environ,**env});time.sleep(2.5)
lib=lambda:json.load(open(L+'/library.json'))
show=lambda:{i['name']:(i['type'],i['w'],i['h'],i['moves']) for i in lib()['items']}
bad=0
def ok(n,c,x=''):
    global bad;bad+=not c;print('PASS' if c else 'FAIL',n,'' if c else x)
shutil.rmtree(L,ignore_errors=True);start()
with sync_playwright() as p:
    b=p.chromium.launch();g=b.new_context(viewport={'width':390,'height':844},device_scale_factor=2).new_page();e=[];g.on('pageerror',lambda x:e.append(str(x)));W=g.wait_for_timeout
    g.goto('http://127.0.0.1:8080/');g.wait_for_selector('main:visible');g.click('#wallet');g.fill('#key','alch_goodkey123');g.click('#keyform button.key');g.wait_for_selector('#own:visible')
    g.fill('#addr','0x'+'ab'*20);g.click('#addwallet button');g.wait_for_function("/165 NFTs found/.test(document.querySelector('#progress').textContent)",timeout=20000);W(400)
    tiles=lambda:g.locator('#nfts button').evaluate_all("b=>b.map(x=>x.title)")
    chip=lambda box,t:g.locator(f'{box} button',has_text=re.compile('^'+t)).click()
    print('wallet chips',g.locator('#fnft button').all_inner_texts())
    chip('#fnft','Video');W(300);ok('wallet: video',sorted(tiles())==['Loop in Blue','Small Copy Film'],tiles())
    chip('#fnft','Video');chip('#fnft','Animated');W(300);ok('wallet: animated',tiles()==['Moving Gif'],tiles())
    chip('#fnft','Animated');chip('#fnft','Landscape');W(300);g.wait_for_function("!document.querySelector('#sizing').textContent.includes('to go')",timeout=60000);W(400)
    n=g.evaluate("[...N.values()].filter(i=>!i.spam&&shapes.get(i.key)=='landscape').length");ok('wallet: landscape',n>30 and len(tiles())==min(n,120) and 'Stamp #0' in tiles() and 'Stamp #1' not in tiles(),(n,len(tiles())))
    print('   note:',g.inner_text('#sizing'));g.screenshot(path='/tmp/f1.png')
    chip('#fnft','All');W(300);g.fill('#find','');
    if g.is_visible('#more'):g.click('#more');W(300)
    for n in ['Shrunk By Query','Original On Record','Bigger At Source','Already Best','Small Copy Film','Moving Gif','Animation Is A Picture','Live Lines #0','On-chain Shapes #9','Stamp #0']:g.locator(f'#nfts button[title="{n}"]').click()
    g.click('#hang');g.wait_for_function("S.items.length==10&&!S.jobs.length",timeout=60000);g.click('#back');W(500)
    s=show()
    for n,w in {'Shrunk By Query':('image',1500,2400,False),'Original On Record':('image',2600,1400,False),'Bigger At Source':('image',2000,2000,False),'Already Best':('image',1500,2400,False),'Small Copy Film':('video',1080,1920,True),'Moving Gif':('anim',320,240,True),'Animation Is A Picture':('image',1500,2400,False),'Live Lines #0':('web',1600,1200,False),'Stamp #0':('image',1600,1200,False)}.items():ok('hung: '+n,s[n]==w,s[n])
    ok('drawing measured',s['On-chain Shapes #9'][1]==s['On-chain Shapes #9'][2]>0,s['On-chain Shapes #9']);ok('no leftovers',not glob.glob(L+'/*.part'))
    names=lambda q:g.locator(q).all_inner_texts()
    print('frame chips',names('#fgrid button'))
    chip('#fgrid','Portrait');W(200);ok('grid: portrait',sorted(names('#grid .name'))==['Already Best','Animation Is A Picture','Shrunk By Query','Small Copy Film'],names('#grid .name'));print('  ',g.inner_text('#count'))
    chip('#fgrid','Video');W(200);ok('grid: portrait and video',names('#grid .name')==['Small Copy Film'],names('#grid .name'))
    W(5000);ok('filter survives refresh',names('#grid .name')==['Small Copy Film']);g.evaluate("document.querySelector('#count').scrollIntoView()");W(200);g.screenshot(path='/tmp/f2.png')
    chip('#fgrid','All');W(200);g.locator('#grid li',has_text='Shrunk By Query').locator('button').click();W(200);print('   sheet:',g.inner_text('#fact'));g.screenshot(path='/tmp/f3.png')
    g.click('[data-a=tag]');print('   shape menu:',g.locator('#tshape option').all_inner_texts());g.select_option('#tshape','square');g.click('#tsave');W(400);ok('shape corrected by hand',[i['shape'] for i in lib()['items'] if i['name']=='Shrunk By Query']==['square'])
    g.click('#newshow');g.fill('#ename','Tall ones');chip('#fedit','Portrait');W(200);print('  ',g.inner_text('#eall'));g.click('#eall');W(200);print('  ',g.inner_text('#eall'));g.screenshot(path='/tmp/f4.png')
    chip('#fedit','All');W(100);ok('editor keeps picks when unfiltered',len(names('#epicks .num'))==3,names('#epicks .num'));g.click('#eplay');W(600);ok('slideshow of portraits',len(lib()['shows'][0]['ids'])==3)
    print('   screen:',g.inner_text('#screen'));g.click('#screen button');W(1000);g.click('#sharpyes');W(1200);t=g.inner_text('#screen');ok('sharper screen kept',"2160 × 3840" in t and 'Turn off' in t,t)
    g.click('#screen button');W(1000);ok('and turned off','1080 × 1920' in g.inner_text('#screen'))
    ok('page errors',not e,e)
    # Older frame: same art, hung small and without sizes.
    subprocess.run(['pkill','-f','player.De[v]']);time.sleep(1);d=lib();small={'image':'/tmp/big/crop.png','video':'/tmp/big/small.mp4'}
    for i in d['items']:
        for k in('w','h','moves','measured','shape','quality'):i.pop(k,None)
        if i['name'] in('Shrunk By Query','Original On Record','Small Copy Film'):shutil.copy(small[i['type']],L+'/'+i['file'])
        if i['name']=='Live Lines #0':shutil.copy('/tmp/big/crop.png',L+'/'+i['still'])
        if i['name']=='Already Best':best=i['file']
    d['items'][0]['artist']='Typed By Me';first=d['items'][0]['name'];json.dump(d,open(L+'/library.json','w'));os.path.exists(L+'/library.bak.json') and os.remove(L+'/library.bak.json')
    start(TIDY='1');g.reload();W(500);t0=time.time()
    while time.time()-t0<60 and not all(i.get('quality')==1 for i in lib()['items'] if i['nft']):time.sleep(.5)
    time.sleep(1);s=show()
    for n,w in {'Shrunk By Query':(1500,2400),'Original On Record':(2600,1400),'Small Copy Film':(1080,1920),'Live Lines #0':(1600,1200),'Moving Gif':(320,240)}.items():ok('rechecked: '+n,s[n][1:3]==w,s[n])
    its=lib()['items'];ok('gif still moves',s['Moving Gif'][0]=='anim' and s['Moving Gif'][3]);ok('best one untouched',[i['file'] for i in its if i['name']=='Already Best']==[best]);ok('typed artist and slideshow kept',its[0]['artist']=='Typed By Me' and len(lib()['shows'][0]['ids'])==3)
    f=set(os.listdir(L))-{'library.json','library.bak.json'};want={i[k] for i in its for k in('file','still') if i[k]};ok('old files cleaned up',f==want,f^want);ok('page errors after',not e,e)
print('FAILED' if bad else 'ALL PASS',bad)
