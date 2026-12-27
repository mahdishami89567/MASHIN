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

    GarageSideSheetFrame("تیونینگ موتور و داینو", onClose = { vm.openSheet(GarageSheet.UPGRADES) }) {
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

        Button(onClick={vm.openSheet(GarageSheet.UPGRADES)}){Text("بازگشت به تقویت")}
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
private fun MiniStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
        Text(value, style = MaterialTheme.typography.titleMedium.copy(color = color, fontWeight = FontWeight.Bold))
    }
}

