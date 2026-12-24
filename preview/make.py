import os
os.chdir(os.path.dirname(os.path.abspath(__file__)))
def r(a,b):
    global s
    assert s.count(a)==1,a; s=s.replace(a,b)
base=open('../assets/index.html').read()
for script,out in (('demo.js','Art Frame preview.html'),('live.js','Art Frame with my wallet.html')):
  s=base
  r("<script>\nconst $","<script>\n"+open("common.js").read()+open(script).read()+"const $")
  r("r=await fetch(path","r=await D.fetch(path")
  r("m.src='/thumb/'+i.id+'?v='+(i.still||i.file)","m.src=D.art[i.id]")
  r("async function upd(f){","async function upd(f){return toast('Updating works on the real frame, not in the preview');")
  r("function send(fs){","function send(fs){return toast('Uploading works on the real frame, not in the preview');")
  r("</style>","#demo{max-width:430px;margin:0 auto;padding:10px 0;font-size:13px;color:var(--soft);text-align:center;border-bottom:1px solid var(--line)}main,#picker{max-width:430px!important}</style>")
  r('</head><body>','</head><body><p id="demo">Preview with made-up art and a pretend wallet</p>')
  r("poll();\n</script>","poll().then(()=>$('#wallet').click());\n</script>")
  r("<title>Art Frame</title>","<title>Art Frame preview</title>")
  if script=='live.js':
    r('Preview with made-up art and a pretend wallet','Preview with your real wallet. Nothing here reaches the frame.')
    r('</head><body>','</head><body><div class="panel" id="inside" hidden><h2>Open this in your web browser</h2><p>You are looking at this inside another app, such as Claude, and that blocks it from reading your wallet. No key will work here.</p><p>Download the file, find it in your Downloads folder, then right-click it and choose Open with, then Chrome, Edge or Safari. The address bar should start with file:</p></div>')
    r("poll().then(()=>$('#wallet').click());","if(self!==top){$('#inside').hidden=false;$('#demo').hidden=true}else poll().then(()=>{if(!S.items.length)$('#wallet').click()});")
    r('#demo{','#inside{max-width:430px;margin:24px auto}#demo{')
    r('The key stays on the frame.','In this preview, the key and your setup are remembered by this browser on this computer, until you click Forget everything.')
    r('<section id="backup"><div class="row">','<section id="backup"><p class="soft" style="margin-bottom:12px">This preview remembers your setup in this browser. To move it to the frame, save it here, then load the file on the frame\'s own page.</p><div class="row">')
    r('uploads and pasted links.</p></section>','uploads and pasted links.</p><button id="forget" class="bad" style="width:100%;margin-top:14px">Forget everything</button></section>')
    r("$('#savesetup').onclick=","$('#forget').onclick=()=>{const b=$('#forget');if(b.dataset.sure)D.forget();else{b.dataset.sure=1;b.textContent='Tap again to erase the key, wallets and picks from this browser'}};\n$('#savesetup').onclick=")
    r('<button class="key">Save key</button>','<button class="key">Save key</button><button type="button" id="demokey">Try without a key</button><p class="soft">This uses Alchemy\'s shared demo key. It can be slow or refuse some networks.</p>')
    r("$('#addwallet').onsubmit=","$('#demokey').onclick=()=>{$('#key').value='demo';$('#keyform').requestSubmit()};\n$('#addwallet').onsubmit=")
  open(out,'w').write(s)
