package com.example.ui
import com.example.engine.Ahar
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState

import androidx.compose.animation.AnimatedVisibility
import com.example.engine.Streets
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.GameEngineViewModel
import com.example.ModeResultState
import com.example.data.ControlType
import com.example.data.GameMode
import com.example.data.GameSettings
import com.example.data.GearboxMode
import com.example.data.HudTelemetry
import com.example.engine.CityBuilder
import com.example.engine.MinimapBuilding
import com.example.formatToman
import com.example.ui.theme.AmberGauge
import com.example.ui.theme.CrimsonRedline
import com.example.ui.theme.CyanNos
import com.example.ui.theme.ElevatedGunmetal
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassPanel
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.engine.Iran
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun DrivingHudOverlay(
    vm: GameEngineViewModel,
    telemetry: HudTelemetry,
    settings: GameSettings,
    activeMode: GameMode,
    isPaused: Boolean,
    photoMode: Boolean,
    modeResult: ModeResultState?,
    minimapBuildings: List<MinimapBuilding>,
) {
    var country by remember { mutableStateOf(false) }
    var overview by remember { mutableStateOf(false) }
    var utilityExpanded by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        if (photoMode) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = GlassPanel,
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(16.dp)
                    .clickable { vm.togglePhotoMode() }
                    .testTag("exit_photo_mode"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = "خروج از حالت عکاسی", tint = AmberGauge, modifier = Modifier.size(18.dp))
                    Text("خروج از عکاسی", style = MaterialTheme.typography.labelLarge.copy(color = TextPrimary))
                }
            }
            return@Box
        }

        RoomBar(vm, Modifier.align(Alignment.TopCenter).padding(top=65.dp))
        // Top Bar (Minimap on left physical side, Mode score/banner center, Pause/Camera/Utility right)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                // Minimap + FPS
                Column(horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CityMinimap(telemetry, minimapBuildings){ country=!Ahar.inside(telemetry.playerZ) && (kotlin.math.abs(telemetry.playerX)>750f || kotlin.math.abs(telemetry.playerZ)>580f); overview=true }
                }

                // Center Mode Telemetry / Status Banner
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (activeMode != GameMode.FREE_DRIVE) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = GlassPanel,
                            border = BorderStroke(1.dp, AmberGauge.copy(alpha = 0.45f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${telemetry.modeTimerSec.toInt()}s",
                                    style = MaterialTheme.typography.titleMedium.copy(color = CrimsonRedline, fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    text = when (activeMode) {
                                        GameMode.TIME_TRIAL -> "${telemetry.checkpointsPassed}/${telemetry.checkpointsTotal}"
                                        GameMode.TRAFFIC -> "سبقت: ${telemetry.nearMissCount}"
                                        else -> "امتیاز: ${telemetry.modeScore}"
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(color = AmberGauge, fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = telemetry.isDrifting && telemetry.driftScoreActive > 15) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CrimsonRedline.copy(alpha = 0.85f),
                        ) {
                            Text(
                                text = "دریفت +${telemetry.driftScoreActive}  (x${telemetry.driftCombo})",
                                style = MaterialTheme.typography.titleMedium.copy(color = TextPrimary, fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                    }

                    if (telemetry.statusBannerFa != null) {
                        Surface(shape = RoundedCornerShape(10.dp), color = GlassPanel, border = BorderStroke(1.dp, CyanNos.copy(alpha = 0.5f))) {
                            Text(
                                text = telemetry.statusBannerFa,
                                style = MaterialTheme.typography.labelLarge.copy(color = CyanNos, fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                    }
                    if (telemetry.nearGasStation) {
                        Surface(shape = RoundedCornerShape(10.dp), color = EmeraldOk.copy(alpha = 0.88f)) {
                            Text(
                                text = "پمپ بنزین: برای سوخت‌گیری و تعمیر توقف کنید",
                                style = MaterialTheme.typography.labelMedium.copy(color = Color.Black, fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                // Right Top Controls: Camera, Reset, Utility Drawer, Pause
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HudIconButton(Icons.Default.Videocam, "تغییر دوربین", testTag = "camera_cycle_button") { vm.cycleCamera() }
                        HudIconButton(Icons.Default.Refresh, "برگشت به جاده", testTag = "reset_road_button") { vm.resetToRoad() }
                        HudIconButton(
                            if (utilityExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            "ابزارهای خودرو",
                            testTag = "utility_toggle_button",
                        ) { utilityExpanded = !utilityExpanded }
                        HudIconButton(Icons.Default.Pause, "توقف بازی", testTag = "pause_button") { vm.togglePause() }
                    }

                    AnimatedVisibility(visible = utilityExpanded) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = GlassPanel,
                            border = BorderStroke(1.dp, GlassBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                HudSmallChip("چراغ", telemetry.headlightsOn, AmberGauge) { vm.toggleHeadlights() }
                                HudSmallChip("نور بالا", telemetry.highBeamOn, CyanNos) { vm.toggleHighBeam() }
                                HudSmallChip("چپ", telemetry.leftSignal, EmeraldOk) { vm.toggleLeftSignal() }
                                HudSmallChip("راست", telemetry.rightSignal, EmeraldOk) { vm.toggleRightSignal() }
                                HudSmallChip("فلاشر", telemetry.hazardOn, CrimsonRedline) { vm.toggleHazard() }
                                IconButton(onClick = { vm.toggleWipers() }) {
                                    Icon(Icons.Default.WaterDrop, contentDescription = "برف‌پاک‌کن", tint = if (telemetry.wipersOn) CyanNos else TextSecondary)
                                }
                                IconButton(onClick = { vm.cycleTimeOfDay() }) {
                                    Icon(Icons.Default.WbSunny, contentDescription = "تغییر زمان", tint = AmberGauge)
                                }
                                IconButton(onClick = { vm.togglePhotoMode() }) {
                                    Icon(Icons.Default.CameraAlt, contentDescription = "حالت عکاسی", tint = TextPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Controls & Center Dashboard Cluster (LTR physical layout!)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            val steerBlock: @Composable () -> Unit = {
                when (settings.controlType) {
                    ControlType.BUTTONS -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            HoldButton(
                                label = "",
                                color = Color.White.copy(alpha=0.23f),
                                borderColor = Color.White.copy(alpha=0.32f),
                                modifier = Modifier.size(72.dp).testTag("steer_left_button"),
                                onPressChange = { p -> vm.updateInput { it.copy(steerLeft = p) } },
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "پیچ به چپ", tint = TextPrimary, modifier = Modifier.size(44.dp))
                            }
                            HoldButton(
                                label = "",
                                color = Color.White.copy(alpha=0.23f),
                                borderColor = Color.White.copy(alpha=0.32f),
                                modifier = Modifier.size(72.dp).testTag("steer_right_button"),
                                onPressChange = { p -> vm.updateInput { it.copy(steerRight = p) } },
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "پیچ به راست", tint = TextPrimary, modifier = Modifier.size(44.dp))
                            }
                        }
                    }
                    ControlType.STEERING_WHEEL -> {
                        RotarySteeringWheel(
                            onSteerChange = { s -> vm.updateInput { it.copy(wheelSteer = s) } },
                        )
                    }
                    ControlType.TILT -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = GlassPanel,
                            border = BorderStroke(1.dp, CyanNos.copy(alpha = 0.5f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text("کنترل حرکتی فعال", style = MaterialTheme.typography.labelMedium.copy(color = CyanNos))
                                Text("گوشی را کج کنید", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
                            }
                        }
                    }
                }
            }

            val pedalsBlock: @Composable () -> Unit = {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Secondary controls
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if(utilityExpanded) HoldButton(
                            label = "بوق",
                            color = GlassPanel,
                            borderColor = AmberGauge.copy(alpha = 0.5f),
                            modifier = Modifier.size(width = 58.dp, height = 48.dp).testTag("horn_button"),
                            onPressChange = { p -> vm.updateInput { it.copy(horn = p) } },
                        )
                        if(utilityExpanded) HoldButton(
                            label = "NOS",
                            color = CyanNos.copy(alpha = 0.25f),
                            borderColor = CyanNos,
                            modifier = Modifier.size(width = 62.dp, height = 48.dp).testTag("nos_button"),
                            onPressChange = { p -> vm.updateInput { it.copy(nos = p) } },
                        ) {
                            Icon(Icons.Default.FlashOn, contentDescription = "نیترو", tint = CyanNos, modifier = Modifier.size(22.dp))
                        }
                        if (settings.gearboxMode != GearboxMode.AUTO) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = GlassPanel,
                                border = BorderStroke(1.dp, GlassBorder),
                                modifier = Modifier.height(48.dp).clickable { vm.shiftDown() }.testTag("shift_down_button"),
                            ) {
                                Box(Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                    Text("دنده −", color = AmberGauge, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = GlassPanel,
                                border = BorderStroke(1.dp, GlassBorder),
                                modifier = Modifier.height(48.dp).clickable { vm.shiftUp() }.testTag("shift_up_button"),
                            ) {
                                Box(Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                    Text("دنده +", color = EmeraldOk, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }
                    }

                    // Main Pedals row
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                        if (settings.gearboxMode == GearboxMode.MANUAL_CLUTCH) {
                            HoldButton(
                                label = "کلاچ",
                                color = Color.Black.copy(alpha=0.32f),
                                borderColor = TextSecondary,
                                modifier = Modifier.size(width = 58.dp, height = 84.dp).testTag("clutch_pedal"),
                                onPressChange = { p -> vm.updateInput { it.copy(clutch = if (p) 1f else 0f) } },
                            )
                        }
                        HoldButton(
                            label = "دستی",
                            color = Color.Black.copy(alpha=0.32f),
                            borderColor = AmberGauge,
                            modifier = Modifier.size(width = 56.dp, height = 54.dp).testTag("handbrake_button"),
                            onPressChange = { p -> vm.updateInput { it.copy(handbrake = p) } },
                        )
                        HoldButton(
                            label = "ترمز",
                            color = Color.Black.copy(alpha=0.24f),
                            borderColor = Color.White.copy(alpha=0.38f),
                            modifier = Modifier.size(width = 76.dp, height = 96.dp).testTag("brake_pedal"),
                            onPressChange = { p -> vm.updateInput { it.copy(brake = if (p) 1f else 0f) } },
                        )
                        HoldButton(
                            label = "گاز",
                            color = Color.Black.copy(alpha=0.24f),
                            borderColor = Color.White.copy(alpha=0.38f),
                            modifier = Modifier.size(width = 86.dp, height = 114.dp).testTag("gas_pedal"),
                            onPressChange = {},
                            pedal = { pressure -> vm.updateInput { it.copy(throttle = pressure) } },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Box(Modifier.padding(start=settings.inset.dp,bottom=settings.leftLift.dp)){if (settings.flipControls) pedalsBlock() else steerBlock()}
                if(telemetry.cameraMode==com.example.data.CameraMode.COCKPIT && !utilityExpanded){
                    val gear=when(telemetry.gear){-1->"R";0->"N";else->telemetry.gear.toString()}
                    Text("${telemetry.speedKmh} km/h   •   $gear",color=Color.White,fontSize=12.sp,
                        modifier=Modifier.background(Color(0xaa10151b),CircleShape).clickable{utilityExpanded=true}.padding(horizontal=10.dp,vertical=5.dp))
                } else if(utilityExpanded || activeMode!=GameMode.FREE_DRIVE) {
                    SpeedometerCluster(telemetry = telemetry, fuelEnabled = settings.fuelEnabled)
                } else {
                    val gear=when(telemetry.gear){ -1->"R";0->"N";else->telemetry.gear.toString() }
                    Surface(shape=CircleShape,color=Color.Black.copy(alpha=0.55f),modifier=Modifier.clickable{utilityExpanded=true}){
                        Row(Modifier.padding(horizontal=13.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){
                            Text("${telemetry.speedKmh} km/h",color=Color.White,fontSize=14.sp,fontWeight=FontWeight.Bold)
                            Text(gear,color=AmberGauge,fontWeight=FontWeight.Bold)
                            if(settings.fuelEnabled && telemetry.fuelPercent<0.2f)Text("سوخت",color=AmberGauge,fontSize=11.sp)
                            if(telemetry.healthPercent<0.3f)Text("تعمیر",color=CrimsonRedline,fontSize=11.sp)
                        }
                    }
                }
                Box(Modifier.padding(end=settings.inset.dp,bottom=settings.rightLift.dp)){if (settings.flipControls) steerBlock() else pedalsBlock()}
            }
        }

        // Pause Modal Dialog
        if (isPaused) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xAA070A0F))
                    .clickable(enabled = false) {},
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = GlassPanel,
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier.width(300.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("بازی متوقف شد", style = MaterialTheme.typography.headlineMedium.copy(color = TextPrimary))
                        Button(
                            onClick = { vm.togglePause() },
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonRedline),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("ادامه رانندگی", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { vm.repairCar(); vm.togglePause() },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تعمیر و سوخت‌گیری")
                        }
                        OutlinedButton(
                            onClick = { vm.resetToRoad(); vm.togglePause() },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Text("برگشت به نقطه شروع")
                        }
                        OutlinedButton(
                            onClick = { vm.returnToGarage() },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("بازگشت به گاراژ")
                        }
                    }
                }
            }
        }

        // Mode Result Reward Dialog
        if (modeResult != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xBB070A0F)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = GlassPanel,
                    border = BorderStroke(1.dp, AmberGauge.copy(alpha = 0.6f)),
                    modifier = Modifier.width(320.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("پایان ${modeResult.mode.titleFa}", style = MaterialTheme.typography.headlineMedium.copy(color = AmberGauge))
                        Text("امتیاز: ${modeResult.score}", style = MaterialTheme.typography.titleLarge.copy(color = TextPrimary))
                        Text("پاداش: +${formatToman(modeResult.rewardToman)} تومان", style = MaterialTheme.typography.titleMedium.copy(color = EmeraldOk, fontWeight = FontWeight.Bold))
                        Text("تجربه: +${modeResult.rewardXp} XP", style = MaterialTheme.typography.bodyLarge.copy(color = CyanNos))
                        Spacer(Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { vm.startDriving(modeResult.mode) },
                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonRedline),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Text("تکرار", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { vm.returnToGarage() },
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Text("گاراژ")
                            }
                        }
                    }
                }
            }
        }
        if(!overview && !isPaused && modeResult==null && activeMode==GameMode.FREE_DRIVE &&
            telemetry.playerX in 35f..45f && telemetry.playerZ in -87f..-75f && telemetry.speedKmh in -5..5){
            Button(modifier=Modifier.align(Alignment.Center),onClick={
                vm.renderer.exitGarage=true
                vm.returnToGarage()
            }){Text(if(vm.renderer.room.state.value.code.isBlank()) "ورود به گاراژ" else "خروج از اتاق و ورود به گاراژ")}
        }
        if(overview && !isPaused && modeResult==null){
            androidx.activity.compose.BackHandler { overview=false }
            Box(Modifier.fillMaxSize().background(Color(0xFF101922)).clickable{overview=false},
                contentAlignment=Alignment.Center){
                Box(Modifier.fillMaxHeight().aspectRatio(1f)){StreetMap(telemetry,minimapBuildings,true,country)}
                Text("بستن  ×",color=Color.White,modifier=Modifier.align(Alignment.TopEnd).padding(18.dp))
                Button(onClick={country=!country},modifier=Modifier.align(Alignment.TopStart).padding(12.dp)){
                    Text(if(country)"نقشه اطراف" else "نقشه ایران")
                }
                if(activeMode==GameMode.FREE_DRIVE){
                    val here=Ahar.inside(telemetry.playerZ)
                    Column(Modifier.align(Alignment.CenterStart).padding(10.dp).width(158.dp).fillMaxHeight(.60f).verticalScroll(rememberScrollState())){
                        Button(onClick={vm.renderer.arrival=if(here)-1 else 0;overview=false}){Text(if(here)"بازگشت به تهران" else "سفر به اهر")}
                        if(here)Ahar.starts.forEachIndexed{i,p->
                            Button(onClick={vm.renderer.arrival=i;overview=false}){Text(p.name)}
                        }
                    }
                    if(here) Text("© OpenStreetMap contributors • ODbL",color=Color.White,modifier=Modifier.align(Alignment.BottomCenter))
                }
                if(!country && kotlin.math.abs(telemetry.playerX)<750 && kotlin.math.abs(telemetry.playerZ)<650)Text("گاراژ کنار پمپ بنزین • از سمت جنوب وارد شوید",color=Color.White,
                    fontSize=12.sp,modifier=Modifier.align(Alignment.BottomCenter).background(Color(0xE5101922)).padding(6.dp))
            }
        }
    }
}

@Composable
private fun SpeedometerCluster(telemetry: HudTelemetry, fuelEnabled: Boolean) {
    val gearText = when (telemetry.gear) {
        -1 -> "R"
        0 -> "N"
        else -> "${telemetry.gear}"
    }
    val rpmFrac = (telemetry.rpm / telemetry.maxRpm).coerceIn(0f, 1f)

    Surface(
        shape = RoundedCornerShape(9.dp),
        color = GlassPanel,
        border = BorderStroke(1.dp, GlassBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Circular RPM Arc + Speed
            Box(modifier = Modifier.size(62.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 4.dp.toPx()
                    val radius = size.minDimension * 0.46f
                    val c = center
                    for (i in 0..27) {
                        val angle = (135f + i * 10f) * PI.toFloat() / 180f
                        val major = i % 3 == 0
                        val inner = radius - if (major) 7.dp.toPx() else 3.dp.toPx()
                        drawLine(
                            if (i >= 23) CrimsonRedline else TextSecondary,
                            Offset(c.x + cos(angle)*inner, c.y + sin(angle)*inner),
                            Offset(c.x + cos(angle)*radius, c.y + sin(angle)*radius),
                            strokeWidth = if (major) 1.5.dp.toPx() else 0.8.dp.toPx()
                        )
                    }
                    drawArc(
                        color = Color.White.copy(alpha = 0.14f),
                        startAngle = 135f, sweepAngle = 270f, useCenter = false,
                        topLeft = Offset(stroke, stroke),
                        size = Size(size.width - stroke * 2, size.height - stroke * 2),
                        style = Stroke(stroke, cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = if (rpmFrac > 0.84f) CrimsonRedline else AmberGauge,
                        startAngle = 135f, sweepAngle = 270f * rpmFrac, useCenter = false,
                        topLeft = Offset(stroke, stroke),
                        size = Size(size.width - stroke * 2, size.height - stroke * 2),
                        style = Stroke(stroke, cap = StrokeCap.Round),
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${telemetry.speedKmh}",
                        style = MaterialTheme.typography.headlineMedium.copy(color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold),
                    )
                    Text("km/h", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (telemetry.gear == -1) CrimsonRedline else ElevatedGunmetal),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(gearText, style = MaterialTheme.typography.titleMedium.copy(color = AmberGauge, fontWeight = FontWeight.Bold))
                }
                MiniBar("NOS", telemetry.nosPercent, CyanNos)
                MiniBar("بدنه", telemetry.healthPercent, if (telemetry.healthPercent < 0.4f) CrimsonRedline else EmeraldOk)
                if (fuelEnabled) {
                    MiniBar("سوخت", telemetry.fuelPercent, AmberGauge)
                }
            }
        }
    }
}

@Composable
private fun MiniBar(label: String, value: Float, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 9.sp))
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.White.copy(alpha = 0.14f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(value.coerceIn(0f, 1f))
                    .height(5.dp)
                    .background(color),
            )
        }
    }
}

@Composable
private fun CityMinimap(telemetry: HudTelemetry, buildings: List<MinimapBuilding>,openMap:()->Unit) {
    Surface(shape=CircleShape,color=Color(0xDB14212C),border=BorderStroke(1.dp,GlassBorder),
        modifier=Modifier.size(104.dp).clickable(onClickLabel="نقشه شهر"){openMap()}){
        StreetMap(telemetry,buildings,false)
    }

}

@Composable
private fun StreetMap(telemetry:HudTelemetry,buildings:List<MinimapBuilding>,overview:Boolean,country:Boolean=false) {
    val ink=remember{android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{
        textAlign=android.graphics.Paint.Align.CENTER
        typeface=android.graphics.Typeface.DEFAULT_BOLD
    }}
    Canvas(modifier=Modifier.fillMaxSize().padding(4.dp)) {
            val central=overview && kotlin.math.abs(telemetry.playerX)<750 && kotlin.math.abs(telemetry.playerZ)<650
            val worldSpan = if(country)12200f else if(central)1550f else if(overview)900f else 320f
            val scale = size.width / worldSpan
            val cx=center.x+if(country)-1000f*scale else if(central)0f else telemetry.playerX*scale
            val cy=center.y+if(country)-2400f*scale else if(central)0f else telemetry.playerZ*scale

            if(country){
                val border=Path().apply{
                    val pts=Iran.outline
                    moveTo(cx-pts[0]*scale,cy-pts[1]*scale)
                    for(i in 2 until pts.size step 2)lineTo(cx-pts[i]*scale,cy-pts[i+1]*scale)
                    close()
                }
                drawPath(border,Color(0xff203d47))
                drawPath(border,Color(0xff518a98),style=Stroke(1.dp.toPx()))
            }
            for((a,b) in Iran.segments){
                val start=Offset(cx-a.x*scale,cy-a.z*scale)
                val end=Offset(cx-b.x*scale,cy-b.z*scale)
                if(maxOf(start.x,end.x)<-10 || minOf(start.x,end.x)>size.width+10 ||
                    maxOf(start.y,end.y)<-10 || minOf(start.y,end.y)>size.height+10)continue
                drawLine(if(country)AmberGauge else Color(0xffc7ba9c),start,end,if(country)1.4.dp.toPx() else 18*scale)
            }
            val here=Ahar.inside(telemetry.playerZ)
            val tiles=if(here&&!country)Ahar.tiles(telemetry.playerX,telemetry.playerZ,worldSpan*.55f+110f) else emptyList()
            if(!country && here){
                for(t in tiles){
                    for(b in t.homes)drawRect(Color(0xff485c66),Offset(cx-(b.x+b.w/2)*scale,cy-(b.z+b.d/2)*scale),androidx.compose.ui.geometry.Size(b.w*scale,b.d*scale))
                    for(r in t.roads)drawLine(if(r.w>=10)AmberGauge else Color(0xffbbd0db),Offset(cx-r.x*scale,cy-r.z*scale),Offset(cx-r.u*scale,cy-r.v*scale),maxOf(1f,r.w*scale))
                }
            }else if(!country){
            // Roads overlay (flip X so +X left maps naturally? Keep standard top-down)
            val roadColor = Color(0xFFB1BEC8)
            for(axis in CityBuilder.axes){
                val w=Streets.width(axis)*scale
                drawLine(roadColor,Offset(cx-axis*scale,cy-515f*scale),Offset(cx-axis*scale,cy+515f*scale),w)
                drawLine(roadColor,Offset(cx-515f*scale,cy-axis*scale),Offset(cx+515f*scale,cy-axis*scale),w)
            }
            drawCircle(roadColor,26f*scale,Offset(cx,cy))
            drawCircle(EmeraldOk,11.5f*scale,Offset(cx,cy))
            drawCircle(EmeraldOk,32f*scale,Offset(cx-285f*scale,cy-285f*scale))
            drawRect(Color(0xff28785c),Offset(cx+16f*scale,cy-89f*scale),Size(73f*scale,73f*scale))
            drawLine(Color(0xff677ca1),Offset(cx,cy-(Streets.tunnelZ-Streets.tunnelLength/2)*scale),
                Offset(cx,cy-(Streets.tunnelZ+Streets.tunnelLength/2)*scale),22f*scale)

            for(i in -500 until 500 step 8){
                val x=i.toFloat()
                drawLine(AmberGauge,Offset(cx-x*scale,cy-com.example.engine.Routes.passZ(x)*scale),
                    Offset(cx-(x+8f)*scale,cy-com.example.engine.Routes.passZ(x+8f)*scale),12f*scale)
            }
            drawLine(CyanNos,Offset(cx-350f*scale,cy-88f*scale),Offset(cx-350f*scale,cy+88f*scale),9f*scale)
            // Buildings
            for (b in buildings) {
                val left = cx - b.maxX * scale
                val top = cy - b.maxZ * scale
                val w = (b.maxX - b.minX) * scale
                val h = (b.maxZ - b.minZ) * scale
                drawRect(Color(0xFF364756), Offset(left, top), Size(w, h))
            }

            }
            val labels=ArrayList<android.graphics.RectF>()
            fun label(x:Float,z:Float,title:String,color:Int){
                val u=cx-x*scale
                var v=cy-z*scale
                if(u<0 || u>size.width || v<0 || v>size.height)return
                ink.textSize=if(overview)size.width*.028f else 10.dp.toPx()
                val pad=ink.textSize*.7f
                val half=ink.measureText(title)/2+pad*.65f
                val left=u.coerceIn(half,size.width-half)
                if(overview){
                    val bounds=android.graphics.RectF(left-half,v-pad,left+half,v+pad)
                    val shift=listOf(0,1,-1,2,-2,3,-3).firstOrNull{step->
                        bounds.offsetTo(left-half,v-pad+step*pad*2.15f)
                        bounds.top>=0 && bounds.bottom<size.height && labels.none{android.graphics.RectF.intersects(it,bounds)}
                    }?:return
                    labels.add(bounds)
                    v+=shift*pad*2.15f
                }
                ink.color=color
                drawContext.canvas.nativeCanvas.drawRoundRect(left-half,v-pad,left+half,v+pad,pad*.42f,pad*.42f,ink)
                ink.color=android.graphics.Color.WHITE
                drawContext.canvas.nativeCanvas.drawText(title,left,v-(ink.ascent()+ink.descent())/2,ink)
            }
            if(country){
                label(2350f,2120f,"اهر",0xff00684d.toInt())
                for((i,t) in Iran.towns.withIndex()){
                    drawCircle(AmberGauge,2.dp.toPx(),Offset(cx-t.x*scale,cy-t.z*scale))
                    val off=when(i){0->-180f;1->240f;2->-270f;3->360f;16->-430f;else->260f}
                    val dx=when(i){1->-90f;2->450f;else->0f}
                    label(t.x+dx,t.z+off,t.name,0xff142732.toInt())
                }
            }else if(here){
                if(overview){
                    val shown=mutableListOf<Ahar.Place>()
                    for(t in tiles)for(p in t.names){
                        if(kotlin.math.abs(p.x-telemetry.playerX)>365 || kotlin.math.abs(p.z-telemetry.playerZ)>400 ||
                            shown.any{it.name==p.name || (kotlin.math.abs(it.x-p.x)<190 && kotlin.math.abs(it.z-p.z)<64)})continue
                        shown.add(p)
                        label(p.x,p.z,p.name,0xff00684d.toInt())
                    }
                }
            }else{
            if(overview){
                label(0f,Streets.tunnelZ,"تونل البرز",0xff345996.toInt())
                label(350f,0f,"پل غرب",0xff006982.toInt())
                label(0f,0f,"میدان ولیعصر",0xff00684d.toInt())
                label(0f,524f,"جاده کوهستان",0xff985619.toInt())
                label(0f,-315f,"بلوار آزادی",0xff345996.toInt())
                label(-56f, 65f,"پارک شهر",0xff187047.toInt())
                label(285f,285f,"بوستان لاله",0xff187047.toInt())
                for(p in com.example.engine.Districts.places)label(p.x,p.z,p.name,0xff3d5267.toInt())
            }
            if(overview || (kotlin.math.abs(telemetry.playerX-Streets.gasX)<138f &&
                        kotlin.math.abs(telemetry.playerZ-Streets.gasZ)<138f))
                label(Streets.gasX,Streets.gasZ,if(overview)"پمپ بنزین" else "بنزین",0xffa32d67.toInt())
            label(40f,if(overview)-135f else -86f,"گاراژ",0xff9f5809.toInt())
            if(!central)for(t in Iran.towns.drop(1))label(t.x,t.z,t.name,0xff005c70.toInt())
            }
            // Traffic dots
            if(!country)for ((tx, tz) in telemetry.trafficDots) {
                drawCircle(AmberGauge.copy(alpha = 0.7f), 2.2f, Offset(cx - tx * scale, cy - tz * scale))
            }

            // Checkpoint beacon
            if (telemetry.hasCheckpoint) {
                drawCircle(CyanNos, 5f, Offset(cx - telemetry.checkpointX * scale, cy - telemetry.checkpointZ * scale))
            }

            // Player directional triangle
            val px = cx - (if(country&&here)2350f else telemetry.playerX) * scale
            val py = cy - (if(country&&here)1890f else telemetry.playerZ) * scale
            val yawDeg = Math.toDegrees(telemetry.playerYawRad.toDouble()).toFloat()
            rotate(degrees = -yawDeg, pivot = Offset(px, py)) {
                val path = Path().apply {
                    moveTo(px, py - 7.dp.toPx())
                    lineTo(px - 5.dp.toPx(), py + 5.dp.toPx())
                    lineTo(px + 5.dp.toPx(), py + 5.dp.toPx())
                    close()
                }
                drawPath(path,Color.White,style=Stroke(1.7.dp.toPx()))
                drawPath(path, CrimsonRedline)
            }
    }
}

@Composable
private fun RotarySteeringWheel(onSteerChange: (Float) -> Unit) {
    var angleDeg by remember { mutableFloatStateOf(0f) }
    Box(
        modifier = Modifier
            .size(124.dp)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { angleDeg = 0f; onSteerChange(0f) },
                    onDragCancel = { angleDeg = 0f; onSteerChange(0f) },
                    onDrag = { change, delta ->
                        val c=Offset(size.width/2f,size.height/2f)
                        val v=change.position-c
                        val prev=v-delta
                        val turn=if(prev.getDistance()<size.width*.17f || v.getDistance()<size.width*.17f)
                            delta.x*150f/size.width
                        else atan2(prev.x*v.y-prev.y*v.x,prev.x*v.x+prev.y*v.y)*180f/PI.toFloat()
                        angleDeg=(angleDeg+turn).coerceIn(-62f,62f)
                        onSteerChange(-angleDeg/62f)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension * 0.44f
            val c = Offset(size.width / 2f, size.height / 2f)
            rotate(angleDeg, c) {
                drawCircle(Color(0x99121821), r)
                drawCircle(Color(0xFF17191C), r, style = Stroke(14.dp.toPx()))
                drawCircle(Color(0xFF777D83), r, style = Stroke(2.dp.toPx()))
                drawCircle(Color(0xFF32363A), r - 5.dp.toPx(), style = Stroke(2.dp.toPx()))
                // Spokes
                drawLine(Color(0xFF94A3B8), Offset(c.x - r + 6f, c.y), Offset(c.x + r - 6f, c.y), 7.dp.toPx())
                drawLine(Color(0xFF94A3B8), c, Offset(c.x, c.y + r - 6f), 7.dp.toPx())
                // Red racing top stripe
                drawLine(CrimsonRedline, Offset(c.x, c.y - r - 5f), Offset(c.x, c.y - r + 11f), 6.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(Color(0xFF2D3034), 18.dp.toPx(), c)
                drawCircle(Color(0xFF777D83), 18.dp.toPx(), c, style = Stroke(1.dp.toPx()))
            }
        }
    }
}

@Composable
private fun HoldButton(
    label: String,
    color: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
    onPressChange: (Boolean) -> Unit,
    pedal: ((Float)->Unit)? = null,
    iconContent: (@Composable () -> Unit)? = null,
) {
    var pressed by remember { mutableStateOf(false) }
    Surface(
        shape = if(label.isEmpty()) CircleShape else RoundedCornerShape(16.dp),
        color = if (pressed) borderColor.copy(alpha = 0.65f) else color,
        border = BorderStroke(if (pressed) 2.dp else 1.2.dp, borderColor),
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down=awaitFirstDown(requireUnconsumed = false)
                pressed = true
                onPressChange(true)
                try {
                    if(pedal==null)waitForUpOrCancellation()
                    else {
                        var touch=down
                        while(touch.pressed){
                            pedal((1.48f-touch.position.y/size.height*1.32f).coerceIn(0.16f,1f))
                            touch=awaitPointerEvent().changes.firstOrNull{it.id==down.id}?:break
                        }
                    }
                } finally {
                    pedal?.invoke(0f)
                    pressed = false
                    onPressChange(false)
                }
            }
        },
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (iconContent != null) iconContent()
            if(label=="گاز" || label=="ترمز"){
                Canvas(Modifier.fillMaxSize().padding(8.dp)){
                    val w=size.width*(if(label=="گاز")0.56f else 0.82f)
                    val h=size.height*0.73f
                    val left=(size.width-w)/2
                    val tint=if(label=="گاز")Color(0xff97f7ce) else Color(0xffffaf95)
                    drawRoundRect(if(pressed)tint else Color.White.copy(alpha=0.58f),Offset(left,0f),Size(w,h),androidx.compose.ui.geometry.CornerRadius(w*0.2f))
                    for(i in 1..3)for(j in 1..5)drawCircle(Color.Black.copy(alpha=0.62f),w*0.063f,Offset(left+i*w/4,j*h/6))
                }
                Text(label,Modifier.align(Alignment.BottomCenter).padding(bottom=4.dp),fontSize=11.sp,color=Color.White)
            }else if (label.isNotEmpty()) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium.copy(color = TextPrimary, fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

@Composable
private fun HudIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(shape = CircleShape, color = GlassPanel, border = BorderStroke(1.dp, GlassBorder)) {
        IconButton(onClick = onClick, modifier = Modifier.testTag(testTag)) {
            Icon(icon, contentDescription = contentDescription, tint = TextPrimary)
        }
    }
}

@Composable
private fun HudSmallChip(label: String, active: Boolean, activeColor: Color, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (active) activeColor.copy(alpha = 0.28f) else Color.Transparent,
        border = BorderStroke(1.dp, if (active) activeColor else GlassBorder),
        modifier = Modifier
            .height(48.dp)
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall.copy(color = if (active) activeColor else TextSecondary, fontWeight = FontWeight.Bold))
        }
    }
}

@Composable
private fun CabinCluster(t:HudTelemetry,fuel:Boolean,expand:()->Unit){
    val ink=remember{android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{
        textAlign=android.graphics.Paint.Align.CENTER
        typeface=android.graphics.Typeface.DEFAULT_BOLD
        color=android.graphics.Color.WHITE
    }}
    Canvas(Modifier.width(172.dp).height(66.dp).background(Color(0xe508111c),RoundedCornerShape(24.dp)).clickable{expand()}){
        val r=size.height*.4f
        fun dial(x:Float,ratio:Float,title:String,unit:String,tint:Color){
            val c=Offset(x,center.y)
            val bounds=Size(2*r,2*r)
            val pos=c-Offset(r,r)
            val stroke=Stroke(3.dp.toPx())
            drawArc(Color(0xff344355),135f,270f,false,pos,bounds,style=stroke)
            drawArc(tint,135f,270f*ratio.coerceIn(0f,1f),false,pos,bounds,style=stroke)
            for(i in 0..24){
                val angle=(135f+i*11.25f)*PI.toFloat()/180f
                val dir=Offset(cos(angle),sin(angle))
                drawLine(if(i>=21)CrimsonRedline else Color.LightGray,c+dir*(r*.87f),c+dir*(r*(if(i%4==0).73f else .81f)),1.dp.toPx())
            }
            ink.textSize=15.dp.toPx()
            drawContext.canvas.nativeCanvas.drawText(title,x,c.y+5.dp.toPx(),ink)
            ink.textSize=8.dp.toPx()
            drawContext.canvas.nativeCanvas.drawText(unit,x,c.y+r*.76f,ink)
        }
        dial(size.width*.21f,t.speedKmh/260f,t.speedKmh.toString(),"km/h",CyanNos)
        dial(size.width*.79f,t.rpm/t.maxRpm,t.rpm.toInt().toString(),"RPM",if(t.rpm>t.maxRpm*.85f)CrimsonRedline else AmberGauge)
        ink.textSize=20.dp.toPx()
        drawContext.canvas.nativeCanvas.drawText(when(t.gear){-1->"R";0->"N";else->t.gear.toString()},center.x,center.y+4.dp.toPx(),ink)
        if(fuel){
            val start=Offset(center.x-12.dp.toPx(),center.y+16.dp.toPx())
            drawLine(Color.Gray,start,start+Offset(24.dp.toPx(),0f),3.dp.toPx())
            drawLine(if(t.fuelPercent<.2f)CrimsonRedline else EmeraldOk,start,start+Offset(24.dp.toPx()*t.fuelPercent,0f),3.dp.toPx())
        }
    }
}
