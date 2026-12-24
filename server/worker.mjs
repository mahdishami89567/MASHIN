import { DurableObject } from "cloudflare:workers";
const cars = new Set("pride_131 pride_111 peykan_classic nissan_blue peugeot_206 peugeot_405 peugeot_pars dena_plus_turbo tara_v4 drift_coupe_rwd suv_alborz super_azar peugeot_207 samand tiba quick shahin r8_v10 gallardo paykan_deluxe atlas_4x4 samand_soren".split(" "));
const bad = status => new Response(null,{status});
export default {
  async fetch(req,env) {
    const path=new URL(req.url).pathname;
    if(path==="/health") return Response.json({version:2});
    const create=path==="/rooms" && req.method==="POST";
    if(!create && (!/^\/rooms\/[A-F0-9]{10}$/.test(path) || req.headers.get("Upgrade")?.toLowerCase()!=="websocket")) return bad(404);
    const ip=req.headers.get("CF-Connecting-IP") || "unknown";
    if(!(await env.LIMIT.limit({key:ip})).success) return bad(429);
    const code=create?crypto.randomUUID().slice(0,8).toUpperCase()+crypto.randomUUID().slice(0,2).toUpperCase():path.slice(7);
    const room=env.ROOM.get(env.ROOM.idFromName(code));
    if(create){
      const res=await room.fetch("https://room/create",{method:"POST"});
      return res.ok?Response.json({code},{headers:{"Cache-Control":"no-store"}}):res;
    }
    return room.fetch(req);
  }
};
export class Street extends DurableObject {
  async fetch(req){
    const db=this.ctx.storage, now=Date.now();
    const until=await db.get("until");
    if(req.method==="POST"){
      if(until) return bad(409);
      await db.put("until",now+7200000);
      await db.setAlarm(now+45000);
      return new Response("ok");
    }
    if(!until || now>=until) return bad(404);
    const peers=this.ctx.getWebSockets().filter(s=>s.readyState===1);
    const key=req.headers.get("X-Resume");
    const old=key && peers.find(s=>s.deserializeAttachment().resume===key);
    if(old){peers.splice(peers.indexOf(old),1);old.close(1000,"replaced")}
    if(peers.length>=8) return bad(409);
    const [client,socket]=Object.values(new WebSocketPair());
    const id=crypto.randomUUID();
    const used=new Set(peers.map(p=>p.deserializeAttachment().slot));
    let slot=0;
    while(used.has(slot))slot++;
    this.ctx.acceptWebSocket(socket);
    const resume=crypto.randomUUID();
    socket.serializeAttachment({id,slot,last:now,epoch:now,count:0,frame:null,resume});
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
      if(now-(a.voiceAt||0)<100)return;
      a.voiceAt=now;ws.serializeAttachment(a);
      for(const peer of this.ctx.getWebSockets())if(peer!==ws && peer.readyState===1 && peer.deserializeAttachment().v5)try{peer.send(raw)}catch{};
      return;
    }
    if(++a.count>48 || typeof raw!=="string" || raw.length>220) return ws.close(1008,"limit");
    let p;
    try{p=JSON.parse(raw)}catch{return ws.close(1008,"json")}
    if(p?.ping===1){
      if(now-(a.ping||0)<2000)return;
      a.last=a.ping=now;ws.serializeAttachment(a);ws.send('{"pong":1}');return;
    }
    if(typeof p?.op==="string")return this.command(ws,a,p,now);
    if(typeof p?.chat==="string"){
      const chat=p.chat.replace(/[\u0000-\u001f\u007f-\u009f\u202a-\u202e\u2066-\u2069]/g,"").trim();
      if(!chat || chat.length>96 || now-(a.chatAt||0)<1000)return;
      a.last=a.chatAt=now;
      ws.serializeAttachment(a);
      const msg={slot:a.slot,chat};
      ws.send(JSON.stringify(msg));
      this.broadcast(ws,msg);
      return;
    }
    if(!Array.isArray(p)||p.length!==6)return ws.close(1008,"shape");
    const [x,z,yaw,speed,car,color]=p;
    if(![x,z,yaw,speed].every(Number.isFinite)||Math.abs(x)>9400||Math.abs(z)>9400||Math.abs(yaw)>6.29||Math.abs(speed)>160||!cars.has(car)||!Number.isInteger(color)||color<0||color>16777215)return ws.close(1008,"range");
    if(now-(a.moved||0)<40){ws.serializeAttachment(a);return}
    a.moved=now;
    const changed=a.v5 && this.score(a,p,now);
    a.last=now;a.frame={id:a.id,p};ws.serializeAttachment(a);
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
