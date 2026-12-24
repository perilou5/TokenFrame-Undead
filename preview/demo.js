// Sample data standing in for the frame. Everything below is invented for the preview.
const D=(()=>{
  const rng=s=>()=>{s|=0;s=s+0x6D2B79F5|0;let t=Math.imul(s^s>>>15,1|s);t=t+Math.imul(t^t>>>7,61|t)^t;return((t^t>>>14)>>>0)/4294967296};
  const P=[['#0f2a33','#e9c46a','#e76f51','#8ecae6'],['#f3ead8','#b5432e','#1d4e57','#d99a2b'],['#1b1830','#f2a7b5','#7a6ff0','#f6e7cb'],['#233d2c','#dfe8c6','#e58f3c','#7fb28a'],['#e8eef0','#14303b','#c8553d','#588b8b'],['#3a1420','#f0c9a0','#d9485f','#f7f1e8']];
  const svg=(b,w=300,h=400)=>'data:image/svg+xml,'+encodeURIComponent(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${w} ${h}">${b}</svg>`);
  const make={
    tide(r,c){let o=`<rect width="300" height="400" fill="${c[0]}"/>`;const a=8+r()*16,f=.012+r()*.02,p=r()*6;
      for(let k=0;k<34;k++){const y=20+k*11.2;let d='';for(let x=-5;x<=305;x+=8)d+=(d?'L':'M')+x+' '+(y+Math.sin(x*f+p+k*.23)*a*Math.sin(k/34*3.1)).toFixed(1);
        o+=`<path d="${d}" fill="none" stroke="${c[1+(k*7%11<3?1:k%9==0?2:0)]}" stroke-width="${(1+3.4*Math.abs(Math.sin(k*.4+p))).toFixed(1)}"/>`}return svg(o)},
    sun(r,c){let o=`<rect width="300" height="300" fill="${c[0]}"/>`;const x=90+r()*120,y=110+r()*50,n=5+r()*4|0;
      for(let k=n;k>0;k--)o+=`<circle cx="${x}" cy="${y}" r="${k*17}" fill="${c[1+k%3]}"/>`;
      for(let k=0;k<6;k++)o+=`<rect x="0" y="${190+k*20}" width="300" height="${4+k*3}" fill="${k%2?c[2]:c[3]}"/>`;return svg(o,300,300)},
    weave(r,c){let o=`<rect width="300" height="400" fill="${c[0]}"/>`;const s=50;
      for(let y=0;y<8;y++)for(let x=0;x<6;x++){const X=x*s,Y=y*s,k=c[1+(r()*3|0)],h=s/2;
        const d=r()<.5?`M${X+h} ${Y}A${h} ${h} 0 0 1 ${X} ${Y+h}M${X+s} ${Y+h}A${h} ${h} 0 0 0 ${X+h} ${Y+s}`:`M${X+h} ${Y}A${h} ${h} 0 0 0 ${X+s} ${Y+h}M${X} ${Y+h}A${h} ${h} 0 0 1 ${X+h} ${Y+s}`;
        o+=`<path d="${d}" fill="none" stroke="${k}" stroke-width="13"/>`}return svg(o)},
    tree(r,c){let o=`<rect width="300" height="400" fill="${c[0]}"/><circle cx="${70+r()*160}" cy="${70+r()*60}" r="${24+r()*26}" fill="${c[3]}"/>`;
      const go=(x,y,a,l,w)=>{if(l<9){o+=`<circle cx="${x.toFixed(0)}" cy="${y.toFixed(0)}" r="${(3+r()*5).toFixed(1)}" fill="${r()<.7?c[2]:c[1]}"/>`;return}
        const X=x+Math.cos(a)*l,Y=y+Math.sin(a)*l;o+=`<path d="M${x.toFixed(1)} ${y.toFixed(1)}L${X.toFixed(1)} ${Y.toFixed(1)}" stroke="${c[1]}" stroke-width="${w.toFixed(1)}" stroke-linecap="round"/>`;
        go(X,Y,a-.2-r()*.4,l*.76,w*.7);go(X,Y,a+.2+r()*.4,l*.76,w*.7)};go(150,395,-1.57,88,11);return svg(o)},
    shore(r,c){let o=`<rect width="400" height="250" fill="${c[0]}"/><circle cx="${60+r()*280}" cy="${60+r()*40}" r="${18+r()*26}" fill="${c[2]}"/>`;for(let k=0;k<9;k++){const y=120+k*15;let d=`M0 250V${y}`;for(let x=0;x<=400;x+=50)d+=`Q${x+25} ${y-14+r()*24} ${x+50} ${y+r()*6}`;o+=`<path d="${d}V250Z" fill="${c[1+k%3]}" opacity=".55"/>`}return svg(o,400,250)},
    tile(r,c){let o=`<rect width="240" height="240" fill="${c[0]}"/>`;for(let y=1;y<11;y++)for(let x=0;x<5;x++)if(r()<.52){const k=c[1+(r()*3|0)];o+=`<path fill="${k}" d="M${20+x*20} ${y*20}h20v20h-20zM${200-x*20} ${y*20}h20v20h-20z"/>`}return svg(o,240,240)}};
  const sets=[['Tidal Grids','tide','Ethereum',6,1],['Paper Suns','sun','Base',5],['Loose Threads','weave','Ethereum',6,1],['Night Orchard','tree','Ethereum',5,0,'video'],['Little Mirrors','tile','Base',8,0,'animated'],['Long Shores','shore','Base',5]];
  const all=[];sets.forEach(([n,f,net,k,live,kd],a)=>{for(let i=0;i<k;i++){const r=rng(a*97+i*13+5);all.push({key:n+':'+i,name:`${n} #${[12,47,108,233,310,561,702,890][i]}`,collection:n,artist:['Mara Ellison','Teo Lindqvist','Ines Okafor','Jun Haworth','Petra Voss','Omar Reyes'][a],thumb:make[f](r,P[(i*5+a)%P.length]),spam:false,net,live:!!live,kind:live?'live':kd||'still',w:{shore:3840,sun:2400,tile:240}[f]||3000,h:{shore:2400,sun:2400,tile:240}[f]||4000})}});
  for(let i=0;i<3;i++)all.push({key:'spam'+i,name:'Claim your reward',collection:'Free-drop voucher',thumb:'',spam:true,net:'Base'});
  const art={};let n=0;
  const item=x=>{const id='d'+n++;art[id]=x.thumb;return{id,type:x.live?'web':x.kind=='video'?'video':'image',w:x.w,h:x.h,moves:x.kind=='animated',shape:'',name:x.name,nft:x.key,collection:x.collection,artist:x.artist,tag:true,still:x.live?'s':'',live:true,fit:'',hidden:false,file:'f'}};
  const st={items:[all[0],all[8],all[13],all[18],all[24],all[31]].map(item),settings:{seconds:60,shuffle:false,fill:false,rotation:0,background:'#000000',tag:'always',sound:false,sleep:false,sleepFrom:'23:00',sleepTo:'07:00'},
    player:{showing:'d0',held:false,asleep:false,trouble:'',w:1080,h:1920},jobs:[],wallets:[{address:'0x'+'0'.repeat(40),name:'yourwallet.eth'}],hasKey:true,nets:[{id:'Ethereum',name:'Ethereum'},{id:'Base',name:'Base'}],free:11.4e9,clock:'7:42'};
  const work=()=>{const j=st.jobs.shift();if(j){st.items.push(item(all.find(x=>x.key==j.key)));X.add(j.show,j.key)}if(st.jobs.length)setTimeout(work,900)};
  const X=slideshows(st),move=X.move;
  function reply(path,b){
    if(path.startsWith('/api/nfts')){const net=new URL(path,'http://x').searchParams.get('net');return{items:all.filter(i=>i.net==net).map(i=>({...i})),next:''}}
    if(path=='/api/hang'){const idle=!st.jobs.length;b.keys.forEach(k=>st.items.some(i=>i.nft==k)?X.add(b.show,k):st.jobs.push({key:k,name:'',why:'',show:b.show}));if(idle)setTimeout(work,1300)}
    if(path=='/api/control'){const a=b.action;if(a=='next')move(1);if(a=='previous')move(-1);if(a=='show')st.player.showing=b.id;if(a=='hold')st.player.held=true;if(a=='play')st.player.held=false}
    if(path=='/api/show')X.api(b);
    if(path=='/api/settings')Object.assign(st.settings,b);
    if(path=='/api/item'){const at=st.items.findIndex(i=>i.id==b.id),i=st.items[at],a=b.action;
      if(a=='delete'){if(st.player.showing==i.id)move(1);st.items.splice(at,1);X.forget(i.id)}if(a=='hide')i.hidden=true;if(a=='unhide')i.hidden=false;if(a=='live')i.live=true;if(a=='still')i.live=false;if(a=='fit')i.fit=b.value;if(a=='tag'){const v=JSON.parse(b.value);i.name=v.name.trim()||i.name;i.artist=v.artist.trim();i.tag=v.tag;i.shape=v.shape||''}
      const to=a=='earlier'?at-1:a=='later'?at+1:-1;if(to>=0&&to<st.items.length)st.items.splice(to,0,st.items.splice(at,1)[0])}
    if(path=='/api/setup'||path=='/api/link'||path=='/api/wallet'||path=='/api/key')return{error:'This works on the real frame, not in the preview'};
    return JSON.parse(JSON.stringify(st))}
  return{art,fetch:(path,o)=>new Promise(ok=>setTimeout(()=>{const j=reply(path,o&&o.body?JSON.parse(o.body):null);ok({ok:!j.error,status:j.error?400:200,json:async()=>j})},path.startsWith('/api/nfts')?450:60))}})();
