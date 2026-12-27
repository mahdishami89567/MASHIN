import { DurableObject } from "cloudflare:workers";
const cars = new Set("pride_131 pride_111 peykan_classic nissan_blue peugeot_206 peugeot_405 peugeot_pars dena_plus_turbo tara_v4 drift_coupe_rwd suv_alborz super_azar peugeot_207 samand tiba quick shahin r8_v10 gallardo paykan_deluxe atlas_4x4 samand_soren r8_track pars_turbo".split(" "));
const bad = status => new Response(null,{status});
const hex=async s=>Array.from(new Uint8Array(await crypto.subtle.digest("SHA-256",new TextEncoder().encode(s))),v=>v.toString(16).padStart(2,"0")).join("");
const json=data=>Response.json(data,{headers:{"Cache-Control":"no-store"}});
const defaultPromos={revision:0,links:[{title:"آیروان | دستیار هوش مصنوعی",id:"irovan.ir"}]};
function parseLinks(links){
 if(!Array.isArray(links)||links.length>5)return null;
 const result=[];
 for(const item of links){
   if(typeof item?.title!=="string"||typeof item?.url!=="string")return null;
   const title=item.title.trim(), id=item.url.trim().replace(/^https:\/\/myket[.]ir\/app\//i,"").replace(/\/$/,"");
   if(!title||title.length>48||/[\u0000-\u001f\u202a-\u202e\u2066-\u2069]/.test(title)||
      id.length>150||!/^[A-Za-z][A-Za-z0-9_]*(?:[.][A-Za-z][A-Za-z0-9_]*)+$/.test(id)||result.some(x=>x.id===id))return null;
   result.push({title,id});
 }
 return result;
}
function panel(){
 const nonce=crypto.randomUUID();
 return new Response(`<!doctype html><html lang=fa dir=rtl><meta charset=utf-8><meta name=viewport content="width=device-width,initial-scale=1"><title>کنترل معکوس</title>
<style nonce="${nonce}">
*{box-sizing:border-box}body{margin:0;background:#09121e;color:#f1f5ff;font:16px/1.9 Tahoma,Arial}
main{max-width:760px;margin:auto;padding:24px 16px}header,article{display:flex;align-items:center;justify-content:space-between;gap:10px;flex-wrap:wrap}
h1{font-size:24px}h2{font-size:18px;margin:0}small,p{color:#9eb5cd}section{background:#131f30;border:1px solid #26364b;border-radius:20px;padding:20px;margin:16px 0}
button,input{font:inherit;border:0;border-radius:11px;padding:11px 15px}input{display:block;width:100%;background:#08111d;color:white;border:1px solid #394b61;margin:6px 0 16px;direction:ltr}
button{cursor:pointer;background:#ffba46;color:#131a22;font-weight:bold}button.alt{color:#a1eee3;background:#204148}button:disabled{opacity:.5}b,output{color:#64e4cc}article{border-top:1px solid #304056;padding:12px 0;font-size:14px}code{color:#ffce79;direction:ltr}output{position:sticky;top:0;background:#09121e;display:block}button:focus,input:focus{outline:2px solid #65e3c8}
#links fieldset{margin:12px 0;border:1px solid #394b61;border-radius:12px;min-width:0}#links input[name=title]{direction:rtl}#links button{background:#462532;color:#ffb5b5}#promoStatus{display:block}
</style><main><header><h1>معکوس <small> / مدیریت بازی</small></h1><button id=out class=alt hidden>خروج</button></header><output role=status id=msg></output>
<section id=login><form id=auth><label>کلید مدیریت<input id=key type=password required autocomplete=off></label><button>ورود به پنل</button></form></section>
<div id=desk hidden><section><header><h2>اتاق‌های آنلاین</h2><b id=mode></b><button class=alt id=toggle></button></header><small>اتاق‌های فعال تا زمان خروج بازیکنان باز می‌مانند.</small></section>
<section><h2>تنظیمات اتاق‌های جدید</h2>
<form id=policy><label>ظرفیت<input id=cap required type=number min=2 max=8></label>
<label><input id=chat type=checkbox>گفت‌وگوی متنی</label><label><input id=voice type=checkbox>صدای گروهی</label>
<label>پیام هنگام ورود به بازی<input maxlength=100 id=notice></label><button>ذخیره تنظیمات</button></form></section>
<section><header><h2>پیشنهادهای مایکت</h2><button class=alt id=addPromo>افزودن لینک</button></header>
<p>تا ۵ برنامه در تنظیمات بازی نمایش داده می‌شود. برای مخفی کردن این بخش همهٔ موارد را حذف و ذخیره کنید.</p>
<form id=promos><div id=links></div><button id=savePromo>ذخیره لینک‌ها</button> <output id=promoStatus></output></form></section>
<section><h2>هدیه به راننده</h2><p>شناسه را از پروفایل بازی بگیر. هر سکه معادل یک میلیون تومان در بازی است.</p>
<form id=gift><label>شناسه ۱۶ رقمی بازیکن<input id=driver required maxlength=16 pattern="[0-9a-fA-F]{16}"></label><label>تعداد سکه<input type=number min=1 max=10000 step=1 required id=qty></label><button id=send>ارسال سکه</button></form></section>
<section><h2>۵۰ خرید تأییدشدهٔ اخیر مایکت</h2><div id=sales></div></section><section><header><h2>آخرین هدیه‌ها</h2><button id=refresh class=alt>به‌روزرسانی</button></header><input id=filter placeholder="جست‌وجوی شناسه"><p id=stats></p><button id=csv>خروجی CSV</button><div id=history></div></section></div></main>
<script nonce="${nonce}">
const el=id=>document.getElementById(id);
let token='',paused=false,op=null;
let revision=0,dirty=false;
function markDirty(){dirty=true;el('promoStatus').textContent='تغییرات ذخیره نشده است'}
function addRow(item={}){
 const box=document.createElement('fieldset');
 for(const [name,label,max] of [['title','نام نمایشی',48],['url','لینک مایکت یا شناسهٔ بسته',180]]){
  const field=document.createElement('label'),input=document.createElement('input');
  field.textContent=label;input.name=name;input.maxLength=max;input.required=true;
  input.value=name==='title'?(item.title||''):(item.id?'https://myket.ir/app/'+item.id:'');
  input.placeholder=name==='title'?'نام برنامه':'https://myket.ir/app/irovan.ir';
  field.append(input);box.append(field)
 }
 const del=document.createElement('button');del.type='button';del.textContent='حذف';
 del.onclick=()=>{box.remove();markDirty();el('addPromo').disabled=false};
 box.append(del);el('links').append(box);el('addPromo').disabled=el('links').childElementCount>=5
}
el('addPromo').onclick=()=>{if(el('links').childElementCount<5){addRow();markDirty()}};
el('promos').oninput=markDirty;
el('promos').onsubmit=async e=>{
 e.preventDefault();
 const links=[...el('links').children].map(box=>({title:box.querySelector('[name=title]').value,url:box.querySelector('[name=url]').value}));
 if(!links.length&&!confirm('همهٔ لینک‌ها از بازی حذف شوند؟'))return;
 el('savePromo').disabled=true;
 try{await call({action:'promotions',revision,links});el('promoStatus').textContent='لینک‌ها ذخیره شدند'}
 catch(e){el('promoStatus').textContent=e.message}finally{el('savePromo').disabled=false}
};
async function call(body={}){
 const r=await fetch('/manage',{method:'POST',headers:{Authorization:'Bearer '+token,'Content-Type':'application/json'},body:JSON.stringify(body)});
 if(body.action==='promotions'&&r.status===400)throw Error('نام و لینک مایکت را بررسی کنید. لینک تکراری مجاز نیست.');
 if(body.action==='promotions'&&r.status===409)throw Error('فهرست تغییر کرده است. صفحه را دوباره باز کنید.');
 if(!r.ok)throw Error(r.status===403?'کلید اشتباه است':r.status===429?'یک دقیقه صبر کن':'عملیات انجام نشد');
 const d=await r.json();paused=d.paused;
 if(!dirty||body.action==='promotions'){
  dirty=false;revision=d.promotions.revision;el('links').replaceChildren();el('addPromo').disabled=false;
  d.promotions.links.forEach(addRow)
 }
 el('desk').hidden=el('out').hidden=false;el('login').hidden=true;
 el('mode').textContent=paused?'ساخت اتاق متوقف است':'ساخت اتاق فعال است';
 el('toggle').textContent=paused?'فعال‌سازی':'توقف ساخت اتاق';
 for(const k of ['chat','voice'])el(k).checked=d.policy[k];
 for(const k of ['notice','cap'])el(k).value=d.policy[k];
 el('sales').replaceChildren();
 for(const sale of d.sales){
    const row=document.createElement('article');
    row.textContent=sale.id+' • '+sale.amount+' سکه • '+new Date(sale.at).toLocaleString('fa-IR');
    el('sales').append(row)
 }
 entries=d.history;render();
 el('msg').textContent=body.action==='gift'?'پرداخت ثبت شد':body.action==='policy'?'تنظیمات ذخیره شد':'';
}
let entries=[];
function render(){
 const d={history:entries.filter(v=>v.id.includes(el('filter').value.trim().toUpperCase()))};
 el('stats').textContent='از ۵۰ پرداخت اخیر • '+d.history.length+' پرداخت • '+d.history.reduce((s,v)=>s+v.amount,0)+' سکه';
 el('history').replaceChildren();
 for(const item of d.history){
 const row=document.createElement('article');
 for(const [tag,v] of [['code',item.id],['b',item.amount+' سکه'],['small',new Date(item.at).toLocaleString('fa-IR')]]){
 const part=document.createElement(tag);part.textContent=v;row.append(part)}
 el('history').append(row)}
 if(!d.history.length)el('history').textContent='هنوز پرداختی ثبت نشده';

}
el('filter').oninput=render;
el('csv').onclick=()=>{
 const link=document.createElement('a');
 link.href=URL.createObjectURL(new Blob([['driver,coins,date',...entries.map(x=>[x.id,x.amount,new Date(x.at).toISOString()].join(','))].join('\\n')],{type:'text/csv'}));
 link.download='gifts.csv';link.click();setTimeout(()=>URL.revokeObjectURL(link.href),1000)
};
el('policy').onsubmit=e=>{e.preventDefault();call({action:'policy',cap:Number(el('cap').value),notice:el('notice').value,chat:el('chat').checked,voice:el('voice').checked}).catch(fail)};
function fail(e){el('msg').textContent=e.message}
el('auth').onsubmit=e=>{e.preventDefault();token=el('key').value.trim();el('key').value='';call().catch(fail)};
el('out').onclick=()=>location.reload();
el('refresh').onclick=()=>call().catch(fail);
el('toggle').onclick=()=>{if(confirm(el('toggle').textContent+'؟'))call({action:'rooms',paused:!paused}).catch(fail)};
el('gift').oninput=()=>op=null;
el('gift').onsubmit=async e=>{
 e.preventDefault();const id=el('driver').value.toUpperCase(),amount=Number(el('qty').value);
 if(!confirm('ارسال '+amount+' سکه به '+id+'؟'))return;
 el('send').disabled=true;
 try{op=op||crypto.randomUUID();await call({action:'gift',id,amount,op});op=null;e.target.reset()}catch(e){fail(e)}finally{el('send').disabled=false}
};
</script></html>`,{headers:{"Content-Type":"text/html;charset=UTF-8","Cache-Control":"no-store","Referrer-Policy":"no-referrer","Content-Security-Policy":"default-src 'none'; script-src 'nonce-"+nonce+"'; style-src 'nonce-"+nonce+"'; connect-src 'self'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'"}});
}
const coinPacks=new Map([80,160,240,320,640,1000,2000].map(n=>["makoos_coins_"+n,n]));
async function verifyPurchase(db,req,env){
 const {id,sku,token,payload}=await req.json();
 const coins=coinPacks.get(sku);
 if(!coins || typeof token!=="string" || !token.trim() || token.length>2048 ||
    typeof payload!=="string" || !payload.startsWith(id+"-") || !/^[0-9A-F]{16}-[0-9a-f-]{36}$/.test(payload))return bad(400);
 const key="purchase:"+await hex(token);
 const prior=await db.get(key);
 if(prior)return prior.id===id && prior.sku===sku && prior.payload===payload?json({coins}):bad(409);
 if(!env.MYKET_ACCESS)return bad(503);
 const verified=await fetch("https://developer.myket.ir/api/partners/applications/ir.makoos.game/purchases/products/"+sku+"/verify",{
   method:"POST",redirect:"manual",headers:{"X-Access-Token":env.MYKET_ACCESS,"Content-Type":"application/json"},
   body:JSON.stringify({tokenId:token}),signal:AbortSignal.timeout(8500)
 }).then(r=>r.ok?r.json():null).catch(()=>null);
 if(!verified)return bad(502);
 if(verified.purchaseState!==0 || verified.consumptionState!==0 || verified.developerPayload!==payload)return bad(403);
 const ok=await db.transaction(async tx=>{
    const old=await tx.get(key);
    if(old)return old.id===id && old.sku===sku && old.payload===payload;
    const sale={id,amount:coins,at:Date.now()};
    const sales=[sale,...(await tx.get("sales")||[])].slice(0,50);
    await tx.put({[key]:{id,sku,payload},sales});
    return true;
 });
 return ok?json({coins}):bad(409)
}
async function control(db,req,path){
 if(path==="/promotions")return json({links:((await db.get("promotions"))??defaultPromos).links});
 const policy=await db.get("policy")||{cap:8,chat:true,voice:true,notice:""};
 if(path==="/gate")return json({policy,paused:!!await db.get("paused")});
 if(path.startsWith("/balance/"))return json({notice:policy.notice,total:await db.get("gift:"+path.slice(9))||0});
 const p=await req.json();
 if(p.action==="promotions"){
   const links=parseLinks(p.links);
   if(!links||!Number.isSafeInteger(p.revision))return bad(400);
   const saved=await db.transaction(async tx=>{
     const prior=(await tx.get("promotions"))??defaultPromos;
     if(prior.revision!==p.revision)return false;
     await tx.put("promotions",{revision:prior.revision+1,links});return true;
   });
   if(!saved)return bad(409);
 }else if(p.action==="policy"){
   const {cap,chat,voice,notice}=p;
   if(!Number.isInteger(cap)||cap<2||cap>8||typeof chat!=="boolean"||typeof voice!=="boolean"||typeof notice!=="string"||notice.length>100)return bad(400);
   await db.put("policy",{cap,chat,voice,notice:notice.trim()});
 }else if(p.action==="rooms"){
   if(typeof p.paused!=="boolean")return bad(400);
   await db.put("paused",p.paused);
 }else if(p.action==="gift"){
   const {id,amount,op}=p;
   if(typeof id!=="string"||!/^[A-F0-9]{16}$/.test(id)||!Number.isInteger(amount)||amount<1||amount>10000||typeof op!=="string"||!/^[a-f0-9-]{36}$/.test(op))return bad(400);
   const success=await db.transaction(async tx=>{
     const prev=await tx.get("op:"+op);
     if(prev)return prev.id===id&&prev.amount===amount;
     const key="gift:"+id,total=(await tx.get(key)||0)+amount;
     if(total>1000000)return false;
     const entry={id,amount,at:Date.now()};
     const history=[entry,...(await tx.get("history")||[])].slice(0,50);
     await tx.put({[key]:total,["op:"+op]:entry,history});return true;
   });
   if(!success)return bad(409);
 }
 return json({promotions:(await db.get("promotions"))??defaultPromos,sales:await db.get("sales")||[],policy:await db.get("policy")||policy,paused:!!await db.get("paused"),history:await db.get("history")||[]});
}

export default {
  async fetch(req,env) {
    const path=new URL(req.url).pathname;
    if(path==="/health") return Response.json({version:2});
    if(path==="/admin")return panel();
    const store=()=>env.ROOM.get(env.ROOM.idFromName("management-v1"));
    if(path==="/promotions" && req.method==="GET"){
      if(!(await env.LIMIT.limit({key:"promos:"+(req.headers.get("CF-Connecting-IP")||"local")})).success)return bad(429);
      return store().fetch("https://internal/promotions");
    }
    if(path==="/manage"||path==="/wallet"||path==="/myket"){
      const ip=req.headers.get("CF-Connecting-IP")||"local";
      if(!(await env.LIMIT.limit({key:path+ip})).success)return bad(429);
      const auth=req.headers.get("Authorization")||"";
      if(!auth.startsWith("Bearer ")||auth.length>100)return bad(403);
      const digest=await hex(auth.slice(7));
      if(path==="/myket"){
        if(req.method!=="POST"||!/^[a-f0-9-]{36}$/.test(auth.slice(7)))return bad(403);
        if(Number(req.headers.get("content-length")||9999)>4096)return bad(400);
        const {sku,token,payload}=await req.json().catch(()=>null)||{};
        return store().fetch("https://internal/myket",{method:"POST",body:JSON.stringify({id:digest.slice(0,16).toUpperCase(),sku,token,payload})});
      }
      if(path==="/wallet" && req.method==="GET" && /^[a-f0-9-]{36}$/.test(auth.slice(7)))return store().fetch("https://internal/balance/"+digest.slice(0,16).toUpperCase());
      if(path!=="/manage"||req.method!=="POST"||digest!==env.ADMIN_HASH)return bad(403);
      if(!req.headers.get("Content-Type")?.startsWith("application/json")||Number(req.headers.get("content-length")||9999)>4096)return bad(400);
      const body=await req.json().catch(()=>null);
      if(!body || typeof body!=="object")return bad(400);
      return store().fetch("https://internal/manage",{method:"POST",body:JSON.stringify(body)});
    }
    const create=path==="/rooms" && req.method==="POST";
    const plaza=/^\/rooms\/PUBLIC000[1-4]$/.test(path);
    if(!create && ((!plaza && !/^\/rooms\/[A-F0-9]{10}$/.test(path)) || req.headers.get("Upgrade")?.toLowerCase()!=="websocket")) return bad(404);
    const ip=req.headers.get("CF-Connecting-IP") || "unknown";
    if(!(await env.LIMIT.limit({key:ip})).success) return bad(429);
    const code=create?crypto.randomUUID().slice(0,8).toUpperCase()+crypto.randomUUID().slice(0,2).toUpperCase():path.slice(7);
    const room=env.ROOM.get(env.ROOM.idFromName(code));
    if(create){
      const gate=await (await store().fetch("https://internal/gate")).json();
      if(gate.paused)return bad(503);
      const res=await room.fetch("https://room/create",{method:"POST",body:JSON.stringify(gate.policy)});
      return res.ok?Response.json({code},{headers:{"Cache-Control":"no-store"}}):res;
    }
    if(plaza){
      const gate=await (await store().fetch("https://internal/gate")).json();
      if(gate.paused)return bad(503);
      const ready=await room.fetch("https://room/public",{method:"POST",body:JSON.stringify(gate.policy)});
      if(!ready.ok)return ready;
    }
    return room.fetch(req);
  }
};
export class Street extends DurableObject {
  async fetch(req){
    const db=this.ctx.storage, now=Date.now();
    const url=new URL(req.url);
    if(url.host==="internal" && url.pathname==="/myket")return verifyPurchase(db,req,this.env);
    if(url.host==="internal")return control(db,req,url.pathname);
    const until=await db.get("until");
    if(req.method==="POST"){
      if(until && url.pathname!=="/public") return bad(409);
      if(until && now<until){
        const next=await req.json();
        if(JSON.stringify(await db.get("policy"))!==JSON.stringify(next))await db.put("policy",next);
        return new Response("ok");
      }
      await db.put({until:now+7200000,policy:await req.json()});
      await db.setAlarm(now+45000);
      return new Response("ok");
    }
    if(!until || (now>=until && !this.ctx.getWebSockets().length)) return bad(404);
    const peers=this.ctx.getWebSockets().filter(s=>s.readyState===1);
    const key=req.headers.get("X-Resume");
    const old=key && peers.find(s=>s.deserializeAttachment().resume===key);
    if(old){peers.splice(peers.indexOf(old),1);old.close(1000,"replaced")}
    const policy=await db.get("policy")||{cap:8,chat:true,voice:true};
    if(peers.length>=policy.cap) return bad(409);
    const [client,socket]=Object.values(new WebSocketPair());
    const id=crypto.randomUUID();
    const used=new Set(peers.map(p=>p.deserializeAttachment().slot));
    let slot=0;
    while(used.has(slot))slot++;
    this.ctx.acceptWebSocket(socket);
    const resume=crypto.randomUUID();
    socket.serializeAttachment({id,slot,last:now,epoch:now,count:0,frame:null,resume,voice:policy.voice,chat:policy.chat});
    socket.send(JSON.stringify({hello:id,slot,resume}));
    for(const peer of peers){
      const a=peer.deserializeAttachment();
      if(a.frame && now-a.last<12000)socket.send(JSON.stringify(a.frame));
    }
    return new Response(null,{status:101,webSocket:client});
  }
  lobby(){
    const roster=this.ctx.getWebSockets().map(s=>s.deserializeAttachment()).filter(a=>a.v5);
    const now=Date.now();
    const table=roster.map(a=>[a.slot,a.team,a.score,a.cash,a.car,a.sale,a.mode,Math.max(0,Math.ceil((a.end-now)/1000)),a.driven]);
    for(const s of this.ctx.getWebSockets())if(s.readyState===1 && s.deserializeAttachment().v5)try{s.send(JSON.stringify({table}))}catch{};
  }
  command(ws,a,p,now){
    if(now-(a.action||0)<250)return;
    a.action=now;
    if(!a.v5){
      if(p.op!=="lobby")return;
      Object.assign(a,{v5:true,team:0,score:0,cash:100,car:[...cars][a.slot+2],sale:0,mode:"",end:0,driven:""});
    }
    const peers=this.ctx.getWebSockets().filter(s=>s.deserializeAttachment().v5);
    if(p.op==="team" && now>=a.end)a.team=(a.team+1)%3;
    if(p.op==="offer" && a.car && now>=a.end)a.sale=a.sale?0:50;
    if(p.op==="drive" && a.car && now>=a.end)a.driven=a.driven?"":a.car;
    if(p.op==="buy" && !a.reserve && a.cash>=50 && now>=a.end){
      const s=peers.find(s=>s.deserializeAttachment().slot===p.slot);
      const b=s?.deserializeAttachment();
      if(b?.sale===50 && b.car && now>=b.end){
        if(a.car)a.reserve=a.car;a.car=b.car;a.sale=0;a.driven="";a.cash-=50;b.car=b.reserve||"";b.reserve="";b.driven="";b.sale=0;b.cash+=50;
        s.serializeAttachment(b);
      }
    }
    if(["drag","drift"].includes(p.op) && peers.length>=2 && !peers.some(s=>s.deserializeAttachment().end>now)){
      for(const s of peers){
        const b=s===ws?a:s.deserializeAttachment();
        Object.assign(b,{mode:p.op,start:now+4000,end:now+34000,score:0,updated:0,origin:null,sale:0});
        s.serializeAttachment(b);
      }
    }
    ws.serializeAttachment(a);
    this.lobby();
  }
  score(a,p,now){
    if(!a.mode || a.done===a.end)return false;
    if(now<a.start){if(now-a.updated<900)return false;a.updated=now;return true}
    if(now>=a.end){a.done=a.end;return true}
    const [x,z,yaw]=p;
    if(!a.origin)a.origin=[x,z,yaw];
    const prev=a.frame?.p;
    if(prev){
      const dx=x-prev[0],dz=z-prev[1],dist=Math.hypot(dx,dz);
      const dt=Math.min(0.4,(now-a.last)/1000);
      if(dist>dt*100+1.5){a.done=a.end;a.score=0;return true}
      if(a.mode==="drag"){
        const [ox,oz,angle]=a.origin;
        const f=(x-ox)*Math.sin(angle)+(z-oz)*Math.cos(angle);
        const side=(x-ox)*Math.cos(angle)-(z-oz)*Math.sin(angle);
        if(Math.abs(side)<8)a.score=Math.max(a.score,Math.round(f));
      }else if(dist>dt*5 && Math.abs(dx*Math.cos(yaw)-dz*Math.sin(yaw))>dist*0.22){
        a.score+=Math.round(dist*10);
      }
    }
    if(now-a.updated<1000)return false;
    a.updated=now;return true;
  }
  webSocketMessage(ws,raw){
    const a=ws.deserializeAttachment(),now=Date.now();
    if(now-a.epoch>=1000){a.epoch=now;a.count=0}
    if(raw instanceof ArrayBuffer){
      if(!a.v5 || raw.byteLength!==3200 || ++a.count>48)return ws.close(1008,"voice");
      if(a.voice===false || now-(a.voiceAt||0)<100)return;
      a.voiceAt=now;ws.serializeAttachment(a);
      for(const peer of this.ctx.getWebSockets())if(peer!==ws && peer.readyState===1 && peer.deserializeAttachment().v5)try{peer.send(raw)}catch{};
      return;
    }
    if(++a.count>48 || typeof raw!=="string" || raw.length>220) return ws.close(1008,"limit");
    let p;
    try{p=JSON.parse(raw)}catch{return ws.close(1008,"json")}
    if(p?.ping===1){
      if(now-(a.ping||0)<2000)return;
      a.last=a.ping=now;ws.serializeAttachment(a);ws.send(JSON.stringify({pong:1,at:now}));return;
    }
    if(typeof p?.op==="string")return this.command(ws,a,p,now);
    if(typeof p?.chat==="string"){
      const chat=p.chat.replace(/[\u0000-\u001f\u007f-\u009f\u202a-\u202e\u2066-\u2069]/g,"").trim();
      if(a.chat===false || !chat || chat.length>96 || now-(a.chatAt||0)<1000)return;
      a.last=a.chatAt=now;
      ws.serializeAttachment(a);
      const msg={slot:a.slot,chat};
      ws.send(JSON.stringify(msg));
      this.broadcast(ws,msg);
      return;
    }
    let at=now;
    if(Array.isArray(p?.p)){
      if(!Number.isSafeInteger(p.at))return ws.close(1008,"timestamp");
      if(p.at<now-650 || p.at<=(a.stamp||0)){ws.serializeAttachment(a);return}
      at=Math.min(now,p.at);a.stamp=at;p=p.p;
    }
    if(!Array.isArray(p)||p.length!==6)return ws.close(1008,"shape");
    const [x,z,yaw,speed,car,color]=p;
    if(![x,z,yaw,speed].every(Number.isFinite)||Math.abs(x)>9400||Math.abs(z)>9400||Math.abs(yaw)>6.29||Math.abs(speed)>160||!cars.has(car)||!Number.isInteger(color)||color<0||color>16777215)return ws.close(1008,"range");
    const stopping=Math.abs(speed)<.15 && Math.abs(a.frame?.p[3]||0)>=.15;
    if(!stopping && now-(a.moved||0)<26){ws.serializeAttachment(a);return}
    a.moved=now;
    const changed=a.v5 && this.score(a,p,now);
    a.last=now;a.frame={id:a.id,p,at};ws.serializeAttachment(a);
    this.broadcast(ws,a.frame);
    if(changed)this.lobby();
  }
  broadcast(ws,data){
    const msg=JSON.stringify(data);
    for(const peer of this.ctx.getWebSockets())if(peer!==ws)try{peer.send(msg)}catch{peer.close(1011)}
  }
  webSocketClose(ws){this.broadcast(ws,{left:ws.deserializeAttachment().id});ws.close(1000);this.lobby()}
  webSocketError(ws){ws.close(1011)}
  async alarm(){
    const db=this.ctx.storage,now=Date.now(),until=await db.get("until");
    const peers=this.ctx.getWebSockets().filter(s=>s.readyState===1);
    if(peers.some(s=>now-s.deserializeAttachment().last<60000) && until && until-now<3600000){
      await db.put("until",now+7200000);
      await db.delete("emptySince");
      await db.setAlarm(now+30000);
      return;
    }
    if(!peers.length && until && now<until){
      const idle=await db.get("emptySince");
      if(!idle)await db.put("emptySince",now);
      if(!idle || now-idle<120000){await db.setAlarm(now+30000);return}
    }else if(peers.length && await db.get("emptySince"))await db.delete("emptySince");
    if(!peers.length||!until||now>=until){
      for(const peer of peers)peer.close(1000,"expired");
      await db.deleteAll();return;
    }
    for(const peer of peers)if(now-peer.deserializeAttachment().last>60000)peer.close(1001,"idle");
    await db.setAlarm(now+30000);
  }
}
