package com.example

import android.app.Activity
import androidx.compose.runtime.*
import ir.myket.billingclient.IabHelper
import ir.myket.billingclient.util.Purchase
import java.util.UUID

data class CoinPack(val name:String,val amount:Int){
    val sku="makoos_coins_$amount"
}
val packs=listOf(CoinPack("برنزی",80),CoinPack("نقره‌ای",160),CoinPack("طلایی",240),
    CoinPack("الماسی",320),CoinPack("افسانه‌ای",640),CoinPack("جادویی",1000),CoinPack("ویژه",2000))

class MyketShop(private val activity:Activity,private val vm:GameEngineViewModel){
    private var helper:IabHelper?=null
    private val pending=activity.getSharedPreferences("makoos_orders",0)
    var prices by mutableStateOf<Map<String,String>>(emptyMap())
        private set
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf("خرید از مایکت هنوز فعال نیست")
        private set
    fun close(){
        val h=helper;helper=null
        runCatching{h?.dispose()}
    }
    private fun finish(text:String){busy=false;message=text}
    fun refresh(){
        if(busy || BuildConfig.MYKET_KEY.isBlank())return
        close()
        busy=true;message="اتصال به مایکت…";prices=emptyMap()
        runCatching{
            val h=IabHelper(activity,BuildConfig.MYKET_KEY)
            helper=h
            h.startSetup { result->
                if(helper!==h)return@startSetup
                if(!result.isSuccess)finish("ارتباط با مایکت برقرار نشد")
                else runCatching{
                    h.queryInventoryAsync(true,packs.map{it.sku}){status,inv->
                        if(helper!==h)return@queryInventoryAsync
                        if(!status.isSuccess || inv==null)finish("دریافت محصولات ناموفق بود")
                        else{
                            prices=packs.mapNotNull{p->inv.getSkuDetails(p.sku)?.price?.takeIf{it.isNotBlank()}?.let{p.sku to it}}.toMap()
                            settle(h,packs.mapNotNull{inv.getPurchase(it.sku)})
                        }
                    }
                }.onFailure{finish("دوباره تلاش کن")}
            }
        }.onFailure{finish("مایکت در دسترس نیست")}
    }
    fun buy(pack:CoinPack){
        val h=helper?:return
        if(busy || pack.sku !in prices || pack !in packs)return
        val nonce=pending.getString("pending:"+pack.sku,null)?: (vm.giftId+"-"+UUID.randomUUID().toString())
        if(!pending.edit().putString("pending:"+pack.sku,nonce).commit())return finish("فضای ذخیره‌سازی کافی نیست")
        busy=true;message="در انتظار پاسخ مایکت…"
        runCatching{
            h.launchPurchaseFlow(activity,pack.sku,{r,p->
                if(helper===h){
                    if(!r.isSuccess || p==null || p.sku!=pack.sku)finish("خرید کامل نشد • بررسی مجدد را بزن")
                    else settle(h,listOf(p))
                }
            },nonce)
        }.onFailure{finish("پرداخت باز نشد")}
    }
    // The SDK validates signed inventory and purchase responses. Persist credit
    // and the receipt in the same commit before acknowledging consumption.
    private fun settle(h:IabHelper,orders:List<Purchase>){
        val p=orders.firstOrNull()?:return finish(if(prices.isEmpty())"بسته‌ای در مایکت فعال نیست" else "پرداخت امن با مایکت")
        val pack=packs.find{it.sku==p.sku}?:return finish("محصول ناشناس")
        val key="pending:"+p.sku
        if(p.packageName!=activity.packageName || p.purchaseState!=0 || p.signature.isNullOrBlank() ||
            p.token.isNullOrBlank() || p.developerPayload.isNullOrBlank() || p.developerPayload!=pending.getString(key,null))
            return finish("رسید تأیید نشد • خرید را تکرار نکن")
        message="در حال تأیید رسید…"
        vm.verifyPurchase(pack,p.token,p.developerPayload){ok->
            if(helper!==h)return@verifyPurchase
            if(!ok)return@verifyPurchase finish("تأیید کامل نشد • خرید را تکرار نکن و بررسی مجدد را بزن")
            consume(h,p,key,orders)
        }
    }
    private fun consume(h:IabHelper,p:Purchase,key:String,orders:List<Purchase>){
        runCatching{
            h.consumeAsync(p){_,r->
                if(helper===h){
                    if(!r.isSuccess)finish("ثبت نهایی در مایکت باقی مانده • بررسی مجدد")
                    else{
                        pending.edit().remove(key).apply()
                        settle(h,orders.drop(1))
                    }
                }
            }
        }.onFailure{finish("بررسی مجدد را بزن")}
    }
}
