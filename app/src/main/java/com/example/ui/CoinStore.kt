package com.example.ui
import androidx.compose.ui.draw.clip

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import androidx.compose.ui.text.font.FontWeight
import com.example.MainActivity
import com.example.packs
import com.example.GameEngineViewModel
import com.example.data.*

@Composable
fun CoinStore(vm:GameEngineViewModel,profile:PlayerProfile,shop:com.example.MyketShop){
    LaunchedEffect(shop){shop.refresh()}
    val gold=Color(0xffffc443)
    val colors=listOf(Color(0xffcd925a),Color(0xffc2d4eb),gold,Color(0xff5cdbef),
        Color(0xfff78fbb),Color(0xffb697ff),Color(0xff6ae4ac),Color(0xff96c2ed))
    fun digits(n:Long)=java.text.NumberFormat.getIntegerInstance(java.util.Locale.forLanguageTag("fa-IR")).format(n)
    Column(Modifier.fillMaxSize().background(Color(0xf509101a))
        .windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal=18.dp)){
        Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.fillMaxWidth()){
            Text("فروشگاه سکه",color=Color.White,fontSize=20.sp,fontWeight=FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("موجودی • "+coins(profile.cashToman),color=gold,fontSize=14.sp)
            TextButton(onClick={vm.openSheet(GarageSheet.NONE)}){Text("بازگشت",color=Color.White)}
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            val available=CarCatalog.cars.filter{it.id !in profile.ownedCarIds}
            repeat(2){row->
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    repeat(4){col->
                        val i=4*row+col
                        val pack=packs.getOrNull(i)
                        val price=shop.prices[pack?.sku.orEmpty()]
                        val accent=colors[i]
                        val frame=RoundedCornerShape(15.dp)
                        Column(Modifier.weight(1f).clip(frame).background(Brush.verticalGradient(listOf(
                            accent.copy(alpha=.21f),Color(0xff151e2c)))).border(1.dp,accent.copy(alpha=.64f),frame)
                            .clickable(enabled=pack==null || (price!=null&&!shop.busy)){
                                if(pack==null)vm.openSheet(GarageSheet.PROFILE) else shop.buy(pack)
                            }.padding(vertical=7.dp),horizontalAlignment=Alignment.CenterHorizontally){
                            Text(pack?.name?:"پاداش مسافت",color=accent,fontWeight=FontWeight.Bold,fontSize=13.sp,lineHeight=16.sp)
                            Canvas(Modifier.size(78.dp,40.dp)){
                                scaleCoinStacks(i)
                            }
                            Text(if(pack==null)"رانندگی کن" else digits(pack.amount.toLong())+" سکه",
                                color=Color.White,fontSize=14.sp,fontWeight=FontWeight.Bold,lineHeight=18.sp)
                            if(pack!=null){
                                val count=available.count{it.priceToman<=profile.cashToman+pack.amount*1_000_000L}
                                Text(if(count>0)"انتخاب از "+digits(count.toLong())+" خودرو" else "برای ارتقای خودرو",color=Color.LightGray,fontSize=10.sp,lineHeight=13.sp,maxLines=1)
                            }
                            Text(if(pack==null)"دیدن جایزه‌ها" else price?:if(shop.busy)"در حال اتصال…" else "اتصال به مایکت",color=if(price==null&&pack!=null)Color.LightGray else accent,
                                fontSize=12.sp,lineHeight=16.sp,maxLines=1)
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text(shop.message,color=gold,fontSize=12.sp,lineHeight=16.sp)
                Text("تعداد انتخاب‌ها با احتساب موجودی فعلی شماست",color=Color.LightGray,fontSize=11.sp,lineHeight=15.sp)
            }
            TextButton(enabled=!shop.busy,onClick={shop.refresh()}){Text("بررسی مجدد",color=Color.White)}
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.scaleCoinStacks(index:Int){
    val step=size.height/13
    val band=Brush.horizontalGradient(listOf(Color(0xffb56409),Color(0xffffdf69),Color(0xffba6409),Color(0xfffaae12)))
    fun stack(x:Float,n:Int,base:Float){
        val w=size.width*.39f
        for(k in 0 until n){
            val pos=Offset(size.width*x-w/2,base-k*step)
            drawOval(band,pos,Size(w,step*3.6f))
            drawOval(Color(0xffffd446),pos-Offset(0f,step*.54f),Size(w,step*3))
            drawOval(Color(0xffffed9b),pos+Offset(.07f*w,-.24f*step),Size(w*.86f,step*2.35f),
                style=androidx.compose.ui.graphics.drawscope.Stroke(.75.dp.toPx()))
        }
    }
    stack(.47f,2+index,size.height*.65f)
    if(index>=1)stack(.73f,1+index/2,size.height*.69f)
    if(index>=3)stack(.26f,index/2,size.height*.69f)
}
