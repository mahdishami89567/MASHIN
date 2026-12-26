package com.example

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.example.data.CarCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class Peer(val x:Float,val z:Float,val yaw:Float,val speed:Float,val model:String,val color:Int,val time:Long,val oldX:Float=x,val oldZ:Float=z,val oldYaw:Float=yaw,val travel:Float=0f,val gap:Long=100L,val lag:Long=0L)
data class LinkState(val code:String="",val message:String="",val online:Boolean=false,val busy:Boolean=false,val count:Int=0,val ping:Int=0)
data class Driver(val slot:Int,val team:Int,val score:Int,val credit:Int,val car:String,val price:Int,val mode:String,val seconds:Int,val driven:String)
class StreetRoom {
    val radio=Radio()
    val table=MutableStateFlow(emptyList<Driver>())
    fun command(op:String,target:Int=-1){socket?.send(JSONObject().put("op",op).put("slot",target).toString())}
    fun talk(){socket?.let{radio.transmit(it)}}

    private val http by lazy { OkHttpClient.Builder().pingInterval(10,TimeUnit.SECONDS).build() }
    private val main=Handler(Looper.getMainLooper())
    val state=MutableStateFlow(LinkState())
    @Volatile var peers=emptyMap<String,Peer>()
        private set
    @Volatile private var socket:WebSocket?=null
    @Volatile private var generation=0
    private var pending:Call?=null
    @Volatile private var clockOffset=0L
    private var last=0L
    @Volatile var slot=0
    var host="nabzekhiaban-rooms.sititehran73.workers.dev"
    val messages=MutableStateFlow(emptyList<String>())
    private var chatTime=0L
    fun chat(text:String):Boolean {
        val now=SystemClock.elapsedRealtime()
        if(!state.value.online || text.isBlank() || now-chatTime<1100L)return false
        val sent=socket?.send(JSONObject().put("chat",text.trim().take(96)).toString())==true
        if(sent)chatTime=now
        return sent
    }
    fun leave(){
        radio.stop();table.value=emptyList()
        messages.value=emptyList()
        generation++
        pending?.cancel()
        socket?.close(1000,"leave")
        socket=null
        synchronized(this@StreetRoom){peers=emptyMap()}
        state.value=LinkState()
    }
    fun join(code:String,ready:()->Unit){
        leave()
        if(!host.matches(Regex("[a-z0-9-]+[.][a-z0-9-]+[.]workers[.]dev"))){
            state.value=LinkState(message="نشانی سرور وارد نشده است")
            return
        }
        val gen=generation
        state.value=LinkState(code,"در حال اتصال…",busy=true)
        var started=false
        var retries=0
        var token=""
        lateinit var connect:(String)->Unit
        fun fail(c:String,status:Int){
            if(gen!=generation)return
            val previous=socket
            socket=null
            previous?.cancel()
            radio.stop()
            synchronized(this@StreetRoom){peers=emptyMap()}
            table.value=emptyList()
            if(started && status !in listOf(404,1008) && retries<24){
                val delay=if(status==429)15000L else minOf(8000L,500L shl minOf(4,retries))
                retries++
                state.value=LinkState(c,"اتصال دوباره • $retries",busy=true)
                main.postDelayed({if(gen==generation && socket==null)connect(c)},delay)
                return
            }
            leave()
            state.value=LinkState(c,when(status){409->"اتاق پر است";404->"اتاق پیدا نشد";429->"کمی صبر کنید";else->"ارتباط قطع شد"})
        }
        connect=fun(c:String){
            if(gen!=generation)return
            if(!c.matches(Regex("(?:[A-F0-9]{10}|PUBLIC000[1-4])"))){fail("",404);return}
            state.value=LinkState(c,"در حال اتصال…",busy=true)
            val request=Request.Builder().url("wss://$host/rooms/$c")
            if(token.isNotBlank())request.header("X-Resume",token)
            clockOffset=0L
            var best=Long.MAX_VALUE
            var pingAt=0L

            val attempt=http.newWebSocket(request.build(),object:WebSocketListener(){
                override fun onMessage(ws:WebSocket,bytes:okio.ByteString){
                    if(ws===socket && bytes.size==3200)radio.receive(bytes.toByteArray())
                }
                override fun onMessage(ws:WebSocket,text:String){
                    if(text.length>2048)return
                    val obj=runCatching{JSONObject(text)}.getOrNull()?:return
                    val received=SystemClock.elapsedRealtime()
                    // Publish a single immutable pose map from the socket reader. Slow UI frames
                    // must not accumulate a backlog of movement messages on the main looper.
                    if(obj.has("p") || obj.has("left")){
                        synchronized(this@StreetRoom){
                            if(gen!=generation || ws!==socket)return
                            val count=peers.size
                            if(obj.has("left"))peers=peers-obj.optString("left")
                            else runCatching {
                            val frame=obj
                            val p=frame.getJSONArray("p")
                            val id=obj.getString("id")
                            val x=p.getDouble(0).toFloat();val z=p.getDouble(1).toFloat()
                            val yaw=p.getDouble(2).toFloat();val speed=p.getDouble(3).toFloat()
                            val now=SystemClock.elapsedRealtime()
                            val delay=if(clockOffset!=0L && frame.has("at"))now+clockOffset-frame.getLong("at") else now-received
                            if(delay>450L)return@runCatching
                            val prev=peers[id]?.takeIf{now-it.time<700 && kotlin.math.hypot(x-it.x,z-it.z)<55f}
                            val gap=(now-(prev?.time?:now)).coerceIn(26L,220L)
                            val travel=(prev?.travel?:0f)+speed*gap*.001f
                            if(id in peers||peers.size<7)peers=peers+(id to Peer(x,z,yaw,speed,CarCatalog.byId(p.getString(4)).id,p.getInt(5),now,prev?.x?:x,prev?.z?:z,prev?.yaw?:yaw,travel,gap,delay.coerceIn(0L,210L)))
                            }
                            if(count!=peers.size)main.post{
                                if(ws===socket)state.value=state.value.copy(count=peers.size+1)
                            }
                        }
                        return
                    }
                    main.post {
                        if(gen!=generation || ws!==socket)return@post
                        if(obj.has("pong")){
                            val rtt=received-pingAt
                            if(rtt in 0L..5000L && obj.has("at")){
                                if(rtt<=best || kotlin.math.abs(obj.getLong("at")-received+rtt/2-clockOffset)>500L){
                                    best=rtt+5
                                    clockOffset=obj.getLong("at")-received+rtt/2
                                }
                                state.value=state.value.copy(ping=rtt.toInt())
                            }
                            return@post
                        }
                        if(obj.has("table")){
                            val rows=obj.optJSONArray("table")?:return@post
                            table.value=(0 until minOf(8,rows.length())).mapNotNull{
                                val a=rows.optJSONArray(it)?:return@mapNotNull null
                                Driver(a.optInt(0),a.optInt(1),a.optInt(2),a.optInt(3),a.optString(4),a.optInt(5),a.optString(6),a.optInt(7),a.optString(8))
                            }.sortedByDescending{it.score}
                        }else if(obj.has("chat")){
                            val sender=obj.optInt("slot",-1)
                            val name=if(sender==slot)"من" else "راننده "+(sender+1)
                            messages.value=(messages.value+("$name  •  "+obj.optString("chat").take(96))).takeLast(30)
                        }else if(obj.has("hello")&&!state.value.online){
                            slot=obj.optInt("slot",0).coerceIn(0,7)
                            state.value=LinkState(c,"متصل",true,false,1)
                            command("lobby")
                            retries=0
                            token=obj.optString("resume","")
                            if(!started){started=true;ready()}
                            fun heartbeat(){
                                if(gen!=generation || socket!==ws)return
                                pingAt=SystemClock.elapsedRealtime()
                                if(!ws.send("""{"ping":1}""")){fail(c,0);return}
                                main.postDelayed({heartbeat()},4000)
                            }
                            heartbeat()
                        }
                        if(state.value.count!=1+peers.size)state.value=state.value.copy(count=1+peers.size)
                    }
                }
                override fun onFailure(ws:WebSocket,t:Throwable,response:Response?){main.post{if(socket===ws)fail(c,response?.code?:0)}}
                override fun onClosing(ws:WebSocket,code:Int,reason:String){ws.close(1000,null);main.post{if(socket===ws)fail(c,code)}}
            })
            socket=attempt
            main.postDelayed({if(gen==generation && socket===attempt && !state.value.online)fail(c,0)},15000)
        }
        if(code.isNotBlank()){connect(code);return}
        pending=http.newCall(Request.Builder().url("https://$host/rooms").post(FormBody.Builder().build()).build())
        pending!!.enqueue(object:Callback{
            override fun onFailure(call:Call,e:java.io.IOException){main.post{fail("",0)}}
            override fun onResponse(call:Call,response:Response){
                response.use{
                    val c=runCatching{JSONObject(it.body!!.string()).getString("code")}.getOrNull()
                    main.post{if(c==null)fail("",response.code) else connect(c)}
                }
            }
        })
    }
    private var parked=false
    private var sentX=0f
    private var sentZ=0f
    fun send(x:Float,z:Float,yaw:Float,speed:Float,model:String,color:Int){
        val ws=socket?:return
        val now=SystemClock.elapsedRealtime()
        val stopped=kotlin.math.abs(speed)<.15f
        val interval=if(stopped && parked && x==sentX && z==sentZ)280L else if(stopped&&!parked)0L else 33L
        if(!state.value.online||now-last<interval||ws.queueSize()>512)return
        parked=stopped;sentX=x;sentZ=z
        if(!x.isFinite()||!z.isFinite()||!yaw.isFinite()||!speed.isFinite())return
        last=now
        val p=JSONArray().put(x.toDouble()).put(z.toDouble()).put(yaw.toDouble()%6.283185307).put(speed.coerceIn(-155f,155f).toDouble()).put(model).put(color and 0xffffff)
        val offset=clockOffset
        if(offset==0L)ws.send(p.toString())
        else ws.send(JSONObject().put("p",p).put("at",now+offset).toString())
    }
}
