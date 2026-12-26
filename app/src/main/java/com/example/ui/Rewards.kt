package com.example.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.GameEngineViewModel
import kotlinx.coroutines.launch

@Composable
fun Rewards(vm:GameEngineViewModel,close:()->Unit){
    val p by vm.profile.collectAsState()
    val day=vm.rewardDay()
    val gold=Color(0xffffbc37)
    val ink=Color(0xff0e1521)
    val rotation=remember{Animatable(0f)}
    val scope=rememberCoroutineScope()
    val values=listOf(1,2,3,5,8,10)
    var note by remember{mutableStateOf("")}
    val paint=remember{android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{
        textAlign=android.graphics.Paint.Align.CENTER
        isFakeBoldText=true
    }}
    Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false)){
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl){
            Row(Modifier.fillMaxWidth(.8f).widthIn(max=650.dp).fillMaxHeight(.86f)
                .background(ink,RoundedCornerShape(22.dp)).padding(16.dp),
                verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text("جایزهٔ روزانه",color=Color.White,fontSize=20.sp)
                    Text("موجودی  "+coins(p.cashToman),color=gold)
                    Button(onClick={if(vm.claimReward(false)>0)note="۳ سکه به حسابت اضافه شد"},enabled=p.lastDaily<day,
                        colors=ButtonDefaults.buttonColors(containerColor=gold,contentColor=ink,disabledContainerColor=Color(0xff243146),disabledContentColor=Color.LightGray)){
                        Text(if(p.lastDaily<day)"دریافت ۳ سکه" else "جایزه دریافت شد")
                    }
                    Button(onClick={
                        val amount=vm.claimReward(true)
                        if(amount>0){
                            note=""
                            scope.launch{
                                rotation.animateTo(1440f-values.indexOf(amount)*60f,tween(2200))
                                note=coins(amount*1_000_000L)+" برنده شدی"
                            }
                        }
                    },enabled=p.lastSpin<day,colors=ButtonDefaults.buttonColors(containerColor=Color(0xff11766c),disabledContainerColor=Color(0xff243146),disabledContentColor=Color.LightGray)){
                        Text(if(p.lastSpin<day)"چرخاندن رایگان" else if(rotation.isRunning)"در حال چرخش" else "گردونهٔ فردا")
                    }
                    Text(note.ifEmpty{"هر روز یک بار، بدون هزینه"},color=Color.White,fontSize=13.sp)
                    TextButton(close){Text("بازگشت",color=gold)}
                }
                Canvas(Modifier.weight(1f).fillMaxHeight()){
                    val r=size.minDimension*.44f
                    val origin=center-androidx.compose.ui.geometry.Offset(r,r)
                    val bounds=androidx.compose.ui.geometry.Size(2*r,2*r)
                    drawCircle(gold,r+3f)
                    for(i in values.indices){
                        val angle=rotation.value+i*60f-90f
                        drawArc(if(i%2==0)Color(0xff284465) else Color(0xff14776f),angle-30f,60f,true,origin,bounds)
                        val a=angle*Math.PI/180
                        paint.textSize=r*.19f
                        paint.color=android.graphics.Color.WHITE
                        drawContext.canvas.nativeCanvas.drawText(values[i].toString(),center.x+r*.68f*kotlin.math.cos(a).toFloat(),
                            center.y+r*.68f*kotlin.math.sin(a).toFloat()+paint.textSize*.34f,paint)
                    }
                    drawCircle(gold,r*.17f)
                    drawCircle(ink,r*.12f)
                    val pointer=androidx.compose.ui.graphics.Path().apply{
                        moveTo(center.x-r*.105f,center.y-r*1.09f)
                        lineTo(center.x+r*.105f,center.y-r*1.09f)
                        lineTo(center.x,center.y-r*.82f);this.close()
                    }
                    drawPath(pointer,gold)
                }
            }
        }
    }
}
