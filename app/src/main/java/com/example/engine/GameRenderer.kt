package com.example.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.SystemClock
import com.example.data.CameraMode
import com.example.data.CarCatalog
import com.example.data.CarCustomization
import com.example.data.CarSpec
import com.example.data.ControlInput
import com.example.data.GameMode
import com.example.data.GameSettings
import com.example.data.HudTelemetry
import com.example.data.TimeOfDay
import com.example.data.TuningLevels
import com.example.data.WeatherType
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.min
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class GameRenderer(
    private val assets:android.content.res.AssetManager,
    private val audioPlayer: EngineAudioPlayer,
    private val onLoadProgress: (Float, String) -> Unit,
    private val onTelemetry: (HudTelemetry) -> Unit,
    private val onCrashVibrate: (Float) -> Unit,
    private val onModeFinished: (GameMode, Int, Long, Int, Float) -> Unit,
    private val onGasStationRefuel: () -> Unit,
) : GLSurfaceView.Renderer {

    private lateinit var litShader: LitShaderProgram
    private lateinit var unlitShader: UnlitShaderProgram
    private val fleet=Fleet(assets)
    private lateinit var skyMesh:GpuMesh
    private lateinit var textures: ProceduralTextures
    private lateinit var city: CityScene
    private lateinit var particles: ParticleSystem
    @Volatile var workshopMode=0
    @Volatile var choosingCar=false
    @Volatile var garageTurntable=false
    private val traffic = TrafficSystem()
    val room = com.example.StreetRoom()
    private lateinit var needle:GpuMesh
    private var viewW=1
    private var viewH=1
    private lateinit var woofer:GpuMesh
    private lateinit var signal:GpuMesh
    private val carModels = LinkedHashMap<String,CarModel>(16,.75f,true)
    private lateinit var trafficSedanModel: CarModel
    private lateinit var trafficPickupModel: CarModel

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val subMatrix = FloatArray(16)
    private val wheelMatrix = FloatArray(16)

    // Volatile state written from UI thread, read cleanly by GL thread
    @Volatile var isGarageMode = true
    @Volatile var isPaused = false
    @Volatile var activeMode = GameMode.FREE_DRIVE
    @Volatile var activeCarSpec: CarSpec = CarCatalog.cars.first()
    @Volatile var activeCustomization = CarCustomization()
    @Volatile var activeTuning = TuningLevels()
    @Volatile var activeSettings = GameSettings()
    @Volatile var controlInput = ControlInput()
    @Volatile var cameraMode = CameraMode.CHASE_CLOSE
    @Volatile var lookBack = false
    @Volatile var headlightsOn = false
    @Volatile var highBeamOn = false
    @Volatile var leftSignal = false
    @Volatile var rightSignal = false
    @Volatile var hazardOn = false
    @Volatile var wipersOn = false
    @Volatile var garageOrbitYawDeg = 46f
    @Volatile var garageOrbitPitchDeg = 9f
    @Volatile var garageZoomDist = 4.88f
    @Volatile var plateDirty = true
    @Volatile private var lastPlateKey = ""

    // Physics & animation state (GL thread only)
    val physics = VehiclePhysics(CarCatalog.cars.first(), TuningLevels())
    private var lastFrameMs = 0L
    private var animTimeSec = 0f
    private var camX = 0f; private var camY = 3.2f; private var camZ = -72f
    private var camLookX = 0f; private var camLookY = 1.1f; private var camLookZ = -65f
    private var camShake = 0f
    private var aspectRatio = 16f / 9f
    private var currentFov = 58f
    private var hudEmitAccum = 0f
    private var fpsFrameCount = 0
    private var fpsAccum = 0f
    private var currentFps = 60

    // Animated panel open angles in garage
    private var hoodAngle = 0f
    private var trunkAngle = 0f
    private var doorAngle = 0f
    private var wiperAngle = 0f

    // Mode tracking state
    private var driftAccumScore = 0f
    private var driftCombo = 1
    private var driftComboTimer = 0f
    private var modeScore = 0
    private var modeTimerSec = 0f
    private var nearMissCount = 0
    private var checkpointIdx = 0
    private var modeFinished = false
    private var refuelCooldown = 0f
    private var statusBanner: String? = null
    private var bannerTimer = 0f
    private var pendingReset = false
    private var pendingRepair = false
    private var pendingModeStart = false
    private var ready = false

    fun requestResetToRoad() { pendingReset = true }
    fun requestRepair() { pendingRepair = true }
    fun requestStartMode(mode: GameMode) {
        activeMode = mode
        pendingModeStart = true
        isPaused = false
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        ready = false
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        onLoadProgress(0.18f, "آماده‌سازی موتور سه‌بعدی...")
        litShader = LitShaderProgram()
        unlitShader = UnlitShaderProgram()

        onLoadProgress(0.42f, "تولید بافت‌های آسفالت، ساختمان و تابلوها...")
        woofer=MeshBuilder().apply{
            box(0f,0f,0f,.88f,.16f,.4f,.048f,.054f,.062f)
            for(x in listOf(-.215f,.215f)){
                cylinderY(x,.078f,.09f,0f,.165f,.165f,24,.64f,.25f,.015f)
                cylinderY(x,.09f,.099f,0f,.15f,.08f,24,.055f,.062f,.068f)
            }
        }.buildGpuMesh()
        rigs=List(4){humanMeshes(it)}
        textures = ProceduralTextures(assets)
        skyMesh=MeshBuilder().apply{box(0f,0f,0f,30f,30f,30f)}.buildGpuMesh()

        onLoadProgress(0.68f, "ساخت شهر سه‌بعدی و میدان‌ها...")
        city = CityBuilder.buildCity()
        needle=MeshBuilder().apply { box(0.024f,0f,0f,0.058f,0.0038f,0.002f) }.buildGpuMesh()
        signal=MeshBuilder().apply { box(0f,0f,0f,0.44f,0.45f,0.44f) }.buildGpuMesh()
        particles = ParticleSystem(260)

        onLoadProgress(0.86f, "بارگذاری مدل‌های خودرو و ترافیک...")
        carModels.clear()
        val initialModel = fleet.load(activeCarSpec)
        carModels[activeCarSpec.id] = initialModel
        trafficSedanModel = carModels.getOrPut("peugeot_405"){fleet.load(CarCatalog.byId("peugeot_405"))}
        trafficPickupModel = fleet.load(CarCatalog.byId("nissan_blue"))

        traffic.ensureCount((activeSettings.graphicsQuality.maxTraffic * activeSettings.trafficDensity).toInt().coerceAtLeast(0))
        physics.spec = activeCarSpec
        physics.tuning = activeTuning
        physics.resetToRoad(-3f, -68f, 0f)
        lastFrameMs = SystemClock.elapsedRealtime()
        ready = true
        onLoadProgress(1.0f, "آماده حرکت!")
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        viewW=width;viewH=height
        aspectRatio = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, currentFov, aspectRatio, 0.18f, activeSettings.graphicsQuality.drawDistance + 160f)
    }

    override fun onDrawFrame(gl: GL10?) {
        if (!ready) return
        val now = SystemClock.elapsedRealtime()
        val rawDt = ((now - lastFrameMs) / 1000f).coerceIn(0.001f, 0.05f)
        lastFrameMs = now
        val dt = if (isPaused && !isGarageMode) 0f else rawDt
        animTimeSec += rawDt

        // FPS tracker
        fpsFrameCount++
        fpsAccum += rawDt
        if (fpsAccum >= 0.5f) {
            currentFps = (fpsFrameCount / fpsAccum).toInt().coerceIn(1, 120)
            fpsFrameCount = 0
            fpsAccum = 0f
        }

        // Lazy build selected car model on GL thread
        val loan=room.table.value.firstOrNull{it.slot==room.slot}?.driven
        val spec = if(!isGarageMode && !loan.isNullOrBlank()) CarCatalog.byId(loan) else activeCarSpec
        val playerModel = carModels.getOrPut(spec.id) { fleet.load(spec) }
        // Release old GPU buffers when browsing the entire showroom.
        if(carModels.size>11){
            val it=carModels.entries.iterator()
            while(it.hasNext() && carModels.size>11){
                val cached=it.next().value
                if(cached!==trafficSedanModel && cached!==playerModel){
                    it.remove()
                    cached.dispose()
                }
            }
        }
        physics.spec = spec
        physics.tuning = activeTuning

        // Update Iranian license plate texture when changed
        val cust = activeCustomization
        physics.engineSwap=cust.swap;physics.ecu=cust.ecu
        textures.lettering(cust.sticker)
        audioPlayer.style=if(cust.swap>0 && cust.soundStyle==0)cust.swap else when(cust.soundStyle){0->if(spec.id.contains("bmw")||spec.id.contains("benz")||spec.id.startsWith("r8"))2 else 1;else->cust.soundStyle-1}
        audioPlayer.pitch=cust.soundPitch*(1f+(spec.id.hashCode()%9)*.009f)
        audioPlayer.gain=cust.soundGain
        audioPlayer.boostBass=cust.bass
        val plateKey = "${cust.plateLeft}|${cust.plateLetter}|${cust.plateMid}|${cust.plateCity}"
        if (plateDirty || plateKey != lastPlateKey) {
            textures.updatePlateTexture(cust.plateLeft, cust.plateLetter, cust.plateMid, cust.plateCity)
            lastPlateKey = plateKey
            plateDirty = false
        }

        // Process UI requests
        if (pendingReset) {
            pendingReset = false
            travel(if(Iran.nearAhar(physics.x,physics.z))0 else -1)
            camShake = 0f
        }
        if (pendingRepair) {
            pendingRepair = false
            physics.repairAndRefuel()
            showBanner("خودرو تعمیر و سوخت‌گیری شد!")
        }
        if (pendingModeStart) {
            pendingModeStart = false
            startModeInternal()
        }

        if (bannerTimer > 0f) {
            bannerTimer -= rawDt
            if (bannerTimer <= 0f) statusBanner = null
        }

        // Animate garage doors/hood/trunk smoothly
        val targetHood = if (isGarageMode && cust.hoodOpen) 52f else 0f
        val targetTrunk = if (isGarageMode && cust.trunkOpen) 48f else 0f
        val targetDoor = if (isGarageMode && cust.doorsOpen) 56f else 0f
        hoodAngle += (targetHood - hoodAngle) * (6f * rawDt).coerceAtMost(1f)
        trunkAngle += (targetTrunk - trunkAngle) * (6f * rawDt).coerceAtMost(1f)
        doorAngle += (targetDoor - doorAngle) * (6f * rawDt).coerceAtMost(1f)

        val rainActive = activeSettings.weather == WeatherType.RAIN
        if (wipersOn || (rainActive && !isGarageMode)) {
            wiperAngle = (sin(animTimeSec * 4.8f) * 0.5f + 0.5f) * 78f
        } else {
            wiperAngle += (0f - wiperAngle) * (6f * rawDt).coerceAtMost(1f)
        }

        // Configure lighting & sky atmosphere
        val env = computeLighting(isGarageMode, activeSettings.timeOfDay, activeSettings.weather, activeSettings.graphicsQuality.drawDistance)
        GLES20.glClearColor(env.skyR, env.skyG, env.skyB, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        if (isGarageMode) {
            audioPlayer.update(false, 850f, 6800f, 0f, false, false, 0f, 0f, 0f)
            renderGarage(playerModel, cust, env, rawDt)
        } else {
            renderDriving(playerModel, cust, env, dt, rawDt)
        }
    }

    @Volatile var arrival=-2
    @Volatile var walking=false
    @Volatile var footRequest=false
    @Volatile var parked=""
    @Volatile var destination:Stop?=null
    @Volatile var ticket:()->Unit={}
    @Volatile var dirt=0f
    @Volatile var washRequested=false
    @Volatile var footX=0f
    @Volatile var footZ=0f
    @Volatile var footYaw=0f
    private var patrol:TrafficCar?=null
    private var timeout=0f
    private val trail=java.util.ArrayDeque<Pair<Float,Float>>()
    private var lastFine=0f
    private var insideJunction=false
    private fun cityStep(dt:Float){
        val p=physics
        if(footRequest){
            footRequest=false
            if(walking){
                if(kotlin.math.hypot(footX-p.x,footZ-p.z)<5)walking=false else showBanner("به خودرو نزدیک شوید")
            }else if(p.speedMs<.8f){
                for(s in listOf(1f,-1f)){
                    footX=p.x+cos(p.yawRad)*2.1f*s;footZ=p.z-sin(p.yawRad)*2.1f*s
                    if(clearFoot(footX,footZ)){
                        footYaw=p.yawRad-s*1.57f;walking=true
                        p.vx=0f;p.vz=0f;p.speedMs=0f;p.yawRate=0f;p.forwardSpeedMs=0f
                        break
                    }
                }
            }
        }
        if(walking){
            val i=controlInput
            footYaw+=dt*2.35f*((if(i.steerLeft)1f else 0f)-(if(i.steerRight)1f else 0f)+i.wheelSteer)
            val step=(i.throttle-i.brake)*dt*3.4f
            val x=footX+sin(footYaw)*step;val z=footZ+cos(footYaw)*step
            if(clearFoot(x,z)){footX=x;footZ=z}
            return
        }
        if(washRequested){washRequested=false;dirt=0f;showBanner("بدنه شسته شد")}
        dirt=min(1f,dirt+p.speedMs*dt*.00012f)
        lastFine-=dt
        val x=CityBuilder.axes.minByOrNull{abs(it-p.x)}?:0f
        val z=CityBuilder.axes.minByOrNull{abs(it-p.z)}?:0f
        val intersection=abs(x-p.x)<Streets.width(x)*.5f && abs(z-p.z)<Streets.width(z)*.5f
        if(intersection && !insideJunction && lastFine<=0 && Districts.signalized(x,z)){
            val red=traffic.phase(abs(p.vx)>abs(p.vz))==0
            if(p.speedMs>25f || (red && p.speedMs>2f)){
                lastFine=24f;ticket()
                showBanner(if(red)"عبور از چراغ قرمز • یک سکه" else "دوربین سرعت • یک سکه")
                if(p.speedMs>20f){
                    val yaw=atan2(p.vx,p.vz)
                    patrol=TrafficCar(p.x-16*sin(yaw),p.z-16*cos(yaw),yaw,20f,30f,0xEAF1ED,4.4f,1.8f,false,false,1f,0f)
                    timeout=22f;trail.clear()
                }
            }
        }
        insideJunction=intersection
        patrol?.let {car->
            timeout-=dt
            val end=trail.peekLast()
            if(end==null || kotlin.math.hypot(end.first-p.x,end.second-p.z)>2f)trail.add(p.x to p.z)
            val target=trail.first
            val dx=target.first-car.x;val dz=target.second-car.z
            val dist=kotlin.math.hypot(dx,dz)
            if(dist<1.6f)trail.removeFirst() else{
                car.yawRad=atan2(dx,dz)
                val step=min(dist,dt*30f)
                car.x+=step*dx/dist;car.z+=step*dz/dist;car.wheelTravel+=step
            }
            if(kotlin.math.hypot(car.x-p.x,car.z-p.z)<5f){
                patrol=null;showBanner("پلیس متوقفت کرد");p.vx=0f;p.vz=0f;p.yawRate=0f
            }else if(timeout<=0){patrol=null;showBanner("پایان تعقیب")}
        }
    }
    private fun clearFoot(x:Float,z:Float):Boolean{
        val dx=x-physics.x;val dz=z-physics.z
        val yaw=physics.yawRad
        if(abs(dx*cos(yaw)-dz*sin(yaw))<physics.spec.width*.5f+.18f &&
            abs(dx*sin(yaw)+dz*cos(yaw))<physics.spec.length*.5f+.18f)return false
        if(kotlin.math.hypot(x,z)<city.roundabout.radius || abs(x)>9199 || abs(z)>9199)return false
        return city.colliders.none{x>it.minX-.27f && x<it.maxX+.27f && z>it.minZ-.27f && z<it.maxZ+.27f}
    }

    private fun travel(index:Int){
        walking=false;patrol=null
        if(index<0)physics.resetToRoad(-3f,-68f,0f)
        else{
            val p=Iran.towns.last()
            val offset=if(room.state.value.online)room.slot*5.5f else 0f
            physics.resetToRoad(p.x-2.5f,p.z-24f+offset,0f)
            showBanner("اهر")
        }
        camX=physics.x-6f*sin(physics.yawRad);camZ=physics.z-6f*cos(physics.yawRad)
        camLookX=physics.x;camLookZ=physics.z
    }
    @Volatile var exitGarage=false
    private var rigs=emptyList<List<GpuMesh>>()
    private val people=mutableListOf<Walker>()
    private fun startModeInternal() {
        walking=false;footRequest=false;patrol=null;lastFine=0f;insideJunction=false;dirt=0f
        people.clear()
        for(i in 0..11)people.add(Walker(if(i%2==0)13.8f else -13.8f,i*12f-80f,if(i%2==0)0f else 3.14159f,i%4))
        for(i in 0..5) people.add(Walker(2350f+if(i%2==0)11f else -11f,1872f+i*7f,0f,i%4,9f))
        if(room.state.value.online) physics.resetToRoad(-6f+4f*(room.slot%4),-68f-8f*(room.slot/4),0f)
        else if(exitGarage && activeMode==GameMode.FREE_DRIVE) physics.resetToRoad(40f,-93f,PI.toFloat())
        else physics.resetToRoad(-3f, -68f, 0f)
        exitGarage=false
        physics.repairAndRefuel()
        driftAccumScore = 0f
        driftCombo = 1
        driftComboTimer = 0f
        modeScore = 0
        nearMissCount = 0
        checkpointIdx = 0
        modeFinished = false
        modeTimerSec = when (activeMode) {
            GameMode.TIME_TRIAL -> 60f
            GameMode.DRIFT -> 90f
            GameMode.TRAFFIC -> 90f
            GameMode.FREE_DRIVE -> 0f
        }
        camX = physics.x - sin(physics.yawRad) * 6.5f
        camY = 2.6f
        camZ = physics.z - cos(physics.yawRad) * 6.5f
        camLookX = physics.x
        camLookY = physics.y + 0.35f
        camLookZ = physics.z + 4.5f
        if(activeMode!=GameMode.FREE_DRIVE) showBanner(activeMode.titleFa)
    }

    private fun renderGarage(model: CarModel, cust: CarCustomization, env: SceneLighting, dt: Float) {
        if(garageTurntable && workshopMode==0)garageOrbitYawDeg=(garageOrbitYawDeg+dt*13f)%360f
        val yawRad = Math.toRadians(if(workshopMode==1) -53.0 else garageOrbitYawDeg.toDouble()).toFloat()
        val pitchRad = Math.toRadians(if(workshopMode==1) 18.0 else garageOrbitPitchDeg.coerceIn(6f, 52f).toDouble()).toFloat()
        val dist = (if(workshopMode==1) 5.25f else if(choosingCar) (garageZoomDist*1.14f).coerceIn(5.15f,7f) else garageZoomDist) * (1.98f/aspectRatio).coerceIn(1f,1.2f)
        val cx = sin(yawRad) * cos(pitchRad) * dist
        val cy = (sin(pitchRad) * dist + 0.85f).coerceAtLeast(0.7f)
        val cz = cos(yawRad) * cos(pitchRad) * dist

        Matrix.perspectiveM(projMatrix, 0, 48f, aspectRatio, 0.2f, 80f)
        if(workshopMode==2){projMatrix[8]=.36f}else if(choosingCar){projMatrix[8]=-.32f;projMatrix[9]=-.18f}
        Matrix.setLookAtM(viewMatrix, 0, cx, cy, cz, 0f, 0.72f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glUseProgram(litShader.programId)
        applyCommonUniforms(env, cx, cy, cz, 0f, 1f, 0f, 0f, 0f, 1f, false, 0.15f)

        // Studio walls & ceiling
        Matrix.setIdentityM(modelMatrix, 0)
        drawLitMesh(city.garageRoomMesh,modelMatrix,1f,1f,1f,false,textures.workshop,0f,-1f,0f,0.48f,0.48f,0.48f,1f)
        drawLitMesh(city.garageFloorMesh,modelMatrix,0.88f,0.9f,0.98f,false,textures.garageFloorTex,0.14f,32f,0.1f,0f,0f,0f,1f)

        // Draw player's customized car centered at origin facing +Z
        drawCar(
            model = model,
            cust = cust,
            worldX = 0f, worldY = 0.06f, worldZ = 0f,
            yawRad = 0f,
            pitchDeg = 0f, rollDeg = 0f,
            wheelSpinDeg = 0f,
            steerRad = 0.18f,
            lightsOn = true, highBeam = false,
            braking = false, reversing = false,
            leftSig = false, rightSig = false,
            wiperDeg = 0f,
            isGarage = true,
        )
    }

    private fun renderDriving(model: CarModel, cust: CarCustomization, env: SceneLighting, dt: Float, rawDt: Float) {
        val settings = activeSettings
        val destination=arrival
        if(destination in -1..0){
            arrival=-2
            if(activeMode==GameMode.FREE_DRIVE)travel(destination)
        }
        val targetTraffic = if(room.state.value.code.isNotEmpty()) 0 else (settings.graphicsQuality.maxTraffic * settings.trafficDensity).toInt().coerceAtLeast(0)
        traffic.ensureCount(targetTraffic)
        val now=SystemClock.elapsedRealtime()
        val nearby=room.peers.values.mapNotNull { peer->
            val age=now-peer.time
            if(age>1200L || abs(peer.x-physics.x)>settings.graphicsQuality.drawDistance ||
                abs(peer.z-physics.z)>settings.graphicsQuality.drawDistance)return@mapNotNull null
            val spec=CarCatalog.byId(peer.model)
            val delta=peer.yaw-peer.oldYaw
            val lead=(age+peer.lag).coerceIn(0L,210L)*.001f
            val turn=(atan2(sin(delta),cos(delta))*1000f/peer.gap).coerceIn(-2f,2f)
            val h=peer.yaw+if(abs(peer.speed)<.35f)0f else turn*lead
            val step=if(abs(peer.speed)<.35f)0f else lead*peer.speed
            val car=TrafficCar(peer.x+sin(h)*step,peer.z+cos(h)*step,h,peer.speed,0f,
                peer.color,spec.length,spec.width,false,abs(sin(h))>.7f,1f,0f,wheelTravel=peer.travel+step)
            peer.model to car
        }
        val solo=activeMode==GameMode.FREE_DRIVE && room.state.value.code.isEmpty()
        val yard=if(solo && abs(physics.x+548)<100 && abs(physics.z+160)<100)
            parked.split(",").filter{it.isNotBlank() && it!=model.spec.id}.take(3).mapIndexed{i,id->
                val spec=CarCatalog.byId(id)
                id to TrafficCar(-548f,-166.75f-i*3.5f,1.57f,0f,0f,spec.defaultColorRgb,spec.length,spec.width,false,true,1f,0f)
            } else emptyList()
        physics.obstacles=if(yard.isEmpty())traffic.cars else traffic.cars+yard.map{it.second}
        physics.opponents=nearby.map{it.second}

        if(dt<=0f || modeFinished)room.send(physics.x,physics.z,physics.yawRad,0f,model.spec.id,cust.bodyColorRgb)
        if (dt > 0f && !modeFinished) {
            val ax=physics.x;val az=physics.z;val speed=physics.forwardSpeedMs
            if(solo)cityStep(dt)
            if(!walking)physics.step(dt, controlInput, settings, city.colliders, city.roundabout, city.worldHalfSize)
            for(p in people)p.step(dt,ax,az,physics.x,physics.z,physics.yawRad,model.spec.width,model.spec.length,speed)
            if(!walking)traffic.step(dt, physics, settings)
            room.send(physics.x,physics.z,physics.yawRad,physics.forwardSpeedMs,model.spec.id,cust.bodyColorRgb)

            if (physics.crashedThisFrame) {
                camShake = (camShake + physics.crashIntensity * 0.42f).coerceAtMost(0.55f)
                audioPlayer.triggerCrash(physics.crashIntensity)
                if (settings.vibrateOnCrash) onCrashVibrate(physics.crashIntensity)
                if (settings.graphicsQuality.particlesEnabled) {
                    particles.emitSparks(physics.x, 0.6f, physics.z, 16)
                }
            }

            // Tire smoke & NOS / Exhaust particles
            if (settings.graphicsQuality.particlesEnabled) {
                val fwdX = sin(physics.yawRad); val fwdZ = cos(physics.yawRad)
                val leftX = cos(physics.yawRad); val leftZ = -sin(physics.yawRad)
                if(physics.speedMs>4f && settings.weather!=WeatherType.RAIN &&
                    abs(physics.x)<510f && abs(physics.z)<510f && CityBuilder.axes.none{abs(physics.x-it)<16f || abs(physics.z-it)<16f} && abs(physics.z-Routes.passZ(physics.x))>7f){
                    particles.emit(physics.x-fwdX*1.5f,physics.y+0.2f,physics.z-fwdZ*1.5f,0.4f,0.94f,-0.2f,0.82f,0.75f,0.63f,0.48f,0.45f)
                }
                if (physics.isDrifting || physics.isWheelSpinning) {
                    val rwX = physics.x - fwdX * (model.spec.wheelBase * 0.5f)
                    val rwZ = physics.z - fwdZ * (model.spec.wheelBase * 0.5f)
                    val hw = model.spec.width * 0.46f
                    particles.emit(rwX + leftX * hw, physics.y+0.18f, rwZ + leftZ * hw, -fwdX * 0.5f, 0.7f, -fwdZ * 0.5f, 0.55f, 0.85f, 0.86f, 0.88f, 0.36f)
                    particles.emit(rwX - leftX * hw, physics.y+0.18f, rwZ - leftZ * hw, -fwdX * 0.5f, 0.7f, -fwdZ * 0.5f, 0.55f, 0.85f, 0.86f, 0.88f, 0.36f)
                }
                if (physics.nosActive) {
                    val exX = physics.x + fwdX * model.exhaustZ + leftX * model.exhaustX
                    val exZ = physics.z + fwdZ * model.exhaustZ + leftZ * model.exhaustX
                    particles.emit(exX, model.spec.clearance + 0.16f, exZ, -fwdX * 5f, 0.2f, -fwdZ * 5f, 0.20f, 0.12f, 0.85f, 1.0f, 0.24f)
                }
            }

            // Gas station proximity auto-refuel prompt / action
            if (refuelCooldown > 0f) refuelCooldown -= dt
            val gdx = physics.x - city.gasStationX
            val gdz = physics.z - city.gasStationZ
            val nearGas = (gdx * gdx + gdz * gdz) < 150f
            if (nearGas && physics.speedMs < 2f && (physics.fuelLevel < 0.92f || physics.health < 0.95f) && refuelCooldown <= 0f) {
                physics.repairAndRefuel()
                refuelCooldown = 6f
                showBanner("سوخت‌گیری و تعمیر کامل انجام شد!")
                onGasStationRefuel()
            }

            updateGameModeLogic(dt)
            particles.step(dt)
        }

        audioPlayer.boostBass=cust.bass
        // Update synthesized engine audio
        audioPlayer.update(
            driving = !walking && !isPaused && !modeFinished,
            rpm = physics.rpm * (1.12f - model.spec.engineLiters * 0.065f).coerceIn(0.82f,1.08f),
            maxRpm = physics.maxRpm,
            throttle = controlInput.throttle,
            drifting = physics.isDrifting,
            horn = controlInput.horn,
            turbo = physics.turboBoost,
            engineVol = settings.engineVolume,
            sfxVol = settings.sfxVolume,
        )

        // Update camera position & dynamic FOV boost
        val speedKmh = physics.speedMs * 3.6f
        val targetFov = if(cameraMode==CameraMode.COCKPIT)69f else (56f + (speedKmh / 240f) * 16f).coerceIn(56f, 74f)
        currentFov += (targetFov - currentFov) * (5f * rawDt).coerceAtMost(1f)
        camShake = (camShake - rawDt * 1.4f).coerceAtLeast(0f)
        if(walking){
            camX=footX;camZ=footZ;camY=Routes.elevation(footX,footZ,camY-1.65f)+1.65f
            camLookX=camX+sin(footYaw);camLookZ=camZ+cos(footYaw);camLookY=camY-.13f
        }else updateDrivingCamera(model, rawDt)

        Matrix.perspectiveM(projMatrix, 0, currentFov, aspectRatio, 0.20f, settings.graphicsQuality.drawDistance + 180f)
        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, camLookX, camLookY, camLookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        val fwdX = sin(physics.yawRad); val fwdZ = cos(physics.yawRad)
        val nightBoost = if (settings.timeOfDay == TimeOfDay.NIGHT || settings.timeOfDay == TimeOfDay.SUNSET) 1f else 0f
        val effectiveHeadlights = headlightsOn || settings.timeOfDay == TimeOfDay.NIGHT
        val wetness = if (settings.weather == WeatherType.RAIN) 0.85f else 0.0f

        GLES20.glUseProgram(litShader.programId)
        applyCommonUniforms(
            env = env,
            camX = camX, camY = camY, camZ = camZ,
            hlX = physics.x + fwdX * (model.spec.length * 0.45f),
            hlY = physics.y + 0.75f,
            hlZ = physics.z + fwdZ * (model.spec.length * 0.45f),
            hDirX = fwdX,
            hDirY = if (highBeamOn) -0.02f else -0.10f,
            hDirZ = fwdZ,
            hlOn = effectiveHeadlights,
            wetness = wetness,
        )

        // Draw Iranian city environment
        Matrix.setIdentityM(modelMatrix, 0)
        drawLitMesh(city.groundGrassMesh, modelMatrix, 1f, 1f, 1f, false, textures.grassTex, 0.04f, 4f, 0f, 0f, 0f, 0f, 1f)
        drawLitMesh(city.roadsMesh, modelMatrix, 1f, 1f, 1f, false, textures.roadTex, 0.18f + wetness * 0.45f, 14f, 0f, 0f, 0f, 0f, 1f)
        drawLitMesh(city.markingsMesh, modelMatrix, 1f, 1f, 1f, true, 0, 0.15f, 8f, 0f, 0f, 0f, 0f, 1f)
        drawLitMesh(city.sidewalksMesh, modelMatrix, 1f, 1f, 1f, false, textures.sidewalkTex, 0.08f, 6f, 0f, 0f, 0f, 0f, 1f)

        if(settings.graphicsQuality.shadowsEnabled && settings.timeOfDay==TimeOfDay.MORNING){
            GLES20.glDepthMask(false)
            GLES20.glDisable(GLES20.GL_CULL_FACE)
            drawLitMesh(city.shadeMesh,modelMatrix,0.04f,0.06f,0.11f,false,0,0f,1f,0f,0f,0f,0f,0.33f)
            GLES20.glEnable(GLES20.GL_CULL_FACE)
            GLES20.glDepthMask(true)
        }
        val bTexA = if (settings.timeOfDay == TimeOfDay.NIGHT) textures.buildingNightTexA else textures.buildingDayTexA
        val bTexB = if (settings.timeOfDay == TimeOfDay.NIGHT) textures.buildingNightTexB else textures.buildingDayTexB
        val bEmissive = if (settings.timeOfDay == TimeOfDay.NIGHT) 0.30f else 0.0f
        drawLitMesh(city.buildingsMeshA, modelMatrix, 1f, 1f, 1f, false, bTexA, 0.10f, 10f, 0f, bEmissive * 0.9f, bEmissive * 0.8f, bEmissive * 0.5f, 1f)
        drawLitMesh(city.buildingsMeshB, modelMatrix, 1f, 1f, 1f, false, bTexB, 0.12f, 12f, 0f, bEmissive * 0.8f, bEmissive * 0.85f, bEmissive * 0.9f, 1f)
        drawLitMesh(city.roofsAndTrimMesh, modelMatrix, 1f, 1f, 1f, true, 0, 0.12f, 8f, 0f, 0f, 0f, 0f, 1f)
        drawLitMesh(city.propsMesh, modelMatrix, 1f, 1f, 1f, true, 0, 0.16f, 10f, 0f, 0f, 0f, 0f, 1f)
        drawLitMesh(city.foliageMesh, modelMatrix, 1f, 1f, 1f, true, 0, 0.04f, 4f, 0f, 0f, 0f, 0f, 1f)
        drawLitMesh(city.mountainMesh, modelMatrix, 1f, 1f, 1f, true, 0, 0.02f, 4f, 0f, 0f, 0f, 0f, 1f)
        drawLitMesh(
            city.lampBulbsMesh, modelMatrix, 1f, 1f, 1f, true, 0, 0.2f, 8f, 0f,
            nightBoost * 1.0f, nightBoost * 0.82f, nightBoost * 0.45f, 1f,
        )

        for(sig in Districts.signals){
            val sx=camX-sig.x;val sz=camZ-sig.z
            if(sx*sx+sz*sz>180f*180f)continue
            val phase=traffic.phase(sig.axisX)
            val dx=if(sig.yaw==90f).39f else if(sig.yaw==-90f)-.39f else 0f
            val dz=if(sig.yaw==0f).39f else if(sig.yaw==180f)-.39f else 0f
            Matrix.setIdentityM(modelMatrix,0)
            Matrix.translateM(modelMatrix,0,sig.x+dx,4.17f-phase*.37f,sig.z+dz)
            Matrix.scaleM(modelMatrix,0,.49f,.49f,.49f)
            drawLitMesh(signal,modelMatrix,.07f,.07f,.07f,false,0,0f,1f,0f,
                if(phase<=1)1f else .02f,if(phase==2)1f else if(phase==1).64f else .02f,.025f,1f)
        }

        // Persian shopfront & road signs
        for (sp in city.signs) {
            val sx=camX-sp.x
            val sz=camZ-sp.z
            val signDistance=minOf(settings.graphicsQuality.drawDistance,if(sp.w>6f)240f else 130f)
            if(sx*sx+sz*sz>signDistance*signDistance)continue
            if(when(sp.yawDeg){180f->sz>0f;0f->sz<0f;90f->sx<0f;else->sx>0f})continue
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, sp.x, sp.y, sp.z)
            Matrix.rotateM(modelMatrix, 0, sp.yawDeg, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, sp.w, sp.h, 1f)
            val tex = if (sp.isRoadSign) textures.roadSignTex[sp.texIndex] else textures.shopSigns[sp.texIndex % textures.shopSigns.size]
            val sigGlow = if (settings.timeOfDay == TimeOfDay.NIGHT) 0.72f else 0.46f
            drawLitMesh(city.signQuadMesh, modelMatrix, 1f, 1f, 1f, false, tex, 0.08f, -1f, 0f, sigGlow, sigGlow, sigGlow, 1f)
        }

        // Active Time-Trial Checkpoint Arch
        if (activeMode == GameMode.TIME_TRIAL && !modeFinished && checkpointIdx < city.checkpoints.size) {
            val cp = city.checkpoints[checkpointIdx]
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, cp.x, 0f, cp.z)
            Matrix.rotateM(modelMatrix, 0, cp.yawDeg, 0f, 1f, 0f)
            drawLitMesh(city.checkpointArchMesh, modelMatrix, 0f, 0.92f, 1f, false, 0, 0.4f, 12f, 0f, 0f, 0.72f, 0.85f, 0.82f)
        }

        patrol?.let{drawSimpleTrafficCar(trafficSedanModel,it,true)}
        destination?.let{
            Matrix.setIdentityM(modelMatrix,0)
            Matrix.translateM(modelMatrix,0,it.x,Routes.elevation(it.x,it.z,0f),it.z)
            drawLitMesh(city.checkpointArchMesh,modelMatrix,1f,.68f,.03f,false,0,.4f,12f,0f,.7f,.45f,.05f,.85f)
        }
        for((id,vehicle) in nearby+yard){
            val remote=carModels.getOrPut(id){fleet.load(CarCatalog.byId(id))}
            drawSimpleTrafficCar(remote,vehicle,effectiveHeadlights)
        }
        for(p in people){
            if(abs(p.x-physics.x)>62 || abs(p.z-physics.z)>62 || (p.dead && p.down>8))continue
            val rig=rigs[p.variant]
            val fall=min(1f,p.down*3.4f)*(if(p.dead)1f else minOf(1f,(3f-p.down)*3f))
            fun limb(k:Int,x:Float,y:Float,angle:Float){
                Matrix.setIdentityM(modelMatrix,0)
                Matrix.translateM(modelMatrix,0,p.x,.03f+fall*.15f,p.z)
                Matrix.rotateM(modelMatrix,0,p.yaw*57.29578f,0f,1f,0f)
                Matrix.rotateM(modelMatrix,0,fall*90f,1f,0f,0f)
                Matrix.translateM(modelMatrix,0,x,y,0f)
                Matrix.rotateM(modelMatrix,0,angle,1f,0f,0f)
                drawLitMesh(rig[k],modelMatrix,1f,1f,1f,true,0,.06f,6f,0f,.09f,.09f,.09f,1f)
            }
            limb(0,0f,0f,0f)
            val stride=sin(p.phase*5f)*(1f-fall)
            for(side in listOf(-1f,1f)){
                limb(1,.102f*side,.93f,side*stride*21)
                limb(2,.217f*side,1.395f,-side*stride*22)
            }
        }
        // Draw AI Traffic cars
        for (tc in traffic.cars) {
            if(abs(tc.x-camX)>settings.graphicsQuality.drawDistance || abs(tc.z-camZ)>settings.graphicsQuality.drawDistance)continue
            val tModel = when(tc.colorRgb){
                0x1565C0 -> trafficPickupModel
                0x90A4AE,0x37474F -> carModels.getOrPut("peugeot_pars"){fleet.load(CarCatalog.byId("peugeot_pars"))}
                0xB71C1C,0xECEFF1 -> carModels.getOrPut("peugeot_206"){fleet.load(CarCatalog.byId("peugeot_206"))}
                else -> trafficSedanModel
            }
            drawSimpleTrafficCar(tModel, tc, effectiveHeadlights)
        }

        // Draw Player car (skip outer shell clipping inside cockpit? keep interior visible!)
        val blinkOn = ((animTimeSec * 2.4f).toInt() % 2 == 0)
        drawCar(
            model = model,
            cust = cust,
            worldX = physics.x, worldY = physics.y, worldZ = physics.z,
            yawRad = physics.yawRad,
            pitchDeg = physics.pitchDeg,
            rollDeg = physics.rollDeg,
            wheelSpinDeg = physics.wheelSpinDeg,
            steerRad = physics.steerVisualRad,
            lightsOn = effectiveHeadlights,
            highBeam = highBeamOn && effectiveHeadlights,
            braking = physics.isBraking,
            reversing = physics.gear == -1,
            leftSig = (leftSignal || hazardOn) && blinkOn,
            rightSig = (rightSignal || hazardOn) && blinkOn,
            wiperDeg = wiperAngle,
            isGarage = false,
        )

        // Particles & Rain
        if (settings.graphicsQuality.particlesEnabled) {
            particles.drawParticles(unlitShader, vpMatrix, camX, camZ)
        }
        if (settings.weather == WeatherType.RAIN) {
            particles.drawRain(unlitShader, vpMatrix, physics.x, physics.z, settings.graphicsQuality.rainCount, rawDt)
        }

        if(cameraMode==CameraMode.COCKPIT && !walking && settings.graphicsQuality!=com.example.data.GraphicsQuality.LOW){
            val w=viewW/5;val h=viewH/8;val x=(viewW-w)/2;val y=viewH-h-6
            GLES20.glEnable(GLES20.GL_SCISSOR_TEST)
            GLES20.glScissor(x-3,y-3,w+6,h+6)
            GLES20.glClearColor(.03f,.035f,.04f,1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            GLES20.glScissor(x,y,w,h)
            GLES20.glViewport(x,y,w,h)
            GLES20.glClearColor(if(nightBoost>0f).08f else .58f,if(nightBoost>0f).1f else .71f,if(nightBoost>0f).17f else .89f,1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            Matrix.perspectiveM(projMatrix,0,33f,w.toFloat()/h,.25f,180f)
            projMatrix[0]*=-1f
            GLES20.glFrontFace(GLES20.GL_CW)
            Matrix.setLookAtM(viewMatrix,0,physics.x,physics.y+1.52f,physics.z,physics.x-fwdX,physics.y+1.42f,physics.z-fwdZ,0f,1f,0f)
            Matrix.multiplyMM(vpMatrix,0,projMatrix,0,viewMatrix,0)
            GLES20.glUseProgram(litShader.programId)
            Matrix.setIdentityM(modelMatrix,0)
            fun mirrorMesh(m:GpuMesh,tex:Int=0)=drawLitMesh(m,modelMatrix,1f,1f,1f,tex==0,tex,.05f,4f,0f,0f,0f,0f,1f)
            mirrorMesh(city.roadsMesh,textures.roadTex);mirrorMesh(city.markingsMesh)
            mirrorMesh(city.buildingsMeshA,bTexA);mirrorMesh(city.buildingsMeshB,bTexB)
            mirrorMesh(city.propsMesh)
            for(tc in traffic.cars+listOfNotNull(patrol))if(abs(tc.x-physics.x)<85 && abs(tc.z-physics.z)<85)
                drawSimpleTrafficCar(if(tc.colorRgb==0x1565C0)trafficPickupModel else trafficSedanModel,tc,effectiveHeadlights)
            for((id,tc) in nearby)carModels[id]?.let{drawSimpleTrafficCar(it,tc,effectiveHeadlights)}
            GLES20.glFrontFace(GLES20.GL_CCW)
            GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
            GLES20.glViewport(0,0,viewW,viewH)
        }
        // Emit HUD telemetry at ~20Hz so UI stays buttery smooth
        hudEmitAccum += rawDt
        if (hudEmitAccum >= 0.05f) {
            hudEmitAccum = 0f
            val gdx = physics.x - city.gasStationX
            val gdz = physics.z - city.gasStationZ
            val hasCp = activeMode == GameMode.TIME_TRIAL && !modeFinished && checkpointIdx < city.checkpoints.size
            val cp = if (hasCp) city.checkpoints[checkpointIdx] else null
            onTelemetry(
                HudTelemetry(
                    speedKmh = (physics.speedMs * 3.6f).toInt(),
                    rpm = physics.rpm,
                    maxRpm = physics.maxRpm,
                    gear = physics.gear,
                    nosPercent = physics.nosLevel,
                    fuelPercent = physics.fuelLevel,
                    engineTempC = physics.engineTempC,
                    healthPercent = physics.health,
                    headlightsOn = effectiveHeadlights,
                    highBeamOn = highBeamOn,
                    leftSignal = leftSignal,
                    rightSignal = rightSignal,
                    hazardOn = hazardOn,
                    wipersOn = wipersOn || settings.weather == WeatherType.RAIN,
                    steeringAngle = physics.steerVisualRad,
                    driftScoreActive = driftAccumScore.toInt(),
                    driftCombo = driftCombo,
                    modeScore = modeScore,
                    modeTimerSec = modeTimerSec,
                    checkpointsPassed = checkpointIdx,
                    checkpointsTotal = city.checkpoints.size,
                    nearMissCount = nearMissCount,
                    distanceSessionKm = physics.distanceMeters / 1000f,
                    fps = currentFps,
                    cameraMode = cameraMode,
                    playerX = if(walking)footX else physics.x,
                    playerZ = if(walking)footZ else physics.z,
                    playerYawRad = if(walking)footYaw else physics.yawRad,
                    nearGasStation = (gdx * gdx + gdz * gdz) < 220f,
                    statusBannerFa = statusBanner,
                    trafficDots = traffic.cars.map { Pair(it.x, it.z) } + room.peers.values.map { Pair(it.x,it.z) },
                    checkpointX = cp?.x ?: destination?.x ?: 0f,
                    checkpointZ = cp?.z ?: destination?.z ?: 0f,
                    hasCheckpoint = hasCp || destination!=null,
                    modeFinished = modeFinished,
                    crashedWarning = physics.crashedThisFrame,
                    isDrifting = physics.isDrifting,
                    isReversing = physics.gear == -1,
                ),
            )
        }
    }

    private fun updateGameModeLogic(dt: Float) {
        when (activeMode) {
            GameMode.FREE_DRIVE -> {
                if (physics.isDrifting) {
                    driftAccumScore += dt * physics.slipAngleDeg * physics.speedMs * 0.4f
                }
            }
            GameMode.DRIFT -> {
                modeTimerSec = (modeTimerSec - dt).coerceAtLeast(0f)
                if (physics.isDrifting) {
                    val pts = dt * physics.slipAngleDeg * physics.speedMs * 1.15f
                    driftAccumScore += pts
                    driftComboTimer = 2.2f
                    if (driftAccumScore > 600 && driftCombo < 2) driftCombo = 2
                    if (driftAccumScore > 1600 && driftCombo < 3) driftCombo = 3
                    if (driftAccumScore > 3000 && driftCombo < 4) driftCombo = 4
                } else {
                    if (driftComboTimer > 0f) {
                        driftComboTimer -= dt
                    } else if (driftAccumScore > 10f) {
                        val banked = (driftAccumScore * driftCombo).toInt()
                        modeScore += banked
                        showBanner("+$banked امتیاز دریفت!")
                        driftAccumScore = 0f
                        driftCombo = 1
                    }
                }
                if (physics.crashedThisFrame && driftAccumScore > 30f) {
                    driftAccumScore = 0f
                    driftCombo = 1
                    showBanner("برخورد! کمبو سوخت")
                }
                if (modeTimerSec <= 0f) {
                    modeScore += (driftAccumScore * driftCombo).toInt()
                    driftAccumScore = 0f
                    modeFinished = true
                    val reward = (modeScore * 4500L).coerceIn(5_000_000L, 160_000_000L)
                    val xp = (modeScore / 20).coerceIn(60, 600)
                    onModeFinished(activeMode, modeScore, reward, xp, 0f)
                }
            }
            GameMode.TRAFFIC -> {
                modeTimerSec = (modeTimerSec - dt).coerceAtLeast(0f)
                if (traffic.nearMissEventsThisFrame > 0) {
                    nearMissCount += traffic.nearMissEventsThisFrame
                    val bonus = (physics.speedMs * 10f).toInt() * traffic.nearMissEventsThisFrame
                    modeScore += bonus
                    showBanner("سبقت نزدیک! +$bonus")
                }
                if (modeTimerSec <= 0f) {
                    modeFinished = true
                    val reward = (modeScore * 6000L + nearMissCount * 2_500_000L).coerceIn(6_000_000L, 180_000_000L)
                    val xp = (modeScore / 15 + nearMissCount * 25).coerceIn(80, 650)
                    onModeFinished(activeMode, modeScore, reward, xp, 0f)
                }
            }
            GameMode.TIME_TRIAL -> {
                modeTimerSec = (modeTimerSec - dt).coerceAtLeast(0f)
                if (checkpointIdx < city.checkpoints.size) {
                    val cp = city.checkpoints[checkpointIdx]
                    val dx = physics.x - cp.x
                    val dz = physics.z - cp.z
                    if (dx * dx + dz * dz < 81f) {
                        checkpointIdx++
                        modeScore += 250
                        modeTimerSec += 9f
                        showBanner("چک‌پوینت $checkpointIdx از ${city.checkpoints.size} (+۹ ثانیه)")
                        if (checkpointIdx >= city.checkpoints.size) {
                            modeFinished = true
                            val elapsed = 60f + (city.checkpoints.size * 9f) - modeTimerSec
                            val reward = 45_000_000L + (modeTimerSec.toLong() * 1_200_000L)
                            onModeFinished(activeMode, modeScore, reward, 320, elapsed.coerceAtLeast(10f))
                        }
                    }
                }
                if (modeTimerSec <= 0f && !modeFinished) {
                    modeFinished = true
                    onModeFinished(activeMode, modeScore, 4_000_000L, 50, 0f)
                }
            }
        }
    }

    private fun updateDrivingCamera(model: CarModel, rawDt: Float) {
        val fwdX = sin(physics.yawRad); val fwdZ = cos(physics.yawRad)
        val leftX = cos(physics.yawRad); val leftZ = -sin(physics.yawRad)
        val lookSign = if (lookBack) -1f else 1f

        val shakeX = if (camShake > 0.01f) (sin(animTimeSec * 52f) * camShake) else 0f
        val shakeY = if (camShake > 0.01f) (cos(animTimeSec * 61f) * camShake * 0.6f) else 0f

        when (cameraMode) {
            CameraMode.CHASE_CLOSE -> {
                val dist = 5.52f
                val tx = physics.x - fwdX * dist * lookSign + shakeX
                val tz = physics.z - fwdZ * dist * lookSign
                val ty = physics.y + 2.38f + shakeY
                val smooth = (7.8f * rawDt).coerceAtMost(1f)
                camX += (tx - camX) * smooth
                camY += (ty - camY) * smooth
                camZ += (tz - camZ) * smooth
                camLookX = physics.x + fwdX * 4.5f * lookSign
                camLookY = physics.y + 0.35f
                camLookZ = physics.z + fwdZ * 4.5f * lookSign
            }
            CameraMode.CHASE_FAR -> {
                val dist = 9.4f
                val tx = physics.x - fwdX * dist * lookSign + shakeX
                val tz = physics.z - fwdZ * dist * lookSign
                val ty = physics.y + 3.9f + shakeY
                val smooth = (6.2f * rawDt).coerceAtMost(1f)
                camX += (tx - camX) * smooth
                camY += (ty - camY) * smooth
                camZ += (tz - camZ) * smooth
                camLookX = physics.x + fwdX * 5.0f * lookSign
                camLookY = physics.y + 1.3f
                camLookZ = physics.z + fwdZ * 5.0f * lookSign
            }
            CameraMode.COCKPIT -> {
                val chassisY = model.spec.clearance + (activeCustomization.frontRideHeight + activeCustomization.rearRideHeight) * 0.5f
                val eyeLocalX = model.steerPivotX - .092f
                val eyeLocalY = chassisY + (model.steerPivotY + .278f).coerceAtMost(model.spec.height-chassisY-.12f)
                val eyeLocalZ = model.steerPivotZ - .62f
                camX = physics.x + fwdX * eyeLocalZ + leftX * eyeLocalX + shakeX * 0.25f
                camY = physics.y + eyeLocalY + shakeY * 0.2f
                camZ = physics.z + fwdZ * eyeLocalZ + leftZ * eyeLocalX
                camLookX = camX + fwdX * 14f * lookSign
                camLookY = camY - 2.48f
                camLookZ = camZ + fwdZ * 14f * lookSign
            }
            CameraMode.HOOD -> {
                val chassisY = model.spec.clearance + activeCustomization.frontRideHeight
                val zOff = model.spec.length * 0.14f
                camX = physics.x + fwdX * zOff + shakeX * 0.3f
                camY = physics.y + chassisY + model.spec.height * 0.64f + shakeY * 0.2f
                camZ = physics.z + fwdZ * zOff
                camLookX = camX + fwdX * 16f * lookSign
                camLookY = camY - 0.55f
                camLookZ = camZ + fwdZ * 16f * lookSign
            }
            CameraMode.BUMPER -> {
                val zOff = model.spec.length * 0.52f
                camX = physics.x + fwdX * zOff + shakeX * 0.3f
                camY = physics.y + 0.56f + shakeY * 0.15f
                camZ = physics.z + fwdZ * zOff
                camLookX = camX + fwdX * 18f * lookSign
                camLookY = physics.y + 0.62f
                camLookZ = camZ + fwdZ * 18f * lookSign
            }
            CameraMode.CINEMATIC -> {
                val orbit = physics.yawRad + 0.92f + sin(animTimeSec * 0.47f)*0.52f
                camX = physics.x + sin(orbit) * 5.6f
                camY = physics.y + 1.32f + sin(animTimeSec * 0.8f) * 0.29f
                camZ = physics.z + cos(orbit) * 5.6f
                camLookX = physics.x
                camLookY = physics.y + 1.0f
                camLookZ = physics.z
            }
        }
        // Soft clamp camera inside city perimeter so it never clips out of bounds
        camX = camX.coerceIn(-city.worldHalfSize + 1f, city.worldHalfSize - 1f)
        camZ = camZ.coerceIn(-city.worldHalfSize + 1f, city.worldHalfSize - 1f)
    }

    private fun drawCar(
        model: CarModel,
        cust: CarCustomization,
        worldX: Float, worldY: Float, worldZ: Float,
        yawRad: Float,
        pitchDeg: Float, rollDeg: Float,
        wheelSpinDeg: Float, steerRad: Float,
        lightsOn: Boolean, highBeam: Boolean,
        braking: Boolean, reversing: Boolean,
        leftSig: Boolean, rightSig: Boolean,
        wiperDeg: Float,
        isGarage: Boolean,
    ) {
        val spec = model.spec
        val bodyCol = rgbToFloats(cust.bodyColorRgb)
        if(!isGarage && dirt>0f)for(i in 0..2)bodyCol[i]=bodyCol[i]*(1f-.43f*dirt)+(.18f-.04f*i)*dirt
        val roofCol = if (cust.roofColorRgb != null) rgbToFloats(cust.roofColorRgb) else bodyCol
        val rimCol = rgbToFloats(cust.rimColorRgb)
        val calCol = rgbToFloats(cust.caliperColorRgb)
        val neonCol = rgbToFloats(cust.neonColorRgb)
        val f = cust.paintFinish
        val avgRide = (cust.frontRideHeight + cust.rearRideHeight) * 0.5f
        val bodyBaseY = (spec.clearance + avgRide).coerceAtLeast(0.06f)
        val rakeDeg = ((cust.frontRideHeight - cust.rearRideHeight) * 18f).coerceIn(-4f, 4f)

        // Base world car transform (ground level)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, worldX, worldY, worldZ)
        Matrix.rotateM(modelMatrix, 0, Math.toDegrees(yawRad.toDouble()).toFloat(), 0f, 1f, 0f)

        // Contact Shadow
        if (activeSettings.graphicsQuality.shadowsEnabled || isGarage) {
            GLES20.glDepthMask(false)
            drawLitMesh(model.shadowQuad, modelMatrix, 0f, 0f, 0f, false, textures.softShadowTex, 0f, 1f, 0f, 0f, 0f, 0f, 0.78f)
            GLES20.glDepthMask(true)
        }
        // Neon underglow
        if (cust.neonEnabled) {
            drawLitMesh(
                model.neonQuad, modelMatrix,
                neonCol[0], neonCol[1], neonCol[2], false, 0,
                0f, 1f, 0f, neonCol[0] * 0.9f, neonCol[1] * 0.9f, neonCol[2] * 0.9f, 0.42f,
            )
        }

        // Elevated suspended chassis matrix (with pitch/roll/ride-height!)
        System.arraycopy(modelMatrix, 0, subMatrix, 0, 16)
        Matrix.translateM(subMatrix, 0, 0f, bodyBaseY, 0f)
        Matrix.rotateM(subMatrix, 0, pitchDeg - rakeDeg, 1f, 0f, 0f)
        Matrix.rotateM(subMatrix, 0, rollDeg, 0f, 0f, 1f)

        val lean=(cust.frontBias+cust.rearBias)*32f
        Matrix.rotateM(subMatrix,0,lean,0f,0f,1f)
        val dent=if(isGarage || !activeSettings.damageEnabled)0f else 1f-physics.health
        GLES20.glUniform1f(litShader.uDent,dent)
        // Main painted body
        drawLitMesh(model.bodyMesh, subMatrix, bodyCol[0], bodyCol[1], bodyCol[2], true, 0, f.specular, f.shininess, f.metallic, 0f, 0f, 0f, 1f)
        if(textures.badge!=0 || cust.seat!=0){
            for(side in listOf(-1f,1f)){
                if(textures.badge!=0){
                    System.arraycopy(subMatrix,0,wheelMatrix,0,16)
                    Matrix.translateM(wheelMatrix,0,side*(spec.width*.5f+.026f),.425f,.265f)
                    Matrix.rotateM(wheelMatrix,0,side*90f,0f,1f,0f)
                    Matrix.scaleM(wheelMatrix,0,.81f,.203f,1f)
                    drawLitMesh(city.signQuadMesh,wheelMatrix,1f,1f,1f,false,textures.badge,0f,-1f,0f,.09f,.09f,.09f,1f)
                }
                if(cust.seat!=0){
                    System.arraycopy(subMatrix,0,wheelMatrix,0,16)
                    Matrix.translateM(wheelMatrix,0,side*spec.width*.20f,model.hoodPivotY*.84f,model.hoodPivotZ-.98f)
                    Matrix.scaleM(wheelMatrix,0,1.04f,if(cust.seat==2)1.62f else 1.33f,.34f)
                    drawLitMesh(signal,wheelMatrix,.56f,if(cust.seat==1).25f else .036f,.06f,false,0,.27f,14f,0f,.03f,0f,0f,1f)
                }
            }
        }
        if(cust.bass && spec.bodyStyle!=com.example.data.CarBodyStyle.PICKUP){
            System.arraycopy(subMatrix,0,wheelMatrix,0,16)
            Matrix.translateM(wheelMatrix,0,0f,.635f,-spec.length*.5f+.54f)
            drawLitMesh(woofer,wheelMatrix,1f,1f,1f,true,0,.36f,20f,0f,.04f,.04f,.04f,1f)
        }
        // Separate roof (dual-tone)
        drawLitMesh(model.roofMesh, subMatrix, roofCol[0], roofCol[1], roofCol[2], true, 0, f.specular, f.shininess, f.metallic, 0f, 0f, 0f, 1f)
        // Dark trim, bumpers, grilles, pillars, exhaust
        drawLitMesh(model.trimMesh, subMatrix, 1f, 1f, 1f, true, 0, 0.25f, 14f, 0.2f, 0f, 0f, 0f, 1f)

        GLES20.glUniform1f(litShader.uDent,0f)
        if(cust.twin){
            System.arraycopy(subMatrix,0,wheelMatrix,0,16)
            Matrix.translateM(wheelMatrix,0,model.exhaustX+0.107f,model.exhaustY,model.exhaustZ)
            Matrix.scaleM(wheelMatrix,0,0.19f,0.19f,0.54f)
            drawLitMesh(signal,wheelMatrix,0.47f,0.5f,0.52f,false,0,0.95f,70f,0.7f,0f,0f,0f,1f)
        }
        // Hinged Hood
        val hoodM = FloatArray(16)
        System.arraycopy(subMatrix, 0, hoodM, 0, 16)
        Matrix.translateM(hoodM, 0, 0f, model.hoodPivotY+dent*0.055f, model.hoodPivotZ)
        Matrix.scaleM(hoodM,0,1f,1f,1f-dent*0.145f)
        Matrix.rotateM(hoodM, 0, -hoodAngle, 1f, 0f, 0f)
        drawLitMesh(model.hoodMesh, hoodM, bodyCol[0], bodyCol[1], bodyCol[2], true, 0, f.specular, f.shininess, f.metallic, 0f, 0f, 0f, 1f)

        // Hinged Trunk
        val trunkM = FloatArray(16)
        System.arraycopy(subMatrix, 0, trunkM, 0, 16)
        Matrix.translateM(trunkM, 0, 0f, model.trunkPivotY, model.trunkPivotZ)
        Matrix.rotateM(trunkM, 0, trunkAngle, 1f, 0f, 0f)
        drawLitMesh(model.trunkMesh, trunkM, bodyCol[0], bodyCol[1], bodyCol[2], true, 0, f.specular, f.shininess, f.metallic, 0f, 0f, 0f, 1f)

        // Hinged Left & Right Doors
        val ldM = FloatArray(16)
        System.arraycopy(subMatrix, 0, ldM, 0, 16)
        Matrix.translateM(ldM, 0, model.doorPivotX, model.doorPivotY, model.doorPivotZ)
        Matrix.rotateM(ldM, 0, -doorAngle, 0f, 1f, 0f)
        drawLitMesh(model.leftDoorMesh, ldM, bodyCol[0], bodyCol[1], bodyCol[2], true, 0, f.specular, f.shininess, f.metallic, 0f, 0f, 0f, 1f)

        val rdM = FloatArray(16)
        System.arraycopy(subMatrix, 0, rdM, 0, 16)
        Matrix.translateM(rdM, 0, -model.doorPivotX, model.doorPivotY, model.doorPivotZ)
        Matrix.rotateM(rdM, 0, doorAngle, 0f, 1f, 0f)
        drawLitMesh(model.rightDoorMesh, rdM, bodyCol[0], bodyCol[1], bodyCol[2], true, 0, f.specular, f.shininess, f.metallic, 0f, 0f, 0f, 1f)

        // Spoilers
        when (cust.spoiler) {
            com.example.data.SpoilerType.LIP -> drawLitMesh(model.spoilerLipMesh, subMatrix, bodyCol[0], bodyCol[1], bodyCol[2], true, 0, f.specular, f.shininess, f.metallic, 0f, 0f, 0f, 1f)
            com.example.data.SpoilerType.GT_WING -> drawLitMesh(model.spoilerGtMesh, subMatrix, 0.12f, 0.13f, 0.16f, true, 0, 0.55f, 36f, 0.4f, 0f, 0f, 0f, 1f)
            com.example.data.SpoilerType.NONE -> {}
        }

        // Interior Cockpit + Rotating Steering Wheel
        drawLitMesh(model.interiorMesh, subMatrix, 1f, 1f, 1f, true, 0, 0.12f, 8f, 0f, 0.065f+neonCol[0]*(if(cust.cabinGlow)0.18f else 0f),0.067f+neonCol[1]*(if(cust.cabinGlow)0.18f else 0f),0.068f+neonCol[2]*(if(cust.cabinGlow)0.18f else 0f),1f)
        val swM = FloatArray(16)
        System.arraycopy(subMatrix, 0, swM, 0, 16)
        Matrix.translateM(swM, 0, model.steerPivotX, model.steerPivotY-.028f, model.steerPivotZ-.069f)
        Matrix.rotateM(swM, 0, -18f, 1f, 0f, 0f) // tilted toward driver
        Matrix.rotateM(swM, 0, -Math.toDegrees(steerRad.toDouble()).toFloat() * 3.8f, 0f, 0f, 1f)
        if(cust.wheelStyle==1)Matrix.scaleM(swM,0,.89f,.89f,.95f)
        val wrap=when(cust.wheelStyle){1->0x982023;2->0xAD663C;else->0xffffff}
        val rim=rgbToFloats(wrap)
        drawLitMesh(model.steeringWheelMesh, swM, rim[0],rim[1],rim[2],cust.wheelStyle==0, 0, 0.25f, 18f, 0.2f, 0f, 0f, 0f, 1f)

        if(!isGarage && cameraMode==CameraMode.COCKPIT){
            val warm=spec.id in setOf("peugeot_405","peugeot_pars","peykan_classic","nissan_blue","paykan_deluxe","peugeot_206")
            System.arraycopy(subMatrix,0,swM,0,16)
            Matrix.translateM(swM,0,model.steerPivotX,model.steerPivotY*1.02f/.94f,model.steerPivotZ+.011f)
            Matrix.rotateM(swM,0,180f,0f,1f,0f)
            Matrix.scaleM(swM,0,.354f,.150f,1f)
            drawLitMesh(city.signQuadMesh,swM,1f,1f,1f,false,textures.gauges[if(warm)1 else 0],.04f,5f,0f,.035f,.04f,.04f,1f)
            for(i in 0..1){
                val dial=if(i==0)physics.speedMs*3.6f/240f else physics.rpm/8000f
                System.arraycopy(subMatrix,0,swM,0,16)
                Matrix.translateM(swM,0,model.steerPivotX+if(i==0)-0.081f else 0.081f,model.steerPivotY*1.02f/0.94f,model.steerPivotZ+0.007f)
                Matrix.rotateM(swM,0,-44f+268f*dial.coerceIn(0f,1f),0f,0f,1f)
                drawLitMesh(needle,swM,0.9f,0.12f,0.04f,false,0,0f,1f,0f,0.74f,0.06f,0f,1f)
            }
        }
        // Animated front wiper
        val wpM = FloatArray(16)
        System.arraycopy(subMatrix, 0, wpM, 0, 16)
        Matrix.translateM(wpM, 0, -0.32f, model.wiperPivotY, model.wiperPivotZ)
        Matrix.rotateM(wpM, 0, wiperDeg, 0f, 0f, 1f)
        drawLitMesh(model.wiperMesh, wpM, 1f, 1f, 1f, true, 0, 0.3f, 12f, 0f, 0f, 0f, 0f, 1f)

        // Lights (emissive control!)
        GLES20.glUniform1f(litShader.uDent,dent)
        val imported=spec.id in Fleet.externalBodies
        val lenses=if(spec.id=="peugeot_405")textures.lamps405 else 0
        val frontLens=if(spec.id in setOf("peugeot_pars","pars_turbo"))textures.parsLens else lenses
        val hlGlow = if(isGarage)0.0f else if (lightsOn) (if (highBeam) 1.55f else 1.15f) else 0.08f
        drawLitMesh(model.headlightsMesh, subMatrix, 1f, 0.98f, 0.90f, true, frontLens, 0.9f, 64f, 0.2f, hlGlow*(if(cust.coolLamp)0.47f else 1f),hlGlow*0.95f,hlGlow*(if(cust.coolLamp)1.5f else 0.80f), 1f)
        val tailGlow = if (lightsOn) 0.55f else 0.05f
        drawLitMesh(model.taillightsMesh, subMatrix, 1f, if(imported && lenses==0)0.05f else 1f, if(imported && lenses==0)0.04f else 1f, true, lenses, 0.5f, 32f, 0f, tailGlow, 0.03f, 0.03f, 1f)
        val brkGlow = if (braking) 1.35f else 0f
        if(!imported || braking)drawLitMesh(model.brakeLightsMesh, subMatrix, 1f, 1f, 1f, true, 0, 0.6f, 32f, 0f, brkGlow, 0.02f, 0.02f, 1f)
        val revGlow = if (reversing) 1.0f else 0f
        if(!imported || reversing)drawLitMesh(model.reverseLightsMesh, subMatrix, 1f, 1f, 1f, true, 0, 0.4f, 24f, 0f, revGlow, revGlow, revGlow, 1f)
        val lSig = if (leftSig) 1.1f else 0f
        val rSig = if (rightSig) 1.1f else 0f
        if(!imported || leftSig)drawLitMesh(model.leftSignalMesh, subMatrix, 1f, 1f, 1f, true, 0, 0.3f, 16f, 0f, lSig, lSig * 0.6f, 0f, 1f)
        if(!imported || rightSig)drawLitMesh(model.rightSignalMesh, subMatrix, 1f, 1f, 1f, true, 0, 0.3f, 16f, 0f, rSig, rSig * 0.6f, 0f, 1f)

        // Iranian License Plates
        drawLitMesh(model.plateFrontMesh, subMatrix, 1f, 1f, 1f, false, textures.plateTex, 0.2f, 12f, 0f, 0.06f, 0.06f, 0.06f, 1f)
        drawLitMesh(model.plateRearMesh, subMatrix, 1f, 1f, 1f, false, textures.plateTex, 0.2f, 12f, 0f, 0.06f, 0.06f, 0.06f, 1f)

        GLES20.glUniform1f(litShader.uDent,0f)
        // 4 Independent Rotating Wheels (with steering pivot on front + camber!)
        val halfTrack = spec.width * 0.5f - spec.wheelWidth * 0.44f + cust.wheelOffset
        val halfWb = spec.wheelBase * 0.5f
        val wheelY = spec.wheelRadius
        val rimMesh = model.rimMeshFor(cust.rimStyle)
        val steerDeg = Math.toDegrees(steerRad.toDouble()).toFloat()

        val wheelPositions = listOf(
            Triple(halfTrack, halfWb, true),   // Front Left
            Triple(-halfTrack, halfWb, true),  // Front Right
            Triple(halfTrack, -halfWb, false), // Rear Left
            Triple(-halfTrack, -halfWb, false),// Rear Right
        )
        for ((wx, wz, isFront) in wheelPositions) {
            System.arraycopy(modelMatrix, 0, wheelMatrix, 0, 16)
            val twist=(cust.frontBias-cust.rearBias)*(if(isFront)1f else -1f)*(if(wx>0f)1f else -1f)
            Matrix.translateM(wheelMatrix,0,wx,wheelY+twist.coerceAtLeast(0f),wz)
            if (isFront) Matrix.rotateM(wheelMatrix, 0, steerDeg, 0f, 1f, 0f)
            // Negative camber tilts top of wheel inward toward car center
            val camberAngle = if (wx > 0f) -cust.camberDeg else cust.camberDeg
            Matrix.rotateM(wheelMatrix, 0, camberAngle, 0f, 0f, 1f)
            Matrix.scaleM(wheelMatrix,0,cust.tyreWidth,1f,1f)
            // Brake caliper stays non-spinning
            drawLitMesh(model.caliperMesh, wheelMatrix, calCol[0], calCol[1], calCol[2], false, 0, 0.4f, 24f, 0.3f, 0f, 0f, 0f, 1f)
            // Tire + Rim rotate around X axle
            Matrix.rotateM(wheelMatrix, 0, wheelSpinDeg, 1f, 0f, 0f)
            drawLitMesh(model.tireMesh, wheelMatrix, 1f, 1f, 1f, true, 0, 0.08f, 6f, 0f, 0f, 0f, 0f, 1f)
            Matrix.scaleM(wheelMatrix,0,1.01f,cust.rimScale,cust.rimScale)
            drawLitMesh(rimMesh, wheelMatrix, rimCol[0], rimCol[1], rimCol[2], true, 0, 0.85f, 64f, 0.72f, 0f, 0f, 0f, 1f)
        }

        // Tinted semi-transparent Glass drawn LAST so interior shows cleanly inside!
        GLES20.glDepthMask(false)
        val tintAlpha = if(!isGarage && cameraMode==CameraMode.COCKPIT) 0.12f else (0.73f + cust.windowTint * 0.25f).coerceIn(0.60f, 0.94f)
        val glassDark = (0.12f - cust.windowTint * 0.08f).coerceAtLeast(0.03f)
        drawLitMesh(model.glassMesh, subMatrix, glassDark, glassDark + 0.04f, glassDark + 0.08f, false, 0, 1.1f, 88f, 0.5f, 0f, 0f, 0f, tintAlpha)
        GLES20.glDepthMask(true)
    }

    private fun drawSimpleTrafficCar(model: CarModel, tc: TrafficCar, headlightsOn: Boolean) {
        val c = rgbToFloats(tc.colorRgb)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tc.x, Routes.elevation(tc.x,tc.z,if(!tc.axisX)1f else 0f), tc.z)
        Matrix.rotateM(modelMatrix, 0, Math.toDegrees(tc.yawRad.toDouble()).toFloat(), 0f, 1f, 0f)

        if (activeSettings.graphicsQuality.shadowsEnabled) {
            GLES20.glDepthMask(false)
            drawLitMesh(model.shadowQuad, modelMatrix, 0f, 0f, 0f, false, textures.softShadowTex, 0f, 1f, 0f, 0f, 0f, 0f, 0.70f)
            GLES20.glDepthMask(true)
        }
        System.arraycopy(modelMatrix, 0, subMatrix, 0, 16)
        Matrix.translateM(subMatrix, 0, 0f, model.spec.clearance, 0f)
        drawLitMesh(model.bodyMesh, subMatrix, c[0], c[1], c[2], false, 0, 0.55f, 36f, 0.25f, 0f, 0f, 0f, 1f)
        drawLitMesh(model.roofMesh, subMatrix, c[0], c[1], c[2], false, 0, 0.55f, 36f, 0.25f, 0f, 0f, 0f, 1f)
        if(model.spec.id in Fleet.externalBodies || model.spec.id in setOf("tara_v4","quick","shahin","tiba","nissan_blue")){
            fun panel(mesh:GpuMesh,x:Float,y:Float,z:Float){
                System.arraycopy(subMatrix,0,wheelMatrix,0,16)
                Matrix.translateM(wheelMatrix,0,x,y,z)
                drawLitMesh(mesh,wheelMatrix,c[0],c[1],c[2],true,0,0.55f,36f,0.25f,0f,0f,0f,1f)
            }
            panel(model.hoodMesh,0f,model.hoodPivotY,model.hoodPivotZ)
            panel(model.trunkMesh,0f,model.trunkPivotY,model.trunkPivotZ)
            panel(model.leftDoorMesh,model.doorPivotX,model.doorPivotY,model.doorPivotZ)
            panel(model.rightDoorMesh,-model.doorPivotX,model.doorPivotY,model.doorPivotZ)
        }
        drawLitMesh(model.trimMesh, subMatrix, 1f, 1f, 1f, true, 0, 0.2f, 10f, 0f, 0f, 0f, 0f, 1f)
        drawLitMesh(model.glassMesh, subMatrix, 0.08f, 0.11f, 0.15f, false, 0, 0.9f, 64f, 0.4f, 0f, 0f, 0f, 0.85f)
        val optics=when(model.spec.id){
            "peugeot_pars","pars_turbo"->textures.parsLens
            "peugeot_405"->textures.lamps405
            else->0
        }
        val hl = if (headlightsOn) 1.0f else 0.05f
        drawLitMesh(model.headlightsMesh, subMatrix, 1f, 0.95f, 0.8f, false, optics, 0.5f, 24f, 0f, hl, hl * 0.9f, hl * 0.7f, 1f)
        val tl = if (headlightsOn || tc.speed < 2f) 0.75f else 0.08f
        drawLitMesh(model.taillightsMesh, subMatrix, 1f, 0.08f, 0.08f, false, 0, 0.4f, 16f, 0f, tl, 0.02f, 0.02f, 1f)

        if(tc.colorRgb==0xEAF1ED){
            for(side in listOf(-1f,1f)){
                System.arraycopy(modelMatrix,0,wheelMatrix,0,16)
                Matrix.translateM(wheelMatrix,0,side*0.208f,model.spec.height+0.063f,0f)
                Matrix.scaleM(wheelMatrix,0,0.91f,0.25f,0.44f)
                val flash=if(sin(animTimeSec*16f)*side>0f)1f else 0.12f
                drawLitMesh(signal,wheelMatrix,0.07f,0.07f,0.09f,false,0,0.6f,24f,0f,if(side>0)flash else 0f,0f,if(side<0)flash else 0f,1f)
            }
        }
        val ht = model.spec.width * 0.46f
        val hw = model.spec.wheelBase * 0.5f
        for ((wx, wz) in listOf(Pair(ht, hw), Pair(-ht, hw), Pair(ht, -hw), Pair(-ht, -hw))) {
            System.arraycopy(modelMatrix, 0, wheelMatrix, 0, 16)
            Matrix.translateM(wheelMatrix, 0, wx, model.spec.wheelRadius, wz)
            Matrix.rotateM(wheelMatrix,0,tc.wheelTravel*57.29578f/model.spec.wheelRadius,1f,0f,0f)
            drawLitMesh(if(model.spec.id in setOf("peugeot_pars","pars_turbo"))model.rimMultiSpokeMesh else model.rimSteelMesh,wheelMatrix,0.65f,0.67f,0.71f,true,0,0.6f,45f,0.5f,0f,0f,0f,1f)
            drawLitMesh(model.tireMesh, wheelMatrix, 0.12f, 0.12f, 0.13f, false, 0, 0.08f, 6f, 0f, 0f, 0f, 0f, 1f)
        }
    }

    private fun drawLitMesh(
        mesh: GpuMesh,
        modelM: FloatArray,
        r: Float, g: Float, b: Float,
        useVertColor: Boolean,
        texId: Int,
        specStrength: Float, shininess: Float, metallic: Float,
        emR: Float, emG: Float, emB: Float,
        alpha: Float,
    ) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelM, 0)
        GLES20.glUniformMatrix4fv(litShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(litShader.uModel, 1, false, modelM, 0)
        GLES20.glUniform3f(litShader.uColor, r, g, b)
        GLES20.glUniform1f(litShader.uUseVertexColor, if (useVertColor) 1f else 0f)
        if (texId != 0) {
            GLES20.glUniform1f(litShader.uUseTexture, 1f)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
            GLES20.glUniform1i(litShader.uTexture, 0)
        } else {
            GLES20.glUniform1f(litShader.uUseTexture, 0f)
        }
        GLES20.glUniform1f(litShader.uSpecularStrength, specStrength)
        GLES20.glUniform1f(litShader.uShininess, shininess)
        GLES20.glUniform1f(litShader.uMetallic, metallic)
        GLES20.glUniform3f(litShader.uEmissive, emR, emG, emB)
        GLES20.glUniform1f(litShader.uAlpha, alpha)
        mesh.drawLit(litShader)
    }

    private fun applyCommonUniforms(
        env: SceneLighting,
        camX: Float, camY: Float, camZ: Float,
        hlX: Float, hlY: Float, hlZ: Float,
        hDirX: Float, hDirY: Float, hDirZ: Float,
        hlOn: Boolean,
        wetness: Float,
    ) {
        GLES20.glUniform3f(litShader.uLightDir, env.lightDirX, env.lightDirY, env.lightDirZ)
        GLES20.glUniform3f(litShader.uLightColor, env.lightR, env.lightG, env.lightB)
        GLES20.glUniform3f(litShader.uAmbientColor, env.ambR, env.ambG, env.ambB)
        GLES20.glUniform3f(litShader.uGroundBounceColor, env.gndR, env.gndG, env.gndB)
        GLES20.glUniform3f(litShader.uCameraPos, camX, camY, camZ)
        GLES20.glUniform3f(litShader.uFogColor, env.skyR, env.skyG, env.skyB)
        GLES20.glUniform1f(litShader.uFogStart, env.fogStart)
        GLES20.glUniform1f(litShader.uFogEnd, env.fogEnd)
        GLES20.glUniform3f(litShader.uHeadlightPos, hlX, hlY, hlZ)
        GLES20.glUniform3f(litShader.uHeadlightDir, hDirX, hDirY, hDirZ)
        GLES20.glUniform1f(litShader.uHeadlightOn, if (hlOn) 1f else 0f)
        GLES20.glUniform1f(litShader.uWetness, wetness)
        fun environment(texture:Int){
            GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,texture)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        }
        environment(if(isGarageMode) textures.studioTex else textures.skyTex)
        GLES20.glUniform1i(litShader.uEnv,1)
        GLES20.glUniform1f(litShader.uBackdrop,if(isGarageMode)2f else 1f)
        Matrix.setIdentityM(modelMatrix,0)
        Matrix.translateM(modelMatrix,0,camX,camY,camZ)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        drawLitMesh(skyMesh,modelMatrix,1f,1f,1f,false,0,0f,1f,0f,0f,0f,0f,1f)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)
        GLES20.glUniform1f(litShader.uBackdrop,0f)
        if(!isGarageMode)environment(textures.urbanTex)
    }

    private fun showBanner(text: String) {
        statusBanner = text
        bannerTimer = 2.6f
    }

    private data class SceneLighting(
        val skyR: Float, val skyG: Float, val skyB: Float,
        val lightDirX: Float, val lightDirY: Float, val lightDirZ: Float,
        val lightR: Float, val lightG: Float, val lightB: Float,
        val ambR: Float, val ambG: Float, val ambB: Float,
        val gndR: Float, val gndG: Float, val gndB: Float,
        val fogStart: Float, val fogEnd: Float,
    )

    private fun computeLighting(garage: Boolean, time: TimeOfDay, weather: WeatherType, drawDist: Float): SceneLighting {
        if (garage) {
            return SceneLighting(
                skyR = 0.05f, skyG = 0.06f, skyB = 0.09f,
                lightDirX = 0.45f, lightDirY = 0.85f, lightDirZ = 0.55f,
                lightR = 0.87f, lightG = 0.86f, lightB = 0.84f,
                ambR = 0.42f, ambG = 0.46f, ambB = 0.55f,
                gndR = 0.12f, gndG = 0.13f, gndB = 0.18f,
                fogStart = 18f, fogEnd = 48f,
            )
        }
        val base = when (time) {
            TimeOfDay.MORNING -> SceneLighting(0.62f, 0.76f, 0.92f, 0.7f, 0.55f, 0.4f, 0.95f, 0.90f, 0.82f, 0.45f, 0.50f, 0.60f, 0.24f, 0.22f, 0.20f, drawDist * 0.45f, drawDist)
            TimeOfDay.NOON -> SceneLighting(0.46f, 0.72f, 0.96f, 0.3f, 0.95f, 0.25f, 1.05f, 1.03f, 0.98f, 0.48f, 0.56f, 0.66f, 0.28f, 0.26f, 0.24f, drawDist * 0.52f, drawDist)
            TimeOfDay.SUNSET -> SceneLighting(0.86f, 0.48f, 0.32f, -0.78f, 0.28f, 0.55f, 1.05f, 0.66f, 0.42f, 0.42f, 0.34f, 0.42f, 0.24f, 0.16f, 0.14f, drawDist * 0.38f, drawDist * 0.95f)
            TimeOfDay.NIGHT -> SceneLighting(0.04f, 0.06f, 0.12f, -0.3f, 0.85f, 0.45f, 0.26f, 0.32f, 0.46f, 0.16f, 0.19f, 0.28f, 0.08f, 0.08f, 0.10f, drawDist * 0.28f, drawDist * 0.80f)
        }
        return when (weather) {
            WeatherType.CLEAR -> base
            WeatherType.CLOUDY -> base.copy(skyR = base.skyR * 0.78f, skyG = base.skyG * 0.80f, skyB = base.skyB * 0.84f, lightR = base.lightR * 0.72f, lightG = base.lightG * 0.74f, lightB = base.lightB * 0.78f)
            WeatherType.RAIN -> base.copy(skyR = base.skyR * 0.50f, skyG = base.skyG * 0.56f, skyB = base.skyB * 0.66f, lightR = base.lightR * 0.55f, lightG = base.lightG * 0.60f, lightB = base.lightB * 0.70f, fogStart = drawDist * 0.18f, fogEnd = drawDist * 0.68f)
            WeatherType.FOG -> base.copy(fogStart = 18f, fogEnd = drawDist * 0.42f, lightR = base.lightR * 0.7f, lightG = base.lightG * 0.7f, lightB = base.lightB * 0.72f)
        }
    }

    fun getMinimapBuildings(): List<MinimapBuilding> = if (::city.isInitialized) city.minimapBuildings else emptyList()
}
