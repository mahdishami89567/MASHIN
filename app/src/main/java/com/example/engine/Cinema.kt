package com.example.engine

import android.opengl.GLES20.*
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/** Context-local render targets. Bind the original framebuffer again before drawing the world. */
class Cinema(private val program:Int) {
    private fun uniform(name:String)=glGetUniformLocation(program,name)
    private val time=uniform("uClock")
    fun clock(t:Float)=glUniform1f(time,t)
    private val surface=uniform("uSurface")
    private val scale=uniform("uPixel")
    private val light=uniform("uSunVP")
    private val mirror=uniform("uMirror")
    private val shadows=uniform("uShadows")
    private val noise=uniform("uDetail")
    private val options=uniform("uFx")
    private val saved=FloatArray(16)
    private val view=FloatArray(16)
    private val proj=FloatArray(16)
    private val sun=FloatArray(16)
    private val original=IntArray(1)
    private var w=1
    private var h=1
    private val detail=texture(true)
    private val blurTex=texture()
    private var bw=0
    private var bh=0
    private var shadow:Target?=null
    private var reflection:Target?=null
    fun size(width:Int,height:Int){w=width;h=height}
    fun material(id:Int)=glUniform1f(surface,id.toFloat())
    private fun texture(tile:Boolean=false):Int{
        val ids=IntArray(1)
        glGenTextures(1,ids,0)
        glBindTexture(GL_TEXTURE_2D,ids[0])
        for(p in intArrayOf(GL_TEXTURE_WRAP_S,GL_TEXTURE_WRAP_T))
            glTexParameteri(GL_TEXTURE_2D,p,if(tile)GL_REPEAT else GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,if(tile)GL_LINEAR_MIPMAP_LINEAR else GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR)
        return ids[0]
    }

    // Periodic cellular cracks, tangent normal XY, aggregate and low frequency moisture.
    init {
        val n=256
        val rng=java.util.Random(8123)
        val grid=FloatArray(n*n){rng.nextFloat()}
        val height=FloatArray(n*n)
        val bytes=ByteBuffer.allocateDirect(n*n*4)
        fun at(x:Int,y:Int)=(y and 255)*n+(x and 255)
        fun cell(x:Int,y:Int)=((x and 7)+(y and 7)*8)*2
        for(y in 0 until n)for(x in 0 until n){
            val u=x/32f+.065f*sin(y*.09817477f)
            val v=y/32f+.08f*sin(x*.07363108f)
            var a=9f;var b=9f
            for(j in (y/32-1)..(y/32+1))for(i in (x/32-1)..(x/32+1)){
                val k=cell(i,j)
                val dx=u-i-grid[k];val dy=v-j-grid[k+1]
                val d=dx*dx+dy*dy
                if(d<a){b=a;a=d}else if(d<b)b=d
            }
            height[at(x,y)]=min(1f,(sqrt(b)-sqrt(a))*10f)+.13f*grid[at(x,y)]
        }
        fun sample(x:Int,y:Int,s:Int):Float{
            val i=x/s;val j=y/s;val m=n/s-1
            fun g(a:Int,b:Int)=grid[(a and m)+n*(b and m)]
            fun smooth(r:Int):Float{val t=(r%s).toFloat()/s;return t*t*(3-2*t)}
            val u=smooth(x);val v=smooth(y)
            return (g(i,j)*(1-u)+g(i+1,j)*u)*(1-v)+(g(i,j+1)*(1-u)+g(i+1,j+1)*u)*v
        }
        fun put(v:Float){bytes.put((v.coerceIn(0f,1f)*255).toInt().toByte())}
        for(y in 0 until n)for(x in 0 until n){
            put(.5f+.45f*(height[at(x-1,y)]-height[at(x+1,y)]))
            put(.5f+.45f*(height[at(x,y-1)]-height[at(x,y+1)]))
            put(grid[at(x,y)]*.74f+sample(x,y,4)*.26f)
            put(sample(x,y,64)*.54f+sample(x,y,32)*.26f+sample(x,y,16)*.13f+sample(x,y,4)*.07f)
        }
        bytes.rewind()
        glBindTexture(GL_TEXTURE_2D,detail)
        glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA,n,n,0,GL_RGBA,GL_UNSIGNED_BYTE,bytes)
        glGenerateMipmap(GL_TEXTURE_2D)
        Matrix.setIdentityM(sun,0)
    }
    private inner class Target(val side:Int,depthMap:Boolean){
        val tex=texture()
        val fb=IntArray(1)
        val ok:Boolean
        init{
            if(depthMap)for(p in intArrayOf(GL_TEXTURE_MAG_FILTER,GL_TEXTURE_MIN_FILTER))
                glTexParameteri(GL_TEXTURE_2D,p,GL_NEAREST)
            glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA,side,side,0,GL_RGBA,GL_UNSIGNED_BYTE,null)
            val rb=IntArray(1)
            glGenRenderbuffers(1,rb,0)
            glBindRenderbuffer(GL_RENDERBUFFER,rb[0])
            glRenderbufferStorage(GL_RENDERBUFFER,GL_DEPTH_COMPONENT16,side,side)
            glGenFramebuffers(1,fb,0)
            glBindFramebuffer(GL_FRAMEBUFFER,fb[0])
            glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,tex,0)
            glFramebufferRenderbuffer(GL_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_RENDERBUFFER,rb[0])
            ok=glCheckFramebufferStatus(GL_FRAMEBUFFER)==GL_FRAMEBUFFER_COMPLETE
            glBindRenderbuffer(GL_RENDERBUFFER,0)
        }
        fun begin(clear:Float){
            glBindFramebuffer(GL_FRAMEBUFFER,fb[0])
            glViewport(0,0,side,side)
            glClearColor(clear,clear,clear,clear)
            glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        }
    }
    private fun bind(loc:Int,slot:Int,id:Int){
        glActiveTexture(GL_TEXTURE0+slot)
        glBindTexture(GL_TEXTURE_2D,id)
        glUniform1i(loc,slot)
        glActiveTexture(GL_TEXTURE0)
    }
    fun reset(sunset:Boolean,quality:Boolean){
        material(0)
        glUniform2f(scale,1f/w,1f/h)
        bind(noise,2,detail);bind(mirror,3,detail);bind(shadows,4,detail)
        glUniform4f(options,if(sunset)1f else 0f,0f,0f,if(quality)1f else 0f)
    }
    fun passes(vp:FloatArray,x:Float,y:Float,z:Float,lx:Float,ly:Float,lz:Float,
               sunset:Boolean,wet:Boolean,cast:()->Unit,car:()->Unit){
        glGetIntegerv(GL_FRAMEBUFFER_BINDING,original,0)
        vp.copyInto(saved)
        if(sunset && shadow==null)shadow=Target(1024,true)
        if(wet && reflection==null)reflection=Target(512,false)
        val shade=sunset && shadow?.ok==true
        val reflect=wet && reflection?.ok==true
        glBindTexture(GL_TEXTURE_2D,detail)
        if(shade){
            shadow!!.begin(1f)
            Matrix.setLookAtM(view,0,x+lx*95,y+ly*95,z+lz*95,x,y,z,0f,1f,0f)
            Matrix.orthoM(proj,0,-44f,44f,-44f,44f,1f,195f)
            Matrix.multiplyMM(sun,0,proj,0,view,0)
            sun.copyInto(vp)
            material(-1)
            glDisable(GL_BLEND)
            glDisable(GL_CULL_FACE)
            cast()
            glEnable(GL_CULL_FACE)
            glEnable(GL_BLEND)
            material(0)
        }
        if(reflect){
            reflection!!.begin(0f)
            saved.copyInto(vp)
            Matrix.translateM(vp,0,0f,2*y,0f)
            Matrix.scaleM(vp,0,1f,-1f,1f)
            glFrontFace(GL_CW)
            car()
            glFrontFace(GL_CCW)
        }
        saved.copyInto(vp)
        glBindFramebuffer(GL_FRAMEBUFFER,original[0])
        glViewport(0,0,w,h)
        if(reflect)bind(mirror,3,reflection!!.tex)
        if(shade)bind(shadows,4,shadow!!.tex)
        glUniformMatrix4fv(light,1,false,sun,0)
        glUniform4f(options,if(sunset)1f else 0f,if(shade)1f else 0f,if(reflect)1f else 0f,1f)
    }

    private val quad=ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer().apply{
        put(floatArrayOf(-1f,-1f,1f,-1f,-1f,1f,1f,1f));position(0)
    }
    private val blur=compileAndLink("""
        attribute vec2 pos;
        varying vec2 uv;
        void main(){uv=pos*.5+.5;gl_Position=vec4(pos,0.,1.);}
    ""","""
        precision mediump float;
        varying vec2 uv;
        uniform sampler2D scene;
        uniform vec3 flow;
        uniform vec4 post;
        float hash(vec2 p){return fract(sin(dot(p,vec2(37.2,13.8)))*323.7);}
        vec3 bright(vec2 p){
            vec3 c=texture2D(scene,p).rgb;
            return c*smoothstep(.76,.965,max(c.r,max(c.g,c.b)));
        }
        void main(){
            if(post.x>0.){
                vec2 p=uv;
                float glint=0.;
                if(post.w>.5){
                    vec2 grid=vec2(37.*post.y/post.x,37.);
                    vec2 tile=uv*grid;
                    float seed=hash(floor(tile));
                    vec2 q=fract(tile)-.5;
                    q.y+=.32*sin(post.z*.87+seed*67.);
                    float radius=.075+.088*seed;
                    float drop=(1.-smoothstep(radius-.022,radius,length(q)))*step(.967,seed);
                    p-=drop*q*.045;
                    glint=drop*smoothstep(.02,.14,q.y)*.33;
                }
                vec3 c=texture2D(scene,p).rgb;
                vec3 bloom=vec3(0.);
                for(int i=0;i<8;i++){
                    float a=float(i)*2.39996;
                    bloom+=bright(p+vec2(cos(a),sin(a))*post.xy*(2.+float(i)*1.15));
                }
                gl_FragColor=vec4(c+bloom*.036+glint,1.);
                return;
            }
            vec2 r=uv-vec2(.5,.56);
            vec2 d=(r*flow.x+flow.yz)*smoothstep(.08,.58,length(r));
            vec3 c=texture2D(scene,uv).rgb*0.32;
            for(int i=1;i<=4;i++)c+=texture2D(scene,uv-d*float(i)).rgb*.17;
            gl_FragColor=vec4(c,1.);
        }
    """)
    private val pos=glGetAttribLocation(blur,"pos")
    private val post=glGetUniformLocation(blur,"post")
    private val flow=glGetUniformLocation(blur,"flow")
    private var lastYaw=0f
    fun motion(speed:Float,yaw:Float,enabled:Boolean){
        val turn=sin(yaw-lastYaw).coerceIn(-.05f,.05f)
        lastYaw=yaw
        if(!enabled || speed<62f)return
        val amount=((speed-62)/125f).coerceIn(0f,1f)
        screen(amount,turn,0f,false,false)
    }
    fun finish(seconds:Float,rain:Boolean)=screen(0f,0f,seconds,true,rain)
    private fun screen(amount:Float,turn:Float,seconds:Float,finish:Boolean,rain:Boolean){
        glActiveTexture(GL_TEXTURE0)
        glBindTexture(GL_TEXTURE_2D,blurTex)
        if(w!=bw||h!=bh){
            glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA,w,h,0,GL_RGBA,GL_UNSIGNED_BYTE,null)
            bw=w;bh=h
        }
        glCopyTexSubImage2D(GL_TEXTURE_2D,0,0,0,0,0,w,h)
        glUseProgram(blur)
        glDisable(GL_DEPTH_TEST)
        glUniform4f(post,if(finish)1f/w else 0f,1f/h,seconds,if(rain)1f else 0f)
        glUniform3f(flow,.012f*amount,turn*.18f*amount,0f)
        glBindBuffer(GL_ARRAY_BUFFER,0)
        glEnableVertexAttribArray(pos)
        glVertexAttribPointer(pos,2,GL_FLOAT,false,0,quad)
        glDrawArrays(GL_TRIANGLE_STRIP,0,4)
        glDisableVertexAttribArray(pos)
        glEnable(GL_DEPTH_TEST)
        glUseProgram(program)
    }
}
