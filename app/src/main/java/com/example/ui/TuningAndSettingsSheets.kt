package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.GameEngineViewModel
import com.example.data.CarSpec
import com.example.data.ControlType
import com.example.data.GameSettings
import com.example.data.GarageSheet
import com.example.data.GearboxMode
import com.example.data.GraphicsQuality
import com.example.data.TimeOfDay
import com.example.data.TuningLevels
import com.example.data.WeatherType
import com.example.formatToman
import com.example.ui.theme.AmberGauge
import com.example.ui.theme.CrimsonRedline
import com.example.ui.theme.CyanNos
import com.example.ui.theme.ElevatedGunmetal
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun TuningSheet(vm: GameEngineViewModel, spec: CarSpec, tuning: TuningLevels, cashToman: Long) {
    val hp = tuning.effectiveHp(spec.baseHp).toInt()
    val tq = tuning.effectiveTorque(spec.baseTorqueNm).toInt()
    val z100 = tuning.effectiveZeroToHundred(spec.zeroToHundredSec)
    val top = tuning.effectiveTopSpeed(spec.topSpeedKmh).toInt()

    GarageSideSheetFrame("تیونینگ موتور و داینو", onClose = { vm.openSheet(GarageSheet.NONE) }) {
        // Real-time Dyno Power & Torque Graph
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = ElevatedGunmetal,
            border = BorderStroke(1.dp, GlassBorder),
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp),
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("نمودار داینو (قدرت / گشتاور)", style = MaterialTheme.typography.labelMedium.copy(color = TextSecondary))
                    Text("$hp اسب • $tq نیوتن", style = MaterialTheme.typography.labelMedium.copy(color = AmberGauge, fontWeight = FontWeight.Bold))
                }
                Spacer(Modifier.height(6.dp))
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width; val h = size.height
                    // Grid
                    for (i in 1..3) {
                        val y = h * i / 4f
                        drawLine(Color.White.copy(alpha = 0.08f), Offset(0f, y), Offset(w, y), 1f)
                    }
                    val hpPath = Path()
                    val tqPath = Path()
                    val maxRef = maxOf(hp.toFloat(), tq.toFloat(), 150f) * 1.15f
                    val steps = 28
                    for (i in 0..steps) {
                        val t = i.toFloat() / steps
                        val x = w * t
                        val tqVal = tq * (0.65f + 0.35f * sin(t * PI.toFloat() * 0.92f))
                        val hpVal = hp * (0.20f + 0.80f * sin(t * PI.toFloat() * 0.62f))
                        val yTq = h - (tqVal / maxRef) * h * 0.9f
                        val yHp = h - (hpVal / maxRef) * h * 0.9f
                        if (i == 0) {
                            tqPath.moveTo(x, yTq); hpPath.moveTo(x, yHp)
                        } else {
                            tqPath.lineTo(x, yTq); hpPath.lineTo(x, yHp)
                        }
                    }
                    drawPath(tqPath, color = CyanNos, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                    drawPath(hpPath, color = CrimsonRedline, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                }
            }
        }

        // Before/After summary row
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MiniStat("۰ تا ۱۰۰", String.format("%.1f ث", z100), AmberGauge)
            MiniStat("حداکثر سرعت", "$top km/h", CyanNos)
            MiniStat("وزن", "${tuning.effectiveWeight(spec.weightKg).toInt()} kg", EmeraldOk)
        }

        // Upgrade items
        val parts = listOf(
            Triple("engine", "تقویت موتور و پیستون", Pair(tuning.engine, 9_000_000L)),
            Triple("turbo", "توربوشارژر و اینترکولر", Pair(tuning.turbo, 14_000_000L)),
            Triple("exhaust", "هدرز و سیستم اگزوز", Pair(tuning.exhaust, 6_500_000L)),
            Triple("brakes", "سیستم ترمز مسابقه‌ای", Pair(tuning.brakes, 5_500_000L)),
            Triple("tires", "لاستیک سمی‌اسلیک و چسبندگی", Pair(tuning.tires, 7_000_000L)),
            Triple("weight", "کاهش وزن شاسی", Pair(tuning.weightReduction, 8_000_000L)),
            Triple("nos", "کیت نیتروژن NOS", Pair(tuning.nos, 11_000_000L)),
        )
        parts.forEach { (key, title, lvlCost) ->
            val level = lvlCost.first
            val nextCost = lvlCost.second * (level + 1)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ElevatedGunmetal.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium.copy(color = TextPrimary))
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (i in 0..3) {
                                Box(
                                    modifier = Modifier
                                        .width(24.dp)
                                        .height(6.dp)
                                        .background(if (i < level) AmberGauge else Color.White.copy(alpha = 0.14f), RoundedCornerShape(3.dp)),
                                )
                            }
                        }
                    }
                    Button(
                        onClick = { vm.upgradeTuningPart(key, nextCost) },
                        enabled = level < 4 && cashToman >= nextCost,
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonRedline),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text(
                            text = if (level >= 4) "حداکثر" else "${formatToman(nextCost / 1_000_000L)}م",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        }

        // Final drive gear ratio bias
        Text("ضریب دیفرانسیل (سرعت ← شتاب)", style = MaterialTheme.typography.labelLarge.copy(color = TextPrimary))
        Slider(
            value = tuning.finalDriveBias,
            onValueChange = { vm.updateFinalDrive(it) },
            valueRange = 0.85f..1.15f,
            colors = SliderDefaults.colors(thumbColor = CyanNos, activeTrackColor = CyanNos),
        )
    }
}

@Composable
fun SettingsSheet(vm: GameEngineViewModel, s: GameSettings) {
    GarageSideSheetFrame("تنظیمات و آب‌وهوا", onClose = { vm.openSheet(GarageSheet.NONE) }) {
        Text("مدل‌های اقتباس‌شده • CC BY 4.0\nپژو ۴۰۵ • Mehrdad995    پژو ۲۰۶ • thcyrax",color=TextSecondary)
        Text("جای کنترل‌ها",color=AmberGauge)
        Text("ارتفاع سمت چپ",color=TextPrimary)
        Slider(value=s.leftLift,valueRange=0f..64f,onValueChange={v->vm.updateSettings{it.copy(leftLift=v)}})
        Text("ارتفاع سمت راست",color=TextPrimary)
        Slider(value=s.rightLift,valueRange=0f..64f,onValueChange={v->vm.updateSettings{it.copy(rightLift=v)}})
        Text("فاصله از لبه",color=TextPrimary)
        Slider(value=s.inset,valueRange=0f..32f,onValueChange={v->vm.updateSettings{it.copy(inset=v)}})
        Text("زمان روز", style = MaterialTheme.typography.labelLarge.copy(color = AmberGauge))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TimeOfDay.entries.forEach { t ->
                ToggleChip(t.titleFa, s.timeOfDay == t) { vm.updateSettings { it.copy(timeOfDay = t) } }
            }
        }

        Text("آب‌وهوا", style = MaterialTheme.typography.labelLarge.copy(color = AmberGauge))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WeatherType.entries.forEach { w ->
                ToggleChip(w.titleFa, s.weather == w) { vm.updateSettings { it.copy(weather = w) } }
            }
        }

        Text("روش کنترل خودرو", style = MaterialTheme.typography.labelLarge.copy(color = TextPrimary))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ControlType.entries.forEach { ct ->
                ToggleChip(ct.titleFa, s.controlType == ct) { vm.updateSettings { it.copy(controlType = ct) } }
            }
        }

        Text("گیربکس", style = MaterialTheme.typography.labelLarge.copy(color = TextPrimary))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GearboxMode.entries.forEach { gb ->
                ToggleChip(gb.titleFa, s.gearboxMode == gb) { vm.updateSettings { it.copy(gearboxMode = gb) } }
            }
        }

        Text("کیفیت گرافیک", style = MaterialTheme.typography.labelLarge.copy(color = TextPrimary))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GraphicsQuality.entries.forEach { q ->
                ToggleChip(q.titleFa, s.graphicsQuality == q) { vm.updateSettings { it.copy(graphicsQuality = q) } }
            }
        }

        Text("حساسیت فرمان  "+(s.steeringSensitivity*100).toInt()+"٪",color=TextPrimary)
        Slider(value=s.steeringSensitivity,valueRange=.6f..1.6f,onValueChange={v->vm.updateSettings{it.copy(steeringSensitivity=v)}})
        Text("تراکم ترافیک: ${(s.trafficDensity * 100).toInt()}%", style = MaterialTheme.typography.labelLarge.copy(color = TextPrimary))
        Slider(value = s.trafficDensity, onValueChange = { v -> vm.updateSettings { it.copy(trafficDensity = v) } })

        Text("صدای موتور: ${(s.engineVolume * 100).toInt()}%", style = MaterialTheme.typography.labelLarge.copy(color = TextPrimary))
        Slider(value = s.engineVolume, onValueChange = { v -> vm.updateSettings { it.copy(engineVolume = v) } })

        Text("صدای جلوه‌ها و بوق: ${(s.sfxVolume * 100).toInt()}%", style = MaterialTheme.typography.labelLarge.copy(color = TextPrimary))
        Slider(value = s.sfxVolume, onValueChange = { v -> vm.updateSettings { it.copy(sfxVolume = v) } })

        SettingSwitch("ترمز ضدقفل (ABS)", s.absEnabled) { v -> vm.updateSettings { it.copy(absEnabled = v) } }
        SettingSwitch("کنترل کشش (TCS)", s.tcsEnabled) { v -> vm.updateSettings { it.copy(tcsEnabled = v) } }
        SettingSwitch("کنترل پایداری (ESC)", s.escEnabled) { v -> vm.updateSettings { it.copy(escEnabled = v) } }
        SettingSwitch("مصرف سوخت واقعی", s.fuelEnabled) { v -> vm.updateSettings { it.copy(fuelEnabled = v) } }
        SettingSwitch("آسیب‌دیدگی برخورد", s.damageEnabled) { v -> vm.updateSettings { it.copy(damageEnabled = v) } }
        SettingSwitch("لرزش هنگام تصادف", s.vibrateOnCrash) { v -> vm.updateSettings { it.copy(vibrateOnCrash = v) } }
        SettingSwitch("چیدمان چپ‌دست", s.flipControls) { v -> vm.updateSettings { it.copy(flipControls = v) } }
    }
}

@Composable
private fun MiniStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
        Text(value, style = MaterialTheme.typography.titleMedium.copy(color = color, fontWeight = FontWeight.Bold))
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
