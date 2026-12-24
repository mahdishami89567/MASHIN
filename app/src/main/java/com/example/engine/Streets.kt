package com.example.engine

import kotlin.math.abs

// Local city coordinates: +Z north, +X west.
object Streets {
    const val gasX=56f
    const val gasZ=-56f
    const val tunnelZ=285f
    const val tunnelLength=85f
    fun width(axis:Float)=when(abs(axis)){
        500f,350f -> 32f
        220f -> 14f
        else -> CityBuilder.ROAD_HALF_W*2f
    }
    data class Guide(val fa:String,val en:String,val turn:Int=0,val type:Int=0)
    const val LONG_START=10
    const val CROSS_START=19
    const val PLACE_START=28
    const val STOP=36
    const val SPEED30=37
    const val SPEED50=38
    const val SPEED80=39
    const val TUNNEL=40
    const val BUS=41
    val guides=listOf(
        Guide("میدان ولیعصر","Valiasr Sq."),
        Guide("تونل البرز","Alborz Tunnel"),
        Guide("بلوار آزادی","Azadi Blvd."),
        Guide("پل غرب","West Bridge"),
        Guide("پل غرب","West Bridge"),
        Guide("پارک شهر","City Park",1),
        Guide("پمپ بنزین","Fuel Station",-1),
        Guide("جاده کوهستان","Mountain Road"),
        Guide("پمپ بنزین","Fuel Station",1),
        Guide("پارک شهر","City Park")
    ) + Districts.longitudinal.map { Guide(it,"",type=1) } +
        Districts.transverse.map { Guide(it,"",type=1) } +
        Districts.places.map { Guide(it.name,"",type=1) } + listOf(
        Guide("ایست","STOP",type=2),Guide("۳۰","",type=3),Guide("۵۰","",type=3),
        Guide("۸۰","",type=3),Guide("تونل","",type=4),Guide("اتوبوس","BUS",type=5),Guide("گاراژ معکوس","Garage",type=1)) + Iran.towns.map { Guide(it.name,"",type=1) }
    fun furnish(lines:MeshBuilder,props:MeshBuilder,signs:MutableList<SignPlacement>){
        fun gantry(z:Float,forward:Int,back:Int){
            for(x in listOf(-11.8f,11.8f)){
                props.box(x,3.8f,z,.21f,7.6f,.24f,.37f,.41f,.43f)
                props.box(x,.45f,z,.64f,.9f,.65f,.6f,.6f,.59f)
            }
            for(y in listOf(6.6f,7.45f))props.box(0f,y,z,23.8f,.14f,.22f,.44f,.47f,.49f)
            for(i in -11..11)props.box(i.toFloat(),7f,z,.08f,.86f,.1f,.45f,.48f,.5f)
            for(s in listOf(1f,-1f)){
                val x=-5.15f*s
                props.box(x,7f,z,10.15f,2.82f,.34f,.27f,.32f,.34f)
                signs.add(SignPlacement(x,7f,z-.19f*s,if(s>0)180f else 0f,10f,2.7f,if(s>0)forward else back,true))
                val second=when{
                    z == -40f && s>0 -> 5
                    z == -40f -> 2
                    z == 74f && s<0 -> 8
                    s>0 && z<200f -> 7
                    s<0 && z>100f -> 0
                    else -> if(s>0)forward else back
                }
                if(second!=(if(s>0)forward else back)){
                    signs.add(SignPlacement(-x,7f,z-.19f*s,if(s>0)180f else 0f,10f,2.7f,second,true))
                }
            }
        }
        gantry(-40f,0,8)
        gantry(74f,1,0)
        gantry(182f,1,2)
        gantry(459f,7,1)
        gantry(-158f,2,2)
        // Direction boards on both approaches to the west flyover.
        for(s in listOf(-1f,1f)){
            props.box(331f,2.2f,s*132f,.18f,4.4f,.18f,.38f,.4f,.43f)
            signs.add(SignPlacement(331f,4f,s*132f+.12f*s,if(s>0)0f else 180f,6f,1.65f,if(s>0)3 else 4,true))
        }
        // Paint each block separately. Leave the cross streets clear.
        for(axis in CityBuilder.axes){
            val half=width(axis)/2
            fun stripe(side:Float,at:Float,w:Float,len:Float,yellow:Boolean=false){
                val b=if(yellow).26f else .84f
                lines.planeY(axis+side,.032f,at,w,len,.92f,.86f,b)
                lines.planeY(at,.032f,axis+side,len,w,.92f,.86f,b)
            }
            for((a,b) in CityBuilder.axes.zipWithNext()){
                fun margin(v:Float)=if(axis==0f && v==0f)33f else width(v)/2+1f
                val lo=a+margin(a);val hi=b-margin(b)
                for(s in listOf(-1f,1f)){
                    stripe(s*(half-.48f),(lo+hi)/2,.16f,hi-lo)
                    stripe(s*.14f,(lo+hi)/2,.105f,hi-lo,true)
                    val lanes=if(half>12)3 else 2
                    for(lane in 1 until lanes){
                        var t=lo+6
                        while(t<hi-5){
                            stripe(s*half*lane/lanes,t,.14f,3.4f)
                            t+=8f
                        }
                    }
                }
            }
        }
        // Alternating curb blocks, keeping the garage and filling station approaches open.
        for(s in listOf(-1f,1f))for(i in -88..86 step 2){
            if(abs(i)<33 || abs(abs(i)-56)<8)continue
            val v=if(i%4==0).84f else .12f
            props.box(s*11.21f,.105f,i+1f,.36f,.21f,2f,v,v+.04f,v)
            props.box(i+1f,.105f,s*11.21f,2f,.21f,.36f,v,v+.04f,v)
        }
    }
}
