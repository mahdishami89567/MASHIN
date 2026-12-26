package com.example.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import android.graphics.Paint
import android.graphics.Typeface

@Composable
fun SplashScreen(progress:Float,statusText:String){
    val loaded by animateFloatAsState(progress.coerceIn(0f,1f),tween(220),label="load")
    val type=remember{Paint(Paint.ANTI_ALIAS_FLAG).apply{
        typeface=Typeface.create("sans-serif-black",Typeface.BOLD)
        color=android.graphics.Color.WHITE
        textSkewX=-.15f
    }}
    Canvas(Modifier.fillMaxSize().background(Color(0xff242529))){
        val unit=minOf(size.width/840f,size.height/420f)
        translate(center.x-197*unit,center.y-55*unit){
            scale(unit,unit,Offset.Zero){
                val badge=Path().apply{
                    moveTo(20f,0f);lineTo(108f,0f);lineTo(88f,110f);lineTo(0f,110f);close()
                }
                drawPath(badge,Brush.verticalGradient(listOf(Color(0xffff5527),Color(0xffed163c)),0f,110f))
                val mark=Path().apply{
                    moveTo(21f,79f);lineTo(39f,31f);lineTo(51f,61f);lineTo(82f,31f);lineTo(68f,79f)
                }
                drawPath(mark,Color.White,style=Stroke(10f,cap=StrokeCap.Square,join=StrokeJoin.Miter))
                type.textSize=62f
                drawContext.canvas.nativeCanvas.drawText("MAKOOS",124f,63f,type)
                type.textSize=24f
                drawContext.canvas.nativeCanvas.drawText("M  O  T  O  R  S",126f,98f,type)
                drawLine(Color(0xff56585d),Offset(0f,144f),Offset(394f,144f),3f)
                drawLine(Color(0xffff4633),Offset(0f,144f),Offset(394f*loaded,144f),3f)
            }
        }
    }
}
