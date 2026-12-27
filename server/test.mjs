import {Miniflare,Response} from 'miniflare';
import WebSocket from 'ws';
import assert from 'node:assert/strict';
import {once} from 'node:events';
import {createHash,randomUUID} from 'node:crypto';
import fs from 'node:fs';
const hash=s=>createHash('sha256').update(s).digest('hex')
const admin=randomUUID()
const mf=new Miniflare({modules:true,bindings:{ADMIN_HASH:hash(admin),MYKET_ACCESS:"test"},
outboundService:async req=>{
 const {tokenId}=await req.json()
 assert.equal(req.headers.get("X-Access-Token"),"test")
 assert.equal(req.url,"https://developer.myket.ir/api/partners/applications/ir.makoos.game/purchases/products/makoos_coins_80/verify")
 return Response.json({purchaseState:tokenId==="invalid"?1:0,consumptionState:tokenId==="used"?1:0,developerPayload:payload})
},script:fs.readFileSync('./worker.mjs','utf8'),compatibilityDate:'2025-09-01',durableObjects:{ROOM:{className:'Street',useSQLite:true}},ratelimits:{LIMIT:{namespace_id:'97342',simple:{limit:30,period:60}}}});
const sockets=[];let payload;
try{
const url=String(await mf.ready)+'rooms';
const host=String(await mf.ready)
const plaza=new WebSocket(host.replace("http","ws")+"rooms/PUBLIC0001");sockets.push(plaza);assert(JSON.parse((await once(plaza,"message"))[0]).hello);plaza.close();console.log("PASS public join")
const player=randomUUID(),id=hash(player).slice(0,16).toUpperCase()
const manage=(data,key=admin)=>fetch(host+'manage',{method:'POST',headers:{'Content-Type':'application/json',Authorization:'Bearer '+key},body:JSON.stringify(data)})
const balance=async()=> (await (await fetch(host+'wallet',{headers:{Authorization:'Bearer '+player}})).json()).total
assert.equal((await manage({},player)).status,403)
const offers=async()=>await (await fetch(host+'promotions')).json()
const save=(revision,links,key=admin)=>manage({action:'promotions',revision,links},key)
const first={title:"آیروان",url:"https://myket.ir/app/irovan.ir"}
assert.equal((await offers()).links[0].id,'irovan.ir')
assert.equal((await save(0,[],player)).status,403)
assert.equal((await save(0,[{...first,url:'https://other.invalid/app/irovan.ir'}])).status,400)
assert.equal((await save(0,[first,first])).status,400)
assert.equal((await save(0,[first,{title:"دوم",url:"ir.MotoRush"}])).status,200)
assert.equal((await offers()).links.length,2)
assert.equal((await save(0,[])).status,409)
assert.equal((await save(1,[])).status,200)
assert.deepEqual(await offers(),{links:[]})
console.log("PASS managed promotions, validation, authorization, stale edit and empty list")
assert.equal(await balance(),0)
payload=id+"-"+randomUUID()
const verify=(token,sku="makoos_coins_80",key=player)=>fetch(host+"myket",{method:"POST",headers:{Authorization:"Bearer "+key},body:JSON.stringify({token,sku,payload})})
assert.equal((await verify("invalid")).status,403)
assert.equal((await verify("used")).status,403)
assert.equal((await verify("test","fake")).status,400)
const result=await Promise.all([verify("valid"),verify("valid")])
for(const res of result)assert.equal((await res.json()).coins,80)
assert.equal((await verify("valid","makoos_coins_2000")).status,409)
assert.equal((await verify("valid","makoos_coins_80",randomUUID())).status,400)
assert.equal((await (await manage({})).json()).sales.length,1)
console.log("PASS mock Myket verification, replay, account binding, rejected payments")
const gift={action:'gift',id,amount:38,op:randomUUID()}
assert.equal((await manage({...gift,amount:-1})).status,400)
await Promise.all([manage(gift),manage(gift),manage({...gift,op:randomUUID()})])
assert.equal(await balance(),76)
assert.equal((await (await manage({})).json()).history.length,2)
const policy={action:"policy",cap:2,chat:false,voice:false,notice:"سلام"}
assert.equal((await manage({...policy,cap:9})).status,400)
assert.equal((await (await manage(policy)).json()).policy.cap,2)
assert.equal((await (await fetch(host+'wallet',{headers:{Authorization:'Bearer '+player}})).json()).notice,"سلام")
const limited=await (await fetch(url,{method:"POST"})).json()
const join=async()=>{const s=new WebSocket(url.replace("http","ws")+"/"+limited.code);sockets.push(s);await once(s,"message");return s}
const x=await join(),y=await join()
await assert.rejects(join(),/409/)
await manage({...policy,cap:8,chat:true,voice:true,notice:""})
x.send(JSON.stringify({chat:"no"}))
const receipt=once(y,"message")
x.send(JSON.stringify([1,1,0,9,"samand",1]))
assert.equal(JSON.parse((await receipt)[0]).p[3],9)
const stop=once(y,"message")
x.send(JSON.stringify([1,1,0,0,"samand",1]))
assert.equal(JSON.parse((await stop)[0]).p[3],0)
console.log("PASS policy, cap, chat, announcement, priority stop")
await manage({action:'rooms',paused:true})
assert.equal((await fetch(url,{method:'POST'})).status,503)
await manage({action:'rooms',paused:false})
console.log('PASS operator login, atomic grant, replay, history, room switch')
const {code}=await (await fetch(url,{method:'POST'})).json();
assert.match(code,/^[A-F0-9]{10}$/);
const connect=async()=>{let w=new WebSocket(url.replace('http','ws')+'/'+code);sockets.push(w);let [msg]=await once(w,'message');assert(JSON.parse(msg).hello);return w};
const a=await connect(),b=await connect();
const p=[2,-65,0.12,12,"samand",123456];
let incoming=once(b,'message');a.send(JSON.stringify(p));assert.deepEqual(JSON.parse((await incoming)[0]).p,p);
incoming=once(b,'message');a.send(JSON.stringify({chat:"سلام\n"}));
assert.deepEqual(JSON.parse((await incoming)[0]),{chat:"سلام",slot:0});
incoming=once(b,'message');a.send(JSON.stringify({chat:"spam"}));await new Promise(r=>setTimeout(r,80));a.send(JSON.stringify(p));
assert.deepEqual(JSON.parse((await incoming)[0]).p,p);
console.log("PASS chat and rate control")
let pong=once(a,'message');a.send('{"ping":1}');assert.equal(JSON.parse((await pong)[0]).pong,1);
for(const model of ['gallardo','r8_v10','paykan_deluxe','atlas_4x4','samand_soren']){
 await new Promise(r=>setTimeout(r,90))
 const update=[8100,-6900,-1.7,-8,model,1234]
 const rx=once(b,'message');a.send(JSON.stringify(update));assert.deepEqual(JSON.parse((await rx)[0]).p,update)
}
console.log("PASS heartbeat and country-scale travel")
const wait=ms=>new Promise(r=>setTimeout(r,ms))
async function command(w,op,slot){
  await wait(320)
  const got=once(a,"message")
  w.send(JSON.stringify({op,slot}))
  return JSON.parse((await got)[0]).table
}
await command(a,"lobby")
const list=await command(b,"lobby")
const buyer=list.find(x=>x[0]===1)
assert.equal(list.length,2)
await command(a,"offer")
const deal=await command(b,"buy",0)
assert.equal(deal.find(x=>x[0]===1)[3],50)
assert.equal(deal.find(x=>x[0]===0)[3],150)
assert.equal((await command(b,"team")).find(x=>x[0]===1)[1],1)
assert.equal((await command(a,"drag"))[0][6],"drag")
const binary=once(b,"message")
a.send(new Uint8Array(3200))
assert.equal((await binary)[0].length,3200)
console.log("PASS room economy, team, challenge, binary relay")
for(let i=2;i<8;i++)await connect();
await assert.rejects(connect(),/409/);
let closed=once(a,'close');a.send('[]');assert.equal((await closed)[0],1008);
await new Promise(r=>setTimeout(r,200));await connect();
console.log('PASS create, join, relay, capacity, malformed data, reconnect')
}finally{for(let w of sockets)w.terminate();await mf.dispose()}
