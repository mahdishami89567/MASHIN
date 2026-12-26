package com.example.engine

import kotlin.math.*

data class Stop(val title:String,val x:Float,val z:Float)
object CityLife {
    val home=Stop("حیاط خانه",-548f,-160f)
    val wash=Stop("کارواش",-545f,-118f)
    val service=Stop("تعمیرگاه",-545f,-131f)
    val dealer=Stop("نمایشگاه",-545f,-144f)
    val deck=Stop("پارکینگ طبقاتی",-548f,-200f)
    val fuel=Stop("پمپ بنزین",56f,-56f)
    val places=listOf(home,wash,service,dealer,deck,fuel,Stop("گردنه برفی",0f,Routes.passZ(0f)),Stop("رشت",990f,1050f))
    val jobs=listOf("تاکسی","سفر اینترنتی","باربری","پیک")
    val pickups=listOf(Stop("ایستگاه ولیعصر",-4f,-83f),Stop("پارک شهر",-65f,4f),Stop("انبار غرب",220f,-150f),Stop("بازار",105f,160f))
    val drops=listOf(Stop("دانشگاه",105f,70f),Stop("محله لاله",167f,220f),Stop("پایانه شرق",-350f,155f),Stop("میدان",-3f,-47f))
    fun snow(x:Float,z:Float)=abs(x)<455f && abs(z-Routes.passZ(x))<8f
    fun deckY(x:Float,z:Float):Float{
        if(z !in -215f..-185f)return 0f
        if(x in -561f..-539f)return 4f
        return if(z in -204f..-196f)4f*((-x-516f)/23f).coerceIn(0f,1f) else 0f
    }
    fun build(props:MeshBuilder,boxes:MutableList<AabbCollider>,signs:MutableList<SignPlacement>){
        fun wall(x:Float,z:Float,w:Float,d:Float,h:Float){
            props.box(x,h/2,z,w,h,d,.62f,.60f,.53f)
            boxes.add(AabbCollider(x-w/2,x+w/2,z-d/2,z+d/2))
        }
        props.planeY(-539f,.03f,-163f,46f,108f,.32f,.34f,.36f)
        for((place,id) in listOf(wash to 5,service to 0,dealer to 3)){
            val z=place.z
            wall(-553f,z,.4f,11f,5f)
            for(s in listOf(-1,1))wall(-546f,z+s*5f,14f,.32f,5f)
            props.box(-546f,5f,z,14.4f,.3f,11f,.22f,.28f,.33f)
            signs.add(SignPlacement(-538.8f,4.2f,z,90f,9f,1.4f,id))
            for(i in 0..3)props.box(-541f-i*3f,4.78f,z,.12f,.1f,8f,.96f,.95f,.86f)
        }
        wall(-558f,-163f,7f,21f,6f)
        for(i in 0..4)props.box(-554.43f,3.8f,-155f-i*4f,.2f,2f,2.4f,.14f,.28f,.37f)
        for(i in 0..3)props.planeY(-548f,.055f,-165f-3.5f*i,7f,.13f,.98f,.91f,.64f)
        props.box(-550f,3.83f,-200f,22f,.34f,30f,.39f,.42f,.47f)
        for(z in listOf(-214f,-186f))for(x in listOf(-560f,-540f))wall(x,z,.6f,.6f,4.7f)
        props.quadDoubleSided(-516f,.05f,-204f,-539f,4.03f,-204f,-539f,4.03f,-196f,-516f,.05f,-196f,.40f,.42f,.45f)
        for(s in listOf(-1,1))wall(-527.5f,-200f+s*4.4f,23f,.25f,4.2f)
        for(z in listOf(-215f,-185f))wall(-550f,z,22f,.25f,4.6f)
        wall(-561f,-200f,.3f,30f,4.6f)
        for(z in listOf(-209.5f,-190.5f))props.box(-539f,4.3f,z,.21f,.6f,11f,.92f,.72f,.28f)
        signs.add(SignPlacement(-538f,5f,-200f,90f,8f,1.6f,9))
        for(i in -456 until 456 step 4){
            val a=i.toFloat();val b=a+4f
            val h=Routes.passY(a)+.045f;val k=Routes.passY(b)+.045f
            for(s in listOf(-1f,1f))props.quadDoubleSided(a,h,Routes.passZ(a)+s*4,b,k,Routes.passZ(b)+s*4,b,k,Routes.passZ(b)+s*7,a,h,Routes.passZ(a)+s*7,.89f,.93f,.98f)
        }
    }
}
