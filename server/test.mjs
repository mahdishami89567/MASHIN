import {Miniflare} from 'miniflare';
import WebSocket from 'ws';
import assert from 'node:assert/strict';
import {once} from 'node:events';
import fs from 'node:fs';
const mf=new Miniflare({modules:true,script:fs.readFileSync('./worker.mjs','utf8'),compatibilityDate:'2025-09-01',durableObjects:{ROOM:{className:'Street',useSQLite:true}},ratelimits:{LIMIT:{namespace_id:'97342',simple:{limit:30,period:60}}}});
const sockets=[];
try{
const url=String(await mf.ready)+'rooms';
const {code}=await (await fetch(url,{method:'POST'})).json();
assert.match(code,/^[A-F0-9]{10}$/);
const connect=async()=>{let w=new WebSocket(url.replace('http','ws')+'/'+code);sockets.push(w);let [msg]=await once(w,'message');assert(JSON.parse(msg).hello);return w};
const a=await connect(),b=await connect();
const p=[2,-65,0.12,12,"samand",123456];
let incoming=once(b,'message');a.send(JSON.stringify(p));assert.deepEqual(JSON.parse((await incoming)[0]).p,p);
incoming=once(b,'message');a.send(JSON.stringify({chat:"سلام\n"}));
assert.deepEqual(JSON.parse((await incoming)[0]),{chat:"سلام",slot:0});
incoming=once(b,'message');a.send(JSON.stringify({chat:"spam"}));a.send(JSON.stringify(p));
assert.deepEqual(JSON.parse((await incoming)[0]).p,p);
console.log("PASS chat and rate control")
for(let i=2;i<8;i++)await connect();
await assert.rejects(connect(),/409/);
let closed=once(a,'close');a.send('[]');assert.equal((await closed)[0],1008);
await new Promise(r=>setTimeout(r,200));await connect();
console.log('PASS create, join, relay, capacity, malformed data, reconnect')
}finally{for(let w of sockets)w.terminate();await mf.dispose()}
