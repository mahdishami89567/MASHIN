package com.example

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

import android.app.Application
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Display
import android.view.Surface
import androidx.lifecycle.AndroidViewModel
import com.example.data.AppScreen
import com.example.data.CameraMode
import com.example.data.CarCatalog
import com.example.data.CarCustomization
import com.example.data.ControlInput
import com.example.data.ControlType
import com.example.data.GameMode
import com.example.data.GamePreferences
import com.example.data.GameSettings
import com.example.data.GarageSheet
import com.example.data.HudTelemetry
import com.example.data.PlayerProfile
import com.example.data.TimeOfDay
import com.example.data.TuningLevels
import com.example.data.WeatherType
import com.example.engine.EngineAudioPlayer
import com.example.engine.GameRenderer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.NumberFormat
import java.util.Locale

data class ModeResultState(
    val mode: GameMode,
    val score: Int,
    val rewardToman: Long,
    val rewardXp: Int,
    val elapsedSec: Float,
)

class GameEngineViewModel(app: Application) : AndroidViewModel(app), SensorEventListener {
    private val prefs = GamePreferences(app)
    val audioPlayer = EngineAudioPlayer(app.assets)

    private val _screen = MutableStateFlow(AppScreen.SPLASH)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    private val _loadProgress = MutableStateFlow(0.05f)
    val loadProgress: StateFlow<Float> = _loadProgress.asStateFlow()

    private val _loadStatus = MutableStateFlow("در حال آماده‌سازی...")
    val loadStatus: StateFlow<String> = _loadStatus.asStateFlow()

    private val _garageSheet = MutableStateFlow(GarageSheet.NONE)
    val garageSheet: StateFlow<GarageSheet> = _garageSheet.asStateFlow()

    private val _profile = MutableStateFlow(prefs.loadProfile())
    val profile: StateFlow<PlayerProfile> = _profile.asStateFlow()

    private val _settings = MutableStateFlow(prefs.loadSettings())
    val settings: StateFlow<GameSettings> = _settings.asStateFlow()

    private val _activeMode = MutableStateFlow(GameMode.FREE_DRIVE)
    val activeMode: StateFlow<GameMode> = _activeMode.asStateFlow()

    private val _previewCarId = MutableStateFlow(_profile.value.selectedCarId)
    val previewCarId: StateFlow<String> = _previewCarId.asStateFlow()

    private val _customization = MutableStateFlow(prefs.loadCustomization(_profile.value.selectedCarId))
    val customization: StateFlow<CarCustomization> = _customization.asStateFlow()

    private val _tuning = MutableStateFlow(prefs.loadTuning(_profile.value.selectedCarId))
    val tuning: StateFlow<TuningLevels> = _tuning.asStateFlow()

    private val _telemetry = MutableStateFlow(HudTelemetry())
    val telemetry: StateFlow<HudTelemetry> = _telemetry.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _photoMode = MutableStateFlow(false)
    val photoMode: StateFlow<Boolean> = _photoMode.asStateFlow()

    private val _modeResult = MutableStateFlow<ModeResultState?>(null)
    val modeResult: StateFlow<ModeResultState?> = _modeResult.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _input = MutableStateFlow(ControlInput())
    val input: StateFlow<ControlInput> = _input.asStateFlow()

    private val sensorManager = app.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private var glReady = false
    var isTestDrive = false

    val renderer = GameRenderer(
        assets = app.assets,
        audioPlayer = audioPlayer,
        onLoadProgress = { p, msg ->
            _loadProgress.value = p
            _loadStatus.value = msg
            if (p >= 1f && !glReady) {
                glReady = true
                if (_screen.value == AppScreen.SPLASH) {
                    _screen.value = AppScreen.GARAGE
                }
            }
        },
        onTelemetry = { t -> _telemetry.value = t },
        onCrashVibrate = { intensity -> vibrateCrash(intensity) },
        onModeFinished = { mode, score, rewardToman, xp, elapsed ->
            handleModeFinished(mode, score, rewardToman, xp, elapsed)
        },
        onGasStationRefuel = {
            _toastMessage.value = "سوخت‌گیری و تعمیر در پمپ بنزین انجام شد"
        },
    )

    val giftId=java.security.MessageDigest.getInstance("SHA-256").digest(prefs.giftKey.toByteArray())
        .take(8).joinToString(""){"%02X".format(java.util.Locale.US,it.toInt() and 255)}
    private val walletClient=okhttp3.OkHttpClient.Builder().callTimeout(12,java.util.concurrent.TimeUnit.SECONDS).build()
    private val giftHandler=android.os.Handler(android.os.Looper.getMainLooper())
    private var checking=false
    private var closed=false
    fun verifyPurchase(pack:CoinPack,token:String,payload:String,done:(Boolean)->Unit){
        val data=org.json.JSONObject().put("sku",pack.sku).put("token",token).put("payload",payload)
        val request=okhttp3.Request.Builder().url("https://nabzekhiaban-rooms.sititehran73.workers.dev/myket")
            .header("Authorization","Bearer "+prefs.giftKey)
            .post(data.toString().toRequestBody("application/json".toMediaType())).build()
        walletClient.newCall(request).enqueue(object:okhttp3.Callback{
            override fun onFailure(call:okhttp3.Call,e:java.io.IOException){giftHandler.post{if(!closed)done(false)}}
            override fun onResponse(call:okhttp3.Call,response:okhttp3.Response){
                val valid=runCatching{response.use{it.isSuccessful && org.json.JSONObject(it.body!!.string()).optInt("coins")==pack.amount}}.getOrDefault(false)
                giftHandler.post{if(!closed)done(valid && credit(pack,token))}
            }
        })
    }
    private fun credit(pack:CoinPack,token:String):Boolean{
        if(pack !in packs || token.isBlank())return false
        if(prefs.receiptExists(token))return true
        val current=_profile.value
        val next=current.copy(cashToman=current.cashToman+pack.amount*1000000L)
        if(!prefs.saveProfile(next,token))return false
        _profile.value=next
        _toastMessage.value=pack.amount.toString()+" سکه به موجودی اضافه شد"
        return true
    }
    val milestones=listOf(5,25,100,250)
    fun claimKm(km:Int){
        val p=_profile.value
        if(km !in milestones || km<=p.claimedKm || p.totalDistanceKm<km)return
        val earned=milestones.filter{it>p.claimedKm && it<=km}.sum()
        val next=p.copy(claimedKm=km,cashToman=p.cashToman+earned*1000000L)
        prefs.saveProfile(next)
        _profile.value=next
        _toastMessage.value="پاداش مسافت • $earned سکه"
    }
    fun checkGifts(manual:Boolean=true){
        if(checking || closed)return
        checking=true
        val request=okhttp3.Request.Builder().url("https://nabzekhiaban-rooms.sititehran73.workers.dev/wallet")
            .header("Authorization","Bearer "+prefs.giftKey).build()
        walletClient.newCall(request).enqueue(object:okhttp3.Callback{
            fun finish(total:Long,notice:String="")=giftHandler.post {
                checking=false
                if(closed)return@post
                if(notice.isNotBlank())_toastMessage.value=notice.take(120)
                val old=_profile.value
                if(total in 0L..1000000L && total>old.giftTotal){
                    val delta=total-old.giftTotal
                    val next=old.copy(giftTotal=total,cashToman=old.cashToman+delta*1000000L)
                    prefs.saveProfile(next)
                    _profile.value=next
                    _toastMessage.value="هدیه دریافت شد • $delta سکه"
                }else if(manual)_toastMessage.value=if(total<0)"ارتباط با سرور برقرار نشد" else "هدیه جدیدی نداری"
            }
            override fun onFailure(call:okhttp3.Call,e:java.io.IOException){finish(-1L)}
            override fun onResponse(call:okhttp3.Call,response:okhttp3.Response){
                val wallet=runCatching{response.use{org.json.JSONObject(it.body!!.string())}}.getOrNull()
                finish(wallet?.optLong("total",-1L)?:-1L,wallet?.optString("notice").orEmpty())
            }
        })
    }
    init {
        checkGifts(false)
        syncRendererState()
    }

    val trip=MutableStateFlow(-1)
    val carrying=MutableStateFlow(false)
    val cityNote=MutableStateFlow("")
    fun today()=(System.currentTimeMillis()+12600000L)/86400000L
    private fun saveLife(p:PlayerProfile,note:String){
        prefs.saveProfile(p)
        _profile.value=p
        renderer.parked=p.parked
        cityNote.value=note
        _toastMessage.value=note
    }
    fun prize(spin:Boolean){
        val p=_profile.value;val day=today()
        if((if(spin)p.lastSpin else p.lastDaily)>=day)return
        val award=if(spin)listOf(1,2,3,5,8,10).random() else 3
        val next=if(spin)p.copy(lastSpin=day) else p.copy(lastDaily=day)
        saveLife(next.copy(cashToman=p.cashToman+award*1000000L),"جایزه • $award سکه")
    }
    fun house(){
        val p=_profile.value
        if(!p.house && p.cashToman>=35000000L)saveLife(p.copy(cashToman=p.cashToman-35000000L,house=true),"خانه خریداری شد")
    }
    fun park(){
        val p=_profile.value
        if(p.house && !isTestDrive && renderer.room.state.value.code.isEmpty() && renderer.physics.speedMs<.8f &&
            kotlin.math.hypot(renderer.physics.x+548f,renderer.physics.z+160f)<12f){
            val cars=p.parked.split(",").filter{it in p.ownedCarIds}.toMutableList()
            if(!cars.remove(p.selectedCarId))cars.add(0,p.selectedCarId)
            saveLife(p.copy(parked=cars.take(3).joinToString(",")),"جای پارک ذخیره شد")
        }
    }
    fun work(id:Int){
        if(id !in 0..3 || isTestDrive || renderer.room.state.value.code.isNotBlank())return
        if(_screen.value==AppScreen.GARAGE)startDriving(GameMode.FREE_DRIVE)
        trip.value=id;carrying.value=false
        renderer.destination=com.example.engine.CityLife.pickups[id]
    }
    fun collectTrip(){
        val id=trip.value
        if(id !in 0..3 || isTestDrive || renderer.walking || renderer.physics.speedMs>1f)return
        val city=com.example.engine.CityLife
        val stop=if(carrying.value)city.drops[id] else city.pickups[id]
        if(kotlin.math.hypot(renderer.physics.x-stop.x,renderer.physics.z-stop.z)>13f)return
        if(!carrying.value){
            carrying.value=true;renderer.destination=city.drops[id];return
        }
        trip.value=-1;carrying.value=false;renderer.destination=null
        val day=today();val week=(day+5)/7;val p=_profile.value
        val n=if(p.jobDay==day)p.dailyJobs+1 else 1
        val w=if(p.jobWeek==week)p.weeklyJobs+1 else 1
        val award=listOf(4,6,10,5)[id]+(if(n==3)8 else 0)+(if(w==12)30 else 0)
        saveLife(p.copy(jobDay=day,jobWeek=week,dailyJobs=n,weeklyJobs=w,jobCount=p.jobCount+1,
            cashToman=p.cashToman+award*1000000L),"سفر تمام شد • $award سکه")
    }
    fun route(to:com.example.engine.Stop?){
        if(_screen.value==AppScreen.GARAGE)startDriving(GameMode.FREE_DRIVE)
        trip.value=-1;carrying.value=false;renderer.destination=to
    }
    fun used(id:String){
        val car=CarCatalog.cars.firstOrNull{it.id==id}?:return
        val p=_profile.value
        if(id in p.ownedCarIds || id !in usedToday())return
        val amount=car.priceToman*4/5
        if(p.cashToman<amount)return
        saveLife(p.copy(cashToman=p.cashToman-amount,selectedCarId=id,ownedCarIds=p.ownedCarIds+id),"خودروی کارکرده خریداری شد")
        previewCar(id)
    }
    fun usedToday()=CarCatalog.cars.shuffled(kotlin.random.Random(today())).take(7).map{it.id}

    fun syncRendererState() {
        renderer.parked=_profile.value.parked
        renderer.ticket={giftHandler.post{
            if(!isTestDrive && _screen.value==AppScreen.DRIVING){
                val p=_profile.value
                saveLife(p.copy(cashToman=(p.cashToman-1000000L).coerceAtLeast(0L)),"جریمهٔ رانندگی • یک سکه")
            }
        }}
        val carId = _previewCarId.value
        renderer.activeCarSpec = CarCatalog.byId(carId)
        renderer.activeCustomization = _customization.value
        renderer.activeTuning = _tuning.value
        renderer.activeSettings = _settings.value
        renderer.activeMode = _activeMode.value
        renderer.isGarageMode = _screen.value != AppScreen.DRIVING
        renderer.isPaused = _isPaused.value
        renderer.controlInput = _input.value
    }

    fun onHostResume() {
        audioPlayer.start()
        updateTiltSensorRegistration()
    }

    fun onHostPause() {
        audioPlayer.stop()
        sensorManager.unregisterListener(this)
    }

    override fun onCleared() {
        closed=true
        walletClient.dispatcher.cancelAll()
        renderer.room.leave()
        super.onCleared()
        audioPlayer.stop()
        sensorManager.unregisterListener(this)
    }

    var partGroup="رنگ"
    fun openSheet(sheet: GarageSheet) {
        if (_garageSheet.value == GarageSheet.ONLINE_INFO && sheet != GarageSheet.ONLINE_INFO) renderer.room.leave()
        if(_garageSheet.value==GarageSheet.SHOWROOM && sheet!=GarageSheet.SHOWROOM && _profile.value.selectedCarId!=_previewCarId.value)
            previewCar(_profile.value.selectedCarId)
        renderer.choosingCar=sheet==GarageSheet.SHOWROOM || sheet==GarageSheet.UPGRADES
        renderer.workshopMode=when(sheet){GarageSheet.PARTS->1;GarageSheet.CUSTOMIZE->2;else->0}
        _garageSheet.value = sheet
        // Close doors automatically when leaving customize sheet
        if (sheet != GarageSheet.CUSTOMIZE) {
            val c = _customization.value
            if (c.doorsOpen || c.hoodOpen || c.trunkOpen) {
                updateCustomization(c.copy(doorsOpen = false, hoodOpen = false, trunkOpen = false))
            }
        }
    }

    fun selectMode(mode: GameMode) {
        _activeMode.value = mode
        renderer.activeMode = mode
    }

    fun startDriving(mode: GameMode = _activeMode.value, testDriveCarId: String? = null) {
        trip.value=-1;renderer.destination=null;renderer.walking=false
        isTestDrive = testDriveCarId != null
        val targetId = testDriveCarId ?: _profile.value.selectedCarId
        _previewCarId.value = targetId
        _customization.value = prefs.loadCustomization(targetId)
        _tuning.value = prefs.loadTuning(targetId)
        _activeMode.value = mode
        renderer.workshopMode=0
        renderer.choosingCar=false
        _garageSheet.value = GarageSheet.NONE
        _isPaused.value = false
        _photoMode.value = false
        _modeResult.value = null
        _input.value = ControlInput()
        _screen.value = AppScreen.DRIVING
        syncRendererState()
        renderer.plateDirty = true
        renderer.requestStartMode(mode)
        updateTiltSensorRegistration()
    }

    fun returnToGarage() {
        trip.value=-1;renderer.destination=null;renderer.walking=false
        renderer.room.leave()
        // Save session distance
        val dist = _telemetry.value.distanceSessionKm
        if (dist > 0.05f && !isTestDrive) {
            val updated = _profile.value.copy(totalDistanceKm = _profile.value.totalDistanceKm + dist)
            _profile.value = updated
            prefs.saveProfile(updated)
        }
        isTestDrive = false
        val ownedId = _profile.value.selectedCarId
        _previewCarId.value = ownedId
        _customization.value = prefs.loadCustomization(ownedId)
        _tuning.value = prefs.loadTuning(ownedId)
        _input.value = ControlInput()
        _isPaused.value = false
        _photoMode.value = false
        _modeResult.value = null
        _screen.value = AppScreen.GARAGE
        syncRendererState()
        renderer.plateDirty = true
        sensorManager.unregisterListener(this)
    }

    fun togglePause() {
        val next = !_isPaused.value
        _isPaused.value = next
        renderer.isPaused = next
    }

    fun togglePhotoMode() {
        _photoMode.value = !_photoMode.value
    }

    fun cycleCamera() {
        val all = CameraMode.entries
        val next = all[(renderer.cameraMode.ordinal + 1) % all.size]
        renderer.cameraMode = next
    }

    fun setCamera(mode: CameraMode) {
        renderer.cameraMode = mode
    }

    fun setLookBack(down: Boolean) { renderer.lookBack = down }
    fun toggleHeadlights() { renderer.headlightsOn = !renderer.headlightsOn }
    fun toggleHighBeam() { renderer.highBeamOn = !renderer.highBeamOn }
    fun toggleLeftSignal() {
        renderer.leftSignal = !renderer.leftSignal
        if (renderer.leftSignal) renderer.rightSignal = false
    }
    fun toggleRightSignal() {
        renderer.rightSignal = !renderer.rightSignal
        if (renderer.rightSignal) renderer.leftSignal = false
    }
    fun toggleHazard() { renderer.hazardOn = !renderer.hazardOn }
    fun toggleWipers() { renderer.wipersOn = !renderer.wipersOn }
    fun shiftUp() { renderer.physics.shiftUp() }
    fun shiftDown() { renderer.physics.shiftDown() }
    fun setReverse() { renderer.physics.setReverse() }
    fun resetToRoad() { renderer.requestResetToRoad() }
    fun repairCar() { renderer.requestRepair() }

    fun updateInput(transform: (ControlInput) -> ControlInput) {
        val next = transform(_input.value)
        _input.value = next
        renderer.controlInput = next
    }

    // Garage orbit & zoom gestures
    fun orbitGarage(deltaX: Float, deltaY: Float) {
        renderer.garageOrbitYawDeg = (renderer.garageOrbitYawDeg - deltaX * 0.35f) % 360f
        renderer.garageOrbitPitchDeg = (renderer.garageOrbitPitchDeg + deltaY * 0.22f).coerceIn(6f, 52f)
    }

    fun zoomGarage(scaleFactor: Float) {
        renderer.garageZoomDist = (renderer.garageZoomDist / scaleFactor).coerceIn(3.6f, 7.6f)
    }

    // Showroom car actions
    fun previewCar(carId: String) {
        _previewCarId.value = carId
        _customization.value = prefs.loadCustomization(carId)
        _tuning.value = prefs.loadTuning(carId)
        syncRendererState()
        renderer.plateDirty = true
    }

    fun selectOwnedCar(carId: String) {
        if (carId !in _profile.value.ownedCarIds) return
        val updated = _profile.value.copy(selectedCarId = carId)
        _profile.value = updated
        prefs.saveProfile(updated)
        previewCar(carId)
        _toastMessage.value = "${CarCatalog.byId(carId).nameFa} انتخاب شد"
    }

    fun buyCar(carId: String): Boolean {
        val spec = CarCatalog.byId(carId)
        val p = _profile.value
        if (carId in p.ownedCarIds) {
            selectOwnedCar(carId); return true
        }
        if (p.cashToman < spec.priceToman) {
            _toastMessage.value = "موجودی کافی نیست!"
            return false
        }
        val updated = p.copy(
            cashToman = p.cashToman - spec.priceToman,
            ownedCarIds = p.ownedCarIds + carId,
            selectedCarId = carId,
        )
        _profile.value = updated
        prefs.saveProfile(updated)
        previewCar(carId)
        _toastMessage.value = "${spec.nameFa} خریداری شد!"
        return true
    }

    fun sellCar(carId: String): Boolean {
        val p = _profile.value
        val spec = CarCatalog.byId(carId)
        if (carId !in p.ownedCarIds || p.ownedCarIds.size <= 1) {
            _toastMessage.value = "حداقل باید یک خودرو در گاراژ بماند"
            return false
        }
        val refund = (spec.priceToman * 0.72).toLong()
        val remaining = p.ownedCarIds - carId
        val nextSelected = if (p.selectedCarId == carId) remaining.first() else p.selectedCarId
        val updated = p.copy(
            cashToman = p.cashToman + refund,
            ownedCarIds = remaining, parked=p.parked.split(",").filter{it in remaining}.joinToString(","),
            selectedCarId = nextSelected,
        )
        _profile.value = updated
        prefs.saveProfile(updated)
        previewCar(nextSelected)
        _toastMessage.value = "${spec.nameFa} به مبلغ ${formatToman(refund)} تومان فروخته شد"
        return true
    }

    fun updateCustomization(c: CarCustomization) {
        val carId = _previewCarId.value
        val prev = _customization.value
        _customization.value = c
        renderer.activeCustomization = c
        if (prev.plateLeft != c.plateLeft || prev.plateLetter != c.plateLetter ||
            prev.plateMid != c.plateMid || prev.plateCity != c.plateCity
        ) {
            renderer.plateDirty = true
        }
        if (carId in _profile.value.ownedCarIds) {
            prefs.saveCustomization(carId, c)
        }
    }

    fun upgradeTuningPart(part: String, expected: Long): Boolean {
        val carId = _previewCarId.value
        if (carId !in _profile.value.ownedCarIds) {
            _toastMessage.value = "ابتدا خودرو را خریداری کنید"
            return false
        }
        val t = _tuning.value
        val cost=t.costOf(part)
        if(cost<=0 || cost!=expected)return false
        val next = when (part) {
            "engine" -> if (t.engine < 4) t.copy(engine = t.engine + 1) else return false
            "turbo" -> if (t.turbo < 4) t.copy(turbo = t.turbo + 1) else return false
            "exhaust" -> if (t.exhaust < 4) t.copy(exhaust = t.exhaust + 1) else return false
            "brakes" -> if (t.brakes < 4) t.copy(brakes = t.brakes + 1) else return false
            "tires" -> if (t.tires < 4) t.copy(tires = t.tires + 1) else return false
            "weight" -> if (t.weightReduction < 4) t.copy(weightReduction = t.weightReduction + 1) else return false
            "nos" -> if (t.nos < 4) t.copy(nos = t.nos + 1) else return false
            else -> return false
        }
        if (_profile.value.cashToman < cost) {
            _toastMessage.value = "موجودی کافی نیست!"
            return false
        }
        val updatedProfile = _profile.value.copy(cashToman = _profile.value.cashToman - cost)
        _profile.value = updatedProfile
        prefs.saveProfile(updatedProfile)
        _tuning.value = next
        renderer.activeTuning = next
        prefs.saveTuning(carId, next)
        _toastMessage.value = "ارتقا با موفقیت نصب شد!"
        return true
    }

    fun updateFinalDrive(bias: Float) {
        val carId = _previewCarId.value
        val next = _tuning.value.copy(finalDriveBias = bias.coerceIn(0.85f, 1.15f))
        _tuning.value = next
        renderer.activeTuning = next
        if (carId in _profile.value.ownedCarIds) prefs.saveTuning(carId, next)
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        renderer.activeSettings = next
        prefs.saveSettings(next)
        updateTiltSensorRegistration()
    }

    fun cycleTimeOfDay() {
        val all = TimeOfDay.entries
        updateSettings { it.copy(timeOfDay = all[(it.timeOfDay.ordinal + 1) % all.size]) }
    }

    fun cycleWeather() {
        val all = WeatherType.entries
        updateSettings { it.copy(weather = all[(it.weather.ordinal + 1) % all.size]) }
    }

    fun updateUsername(newName: String) {
        val clean = newName.trim().take(20)
        if (clean.isEmpty()) return
        val updated = _profile.value.copy(username = clean)
        _profile.value = updated
        prefs.saveProfile(updated)
        _toastMessage.value = "نام کاربری ذخیره شد"
    }

    fun clearToast() { _toastMessage.value = null }

    private fun handleModeFinished(mode: GameMode, score: Int, rewardToman: Long, rewardXp: Int, elapsedSec: Float) {
        val p = _profile.value
        val newXp = p.xp + rewardXp
        val xpPerLevel = 500
        val newLevel = p.level + (newXp / xpPerLevel)
        val remXp = newXp % xpPerLevel
        val levelBonus = if (newLevel > p.level) 25_000_000L * (newLevel - p.level) else 0L
        val updated = p.copy(
            cashToman = p.cashToman + rewardToman + levelBonus,
            level = newLevel,
            xp = remXp,
            bestDriftScore = if (mode == GameMode.DRIFT) maxOf(p.bestDriftScore, score) else p.bestDriftScore,
            bestTrafficScore = if (mode == GameMode.TRAFFIC) maxOf(p.bestTrafficScore, score) else p.bestTrafficScore,
            bestTimeTrialSec = if (mode == GameMode.TIME_TRIAL && elapsedSec > 0f && (p.bestTimeTrialSec == 0f || elapsedSec < p.bestTimeTrialSec)) elapsedSec else p.bestTimeTrialSec,
        )
        _profile.value = updated
        prefs.saveProfile(updated)
        _modeResult.value = ModeResultState(mode, score, rewardToman + levelBonus, rewardXp, elapsedSec)
    }

    private fun updateTiltSensorRegistration() {
        sensorManager.unregisterListener(this)
        if (_screen.value == AppScreen.DRIVING && _settings.value.controlType == ControlType.TILT && accelerometer != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type != Sensor.TYPE_ACCELEROMETER) return
        if (_screen.value != AppScreen.DRIVING || _settings.value.controlType != ControlType.TILT) return
        val dm = getApplication<Application>().getSystemService(DisplayManager::class.java)
        val rot = dm?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
        val rawTilt = when (rot) {
            Surface.ROTATION_90 -> -event.values[1]
            Surface.ROTATION_270 -> event.values[1]
            Surface.ROTATION_180 -> -event.values[0]
            else -> event.values[0]
        }
        val normalized = (rawTilt / 4.2f * _settings.value.tiltSensitivity).coerceIn(-1f, 1f)
        val deadzone = if (kotlin.math.abs(normalized) < 0.08f) 0f else normalized
        updateInput { it.copy(wheelSteer = deadzone) }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun vibrateCrash(intensity: Float) {
        val app = getApplication<Application>()
        val ms = (45 + intensity * 95).toLong()
        val amp = (80 + intensity * 175).toInt().coerceIn(40, 255)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(VibrationEffect.createOneShot(ms, amp))
            } else {
                @Suppress("DEPRECATION")
                val v = app.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v.vibrate(VibrationEffect.createOneShot(ms, amp))
                } else {
                    @Suppress("DEPRECATION")
                    v.vibrate(ms)
                }
            }
        }
    }
}

fun formatToman(value: Long): String {
    val nf = NumberFormat.getInstance(Locale.US)
    return nf.format(value)
}
