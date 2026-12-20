// Slideshow rules shared by both previews. Mirrors Library.java and the player's timer.
function slideshows(st,saved={}){st.shows=saved.shows||[];st.active=saved.active||'';let n=st.shows.reduce((m,s)=>Math.max(m,+s.id.slice(1)),0),last='',since=Date.now();
  const X={now:()=>st.shows.find(s=>s.id==st.active),
    pool(){const s=X.now(),v=s?s.ids.map(i=>st.items.find(x=>x.id==i)).filter(Boolean):[];return v.length?v:st.items.filter(i=>!i.hidden)},
    move(k){const v=X.pool(),s=X.now()||st.settings,at=v.findIndex(i=>i.id==st.player.showing);if(!v.length)return st.player.showing='';
      if(s.shuffle&&k>0&&v.length>2){const o=v.filter((_,i)=>i!=at);st.player.showing=o[Math.random()*o.length|0].id}else st.player.showing=v[((at<0&&k<0?0:at)+k+v.length)%v.length].id;since=Date.now()},
    add(show,nft){const s=st.shows.find(s=>s.id==show),i=st.items.find(i=>i.nft==nft);if(s&&i&&!s.ids.includes(i.id))s.ids.push(i.id)},
    forget(id){st.shows.forEach(s=>s.ids=s.ids.filter(i=>i!=id))},
    api(b){if(b.save){let s=st.shows.find(s=>s.id==b.save.id);if(!s)st.shows.push(s={id:'s'+ ++n});Object.assign(s,b.save,{id:s.id});if(b.play)X.play(s.id)}
      else if(b.delete){st.shows=st.shows.filter(s=>s.id!=b.delete);if(st.active==b.delete)st.active=''}else X.play(b.play)},
    play(id){st.active=id;st.player.held=false;const v=X.pool();if(v.length)st.player.showing=v[0].id;since=Date.now()}};
  setInterval(()=>{if(st.player.showing!=last){last=st.player.showing;since=Date.now()}if(!st.player.held&&X.pool().length>1&&Date.now()-since>=(X.now()||st.settings).seconds*1000)X.move(1)},500);
  return X}
const ARTIST=(()=>{const person=v=>Array.isArray(v)?v.slice(0,3).map(person).filter(Boolean).join(', '):v&&typeof v=='object'?person(v.name||v.value||v.description):typeof v=='string'&&v.trim().length<=80&&!/^(0x[0-9a-f]{6,}|[a-z]+:\/\/|tz[123][a-z0-9]{20,})/i.test(v.trim())?v.trim():'';
  return(m,col)=>{for(const o of[m,m.properties||{}])for(const k of['artist','artist_name','artistName','created_by','createdBy','creator','creators','author']){const s=person(o[k]);if(s)return s}
    for(const t of[].concat(m.attributes||m.traits||[]))if(t&&/^((artist|creator|author)( name)?|created by)$/i.test(t.trait_type||'')){const s=person(t.value);if(s)return s}
    for(const c of[m.collection_name,col]){const x=/^.+? by (.+)$/.exec(c||'');if(x&&person(x[1]))return person(x[1])}return''}})();
