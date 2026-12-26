package com.example.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.example.GameEngineViewModel
import com.example.formatToman
import com.example.data.*

@Composable
fun ShowroomSheet(vm:GameEngineViewModel,profile:PlayerProfile,previewCarId:String,tuning:TuningLevels){
    val car=CarCatalog.byId(previewCarId)
    val owned=previewCarId in profile.ownedCarIds
    val amber=Color(0xFFFFAC32)
    val ink=Color(0xED101720)
    val assets=LocalContext.current.assets
    var mine by remember{mutableStateOf(false)}
    var search by remember{mutableStateOf(false)}
    var query by remember{mutableStateOf("")}
    var sale by remember{mutableStateOf(false)}
    fun clean(s:String)=s.map{it.digitToIntOrNull()?.digitToChar()?:it}.joinToString("").trim()
    val cars=CarCatalog.cars.filter{(!mine||it.id in profile.ownedCarIds)&&clean(it.nameFa+" "+it.categoryFa+" "+it.id).contains(clean(query),true)}
    val list=rememberLazyListState()
    LaunchedEffect(query,mine){if(cars.isNotEmpty())list.scrollToItem(cars.indexOfFirst{it.id==previewCarId}.coerceAtLeast(0))}
    val speed=tuning.effectiveTopSpeed(car.topSpeedKmh)
    val grip=tuning.effectiveGrip(car.grip)
    val power=tuning.effectiveHp(car.baseHp)
    val brake=tuning.effectiveBrake(car.brakePower)
    fun close()=vm.openSheet(GarageSheet.NONE)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr){
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)){
            val bar=(maxHeight*.21f).coerceIn(64.dp,100.dp)
            val compact=maxHeight<350.dp
            val top=if(compact)44.dp else 52.dp
            Row(Modifier.fillMaxWidth().height(top).background(ink).padding(horizontal=10.dp),
                verticalAlignment=Alignment.CenterVertically){
                TextButton(onClick={close()}){Text("بازگشت",color=amber)}
                TextButton(onClick={search=true}){Text("جستجو",color=Color.White)}
                Text(car.nameFa,Modifier.weight(1f),fontSize=if(compact)16.sp else 20.sp,
                    textAlign=androidx.compose.ui.text.style.TextAlign.Center,fontWeight=FontWeight.Bold,color=Color.White,maxLines=1)
                TextButton(onClick={mine=!mine}){Text(if(mine)"همه" else "مال من",color=if(mine)amber else Color.White)}
                Text(coins(profile.cashToman)+"  ＋",color=amber,fontSize=13.sp,fontWeight=FontWeight.Bold,
                    modifier=Modifier.clickable{vm.openSheet(GarageSheet.STORE)}.padding(vertical=10.dp))
            }
            Column(Modifier.align(Alignment.CenterStart).padding(start=12.dp,bottom=bar-top)
                .width(maxWidth*.32f).heightIn(max=maxHeight-bar-top-8.dp)
                .clip(RoundedCornerShape(14.dp)).background(ink).verticalScroll(rememberScrollState()).padding(10.dp)){
                @Composable fun stat(label:String,value:Float,limit:Float,base:Float=value){
                    Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.height(if(compact)21.dp else 26.dp)){
                        Text(label,color=Color.White,modifier=Modifier.width(if(compact)52.dp else 62.dp),fontSize=12.sp,maxLines=1)
                        Box(Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xff4b5762))){
                            Box(Modifier.fillMaxHeight().fillMaxWidth((value/limit).coerceIn(0f,1f)).background(Color(0xff48d9aa)))
                            Box(Modifier.fillMaxHeight().fillMaxWidth((minOf(base,value)/limit).coerceIn(0f,1f)).background(Color(0xff459bff)))
                        }
                        Text(value.toInt().toString(),Modifier.width(38.dp),color=if(value>base)Color(0xff75eac7) else Color.White,
                            fontSize=12.sp,textAlign=androidx.compose.ui.text.style.TextAlign.End)
                    }
                }
                stat("سرعت",speed,360f,car.topSpeedKmh)
                stat("اسب بخار",power,610f,car.baseHp)
                stat("ترمز",brake*65f,120f,car.brakePower*65f)
                stat("فرمان",grip*65f,120f,car.grip*65f)
                stat("پایداری",car.suspensionStiffness*65f,120f)
                Text(car.drivetrain.labelFa+"  •  صفر تا صد "+String.format(java.util.Locale.US,"%.1f",tuning.effectiveZeroToHundred(car.zeroToHundredSec))+" ثانیه",
                    fontSize=11.sp,lineHeight=14.sp,maxLines=1,color=Color(0xffbbcad9))
            }
            Row(Modifier.align(Alignment.BottomEnd).padding(end=14.dp,bottom=bar+5.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                if(!owned || profile.ownedCarIds.size>1)Button(onClick={if(owned)sale=true else vm.startDriving(GameMode.FREE_DRIVE,testDriveCarId=previewCarId)},
                    colors=ButtonDefaults.buttonColors(containerColor=ink)){
                    Text(if(owned)"فروش" else "تست رانندگی",color=Color.White)
                }
                Button(onClick={if(owned){vm.selectOwnedCar(previewCarId);close()}else if(profile.cashToman<car.priceToman)vm.openSheet(GarageSheet.STORE) else vm.buyCar(previewCarId)},
                    modifier=Modifier.widthIn(min=148.dp),shape=RoundedCornerShape(10.dp),
                    colors=ButtonDefaults.buttonColors(containerColor=amber)){
                    Text(if(owned)"انتخاب" else if(profile.cashToman<car.priceToman)"کسری • "+coins(car.priceToman-profile.cashToman) else "خرید • "+coins(car.priceToman),color=Color.Black,fontWeight=FontWeight.Bold)
                }
            }
            val cardWidth=(maxWidth/6).coerceIn(106.dp,177.dp)
            LazyRow(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(bar).background(ink),state=list,
                horizontalArrangement=Arrangement.spacedBy(5.dp),contentPadding=PaddingValues(5.dp)){
                if(cars.isEmpty())item{Text("خودرویی پیدا نشد",color=Color.White)}
                items(cars,key={it.id}){v->
                    val active=v.id==previewCarId
                    val image=remember(v.id){assets.open("thumbnails/"+v.id+".png").use{BitmapFactory.decodeStream(it).asImageBitmap()}}
                    Column(Modifier.width(cardWidth).fillMaxHeight().clip(RoundedCornerShape(8.dp))
                        .background(if(active)Color(0xff543720) else Color(0xff222e3d))
                        .border(if(active)2.dp else 1.dp,if(active)amber else Color(0xff4a5564),RoundedCornerShape(8.dp))
                        .clickable{vm.previewCar(v.id)}.padding(4.dp),horizontalAlignment=Alignment.CenterHorizontally){
                        Image(image,null,Modifier.weight(1f).fillMaxWidth())
                        Text(v.nameFa,color=if(active)amber else Color.White,fontSize=11.sp,lineHeight=14.sp,maxLines=1)
                    }
                }
            }
        }
    }
    if(search)AlertDialog(onDismissRequest={search=false},title={Text("جستجوی خودرو")},text={
        OutlinedTextField(value=query,onValueChange={query=it.take(28)},singleLine=true,label={Text("نام یا مدل")})
    },confirmButton={TextButton(onClick={search=false}){Text("نمایش")}},dismissButton={TextButton(onClick={query="";search=false}){Text("پاک کردن")}})
    if(sale)AlertDialog(onDismissRequest={sale=false},title={Text("فروش "+car.nameFa+"؟")},text={Text(coins((car.priceToman*.72).toLong()))},
        confirmButton={TextButton(onClick={sale=false;vm.sellCar(previewCarId)}){Text("فروش")}},
        dismissButton={TextButton(onClick={sale=false}){Text("انصراف")}})
}
