package com.example.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.example.GameEngineViewModel
import com.example.data.*

private val gold=Color(0xffffaf32)
private val panel=Color(0xee101721)
private val shape=RoundedCornerShape(13.dp)
fun coins(cash:Long):String=java.text.NumberFormat.getNumberInstance(java.util.Locale.forLanguageTag("fa-IR")).apply{
    maximumFractionDigits=2
}.format(cash/1000000.0)+" سکه"

@Composable
private fun FleetImage(id:String,m:Modifier){
    val assets=LocalContext.current.assets
    val bmp=remember(id){assets.open("thumbnails/$id.png").use{BitmapFactory.decodeStream(it).asImageBitmap()}}
    Image(bmp,null,m)
}

@Composable
fun DriveChoice(vm:GameEngineViewModel,id:String,mode:GameMode,settings:GameSettings){
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr){
        Column(Modifier.fillMaxSize().background(Color(0xdd060a11)).windowInsetsPadding(WindowInsets.safeDrawing).padding(14.dp)){
            Row(Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(14.dp)){
                for(multi in listOf(false,true)){
                    Box(Modifier.weight(1f).fillMaxHeight().clip(shape)
                        .background(Brush.verticalGradient(if(multi)listOf(Color(0xff442837),Color(0xffed9d5e),Color(0xff26333e)) else listOf(Color(0xff102131),Color(0xff65869c),Color(0xff1c2932))))
                        .clickable{if(multi)vm.openSheet(GarageSheet.ONLINE_INFO) else vm.startDriving(mode)}){
                        Canvas(Modifier.fillMaxSize()){
                            val w=size.width;val h=size.height
                            for(i in 0..20){
                                val k=(i*37%17)/100f
                                drawRect(Color(0xff232e39),Offset(w*i/20,h*(.53f-k)),androidx.compose.ui.geometry.Size(w*.054f,h*(.16f+k)))
                                for(j in 1..3)drawLine(Color(0x55ffce89),Offset(w*(i+.2f)/20,h*(.53f-k)+j*6),Offset(w*(i+.7f)/20,h*(.53f-k)+j*6),2f)
                            }
                            drawRect(Color(0xff222832),Offset(0f,h*.62f),androidx.compose.ui.geometry.Size(w,h*.38f))
                            for(i in -2..2)drawLine(Color(0x88f0e7dd),Offset(w*(.5f+.07f*i),h*.62f),Offset(w*(.5f+.51f*i),h),3f)
                            drawOval(Color(0xaa05070a),Offset(w*.1f,h*.78f),androidx.compose.ui.geometry.Size(w*.78f,h*.1f))
                        }
                        if(multi)FleetImage(if(id=="shahin")"peugeot_206" else "shahin",Modifier.align(Alignment.CenterEnd).fillMaxWidth(.52f).fillMaxHeight(.4f).graphicsLayer{scaleX=-1f})
                        FleetImage(id,Modifier.align(if(multi)Alignment.BottomStart else Alignment.BottomCenter).padding(bottom=26.dp).fillMaxWidth(if(multi).67f else .85f).fillMaxHeight(.65f))
                        Text(if(multi)"چند نفره" else "یک نفره",Modifier.align(Alignment.TopCenter).padding(10.dp),color=Color.White,fontWeight=FontWeight.Black,fontSize=23.sp)
                        Text(if(multi)"ساخت اتاق یا ورود با کد" else mode.titleFa,Modifier.align(Alignment.BottomCenter).padding(5.dp),color=gold,fontWeight=FontWeight.Bold,fontSize=13.sp)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top=7.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
                TextButton(onClick={vm.openSheet(GarageSheet.MODES)}){Text("حالت بازی",color=Color.White)}
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    ToggleChip("طبیعی",!settings.driftStyle){vm.updateSettings{it.copy(driftStyle=false)}}
                    ToggleChip("دریفت",settings.driftStyle){vm.updateSettings{it.copy(driftStyle=true)}}
                }
                Button(onClick={vm.openSheet(GarageSheet.NONE)},colors=ButtonDefaults.buttonColors(containerColor=gold)){Text("بازگشت",color=Color.Black)}
            }
        }
    }
}

@Composable
private fun Head(vm:GameEngineViewModel,title:String,cash:Long){
    Row(Modifier.fillMaxWidth().background(panel).height(46.dp).padding(horizontal=12.dp),
        horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
        TextButton(onClick={vm.openSheet(GarageSheet.NONE)}){Text("بازگشت",color=gold)}
        Text(title,color=Color.White,fontWeight=FontWeight.Bold)
        TextButton(onClick={vm.openSheet(GarageSheet.STORE)}){Text(coins(cash)+" ＋",color=gold)}
    }
}

@Composable
fun PartMap(vm:GameEngineViewModel,spec:CarSpec,cash:Long){
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr){
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)){
            Head(vm,"شخصی‌سازی • "+spec.nameFa,cash)
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()){
                val w=maxWidth;val h=maxHeight
                val labels=listOf("بال عقب","شیشه","رنگ","چراغ","پلاک","رینگ","ارتفاع","درها","صدا")
                val targets=listOf(.325f to .22f,.5f to .19f,.63f to .47f,.715f to .61f,.664f to .73f,.516f to .68f,.395f to .60f,.426f to .41f,.291f to .39f)
                val spots=listOf(.17f to .12f,.41f to .10f,.65f to .12f,.86f to .32f,.85f to .76f,.57f to .90f,.30f to .85f,.174f to .59f,.11f to .35f)
                labels.forEachIndexed{i,label->
                    val (x,y)=spots[i];val (a,b)=targets[i]
                    val open={vm.partGroup=label;vm.openSheet(GarageSheet.CUSTOMIZE)}
                    Canvas(Modifier.fillMaxSize()){
                        val p=Offset(size.width*a,size.height*b)
                        drawLine(gold.copy(alpha=.84f),Offset(size.width*x,size.height*y),p,1.dp.toPx())
                        drawCircle(gold,7.dp.toPx(),p,style=Stroke(1.dp.toPx()))
                        drawCircle(gold,3.dp.toPx(),p)
                    }
                    Box(Modifier.offset(w*a-19.dp,h*b-19.dp).size(38.dp).clickable(onClick=open))
                    Box(Modifier.offset(w*x-39.dp,h*y-20.dp).size(78.dp,40.dp).clip(shape).background(panel).clickable(onClick=open),contentAlignment=Alignment.Center){
                        Text(label,color=gold,fontSize=13.sp,fontWeight=FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun UpgradeBay(vm:GameEngineViewModel,spec:CarSpec,t:TuningLevels,cash:Long){
    val setup by vm.customization.collectAsState()
    var confirm by remember{mutableStateOf("")}
    val parts=listOf(Triple("engine","موتور",t.engine),Triple("turbo","توربو",t.turbo),
        Triple("nos","نیترو",t.nos),Triple("exhaust","اگزوز",t.exhaust),Triple("brakes","ترمز",t.brakes),
        Triple("tires","لاستیک",t.tires),Triple("weight","کاهش وزن",t.weightReduction))
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr){
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)){
            Head(vm,"تقویت • "+spec.nameFa,cash)
            Box(Modifier.weight(1f).fillMaxWidth()){
                Column(Modifier.fillMaxWidth(.36f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    for((key,title,lvl) in parts){
                        Row(Modifier.fillMaxWidth().height(46.dp).clip(shape).background(panel).clickable(enabled=lvl<4){confirm=key}.padding(horizontal=10.dp),verticalAlignment=Alignment.CenterVertically){
                            Text(if(lvl==4)"کامل" else coins(t.costOf(key)),color=gold,fontSize=12.sp)
                            Spacer(Modifier.weight(1f))
                            Column(horizontalAlignment=Alignment.End){
                                Text(title,color=Color.White,fontSize=13.sp,lineHeight=17.sp)
                                Row(horizontalArrangement=Arrangement.spacedBy(3.dp)){
                                    repeat(4){Box(Modifier.size(13.dp,4.dp).background(if(it<lvl)gold else Color(0xff536273)))}
                                }
                            }
                        }
                    }
                    val custom by vm.customization.collectAsState()
                    Column(Modifier.fillMaxWidth().background(panel,shape).padding(8.dp)){
                        Text("تعویض موتور",color=gold)
                        Row(Modifier.horizontalScroll(rememberScrollState())){
                            listOf("فابریک","۱۱۰ اسب","۱۸۰ اسب").forEachIndexed{i,v->ToggleChip(v,custom.swap==i){vm.updateCustomization(custom.copy(swap=i))}}
                        }
                        Text("تنظیم ECU",color=gold)
                        Row(Modifier.horizontalScroll(rememberScrollState())){
                            listOf("عادی","ملایم","اسپرت").forEachIndexed{i,v->ToggleChip(v,custom.ecu==i){vm.updateCustomization(custom.copy(ecu=i))}}
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().height(58.dp).background(panel).padding(horizontal=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                TextButton(onClick={vm.openSheet(GarageSheet.TUNING)}){Text("داینو",color=gold)}
                Text("${setup.motorHp(spec,t)} اسب  •  ${t.effectiveTopSpeed(spec.topSpeedKmh).toInt()} km/h",color=Color.White,fontSize=12.sp)
                Spacer(Modifier.weight(.1f))
                Text("سرعت",fontSize=12.sp,color=Color.White)
                Slider(value=t.finalDriveBias,onValueChange={vm.updateFinalDrive(it)},valueRange=.85f..1.15f,modifier=Modifier.weight(1f))
                Text("شتاب",fontSize=12.sp,color=Color.White)
            }
        }
    }
    if(confirm.isNotEmpty()){
        val (key,title,lvl)=parts.first{it.first==confirm}
        val cost=t.costOf(key)
        AlertDialog(onDismissRequest={confirm=""},title={Text(title+" • مرحله "+(lvl+1))},
            text={Text(if(cash>=cost)"هزینه نصب "+coins(cost)+" • مانده "+coins(cash-cost) else coins(cost-cash)+" کم داری")},
            confirmButton={TextButton(onClick={if(cash>=cost)vm.upgradeTuningPart(key,cost) else vm.openSheet(GarageSheet.STORE);confirm=""}){Text(if(cash>=cost)"نصب" else "فروشگاه")}},
            dismissButton={TextButton(onClick={confirm=""}){Text("انصراف")}})
    }
}
