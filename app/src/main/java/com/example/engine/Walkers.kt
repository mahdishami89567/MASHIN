package com.example.engine

import kotlin.math.*

class Walker(val x0:Float,val z0:Float,val heading:Float,val variant:Int,val reach:Float=25f){
    var x=x0;var z=z0;var yaw=heading
    var phase=0f
    var down=0f
    var dead=false
    fun step(dt:Float,ax:Float,az:Float,bx:Float,bz:Float,h:Float,w:Float,len:Float,speed:Float){
        if(dead || down>0){
            down+=dt
            if(!dead && down>3f)down=0f
            return
        }
        phase+=dt*(1.1f+.09f*variant)
        val d=(phase+reach)%(reach*4)
        yaw=heading+if(d>reach*2)PI.toFloat() else 0f
        val s=reach-abs(d-reach*2)
        x=x0+sin(heading)*s;z=z0+cos(heading)*s
        if(abs(speed)<.7f)return
        val dx=bx-ax;val dz=bz-az
        val t=(((x-ax)*dx+(z-az)*dz)/max(.0001f,dx*dx+dz*dz)).coerceIn(0f,1f)
        val u=x-ax-t*dx;val v=z-az-t*dz
        if(abs(u*cos(h)-v*sin(h))<=w/2+.18f && abs(u*sin(h)+v*cos(h))<=len/2+.16f){
            down=.01f;dead=abs(speed)>=10f;yaw=h+if(speed<0)PI.toFloat() else 0f
        }
    }
}

fun humanMeshes(i:Int):List<GpuMesh>{
    val head=MeshBuilder();val leg=MeshBuilder();val arm=MeshBuilder()
    fun MeshBuilder.oval(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,c:Int){
        fun point(a:Int,b:Int):FloatArray{
            val p=a*PI/6-PI/2;val q=b*PI/6
            return floatArrayOf(x+w*(cos(p)*sin(q)).toFloat(),y+h*sin(p).toFloat(),z+d*(cos(p)*cos(q)).toFloat())
        }
        for(a in 0..5)for(b in 0..11){
            val p=point(a,b);val q=point(a,b+1);val s=point(a+1,b+1);val t=point(a+1,b)
            quad(p[0],p[1],p[2],q[0],q[1],q[2],s[0],s[1],s[2],t[0],t[1],t[2],
                (c shr 16)/255f,((c shr 8) and 255)/255f,(c and 255)/255f)
        }
    }
    val skin=intArrayOf(0xc58b66,0xe5ae87,0x966347,0xd19c7e)[i]
    val shirt=intArrayOf(0x75372d,0x253d56,0x506048,0xc0ad8e)[i]
    val hair=intArrayOf(0x241d19,0x48342a,0x151619,0x665954)[i]
    head.oval(0f,1.19f,0f,.224f,.384f,.144f,shirt)
    head.oval(0f,.98f,0f,.198f,.15f,.14f,0x232836)
    head.oval(0f,1.53f,0f,.078f,.105f,.079f,skin)
    head.oval(0f,1.666f,0f,.106f,.14f,.116f,skin)
    head.oval(0f,1.739f,-.027f,.116f,.087f,.127f,hair)
    head.oval(0f,1.639f,.111f,.016f,.031f,.022f,skin)
    head.oval(0f,1.594f,.101f,.031f,.005f,.006f,0x653d35)
    for(side in listOf(-1f,1f)){
        head.oval(.102f*side,1.654f,0f,.022f,.036f,.02f,skin)
        head.oval(.04f*side,1.676f,.107f,.017f,.009f,.009f,0x262624)
        head.oval(.04f*side,1.697f,.105f,.024f,.005f,.008f,hair)
    }
    if(i==1)head.oval(0f,1.53f,-.08f,.122f,.24f,.09f,hair)
    leg.oval(0f,-.22f,0f,.096f,.28f,.106f,0x293345)
    leg.oval(0f,-.65f,0f,.071f,.252f,.081f,0x252e40)
    leg.oval(0f,-.87f,.035f,.079f,.062f,.144f,0x191a1c)
    arm.oval(0f,-.114f,0f,.083f,.213f,.092f,shirt)
    arm.oval(0f,-.412f,.032f,.058f,.185f,.066f,shirt)
    arm.oval(0f,-.615f,.054f,.045f,.084f,.05f,skin)
    return listOf(head,leg,arm).map{it.buildGpuMesh()}
}
