package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class GamePreferences(context: Context) {
    private val prefs = context.getSharedPreferences("dandeh_akhar_save", Context.MODE_PRIVATE)

    val giftKey=prefs.getString("giftKey",null) ?: java.util.UUID.randomUUID().toString().also{
        prefs.edit().putString("giftKey",it).apply()
    }
    fun loadProfile(): PlayerProfile {
        val raw = prefs.getString("profile_json", null) ?: return PlayerProfile()
        return runCatching {
            val j = JSONObject(raw)
            val ownedArr = j.optJSONArray("ownedCarIds") ?: JSONArray().put("peugeot_405")
            var refund=0L
            val ownedSet = mutableSetOf<String>()
            for (i in 0 until ownedArr.length()) {
                val id=ownedArr.getString(i)
                when(id){
                    "suv_alborz"->refund+=1_150_000_000L
                    "super_azar"->refund+=1_850_000_000L
                    "pride_131"->ownedSet.add("peugeot_405")
                    "pride_111"->ownedSet.add("peugeot_206")
                    else->if(CarCatalog.cars.any{it.id==id})ownedSet.add(id)
                }
            }
            if (ownedSet.isEmpty()) ownedSet.add("peugeot_405")
            PlayerProfile(
                lastDaily=j.optLong("lastDaily",-1L),lastSpin=j.optLong("lastSpin",-1L),dailyJobs=j.optInt("dailyJobs"),jobDay=j.optLong("jobDay",-1L),weeklyJobs=j.optInt("weeklyJobs"),jobWeek=j.optLong("jobWeek",-1L),house=j.optBoolean("house"),parked=j.optString("parked",""),jobCount=j.optInt("jobCount"),
                claimedKm=j.optInt("claimedKm",0),
                giftTotal = j.optLong("giftTotal",0L),
                username = j.optString("username", "راننده مهمان"),
                isGuest = j.optBoolean("isGuest", true),
                cashToman = j.optLong("cashToman", 180_000_000L)+refund,
                level = j.optInt("level", 1),
                xp = j.optInt("xp", 0),
                totalDistanceKm = j.optDouble("totalDistanceKm", 0.0).toFloat(),
                bestDriftScore = j.optInt("bestDriftScore", 0),
                bestTrafficScore = j.optInt("bestTrafficScore", 0),
                bestTimeTrialSec = j.optDouble("bestTimeTrialSec", 0.0).toFloat(),
                ownedCarIds = ownedSet,
                selectedCarId = j.optString("selectedCarId", "peugeot_405").let {
                    val selected=when(it){"pride_131"->"peugeot_405";"pride_111"->"peugeot_206";else->it}
                    if (selected in ownedSet) selected else ownedSet.first()
                },
            )
        }.getOrDefault(PlayerProfile())
    }

    fun receiptExists(token:String)=prefs.getBoolean("credited:"+token,false)
    fun saveProfile(profile: PlayerProfile,receipt:String?=null):Boolean {
        val arr = JSONArray()
        profile.ownedCarIds.forEach { arr.put(it) }
        val j = JSONObject().apply {
            put("claimedKm",profile.claimedKm)
            put("lastDaily",profile.lastDaily);put("lastSpin",profile.lastSpin);put("dailyJobs",profile.dailyJobs);put("jobDay",profile.jobDay);put("weeklyJobs",profile.weeklyJobs);put("jobWeek",profile.jobWeek);put("house",profile.house);put("parked",profile.parked);put("jobCount",profile.jobCount)
            put("giftTotal",profile.giftTotal)
            put("username", profile.username)
            put("isGuest", profile.isGuest)
            put("cashToman", profile.cashToman)
            put("level", profile.level)
            put("xp", profile.xp)
            put("totalDistanceKm", profile.totalDistanceKm.toDouble())
            put("bestDriftScore", profile.bestDriftScore)
            put("bestTrafficScore", profile.bestTrafficScore)
            put("bestTimeTrialSec", profile.bestTimeTrialSec.toDouble())
            put("ownedCarIds", arr)
            put("selectedCarId", profile.selectedCarId)
        }
        val update=prefs.edit().putString("profile_json", j.toString())
        if(receipt!=null)return update.putBoolean("credited:"+receipt,true).commit()
        update.apply()
        return true
    }

    fun loadSettings(): GameSettings {
        val raw = prefs.getString("settings_json", null) ?: return GameSettings()
        return runCatching {
            val j = JSONObject(raw)
            GameSettings(
                controlType = safeEnum(j.optString("controlType"), ControlType.BUTTONS),
                gearboxMode = safeEnum(j.optString("gearboxMode"), GearboxMode.AUTO),
                absEnabled = j.optBoolean("absEnabled", true),
                tcsEnabled = j.optBoolean("tcsEnabled", true),
                escEnabled = j.optBoolean("escEnabled", true),
                driftAssist = j.optBoolean("driftAssist", true),
                driftStyle=j.optBoolean("driftStyle"),
                steeringSensitivity=j.optDouble("steeringSensitivity",1.0).toFloat().coerceIn(.6f,1.6f),
                trafficDensity = j.optDouble("trafficDensity", 0.65).toFloat(),
                graphicsQuality = safeEnum(j.optString("graphicsQuality"), GraphicsQuality.MEDIUM),
                timeOfDay = safeEnum(j.optString("timeOfDay"), TimeOfDay.MORNING),
                weather = safeEnum(j.optString("weather"), WeatherType.CLEAR),
                leftLift = j.optDouble("leftLift",0.0).toFloat(),
                rightLift = j.optDouble("rightLift",0.0).toFloat(),
                inset = j.optDouble("inset",0.0).toFloat(),
                engineVolume = j.optDouble("engineVolume", 0.7).toFloat(),
                sfxVolume = j.optDouble("sfxVolume", 0.75).toFloat(),
                fuelEnabled = j.optBoolean("fuelEnabled", false),
                damageEnabled = j.optBoolean("damageEnabled", true),
                flipControls = j.optBoolean("flipControls", false),
                tiltSensitivity = j.optDouble("tiltSensitivity", 1.0).toFloat(),
                vibrateOnCrash = j.optBoolean("vibrateOnCrash", true),
            )
        }.getOrDefault(GameSettings())
    }

    fun saveSettings(s: GameSettings) {
        val j = JSONObject().apply {
            put("controlType", s.controlType.name)
            put("gearboxMode", s.gearboxMode.name)
            put("absEnabled", s.absEnabled)
            put("tcsEnabled", s.tcsEnabled)
            put("escEnabled", s.escEnabled)
            put("driftAssist", s.driftAssist)
            put("driftStyle",s.driftStyle)
            put("steeringSensitivity",s.steeringSensitivity.toDouble())
            put("trafficDensity", s.trafficDensity.toDouble())
            put("graphicsQuality", s.graphicsQuality.name)
            put("timeOfDay", s.timeOfDay.name)
            put("weather", s.weather.name)
            put("leftLift", s.leftLift.toDouble())
            put("rightLift", s.rightLift.toDouble())
            put("inset", s.inset.toDouble())
            put("engineVolume", s.engineVolume.toDouble())
            put("sfxVolume", s.sfxVolume.toDouble())
            put("fuelEnabled", s.fuelEnabled)
            put("damageEnabled", s.damageEnabled)
            put("flipControls", s.flipControls)
            put("tiltSensitivity", s.tiltSensitivity.toDouble())
            put("vibrateOnCrash", s.vibrateOnCrash)
        }
        prefs.edit().putString("settings_json", j.toString()).apply()
    }

    fun loadCustomization(carId: String): CarCustomization {
        val spec = CarCatalog.byId(carId)
        val raw = prefs.getString("custom_$carId", null)
            ?: return CarCustomization(bodyColorRgb = spec.defaultColorRgb, rimStyle=when(spec.id){"samand","peugeot_405"->RimStyle.FIVE_SPOKE;"peugeot_pars"->RimStyle.MULTI_SPOKE;else->RimStyle.STEEL})
        return runCatching {
            val j = JSONObject(raw)
            CarCustomization(
                sticker=j.optString("sticker","").take(14),seat=j.optInt("seat").coerceIn(0,2),wheelStyle=j.optInt("wheelStyle").coerceIn(0,2),swap=j.optInt("swap").coerceIn(0,2),ecu=j.optInt("ecu").coerceIn(0,2),
                bodyColorRgb = j.optInt("bodyColorRgb", spec.defaultColorRgb),
                paintFinish = safeEnum(j.optString("paintFinish"), PaintFinish.GLOSS),
                roofColorRgb = if (j.has("roofColorRgb") && !j.isNull("roofColorRgb")) j.getInt("roofColorRgb") else null,
                windowTint = j.optDouble("windowTint", 0.35).toFloat(),
                spoiler = safeEnum(j.optString("spoiler"), SpoilerType.NONE),
                neonEnabled = j.optBoolean("neonEnabled", false),
                neonColorRgb = j.optInt("neonColorRgb", 0x00E5FF),
                rimStyle = safeEnum(j.optString("rimStyle"), RimStyle.STEEL),
                rimColorRgb = j.optInt("rimColorRgb", 0xCBD5E1),
                caliperColorRgb = j.optInt("caliperColorRgb", 0xE53935),
                frontBias = j.optDouble("frontBias",0.0).toFloat(),
                rearBias = j.optDouble("rearBias",0.0).toFloat(),
                cabinGlow = j.optBoolean("cabinGlow",false),
                coolLamp = j.optBoolean("coolLamp",false),
                bass = j.optBoolean("bass",false),
                soundStyle=j.optInt("style",0).coerceIn(0,3),
                soundPitch=j.optDouble("pitch",1.0).toFloat().coerceIn(.7f,1.35f),
                soundGain=j.optDouble("gain",1.0).toFloat().coerceIn(0f,1.5f),
                twin = j.optBoolean("twin",false),
                frontRideHeight = j.optDouble("frontRideHeight", 0.0).toFloat(),
                rearRideHeight = j.optDouble("rearRideHeight", 0.0).toFloat(),
                wheelOffset=j.optDouble("wheelOffset",0.0).toFloat().coerceIn(-.03f,.06f),
                tyreWidth=j.optDouble("tyreWidth",1.0).toFloat().coerceIn(.9f,1.2f),
                rimScale=j.optDouble("rimScale",1.0).toFloat().coerceIn(1f,1.14f),
                camberDeg = j.optDouble("camberDeg", 0.0).toFloat(),
                plateLeft = j.optString("plateLeft", "۱۱"),
                plateLetter = j.optString("plateLetter", "ب"),
                plateMid = j.optString("plateMid", "۳۴۵"),
                plateCity = j.optString("plateCity", "۱۱"),
                doorsOpen = false,
                hoodOpen = false,
                trunkOpen = false,
            )
        }.getOrDefault(CarCustomization(bodyColorRgb = spec.defaultColorRgb, rimStyle=when(spec.id){"samand","peugeot_405"->RimStyle.FIVE_SPOKE;"peugeot_pars"->RimStyle.MULTI_SPOKE;else->RimStyle.STEEL}))
    }

    fun saveCustomization(carId: String, c: CarCustomization) {
        val j = JSONObject().apply {
            put("bodyColorRgb", c.bodyColorRgb)
            put("paintFinish", c.paintFinish.name)
            if (c.roofColorRgb != null) put("roofColorRgb", c.roofColorRgb) else put("roofColorRgb", JSONObject.NULL)
            put("windowTint", c.windowTint.toDouble())
            put("spoiler", c.spoiler.name)
            put("neonEnabled", c.neonEnabled)
            put("neonColorRgb", c.neonColorRgb)
            put("rimStyle", c.rimStyle.name)
            put("rimColorRgb", c.rimColorRgb)
            put("caliperColorRgb", c.caliperColorRgb)
            put("frontBias", c.frontBias.toDouble())
            put("sticker",c.sticker);put("seat",c.seat);put("wheelStyle",c.wheelStyle);put("swap",c.swap);put("ecu",c.ecu)
            put("rearBias", c.rearBias.toDouble())
            put("cabinGlow", c.cabinGlow)
            put("coolLamp", c.coolLamp)
            put("bass", c.bass)
            put("style",c.soundStyle)
            put("pitch",c.soundPitch.toDouble())
            put("gain",c.soundGain.toDouble())
            put("twin", c.twin)
            put("frontRideHeight", c.frontRideHeight.toDouble())
            put("rearRideHeight", c.rearRideHeight.toDouble())
            put("wheelOffset",c.wheelOffset.toDouble())
            put("tyreWidth",c.tyreWidth.toDouble())
            put("rimScale",c.rimScale.toDouble())
            put("camberDeg", c.camberDeg.toDouble())
            put("plateLeft", c.plateLeft)
            put("plateLetter", c.plateLetter)
            put("plateMid", c.plateMid)
            put("plateCity", c.plateCity)
        }
        prefs.edit().putString("custom_$carId", j.toString()).apply()
    }

    fun loadTuning(carId: String): TuningLevels {
        val raw = prefs.getString("tuning_$carId", null) ?: return TuningLevels()
        return runCatching {
            val j = JSONObject(raw)
            TuningLevels(
                engine = j.optInt("engine", 0),
                turbo = j.optInt("turbo", 0),
                exhaust = j.optInt("exhaust", 0),
                brakes = j.optInt("brakes", 0),
                tires = j.optInt("tires", 0),
                weightReduction = j.optInt("weightReduction", 0),
                nos = j.optInt("nos", 0),
                finalDriveBias = j.optDouble("finalDriveBias", 1.0).toFloat(),
            )
        }.getOrDefault(TuningLevels())
    }

    fun saveTuning(carId: String, t: TuningLevels) {
        val j = JSONObject().apply {
            put("engine", t.engine)
            put("turbo", t.turbo)
            put("exhaust", t.exhaust)
            put("brakes", t.brakes)
            put("tires", t.tires)
            put("weightReduction", t.weightReduction)
            put("nos", t.nos)
            put("finalDriveBias", t.finalDriveBias.toDouble())
        }
        prefs.edit().putString("tuning_$carId", j.toString()).apply()
    }

    private inline fun <reified T : Enum<T>> safeEnum(name: String, default: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: default
}
