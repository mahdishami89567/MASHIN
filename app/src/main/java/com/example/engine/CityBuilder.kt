package com.example.engine

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

data class AabbCollider(val minX: Float, val maxX: Float, val minZ: Float, val maxZ: Float)
// Only the ground footprint blocks a car. Keep arms and lamps above the road clear.
internal fun MutableList<AabbCollider>.postBase(x:Float,z:Float,halfWidth:Float) {
    add(AabbCollider(x-halfWidth,x+halfWidth,z-halfWidth,z+halfWidth))
}

data class CylinderCollider(val cx: Float, val cz: Float, val radius: Float)
data class SignPlacement(val x: Float, val y: Float, val z: Float, val yawDeg: Float, val w: Float, val h: Float, val texIndex: Int, val isRoadSign: Boolean = false)
data class LampPosition(val x: Float, val y: Float, val z: Float)
data class CheckpointGate(val x: Float, val z: Float, val yawDeg: Float)
data class MinimapBuilding(val minX: Float, val maxX: Float, val minZ: Float, val maxZ: Float)

class CityScene(
    val lampCenters:List<LampPosition>,
    val shadeMesh: GpuMesh,
    val groundGrassMesh: GpuMesh,
    val roadsMesh: GpuMesh,
    val markingsMesh: GpuMesh,
    val sidewalksMesh: GpuMesh,
    val buildingsMeshA: GpuMesh,
    val buildingsMeshB: GpuMesh,
    val roofsAndTrimMesh: GpuMesh,
    val propsMesh: GpuMesh,
    val foliageMesh: GpuMesh,
    val mountainMesh: GpuMesh,
    val lampBulbsMesh: GpuMesh,
    val signs: List<SignPlacement>,
    val signQuadMesh: GpuMesh,
    val checkpointArchMesh: GpuMesh,
    val garageRoomMesh: GpuMesh,
    val garageFloorMesh: GpuMesh,
    val colliders: List<AabbCollider>,
    val minimapBuildings: List<MinimapBuilding>,
    val roundabout: CylinderCollider,
    val worldHalfSize: Float,
    val gasStationX: Float,
    val gasStationZ: Float,
    val checkpoints: List<CheckpointGate>,
    val roadHalfWidth: Float,
    val ringOffset: Float,
) {
    fun dispose() {
        listOf(
            shadeMesh, groundGrassMesh, roadsMesh, markingsMesh, sidewalksMesh,
            buildingsMeshA, buildingsMeshB, roofsAndTrimMesh, propsMesh,
            foliageMesh, mountainMesh, lampBulbsMesh, signQuadMesh,
            checkpointArchMesh, garageRoomMesh, garageFloorMesh,
        ).forEach { it.dispose() }
    }
}

object CityBuilder {
    val axes=listOf(-500f,-350f,-220f,-105f,0f,105f,220f,350f,500f)
    const val WORLD_HALF = 9200f
    const val ROAD_HALF_W = 11f
    const val RING_OFFSET = 105f

    fun buildCity(): CityScene {
        val grass = MeshBuilder()
        val roads = MeshBuilder()
        val markings = MeshBuilder()
        val sidewalks = MeshBuilder()
        val bldA = MeshBuilder()
        val bldB = MeshBuilder()
        val roofs = MeshBuilder()
        val props = MeshBuilder()
        val foliage = MeshBuilder()
        val mountains = MeshBuilder()
        val lamps = MeshBuilder()

        val colliders = mutableListOf<AabbCollider>()
        val posts = mutableListOf<AabbCollider>()
        val lampCenters=mutableListOf<LampPosition>()
        val miniBlds = mutableListOf<MinimapBuilding>()
        val signs = mutableListOf<SignPlacement>()

        // Large grass base ground plane
        grass.planeY(0f, -0.05f, 0f, WORLD_HALF * 2.5f, WORLD_HALF * 2.5f, 1f, 1f, 1f, 600f, 600f)

        // Asphalt Roads: Central cross boulevards + outer square ring boulevard
        val roadY = 0.0f
        val rw = ROAD_HALF_W * 2f
        val span = 1030f

        // Central N-S avenue (along Z)
        roads.planeY(0f, roadY, 0f, rw, span, 1f, 1f, 1f, 1f, span / 18f)
        // Central E-W avenue (along X) - rotated UV strip using quad
        addRoadStripX(roads, 0f, 0f, span, rw, roadY + 0.004f)

        // Outer Ring Boulevards
        roads.planeY(RING_OFFSET, roadY + 0.002f, 0f, rw, span, 1f, 1f, 1f, 1f, span / 18f)
        roads.planeY(-RING_OFFSET, roadY + 0.002f, 0f, rw, span, 1f, 1f, 1f, 1f, span / 18f)
        addRoadStripX(roads, 0f, RING_OFFSET, span, rw, roadY + 0.006f)
        addRoadStripX(roads, 0f, -RING_OFFSET, span, rw, roadY + 0.006f)

        // Large central roundabout plaza asphalt circle
        val rOuter = 26f
        val rInner = 11.5f
        val segs = 32
        for (i in 0 until segs) {
            val a0 = (i * 2.0 * PI / segs).toFloat()
            val a1 = ((i + 1) * 2.0 * PI / segs).toFloat()
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            roads.quad(
                c0 * rOuter, roadY + 0.01f, s0 * rOuter,
                c1 * rOuter, roadY + 0.01f, s1 * rOuter,
                c1 * (rInner - 0.5f), roadY + 0.01f, s1 * (rInner - 0.5f),
                c0 * (rInner - 0.5f), roadY + 0.01f, s0 * (rInner - 0.5f),
                0.85f, 0.85f, 0.88f, 0f, 0f, 1f, 1f,
            )
            // White outer curb ring
            markings.quad(
                c0 * (rOuter - 0.4f), roadY + 0.02f, s0 * (rOuter - 0.4f),
                c1 * (rOuter - 0.4f), roadY + 0.02f, s1 * (rOuter - 0.4f),
                c1 * (rOuter - 1.0f), roadY + 0.02f, s1 * (rOuter - 1.0f),
                c0 * (rOuter - 1.0f), roadY + 0.02f, s0 * (rOuter - 1.0f),
                0.95f, 0.95f, 0.95f,
            )
        }

        // Roundabout Central Island (Maidan) with Monument Obelisk & Fountain
        sidewalks.cylinderY(0f, -0.05f, 0.35f, 0f, rInner, rInner - 0.25f, 24, 0.82f, 0.80f, 0.78f)
        foliage.cylinderY(0f, 0.35f, 0.42f, 0f, rInner - 1.1f, rInner - 1.1f, 24, 0.25f, 0.58f, 0.28f)
        // Fountain basin (teal Iranian tile)
        props.cylinderY(0f, 0.40f, 1.05f, 0f, 5.8f, 6.0f, 20, 0.08f, 0.56f, 0.68f)
        props.cylinderY(0f, 0.98f, 1.02f, 0f, 5.2f, 5.2f, 20, 0.14f, 0.78f, 0.90f)
        // Iconic stylized arch/monument pillar inspired by Iranian plazas
        props.box(-2.4f, 5.2f, 0f, 1.3f, 9.0f, 2.0f, 0.92f, 0.90f, 0.86f)
        props.box(2.4f, 5.2f, 0f, 1.3f, 9.0f, 2.0f, 0.92f, 0.90f, 0.86f)
        props.box(0f, 9.4f, 0f, 6.2f, 1.8f, 2.2f, 0.94f, 0.92f, 0.88f)
        props.box(0f, 13.0f, 0f, 2.4f, 5.8f, 1.8f, 0.96f, 0.94f, 0.90f)
        props.box(0f, 16.2f, 0f, 2.8f, 0.7f, 2.0f, 0.08f, 0.56f, 0.68f) // turquoise crown
        lamps.box(0f, 10.6f, 0f, 1.2f, 0.5f, 2.3f, 1f, 0.85f, 0.50f)

        // Crosswalks near central roundabout
        val cwOffsets = listOf(30f, -30f)
        for (off in cwOffsets) {
            for (s in -3..3) {
                markings.planeY(s * 2.4f, roadY + 0.025f, off, 1.2f, 4.2f, 0.94f, 0.94f, 0.94f)
                markings.planeY(off, roadY + 0.025f, s * 2.4f, 4.2f, 1.2f, 0.94f, 0.94f, 0.94f)
            }
        }
        Streets.furnish(markings,props,signs)
        // Sidewalks & City Blocks (4 inner quadrants around center)
        val innerQ = listOf(Pair(1f, 1f), Pair(-1f, 1f), Pair(1f, -1f), Pair(-1f, -1f))
        val rng = Random(2026)

        val gasStationX = Streets.gasX
        val gasStationZ = Streets.gasZ

        for ((sx, sz) in innerQ) {
            val minX = if (sx > 0) ROAD_HALF_W + 1.5f else -(RING_OFFSET - ROAD_HALF_W - 1.5f)
            val maxX = if (sx > 0) (RING_OFFSET - ROAD_HALF_W - 1.5f) else -(ROAD_HALF_W + 1.5f)
            val minZ = if (sz > 0) ROAD_HALF_W + 1.5f else -(RING_OFFSET - ROAD_HALF_W - 1.5f)
            val maxZ = if (sz > 0) (RING_OFFSET - ROAD_HALF_W - 1.5f) else -(ROAD_HALF_W + 1.5f)
            val cx = (minX + maxX) * 0.5f
            val cz = (minZ + maxZ) * 0.5f
            val bw = maxX - minX
            val bd = maxZ - minZ

            // Concrete sidewalk platform
            sidewalks.box(cx, if(sx>0 && sz<0)-0.115f else 0.08f, cz, bw, 0.22f, bd, 1f, 1f, 1f, bw / 10f, bd / 10f)

            // SE quadrant (x>0, z<0) hosts the interactive Gas Station!
            if (sx > 0 && sz < 0) {
                buildGasStation(props, roofs, lamps, signs, colliders, miniBlds, gasStationX, gasStationZ)
                // Add a few trees & a showroom building in the back corner
                addBuilding(bldB, roofs, colliders, miniBlds, signs, 76f, -32f, 24f, 16f, 14f, 3, 180f)
                addTree(props, foliage, 24f, -36f)
                addTree(props, foliage, 24f, -54f)
                addTree(props, foliage, 24f, -72f)
                addTree(props, foliage, 42f, -24f)
                continue
            }

            // NW quadrant (x<0, z>0) hosts a lush Iranian City Park / Drift Plaza!
            if (sx < 0 && sz > 0) {
                foliage.planeY(cx, 0.21f, cz, bw - 8f, bd - 8f, 0.30f, 0.54f, 0.28f)
                // Paved courtyard
                sidewalks.planeY(cx, 0.23f, cz, 36f, 36f, 0.86f, 0.84f, 0.80f)
                props.cylinderY(cx, 0.22f, 0.85f, cz, 4.5f, 4.6f, 16, 0.10f, 0.58f, 0.72f)
                for (tx in listOf(-28f, -18f, 18f, 28f)) {
                    for (tz in listOf(-28f, -14f, 14f, 28f)) {
                        addTree(props, foliage, cx + tx, cz + tz)
                    }
                }
                continue
            }

            // Other two quadrants: Rich Iranian urban blocks with shops, Persian signs & apartments!
            val subPositions = listOf(
                Triple(cx - 18f, cz - 18f, 24f),
                Triple(cx + 18f, cz - 18f, 22f),
                Triple(cx - 18f, cz + 18f, 23f),
                Triple(cx + 18f, cz + 18f, 24f),
            )
            subPositions.forEachIndexed { idx, (bx, bz, size) ->
                val h = rng.nextInt(11, 26).toFloat()
                val w = size - rng.nextFloat() * 3f
                val d = size - rng.nextFloat() * 3f
                val useA = (idx + (if (sx > 0) 1 else 0)) % 2 == 0
                val signIdx = (idx + (if (sz > 0) 0 else 2)) % 6
                val signYaw = if (bz < 0) 0f else 180f
                addBuilding(if (useA) bldA else bldB, roofs, colliders, miniBlds, signs, bx, bz, w, d, h, if (idx % 2 == 0) signIdx else null, signYaw)
            }
            addTree(props, foliage, cx, cz - 31f)
            addTree(props, foliage, cx, cz + 31f)
        }

        // Outer ring perimeter buildings for dense skyline feel
        for (c in listOf(-164f,-65f,65f,164f)) {
            for(side in listOf(-1f,1f)){
                addBuilding(bldA,roofs,colliders,miniBlds,signs,c,side*145f,28f,24f,rng.nextInt(12,34).toFloat(),if(c<0)1 else 4,if(side>0)180f else 0f)
                if(kotlin.math.abs(c)<100f)
                    addBuilding(bldB,roofs,colliders,miniBlds,signs,side*146f,c,24f,28f,rng.nextInt(12,34).toFloat(),5,if(side>0)-90f else 90f)
            }
        }
        Districts.build(sidewalks,markings,props,lamps,signs,posts)
        Iran.build(roads,markings,props,bldA,bldB,lamps,signs,colliders,miniBlds,posts)
        for(sig in Districts.signals){
            val x=sig.x;val z=sig.z
            posts.postBase(x,z,.21f)
            props.box(x,.09f,z,.42f,.18f,.42f,.44f,.45f,.45f)
            props.cylinderY(x,0f,3.3f,z,0.09f,0.07f,8,0.22f,0.23f,0.25f)
            props.box(x,3.8f,z,0.42f,1.35f,0.42f,0.06f,0.065f,0.07f)
            val dx=if(sig.yaw==90f).24f else if(sig.yaw==-90f)-.24f else 0f
            val dz=if(sig.yaw==0f).24f else if(sig.yaw==180f)-.24f else 0f
            for(y in listOf(3.43f,3.8f,4.17f)){
                props.box(x+dx,y,z+dz,.27f,.27f,.27f,.12f,.13f,.14f)
            }
        }

        Routes.build(roads,props,mountains)
        // Outer boulevard, local streets and the north tunnel.
        for(axis in listOf(-500f,-350f,-220f,220f,350f,500f)){
            val width=Streets.width(axis)
            roads.planeY(axis,0.001f,0f,width,1030f,1f,1f,1f,1f,42f)
            addRoadStripX(roads,0f,axis,1030f,width,0.005f)
        }
        for(side in listOf(-1f,1f)){
            val x=side*12f
            props.box(x,3.6f,Streets.tunnelZ,1f,7.2f,Streets.tunnelLength,0.37f,0.4f,0.44f)
            colliders.add(AabbCollider(x-0.5f,x+0.5f,242.5f,327.5f))
            for(z in 250..320 step 10) lamps.box(side*7f,6.85f,z.toFloat(),0.45f,0.12f,4f,1f,0.9f,0.72f)
        }
        props.box(0f,7.3f,Streets.tunnelZ,25f,0.8f,Streets.tunnelLength,0.29f,0.32f,0.37f)
        for(x in listOf(-426f,-285f,-165f,-52f,52f,165f,285f,426f))for(z in listOf(-426f,-285f,-165f,-52f,52f,165f,285f,426f)){
            if(kotlin.math.abs(x)<240f && kotlin.math.abs(z)<240f)continue
            if(x==-165f && z==-285f){
                // Municipal open-air parking area with marked spaces and an attendant booth.
                roads.planeY(x,.02f,z,60f,76f,.80f,.81f,.82f,5f,6f)
                for(row in listOf(-26f,26f))for(k in -9..9){
                    markings.planeY(x+k*2.85f,.032f,z+row,.12f,5.5f,.91f,.92f,.9f)
                }
                for(row in listOf(-29f,-23f,23f,29f))
                    markings.planeY(x,.033f,z+row,55f,.13f,.91f,.92f,.9f)
                addBuilding(bldB,roofs,colliders,miniBlds,signs,x+23f,z-18f,4f,5f,3.8f,9,180f)
                for(side in listOf(-1f,1f))for(k in listOf(-18f,0f,18f)){
                    addStreetLamp(lampCenters,posts,props,lamps,x+side*29f,z+k)
                }
                continue
            }
            if(x==285f && z==285f){
                foliage.planeY(x,.03f,z,75f,75f,.25f,.45f,.22f)
                sidewalks.planeY(x,.045f,z,5f,72f,.87f,.85f,.81f)
                sidewalks.planeY(x,.046f,z,72f,5f,.87f,.85f,.81f)
                props.cylinderY(x,.05f,.85f,z,5.2f,5.2f,24,.34f,.5f,.55f)
                for(k in 0..15)addTree(props,foliage,x+36f*cos(k*0.393f),z+36f*sin(k*0.393f))
                continue
            }
            for(side in listOf(-1f,1f)){
                val height=if(z<0f)rng.nextInt(7,15) else rng.nextInt(18,46)
                addBuilding(if(z<0)bldB else bldA,roofs,colliders,miniBlds,signs,x+side*19f,z,30f,53f,height.toFloat(),if(side>0)Districts.places.firstOrNull{it.x==x && it.z==z}?.shop ?: rng.nextInt(4,13) else null,if(z>0)180f else 0f)
            }
        }
        // Street-facing shops with awnings around the outer apartment blocks.
        for(x in listOf(-425f,-285f,-165f,-52f,52f,165f,285f,425f))
            for(z in listOf(-425f,-285f,285f,425f)){
                if((x==285f && z==285f)||(x==-165f && z==-285f))continue
                for(side in listOf(-1f,1f)){
                    val cz=z+side*38f
                    for(i in listOf(-1,1)){
                        val cx=x+i*17f
                        if(colliders.any{it.maxX>cx-15 && it.minX<cx+15 && it.maxZ>cz-8 && it.minZ<cz+8})continue
                        val height=if(z<0)rng.nextInt(6,16) else rng.nextInt(10,27)
                        addBuilding(if(i>0)bldB else bldA,roofs,colliders,miniBlds,signs,cx,cz,28f,14f,height.toFloat(),rng.nextInt(4,13),if(side>0)0f else 180f)
                        props.box(cx,2.65f,cz+side*7.65f,26f,.22f,1.6f,if(i>0).12f else .58f,.28f,.29f)
                        for(k in -2..2)props.box(cx+k*5.3f,1.32f,cz+side*7.11f,.14f,2.64f,.25f,.15f,.16f,.18f)
                    }
                }
            }
        // Street lights along main boulevards
        for (p in listOf(-85f, -55f, 55f, 85f)) {
            addStreetLamp(lampCenters,posts,props, lamps, ROAD_HALF_W + 1.2f, p)
            addStreetLamp(lampCenters,posts,props, lamps, -ROAD_HALF_W - 1.2f, p)
            addStreetLamp(lampCenters,posts,props, lamps, p, ROAD_HALF_W + 1.2f)
            addStreetLamp(lampCenters,posts,props, lamps, p, -ROAD_HALF_W - 1.2f)
        }
        for (p in listOf(-70f, 0f, 70f)) {
            addStreetLamp(lampCenters,posts,props, lamps, RING_OFFSET + ROAD_HALF_W + 1.2f, p)
            addStreetLamp(lampCenters,posts,props, lamps, -RING_OFFSET - ROAD_HALF_W - 1.2f, p)
            addStreetLamp(lampCenters,posts,props, lamps, p, RING_OFFSET + ROAD_HALF_W + 1.2f)
            addStreetLamp(lampCenters,posts,props, lamps, p, -RING_OFFSET - ROAD_HALF_W - 1.2f)
        }

        // Speed bumps along main avenues for visual richness
        for (sbZ in listOf(-60f, 60f)) {
            markings.box(0f, 0.03f, sbZ, ROAD_HALF_W * 1.9f, 0.06f, 0.9f, 0.95f, 0.72f, 0.08f)
        }

        // Alborz-inspired Mountain range horizon ring
        val mSegs = 40
        val mRadius = 9400f
        for (i in 0 until mSegs) {
            val a0 = (i * 2.0 * PI / mSegs).toFloat()
            val a1 = ((i + 1) * 2.0 * PI / mSegs).toFloat()
            val am = (a0 + a1) * 0.5f
            val hPeak = 38f + (sin(i * 1.7f) * 0.5f + 0.5f) * 58f + (cos(i * 0.6f) * 0.5f + 0.5f) * 32f
            val shade = if (i % 2 == 0) 0.44f else 0.39f
            mountains.tri(
                cos(a0) * mRadius, -1f, sin(a0) * mRadius,
                cos(a1) * mRadius, -1f, sin(a1) * mRadius,
                cos(am) * (mRadius + 16f), hPeak, sin(am) * (mRadius + 16f),
                shade * 1.05f, shade * 0.96f, shade * 0.92f,
            )
            // Snow cap on highest peaks
            if (hPeak > 76f) {
                val baseH = hPeak * 0.66f
                mountains.tri(
                    cos(a0) * mRadius * 0.98f + (cos(am) - cos(a0)) * mRadius * 0.6f, baseH, sin(a0) * mRadius * 0.98f + (sin(am) - sin(a0)) * mRadius * 0.6f,
                    cos(a1) * mRadius * 0.98f + (cos(am) - cos(a1)) * mRadius * 0.6f, baseH, sin(a1) * mRadius * 0.98f + (sin(am) - sin(a1)) * mRadius * 0.6f,
                    cos(am) * (mRadius + 15f), hPeak + 0.6f, sin(am) * (mRadius + 15f),
                    0.92f, 0.94f, 0.97f,
                )
            }
        }

        // Reusable sign quad mesh (1x1 centered at origin, facing +Z)
        val signQuad = MeshBuilder()
        signQuad.quadDoubleSided(-0.5f, -0.5f, 0f, 0.5f, -0.5f, 0f, 0.5f, 0.5f, 0f, -0.5f, 0.5f, 0f, 1f, 1f, 1f, 0f, 1f, 1f, 0f)

        // Reusable glowing Time-Trial Checkpoint Arch
        val cpArch = MeshBuilder()
        cpArch.box(-6.5f, 3.2f, 0f, 0.7f, 6.4f, 0.7f, 0f, 0.90f, 1f)
        cpArch.box(6.5f, 3.2f, 0f, 0.7f, 6.4f, 0.7f, 0f, 0.90f, 1f)
        cpArch.box(0f, 6.3f, 0f, 13.7f, 0.8f, 0.9f, 0f, 0.95f, 1f)
        cpArch.planeY(0f, 0.08f, 0f, 12.2f, 2.6f, 0f, 0.95f, 1f)

        // Garage Showroom Environment (dark luxury automotive studio)
        val gRoom = MeshBuilder()
        // Inward-facing workshop walls. Keep UVs upright when orbiting the car.
        for(s in listOf(-1f,1f)){
            val a=8f*s
            gRoom.quad(-a,0f,-a, a,0f,-a, a,5.34f,-a, -a,5.34f,-a,
                1f,1f,1f,0f,1f,1f,0f)
            gRoom.quad(a,0f,-a, a,0f,a, a,5.34f,a, a,5.34f,-a,
                1f,1f,1f,0f,1f,1f,0f)
        }
        val gFloor = MeshBuilder()
        gFloor.planeY(0f, 0.0f, 0f, 16f, 16f, 1f, 1f, 1f, 1f, 1f)

        val checkpoints = listOf(
            CheckpointGate(0f, -35f, 0f),
            CheckpointGate(45f, 0f, 90f),
            CheckpointGate(RING_OFFSET, 48f, 0f),
            CheckpointGate(42f, RING_OFFSET, 90f),
            CheckpointGate(-48f, RING_OFFSET, 90f),
            CheckpointGate(-RING_OFFSET, 30f, 0f),
            CheckpointGate(-RING_OFFSET, -58f, 0f),
            CheckpointGate(-45f, -RING_OFFSET, 90f),
        )

        return CityScene(
            lampCenters=lampCenters,
            shadeMesh = MeshBuilder().apply {
                for(b in miniBlds){
                    val dx=-(b.maxX-b.minX)*0.48f
                    val dz=dx*0.56f
                    val y=0.18f
                    quad(b.minX,y,b.minZ,b.minX+dx,y,b.minZ+dz,b.minX+dx,y,b.maxZ+dz,b.minX,y,b.maxZ)
                    quad(b.maxX,y,b.minZ,b.maxX+dx,y,b.minZ+dz,b.minX+dx,y,b.minZ+dz,b.minX,y,b.minZ)
                }
            }.buildGpuMesh(),
            groundGrassMesh = grass.buildGpuMesh(),
            roadsMesh = roads.buildGpuMesh(),
            markingsMesh = markings.buildGpuMesh(),
            sidewalksMesh = sidewalks.buildGpuMesh(),
            buildingsMeshA = bldA.buildGpuMesh(),
            buildingsMeshB = bldB.buildGpuMesh(),
            roofsAndTrimMesh = roofs.buildGpuMesh(),
            propsMesh = props.buildGpuMesh(),
            foliageMesh = foliage.buildGpuMesh(),
            mountainMesh = mountains.buildGpuMesh(),
            lampBulbsMesh = lamps.buildGpuMesh(),
            signs = signs,
            signQuadMesh = signQuad.buildGpuMesh(),
            checkpointArchMesh = cpArch.buildGpuMesh(),
            garageRoomMesh = gRoom.buildGpuMesh(),
            garageFloorMesh = gFloor.buildGpuMesh(),
            colliders = colliders + posts,
            minimapBuildings = miniBlds,
            roundabout = CylinderCollider(0f, 0f, rInner + 0.5f),
            worldHalfSize = WORLD_HALF,
            gasStationX = gasStationX,
            gasStationZ = gasStationZ,
            checkpoints = checkpoints,
            roadHalfWidth = ROAD_HALF_W,
            ringOffset = RING_OFFSET,
        )
    }

    private fun addRoadStripX(m: MeshBuilder, cx: Float, cz: Float, lengthX: Float, widthZ: Float, y: Float) {
        val hx = lengthX * 0.5f; val hz = widthZ * 0.5f
        val uLen = lengthX / 18f
        m.quad(
            cx - hx, y, cz + hz,
            cx + hx, y, cz + hz,
            cx + hx, y, cz - hz,
            cx - hx, y, cz - hz,
            1f, 1f, 1f,
            0f, 0f, uLen, 1f,
        )
        // Rotate UV via direct triangle emit so asphalt dashes align along X!
        // Note: overwrite wasn't needed; re-emit properly oriented markings instead:
    }

    private fun addBuilding(
        wall: MeshBuilder,
        roof: MeshBuilder,
        colliders: MutableList<AabbCollider>,
        miniBlds: MutableList<MinimapBuilding>,
        signs: MutableList<SignPlacement>,
        cx: Float, cz: Float,
        w: Float, d: Float, h: Float,
        signIdx: Int?, signYawDeg: Float,
    ) {
        wall.box(cx, h * 0.5f, cz, w, h, d, 1f, 1f, 1f, kotlin.math.round(w / 16f).coerceAtLeast(1f), kotlin.math.round(h / 16f).coerceAtLeast(1f))
        // Roof parapet ledge & rooftop water tank / AC unit
        roof.box(cx, h + 0.35f, cz, w + 0.6f, 0.7f, d + 0.6f, 0.42f, 0.44f, 0.46f)
        roof.box(cx - w * 0.18f, h + 1.3f, cz + d * 0.12f, 2.2f, 1.4f, 2.2f, 0.58f, 0.60f, 0.64f)
        roof.cylinderY(cx + w * 0.22f, h + 0.7f, h + 2.4f, cz - d * 0.18f, 0.9f, 0.9f, 10, 0.72f, 0.76f, 0.80f)

        val hw = w * 0.5f; val hd = d * 0.5f
        if(h>7f && w>12f){
            for(side in listOf(-1f,1f)){
                val face=cz+side*(hd+.05f)
                val style=if((kotlin.math.abs(cx+cz).toInt()%3)==0)1 else 0
                var floor=5.7f
                while(floor<h-2f){
                    roof.box(cx,floor-1.22f,face,w*.91f,.17f,.25f,.54f,.53f,.50f)
                    for(k in -2..2){
                        val x=cx+k*w*.174f
                        val ww=w*.057f
                        val f=face+side*.075f
                        roof.quadDoubleSided(x-ww,floor-.79f,face,x+ww,floor-.79f,face,
                            x+ww,floor+.79f,face,x-ww,floor+.79f,face,.20f,.28f,.33f)
                        roof.quadDoubleSided(x-.03f,floor-.79f,f,x+.03f,floor-.79f,f,
                            x+.03f,floor+.79f,f,x-.03f,floor+.79f,f,.59f,.61f,.60f)
                        if(style==1 && k%2==0){
                            roof.box(x,floor-.84f,face+side*.36f,w*.135f,.14f,.72f,.55f,.54f,.51f)
                            roof.box(x,floor-.56f,face+side*.67f,w*.135f,.42f,.08f,.30f,.32f,.33f)
                        }
                    }
                    floor+=3.4f
                }
            }
        }
        colliders.add(AabbCollider(cx - hw, cx + hw, cz - hd, cz + hd))
        miniBlds.add(MinimapBuilding(cx - hw, cx + hw, cz - hd, cz + hd))

        if (signIdx != null) {
            val offset = when (signYawDeg) {
                0f -> Triple(cx, cz + hd + 0.15f, 0f)
                180f -> Triple(cx, cz - hd - 0.15f, 180f)
                90f -> Triple(cx + hw + 0.15f, cz, 90f)
                else -> Triple(cx - hw - 0.15f, cz, -90f)
            }
            val onZ=signYawDeg==0f||signYawDeg==180f
            val facadeW=if(onZ)w else d
            val dir=if(signYawDeg==0f||signYawDeg==90f)1f else -1f
            val span=(facadeW*.80f).coerceAtLeast(8f)
            fun facade(u:Float,y:Float,sx:Float,sy:Float,depth:Float,r:Float,g:Float,b:Float){
                roof.box(offset.first+(if(onZ)u else dir*.12f),y,offset.second+(if(onZ)dir*.12f else u),
                    if(onZ)sx else depth,sy,if(onZ)depth else sx,r,g,b)
            }
            facade(0f,3.85f,span,1.08f,.48f,.20f,.22f,.24f)
            for(i in 0..4){
                val u=(i-2)*span/5
                facade(u,1.56f,span/5-.17f,2.8f,.22f,.14f,.21f,.25f)
                facade(u,0.22f,span/5-.15f,.28f,.34f,.56f,.54f,.50f)
                facade(u,2.95f,span/5-.15f,.13f,.36f,.60f,.61f,.59f)
                facade(u-span/10,1.56f,.12f,3.1f,.37f,.55f,.56f,.55f)
            }
            signs.add(SignPlacement(offset.first+(if(onZ)0f else dir*.42f),3.85f,
                offset.second+(if(onZ)dir*.42f else 0f),offset.third,span*.94f,.91f,signIdx))
        }
    }

    private fun buildGasStation(
        props: MeshBuilder,
        roofs: MeshBuilder,
        lamps: MeshBuilder,
        signs: MutableList<SignPlacement>,
        colliders: MutableList<AabbCollider>,
        miniBlds: MutableList<MinimapBuilding>,
        cx: Float, cz: Float,
    ) {
        // Canopy pillars (green/white Iranian gas station style)
        for (px in listOf(-9f, 9f)) {
            for (pz in listOf(-7f, 7f)) {
                props.box(cx + px, 2.8f, cz + pz, 0.9f, 5.6f, 0.9f, 0.92f, 0.94f, 0.96f)
                colliders.add(AabbCollider(cx + px - 0.5f, cx + px + 0.5f, cz + pz - 0.5f, cz + pz + 0.5f))
            }
        }
        // Canopy roof
        roofs.box(cx, 5.8f, cz, 22f, 0.9f, 18f, 0.12f, 0.52f, 0.24f)
        roofs.box(cx, 6.3f, cz, 22.4f, 0.35f, 18.4f, 0.94f, 0.96f, 0.94f)
        lamps.box(cx, 5.3f, cz, 14f, 0.12f, 10f, 1f, 0.98f, 0.90f)
        // Fuel pump islands
        for (pz in listOf(-3.5f, 3.5f)) {
            props.box(cx, .12f,cz+pz,2.4f,.24f,1.25f,.56f,.59f,.58f)
            props.box(cx, 0.95f, cz + pz, 1.4f, 1.9f, 0.8f, 0.90f, 0.20f, 0.20f)
            props.box(cx,1.37f,cz+pz,.91f,.52f,.84f,.12f,.15f,.17f)
            props.box(cx,1.47f,cz+pz,.62f,.23f,.86f,.57f,.68f,.64f)
            for(s in listOf(-1f,1f)){
                props.box(cx+s*.69f,.84f,cz+pz,.09f,1.32f,.13f,.08f,.09f,.09f)
                props.box(cx+s*.75f,1.29f,cz+pz,.19f,.22f,.13f,.13f,.15f,.15f)
            }
            colliders.add(AabbCollider(cx - 0.8f, cx + 0.8f, cz + pz - 0.5f, cz + pz + 0.5f))
        }
        miniBlds.add(MinimapBuilding(cx - 11f, cx + 11f, cz - 9f, cz + 9f))
        signs.add(SignPlacement(cx, 5.9f, cz - 9.2f, 180f, 11f, 2.1f, 2))
        signs.add(SignPlacement(cx, 5.9f, cz + 9.2f, 0f, 11f, 2.1f, 2))
    }

    private fun addTree(props: MeshBuilder, foliage: MeshBuilder, x: Float, z: Float) {
        props.cylinderY(x, 0f, 3.1f, z, 0.32f, 0.22f, 7, 0.38f, 0.26f, 0.16f)
        val scale=1f+0.18f*sin(x+z)
        for(i in 0..2){
            val a=i*2.1f+x
            val cx=x+cos(a)*0.95f
            val cz=z+sin(a)*0.95f
            val base=2.3f+i*0.56f
            val r=(1.65f-i*0.14f)*scale
            foliage.cylinderY(cx,base,base+r,cz,r*0.44f,r,7,0.105f,0.245f,0.095f,false,true)
            foliage.cylinderY(cx,base+r,base+2.2f*r,cz,r,r*0.36f,7,0.23f,0.41f,0.14f,true,false)
        }
    }

    private fun addStreetLamp(centers:MutableList<LampPosition>,posts: MutableList<AabbCollider>, props: MeshBuilder, lamps: MeshBuilder, x: Float, z: Float) {
        posts.postBase(x,z,.16f)
        props.cylinderY(x, 0f, 6.8f, z, 0.16f, 0.10f, 6, 0.30f, 0.33f, 0.38f)
        val armDir = if (x > 0) -1f else 1f
        props.box(x + armDir * 0.9f, 6.7f, z, 1.8f, 0.16f, 0.18f, 0.30f, 0.33f, 0.38f)
        centers.add(LampPosition(x+armDir*1.6f,6.55f,z))
        lamps.box(x + armDir * 1.6f, 6.55f, z, 0.65f, 0.18f, 0.36f, 1.0f, 0.88f, 0.62f)
    }
}
