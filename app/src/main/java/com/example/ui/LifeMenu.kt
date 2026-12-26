package com.example.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.*
import com.example.GameEngineViewModel
import com.example.data.*
import com.example.engine.*
import kotlin.math.*

private val sun=Color(0xFFFFB736)
private val night=Color(0xEF101825)
@Composable
fun LifeMenu(vm:GameEngineViewModel,garage:Boolean,close:()->Unit){
    val p by vm.profile.collectAsState()
    val note by vm.cityNote.collectAsState()
    var tab by remember{mutableStateOf(0)}
    val day=vm.today()
    val city=CityLife
    val job by vm.trip.collectAsState()
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl){
        AlertDialog(onDismissRequest=close,containerColor=night,title={
            Row(verticalAlignment=Alignment.CenterVertically){
                Text("زندگی شهری",Modifier.weight(1f),color=Color.White,fontSize=20.sp)
                Text(coins(p.cashToman),color=sun,fontSize=15.sp)
            }
        },text={
            Column(Modifier.fillMaxWidth()){
                Row(Modifier.horizontalScroll(rememberScrollState())){
                    (if(garage)listOf("کار","مقصد","خانه","جایزه","کارکرده") else listOf("کار","مقصد","خانه")).forEachIndexed{i,name->
                        Text(name,color=if(i==tab)night else Color.White,modifier=Modifier.background(if(i==tab)sun else Color.Transparent,RoundedCornerShape(10.dp)).clickable{tab=i}.padding(10.dp))
                    }
                }
                Column(Modifier.weight(1f,false).verticalScroll(rememberScrollState()).padding(top=8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    @Composable fun line(title:String,detail:String,enabled:Boolean=true,action:()->Unit){
                        Row(Modifier.fillMaxWidth().background(Color(0xFF202C3D),RoundedCornerShape(10.dp)).clickable(enabled=enabled){action()}.padding(12.dp),verticalAlignment=Alignment.CenterVertically){
                            Text(title,Modifier.weight(1f),color=Color.White,fontSize=14.sp)
                            Text(detail,color=if(enabled)sun else Color.LightGray,fontSize=13.sp)
                        }
                    }
                    when(tab){
                        0->{
                            Text("کنار نشان زرد توقف کن و دکمهٔ سفر را بزن.",color=Color.LightGray)
                            if(!garage && (job>=0 || vm.renderer.destination!=null))line("لغو مسیر","×"){vm.route(null);close()}
                            city.jobs.forEachIndexed{i,name->line(name+" • "+city.pickups[i].title,listOf(4,6,10,5)[i].toString()+" سکه"){vm.work(i);close()}}
                        }
                        1->city.places.forEach{stop->line(stop.title,"مسیریابی"){vm.route(stop);close()}}
                        2->{
                            if(!p.house)line("خرید خانه و حیاط","۳۵ سکه",p.cashToman>=35000000L){vm.house()}
                            else{
                                line("خانهٔ من","مسیریابی"){vm.route(city.home);close()}
                                Text("با ماشین داخل حیاط توقف کن. سه خودروی آخر ذخیره می‌شوند.",color=Color.LightGray)
                                p.parked.split(",").filter{it in p.ownedCarIds}.forEach{id->
                                    line(CarCatalog.byId(id).nameFa,"پارک شده",garage){vm.selectOwnedCar(id);close()}
                                }
                            }
                        }
                        3->{
                            line("ورود روزانه",if(p.lastDaily<day)"۳ سکه" else "دریافت شد",p.lastDaily<day){vm.prize(false)}
                            var turns by remember{mutableStateOf(0f)}
                            val rotation by androidx.compose.animation.core.animateFloatAsState(turns,androidx.compose.animation.core.tween(1800),label="spin")
                            Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center){
                                Canvas(Modifier.size(84.dp)){
                                    for(i in 0..5)drawArc(if(i%2==0)sun else Color(0xFF387E90),rotation+60f*i,59f,true)
                                    drawCircle(night,size.width*.16f)
                                    drawCircle(Color.White,size.width*.055f,center.copy(y=5f))
                                }
                            }
                            line("گردونهٔ رایگان",if(p.lastSpin<day)"۱ تا ۱۰ سکه" else "فردا برگرد",p.lastSpin<day){turns=1440f+60f*(0..5).random();vm.prize(true)}
                            Text("امروز "+(if(p.jobDay==day)p.dailyJobs else 0)+" از ۳ سفر • ۸ سکه",color=Color.White)
                            Text("هفته "+(if(p.jobWeek==(day+5)/7)p.weeklyJobs else 0)+" از ۱۲ سفر • ۳۰ سکه",color=Color.White)
                            Text("پاداش سفر خودکار اضافه می‌شود",color=Color.LightGray)
                        }
                        4->{
                            Text("پیشنهاد روز • ۲۰٪ ارزان‌تر از صفر",color=Color.LightGray)
                            vm.usedToday().forEach{id->
                                val car=CarCatalog.byId(id);val cost=car.priceToman*4/5
                                line(car.nameFa,if(id in p.ownedCarIds)"خریداری شده" else "خرید "+coins(cost),id !in p.ownedCarIds && p.cashToman>=cost){vm.used(id)}
                            }
                        }
                    }
                }
            }
        },confirmButton={TextButton(close){Text("بازگشت",color=sun)}},dismissButton={Text(note,color=Color.White,fontSize=12.sp)})
    }
}
@Composable
fun BoxScope.CityControls(vm:GameEngineViewModel,t:HudTelemetry){
    val g=vm.renderer
    var open by remember{mutableStateOf(false)}
    val job by vm.trip.collectAsState()
    val loaded by vm.carrying.collectAsState()
    val target=g.destination
    val foot=g.walking
    val stop=abs(t.speedKmh)<3
    val city=CityLife
    fun distance(s:Stop)=hypot(t.playerX-s.x,t.playerZ-s.z)
    val near=city.places.firstOrNull{distance(it)<(if(it==city.home)12f else 6f)}
    @Composable fun chip(label:String,action:()->Unit){
        Text(label,color=sun,fontSize=13.sp,modifier=Modifier.background(night,RoundedCornerShape(11.dp)).clickable{action()}.padding(horizontal=11.dp,vertical=10.dp))
    }
    Row(Modifier.align(Alignment.TopCenter).padding(top=64.dp),horizontalArrangement=Arrangement.spacedBy(5.dp)){
        if(stop&&!foot)chip("شهر"){open=true}
        if(stop)chip(if(foot)"سوار شدن" else "پیاده شدن"){g.footRequest=true}
        if(target!=null && !foot){
            val angle=atan2(target.x-t.playerX,target.z-t.playerZ)-t.playerYawRad
            val arrow=listOf("↑","↖","←","↙","↓","↘","→","↗")[((angle*4/PI).roundToInt()%8+8)%8]
            if(job>=0 && stop && !foot && distance(target)<13)chip(if(loaded)"پایان سفر" else "شروع سفر"){vm.collectTrip()}
            else chip(arrow+" "+target.title+" • "+distance(target).toInt()+" متر"){open=true}
        }
    }
    if(stop&&!foot && near!=null)Row(Modifier.align(Alignment.Center)){
        when(near){
            city.wash->chip("شست‌وشو"){g.washRequested=true}
            city.service->chip("تعمیر خودرو"){vm.repairCar()}
            city.home->chip(if(vm.profile.value.house)"ثبت یا لغو پارک" else "خرید خانه"){if(vm.profile.value.house)vm.park() else open=true}
            city.dealer->chip("ورود به نمایشگاه"){vm.returnToGarage();vm.openSheet(GarageSheet.SHOWROOM)}
            else->Unit
        }
    }
    if(open)LifeMenu(vm,false){open=false}
}
