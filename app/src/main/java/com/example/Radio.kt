package com.example

import android.media.*
import kotlinx.coroutines.flow.MutableStateFlow
import okio.ByteString.Companion.toByteString
import java.util.concurrent.ArrayBlockingQueue

class Radio {
    val speaking=MutableStateFlow(false)
    val listening=MutableStateFlow(false)
    private val queue=ArrayBlockingQueue<ByteArray>(3)
    @Volatile private var epoch=0
    fun receive(bytes:ByteArray){ if(listening.value && bytes.size==3200)queue.offer(bytes) }
    fun stop(){epoch++;listening.value=false;speaking.value=false;queue.clear()}
    fun listen(){
        if(listening.value){stop();return}
        val token=epoch
        listening.value=true
        kotlin.concurrent.thread(isDaemon=true){
            runCatching{
                val channel=AudioFormat.CHANNEL_OUT_MONO
                val pcm=AudioFormat.ENCODING_PCM_16BIT
                val player=AudioTrack(AudioManager.STREAM_MUSIC,8000,channel,pcm,maxOf(6400,AudioTrack.getMinBufferSize(8000,channel,pcm)),AudioTrack.MODE_STREAM)
                try{
                    player.play()
                    while(epoch==token && listening.value){
                        val packet=queue.poll(300,java.util.concurrent.TimeUnit.MILLISECONDS)?:continue
                        if(epoch==token && !speaking.value)player.write(packet,0,packet.size)
                    }
                }finally{player.release()}
            }
            if(epoch==token)listening.value=false
        }
    }
    @android.annotation.SuppressLint("MissingPermission")
    fun transmit(ws:okhttp3.WebSocket){
        if(speaking.value){speaking.value=false;return}
        val token=epoch
        speaking.value=true
        kotlin.concurrent.thread(isDaemon=true){
            runCatching{
                val channel=AudioFormat.CHANNEL_IN_MONO
                val pcm=AudioFormat.ENCODING_PCM_16BIT
                val rec=AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION,8000,channel,pcm,maxOf(6400,AudioRecord.getMinBufferSize(8000,channel,pcm)))
                try{
                    rec.startRecording()
                    val block=ByteArray(3200)
                    for(i in 1..25){
                        if(token!=epoch || !speaking.value || rec.read(block,0,3200)!=3200)break
                        if(token==epoch && speaking.value && ws.queueSize()<6400)ws.send(block.toByteString())
                    }
                }finally{rec.release()}
            }
            if(token==epoch)speaking.value=false
        }
    }
}
