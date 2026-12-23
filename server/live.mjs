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
clearTimeout(timer)
