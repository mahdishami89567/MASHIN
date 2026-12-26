package com.example.engine

import kotlin.math.*

object Ahar {
    data class Street(val x:Float,val z:Float,val u:Float,val v:Float,val w:Float)
    data class Place(val x:Float,val z:Float,val yaw:Float,val name:String)
    data class House(val x:Float,val z:Float,val w:Float,val d:Float,val h:Float)
    class Tile(val x:Int,val z:Int){
        val roads=mutableListOf<Street>()
        val homes=mutableListOf<House>()
        val walls=mutableListOf<AabbCollider>()
        val names=mutableListOf<Place>()
        fun generate():List<GpuMesh>{
            val surface=MeshBuilder();val paint=MeshBuilder()
            val walks=MeshBuilder()
            walks.planeY(x*400f+200f,-.15f,z*400f+200f,400f,400f,.53f,.52f,.49f,80f,80f)
            val buildings=MeshBuilder();val shops=MeshBuilder()
            for(r in roads){
                val dx=r.u-r.x;val dz=r.v-r.z
                val len=hypot(dx,dz)
                val u=dx/len;val v=dz/len
                fun band(m:MeshBuilder,from:Float,to:Float,w:Float,y:Float){
                    val x=r.x;val z=r.z
                    m.quadDoubleSided(x+u*from-v*w,y,z+v*from+u*w,x+u*to-v*w,y,z+v*to+u*w,
                        x+u*to+v*w,y,z+v*to-u*w,x+u*from+v*w,y,z+v*from-u*w,
                        1f,1f,1f,0f,0f,(to-from)/12f,1f)
                }
                band(walks,-2f,len+2f,r.w*.5f+2.35f,-.012f)
                if(r.w>=8 && len>26){
                    val lx=r.x+dx*.5f-v*(r.w/2+1.6f)
                    val lz=r.z+dz*.5f+u*(r.w/2+1.6f)
                    paint.box(lx,3.4f,lz,.125f,6.8f,.125f,.23f,.25f,.28f)
                    paint.box(lx,6.82f,lz,.73f,.16f,.48f,.94f,.87f,.68f)
                }
                band(surface,-1.7f,len+1.7f,r.w*.5f,.014f+r.w*.002f)
                if(r.w>=8)for(i in 2 until len.toInt() step 11)band(paint,i.toFloat(),min(i+4f,len),.09f,.055f)
            }
            for(h in homes){
                val m=if(h.h>9)buildings else shops
                m.box(h.x,h.h/2,h.z,h.w,h.h,h.d,1f,1f,1f,h.w/15f,h.h/9f)
                paint.box(h.x,h.h,h.z,h.w+.42f,.31f,h.d+.42f,.52f,.49f,.45f)
            }
            return listOf(surface,paint,buildings,shops,walks).map{it.buildGpuMesh()}
        }
    }
    val roads=mutableListOf<Street>()
    val starts=mutableListOf<Place>()
    val signs=mutableListOf<Place>()
    private val grid=mutableMapOf<Int,Tile>()
    private fun index(a:Float)=floor(a/400f).toInt()
    private fun tile(x:Float,z:Float)=grid.getOrPut(index(x)*1000+index(z)){Tile(index(x),index(z))}
    fun tiles(x:Float,z:Float,r:Float):List<Tile>{
        val out=ArrayList<Tile>()
        for(i in index(x-r)..index(x+r))for(j in index(z-r)..index(z+r))
            grid[i*1000+j]?.let{out.add(it)}
        return out
    }
    fun near(x:Float,z:Float)=tiles(x,z,38f).flatMap{it.walls}
    fun inside(z:Float)=z>2120f
    @Synchronized fun load(input:java.io.InputStream){
        input.bufferedReader().useLines{lines->
            if(roads.isNotEmpty())return@useLines
            lines.forEach{line->
                val p=line.split('|')
                val x=p[1].toFloat();val z=p[2].toFloat()
                when(p[0]){
                    "R"->{
                        val u=p[3].toFloat();val v=p[4].toFloat()
                        val n=ceil(hypot(u-x,v-z)/95f).toInt().coerceAtLeast(1)
                        for(i in 0 until n){
                            val a=x+(u-x)*i/n;val b=z+(v-z)*i/n
                            val road=Street(a,b,x+(u-x)*(i+1)/n,z+(v-z)*(i+1)/n,p[5].toFloat())
                            roads.add(road);tile(a,b).roads.add(road)
                        }
                    }
                    "B"->{
                        val t=tile(x,z)
                        val h=House(x,z,p[3].toFloat(),p[4].toFloat(),p[5].toFloat())
                        t.homes.add(h);t.walls.add(AabbCollider(x-h.w/2,x+h.w/2,z-h.d/2,z+h.d/2))
                    }
                    "S"->starts.add(Place(x,z,p[3].toFloat(),p[4]))
                    else->{
                        val a=Place(x,z,0f,p[3])
                        tile(x,z).names.add(a)
                        if(p[4].toFloat()>=9 && signs.size<42)signs.add(a)
                    }
                }
            }
        }
    }
}

// AI follows directed lane offsets along connected OSM ways, without crossing gaps.
class AharTraffic {
    private val next by lazy { Ahar.roads.filter{it.w>=7 && hypot(it.u-it.x,it.v-it.z)>1}.groupBy{Pair(it.x,it.z)} }
    private val routes=mutableMapOf<TrafficCar,Ahar.Street>()
    private var scan=0f
    private var counter=0
    private val colors=intArrayOf(0xECEFF1,0x90A4AE,0x37474F,0xF9A825,0xB71C1C)
    fun update(cars:MutableList<TrafficCar>,x:Float,z:Float,limit:Int,dt:Float){
        cars.removeAll{it !in routes || hypot(it.x-x,it.z-z)>275}
        while(cars.size>limit)cars.removeAt(cars.lastIndex)
        routes.keys.retainAll(cars)
        scan-=dt
        if(scan<=0 && cars.size<limit){
            scan=.65f
            val roads=Ahar.tiles(x,z,330f).flatMap{it.roads}.filter{
                it.w>=7 && hypot(it.x-x,it.z-z) in 49f..180f && hypot(it.x-it.u,it.z-it.v)>14f
            }.sortedBy{hypot(it.x-x,it.z-z)}
            for(r in roads){
                if(cars.size>=limit)break
                if(cars.any{hypot(it.x-r.x,it.z-r.z)<27})continue
                val h=atan2(r.u-r.x,r.v-r.z)
                val c=TrafficCar(r.x-1.6f*cos(h),r.z+1.6f*sin(h),h,5f,7f+counter%5,colors[counter++%colors.size],4.4f,1.8f,false,false,1f,0f)
                routes[c]=r;cars.add(c)
            }
        }
        for(c in cars){
            val r=routes[c]?:continue
            val angle=atan2(r.u-r.x,r.v-r.z)
            val u=r.u-1.6f*cos(angle)-c.x;val v=r.v+1.6f*sin(angle)-c.z
            if(hypot(u,v)<.75f){
                val road=next[r.u to r.v]?.maxByOrNull{cos(atan2(it.u-it.x,it.v-it.z)-angle)}
                if(road!=null)routes[c]=road else if(hypot(c.x-x,c.z-z)>70)routes.remove(c) else c.speed=0f
                continue
            }
            val yaw=atan2(u,v)
            val a=sin(yaw);val b=cos(yaw)
            fun ahead(px:Float,pz:Float):Boolean{
                val dx=px-c.x;val dz=pz-c.z
                return dx*a+dz*b in .1f..8f && abs(dx*b-dz*a)<2.05f
            }
            if(ahead(x,z)||cars.any{it!==c && ahead(it.x,it.z)}){c.speed=0f;continue}
            c.yawRad=yaw;c.speed=min(c.targetSpeed,c.speed+dt*2.7f)
            val step=min(hypot(u,v),dt*c.speed)
            c.x+=a*step;c.z+=b*step;c.wheelTravel+=step
        }
    }
}
