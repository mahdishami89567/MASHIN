import { DurableObject } from "cloudflare:workers";
const cars = new Set("pride_131 pride_111 peykan_classic nissan_blue peugeot_206 peugeot_405 peugeot_pars dena_plus_turbo tara_v4 drift_coupe_rwd suv_alborz super_azar peugeot_207 samand tiba quick shahin".split(" "));
const bad = status => new Response(null,{status});
export default {
  async fetch(req,env) {
    const path=new URL(req.url).pathname;
    if(path==="/health") return Response.json({version:1});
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
    const peers=this.ctx.getWebSockets();
    if(peers.length>=8) return bad(409);
    const [client,socket]=Object.values(new WebSocketPair());
    const id=crypto.randomUUID();
    const used=new Set(peers.map(p=>p.deserializeAttachment().slot));
    let slot=0;
    while(used.has(slot))slot++;
    this.ctx.acceptWebSocket(socket);
    socket.serializeAttachment({id,slot,last:now,epoch:now,count:0,frame:null});
    socket.send(JSON.stringify({hello:id,slot}));
    for(const peer of peers){
      const a=peer.deserializeAttachment();
      if(a.frame)socket.send(JSON.stringify(a.frame));
    }
    return new Response(null,{status:101,webSocket:client});
  }
  webSocketMessage(ws,raw){
    const a=ws.deserializeAttachment(),now=Date.now();
    if(now-a.epoch>=1000){a.epoch=now;a.count=0}
    if(++a.count>16 || typeof raw!=="string" || raw.length>220) return ws.close(1008,"limit");
    let p;
    try{p=JSON.parse(raw)}catch{return ws.close(1008,"json")}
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
    if(![x,z,yaw,speed].every(Number.isFinite)||Math.abs(x)>565||Math.abs(z)>565||Math.abs(yaw)>6.29||Math.abs(speed)>160||!cars.has(car)||!Number.isInteger(color)||color<0||color>16777215)return ws.close(1008,"range");
    a.last=now;a.frame={id:a.id,p};ws.serializeAttachment(a);
    this.broadcast(ws,a.frame);
  }
  broadcast(ws,data){
    const msg=JSON.stringify(data);
    for(const peer of this.ctx.getWebSockets())if(peer!==ws)try{peer.send(msg)}catch{peer.close(1011)}
  }
  webSocketClose(ws){this.broadcast(ws,{left:ws.deserializeAttachment().id});ws.close(1000)}
  webSocketError(ws){ws.close(1011)}
  async alarm(){
    const db=this.ctx.storage,now=Date.now(),until=await db.get("until");
    const peers=this.ctx.getWebSockets();
    if(!peers.length||!until||now>=until){
      for(const peer of peers)peer.close(1000,"expired");
      await db.deleteAll();return;
    }
    for(const peer of peers)if(now-peer.deserializeAttachment().last>30000)peer.close(1001,"idle");
    await db.setAlarm(now+30000);
  }
}
