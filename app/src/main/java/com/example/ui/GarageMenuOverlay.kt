package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.style.TextOverflow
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
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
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
    shop:com.example.MyketShop,
    profile: PlayerProfile,
    settings: GameSettings,
    activeMode: GameMode,
    previewCarId: String,
    customization: CarCustomization,
    tuning: TuningLevels,
    activeSheet: GarageSheet,
) {
    var spinning by remember { mutableStateOf(vm.renderer.garageTurntable) }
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
                        spinning=false;vm.renderer.garageTurntable=false
                        vm.orbitGarage(pan.x, pan.y)
                        if (zoom != 1f) vm.zoomGarage(zoom)
                    }
                },
        )

        val yellow=Color(0xFFFFC12D)
        val ink=Color(0xFF0D131D)
        val cars=profile.ownedCarIds.toList()
        val current=cars.indexOf(previewCarId)
        fun cycle(step:Int){
            if(cars.isNotEmpty())vm.selectOwnedCar(cars[(current+step+cars.size)%cars.size])
        }
        val title=carSpec.nameFa
        if(activeSheet==GarageSheet.START){DriveChoice(vm,previewCarId,activeMode,settings);return@Box}
        if(activeSheet==GarageSheet.PARTS){PartMap(vm,carSpec,profile.cashToman);return@Box}
        if(activeSheet==GarageSheet.UPGRADES){UpgradeBay(vm,carSpec,tuning,profile.cashToman);return@Box}
        if(activeSheet==GarageSheet.SHOWROOM){
            ShowroomSheet(vm,profile,previewCarId,tuning)
            return@Box
        }
        if(activeSheet==GarageSheet.STORE){
            CoinStore(vm,profile,shop)
            return@Box
        }
        Box(Modifier.fillMaxWidth().height(120.dp).background(
            Brush.verticalGradient(listOf(Color(0xFA060C15),Color.Transparent))))
        Box(Modifier.fillMaxWidth().height(104.dp).align(Alignment.BottomCenter).background(
            Brush.verticalGradient(listOf(Color.Transparent,Color(0xF5060C15)))))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl){
            BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal=14.dp,vertical=8.dp)){
                val small=maxWidth<620.dp || maxHeight<322.dp
                val navHeight=if(small)54.dp else 64.dp
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f)){
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Box(Modifier.size(4.dp,22.dp).background(yellow))
                            Spacer(Modifier.width(8.dp))
                            Text(title,color=Color.White,fontSize=if(small)18.sp else 23.sp,
                                fontWeight=FontWeight.Black,maxLines=1,overflow=TextOverflow.Ellipsis)
                        }
                        Text("${persian(effHp.toString())} اسب بخار    •    ${persian(effTop.toString())} کیلومتر بر ساعت",
                            color=Color(0xFFE0E6ED),fontSize=if(small)11.sp else 13.sp,maxLines=1)
                    }
                    Text("＋ سکه",color=ink,fontWeight=FontWeight.Bold,
                        modifier=Modifier.padding(horizontal=6.dp).clip(RoundedCornerShape(13.dp)).background(yellow)
                        .clickable{vm.openSheet(GarageSheet.STORE)}.padding(horizontal=12.dp,vertical=12.dp))
                    if(!small){
                        Text(coins(profile.cashToman),color=yellow,
                            fontSize=14.sp,fontWeight=FontWeight.Bold)
                        Spacer(Modifier.width(18.dp))
                    }
                    Row(Modifier.clip(RoundedCornerShape(24.dp)).background(Color(0xD9202C3C))
                        .clickable{vm.openSheet(GarageSheet.PROFILE)}.height(48.dp).padding(horizontal=12.dp),
                        verticalAlignment=Alignment.CenterVertically){
                        Icon(Icons.Default.Person,"پروفایل",tint=yellow,modifier=Modifier.size(22.dp))
                        Spacer(Modifier.width(6.dp))
                        Column {
                            if(!small)Text(profile.username.take(14),color=Color.White,fontSize=13.sp,maxLines=1)
                            Text(if(small)coins(profile.cashToman) else
                                "سطح ${persian(profile.level.toString())}",color=if(small)yellow else Color.LightGray,fontSize=12.sp)
                        }
                    }
                    IconButton(onClick={spinning=!spinning;vm.renderer.garageTurntable=spinning}){
                        Text("۳۶۰°",color=if(spinning)yellow else Color.White,fontWeight=FontWeight.Bold)
                    }
                    IconButton(onClick={vm.openSheet(GarageSheet.SETTINGS)}){
                        Icon(Icons.Default.Settings,"تنظیمات",tint=Color.White)
                    }
                }
                if(activeSheet==GarageSheet.NONE){
                    if(cars.size>1){
                        for(next in listOf(true,false)){
                            Surface(modifier=Modifier.align(if(next)Alignment.CenterEnd else Alignment.CenterStart)
                                .size(48.dp).clickable{cycle(if(next)1 else -1)},shape=CircleShape,
                                border=BorderStroke(1.dp,Color(0x65FFFFFF)),color=Color(0xC4111C29)){
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr){
                                    Icon(if(next)Icons.AutoMirrored.Filled.KeyboardArrowLeft else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        if(next)"ماشین بعدی" else "ماشین قبلی",tint=Color.White,modifier=Modifier.padding(6.dp))
                                }
                            }
                        }
                    }
                    Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(navHeight),
                        verticalAlignment=Alignment.CenterVertically){
                        Row(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(15.dp))
                            .background(ink.copy(alpha=.94f)),verticalAlignment=Alignment.CenterVertically){
                            @Composable fun action(label:String,icon:ImageVector,sheet:GarageSheet){
                                Column(Modifier.weight(1f).fillMaxHeight().clickable{vm.openSheet(sheet)},
                                    verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                                    Icon(icon,null,tint=yellow,modifier=Modifier.size(if(small)20.dp else 24.dp))
                                    Text(label,color=Color.White,fontWeight=FontWeight.Medium,
                                        fontSize=if(small)11.sp else 13.sp,maxLines=1)
                                }
                            }
                            action("نمایشگاه",Icons.Default.DirectionsCar,GarageSheet.SHOWROOM)
                            action("شخصی‌سازی",Icons.Default.Palette,GarageSheet.PARTS)
                            action("تقویت",Icons.Default.Build,GarageSheet.UPGRADES)

                            action("حالت بازی",Icons.Default.SportsScore,GarageSheet.MODES)
                        }
                        Spacer(Modifier.width(6.dp))
                        Column(Modifier.width(if(small)66.dp else 108.dp).fillMaxHeight()
                            .clip(RoundedCornerShape(15.dp)).background(Color(0xff10555e))
                            .clickable{vm.openSheet(GarageSheet.ONLINE_INFO)},
                            verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                            Icon(Icons.Default.Group,null,tint=Color(0xff8ef5ee),modifier=Modifier.size(23.dp))
                            Text(if(small)"آنلاین" else "بازی با دوستان",color=Color.White,fontSize=12.sp,maxLines=1)
                        }
                        Spacer(Modifier.width(6.dp))
                        Row(Modifier.width(if(small)136.dp else 182.dp).fillMaxHeight()
                            .clip(RoundedCornerShape(15.dp)).background(Brush.horizontalGradient(listOf(Color(0xFFFFA31D),yellow)))
                            .testTag("start_driving_button").clickable{vm.openSheet(GarageSheet.START)},
                            horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically){
                            Icon(Icons.Default.PlayArrow,null,tint=ink,modifier=Modifier.size(29.dp))
                            Column(horizontalAlignment=Alignment.CenterHorizontally){
                                Text("شروع رانندگی",color=ink,fontWeight=FontWeight.Black,fontSize=if(small)15.sp else 18.sp)
                                Text(activeMode.titleFa,color=ink,fontSize=12.sp,maxLines=1)
                            }
                        }
                    }
                }
            }
        }

        // Animated Side Sheet Overlay (keeps live 3D car visible on the other side!)
        AnimatedVisibility(
            visible = activeSheet != GarageSheet.NONE && activeSheet != GarageSheet.STORE,
            enter = fadeIn() + slideInHorizontally(initialOffsetX = { -it }),
            exit = fadeOut() + slideOutHorizontally(targetOffsetX = { -it }),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 64.dp, bottom = 12.dp, end = 12.dp),
        ) {
            when (activeSheet) {
                GarageSheet.MODES -> ModesSheet(vm, activeMode)
                GarageSheet.SHOWROOM -> {}
                GarageSheet.CUSTOMIZE -> CustomizeSheet(vm, customization)
                GarageSheet.TUNING -> TuningSheet(vm, carSpec, tuning, profile.cashToman)
                GarageSheet.SETTINGS -> SettingsSheet(vm, settings)
                GarageSheet.PROFILE -> ProfileSheet(vm, profile)
                GarageSheet.ONLINE_INFO -> OnlineInfoSheet(vm)
                GarageSheet.NONE,GarageSheet.START,GarageSheet.PARTS,GarageSheet.UPGRADES,GarageSheet.STORE -> {}
            }
        }

    }
}

private fun persian(text:String)=text.map { if(it in '0'..'9') '۰'+(it-'0') else it }.joinToString("")
