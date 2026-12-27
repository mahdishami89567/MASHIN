package com.example.engine

import kotlin.math.*

// Compressed game world. Positive X points west, positive Z north.
object Iran {
    data class Town(val name:String,val x:Float,val z:Float)
    data class Segment(val a:Town,val b:Town)
    val towns=listOf(
        Town("تهران",0f,0f), Town("کرج",820f,130f),Town("قزوین",1200f,520f),
        Town("رشت",990f,1080f),Town("تبریز",2790f,1610f),Town("ساری",-940f,780f),
        Town("مشهد",-4490f,410f),Town("قم",280f,-820f),Town("اصفهان",-155f,-2070f),
        Town("شیراز",-625f,-4100f),Town("یزد",-1620f,-2560f),Town("کرمان",-3140f,-3670f),
        Town("بندرعباس",-2730f,-5780f),Town("زاهدان",-5170f,-4210f),
        Town("اهواز",1470f,-2970f),Town("کرمانشاه",2380f,-940f),Town("همدان",1570f,-605f),
        Town("سمنان",-1100f,-160f),Town("چابهار",-5090f,-7060f),Town("بوشهر",280f,-4560f),
        Town("ارومیه",3490f,1240f),Town("اردبیل",1700f,1740f),Town("زنجان",1570f,665f),
        Town("سنندج",2420f,-260f),Town("ایلام",2730f,-1410f),Town("خرم‌آباد",1670f,-1510f),
        Town("اراک",925f,-1100f),Town("شهرکرد",292f,-2280f),Town("یاسوج",435f,-3420f),
        Town("بیرجند",-4290f,-1910f),Town("بجنورد",-3250f,1190f),Town("گرگان",-1650f,773f),Town("اهر",2350f,1890f))
    fun nearAhar(x:Float,z:Float)=hypot(x-2350f,z-1890f)<195f
    private fun pt(x:Int,z:Int)=Town("",x.toFloat(),z.toFloat())
    val segments=buildList<Segment>{
        fun link(a:Town,b:Town,bend:Float=0f){
            val dx=b.x-a.x
            val dz=b.z-a.z
            val len=hypot(dx,dz)
            val n=ceil(len/230).toInt()
            var prev=a
            for(i in 1..n){
                val t=i.toFloat()/n
                val s=sin(PI*t).toFloat()*bend/len
                val next=if(i==n)b else Town("",a.x+t*dx-s*dz,a.z+t*dz+s*dx)
                add(Segment(prev,next))
                prev=next
            }
        }
        link(pt(500,105),towns[1])
        link(pt(500,500),towns[2])
        link(pt(-500,500),towns[5])
        link(pt(-500,0),towns[17])
        link(pt(0,-500),towns[7])
        link(pt(500,-500),towns[16])
        fun route(vararg ids:Int){
            for(i in 1 until ids.size){
                val a=towns[ids[i-1]]
                val b=towns[ids[i]]
                link(a,b,min(320f,hypot(a.x-b.x,a.z-b.z)*.09f))
            }
        }
        route(1,2,3,5,6,17,5)
        route(3,4,2,16,15,14,19,9,12,18,13,11,12)
        route(16,7,8,9,11,10,8,14)
        route(6,13)
        route(17,10)
        route(4,20,23,15,24,14)
        route(3,21,32,4,22,2)
        route(22,23,16,26,7)
        route(16,25,14)
        route(25,26,8,27,28,9)
        route(5,31,30,6,29,11)
        route(29,10)
        // Each provincial centre has a local ring and two traversable streets.
        for(t in towns.drop(1)){
            val ring=List(8){j->Town("",t.x+56*cos(PI*j/4).toFloat(),t.z+56*sin(PI*j/4).toFloat())}
            for(j in ring.indices)link(ring[j],ring[(j+1)%8])
            link(ring[0],ring[4])
            link(ring[2],ring[6])
        }
        for(s in listOf(-1,1)){
            link(pt(s*500,-220),pt(s*720,-220))
            link(pt(s*720,-220),pt(s*720,350))
            link(pt(s*500,350),pt(s*720,350))
            link(pt(s*500,0),pt(s*720,0))
            link(pt(s*500,-350),pt(s*720,-350))
            link(pt(s*720,-350),pt(s*720,-220))
        }
    }
    fun build(road:MeshBuilder,paint:MeshBuilder,props:MeshBuilder,a:MeshBuilder,b:MeshBuilder,
        lamps:MeshBuilder,signs:MutableList<SignPlacement>,walls:MutableList<AabbCollider>,map:MutableList<MinimapBuilding>,posts:MutableList<AabbCollider>){
        fun solid(x:Float,z:Float,w:Float,d:Float){
            walls.add(AabbCollider(x-w/2,x+w/2,z-d/2,z+d/2))
            map.add(MinimapBuilding(x-w/2,x+w/2,z-d/2,z+d/2))
        }
        for((index,seg) in segments.withIndex()){
            val dx=seg.b.x-seg.a.x
            val dz=seg.b.z-seg.a.z
            val length=hypot(dx,dz)
            val u=dx/length
            val v=dz/length
            fun band(mesh:MeshBuilder,start:Float,end:Float,offset:Float,w:Float,y:Float,g:Float=1f,blue:Float=1f){
                val x=seg.a.x-v*offset
                val z=seg.a.z+u*offset
                mesh.quad(x+u*start-v*w,y,z+v*start+u*w,x+u*end-v*w,y,z+v*end+u*w,
                    x+u*end+v*w,y,z+v*end-u*w,x+u*start+v*w,y,z+v*start-u*w,
                    1f,g,blue,0f,0f,(end-start)/18f,1f)
            }
            band(road,-2f,length+2,0f,9f,.009f+index%7*.0008f)
            for(side in listOf(-1f,1f))band(paint,1f,length-1,side*8.15f,.12f,.03f)
            for(i in 0 until length.toInt() step 14)band(paint,i.toFloat(),min(length,i+6f),0f,.12f,.031f,.79f,.24f)
            if(index%2==0){
                val x=seg.a.x+u*length/2-v*12
                val z=seg.a.z+v*length/2+u*12
                posts.postBase(x,z,.09f)
                props.box(x,3f,z,.18f,6f,.18f,.31f,.34f,.38f)
                lamps.box(x,6f,z,1.2f,.21f,.85f,1f,.88f,.6f)
            }
            for((t,dir) in listOf(seg.a to 1f,seg.b to -1f)){
                if(t.name.isEmpty())continue
                val x=t.x+dir*(u*45-v*11)
                val z=t.z+dir*(v*45+u*11)
                posts.postBase(x,z,.1f)
                props.box(x,1.7f,z,.2f,3.4f,.2f,.5f,.5f,.5f)
                signs.add(SignPlacement(x,3.8f,z,atan2(u*dir,v*dir)*57.29578f,5f,1.7f,43+towns.indexOf(t),true))
            }
        }
        fun building(x:Float,z:Float,i:Int){
            val h=8f+(i*17)%29
            (if(i%2==0)a else b).box(x,h/2,z,24f,h,22f,1f,1f,1f,2f,h/6)
            solid(x,z,24f,22f)
            props.box(x,h,z,25f,.6f,23f,.58f,.56f,.52f)
        }
        for(s in listOf(-1,1))for(i in 0..15){
            val z=-310f+41*i
            if(abs(z)>30 && abs(z+220)>30 && abs(z-105)>55 && abs(z+110)>75){
                building(s*625f,z,i)
                building(s*677f,z,i+1)
            }
        }
        for((i,t) in towns.withIndex()){
            if(i==0)continue
            for(j in 0..11){
                val x=t.x+94*cos(j*PI/6).toFloat()
                val z=t.z+94*sin(j*PI/6).toFloat()
                if(segments.none{(p,q)->
                    val dx=q.x-p.x
                    val dz=q.z-p.z
                    val f=(((x-p.x)*dx+(z-p.z)*dz)/(dx*dx+dz*dz)).coerceIn(0f,1f)
                    hypot(x-p.x-f*dx,z-p.z-f*dz)<32f
                })building(x,z,i+j)
            }
        }
        road.planeY(40f,.012f,-86f,15f,25f,1f,1f,1f)
        for(x in listOf(33f,47f)){
            props.box(x,2.65f,-80f,.5f,5.3f,16f,.2f,.25f,.32f)
            solid(x,-80f,.5f,16f)
            props.box(x,2f,-88f,.7f,4f,.35f,1f,.55f,.08f)
            paint.planeY(40f+(x-40)*.58f,.04f,-83f,.18f,17f,1f,.76f,.15f)
        }
        props.box(40f,2.65f,-72f,14f,5.3f,.5f,.22f,.24f,.27f)
        solid(40f,-72f,14f,.5f)
        props.box(40f,5.45f,-80f,15f,.34f,17f,.25f,.29f,.33f)
        for(z in listOf(-86f,-82f,-78f))lamps.box(40f,5.2f,z,11f,.1f,.28f,.8f,.93f,1f)
        signs.add(SignPlacement(40f,4.7f,-88.6f,180f,10f,1.65f,42,true))
    }
    // Natural Earth 1:50m public domain, generalised mainland outline.
    val outline=floatArrayOf(
        -1388f,1118f,
        -1688f,1161f,
        -1820f,1204f,
        -1931f,1413f,
        -2195f,1599f,
        -2563f,1617f,
        -2685f,1619f,
        -2737f,1715f,
        -2904f,1739f,
        -3129f,1707f,
        -3255f,1653f,
        -3270f,1557f,
        -3372f,1515f,
        -3625f,1449f,
        -3810f,1324f,
        -3938f,1352f,
        -4084f,1349f,
        -4336f,1240f,
        -4375f,1186f,
        -4495f,1006f,
        -4770f,859f,
        -4923f,638f,
        -5379f,593f,
        -5402f,334f,
        -5373f,204f,
        -5424f,114f,
        -5417f,-28f,
        -5439f,-127f,
        -5395f,-230f,
        -5341f,-291f,
        -5368f,-412f,
        -5324f,-529f,
        -5280f,-646f,
        -5239f,-725f,
        -5142f,-786f,
        -5155f,-833f,
        -5089f,-947f,
        -5025f,-1263f,
        -5051f,-1436f,
        -5234f,-1470f,
        -5157f,-1589f,
        -5045f,-1796f,
        -5126f,-2108f,
        -5170f,-2525f,
        -5171f,-2747f,
        -5346f,-2889f,
        -5701f,-3002f,
        -5717f,-3310f,
        -5343f,-3789f,
        -5369f,-4187f,
        -5471f,-4376f,
        -5628f,-4698f,
        -5854f,-4902f,
        -6074f,-4989f,
        -6248f,-5064f,
        -6242f,-5235f,
        -6276f,-5614f,
        -6250f,-5735f,
        -6339f,-5767f,
        -6526f,-5775f,
        -6519f,-5863f,
        -6518f,-6008f,
        -6472f,-6154f,
        -6249f,-6161f,
        -6047f,-6227f,
        -5973f,-6345f,
        -5884f,-6380f,
        -5731f,-6484f,
        -5691f,-6718f,
        -5655f,-6805f,
        -5609f,-7138f,
        -5512f,-7207f,
        -5101f,-7084f,
        -5016f,-6979f,
        -4679f,-7030f,
        -4436f,-6949f,
        -4074f,-6899f,
        -3747f,-6874f,
        -3523f,-6832f,
        -3229f,-6651f,
        -3143f,-6343f,
        -3076f,-5980f,
        -2936f,-5829f,
        -2600f,-5819f,
        -2311f,-5962f,
        -2147f,-6062f,
        -1853f,-6253f,
        -1571f,-6122f,
        -1274f,-6103f,
        -1073f,-5913f,
        -687f,-5649f,
        -441f,-5428f,
        -152f,-5341f,
        61f,-5147f,
        163f,-4888f,
        288f,-4644f,
        283f,-4513f,
        409f,-4412f,
        466f,-4183f,
        672f,-3930f,
        774f,-3734f,
        1285f,-3667f,
        1288f,-3606f,
        1179f,-3596f,
        1313f,-3532f,
        1374f,-3653f,
        1386f,-3834f,
        1537f,-3893f,
        1625f,-3850f,
        1644f,-3748f,
        1711f,-3661f,
        1783f,-3593f,
        1857f,-3430f,
        1955f,-3198f,
        2041f,-2924f,
        2021f,-2559f,
        2185f,-2285f,
        2258f,-2194f,
        2531f,-2048f,
        2800f,-1870f,
        2920f,-1817f,
        2884f,-1680f,
        3034f,-1501f,
        3031f,-1421f,
        3108f,-1426f,
        3290f,-1187f,
        3224f,-1052f,
        3274f,-874f,
        3239f,-761f,
        3151f,-739f,
        3008f,-457f,
        2879f,-342f,
        2903f,-257f,
        2980f,-120f,
        2865f,8f,
        2872f,82f,
        3117f,93f,
        3248f,210f,
        3322f,241f,
        3429f,481f,
        3485f,525f,
        3496f,652f,
        3554f,725f,
        3644f,976f,
        3647f,1032f,
        3671f,1127f,
        3749f,1228f,
        3764f,1317f,
        3756f,1390f,
        3942f,1483f,
        3917f,1590f,
        3859f,1707f,
        3817f,1791f,
        3889f,1819f,
        3901f,1943f,
        3915f,2133f,
        3985f,2240f,
        3965f,2317f,
        4021f,2392f,
        4046f,2483f,
        3996f,2520f,
        3850f,2531f,
        3742f,2767f,
        3615f,2686f,
        3475f,2491f,
        3410f,2391f,
        3300f,2309f,
        3007f,2181f,
        2790f,2185f,
        2534f,2303f,
        2379f,2416f,
        2153f,2583f,
        1924f,2710f,
        1710f,2549f,
        1790f,2456f,
        1804f,2382f,
        1704f,2284f,
        1731f,2230f,
        1854f,2184f,
        1852f,2121f,
        1721f,2001f,
        1635f,1963f,
        1402f,1861f,
        1369f,1662f,
        1306f,1412f,
        1110f,1238f,
        775f,1187f,
        647f,1115f,
        254f,755f,
        -440f,627f,
        -1389f,837f,
        -1308f,761f,
        -1444f,782f,
        -1409f,1008f,
    )
}
