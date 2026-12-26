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
            val buildings=MeshBuilder();val shops=MeshBuilder()
            for(r in roads){
                val dx=r.u-r.x;val dz=r.v-r.z
                val len=hypot(dx,dz)
                val u=dx/len;val v=dz/len
                fun band(m:MeshBuilder,from:Float,to:Float,w:Float,y:Float){
                    val x=r.x;val z=r.z
                    m.quad(x+u*from-v*w,y,z+v*from+u*w,x+u*to-v*w,y,z+v*to+u*w,
                        x+u*to+v*w,y,z+v*to-u*w,x+u*from+v*w,y,z+v*from-u*w,
                        1f,1f,1f,0f,0f,(to-from)/12f,1f)
                }
                band(surface,-1.7f,len+1.7f,r.w*.5f,.014f+r.w*.002f)
                if(r.w>=8)for(i in 2 until len.toInt() step 11)band(paint,i.toFloat(),min(i+4f,len),.09f,.055f)
            }
            for(h in homes){
                val m=if(h.h>9)buildings else shops
                m.box(h.x,h.h/2,h.z,h.w,h.h,h.d,1f,1f,1f,h.w/15f,h.h/9f)
                paint.box(h.x,h.h,h.z,h.w+.42f,.31f,h.d+.42f,.52f,.49f,.45f)
            }
            return listOf(surface,paint,buildings,shops).map{it.buildGpuMesh()}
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
