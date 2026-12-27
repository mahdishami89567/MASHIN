package com.example.ui

import android.graphics.BitmapFactory
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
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


private val panelColor=Color(0xed171f2a)
private val edge=RoundedCornerShape(9.dp)

@Composable
private fun Desk(title:String,vm:GameEngineViewModel,body:@Composable (Boolean)->Unit) {
    val assets=LocalContext.current.assets
    val shop=remember{assets.open("workshop.jpg").use{BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply{inSampleSize=2})!!.asImageBitmap()}}
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl,LocalContentColor provides Color.White){
        Box(Modifier.fillMaxSize().background(ink)){
            Image(shop,null,Modifier.matchParentSize(),contentScale=ContentScale.Crop)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x99101720),Color(0xd70c121b),Color(0xfc090e16)))))
            BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding()){
                val compact=maxHeight<370.dp || maxWidth<700.dp
                Column(Modifier.fillMaxSize().padding(horizontal=if(compact)12.dp else 22.dp)){
                    Row(Modifier.fillMaxWidth().height(if(compact)48.dp else 58.dp),verticalAlignment=Alignment.CenterVertically){
                        Icon(if(title=="تنظیمات") Icons.Default.Tune else Icons.Default.Person,null,tint=amber,modifier=Modifier.size(27.dp))
                        Text(title,Modifier.padding(start=10.dp),fontSize=if(compact)18.sp else 22.sp,fontWeight=FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Row(Modifier.height(46.dp).clip(edge).clickable(role=Role.Button){vm.openSheet(GarageSheet.NONE)}.padding(horizontal=10.dp),
                            verticalAlignment=Alignment.CenterVertically){
                            Text("بازگشت به گاراژ",fontSize=13.sp,fontWeight=FontWeight.Medium)
                            Icon(Icons.Default.KeyboardArrowLeft,null,Modifier.size(24.dp),tint=amber)
                        }
                    }
                    Box(Modifier.fillMaxWidth().weight(1f).padding(bottom=if(compact)6.dp else 14.dp)){body(compact)}
                }
            }
        }
    }
}

@Composable
private fun Sections(names:List<String>,icons:List<ImageVector>,selected:Int,select:(Int)->Unit){
    BoxWithConstraints(Modifier.fillMaxWidth().clip(edge).background(Color(0xef0b111a)).border(1.dp,outline,edge)){
        val large=maxWidth/names.size>=124.dp
        val scroll=maxWidth/names.size<94.dp
        Row(if(scroll)Modifier.horizontalScroll(rememberScrollState()) else Modifier.fillMaxWidth()){
            names.forEachIndexed{i,name->
                val active=i==selected
                Box((if(scroll)Modifier.width(116.dp) else Modifier.weight(1f)).heightIn(min=48.dp)
                    .background(if(active)Color(0xff30291c) else Color.Transparent)
                    .selectable(active,role=Role.Tab,onClick={select(i)}),contentAlignment=Alignment.Center){
                    Row(Modifier.padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
                        if(large)Icon(icons[i],null,Modifier.size(19.dp),tint=if(active)amber else muted)
                        Text(name,fontSize=if(large)15.sp else 13.sp,fontWeight=FontWeight.Bold,color=if(active)amber else muted)
                    }
                    if(active)Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth(.83f).height(3.dp).background(amber,edge))
                }
            }
        }
    }
}

@Composable
private fun PairRow(first:@Composable ()->Unit,second:@Composable ()->Unit){
    BoxWithConstraints(Modifier.fillMaxWidth()){
        if(maxWidth<495.dp)Column(verticalArrangement=Arrangement.spacedBy(8.dp)){first();second()}
        else Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically){
            Box(Modifier.weight(1f)){first()}
            Box(Modifier.weight(1f)){second()}
        }
    }
}

@Composable
private fun ControlGraphic(i:Int,tint:Color){
    Canvas(Modifier.size(44.dp,36.dp)){
        val r=size.height*.405f
        val pen=2.dp.toPx()
        val c=center
        when(i){
            0->for(side in listOf(-1,1)){
                val x=c.x+side*r*.83f
                drawRoundRect(tint.copy(alpha=.14f),Offset(x-r*.74f,c.y-r*.81f),Size(r*1.48f,r*1.62f),CornerRadius(pen*2))
                for(dir in listOf(-1,1))drawLine(tint,Offset(x+side*r*.22f,c.y),Offset(x-side*r*.16f,c.y+dir*r*.38f),pen,StrokeCap.Round)
            }
            1->{
                drawCircle(tint,r,style=Stroke(pen*1.6f))
                drawCircle(tint,r*.3f)
                drawLine(tint,Offset(c.x-r,c.y-r*.16f),Offset(c.x+r,c.y-r*.16f),pen*1.55f)
                drawLine(tint,c,Offset(c.x,c.y+r),pen*1.55f)
            }
            else->rotate(-17f){
                drawRoundRect(tint,Offset(c.x-r*1.18f,c.y-r*.65f),Size(r*2.36f,r*1.3f),CornerRadius(pen*1.7f),style=Stroke(pen))
                drawCircle(tint,pen*.55f,Offset(c.x+r*.9f,c.y))
                drawLine(tint,Offset(c.x-r*.57f,c.y),Offset(c.x+r*.43f,c.y),pen)
            }
        }
    }
}

@Composable
private fun DrivingControls(vm:GameEngineViewModel,s:GameSettings,compact:Boolean){
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(9.dp)){
        listOf("دکمه‌ها","فرمان لمسی","حرکت گوشی").forEachIndexed{i,label->
            val on=i==s.controlType.ordinal
            val color=if(on)amber else muted
            Row(Modifier.weight(1f).heightIn(min=if(compact)56.dp else 72.dp).clip(edge)
                .background(if(on)Brush.horizontalGradient(listOf(Color(0xff30291c),Color(0xff45351b))) else Brush.horizontalGradient(listOf(slate,panelColor)))
                .border(if(on)1.5.dp else 1.dp,if(on)amber else outline,edge)
                .selectable(on,role=Role.RadioButton,onClick={vm.updateSettings{it.copy(controlType=ControlType.entries[i])}})
                .padding(horizontal=9.dp,vertical=5.dp),verticalAlignment=Alignment.CenterVertically){
                ControlGraphic(i,color)
                Text(label,Modifier.weight(1f).padding(horizontal=4.dp),fontWeight=FontWeight.Bold,fontSize=if(compact)13.sp else 15.sp)
                Canvas(Modifier.size(15.dp)){
                    drawCircle(color,style=Stroke(1.5.dp.toPx()))
                    if(on)drawCircle(amber,size.width*.28f)
                }
            }
        }
    }
}

@Composable
private fun Choices(label:String,values:List<String>,selected:Int,choose:(Int)->Unit){
    Column(Modifier.fillMaxWidth()){
    Text(label,fontSize=14.sp,color=muted,modifier=Modifier.padding(bottom=5.dp))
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
        Column(Modifier.fillMaxSize()){
            Sections(sections,symbols,tab){tab=it}
            key(tab){
                val gap=if(compact)7.dp else 12.dp
                Column(Modifier.weight(1f).fillMaxWidth().padding(top=gap).clip(curve).background(panelColor)
                    .verticalScroll(rememberScrollState()).padding(horizontal=if(compact)10.dp else 18.dp,vertical=gap),
                    verticalArrangement=Arrangement.spacedBy(gap)){
                    when(tab){
                        0->{
                            DrivingControls(vm,s,compact)
                            PairRow({
                                Choices("گیربکس",GearboxMode.entries.map{it.titleFa},s.gearboxMode.ordinal){i->vm.updateSettings{it.copy(gearboxMode=GearboxMode.entries[i])}}
                            },{
                                Adjust("حساسیت فرمان",s.steeringSensitivity,1.6f,.6f){v->vm.updateSettings{it.copy(steeringSensitivity=v)}}
                            })
                            HorizontalDivider(color=outline)
                            PairRow({Option("مصرف سوخت واقعی",s.fuelEnabled){v->vm.updateSettings{it.copy(fuelEnabled=v)}}},
                                {Option("آسیب در تصادف",s.damageEnabled){v->vm.updateSettings{it.copy(damageEnabled=v)}}})
                        }
                        1->{
                            PairRow({LayoutPreview(s)},{Column{
                                Option("چیدمان چپ‌دست",s.flipControls){v->vm.updateSettings{it.copy(flipControls=v)}}
                                TextButton(onClick={vm.updateSettings{it.copy(leftLift=0f,rightLift=0f,inset=0f,flipControls=false)}}){Text("چیدمان پیش‌فرض",color=amber)}
                            }})
                            PairRow({Adjust("ارتفاع سمت چپ",s.leftLift,64f,percent=false){v->vm.updateSettings{it.copy(leftLift=v)}}},
                                {Adjust("ارتفاع سمت راست",s.rightLift,64f,percent=false){v->vm.updateSettings{it.copy(rightLift=v)}}})
                            Adjust("فاصله از لبه",s.inset,32f,percent=false){v->vm.updateSettings{it.copy(inset=v)}}
                        }
                        2->{
                            PairRow({
                                Choices("کیفیت گرافیک",GraphicsQuality.entries.map{it.titleFa},s.graphicsQuality.ordinal){i->vm.updateSettings{it.copy(graphicsQuality=GraphicsQuality.entries[i])}}
                            },{
                                Adjust("تراکم ترافیک",s.trafficDensity){v->vm.updateSettings{it.copy(trafficDensity=v)}}
                            })
                            PairRow({
                                Choices("زمان روز",TimeOfDay.entries.map{it.titleFa},s.timeOfDay.ordinal){i->vm.updateSettings{it.copy(timeOfDay=TimeOfDay.entries[i])}}
                            },{
                                Choices("آب‌وهوا",WeatherType.entries.map{it.titleFa},s.weather.ordinal){i->vm.updateSettings{it.copy(weather=WeatherType.entries[i])}}
                            })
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
private fun ResultCard(index:Int,title:String,score:String,unit:String,tone:Color,compact:Boolean){
    Box(Modifier.fillMaxWidth().heightIn(min=if(compact)114.dp else 145.dp).clip(curve)
        .background(Brush.verticalGradient(listOf(tone.copy(alpha=.21f),Color(0xff141e2b))))
        .border(1.dp,tone.copy(alpha=.4f),curve)){
        Canvas(Modifier.matchParentSize()){
            val w=size.width
            val h=size.height
            val line=tone.copy(alpha=.32f)
            val bold=tone.copy(alpha=.64f)
            val stroke=2.dp.toPx()
            val r=minOf(h*.235f,w*.205f)
            val c=Offset(w*.22f,h*.31f)
            when(index){
                0->{
                    for(j in -1..1){
                        val a=Offset(w*.29f+j*w*.04f,h*.10f)
                        val b=Offset(w*.14f+j*w*.27f,h*.69f)
                        if(j==0)repeat(4){k->drawLine(bold,a+(b-a)*(k/4f),a+(b-a)*((k+.55f)/4f),stroke)}
                        else drawLine(line,a,b,stroke*1.6f)
                    }
                }
                1->for(i in 0..1){
                    val x=w*(.04f+i*.12f)
                    val path=Path().apply{
                        moveTo(x,h*.7f)
                        cubicTo(x-w*.05f,h*.33f,x+w*.55f,h*.51f,x+w*.16f,h*.03f)
                    }
                    drawPath(path,line,style=Stroke(stroke*3))
                    drawPath(path,bold,style=Stroke(stroke*.6f))
                }
                2->{
                    for(i in 0..2){
                        val x=w*(.055f+.14f*i)
                        val y=if(i==1)h*.07f else h*.29f
                        drawRoundRect(if(i==1)bold else line,Offset(x,y),Size(w*.104f,h*.26f),CornerRadius(stroke*1.6f))
                        drawRect(ink,Offset(x+w*.013f,y+h*.055f),Size(w*.078f,h*.05f))
                        drawLine(line,Offset(x+w*.052f,y+h*.3f),Offset(x+w*.052f,y+h*.4f),stroke)
                    }
                }
                else->{
                    drawCircle(line,r,c,style=Stroke(stroke*1.3f))
                    drawArc(bold,-90f,145f,false,c-Offset(r,r),Size(r*2,r*2),style=Stroke(stroke*1.7f))
                    drawLine(bold,c,c+Offset(r*.58f,-r*.55f),stroke,StrokeCap.Round)
                    drawCircle(tone,stroke,c)
                    drawLine(bold,c+Offset(-.22f*r,-r*1.19f),c+Offset(.22f*r,-r*1.19f),stroke,StrokeCap.Round)
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(if(compact)10.dp else 14.dp)){
            Text(title,color=tone,fontWeight=FontWeight.Bold,fontSize=if(compact)14.sp else 16.sp)
            Spacer(Modifier.height(if(compact)19.dp else 31.dp))
            Text(score.ifEmpty{"—"},fontSize=if(compact)21.sp else 25.sp,fontWeight=FontWeight.Bold,color=Color.White)
            Text(if(score.isEmpty())"هنوز ثبت نشده" else unit,color=muted,fontSize=12.sp)
        }
    }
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
        val gap=if(compact)7.dp else 12.dp
        Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(gap)){
            Sections(listOf("رکوردها","پاداش‌ها","هدیه‌ها"),listOf(Icons.Default.EmojiEvents,Icons.Default.Route,Icons.Default.CardGiftcard),tab){tab=it}
            key(tab){
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(gap)){
                    when(tab){
                        0->{
                            BoxWithConstraints(Modifier.fillMaxWidth().clip(curve).background(Brush.horizontalGradient(listOf(Color(0xde10161f),Color(0xf5243345)))).border(1.dp,outline,curve)){
                                val wide=maxWidth>=590.dp
                                Column(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=if(compact)6.dp else 10.dp)){
                                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                                        Box(Modifier.size(if(compact)54.dp else 66.dp),contentAlignment=Alignment.Center){
                                            Canvas(Modifier.matchParentSize()){
                                                val pen=4.dp.toPx()
                                                val st=Stroke(pen,cap=StrokeCap.Round)
                                                val dim=Size(size.width-pen*2,size.height-pen*2)
                                                drawArc(outline,130f,280f,false,Offset(pen,pen),dim,style=st)
                                                drawArc(amber,130f,280f*(profile.xp/500f).coerceIn(0f,1f),false,Offset(pen,pen),dim,style=st)
                                            }
                                            Column(horizontalAlignment=Alignment.CenterHorizontally){
                                                Text(fa(profile.level),fontWeight=FontWeight.Bold,fontSize=18.sp,lineHeight=20.sp)
                                                Text("سطح",fontSize=10.sp,color=amber,lineHeight=12.sp)
                                            }
                                        }
                                        Column(Modifier.weight(1f)){
                                            Row(Modifier.heightIn(min=43.dp).clip(edge).clickable(onClickLabel="ویرایش نام"){draft=profile.username;edit=true},verticalAlignment=Alignment.CenterVertically){
                                                Text(profile.username,Modifier.weight(1f,fill=false),maxLines=1,overflow=TextOverflow.Ellipsis,fontSize=if(compact)16.sp else 19.sp,fontWeight=FontWeight.Bold)
                                                Icon(Icons.Default.Edit,"ویرایش نام",Modifier.padding(horizontal=8.dp).size(17.dp),tint=amber)
                                            }
                                            Text(fa(profile.xp)+" از ۵۰۰ تجربه",color=muted,fontSize=12.sp)
                                        }
                                        if(wide){
                                            VerticalDivider(Modifier.height(43.dp),color=outline)
                                            Column(Modifier.weight(.85f)){
                                                Text(coins(profile.cashToman),color=amber,fontWeight=FontWeight.Bold,fontSize=16.sp)
                                                Text(fa(profile.ownedCarIds.size)+" از "+fa(CarCatalog.cars.size)+" خودرو",color=muted,fontSize=13.sp)
                                            }
                                            Text(car.nameFa,fontWeight=FontWeight.Bold,fontSize=14.sp)
                                            FleetImage(car.id,Modifier.size(if(compact)116.dp else 147.dp,if(compact)56.dp else 70.dp))
                                        }
                                    }
                                    if(!wide)Text(car.nameFa+"   •   "+fa(profile.ownedCarIds.size)+" خودرو   •   "+coins(profile.cashToman),color=amber,fontSize=13.sp)
                                }
                            }
                            BoxWithConstraints(Modifier.fillMaxWidth()){
                                val cols=if(maxWidth>=575.dp)4 else 2
                                Column(verticalArrangement=Arrangement.spacedBy(gap)){
                                    repeat(4/cols){row->
                                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(gap)){
                                            repeat(cols){col->
                                                Box(Modifier.weight(1f)){
                                                    when(row*cols+col){
                                                        0->ResultCard(0,"مسافت کل",decimal(profile.totalDistanceKm),"کیلومتر",amber,compact)
                                                        1->ResultCard(1,"دریفت",if(profile.bestDriftScore>0)fa(profile.bestDriftScore) else "","امتیاز",Color(0xffff9672),compact)
                                                        2->ResultCard(2,"سبقت",if(profile.bestTrafficScore>0)fa(profile.bestTrafficScore) else "","امتیاز",Color(0xff5ddeca),compact)
                                                        else->ResultCard(3,"مسابقه زمانی",if(profile.bestTimeTrialSec>0)decimal(profile.bestTimeTrialSec) else "","ثانیه",Color(0xff95bcff),compact)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                            1->Column(Modifier.fillMaxWidth().clip(curve).background(panelColor).padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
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
                            else->Column(Modifier.fillMaxWidth().clip(curve).background(panelColor).padding(14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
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
    if(edit) AlertDialog(onDismissRequest={edit=false},containerColor=slate,title={Text("ویرایش نام راننده")},text={
        OutlinedTextField(draft,{draft=it.take(20)},singleLine=true,label={Text("نام کاربری")})
    },confirmButton={TextButton(enabled=draft.isNotBlank(),onClick={vm.updateUsername(draft);edit=false}){Text("ذخیره",color=amber)}},
        dismissButton={TextButton(onClick={edit=false}){Text("انصراف",color=muted)}})
}
