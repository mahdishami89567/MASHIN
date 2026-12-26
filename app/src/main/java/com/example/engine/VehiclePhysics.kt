package com.example.engine

import com.example.data.CarSpec
import com.example.data.ControlInput
import com.example.data.Drivetrain
import com.example.data.GameSettings
import com.example.data.GearboxMode
import com.example.data.TuningLevels
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

class VehiclePhysics(
    var spec: CarSpec,
    var tuning: TuningLevels,
) {
    // World state (+Z forward when yaw = 0, +Y up, +X left)
    var x = 0f
    var y = 0f
    var z = -65f
    var yawRad = 0f
    var vx = 0f
    var vz = 0f
    var yawRate = 0f

    // Visual chassis dynamics
    var pitchDeg = 0f     // + = nose dive (braking), - = squat (accel)
    var rollDeg = 0f      // + = right dip (left turn)
    var steerVisualRad = 0f
    var wheelSpinDeg = 0f

    // Drivetrain state
    var gear = 1          // -1 = R, 0 = N, 1..spec.gears
    var rpm = 850f
    val maxRpm = 6800f
    var turboBoost = 0f
    var nosLevel = 1f     // 0..1
    var nosActive = false
    var fuelLevel = 1f    // 0..1
    var engineTempC = 86f
    var health = 1f       // 0..1
    var engineSwap=0
    var ecu=0

    // Flags / telemetry
    var speedMs = 0f
    var forwardSpeedMs = 0f
    var lateralSpeedMs = 0f
    var slipAngleDeg = 0f
    var isDrifting = false
    var isBraking = false
    var isWheelSpinning = false
    var crashedThisFrame = false
    var crashIntensity = 0f
    var distanceMeters = 0f

    private var accumulator = 0f
    private var shiftCooldown = 0f
    private val fixedDt = 1f / 120f

    fun resetToRoad(spawnX: Float = 0f, spawnZ: Float = -65f, spawnYaw: Float = 0f) {
        x = spawnX; y = 0f; z = spawnZ; yawRad = spawnYaw
        vx = 0f; vz = 0f; yawRate = 0f
        pitchDeg = 0f; rollDeg = 0f
        gear = 1; rpm = 850f
        turboBoost = 0f; crashedThisFrame = false
        speedMs = 0f; forwardSpeedMs = 0f; lateralSpeedMs = 0f
        steerVisualRad = 0f; accumulator = 0f; shiftCooldown = 0f
        slipAngleDeg = 0f; isDrifting = false
    }

    fun repairAndRefuel() {
        health = 1f
        fuelLevel = 1f
        nosLevel = 1f
        engineTempC = 86f
    }

    fun shiftUp() {
        if (gear < spec.gears) {
            gear = if (gear == -1) 0 else gear + 1
            shiftCooldown = 0.25f
        }
    }

    fun shiftDown() {
        if (gear > -1) {
            gear = if (gear == 1) 0 else gear - 1
            shiftCooldown = 0.25f
        }
    }

    fun setReverse() {
        if (abs(forwardSpeedMs) > 1.2f) return
        gear = -1
        shiftCooldown = 0.25f
    }

    // Contacts use the same car poses as the renderer, sampled at the 120 Hz physics rate.
    var obstacles:List<TrafficCar> = emptyList()
    var opponents:List<TrafficCar> = emptyList()

    fun step(
        frameDt: Float,
        input: ControlInput,
        settings: GameSettings,
        colliders: List<AabbCollider>,
        roundabout: CylinderCollider,
        worldHalfSize: Float,
    ) {
        val dt = frameDt.coerceIn(0f, 0.05f)
        crashedThisFrame = false
        crashIntensity = 0f
        accumulator += dt
        var substeps = 0
        while (accumulator >= fixedDt && substeps < 8) {
            fixedStep(fixedDt, input, settings, colliders, roundabout, worldHalfSize)
            accumulator -= fixedDt
            substeps++
        }
    }

    private fun fixedStep(
        dt: Float,
        input: ControlInput,
        settings: GameSettings,
        colliders: List<AabbCollider>,
        roundabout: CylinderCollider,
        worldHalfSize: Float,
    ) {
        if (shiftCooldown > 0f) shiftCooldown -= dt

        val fwdX = sin(yawRad)
        val fwdZ = cos(yawRad)
        val leftX = cos(yawRad)
        val leftZ = -sin(yawRad)

        forwardSpeedMs = vx * fwdX + vz * fwdZ
        lateralSpeedMs = vx * leftX + vz * leftZ
        speedMs = sqrt(vx * vx + vz * vz)
        val speedKmh = speedMs * 3.6f

        // Smooth steering target (-1..1, +1 = left)
        val btnSteer = (if (input.steerLeft) 1f else 0f) - (if (input.steerRight) 1f else 0f)
        val rawSteer = (btnSteer + input.wheelSteer).coerceIn(-1f, 1f)
        // Speed-sensitive steering lock so high-speed driving stays controlled
        val maxSteerRad = 0.695f / (1f + speedKmh * speedKmh * 0.000125f).coerceAtMost(6f)
        val targetSteer = (rawSteer * settings.steeringSensitivity).coerceIn(-1f,1f) * maxSteerRad
        val steerRate = if (abs(rawSteer) > 0.05f) (10.8f-speedKmh*.046f).coerceIn(5f,10.8f)*settings.steeringSensitivity else 13f
        steerVisualRad += (targetSteer - steerVisualRad) * (steerRate * dt).coerceAtMost(1f)

        // Effective tuned vehicle stats
        val amp=when(ecu){1->.91f;2->1.08f;else->1f}
        val effHp = tuning.effectiveHp(when(engineSwap){1->110f;2->180f;else->spec.baseHp})*amp
        val effTorque = tuning.effectiveTorque(when(engineSwap){1->142f;2->255f;else->spec.baseTorqueNm})*amp
        val effMass = tuning.effectiveWeight(spec.weightKg)
        val effTopSpeedMs = tuning.effectiveTopSpeed(spec.topSpeedKmh) / 3.6f
        val effBrake = tuning.effectiveBrake(spec.brakePower)
        val surfaceGrip = settings.weather.gripMultiplier*(if(CityLife.snow(x,z)) .62f else 1f)
        val effGrip = tuning.effectiveGrip(spec.grip) * surfaceGrip * (0.78f + health * 0.22f)

        // Throttle & Reverse / Brake logic
        var throttle = if (settings.fuelEnabled && fuelLevel <= 0.001f) 0f else input.throttle
        var brake = input.brake
        if (settings.gearboxMode == GearboxMode.AUTO) {
            if (brake > 0.1f && forwardSpeedMs < 0.35f && throttle < 0.05f && (!settings.fuelEnabled || fuelLevel>0.001f)) {
                gear = -1
                throttle = brake
                brake = 0f
            } else if (throttle > 0.1f && gear == -1 && forwardSpeedMs < -0.35f) {
                brake=max(brake,throttle)
                throttle=0f
            } else if (throttle > 0.1f && gear == -1) {
                gear = 1
            } else if (gear == 0 && throttle > 0.1f) {
                gear = 1
            }
        }
        isBraking = brake > 0.08f

        // NOS boost
        nosActive = input.nos && nosLevel > 0.02f && throttle > 0.1f && gear >= 1
        if (nosActive) {
            nosLevel = (nosLevel - dt / tuning.nosCapacitySec()).coerceAtLeast(0f)
        } else {
            nosLevel = (nosLevel + dt * 0.03f).coerceAtMost(1f)
        }

        // Gear ratio calculation
        val gearRatio = when (gear) {
            -1 -> -3.1f
            0 -> 0f
            else -> {
                val top = 3.55f
                val bottom = 0.84f
                val t = if (spec.gears > 1) (gear - 1f) / (spec.gears - 1f) else 0f
                (top + (bottom - top) * t) * tuning.finalDriveBias
            }
        }

        // Engine RPM from wheel speed
        val wheelRpm = if (gear == 0) 0f else abs(forwardSpeedMs) / (2f * PI.toFloat() * spec.wheelRadius) * 60f
        val clutchFactor = if (settings.gearboxMode == GearboxMode.MANUAL_CLUTCH) (1f - input.clutch) else 1f
        val targetRpm = if (gear == 0 || clutchFactor < 0.2f) {
            850f + throttle * (maxRpm - 950f)
        } else {
            val coupled = wheelRpm * abs(gearRatio) * 3.85f
            max(850f + throttle * 1400f, coupled).coerceAtMost(maxRpm)
        }
        rpm += (targetRpm - rpm) * (10f * dt).coerceAtMost(1f)

        // Automatic gear shifts
        if (settings.gearboxMode == GearboxMode.AUTO && gear >= 1 && shiftCooldown <= 0f) {
            if (rpm > maxRpm * 0.88f && gear < spec.gears && forwardSpeedMs > 4f) {
                gear++
                shiftCooldown = 0.35f
            } else if (rpm < maxRpm * 0.36f && gear > 1) {
                gear--
                shiftCooldown = 0.35f
            }
        }

        // Turbo spool
        val targetBoost = if (tuning.turbo > 0 && throttle > 0.3f) {
            ((rpm - 2200f) / 3800f).coerceIn(0f, 1f)
        } else 0f
        turboBoost += (targetBoost - turboBoost) * (4.5f * dt).coerceAtMost(1f)

        // Torque curve & Drive force
        val rpmNorm = (rpm / maxRpm).coerceIn(0.1f, 1f)
        val torqueCurve = 0.70f + 0.50f * sin(rpmNorm * PI.toFloat() * 0.9f)
        val nosBoostMult = if (nosActive) 1.48f else 1.0f
        val turboMult = 1f + turboBoost * tuning.turbo * 0.12f
        val engineDamageMult = if (settings.damageEnabled) (0.72f + health * 0.28f) else 1f

        val driveAccelRaw = if (gear == 0) 0f else {
            val effectiveTorqueAtWheels = effTorque * gearRatio * torqueCurve * throttle * clutchFactor * nosBoostMult * turboMult * engineDamageMult
            val forceN = (effectiveTorqueAtWheels * 3.2f) / spec.wheelRadius
            // Ensure brisk acceleration calibrated to power/weight ratio
            val baseAccelBoost = (effHp / (effMass * 0.001f)) * 0.065f
            (forceN / effMass) * 0.65f + (if (gear == -1) -throttle * baseAccelBoost * 0.5f else throttle * baseAccelBoost * 0.65f)
        }

        var longAccel = driveAccelRaw
        // Smooth top-speed limiter
        if (forwardSpeedMs > effTopSpeedMs && longAccel > 0f) {
            longAccel *= (1f - (forwardSpeedMs - effTopSpeedMs) * 0.4f).coerceAtLeast(0f)
        }
        if (forwardSpeedMs < -12f && longAccel < 0f) {
            longAccel = 0f
        }

        // TCS (Traction Control) curbs wheelspin on wet/low grip
        isWheelSpinning = abs(longAccel) > 7.5f * effGrip && throttle > 0.7f
        if (settings.tcsEnabled && isWheelSpinning) {
            longAccel = longAccel.coerceIn(-7.5f * effGrip, 7.5f * effGrip)
        }

        // Brake & Handbrake forces
        val brakeDecel = effBrake * 13.5f * (if (settings.absEnabled) 1.0f else 0.86f)
        if (brake > 0.01f) {
            val sign = if (forwardSpeedMs >= 0f) -1f else 1f
            if (abs(forwardSpeedMs) > 0.25f) {
                longAccel += sign * brakeDecel * brake
            } else {
                vx *= 0.85f; vz *= 0.85f
            }
        }
        if (input.handbrake) {
            val sign = if (forwardSpeedMs >= 0f) -1f else 1f
            if (abs(forwardSpeedMs) > 0.35f) {
                longAccel += sign * 9.5f * surfaceGrip
            } else {
                vx *= 0.7f; vz *= 0.7f
            }
        }

        // Aerodynamic drag + rolling resistance + engine braking
        val aeroDrag = 0.00055f * forwardSpeedMs * abs(forwardSpeedMs) * (effMass / 1100f)
        val rollingRes = 0.32f * forwardSpeedMs.coerceIn(-1f, 1f) + 0.025f * forwardSpeedMs
        val engineBrake = if (throttle < 0.05f && gear != 0 && abs(forwardSpeedMs) > 1f) {
            0.095f * forwardSpeedMs
        } else 0f
        longAccel -= (aeroDrag + rollingRes + engineBrake)

        // Update longitudinal velocity
        var nextFwd = forwardSpeedMs + longAccel * dt
        if ((brake > 0.01f || input.handbrake) && throttle < 0.05f && nextFwd * forwardSpeedMs < 0f) nextFwd = 0f

        // Lateral tire grip / Drift physics
        val isRwd = spec.drivetrain == Drivetrain.RWD
        val driftFactor = when {
            input.handbrake -> 0.20f
            isRwd && throttle > 0.6f && abs(rawSteer) > 0.35f && speedKmh > 25f -> 0.56f
            else -> 1.0f
        }
        val lateralGrip = effGrip * (if (settings.escEnabled) 1.15f else 0.92f) * driftFactor * (if(settings.driftStyle && throttle>.45f && speedMs>6f) .64f else 1f)
        val targetYawRate = if (speedMs > 0.4f) {
            val baseTurn = kotlin.math.tan(steerVisualRad) * (forwardSpeedMs / spec.wheelBase)
            // Handbrake / RWD tail kick
            val oversteer = if (input.handbrake && speedMs > 5f) {
                rawSteer * 1.55f * (if (settings.driftAssist) 1.0f else 1.25f)
            } else if (isRwd && throttle > 0.65f && speedMs > 7f && !settings.escEnabled) {
                rawSteer * 0.62f
            } else 0f
            val maxYaw = ((9.81f * effGrip) / max(speedMs, 2f)).coerceIn(0.10f, 2.8f)
            (baseTurn + oversteer).coerceIn(-maxYaw, maxYaw)
        } else 0f

        yawRate += (targetYawRate - yawRate) * ((if(speedKmh<45f)12f else 8f) * dt).coerceAtMost(1f)
        yawRad += yawRate * dt

        // Dampen lateral slip speed according to tire grip
        // Retain momentum through heading changes, allowing genuine lateral slip.
        var nextLat = lateralSpeedMs * cos(yawRate * dt) - nextFwd * sin(yawRate * dt)
        val latFriction = 5.2f * lateralGrip
        nextLat += (0f - nextLat) * (latFriction * dt).coerceAtMost(1f)

        // Prevent infinite low-speed creep
        if (abs(nextFwd) < 0.08f && throttle < 0.05f && brake > 0.05f) nextFwd = 0f
        if (abs(nextLat) < 0.03f && abs(rawSteer) < 0.05f) nextLat = 0f

        // Reconstruct world velocity using updated heading
        val newFwdX = sin(yawRad)
        val newFwdZ = cos(yawRad)
        val newLeftX = cos(yawRad)
        val newLeftZ = -sin(yawRad)
        vx = newFwdX * nextFwd + newLeftX * nextLat
        vz = newFwdZ * nextFwd + newLeftZ * nextLat

        // Move car
        val dx = vx * dt
        val dz = vz * dt
        x += dx
        z += dz
        distanceMeters += sqrt(dx * dx + dz * dz)

        // Spin wheels
        val wheelCircumference = 2f * PI.toFloat() * spec.wheelRadius
        wheelSpinDeg = (wheelSpinDeg + (nextFwd * dt / wheelCircumference) * 360f) % 360f

        // Compute drift slip angle
        slipAngleDeg = if (speedMs > 4.5f) {
            abs(atan2(nextLat, max(abs(nextFwd), 0.1f)) * (180f / PI.toFloat()))
        } else 0f
        isDrifting = slipAngleDeg > 11f && speedKmh > 22f

        // Chassis body pitch & roll (weight transfer)
        val targetPitch = (-longAccel * 0.34f).coerceIn(-3.8f, 4.4f)
        val latAccel = nextFwd * yawRate
        val targetRoll = (latAccel * 0.42f / spec.suspensionStiffness).coerceIn(-5.2f, 5.2f)
        pitchDeg += (targetPitch - pitchDeg) * (8f * dt).coerceAtMost(1f)
        rollDeg += (targetRoll - rollDeg) * (8f * dt).coerceAtMost(1f)

        // Fuel & engine temperature simulation
        if (settings.fuelEnabled && throttle > 0.05f) {
            val burn = (0.00055f + (rpm / maxRpm) * 0.0012f) * (1f + tuning.turbo * 0.08f) * dt
            fuelLevel = (fuelLevel - burn).coerceAtLeast(0f)
        }
        val targetTemp = 84f + (rpm / maxRpm) * 16f + (if (nosActive) 8f else 0f)
        engineTempC += (targetTemp - engineTempC) * (0.25f * dt).coerceAtMost(1f)

        if(y>0.1f && abs(z)<88f && abs(x-350f)<10f)x=x.coerceIn(343.1f,356.9f)
        y=Routes.elevation(x,z,y)
        // World boundary clamp
        val bound = worldHalfSize - 4f
        if (x > bound) { x = bound; resolveImpact(-1f, 0f, settings) }
        if (x < -bound) { x = -bound; resolveImpact(1f, 0f, settings) }
        if (z > bound) { z = bound; resolveImpact(0f, -1f, settings) }
        if (z < -bound) { z = -bound; resolveImpact(0f, 1f, settings) }

        // Car radius for collision resolution
        val carRadius = (spec.width * 0.56f + spec.length * 0.24f)

        // Roundabout island collision
        val rx = x - roundabout.cx
        val rz = z - roundabout.cz
        val rDist = sqrt(rx * rx + rz * rz)
        val minR = roundabout.radius + carRadius * 0.5f
        if (rDist < minR && rDist > 0.001f) {
            val nx = rx / rDist; val nz = rz / rDist
            x = roundabout.cx + nx * minR
            z = roundabout.cz + nz * minR
            resolveImpact(nx, nz, settings)
        }

        for(c in obstacles)if(hitCar(c,settings))c.speed=0f
        for(c in opponents)hitCar(c,settings)
        for(box in colliders){
            if(x<box.minX-3 || x>box.maxX+3 || z<box.minZ-3 || z>box.maxZ+3)continue
            separate((box.minX+box.maxX)/2,(box.minZ+box.maxZ)/2,0f,
                box.maxX-box.minX,box.maxZ-box.minZ,settings)
        }
        // Solid rock outcrops along the mountain pass, including the offset shoulders.
        if(z in 490f..610f && abs(x)<525f){
            for(i in -500 until 500 step 20){
                val dx=x-i
                if(abs(dx)>20)continue
                val dz=z-Routes.passZ(i.toFloat())-27f
                val distance=sqrt(dx*dx+dz*dz)
                val limit=16f+spec.width*.5f
                if(distance<limit){
                    val nx=if(distance<.001f)0f else dx/distance
                    val nz=if(distance<.001f)-1f else dz/distance
                    x+=nx*(limit-distance);z+=nz*(limit-distance)
                    resolveImpact(nx,nz,settings)
                }
            }
        }
        val radius=sqrt(x*x+z*z)
        if(radius>worldHalfSize+100f){
            val nx=x/radius;val nz=z/radius
            x=nx*(worldHalfSize+100f);z=nz*(worldHalfSize+100f)
            resolveImpact(-nx,-nz,settings)
        }
    }

    fun hitCar(c:TrafficCar,settings:GameSettings):Boolean {
        if(abs(c.x-x)>6 || abs(c.z-z)>6)return false
        if(abs(y-Routes.elevation(c.x,c.z,if(c.axisX)0f else 1f))>2.2f)return false
        return separate(c.x,c.z,c.yawRad,c.width,c.length,settings)
    }

    // Minimum translation along the four separating axes of the two oriented bodies.
    private fun separate(cx:Float,cz:Float,heading:Float,w:Float,l:Float,settings:GameSettings):Boolean{
        val ax=sin(yawRad);val az=cos(yawRad)
        val bx=sin(heading);val bz=cos(heading)
        var depth=Float.MAX_VALUE
        var nx=0f;var nz=0f
        for(i in 0..3){
            val u=when(i){0->ax;1->az;2->bx;else->bz}
            val v=when(i){0->az;1->-ax;2->bz;else->-bx}
            val d=(x-cx)*u+(z-cz)*v
            val overlap=.5f*(spec.length*abs(ax*u+az*v)+spec.width*abs(az*u-ax*v)+
                l*abs(bx*u+bz*v)+w*abs(bz*u-bx*v))-abs(d)
            if(overlap<=0f)return false
            if(overlap<depth){
                depth=overlap
                val side=if(d<0f)-1f else 1f
                nx=u*side;nz=v*side
            }
        }
        x+=nx*(depth+.002f);z+=nz*(depth+.002f)
        resolveImpact(nx,nz,settings)
        forwardSpeedMs=vx*ax+vz*az
        return true
    }

    fun resolveImpact(nx: Float, nz: Float, settings: GameSettings) {
        val vn = vx * nx + vz * nz
        if (vn < 0f) {
            val impactSpeed = -vn
            vx -= (1.35f) * vn * nx
            vz -= (1.35f) * vn * nz
            vx *= 0.80f; vz *= 0.80f
            if (impactSpeed > 2.2f) {
                crashedThisFrame = true
                crashIntensity = max(crashIntensity, (impactSpeed / 22f).coerceIn(0.15f, 1f))
                if (settings.damageEnabled) {
                    health = (health - (impactSpeed * 0.0055f)).coerceAtLeast(0.15f)
                }
            }
        }
    }
}
