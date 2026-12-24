// Plays the part of the frame, but reads real wallets from Alchemy straight from this browser. Mirrors Wallets.java.
const D=(()=>{
  const NETS=[['eth-mainnet','Ethereum'],['base-mainnet','Base'],['arb-mainnet','Arbitrum'],['opt-mainnet','Optimism'],['polygon-mainnet','Polygon'],['zora-mainnet','Zora'],['shape-mainnet','Shape'],['apechain-mainnet','ApeChain'],['abstract-mainnet','Abstract']];
  const BASE=window.TEST_BASE||(n=>`https://${n}.g.alchemy.com`),sleep=t=>new Promise(r=>setTimeout(r,t));
  const K='artframe-preview',keep={get(){try{return JSON.parse(localStorage.getItem(K)||sessionStorage.getItem('artframe')||'{}')}catch(e){return{}}},
    set(v){try{localStorage.setItem(K,JSON.stringify(v))}catch(e){/* Full: on-chain pictures are the bulky part, so keep the rest. */try{localStorage.setItem(K,JSON.stringify({...v,art:Object.fromEntries(Object.entries(v.art).filter(([,u])=>u.length<5000))}))}catch(e){}}}};
  const saved=keep.get();let key=saved.key||'',inPath=!!saved.inPath;const art=saved.art||{},seen=new Map;let n=saved.n||0;
  const st={items:saved.items||[],settings:{seconds:60,shuffle:false,fill:false,rotation:0,background:'#000000',tag:'always',sound:false,sleep:false,sleepFrom:'23:00',sleepTo:'07:00'},
    player:{showing:'',held:false,asleep:false,trouble:'',w:1080,h:1920},jobs:[],wallets:saved.wallets||[],hasKey:!!key,nets:NETS.map(([id,name])=>({id,name})),free:11.4e9,clock:new Date().toTimeString().slice(0,5)};
  Object.assign(st.settings,saved.settings);st.player.showing=saved.showing||'';
  let store=()=>{};
  const CHECK='/getNFTsForOwner?owner=0xd8dA6BF26964aF9D7eEd9e03E53415D37aA96045&withMetadata=false&pageSize=1';
  // The key goes in a header, as Alchemy recommends, or in the address for keys that only work there.
  async function call(net,api,rest,post){
    for(let t=0;;t++){let r;const h=inPath?{}:{Authorization:'Bearer '+key};if(post)h['Content-Type']='application/json';
      try{r=await fetch(BASE(net)+api+(inPath?'/'+key:'')+rest,{method:post?'POST':'GET',headers:h,body:post?JSON.stringify(post):undefined})}
      catch(e){if(t<1){await sleep(900);continue}
        // Browsers hide Alchemy's answer when it rejects a key, so a known good request tells the two cases apart.
        let up=false;try{up=(await fetch(BASE(net)+'/nft/v3/demo'+CHECK)).ok}catch(x){}
        throw Error(up?"Alchemy didn't accept the key":"this page can't reach Alchemy. Open the downloaded file in Chrome, Edge or Safari, with ad blockers off")}
      if(r.status==429&&t<5){await sleep(800*2**t);continue}
      const j=await r.json().catch(()=>({}));
      if(r.ok)return j;
      throw Error(r.status==429?(key=='demo'?'the shared demo key is busy, so try your own':'Alchemy is busy, so try again in a minute'):r.status==401?"Alchemy doesn't accept that key":(j.error&&j.error.message)||j.message||(typeof j.error=='string'&&j.error)||'error '+r.status)}}
  const M=(1n<<64n)-1n,rot=(v,s)=>s?((v<<BigInt(s))|(v>>BigInt(64-s)))&M:v;
  const RC=['1','8082','800000000000808a','8000000080008000','808b','80000001','8000000080008081','8000000000008009','8a','88','80008009','8000000a','8000808b','800000000000008b','8000000000008089','8000000000008003','8000000000008002','8000000000000080','800a','800000008000000a','8000000080008081','8000000000008080','80000001','8000000080008008'].map(x=>BigInt('0x'+x));
  function keccak(m){const R=136,p=new Uint8Array((Math.floor(m.length/R)+1)*R);p.set(m);p[m.length]^=1;p[p.length-1]^=128;let a=Array(25).fill(0n);
    for(let o=0;o<p.length;o+=R){for(let i=0;i<R;i++)a[i>>3]^=BigInt(p[o+i])<<BigInt(8*(i%8));
      for(let r=0;r<24;r++){const c=[0,1,2,3,4].map(x=>a[x]^a[x+5]^a[x+10]^a[x+15]^a[x+20]),b=Array(25);a=a.map((v,i)=>v^c[(i+4)%5]^rot(c[(i+1)%5],1));
        let x=1,y=0;b[0]=a[0];for(let t=0;t<24;t++){const X=y,Y=(2*x+3*y)%5;b[X+5*Y]=rot(a[x+5*y],(t+1)*(t+2)/2%64);x=X;y=Y}
        a=b.map((v,i)=>{const w=i-i%5;return v^((b[w+(i+1)%5]^M)&b[w+(i+2)%5])});a[0]^=RC[r]}}
    return Uint8Array.from({length:32},(_,i)=>Number((a[i>>3]>>BigInt(8*(i%8)))&255n))}
  function node(name){let h=new Uint8Array(64);for(const l of name.split('.').reverse()){h.set(keccak(new TextEncoder().encode(l)),32);h.set(keccak(h),0)}return[...h.slice(0,32)].map(b=>b.toString(16).padStart(2,'0')).join('')}
  async function eth(to,data){if(key=='demo')throw Error("The shared demo key can't look up ENS names. Paste your 0x address, or use your own key");const s=(await call('eth-mainnet','/v2','',{jsonrpc:'2.0',id:1,method:'eth_call',params:[{to,data},'latest']})).result||'';return s.length<66||/^0+$/.test(s.slice(26,66))?null:'0x'+s.slice(26,66)}
  const web=u=>!u?'':/^(https?:|data:)/i.test(u)?u:u.startsWith('ipfs://')?'https://ipfs.io/ipfs/'+u.slice(7).replace(/^(ipfs\/)+/,''):u.startsWith('ar://')?'https://arweave.net/'+u.slice(5):'';
  const JUNK=/(\bclaim|airdrop|voucher|\brewards?\b|\bvisit\b|t\.me\/|https?:|www\.|\$\s?\d|\.(com|xyz|org|net|app|site|online|live|gift|claims?)\b)/i;
  async function page(wallet,net,next){const r=await call(net,'/nft/v3',`/getNFTsForOwner?owner=${wallet}&withMetadata=true&pageSize=100${next?'&pageKey='+encodeURIComponent(next):''}`);
    const items=[];for(const x of r.ownedNfts||[]){const c=x.contract||{},im=x.image||{},m=(x.raw&&x.raw.metadata)||{},os=c.openSeaMetadata||c.openseaMetadata||{},an=x.animation||{};if(!c.address||!x.tokenId)continue;
      const col=String((x.collection&&x.collection.name)||os.collectionName||c.name||'Unnamed collection').trim(),id=String(x.tokenId),name=String(x.name||m.name||`${col} #${id.length>12?id.slice(0,12)+'…':id}`).trim();
      const k=`${net}:${c.address.toLowerCase()}:${id}`,still=typeof m.image=='string'?m.image:'';
      const move=String(m.animation_url||an.originalUrl||''),mime=an.contentType||'';
      const type=/^video/.test(mime)||/\.(mp4|webm|mov)$/i.test(move)?'video':move&&!/^(audio|model|image)/.test(mime)&&!/\.(mp3|wav|glb|gltf|gif|png|jpe?g)$/i.test(move)?'web':'image';
      const own=String(im.originalUrl||''),osea=/^https:\/\/i2c\.seadn\.io\/[^?]+\.(png|jpe?g|webp|gif|avif)$/i.test(own);
      const kind=type=='web'?'live':type=='video'||/^video/.test(im.contentType||'')?'video':mime=='image/gif'||/\.gif$/i.test(move)||im.contentType=='image/gif'?'animated':'still';
      seen.set(k,{kind,name,col,artist:ARTIST(m,col),type,full:osea?own+'?w=3840':web(im.cachedUrl||im.originalUrl||still||im.pngUrl||im.thumbnailUrl)});
      items.push({key:k,name,collection:col,kind,thumb:osea?own+'?w=400':web(im.thumbnailUrl||im.cachedUrl||im.pngUrl||im.originalUrl||still),spam:String(c.isSpam)=='true'||JUNK.test(name+' '+col)})}
    return{items,next:r.pageKey||''}}
  let working=false;
  async function work(){if(working)return;working=true;while(st.jobs.some(j=>!j.why)){await sleep(500);const j=st.jobs.find(j=>!j.why),x=seen.get(j.key);j.name=x?x.name:'';
      if(!x||!x.full){j.why='it has no picture on record';continue}
      const m=await new Promise(r=>{const m=new Image,t=setTimeout(()=>r(null),12000);m.referrerPolicy='no-referrer';m.onload=()=>{clearTimeout(t);r(m)};m.onerror=()=>{clearTimeout(t);r(null)};m.src=x.full});
      const id='d'+n++;art[id]=x.full;st.items.push({id,type:x.type,name:x.name,nft:j.key,collection:x.col,artist:x.artist,tag:true,still:x.type=='web'?'s':'',live:true,fit:'',hidden:false,file:'f',w:m?m.naturalWidth:0,h:m?m.naturalHeight:0,moves:x.kind=='animated',shape:''});st.jobs.splice(st.jobs.indexOf(j),1);X.add(j.show,j.key);if(!st.player.showing)st.player.showing=id;store()}working=false}
  const X=slideshows(st,saved),move=X.move;
  store=()=>keep.set({key,inPath,wallets:st.wallets,items:st.items,settings:st.settings,shows:st.shows,active:st.active,showing:st.player.showing,art,n});
  async function reply(path,b){
    if(path.startsWith('/api/nfts')){const q=new URL(path,'http://x').searchParams;return page(q.get('wallet'),q.get('net'),q.get('next'))}
    if(path=='/api/key'){const m=/\/v[23]\/([^\/?#\s"'`]+)/.exec(b.key),k=(m?m[1]:b.key).replace(/[\s"'`]/g,'');if(!/^[\w.~-]{4,200}$/.test(k))throw Error("That doesn't look like an Alchemy key");
      const old=[key,inPath];key=k;let why;for(const p of[false,true]){inPath=p;try{await call('eth-mainnet','/nft/v3',CHECK);why=null;break}catch(e){why=e}}
      if(why){[key,inPath]=old;throw Error("That key didn't work: "+why.message+(/accept/.test(why.message)?'. Copy it again with the Copy button beside API Key. A brand new key can take a few minutes to start working':''))}st.hasKey=true;store()}
    if(path=='/api/wallet'){if(b.remove)st.wallets=st.wallets.filter(w=>w.address!=b.remove);else{let a=b.add.trim().toLowerCase(),name='';
        if(!/^0x[0-9a-f]{40}$/.test(a)){if(!/^[^\s/:.]+(\.[^\s/:.]+)+$/.test(a))throw Error('Enter a wallet address starting with 0x, or an ENS name');name=a;const h=node(a),r=await eth('0x00000000000c2e074ec69a0dfb2997ba6c7d2e1e','0x0178b8bf'+h);a=r&&await eth(r,'0x3b3b57de'+h);if(!a)throw Error(`Couldn't look up ${name}. Paste the 0x address instead`)}
        if(!st.wallets.some(w=>w.address==a))st.wallets=[...st.wallets,{address:a,name}]}store()}
    if(path=='/api/hang'){b.keys.forEach(k=>st.items.some(i=>i.nft==k)?X.add(b.show,k):st.jobs.push({key:k,name:'',why:'',show:b.show}));work()}
    if(path=='/api/clear')st.jobs=st.jobs.filter(j=>!j.why);
    if(path=='/api/control'){const a=b.action;if(a=='next')move(1);if(a=='previous')move(-1);if(a=='show')st.player.showing=b.id;if(a=='hold')st.player.held=true;if(a=='play')st.player.held=false}
    if(path=='/api/show')X.api(b);
    if(path=='/api/settings')Object.assign(st.settings,b);
    if(path=='/api/item'){const at=st.items.findIndex(i=>i.id==b.id),i=st.items[at],a=b.action;
      if(a=='hide')i.hidden=true;if(a=='unhide')i.hidden=false;if(a=='live')i.live=true;if(a=='still')i.live=false;if(a=='fit')i.fit=b.value;if(a=='tag'){const v=JSON.parse(b.value);i.name=v.name.trim()||i.name;i.artist=v.artist.trim();i.tag=v.tag;i.shape=v.shape||''}
      if(a=='delete'){st.items.splice(at,1);X.forget(i.id)}if((a=='delete'||a=='hide')&&st.player.showing==i.id)move(1);if(a=='unhide'&&!st.player.showing)move(1);
      const to=a=='earlier'?at-1:a=='later'?at+1:-1;if(to>=0&&to<st.items.length)st.items.splice(to,0,st.items.splice(at,1)[0])}
    if(path=='/api/setup')throw Error('Loading works on the real frame. This preview already remembers your setup');
    if(b)store();
    if(path=='/api/link')throw Error('Links work on the real frame, not in the preview');
    return JSON.parse(JSON.stringify(st))}
  return{art,node,forget(){try{localStorage.removeItem(K);sessionStorage.removeItem('artframe')}catch(e){}location.reload()},fetch:async(path,o)=>{let j,ok=true;try{j=await reply(path,o&&o.body?JSON.parse(o.body):null)}catch(e){ok=false;j={error:e.message}}return{ok,status:ok?200:400,json:async()=>j}}}})();
