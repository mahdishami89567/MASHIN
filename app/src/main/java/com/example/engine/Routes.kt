package com.example.engine

import kotlin.math.*

object Routes {
    fun passZ(x:Float):Float{
        val blend=((500f-abs(x))/90f).coerceIn(0f,1f)
        return 500f+blend*(35f+9f*sin(x*0.033f))
    }
    fun passY(x:Float)=((500f-abs(x))/200f).coerceIn(0f,1f)*(14f+6f*cos(x*0.017f))
    fun bridge(z:Float)=7.2f*((88f-abs(z))/63f).coerceIn(0f,1f)
    fun elevation(x:Float,z:Float,previous:Float):Float{
        if(x< -515f && z in -215f..-185f)return CityLife.deckY(x,z)
        if(abs(x-350f)<8.2f && (previous>0.01f || abs(z)>84f))return bridge(z)
        val slope=(1f-((abs(z-passZ(x))-7f)/13f).coerceIn(0f,1f))
        return passY(x)*slope
    }
    fun build(road:MeshBuilder,props:MeshBuilder){
        for(i in -88 until 88 step 2){
            val z=i.toFloat();val y=bridge(z)+0.024f;val h=bridge(z+2f)+0.024f
            road.quad(342f,h,z+2f,358f,h,z+2f,358f,y,z,342f,y,z,1f,1f,1f,0f,1f,1f,0f)
            for(x in listOf(342f,358f))props.box(x,y+0.21f,z+1f,0.21f,0.59f,2.05f,0.62f,0.64f,0.65f)
            if(i%16==0 && abs(i)>15)props.box(350f,y/2,z,2f,y,1.8f,0.46f,0.46f,0.48f)
        }
        for(i in -500 until 500 step 4){
            val a=i.toFloat();val b=a+4f
            val z=passZ(a);val w=passZ(b);val h=passY(a)+0.03f;val k=passY(b)+0.03f
            val u=i/16f
            road.quad(a,h,z+7,b,k,w+7,b,k,w-7,a,h,z-7,1f,1f,1f,u,0f,u+0.25f,1f)
            for(s in listOf(-1f,1f)){
                props.quadDoubleSided(a,h,z+7*s,b,k,w+7*s,b,-0.02f,w+20*s,a,-0.02f,z+20*s,0.38f,0.34f,0.26f)
                if(i%12==0)props.box(a,h+0.35f,z+6.9f*s,0.18f,0.7f,0.2f,0.9f,0.76f,0.33f)
            }
            if(i%20==0)props.cylinderY(a,0f,h+10f+6f*sin(a),z+27f,16f,3f,8,0.38f,0.33f,0.3f)
        }
    }
}
