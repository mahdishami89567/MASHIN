package com.example.ui

import android.content.Intent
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
        Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
            Text("  "+link.message+"  "+link.count+"/8  "+link.code,color=Color.White,style=MaterialTheme.typography.labelSmall)
            if(link.online)TextButton({vm.updateInput{ControlInput()};visible=true}){Text("چت")}
            if(link.online)TextButton({
                val intent=Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,"کد اتاق نبض خیابان\n"+link.code)
                ctx.startActivity(Intent.createChooser(intent,"دعوت دوستان"))
            }){Text("دعوت")}
            else TextButton({room.join(link.code){}},enabled=!link.busy){Text("اتصال مجدد")}
            TextButton({vm.returnToGarage()}){Text("خروج")}
        }
    }
}
