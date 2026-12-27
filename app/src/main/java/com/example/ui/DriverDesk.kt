package com.example.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.example.GameEngineViewModel
import com.example.MyketIntents
import com.example.R
import com.example.data.*
import kotlin.math.roundToInt

private val amber = Color(0xffffc344)
private val ink = Color(0xff0a111c)
private val muted = Color(0xffb0bfd1)
private val slate = Color(0xff1a293b)
private val outline = Color(0xff2e4056)
private val curve = RoundedCornerShape(12.dp)
private fun fa(value:Any) = value.toString().map { if(it in '0'..'9') '۰'+(it-'0') else if(it=='.') '٫' else it }.joinToString("")
private fun decimal(value:Float) = fa(String.format(java.util.Locale.US,"%.1f",value))

@Composable
internal fun PromoStrip(compact:Boolean) {
    val context = LocalContext.current
    val links by produceState<List<Pair<String,String>>?>(null) { value = MyketIntents.promotions() }
    val entries = links
    if (entries == null) { Spacer(Modifier.height(48.dp)); return }
    if (entries.isEmpty()) return
    var index by remember { mutableIntStateOf(0) }
    val (title,id) = entries[index % entries.size]
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Row(Modifier.fillMaxWidth().height(48.dp).clip(curve).background(Color(0xff132b35))
            .border(1.dp,Color(0xff30505c),curve), verticalAlignment=Alignment.CenterVertically) {
            Row(Modifier.weight(1f).fillMaxHeight().clickable(role=Role.Button,onClickLabel="مشاهده در مایکت"){
                MyketIntents.details(context,id)
            }.padding(horizontal=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){
                Text("تبلیغ",color=Color(0xff95bcbd),fontSize=11.sp)
                if(id=="irovan.ir") Image(painterResource(R.drawable.irovan),null,Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)))
                else Icon(Icons.Default.Apps,null,tint=muted)
                Text(title,Modifier.weight(1f),color=Color.White,fontWeight=FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis,fontSize=if(compact)12.sp else 15.sp)
                Text("مشاهده در مایکت",color=Color(0xff77e3cc),fontWeight=FontWeight.Bold,fontSize=13.sp)
            }
            if(entries.size>1) IconButton(onClick={index=(index+1)%entries.size}){
                Icon(Icons.Default.Refresh,"پیشنهاد بعدی",tint=Color.White)
            }
        }
    }
}

@Composable
private fun Desk(title:String,vm:GameEngineViewModel,body:@Composable (Boolean)->Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl,LocalContentColor provides Color.White){
        BoxWithConstraints(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xff152338),ink,Color(0xff101e2b))))
            .windowInsetsPadding(WindowInsets.safeDrawing).imePadding()){
            val compact=maxWidth<680.dp || maxHeight<360.dp
            Column(Modifier.fillMaxSize().padding(horizontal=if(compact)12.dp else 22.dp)){
                Row(Modifier.fillMaxWidth().height(if(compact)50.dp else 62.dp),verticalAlignment=Alignment.CenterVertically){
                    Canvas(Modifier.size(33.dp,22.dp)){
                        repeat(3){i->
                            val x=(.06f+i*.29f)*size.width
                            drawLine(amber.copy(alpha=1f-i*.24f),Offset(x,size.height),Offset(x+size.width*.25f,0f),size.width*.15f)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(title,fontSize=if(compact)19.sp else 22.sp,fontWeight=FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick={vm.openSheet(GarageSheet.NONE)}){
                        Text("بازگشت به گاراژ",color=amber,fontWeight=FontWeight.Medium)
                        Icon(Icons.Default.Close,null,Modifier.padding(start=6.dp).size(18.dp),tint=amber)
                    }
                }
                HorizontalDivider(color=outline)
                Box(Modifier.weight(1f).fillMaxWidth().padding(vertical=if(compact)8.dp else 14.dp)){body(compact)}
            }
        }
    }
}

@Composable
private fun Choices(label:String,values:List<String>,selected:Int,choose:(Int)->Unit){
    Text(label,fontSize=14.sp,color=muted)
    Row(Modifier.fillMaxWidth().clip(curve).background(ink).padding(4.dp),horizontalArrangement=Arrangement.spacedBy(4.dp)){
        values.forEachIndexed{i,v->
            val on=i==selected
            Box(Modifier.weight(1f).heightIn(min=44.dp).clip(RoundedCornerShape(9.dp))
                .background(if(on) amber else Color.Transparent)
                .selectable(on,role=Role.RadioButton,onClick={choose(i)}),contentAlignment=Alignment.Center){
                Text(v,color=if(on)ink else Color.White,fontWeight=if(on)FontWeight.Bold else FontWeight.Medium,fontSize=13.sp)
            }
        }
    }
}

@Composable
private fun Adjust(label:String,n:Float,max:Float=1f,min:Float=0f,percent:Boolean=true,change:(Float)->Unit){
    Column(Modifier.fillMaxWidth()){
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
            Text(label,color=Color.White,fontSize=14.sp)
            Text(if(percent)fa((n*100).roundToInt())+"٪" else fa(n.roundToInt()),color=amber,fontWeight=FontWeight.Bold)
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr){
            Slider(n,change,valueRange=min..max,colors=SliderDefaults.colors(thumbColor=amber,activeTrackColor=amber,inactiveTrackColor=outline))
        }
    }
}

@Composable
private fun Option(label:String,on:Boolean,change:(Boolean)->Unit){
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp).toggleable(on,role=Role.Switch,onValueChange=change),
        verticalAlignment=Alignment.CenterVertically){
        Text(label,Modifier.weight(1f),fontSize=15.sp)
        Switch(on,null,colors=SwitchDefaults.colors(checkedThumbColor=ink,checkedTrackColor=amber,uncheckedTrackColor=ink,uncheckedBorderColor=muted))
    }
}

@Composable
private fun LayoutPreview(s:GameSettings){
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr){
        Box(Modifier.fillMaxWidth().height(100.dp).clip(curve).background(ink)){
            Canvas(Modifier.fillMaxSize()){
                val w=size.width;val h=size.height
                for(side in listOf(-1f,1f))drawLine(outline,Offset(w*(.5f+.05f*side),0f),Offset(w*(.5f+.24f*side),h),3.dp.toPx())
                repeat(5){drawLine(muted.copy(alpha=.45f),Offset(w*.5f,h*it/5),Offset(w*.5f,h*(it+.45f)/5),2.dp.toPx())}
            }
            for(left in listOf(true,false)){
                val steering=left!=s.flipControls
                Row(Modifier.align(if(left)Alignment.BottomStart else Alignment.BottomEnd)
                    .padding(horizontal=(8+s.inset*.65f).dp,vertical=(6+(if(left)s.leftLift else s.rightLift)*.75f).dp),
                    horizontalArrangement=Arrangement.spacedBy(5.dp)){
                    if(steering){
                        if(s.controlType==ControlType.BUTTONS) {
                            Icon(Icons.Default.KeyboardArrowLeft,null,Modifier.size(32.dp).background(slate,curve),tint=amber)
                            Icon(Icons.Default.KeyboardArrowRight,null,Modifier.size(32.dp).background(slate,curve),tint=amber)
                        }else Icon(if(s.controlType==ControlType.TILT) Icons.Default.ScreenRotation else Icons.Default.SportsMotorsports,null,Modifier.size(32.dp),tint=amber)
                    }else for(h in listOf(22,33))Box(Modifier.width(21.dp).height(h.dp).align(Alignment.Bottom).background(muted, RoundedCornerShape(6.dp)))
                }
            }
        }
    }
}

@Composable
fun SettingsSheet(vm:GameEngineViewModel,s:GameSettings){
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val sections=listOf("رانندگی","جای کنترل‌ها","تصویر و شهر","صدا و لرزش","کمک‌راننده")
    val symbols=listOf(Icons.Default.DirectionsCar,Icons.Default.Tune,Icons.Default.WbSunny,Icons.Default.VolumeUp,Icons.Default.Security)
    Desk("تنظیمات",vm){compact->
        Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(if(compact)12.dp else 22.dp)){
            Column(Modifier.width(if(compact)150.dp else 190.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(4.dp)){
                sections.forEachIndexed{i,name->
                    val active=tab==i
                    Row(Modifier.fillMaxWidth().height(if(compact)48.dp else 54.dp)
                        .clip(curve).background(if(active)slate else Color.Transparent)
                        .selectable(active,role=Role.Tab,onClick={tab=i}),
                        verticalAlignment=Alignment.CenterVertically){
                        Box(Modifier.width(4.dp).height(28.dp).background(if(active)amber else Color.Transparent,curve))
                        Icon(symbols[i],null,Modifier.padding(horizontal=10.dp).size(21.dp),tint=if(active)amber else muted)
                        Text(name,color=if(active)Color.White else muted,fontSize=if(compact)13.sp else 15.sp,fontWeight=if(active)FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
            VerticalDivider(color=outline)
            key(tab){
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(vertical=4.dp),
                    verticalArrangement=Arrangement.spacedBy(if(compact)6.dp else 10.dp)){
                    when(tab){
                        0->{
                            Choices("روش کنترل خودرو",listOf("دکمه‌ها","فرمان لمسی","حرکت گوشی"),s.controlType.ordinal){i->vm.updateSettings{it.copy(controlType=ControlType.entries[i])}}
                            Choices("گیربکس",GearboxMode.entries.map{it.titleFa},s.gearboxMode.ordinal){i->vm.updateSettings{it.copy(gearboxMode=GearboxMode.entries[i])}}
                            Adjust("حساسیت فرمان",s.steeringSensitivity,1.6f,.6f){v->vm.updateSettings{it.copy(steeringSensitivity=v)}}
                            Option("مصرف سوخت واقعی",s.fuelEnabled){v->vm.updateSettings{it.copy(fuelEnabled=v)}}
                            Option("آسیب در تصادف",s.damageEnabled){v->vm.updateSettings{it.copy(damageEnabled=v)}}
                        }
                        1->{
                            LayoutPreview(s)
                            Option("چیدمان چپ‌دست",s.flipControls){v->vm.updateSettings{it.copy(flipControls=v)}}
                            Adjust("ارتفاع سمت چپ",s.leftLift,64f,percent=false){v->vm.updateSettings{it.copy(leftLift=v)}}
                            Adjust("ارتفاع سمت راست",s.rightLift,64f,percent=false){v->vm.updateSettings{it.copy(rightLift=v)}}
                            Adjust("فاصله از لبه",s.inset,32f,percent=false){v->vm.updateSettings{it.copy(inset=v)}}
                            TextButton(onClick={vm.updateSettings{it.copy(leftLift=0f,rightLift=0f,inset=0f,flipControls=false)}}){Text("چیدمان پیش‌فرض",color=amber)}
                        }
                        2->{
                            Choices("کیفیت گرافیک",GraphicsQuality.entries.map{it.titleFa},s.graphicsQuality.ordinal){i->vm.updateSettings{it.copy(graphicsQuality=GraphicsQuality.entries[i])}}
                            Choices("زمان روز",TimeOfDay.entries.map{it.titleFa},s.timeOfDay.ordinal){i->vm.updateSettings{it.copy(timeOfDay=TimeOfDay.entries[i])}}
                            Choices("آب‌وهوا",WeatherType.entries.map{it.titleFa},s.weather.ordinal){i->vm.updateSettings{it.copy(weather=WeatherType.entries[i])}}
                            Adjust("تراکم ترافیک",s.trafficDensity){v->vm.updateSettings{it.copy(trafficDensity=v)}}
                            Text("مدل‌های اقتباس‌شده • CC BY 4.0\nپژو ۴۰۵ • Mehrdad995    پژو ۲۰۶ • thcyrax",color=muted,fontSize=12.sp)
                        }
                        3->{
                            Adjust("صدای موتور",s.engineVolume){v->vm.updateSettings{it.copy(engineVolume=v)}}
                            Adjust("صدای جلوه‌ها و بوق",s.sfxVolume){v->vm.updateSettings{it.copy(sfxVolume=v)}}
                            Option("لرزش هنگام تصادف",s.vibrateOnCrash){v->vm.updateSettings{it.copy(vibrateOnCrash=v)}}
                        }
                        else->{
                            Option("ترمز ضدقفل (ABS)",s.absEnabled){v->vm.updateSettings{it.copy(absEnabled=v)}}
                            HorizontalDivider(color=outline)
                            Option("کنترل کشش (TCS)",s.tcsEnabled){v->vm.updateSettings{it.copy(tcsEnabled=v)}}
                            HorizontalDivider(color=outline)
                            Option("کنترل پایداری (ESC)",s.escEnabled){v->vm.updateSettings{it.copy(escEnabled=v)}}
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Record(icon:ImageVector,label:String,value:String){
    Row(Modifier.fillMaxWidth().heightIn(min=47.dp),verticalAlignment=Alignment.CenterVertically){
        Icon(icon,null,Modifier.size(21.dp),tint=amber)
        Text(label,Modifier.weight(1f).padding(horizontal=8.dp),fontSize=14.sp)
        Text(value,color=if(value=="ثبت نشده")muted else Color.White,fontWeight=FontWeight.Bold,fontSize=14.sp)
    }
    HorizontalDivider(color=outline)
}

@Composable
fun ProfileSheet(vm:GameEngineViewModel,profile:PlayerProfile){
    var tab by rememberSaveable{mutableIntStateOf(0)}
    var edit by rememberSaveable{mutableStateOf(false)}
    var draft by rememberSaveable(profile.username){mutableStateOf(profile.username)}
    val clip=LocalClipboardManager.current
    val accentButton=ButtonDefaults.buttonColors(containerColor=amber,contentColor=ink)
    val car=CarCatalog.byId(profile.selectedCarId)
    Desk("پروفایل و رکوردها",vm){compact->
        Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(if(compact)12.dp else 20.dp)){
            Column(Modifier.weight(.85f).fillMaxHeight().clip(curve)
                .background(Brush.linearGradient(listOf(Color(0xff263c54),Color(0xff122032))))
                .verticalScroll(rememberScrollState()).padding(horizontal=14.dp,vertical=8.dp)){
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Text(profile.username,Modifier.weight(1f),fontSize=if(compact)16.sp else 19.sp,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
                    IconButton(onClick={draft=profile.username;edit=true}){Icon(Icons.Default.Edit,"ویرایش نام",tint=amber,modifier=Modifier.size(19.dp))}
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                    Text("سطح "+fa(profile.level),color=amber,fontWeight=FontWeight.Bold)
                    Text(fa(profile.xp)+" از ۵۰۰ تجربه",color=muted,fontSize=12.sp)
                }
                Box(Modifier.padding(vertical=7.dp).fillMaxWidth().height(5.dp).background(ink,curve)){
                    Box(Modifier.fillMaxHeight().fillMaxWidth((profile.xp/500f).coerceIn(0f,1f)).background(amber,curve))
                }
                FleetImage(car.id,Modifier.fillMaxWidth().height(if(compact)78.dp else 110.dp))
                Text(car.nameFa,Modifier.align(Alignment.CenterHorizontally),fontWeight=FontWeight.Bold,fontSize=15.sp)
                HorizontalDivider(Modifier.padding(vertical=9.dp),color=outline)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                    Text(coins(profile.cashToman),color=amber,fontSize=13.sp)
                    Text(fa(profile.ownedCarIds.size)+" از "+fa(CarCatalog.cars.size)+" خودرو",color=muted,fontSize=13.sp)
                }
            }
            Column(Modifier.weight(1.3f).fillMaxHeight(),verticalArrangement=Arrangement.spacedBy(6.dp)){
                Choices("کارنامه راننده",listOf("رکوردها","پاداش‌ها","هدیه‌ها"),tab){tab=it}
                key(tab){
                    Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())){
                        when(tab){
                            0->{
                                Record(Icons.Default.Route,"مسافت کل",decimal(profile.totalDistanceKm)+" کیلومتر")
                                Record(Icons.Default.Speed,"دریفت",if(profile.bestDriftScore>0)fa(profile.bestDriftScore)+" امتیاز" else "ثبت نشده")
                                Record(Icons.Default.Traffic,"سبقت",if(profile.bestTrafficScore>0)fa(profile.bestTrafficScore)+" امتیاز" else "ثبت نشده")
                                Record(Icons.Default.Timer,"مسابقه زمانی",if(profile.bestTimeTrialSec>0f)decimal(profile.bestTimeTrialSec)+" ثانیه" else "ثبت نشده")
                            }
                            1->{
                                for(km in vm.milestones){
                                    val taken=profile.claimedKm>=km
                                    val ready=!taken && profile.totalDistanceKm>=km
                                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                        Column(Modifier.weight(1f).padding(end=10.dp)){
                                            Text(fa(km)+" کیلومتر",fontWeight=FontWeight.Medium)
                                            Box(Modifier.fillMaxWidth().padding(top=4.dp).height(4.dp).background(outline,curve)){
                                                Box(Modifier.fillMaxHeight().fillMaxWidth((profile.totalDistanceKm/km).coerceIn(0f,1f)).background(amber,curve))
                                            }
                                        }
                                        Button(onClick={vm.claimKm(km)},enabled=ready,colors=accentButton){
                                            Text(if(taken)"دریافت شد" else fa(km)+" سکه",color=if(ready)ink else muted)
                                        }
                                    }
                                }
                            }
                            else->{
                                Text("شناسه هدیه",color=muted)
                                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                    Text(vm.giftId,Modifier.weight(1f),fontSize=14.sp)
                                    IconButton(onClick={clip.setText(AnnotatedString(vm.giftId))}){Icon(Icons.Default.ContentCopy,"کپی شناسه هدیه",tint=amber)}
                                }
                                Text("هدیه‌های دریافتی "+fa(profile.giftTotal)+" سکه",color=muted,fontSize=13.sp)
                                Button(onClick={vm.checkGifts()},colors=accentButton,modifier=Modifier.fillMaxWidth()){Text("دریافت هدیه")}
                                Text("هر سکه معادل یک میلیون تومان در بازی است.",fontSize=12.sp,color=muted)
                            }
                        }
                    }
                }
            }
        }
    }
    if(edit) AlertDialog(onDismissRequest={edit=false},containerColor=slate,title={Text("ویرایش نام راننده")},text={
        OutlinedTextField(draft,{draft=it.take(20)},singleLine=true,label={Text("نام کاربری")})
    },confirmButton={TextButton(enabled=draft.isNotBlank(),onClick={vm.updateUsername(draft);edit=false}){Text("ذخیره",color=amber)}},
        dismissButton={TextButton(onClick={edit=false}){Text("انصراف",color=muted)}})
}
