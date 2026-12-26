package com.example.ui

import android.content.Intent
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import com.example.GameEngineViewModel
import com.example.data.*

@Composable
fun OnlineInfoSheet(vm:GameEngineViewModel){
    val room=vm.renderer.room
    val link by room.state.collectAsState()
    var code by remember{mutableStateOf("")}
    val prefs=LocalContext.current.getSharedPreferences("street",0)
    var host by remember{mutableStateOf(prefs.getString("server",room.host).orEmpty())}
    fun enter(c:String){
        room.host=host.trim()
        room.join(c){prefs.edit().putString("server",room.host).apply();vm.startDriving(GameMode.FREE_DRIVE)}
    }
    GarageSideSheetFrame("بازی با دوستان",onClose={room.leave();vm.openSheet(GarageSheet.NONE)}){
        if(!link.busy && link.message.isNotEmpty())
            OutlinedTextField(host,{host=it},label={Text("نشانی سرور workers.dev")},singleLine=true)
        Text("شهر مشترک  •  تا ۸ نفر",color=Color.White)
        Text("اتاق عمومی • ورود بدون کد",color=Color.White)
        Row{for(i in 1..4) TextButton({enter("PUBLIC000"+i)},enabled=!link.busy){Text("شهر "+i)}}
        Button({enter("")},enabled=!link.busy){Text("ساخت اتاق خصوصی")}
        OutlinedTextField(code,{code=it.trim().uppercase().filter{ch->ch in "0123456789ABCDEF"}.take(10)},label={Text("کد دعوت")},singleLine=true)
        Button({enter(code)},enabled=!link.busy&&code.length==10){Text("ورود به اتاق")}
        Text(link.message,color=Color.White)
    }
}
@Composable
fun RoomBar(vm:GameEngineViewModel,modifier:Modifier){
    val room=vm.renderer.room
    val link by room.state.collectAsState()
    val ctx=LocalContext.current
    if(link.code.isEmpty())return
    var visible by remember(link.code){mutableStateOf(false)}
    val table by room.table.collectAsState()
    val me=table.firstOrNull{it.slot==room.slot}
    var open by remember(link.code){mutableStateOf(false)}
    val speaking by room.radio.speaking.collectAsState()
    val listening by room.radio.listening.collectAsState()
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){allowed->
        android.widget.Toast.makeText(ctx,if(allowed)"برای ارسال دوباره بزنید" else "میکروفون غیرفعال است",android.widget.Toast.LENGTH_SHORT).show()
    }
    if(open && me!=null && link.online)AlertDialog(onDismissRequest={open=false},title={Text("باشگاه اتاق")},
        text={Column(Modifier.verticalScroll(rememberScrollState())){
            Text("درگ مستقیم یا دریفت آزاد • ۳۰ ثانیه از محل فعلی • حداقل دو نفر")
            Row{
                TextButton({room.command("drag");open=false},enabled=table.size>1 && me.seconds==0){Text("درگ")}
                TextButton({room.command("drift");open=false},enabled=table.size>1 && me.seconds==0){Text("دریفت")}
                TextButton({room.command("team")},enabled=me.seconds==0){Text("تغییر تیم")}
            }
            val teams=listOf("آزاد","آبی","قرمز")
            for(t in 1..2) Text(teams[t]+"  "+table.filter{it.team==t}.sumOf{it.score})
            Text("بازار موقت • فقط تا قطع اتصال • اعتبار شما "+me.credit)
            Text("فروش با ۵۰ اعتبار • خودرو و پول آفلاین محفوظ است")
            table.forEachIndexed{rank,r->
                val name=if(r.car.isEmpty())"بدون خودرو" else CarCatalog.byId(r.car).nameFa
                Text("${rank+1}. "+(if(r.slot==room.slot)"من" else "راننده ${r.slot+1}")+" • "+teams.getOrElse(r.team){"آزاد"}+" • ${r.score} • "+name)
                if(r.slot!=room.slot && r.price>0)TextButton({room.command("buy",r.slot)},enabled=me.seconds==0 && me.credit>=50){Text("خرید با ۵۰ اعتبار")}
            }
            if(me.car.isNotBlank())Row{
                TextButton({room.command("offer")},enabled=me.seconds==0){Text(if(me.price==0)"آگهی فروش" else "لغو فروش")}
                TextButton({room.command("drive")},enabled=me.seconds==0){Text(if(me.driven.isEmpty())"سوار شدن" else "ماشین خودم")}
            }
            Row{
                TextButton({room.radio.listen()}){Text(if(listening)"قطع شنیدن" else "شنیدن صدا")}
                TextButton({
                    val key=android.Manifest.permission.RECORD_AUDIO
                    if(ctx.checkSelfPermission(key)==android.content.pm.PackageManager.PERMISSION_GRANTED)room.talk() else permission.launch(key)
                }){Text(if(speaking)"قطع ارسال" else "صحبت ۵ ثانیه")}
            }
        }},confirmButton={TextButton({open=false}){Text("بازگشت")}})
    val messages by room.messages.collectAsState()
    if(visible && link.online){
        var draft by remember{mutableStateOf("")}
        AlertDialog(onDismissRequest={visible=false},
            title={Text("گفت‌وگوی اتاق")},
            text={
                Column{
                    androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max=110.dp),reverseLayout=true){
                        items(messages.size){index-> Text(messages[messages.lastIndex-index]) }
                    }
                    OutlinedTextField(draft,{draft=it.take(96)},singleLine=true,placeholder={Text("پیام به دوستان")})
                }
            },
            confirmButton={TextButton({if(room.chat(draft))draft=""},enabled=draft.isNotBlank()){Text("ارسال")}},
            dismissButton={TextButton({visible=false}){Text("بازگشت")}})
    }
    Surface(modifier,color=Color(0xE5182029),shape=MaterialTheme.shapes.medium){
        Row(Modifier.horizontalScroll(rememberScrollState()),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
            if(me!=null)TextButton({vm.updateInput{ControlInput()};open=true}){
                Text(if(speaking)"در حال ارسال صدا" else if(me.seconds>30)"آماده ${me.seconds-30}" else if(me.seconds>0)"${me.seconds} ثانیه • ${me.score}" else "باشگاه")
            }
            Text("  "+link.message+"  "+link.count+"/8  "+link.code+(if(link.ping>0)"   "+link.ping+" ms" else ""),color=Color.White,style=MaterialTheme.typography.labelSmall)
            if(link.online)TextButton({vm.updateInput{ControlInput()};visible=true}){Text("چت")}
            if(link.online)TextButton({
                val intent=Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,"کد اتاق معکوس\n"+link.code)
                ctx.startActivity(Intent.createChooser(intent,"دعوت دوستان"))
            }){Text("دعوت")}
            else TextButton({room.join(link.code){}},enabled=!link.busy){Text("اتصال مجدد")}
            TextButton({vm.returnToGarage()}){Text("خروج")}
        }
    }
}
