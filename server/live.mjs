import assert from 'node:assert/strict'
import {once} from 'node:events'
const timer=setTimeout(()=>{throw Error("WebSocket timeout")},45000)
const url='https://nabzekhiaban-rooms.sititehran73.workers.dev/rooms'
const response=await fetch(url,{method:'POST'})
assert.equal(response.status,200)
const {code}=await response.json()
async function read(w){
  const [event]=await once(w,'message')
  return JSON.parse(event.data)
}
async function open(){
  const w=new WebSocket(url.replace('https','wss')+'/'+code)
  w.addEventListener('error',e=>{throw Error(e.message)})
  const {hello,slot}=await read(w)
  assert(hello)
  w.slot=slot
  return w
}
const a=await open(),b=await open()
assert.notEqual(a.slot,b.slot)
async function sync(a,b,x){
  const p=[x,30.5,1.44,15,'shahin',0x234567]
  const promise=read(b)
  a.send(JSON.stringify(p))
  assert.deepEqual((await promise).p,p)
}
await sync(a,b,1)
await sync(b,a,2)
await new Promise(r=>setTimeout(r,150))
const frame=[8100,-6900,1.3,25,"gallardo",0x334455]
const far=read(a)
b.send(JSON.stringify(frame))
assert.deepEqual((await far).p,frame)
const stopping=read(a)
const mark=performance.now()
b.send(JSON.stringify([8100,-6900,1.3,0,"gallardo",0x334455]))
assert.equal((await stopping).p[3],0)
console.log("PASS stop relay ms:", Math.round(performance.now()-mark))
const pong=read(b)
b.send(JSON.stringify({ping:1}))
const pulse=await pong
assert.equal(pulse.pong,1)
assert(Number.isSafeInteger(pulse.at))
const stop=[8101,-6900,1.3,0,"pars_turbo",0x334455]
await new Promise(r=>setTimeout(r,90))
const received=read(a)
b.send(JSON.stringify({at:pulse.at-3000,p:frame}))
b.send(JSON.stringify({at:pulse.at,p:stop}))
const current=await received
assert.deepEqual(current.p,stop)
assert.equal(current.at,pulse.at)
console.log("PASS outdated sample dropped and stopped car delivered")
console.log("PASS intercity and heartbeat")
console.log('PASS two-way state')
const echo=read(a),chat=read(b)
a.send(JSON.stringify({chat:"سلام"}))
assert.deepEqual(await chat,{slot:a.slot,chat:"سلام"})
assert.deepEqual(await echo,{slot:a.slot,chat:"سلام"})
console.log("PASS chat")
const left=read(a)
b.close()
assert((await left).left)
const c=await open()
await sync(c,a,4)
console.log('PASS rejoin')
a.close()
c.close()
const response2=await fetch(url,{method:'POST'})
const key=(await response2.json()).code
async function extra(){
 const w=new WebSocket(url.replace('https','wss')+'/'+key)
 w.binaryType='arraybuffer'
 const {slot}=await read(w)
 w.slot=slot
 return w
}
const u=await extra(),v=await extra()
async function act(s,op,slot){
 await new Promise(r=>setTimeout(r,400))
 const reply=read(u)
 s.send(JSON.stringify({op,slot}))
 return (await reply).table
}
await act(u,'lobby')
assert.equal((await act(v,'lobby')).length,2)
await act(u,'offer')
assert.equal((await act(v,'buy',u.slot)).find(x=>x[0]===v.slot)[3],50)
assert.equal((await act(v,'team')).find(x=>x[0]===v.slot)[1],1)
const packet=once(u,'message')
v.send(new Uint8Array(3200))
assert.equal((await packet)[0].data.byteLength,3200)
assert.equal((await act(u,'drift'))[0][6],'drift')
console.log("PASS market, team, voice transport and drift start")
u.close();v.close()
const publicSocket=new WebSocket(url.replace('https','wss')+'/PUBLIC0004')
assert((await read(publicSocket)).hello);publicSocket.close();console.log('PASS public room')
clearTimeout(timer)
