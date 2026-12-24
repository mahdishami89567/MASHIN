package com.example.engine

import com.example.data.GameSettings
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class TrafficCar(
    var x: Float,
    var z: Float,
    var yawRad: Float,
    var speed: Float,
    val targetSpeed: Float,
    val colorRgb: Int,
    val length: Float,
    val width: Float,
    val isTaxi: Boolean,
    var axisX: Boolean,
    var dirSign: Float,
    var laneCoord: Float,
    var nearMissCooldown: Float = 0f,
    var wheelTravel: Float = 0f,
)

class TrafficSystem {
    val cars = mutableListOf<TrafficCar>()
    var nearMissEventsThisFrame = 0
        private set
    private var initialized = false

    private val palette = listOf(
        0xECEFF1, // white
        0x90A4AE, // silver
        0xF9A825, // yellow Iranian taxi
        0x1565C0, // blue Nissan pickup
        0x37474F, // charcoal
        0xB71C1C, // dark red
        0x2E7D32, // green
    )

    fun ensureCount(targetCount: Int) {
        if (!initialized) {
            initialized = true
            spawnInitial(targetCount)
            return
        }
        while (cars.size > targetCount) cars.removeAt(cars.lastIndex)
        while (cars.size < targetCount) cars.add(makeCar(cars.size))
    }

    private fun spawnInitial(count: Int) {
        cars.clear()
        for (i in 0 until count) {
            cars.add(makeCar(i))
        }
    }

    private fun makeCar(seedIndex: Int): TrafficCar {
        val rng = Random(seedIndex * 31 + 7)
        val roads = listOf(-105f,105f,220f,-220f,350f,-350f,-500f,500f)
        val axisX = seedIndex % 2 == 0
        val roadCenter = roads[(seedIndex/4) % roads.size]
        val dirSign = if ((seedIndex / 2) % 2 == 0) 1f else -1f
        val laneOffset = dirSign * (if(axisX)1f else -1f) * (Streets.width(roadCenter)*0.25f)
        val laneCoord = roadCenter + laneOffset
        val along = rng.nextFloat() * 260f - 130f
        val x = if (axisX) along else laneCoord
        val z = if (axisX) laneCoord else along
        val yaw = if (axisX) (if (dirSign > 0) Math.PI.toFloat() * 0.5f else -Math.PI.toFloat() * 0.5f)
        else (if (dirSign > 0) 0f else Math.PI.toFloat())
        val col = if(seedIndex%9==0)0xEAF1ED else palette[seedIndex % palette.size]
        val isTaxi = col == 0xF9A825
        val targetSpd = if(abs(roadCenter)==220f)rng.nextFloat()*3f+7f else rng.nextFloat()*5f+10f
        return TrafficCar(
            x = x, z = z, yawRad = yaw,
            speed = targetSpd, targetSpeed = targetSpd,
            colorRgb = col,
            length = if (col == 0x1565C0) 4.6f else 4.1f,
            width = 1.75f,
            isTaxi = isTaxi,
            axisX = axisX, dirSign = dirSign,
            laneCoord = laneCoord,
        )
    }

    private var clock=0f
    // Cross-street red, then brief all-red interval before the next phase; amber clears traffic already inside.
    fun phase(axisX:Boolean):Int {
        val t=if(axisX)clock else (clock+15f)%30f
        return if(t<11f)2 else if(t<13f)1 else 0
    }
    fun green(axisX:Boolean)=phase(axisX)==2

    fun step(dt: Float, player: VehiclePhysics, settings: GameSettings) {
        nearMissEventsThisFrame = 0
        val pSpeed = player.speedMs
        val maxSpan = 510f
        clock=(clock+dt)%30f

        for (i in cars.indices) {
            val c = cars[i]
            if (c.nearMissCooldown > 0f) c.nearMissCooldown -= dt

            // Check distance to player for braking & collision
            val dx = player.x - c.x
            val dz = player.z - c.z
            val dist = sqrt(dx * dx + dz * dz)

            var desiredSpeed = if(c.colorRgb==0xEAF1ED && pSpeed>25f && dist<90f) 29f else c.targetSpeed
            val fwdX = sin(c.yawRad)
            val fwdZ = cos(c.yawRad)
            val dotAhead = dx * fwdX + dz * fwdZ
            val latDist = abs(-dx * fwdZ + dz * fwdX)
            if (dotAhead > 2f && dotAhead < 18f && latDist < 2.8f) {
                desiredSpeed = 0f
            }

            val along=if(c.axisX)c.x else c.z
            val roadCenter=CityBuilder.axes.minByOrNull{abs(it-c.laneCoord)}?:0f
            for(cross in CityBuilder.axes){
                val x=if(c.axisX)cross else roadCenter
                val z=if(c.axisX)roadCenter else cross
                if(x==0f && z==0f || x==350f && z==0f)continue
                val signal=Districts.signalized(x,z)
                val minor=Streets.width(roadCenter)<=Streets.width(cross)
                val conflicting=cars.any { other ->
                    other.axisX!=c.axisX && abs(other.x-x)<Streets.width(x)*.5f+10f &&
                        abs(other.z-z)<Streets.width(z)*.5f+10f
                }
                if(signal && !green(c.axisX) || !signal && minor && conflicting){
                    val gap=(cross-along)*c.dirSign-Streets.width(cross)*.5f-6.3f
                    if(gap in -0.5f..45f)desiredSpeed=minOf(desiredSpeed,maxOf(0f,gap*.78f))
                }
            }
            for(other in cars){
                if(other===c || other.axisX!=c.axisX || other.laneCoord!=c.laneCoord)continue
                val gap=((if(c.axisX)other.x else other.z)-along)*c.dirSign
                if(gap in 0f..30f)desiredSpeed=minOf(desiredSpeed,maxOf(0f,(gap-6f)*0.85f))
            }
            // Smooth accel/brake
            val accelRate = if (desiredSpeed < c.speed) 9f else 4f
            c.speed += (desiredSpeed - c.speed) * (accelRate * dt).coerceAtMost(1f)

            c.wheelTravel += c.speed*dt
            c.x += fwdX * c.speed * dt
            c.z += fwdZ * c.speed * dt

            // Wrap around cleanly at boulevard ends
            if (c.axisX) {
                if (c.x > maxSpan) c.x = -maxSpan
                if (c.x < -maxSpan) c.x = maxSpan
            } else {
                if (c.z > maxSpan) c.z = -maxSpan
                if (c.z < -maxSpan) c.z = maxSpan
            }

            // Collision with player car
            val hitDist = 2.65f
            if (dist < hitDist && dist > 0.01f) {
                val nx = dx / dist
                val nz = dz / dist
                player.x = c.x + nx * hitDist
                player.z = c.z + nz * hitDist
                player.resolveImpact(nx, nz, settings)
                c.speed = 0f
            } else if (dist < 5.2f && pSpeed > 11f && c.nearMissCooldown <= 0f && !player.crashedThisFrame) {
                nearMissEventsThisFrame++
                c.nearMissCooldown = 2.8f
            }
        }
    }
}
