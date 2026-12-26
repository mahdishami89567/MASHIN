package com.example.data

enum class AppScreen {
    SPLASH,
    GARAGE,
    DRIVING,
}

enum class GarageSheet {
    NONE,
    MODES,
    SHOWROOM,
    CUSTOMIZE,
    TUNING,
    SETTINGS,
    PROFILE,
    ONLINE_INFO,
    STORE, START, PARTS, UPGRADES,
}

enum class GameMode(val titleFa: String, val descFa: String) {
    FREE_DRIVE("رانندگی آزاد", "گشت‌وگذار آزاد در شهر بدون محدودیت زمان"),
    TRAFFIC("ترافیک و سبقت", "سبقت نزدیک از خودروها و کسب امتیاز و پول"),
    DRIFT("مسابقه دریفت", "امتیازگیری با زاویه دریفت، سرعت و کنترل"),
    TIME_TRIAL("مسابقه زمانی", "عبور از چک‌پوینت‌های شهری قبل از پایان زمان"),
}

enum class CameraMode(val titleFa: String) {
    CHASE_CLOSE("سوم‌شخص نزدیک"),
    CHASE_FAR("سوم‌شخص دور"),
    COCKPIT("داخل کابین"),
    HOOD("روی کاپوت"),
    BUMPER("روی سپر"),
    CINEMATIC("سینمایی"),
}

enum class CarBodyStyle {
    COMPACT_SEDAN,   // Pride 131 / Tiba
    HATCHBACK,       // Pride 111 / Peugeot 206
    MID_SEDAN,       // Peugeot 405 / Pars / Samand
    SPORT_SEDAN,     // Dena Plus Turbo / Tara
    CLASSIC_SEDAN,   // Peykan Classic
    PICKUP,          // Nissan Blue / Arisan Pickup
    SUV_OFFROAD,     // Iranian Offroad SUV
}

enum class Drivetrain(val labelFa: String) {
    FWD("دیفرانسیل جلو"),
    RWD("دیفرانسیل عقب"),
    AWD("چهارچرخ متحرک"),
}

enum class PaintFinish(val titleFa: String, val specular: Float, val shininess: Float, val metallic: Float) {
    GLOSS("براق", 0.72f, 48f, 0.25f),
    METALLIC("متالیک", 0.90f, 64f, 0.65f),
    MATTE("مات", 0.16f, 8f, 0.08f),
    PEARL("صدفی", 0.85f, 52f, 0.45f),
    CHROME("کرومی", 1.25f, 96f, 0.95f),
}

enum class SpoilerType(val titleFa: String, val price: Long) {
    NONE("بدون بال", 0L),
    LIP("لیپ اسپرت", 4_500_000L),
    GT_WING("بال GT مسابقه‌ای", 12_000_000L),
}

enum class RimStyle(val titleFa: String, val spokes: Int, val price: Long) {
    STEEL("فولادی فابریک", 5, 0L),
    FIVE_SPOKE("پنج‌پر اسپرت", 5, 6_000_000L),
    MULTI_SPOKE("چندپر مسابقه‌ای", 10, 9_500_000L),
    DEEP_DISH("لبه‌دار BBS", 8, 14_000_000L),
}

enum class ControlType(val titleFa: String) {
    BUTTONS("دکمه چپ و راست"),
    STEERING_WHEEL("فرمان لمسی"),
    TILT("حسگر حرکتی گوشی"),
}

enum class GearboxMode(val titleFa: String) {
    AUTO("اتوماتیک"),
    MANUAL("دستی"),
    MANUAL_CLUTCH("دستی با کلاچ"),
}

enum class GraphicsQuality(
    val titleFa: String,
    val drawDistance: Float,
    val maxTraffic: Int,
    val particlesEnabled: Boolean,
    val shadowsEnabled: Boolean,
    val rainCount: Int,
) {
    LOW("پایین", 145f, 6, false, false, 60),
    MEDIUM("متوسط", 210f, 10, true, true, 120),
    HIGH("بالا", 280f, 14, true, true, 200),
    ULTRA("فوق‌العاده", 350f, 18, true, true, 300),
}

enum class TimeOfDay(val titleFa: String) {
    MORNING("صبح"),
    NOON("ظهر"),
    SUNSET("غروب"),
    NIGHT("شب"),
}

enum class WeatherType(val titleFa: String, val gripMultiplier: Float) {
    CLEAR("آفتابی", 1.0f),
    CLOUDY("ابری", 0.96f),
    RAIN("بارانی", 0.72f),
    FOG("مه‌آلود", 0.88f),
}

data class CarSpec(
    val id: String,
    val nameFa: String,
    val categoryFa: String,
    val bodyStyle: CarBodyStyle,
    val length: Float,
    val width: Float,
    val height: Float,
    val wheelBase: Float,
    val wheelRadius: Float,
    val wheelWidth: Float,
    val clearance: Float,
    val defaultColorRgb: Int,
    val baseHp: Float,
    val baseTorqueNm: Float,
    val weightKg: Float,
    val engineLiters: Float,
    val topSpeedKmh: Float,
    val zeroToHundredSec: Float,
    val gears: Int,
    val drivetrain: Drivetrain,
    val brakePower: Float,
    val grip: Float,
    val suspensionStiffness: Float,
    val priceToman: Long,
    val isStarter: Boolean = false,
)

data class TuningLevels(
    val engine: Int = 0,       // 0..4
    val turbo: Int = 0,        // 0..4
    val exhaust: Int = 0,      // 0..4
    val brakes: Int = 0,       // 0..4
    val tires: Int = 0,        // 0..4
    val weightReduction: Int = 0, // 0..4
    val nos: Int = 0,          // 0..4
    val finalDriveBias: Float = 1.0f, // 0.85 (top speed) .. 1.15 (accel)
) {
    fun costOf(part:String):Long{
        val (base,lvl)=when(part){
            "engine"->3 to engine
            "turbo"->4 to turbo
            "exhaust"->2 to exhaust
            "brakes"->1 to brakes
            "tires"->2 to tires
            "weight"->2 to weightReduction
            "nos"->3 to nos
            else->return 0
        }
        return if(lvl in 0..3)(base+lvl)*1_000_000L else 0L
    }
    fun effectiveHp(base: Float): Float =
        base * (1f + engine * 0.12f + turbo * 0.18f + exhaust * 0.05f)

    fun effectiveTorque(base: Float): Float =
        base * (1f + engine * 0.10f + turbo * 0.22f + exhaust * 0.04f)

    fun effectiveWeight(base: Float): Float =
        base * (1f - weightReduction * 0.045f)

    fun effectiveTopSpeed(base: Float): Float =
        base * (1f + engine * 0.045f + turbo * 0.06f + exhaust * 0.02f) / (0.65f + 0.35f * finalDriveBias)

    fun effectiveZeroToHundred(base: Float): Float =
        (base / (1f + engine * 0.09f + turbo * 0.14f + tires * 0.05f + weightReduction * 0.045f) /
            (0.75f + 0.25f * finalDriveBias)).coerceAtLeast(2.4f)

    fun effectiveBrake(base: Float): Float = base * (1f + brakes * 0.12f)
    fun effectiveGrip(base: Float): Float = base * (1f + tires * 0.09f)
    fun nosCapacitySec(): Float = 2.5f + nos * 1.4f
}

data class CarCustomization(
    val sticker:String="",val seat:Int=0,val wheelStyle:Int=0,val swap:Int=0,val ecu:Int=0,
    val bodyColorRgb: Int = 0xD9D9DF,
    val paintFinish: PaintFinish = PaintFinish.GLOSS,
    val roofColorRgb: Int? = null, // null = same as body
    val windowTint: Float = 0.35f, // 0..0.9
    val spoiler: SpoilerType = SpoilerType.NONE,
    val neonEnabled: Boolean = false,
    val neonColorRgb: Int = 0x00E5FF,
    val rimStyle: RimStyle = RimStyle.STEEL,
    val rimColorRgb: Int = 0xCBD5E1,
    val caliperColorRgb: Int = 0xE53935,
    val frontBias: Float = 0f,
    val rearBias: Float = 0f,
    val cabinGlow: Boolean = false,
    val coolLamp: Boolean = false,
    val bass: Boolean = false,
    val soundStyle:Int=0, val soundPitch:Float=1f, val soundGain:Float=1f,
    val twin: Boolean = false,
    val frontRideHeight: Float = 0.0f, // -0.09 (lowered) .. +0.08 (lifted)
    val rearRideHeight: Float = 0.0f,
    val wheelOffset:Float=0f,
    val tyreWidth:Float=1f,
    val rimScale:Float=1f,
    val camberDeg: Float = 0f, // 0..10 negative camber
    val plateLeft: String = "۱۱",
    val plateLetter: String = "ب",
    val plateMid: String = "۳۴۵",
    val plateCity: String = "۱۱",
    val doorsOpen: Boolean = false,
    val hoodOpen: Boolean = false,
    val trunkOpen: Boolean = false,
)

fun CarCustomization.motorHp(spec:CarSpec,t:TuningLevels)= (t.effectiveHp(when(swap){1->110f;2->180f;else->spec.baseHp})*when(ecu){1->.91f;2->1.08f;else->1f}).toInt()

data class GameSettings(
    val controlType: ControlType = ControlType.BUTTONS,
    val gearboxMode: GearboxMode = GearboxMode.AUTO,
    val absEnabled: Boolean = true,
    val tcsEnabled: Boolean = true,
    val escEnabled: Boolean = true,
    val driftAssist: Boolean = true,
    val driftStyle:Boolean=false,
    val steeringSensitivity:Float=1f,
    val trafficDensity: Float = 0.65f,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.MEDIUM,
    val timeOfDay: TimeOfDay = TimeOfDay.MORNING,
    val weather: WeatherType = WeatherType.CLEAR,
    val leftLift: Float = 0f,
    val rightLift: Float = 0f,
    val inset: Float = 0f,
    val engineVolume: Float = 0.7f,
    val sfxVolume: Float = 0.75f,
    val fuelEnabled: Boolean = false,
    val damageEnabled: Boolean = true,
    val flipControls: Boolean = false,
    val tiltSensitivity: Float = 1.0f,
    val vibrateOnCrash: Boolean = true,
)

data class PlayerProfile(
    val claimedKm:Int=0,
    val lastDaily:Long=-1,val lastSpin:Long=-1,val dailyJobs:Int=0,val jobDay:Long=-1,val weeklyJobs:Int=0,val jobWeek:Long=-1,
    val house:Boolean=false,val parked:String="",val jobCount:Int=0,
    val giftTotal:Long=0L,
    val username: String = "راننده مهمان",
    val isGuest: Boolean = true,
    val cashToman: Long = 180_000_000L,
    val level: Int = 1,
    val xp: Int = 0,
    val totalDistanceKm: Float = 0f,
    val bestDriftScore: Int = 0,
    val bestTrafficScore: Int = 0,
    val bestTimeTrialSec: Float = 0f,
    val ownedCarIds: Set<String> = setOf("samand","peugeot_405","peugeot_206","peugeot_pars"),
    val selectedCarId: String = "peugeot_405",
)

data class HudTelemetry(
    val speedKmh: Int = 0,
    val rpm: Float = 850f,
    val maxRpm: Float = 6800f,
    val gear: Int = 1, // -1=R, 0=N, 1..6
    val nosPercent: Float = 1f,
    val fuelPercent: Float = 1f,
    val engineTempC: Float = 86f,
    val healthPercent: Float = 1f,
    val headlightsOn: Boolean = false,
    val highBeamOn: Boolean = false,
    val leftSignal: Boolean = false,
    val rightSignal: Boolean = false,
    val hazardOn: Boolean = false,
    val wipersOn: Boolean = false,
    val steeringAngle: Float = 0f,
    val driftScoreActive: Int = 0,
    val driftCombo: Int = 1,
    val modeScore: Int = 0,
    val modeTimerSec: Float = 0f,
    val checkpointsPassed: Int = 0,
    val checkpointsTotal: Int = 8,
    val nearMissCount: Int = 0,
    val distanceSessionKm: Float = 0f,
    val fps: Int = 60,
    val cameraMode: CameraMode = CameraMode.CHASE_CLOSE,
    val playerX: Float = 0f,
    val playerZ: Float = 0f,
    val playerYawRad: Float = 0f,
    val nearGasStation: Boolean = false,
    val statusBannerFa: String? = null,
    val trafficDots: List<Pair<Float, Float>> = emptyList(),
    val checkpointX: Float = 0f,
    val checkpointZ: Float = 0f,
    val hasCheckpoint: Boolean = false,
    val modeFinished: Boolean = false,
    val modeRewardToman: Long = 0L,
    val modeRewardXp: Int = 0,
    val crashedWarning: Boolean = false,
    val isDrifting: Boolean = false,
    val isReversing: Boolean = false,
)

data class ControlInput(
    val steerLeft: Boolean = false,
    val steerRight: Boolean = false,
    val wheelSteer: Float = 0f, // -1..1 for rotary wheel or tilt
    val throttle: Float = 0f,   // 0..1
    val brake: Float = 0f,      // 0..1
    val clutch: Float = 0f,     // 0..1
    val handbrake: Boolean = false,
    val nos: Boolean = false,
    val horn: Boolean = false,
)
