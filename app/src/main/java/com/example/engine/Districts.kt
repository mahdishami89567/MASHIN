package com.example.engine

import kotlin.math.abs

/** Street names and places are part of the same coordinate system as driving and the minimap. */
object Districts {
    val longitudinal = listOf("کمربندی شرق","بزرگراه بهار","خیابان سرو","بلوار فرهنگ","بلوار آزادی","بلوار ملت","خیابان شقایق","بزرگراه غرب","کمربندی غرب")
    val transverse = listOf("کمربندی جنوب","بلوار صنعت","خیابان سپیدار","بلوار دانشگاه","بلوار ولیعصر","بلوار استقلال","خیابان لاله","بلوار البرز","کمربندی شمال")
    data class Place(val x:Float,val z:Float,val name:String,val shop:Int)
    val places=listOf(
        Place(-285f,-166f,"بازار سپیدار",6), Place(285f,-166f,"تعمیرگاه غرب",0),
        Place(-425f,285f,"محله بهاران",7), Place(425f,165f,"مجتمع تجاری",8),
        Place(-165f,-285f,"پارکینگ عمومی",9), Place(165f,285f,"محله لاله",10),
        Place(-285f,165f,"درمانگاه",11), Place(14f,-422f,"ایستگاه اتوبوس",12)
    )
    fun signalized(x:Float,z:Float):Boolean =
        (abs(x) in listOf(105f,220f,350f) && abs(z) in listOf(105f,220f)) ||
        (x==0f && abs(z) in listOf(105f,220f,350f)) ||
        (z==0f && abs(x) in listOf(105f,220f))
    data class Signal(val x:Float,val z:Float,val axisX:Boolean,val yaw:Float)
    val signals by lazy {
        buildList {
            for(x in CityBuilder.axes) for(z in CityBuilder.axes) if(signalized(x,z)) for(s in listOf(-1f,1f)){
                val hx=Streets.width(x)/2
                val hz=Streets.width(z)/2
                add(Signal(x-s*(hx+1.15f),z-s*(hz+2.7f),false,if(s>0)180f else 0f))
                add(Signal(x-s*(hx+2.7f),z+s*(hz+1.15f),true,if(s>0)-90f else 90f))
            }
        }
    }

    /** Pavements, directional signs, public transport, road safety and district landmarks. */
    fun build(sidewalk:MeshBuilder,lines:MeshBuilder,props:MeshBuilder,lamps:MeshBuilder,signs:MutableList<SignPlacement>,posts:MutableList<AabbCollider>){
        val axes=CityBuilder.axes
        fun post(x:Float,z:Float,yaw:Float,index:Int,w:Float,h:Float,height:Float=2.7f){
            posts.postBase(x,z,.06f)
            props.cylinderY(x,0f,height+h/2,z,.06f,.06f,8,.35f,.38f,.4f)
            val alongZ=yaw==0f||yaw==180f
            props.box(x,height,z,if(alongZ)w+.07f else .1f,h+.07f,if(alongZ).1f else w+.07f,.31f,.34f,.36f)
            val xoff=if(yaw==90f).061f else if(yaw==-90f)-.061f else 0f
            val zoff=if(yaw==0f).061f else if(yaw==180f)-.061f else 0f
            signs.add(SignPlacement(x+xoff,height,z+zoff,yaw,w,h,index,true))
        }
        // Each of the 64 blocks has continuous concrete pedestrian pavement, with a lowered crossing gap.
        for((i,x0) in axes.dropLast(1).withIndex()) for((j,z0) in axes.dropLast(1).withIndex()){
            val x1=axes[i+1];val z1=axes[j+1]
            val l=x0+Streets.width(x0)/2+.45f;val r=x1-Streets.width(x1)/2-.45f
            val b=z0+Streets.width(z0)/2+.45f;val t=z1-Streets.width(z1)/2-.45f
            val cx=(l+r)/2;val cz=(b+t)/2
            val w=r-l;val d=t-b
            // Narrow strips, preserving courtyards, grass, gas-station access and the existing drift park.
            if(!(abs(cx)<105f && abs(cz)<105f)){
                for(x in listOf(l+1.75f,r-1.75f))
                    sidewalk.box(x,.065f,cz,3.5f,.19f,d,1f,1f,1f,.35f,d/9)
                for(z in listOf(b+1.75f,t-1.75f))
                    sidewalk.box(cx,.07f,z,w-.3f,.2f,3.5f,1f,1f,1f,w/9,.35f)
            }
            // Stone edging, drainage and street lights on both sides of the block.
            for(x in listOf(l+.15f,r-.15f))for(z in listOf(b+12f,t-12f)){
                if(abs(x)<17f && z in 239f..330f)continue
                lamp(posts,props,lamps,x,z,if(x<cx)-1f else 1f,0f)
            }
            for(z in listOf(b+.15f,t-.15f))for(x in listOf(l+12f,r-12f)){
                if(abs(x-350f)<20f && abs(z)<95f)continue
                lamp(posts,props,lamps,x,z,0f,if(z<cz)-1f else 1f)
            }
            // Street name plates on every block's two approach corners.
            if(!(abs(cx)<105f && abs(cz)<105f)){
                post(l+1.05f,b+4.8f,180f,Streets.LONG_START+i,3.45f,.85f,2.7f)
                post(r-4.8f,t-1.05f,90f,Streets.CROSS_START+j+1,3.45f,.85f,2.7f)
            }
            // Benches, city litter bins and planted verges.
            if((i+j)%2==0){
                val x=l+2.25f;val z=cz
                props.box(x,.48f,z,.48f,.12f,2.15f,.34f,.23f,.16f)
                props.box(x+.19f,.86f,z,.12f,.58f,2.15f,.34f,.23f,.16f)
                for(s in listOf(-.78f,.78f))props.box(x,.24f,z+s,.38f,.47f,.09f,.23f,.26f,.27f)
                props.cylinderY(x,0f,.84f,z+1.8f,.27f,.3f,10,.2f,.29f,.30f)
            }
        }
        // Mark crossings, stop bars and sign controls for the entire network.
        for(x in axes)for(z in axes){
            if(x==0f && z==0f)continue
            val hx=Streets.width(x)/2;val hz=Streets.width(z)/2
            for(s in listOf(-1f,1f)){
                if(x+s*(hx+5)>515||x+s*(hx+5)<-515||z+s*(hz+5)>515||z+s*(hz+5)<-515)continue
                // Allow the flyover and the tunnel to remain clear of at-grade pedestrian markings.
                if(!(abs(x-350f)<1f && abs(z)<90f) && !(x==0f && z in 242f..328f)){
                    for(k in -(hx.toInt()-2)..(hx.toInt()-2) step 2)
                        lines.planeY(x+k,.047f,z+s*(hz+2.3f),.86f,3.0f,.91f,.92f,.90f)
                    for(k in -(hz.toInt()-2)..(hz.toInt()-2) step 2)
                        lines.planeY(x+s*(hx+2.3f),.047f,z+k,3.0f,.86f,.91f,.92f,.90f)
                    lines.planeY(x-s*hx/2,.048f,z-s*(hz+4.35f),hx-1f,.3f,.96f,.96f,.95f)
                    lines.planeY(x-s*(hx+4.35f),.048f,z+s*hz/2,.3f,hz-1f,.96f,.96f,.95f)
                }
                // Signalized junctions have directional signal heads; others have priority signs.
                if(!signalized(x,z) && abs(x)<500 && abs(z)<500 && !(x==350f && z==0f)){
                    val stopNS=Streets.width(x)<=Streets.width(z)
                    val sx=if(stopNS)x-s*(hx+1.55f) else x-s*(hx+6.6f)
                    val sz=if(stopNS)z-s*(hz+6.6f) else z+s*(hz+1.55f)
                    post(sx,sz,if(stopNS){if(s>0)180f else 0f}else{if(s>0)-90f else 90f},Streets.STOP,1.15f,1.15f,2.42f)
                }
            }
        }
        // Speed-limit repeaters at the start of each avenue and at neighbourhood entries.
        for(axis in axes)for(s in listOf(-1f,1f)){
            val h=Streets.width(axis)/2
            val index=if(h>12f)Streets.SPEED80 else if(h<9f)Streets.SPEED30 else Streets.SPEED50
            post(axis-s*(h+1.25f),s*469f,if(s>0)0f else 180f,index,1.05f,1.05f,2.5f)
            post(s*469f,axis+s*(h+1.25f),if(s>0)90f else -90f,index,1.05f,1.05f,2.5f)
        }
        for((i,p) in places.withIndex()){
            // Placenames are mirrored on the map: a sign stands at the nearest named site.
            val axis=axes.minByOrNull{abs(it-p.x)}?:0f
            val side=if(p.x>axis)1f else -1f
            val px=axis+side*(Streets.width(axis)/2+1.25f)
            post(px,p.z,if(side>0)0f else 180f,Streets.PLACE_START+i,5.25f,1.45f,3.0f)
        }
        // Tunnel warnings and lane-width appropriate directional panels.
        post(-12.9f,232f,180f,Streets.TUNNEL,1.3f,1.3f,2.7f)
        post(12.9f,338f,0f,Streets.TUNNEL,1.3f,1.3f,2.7f)
        // Covered bus shelters on the boulevard, with roadside bay markings.
        for(z in listOf(-422f,-285f,166f,420f)){
            val x=14f
            for(p in listOf(z-2.7f,z+2.7f))props.box(x,1.5f,p,.12f,3f,.12f,.25f,.31f,.35f)
            props.box(x,3.02f,z,2.2f,.19f,6f,.28f,.42f,.48f)
            props.box(x+.8f,1.45f,z,.12f,2.5f,5.6f,.30f,.39f,.42f)
            props.box(x,.49f,z,.62f,.12f,4.6f,.52f,.54f,.56f)
            lamps.box(x,2.88f,z,.14f,.10f,4.7f,.95f,.95f,.86f)
            post(12.5f,z+3.8f,0f,Streets.BUS,1f,1f,2.5f)
            for(s in listOf(-1f,1f))lines.planeY(9f,.049f,z+s*6f,3f,.16f,.92f,.78f,.29f)
            lines.planeY(7.5f,.049f,z,.14f,12f,.92f,.78f,.29f)
        }
    }

    private fun lamp(posts:MutableList<AabbCollider>,props:MeshBuilder,lamps:MeshBuilder,x:Float,z:Float,dx:Float,dz:Float){
        posts.postBase(x,z,.13f)
        props.cylinderY(x,0f,6.65f,z,.13f,.073f,7,.36f,.39f,.42f)
        props.box(x+dx*.85f,6.59f,z+dz*.85f,if(dx==0f).13f else 1.7f,.13f,if(dz==0f).13f else 1.7f,.36f,.39f,.42f)
        props.box(x+dx*1.63f,6.55f,z+dz*1.63f,if(dx==0f).38f else .7f,.19f,if(dz==0f).38f else .7f,.30f,.34f,.38f)
        lamps.box(x+dx*1.63f,6.43f,z+dz*1.63f,if(dx==0f).34f else .62f,.09f,if(dz==0f).34f else .62f,.96f,.94f,.81f)
    }
}
