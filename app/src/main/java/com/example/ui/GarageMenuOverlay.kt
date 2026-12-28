package com.example.ui
import com.example.data.motorHp
import androidx.compose.foundation.border
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Add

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
    if(activeSheet==GarageSheet.SETTINGS){SettingsSheet(vm,settings);return}
    if(activeSheet==GarageSheet.PROFILE){ProfileSheet(vm,profile);return}
    var spinning by remember { mutableStateOf(vm.renderer.garageTurntable) }
    val carSpec = CarCatalog.byId(previewCarId)
    val effHp = customization.motorHp(carSpec,tuning)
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
        var prizesOpen by androidx.compose.runtime.remember{androidx.compose.runtime.mutableStateOf(false)}
        if(prizesOpen)Rewards(vm){prizesOpen=false}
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
                val small=maxWidth<720.dp || maxHeight<340.dp
                val navHeight=if(small)56.dp else 68.dp
                val tile=RoundedCornerShape(14.dp)
                val surface=Color(0xEC131C28)
                val line=Color(0x38CEE3FC)
                val ready=profile.lastDaily<vm.rewardDay() || profile.lastSpin<vm.rewardDay()
                // Labelled pill buttons: icon-only controls are hard to guess,
                // so every top-bar action carries its Persian name.
                @Composable fun tool(icon:ImageVector,name:String,accent:Boolean=false,press:()->Unit){
                    Box(Modifier.height(48.dp).clip(tile).background(surface)
                        .border(1.dp,line,tile).clickable(onClick=press),contentAlignment=Alignment.Center){
                        Row(Modifier.padding(horizontal=10.dp),verticalAlignment=Alignment.CenterVertically,
                            horizontalArrangement=Arrangement.spacedBy(5.dp)){
                            Icon(icon,name,tint=if(accent)yellow else Color.White,modifier=Modifier.size(22.dp))
                            if(!small)Text(name,color=Color.White,fontSize=13.sp,lineHeight=18.sp,
                                fontWeight=FontWeight.Medium,maxLines=1)
                        }
                        if(accent)Box(Modifier.align(Alignment.TopStart).padding(6.dp).size(6.dp).background(yellow,CircleShape))
                    }
                }
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Row(Modifier.weight(1f),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        Row(Modifier.height(48.dp).clip(tile).background(surface)
                            .border(1.dp,line,tile).clickable{vm.openSheet(GarageSheet.STORE)}.padding(horizontal=9.dp),
                            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            Icon(Icons.Default.MonetizationOn,null,tint=yellow,modifier=Modifier.size(20.dp))
                            Text(coins(profile.cashToman).removeSuffix(" سکه"),color=Color.White,fontSize=if(small)13.sp else 16.sp,fontWeight=FontWeight.Bold,maxLines=1)
                            Icon(Icons.Default.Add,"خرید سکه",tint=yellow,modifier=Modifier.size(19.dp))
                        }
                        tool(Icons.Default.Storefront,"بازار",ready){prizesOpen=true}
                    }
                    Column(Modifier.weight(1.12f),horizontalAlignment=Alignment.CenterHorizontally){
                        Text(title,color=Color.White,fontSize=if(small)19.sp else 24.sp,lineHeight=if(small)26.sp else 33.sp,
                            fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
                        Text(carSpec.categoryFa+"  •  "+persian(effHp.toString())+" اسب بخار   •   "+persian(effTop.toString())+" کیلومتر بر ساعت",
                            color=Color(0xffd0dbea),fontSize=if(small)11.sp else 13.sp,lineHeight=18.sp,maxLines=1)
                        if(cars.size>1)Text("ماشین "+persian((current+1).toString())+" از "+persian(cars.size.toString())+"  •  با فلش‌ها عوض کن",
                            color=yellow,fontSize=11.sp,lineHeight=16.sp,fontWeight=FontWeight.Medium,maxLines=1)
                    }
                    Row(Modifier.weight(1f),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.End){
                        if(small)tool(Icons.Default.Person,"پروفایل"){vm.openSheet(GarageSheet.PROFILE)}
                        else Row(Modifier.height(48.dp).clip(tile).background(surface).border(1.dp,line,tile)
                            .clickable{vm.openSheet(GarageSheet.PROFILE)}.padding(horizontal=10.dp),verticalAlignment=Alignment.CenterVertically){
                            Icon(Icons.Default.Person,"پروفایل",tint=Color.White,modifier=Modifier.size(21.dp))
                            Spacer(Modifier.width(6.dp))
                            Column{
                                Text(profile.username.take(12),fontWeight=FontWeight.Medium,fontSize=13.sp,lineHeight=19.sp,color=Color.White,maxLines=1)
                                Text("سطح "+persian(profile.level.toString()),fontSize=11.sp,lineHeight=15.sp,color=yellow)
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        tool(Icons.Default.Settings,"تنظیمات"){vm.openSheet(GarageSheet.SETTINGS)}
                    }
                }
                if(activeSheet==GarageSheet.NONE){
                    Text("برای چرخاندن ماشین بکشید",color=Color(0xffd0dbea),fontSize=11.sp,lineHeight=16.sp,
                        modifier=Modifier.align(Alignment.BottomStart).padding(bottom=navHeight+10.dp)
                            .clip(tile).background(surface).border(1.dp,line,tile)
                            .padding(horizontal=10.dp,vertical=7.dp))
                    Text("۳۶۰°",color=if(spinning)yellow else Color.White,fontSize=14.sp,fontWeight=FontWeight.Bold,
                        modifier=Modifier.align(Alignment.BottomEnd).padding(bottom=navHeight+10.dp)
                            .clip(tile).background(surface).border(1.dp,line,tile)
                            .clickable{spinning=!spinning;vm.renderer.garageTurntable=spinning}.padding(horizontal=13.dp,vertical=8.dp))
                    if(cars.size>1){
                        for(next in listOf(true,false)){
                            Surface(modifier=Modifier.align(if(next)Alignment.CenterEnd else Alignment.CenterStart)
                                .size(48.dp).clickable{cycle(if(next)1 else -1)},shape=CircleShape,
                                border=BorderStroke(1.dp,line),color=Color(0xb6111925)){
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr){
                                    Icon(if(next)Icons.AutoMirrored.Filled.KeyboardArrowLeft else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        if(next)"ماشین بعدی" else "ماشین قبلی",tint=Color.White,modifier=Modifier.padding(8.dp))
                                }
                            }
                        }
                    }
                    Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(navHeight),
                        horizontalArrangement=Arrangement.spacedBy(if(small)5.dp else 9.dp),verticalAlignment=Alignment.CenterVertically){
                        @Composable fun action(label:String,icon:ImageVector,sheet:GarageSheet){
                            Column(Modifier.weight(1f).fillMaxHeight().clip(tile).background(surface)
                                .border(1.dp,line,tile).clickable{vm.openSheet(sheet)},
                                verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                                Icon(icon,null,tint=Color(0xffffc455),modifier=Modifier.size(if(small)20.dp else 24.dp))
                                Spacer(Modifier.height(3.dp))
                                Text(label,color=Color.White,fontWeight=FontWeight.Medium,lineHeight=19.sp,
                                    fontSize=if(small)12.sp else 14.sp,maxLines=1)
                            }
                        }
                        action("نمایشگاه",Icons.Default.DirectionsCar,GarageSheet.SHOWROOM)
                        action("شخصی‌سازی",Icons.Default.Palette,GarageSheet.PARTS)
                        action("تقویت",Icons.Default.Build,GarageSheet.UPGRADES)
                        Row(Modifier.weight(1.65f).fillMaxHeight().clip(tile)
                            .background(Brush.horizontalGradient(listOf(Color(0xffffad27),Color(0xffffce58))))
                            .testTag("start_driving_button").clickable{vm.openSheet(GarageSheet.START)},
                            horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically){
                            Icon(Icons.Default.PlayArrow,null,tint=ink,modifier=Modifier.size(if(small)24.dp else 34.dp))
                            Column(horizontalAlignment=Alignment.CenterHorizontally){
                                Text("شروع رانندگی",color=ink,fontWeight=FontWeight.Bold,fontSize=if(small)16.sp else 20.sp,lineHeight=24.sp,maxLines=1)
                                if(!small)Text(activeMode.titleFa,color=ink.copy(alpha=0.72f),fontSize=11.sp,lineHeight=15.sp,maxLines=1)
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
                GarageSheet.SHOWROOM -> {}
                GarageSheet.CUSTOMIZE -> CustomizeSheet(vm, customization)
                GarageSheet.TUNING -> TuningSheet(vm, carSpec, tuning, profile.cashToman)
                GarageSheet.SETTINGS, GarageSheet.PROFILE -> Unit
                GarageSheet.ONLINE_INFO -> OnlineInfoSheet(vm)
                GarageSheet.NONE,GarageSheet.START,GarageSheet.PARTS,GarageSheet.UPGRADES,GarageSheet.STORE -> {}
            }
        }

    }
}

private fun persian(text:String)=text.map { if(it in '0'..'9') '۰'+(it-'0') else it }.joinToString("")
