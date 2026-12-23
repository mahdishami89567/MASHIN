package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsScore
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.GameEngineViewModel
import com.example.data.CarCatalog
import com.example.data.CarCustomization
import com.example.data.GameMode
import com.example.data.GameSettings
import com.example.data.GarageSheet
import com.example.data.PlayerProfile
import com.example.data.TuningLevels
import com.example.formatToman
import com.example.ui.theme.AmberGauge
import com.example.ui.theme.CrimsonRedline
import com.example.ui.theme.CyanNos
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassPanel
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun GarageMenuOverlay(
    vm: GameEngineViewModel,
    profile: PlayerProfile,
    settings: GameSettings,
    activeMode: GameMode,
    previewCarId: String,
    customization: CarCustomization,
    tuning: TuningLevels,
    activeSheet: GarageSheet,
) {
    val carSpec = CarCatalog.byId(previewCarId)
    val effHp = tuning.effectiveHp(carSpec.baseHp).toInt()
    val effTop = tuning.effectiveTopSpeed(carSpec.topSpeedKmh).toInt()

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-screen touch layer behind UI for 3D Garage orbit & pinch-zoom
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        vm.orbitGarage(pan.x, pan.y)
                        if (zoom != 1f) vm.zoomGarage(zoom)
                    }
                },
        )

        // Subtle vignette gradients so text stays ultra-legible over the live 3D garage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color(0xBB070A0F), Color.Transparent))),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC070A0F)))),
        )

        // Top Bar: Cash (Toman), Level/XP, Offline indicator, Profile, Settings
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Brand + Player Level chip
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = GlassPanel,
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier
                        .clickable { vm.openSheet(GarageSheet.PROFILE) }
                        .testTag("profile_chip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(CrimsonRedline),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${profile.level}",
                                style = MaterialTheme.typography.titleMedium.copy(color = TextPrimary, fontWeight = FontWeight.Bold),
                            )
                        }
                        Column {
                            Text(
                                text = profile.username,
                                style = MaterialTheme.typography.labelLarge.copy(color = TextPrimary, fontWeight = FontWeight.SemiBold),
                            )
                            Text(
                                text = "تجربه: ${profile.xp}/۵۰۰",
                                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary),
                            )
                        }
                    }
                }

                // Toman Cash Chip
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = GlassPanel,
                    border = BorderStroke(1.dp, AmberGauge.copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = formatToman(profile.cashToman),
                            style = MaterialTheme.typography.titleMedium.copy(color = AmberGauge, fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "تومان",
                            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary),
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Honest Offline Status Button
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = GlassPanel,
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier
                        .clickable { vm.openSheet(GarageSheet.ONLINE_INFO) }
                        .testTag("online_status_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.WifiOff,
                            contentDescription = "وضعیت آفلاین",
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "آفلاین",
                            style = MaterialTheme.typography.labelMedium.copy(color = TextSecondary),
                        )
                    }
                }

                Surface(shape = CircleShape, color = GlassPanel, border = BorderStroke(1.dp, GlassBorder)) {
                    IconButton(
                        onClick = { vm.openSheet(GarageSheet.SETTINGS) },
                        modifier = Modifier.testTag("settings_button"),
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "تنظیمات", tint = TextPrimary)
                    }
                }
            }
        }

        // Floating Active Car Spec Badge (top-right side in RTL, opposite sheet)
        if (activeSheet == GarageSheet.NONE) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = GlassPanel,
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = 18.dp, bottom = 92.dp),
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(
                        text = carSpec.nameFa,
                        style = MaterialTheme.typography.titleMedium.copy(color = TextPrimary, fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "${carSpec.categoryFa} • ${carSpec.drivetrain.labelFa}",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary),
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "$effHp اسب‌بخار",
                            style = MaterialTheme.typography.labelMedium.copy(color = AmberGauge),
                        )
                        Text(
                            text = "$effTop کیلومتر",
                            style = MaterialTheme.typography.labelMedium.copy(color = CyanNos),
                        )
                    }
                    Text(
                        text = "برای چرخش بکشید • با دو انگشت زوم کنید",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary.copy(alpha = 0.72f)),
                    )
                }
            }
        }

        // Bottom Menu Navigation Bar + Big Crimson Play CTA
        if (activeSheet == GarageSheet.NONE) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Scrollable menu pills
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GarageNavPill("حالت بازی", Icons.Default.SportsScore, false) { vm.openSheet(GarageSheet.MODES) }
                    GarageNavPill("نمایشگاه", Icons.Default.DirectionsCar, false) { vm.openSheet(GarageSheet.SHOWROOM) }
                    GarageNavPill("اسپرت‌سازی", Icons.Default.Palette, false) { vm.openSheet(GarageSheet.CUSTOMIZE) }
                    GarageNavPill("تیونینگ", Icons.Default.Build, false) { vm.openSheet(GarageSheet.TUNING) }
                    GarageNavPill("تنظیمات", Icons.Default.Speed, false) { vm.openSheet(GarageSheet.SETTINGS) }
                    GarageNavPill("پروفایل", Icons.Default.Person, false) { vm.openSheet(GarageSheet.PROFILE) }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Button(
                    onClick = { vm.startDriving(activeMode) },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonRedline, contentColor = TextPrimary),
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("start_driving_button"),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "شروع رانندگی", modifier = Modifier.size(26.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "شروع رانندگی",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp),
                        )
                        Text(
                            text = activeMode.titleFa,
                            style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary.copy(alpha = 0.85f)),
                        )
                    }
                }
            }
        }

        // Animated Side Sheet Overlay (keeps live 3D car visible on the other side!)
        AnimatedVisibility(
            visible = activeSheet != GarageSheet.NONE,
            enter = fadeIn() + slideInHorizontally(initialOffsetX = { -it }),
            exit = fadeOut() + slideOutHorizontally(targetOffsetX = { -it }),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 64.dp, bottom = 12.dp, end = 12.dp),
        ) {
            when (activeSheet) {
                GarageSheet.MODES -> ModesSheet(vm, activeMode)
                GarageSheet.SHOWROOM -> ShowroomSheet(vm, profile, previewCarId)
                GarageSheet.CUSTOMIZE -> CustomizeSheet(vm, customization)
                GarageSheet.TUNING -> TuningSheet(vm, carSpec, tuning, profile.cashToman)
                GarageSheet.SETTINGS -> SettingsSheet(vm, settings)
                GarageSheet.PROFILE -> ProfileSheet(vm, profile)
                GarageSheet.ONLINE_INFO -> OnlineInfoSheet(vm)
                GarageSheet.NONE -> {}
            }
        }
    }
}

@Composable
private fun GarageNavPill(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) CrimsonRedline else GlassPanel,
        border = BorderStroke(1.dp, if (selected) CrimsonRedline else GlassBorder),
        modifier = Modifier
            .height(50.dp)
            .clickable(onClick = onClick)
            .testTag("nav_$label"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = label, tint = if (selected) TextPrimary else AmberGauge, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(color = TextPrimary, fontWeight = FontWeight.Medium),
            )
        }
    }
}
