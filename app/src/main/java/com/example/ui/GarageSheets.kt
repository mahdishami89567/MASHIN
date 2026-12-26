package com.example.ui
import androidx.compose.runtime.collectAsState

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.GameEngineViewModel
import com.example.data.CarCatalog
import com.example.data.CarCustomization
import com.example.data.GameMode
import com.example.data.GarageSheet
import com.example.data.PaintFinish
import com.example.data.PlayerProfile
import com.example.data.RimStyle
import com.example.data.SpoilerType
import com.example.formatToman
import com.example.ui.theme.AmberGauge
import com.example.ui.theme.CrimsonRedline
import com.example.ui.theme.CyanNos
import com.example.ui.theme.ElevatedGunmetal
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassPanel
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun GarageSideSheetFrame(
    title: String,
    onClose: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = GlassPanel,
        border = BorderStroke(1.dp, GlassBorder),
        modifier = Modifier
            .widthIn(min = 290.dp, max = 365.dp)
            .fillMaxHeight(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(color = TextPrimary, fontWeight = FontWeight.Bold),
                )
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, contentDescription = "بستن", tint = TextSecondary)
                }
            }
            Spacer(Modifier.height(6.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content,
            )
        }
    }
}

@Composable
fun ModesSheet(vm: GameEngineViewModel, activeMode: GameMode) {
    GarageSideSheetFrame("انتخاب حالت بازی", onClose = { vm.openSheet(GarageSheet.NONE) }) {
        val drift=vm.settings.collectAsState().value.driftStyle
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Button(onClick={vm.renderer.arrival=0;vm.startDriving(GameMode.FREE_DRIVE)}){Text("تک‌نفره • اهر")}
            Button(onClick={vm.openSheet(GarageSheet.ONLINE_INFO)}){Text("چندنفره")}
        }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            ToggleChip("طبیعی",!drift){vm.updateSettings{it.copy(driftStyle=false)}}
            ToggleChip("دریفت",drift){vm.updateSettings{it.copy(driftStyle=true)}}
        }
        GameMode.entries.forEach { mode ->
            val selected = mode == activeMode
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (selected) CrimsonRedline.copy(alpha = 0.22f) else ElevatedGunmetal.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, if (selected) CrimsonRedline else GlassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { vm.selectMode(mode) },
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = mode.titleFa,
                            style = MaterialTheme.typography.titleMedium.copy(color = TextPrimary, fontWeight = FontWeight.Bold),
                        )
                        if (selected) {
                            Text("فعال", style = MaterialTheme.typography.labelMedium.copy(color = AmberGauge))
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(mode.descFa, style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Button(
            onClick = { vm.startDriving(activeMode) },
            colors = ButtonDefaults.buttonColors(containerColor = CrimsonRedline),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            Text("شروع ${activeMode.titleFa}", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun ShowroomSheet(vm: GameEngineViewModel, profile: PlayerProfile, previewCarId: String) {
    val previewSpec = CarCatalog.byId(previewCarId)
    val owned = previewCarId in profile.ownedCarIds
    val selected = profile.selectedCarId == previewCarId

    GarageSideSheetFrame("گاراژ و نمایشگاه", onClose = { vm.openSheet(GarageSheet.NONE) }) {
        var query by remember{mutableStateOf("")}
        var ownedOnly by remember{mutableStateOf(false)}
        Text(previewSpec.nameFa,color=AmberGauge,fontWeight=FontWeight.Bold)
        // Actions
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (owned) {
                Button(
                    onClick = { vm.selectOwnedCar(previewCarId) },
                    enabled = !selected,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldOk, contentColor = Color.Black),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Text(if (selected) "انتخاب شده" else "انتخاب خودرو", fontWeight = FontWeight.Bold)
                }
                if (profile.ownedCarIds.size > 1) {
                    OutlinedButton(
                        onClick = { vm.sellCar(previewCarId) },
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text("فروش", color = CrimsonRedline)
                    }
                }
            } else {
                Button(
                    onClick = { vm.buyCar(previewCarId) },
                    colors = ButtonDefaults.buttonColors(containerColor = AmberGauge, contentColor = Color.Black),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Text("خرید (${formatToman(previewSpec.priceToman)})", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { vm.startDriving(GameMode.FREE_DRIVE, testDriveCarId = previewCarId) },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("تست")
                }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            ToggleChip("همه خودروها",!ownedOnly){ownedOnly=false}
            ToggleChip("ماشین‌های من",ownedOnly){ownedOnly=true}
        }
        OutlinedTextField(value=query,onValueChange={query=it.take(28)},singleLine=true,
            label={Text("جستجوی خودرو")},modifier=Modifier.fillMaxWidth())
        fun clean(q:String)=q.map{it.digitToIntOrNull()?.digitToChar()?:it}.joinToString("").trim()
        val results=CarCatalog.cars.filter{(!ownedOnly || it.id in profile.ownedCarIds) &&
            clean(it.nameFa+" "+it.categoryFa+" "+it.id).contains(clean(query),true)}
        if(results.isEmpty())Text("خودرویی پیدا نشد",color=TextSecondary)
        results.forEach { car ->
            val isOwned = car.id in profile.ownedCarIds
            val isPrev = car.id == previewCarId
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isPrev) CrimsonRedline.copy(alpha = 0.24f) else ElevatedGunmetal.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, if (isPrev) CrimsonRedline else GlassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { vm.previewCar(car.id) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(car.nameFa, style = MaterialTheme.typography.titleMedium.copy(color = TextPrimary, fontWeight = FontWeight.SemiBold))
                        Text("${car.categoryFa} • ${car.baseHp.toInt()} اسب • ${car.topSpeedKmh.toInt()} km/h", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
                    }
                    Text(
                        text = when {
                            car.id == profile.selectedCarId -> "انتخاب‌شده"
                            isOwned -> "در گاراژ"
                            else -> "${formatToman(car.priceToman)}"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = when {
                                car.id == profile.selectedCarId -> EmeraldOk
                                isOwned -> CyanNos
                                else -> AmberGauge
                            },
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
        }

        // Spec bars for previewed car
        Spacer(Modifier.height(4.dp))
        Text("مشخصات ${previewSpec.nameFa}", style = MaterialTheme.typography.titleMedium.copy(color = AmberGauge, fontWeight = FontWeight.Bold))
        SpecProgressBar("قدرت موتور", "${previewSpec.baseHp.toInt()} اسب‌بخار", (previewSpec.baseHp / 500f).coerceIn(0.08f, 1f), CrimsonRedline)
        SpecProgressBar("حداکثر سرعت", "${previewSpec.topSpeedKmh.toInt()} km/h", (previewSpec.topSpeedKmh / 330f).coerceIn(0.1f, 1f), CyanNos)
        SpecProgressBar("شتاب ۰ تا ۱۰۰", "${previewSpec.zeroToHundredSec} ثانیه", (1f - previewSpec.zeroToHundredSec / 18f).coerceIn(0.1f, 1f), AmberGauge)
        SpecProgressBar("چسبندگی و هندلینگ", previewSpec.drivetrain.labelFa, (previewSpec.grip / 1.45f).coerceIn(0.1f, 1f), EmeraldOk)


    }
}

@Composable
fun CustomizeSheet(vm: GameEngineViewModel, cust: CarCustomization) {
    GarageSideSheetFrame("شخصی‌سازی خودرو", onClose = { vm.openSheet(GarageSheet.NONE) }) {
        Text("صدای موتور",color=AmberGauge)
        listOf("خودکار","دور آرام","مگان","آئودی R8").chunked(2).forEachIndexed{i,pair->
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                pair.forEachIndexed{j,name->
                    val n=i*2+j
                    ToggleChip(name,cust.soundStyle==n){vm.updateCustomization(cust.copy(soundStyle=n));vm.audioPlayer.preview()}
                }
            }
        }
        Text("زیر و بم • "+(cust.soundPitch*100).toInt()+"٪",color=Color.White)
        Slider(value=cust.soundPitch,valueRange=.7f..1.35f,onValueChange={vm.updateCustomization(cust.copy(soundPitch=it))},onValueChangeFinished={vm.audioPlayer.preview()})
        Text("بلندی • "+(cust.soundGain*100).toInt()+"٪",color=Color.White)
        Slider(value=cust.soundGain,valueRange=0f..1.5f,onValueChange={vm.updateCustomization(cust.copy(soundGain=it))},onValueChangeFinished={vm.audioPlayer.preview()})
        Button(onClick={vm.audioPlayer.preview()}){Text("شنیدن صدای موتور")}
        Text("باز کردن درها در گاراژ", style = MaterialTheme.typography.labelLarge.copy(color = AmberGauge))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToggleChip("درها", cust.doorsOpen) { vm.updateCustomization(cust.copy(doorsOpen = !cust.doorsOpen)) }
            ToggleChip("کاپوت", cust.hoodOpen) { vm.updateCustomization(cust.copy(hoodOpen = !cust.hoodOpen)) }
            ToggleChip("صندوق", cust.trunkOpen) { vm.updateCustomization(cust.copy(trunkOpen = !cust.trunkOpen)) }
        }

        var mixing by remember{mutableStateOf(false)}
        ToggleChip("ساخت رنگ دلخواه",mixing){mixing=!mixing}
        if(mixing){
            for((shift,title) in listOf(16 to "قرمز",8 to "سبز",0 to "آبی")){
                val component=(cust.bodyColorRgb shr shift) and 255
                Text("$title  $component",color=TextPrimary)
                Slider(value=component.toFloat(),valueRange=0f..255f,onValueChange={value->
                    vm.updateCustomization(cust.copy(bodyColorRgb=(cust.bodyColorRgb and (255 shl shift).inv()) or (value.toInt() shl shift)))
                })
            }
        }
        // Body Paint Presets
        Text("رنگ بدنه", style = MaterialTheme.typography.labelLarge.copy(color = TextPrimary))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CarCatalog.paintPresets.forEach { rgb ->
                ColorSwatch(rgb, cust.bodyColorRgb == rgb) {
                    vm.updateCustomization(cust.copy(bodyColorRgb = rgb))
                }
            }
        }

        // Paint Finish
        Text("نوع رنگ", style = MaterialTheme.typography.labelLarge.copy(color = TextPrimary))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PaintFinish.entries.forEach { f ->
                ToggleChip(f.titleFa, cust.paintFinish == f) {
                    vm.updateCustomization(cust.copy(paintFinish = f))
                }
            }
        }

        // Dual-tone roof
        Text("رنگ سقف (دوگانه)", style = MaterialTheme.typography.labelLarge.copy(color = TextPrimary))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ToggleChip("همرنگ بدنه", cust.roofColorRgb == null) { vm.updateCustomization(cust.copy(roofColorRgb = null)) }
            ColorSwatch(0x11151B, cust.roofColorRgb == 0x11151B) { vm.updateCustomization(cust.copy(roofColorRgb = 0x11151B)) }
            ColorSwatch(0xECEFF1, cust.roofColorRgb == 0xECEFF1) { vm.updateCustomization(cust.copy(roofColorRgb = 0xECEFF1)) }
            ColorSwatch(0xC62828, cust.roofColorRgb == 0xC62828) { vm.updateCustomization(cust.copy(roofColorRgb = 0xC62828)) }
        }

        // Window Tint
        Text("شیشه دودی: ${(cust.windowTint * 100).toInt()}%", style = MaterialTheme.typography.labelLarge.copy(color = TextPrimary))
        Slider(
            value = cust.windowTint,
            onValueChange = { vm.updateCustomization(cust.copy(windowTint = it)) },
            valueRange = 0f..0.9f,
            colors = SliderDefaults.colors(thumbColor = CrimsonRedline, activeTrackColor = CrimsonRedline),
        )

        // Spoiler
        Text("بال عقب", style = MaterialTheme.typography.labelLarge.copy(color = TextPrimary))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SpoilerType.entries.forEach { sp ->
                ToggleChip(sp.titleFa, cust.spoiler == sp) { vm.updateCustomization(cust.copy(spoiler = sp)) }
            }
        }

        // Rims & Rim/Caliper color
        Text("مدل رینگ", style = MaterialTheme.typography.labelLarge.copy(color = TextPrimary))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            RimStyle.entries.forEach { r ->
                ToggleChip(r.titleFa, cust.rimStyle == r) { vm.updateCustomization(cust.copy(rimStyle = r)) }
            }
        }
        Text("رنگ رینگ", style = MaterialTheme.typography.labelMedium.copy(color = TextSecondary))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CarCatalog.rimColorPresets.forEach { rgb ->
                ColorSwatch(rgb, cust.rimColorRgb == rgb) { vm.updateCustomization(cust.copy(rimColorRgb = rgb)) }
            }
        }

        // Stance: Front/Rear ride height & Camber
        Text("پنوماتیک چهار چرخ",color=AmberGauge)
        for(front in listOf(true,false))for(left in listOf(true,false)){
            val avg=if(front)cust.frontRideHeight else cust.rearRideHeight
            val bias=if(front)cust.frontBias else cust.rearBias
            val value=avg+if(left)bias else -bias
            Text((if(front)"جلو " else "عقب ")+(if(left)"چپ " else "راست ")+(value*100).toInt()+" سانت",color=TextPrimary)
            Slider(value=value.coerceIn(-0.08f,0.07f),valueRange=-0.08f..0.07f,onValueChange={v->
                val other=2f*avg-value
                val delta=(v-other)*(if(left)0.5f else -0.5f)
                vm.updateCustomization(if(front)cust.copy(frontRideHeight=(v+other)/2,frontBias=delta)
                    else cust.copy(rearRideHeight=(v+other)/2,rearBias=delta))
            })
        }
        ToggleChip("ارتفاع کارخانه",false){vm.updateCustomization(cust.copy(frontRideHeight=0f,rearRideHeight=0f,frontBias=0f,rearBias=0f))}
        ToggleChip("نور داخل کابین با رنگ نئون",cust.cabinGlow){vm.updateCustomization(cust.copy(cabinGlow=!cust.cabinGlow))}
        ToggleChip("چراغ یخی",cust.coolLamp){vm.updateCustomization(cust.copy(coolLamp=!cust.coolLamp))}
        ToggleChip("سر اگزوز دوتایی",cust.twin){vm.updateCustomization(cust.copy(twin=!cust.twin))}
        ToggleChip("تقویت باس صدای خودرو",cust.bass){vm.updateCustomization(cust.copy(bass=!cust.bass))}
        Text("رنگ کالیپر ترمز",color=TextPrimary)
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            CarCatalog.paintPresets.forEach{rgb->ColorSwatch(rgb,cust.caliperColorRgb==rgb){vm.updateCustomization(cust.copy(caliperColorRgb=rgb))}}
        }
        Text("پهنای لاستیک  "+(cust.tyreWidth*100).toInt()+"٪",color=TextPrimary)
        Slider(value=cust.tyreWidth,valueRange=.9f..1.2f,onValueChange={vm.updateCustomization(cust.copy(tyreWidth=it))})
        Text("قطر رینگ  "+(cust.rimScale*100).toInt()+"٪",color=TextPrimary)
        Slider(value=cust.rimScale,valueRange=1f..1.14f,onValueChange={vm.updateCustomization(cust.copy(rimScale=it))})
        Text("فاصله چرخ از بدنه  "+(cust.wheelOffset*1000).toInt()+" میلی‌متر",color=TextPrimary)
        Slider(value=cust.wheelOffset,valueRange=-.03f.. .06f,onValueChange={vm.updateCustomization(cust.copy(wheelOffset=it))})
        ToggleChip("بازنشانی ابعاد چرخ",false){vm.updateCustomization(cust.copy(wheelOffset=0f,tyreWidth=1f,rimScale=1f,camberDeg=0f))}
        Text("کمبر چرخ‌ها: ${cust.camberDeg.toInt()}°", style = MaterialTheme.typography.labelLarge.copy(color = TextPrimary))
        Slider(
            value = cust.camberDeg,
            onValueChange = { vm.updateCustomization(cust.copy(camberDeg = it)) },
            valueRange = 0f..9f,
        )

        // Underglow Neon
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("نئون زیر خودرو", style = MaterialTheme.typography.labelLarge.copy(color = TextPrimary))
            Switch(checked = cust.neonEnabled, onCheckedChange = { vm.updateCustomization(cust.copy(neonEnabled = it)) })
        }
        if (cust.neonEnabled) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CarCatalog.neonPresets.forEach { rgb ->
                    ColorSwatch(rgb, cust.neonColorRgb == rgb) { vm.updateCustomization(cust.copy(neonColorRgb = rgb)) }
                }
            }
        }

        // Virtual Iranian License Plate Editor
        Text("پلاک مجازی ایرانی", style = MaterialTheme.typography.labelLarge.copy(color = AmberGauge))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = cust.plateLeft,
                onValueChange = { vm.updateCustomization(cust.copy(plateLeft = it.take(2))) },
                label = { Text("۲ رقم") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = cust.plateMid,
                onValueChange = { vm.updateCustomization(cust.copy(plateMid = it.take(3))) },
                label = { Text("۳ رقم") },
                singleLine = true,
                modifier = Modifier.weight(1.2f),
            )
            OutlinedTextField(
                value = cust.plateCity,
                onValueChange = { vm.updateCustomization(cust.copy(plateCity = it.take(2))) },
                label = { Text("کد شهر") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CarCatalog.plateLetters.forEach { l ->
                ToggleChip(l, cust.plateLetter == l) { vm.updateCustomization(cust.copy(plateLetter = l)) }
            }
        }
    }
}

@Composable
fun ProfileSheet(vm: GameEngineViewModel, profile: PlayerProfile) {
    var nameInput by remember(profile.username) { mutableStateOf(profile.username) }
    GarageSideSheetFrame("پروفایل و رکوردها", onClose = { vm.openSheet(GarageSheet.NONE) }) {
        OutlinedTextField(
            value = nameInput,
            onValueChange = { nameInput = it },
            label = { Text("نام کاربری") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { vm.updateUsername(nameInput) },
            colors = ButtonDefaults.buttonColors(containerColor = CrimsonRedline),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Text("ذخیره نام")
        }
        val clipboard=androidx.compose.ui.platform.LocalClipboardManager.current
        OutlinedButton(onClick={clipboard.setText(androidx.compose.ui.text.AnnotatedString(vm.giftId))},
            modifier=Modifier.fillMaxWidth()){
            Text("کپی شناسه هدیه  "+vm.giftId)
        }
        Button(onClick={vm.checkGifts()},modifier=Modifier.fillMaxWidth()){Text("دریافت هدیه • "+profile.giftTotal+" سکه دریافت شده")}
        Text("هر سکه یک میلیون تومان به موجودی بازی اضافه می‌کند",color=TextSecondary)
        Text("پاداش مسافت • "+profile.totalDistanceKm.toInt()+" کیلومتر",color=AmberGauge)
        vm.milestones.chunked(2).forEach{pair->
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                pair.forEach{km->
                    val taken=profile.claimedKm>=km
                    OutlinedButton(modifier=Modifier.weight(1f),enabled=!taken && profile.totalDistanceKm>=km,onClick={vm.claimKm(km)}){
                        Text("$km کیلومتر\n"+if(taken)"دریافت شد" else "$km سکه")
                    }
                }
            }
        }
        Text("رکوردهای شخصی", style = MaterialTheme.typography.titleMedium.copy(color = AmberGauge, fontWeight = FontWeight.Bold))
        StatRow("سطح بازیکن", "${profile.level} (تجربه ${profile.xp}/۵۰۰)")
        StatRow("موجودی", "${formatToman(profile.cashToman)} تومان")
        StatRow("تعداد خودروها", "${profile.ownedCarIds.size} از ${CarCatalog.cars.size}")
        StatRow("مسافت کل", String.format("%.1f کیلومتر", profile.totalDistanceKm))
        StatRow("بهترین امتیاز دریفت", "${profile.bestDriftScore}")
        StatRow("بهترین امتیاز ترافیک", "${profile.bestTrafficScore}")
        StatRow("بهترین زمان چک‌پوینت", if (profile.bestTimeTrialSec > 0f) String.format("%.1f ثانیه", profile.bestTimeTrialSec) else "ثبت نشده")
    }
}

@Composable
fun ToggleChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) CrimsonRedline else ElevatedGunmetal,
        border = BorderStroke(1.dp, if (selected) CrimsonRedline else GlassBorder),
        modifier = Modifier
            .height(48.dp)
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = TextPrimary,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                ),
            )
        }
    }
}

@Composable
fun ColorSwatch(rgb: Int, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Color(0xFF000000 or rgb.toLong()))
                .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) AmberGauge else GlassBorder,
                    shape = CircleShape,
                ),
        )
    }
}

@Composable
private fun SpecProgressBar(label: String, valueText: String, fraction: Float, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium.copy(color = TextSecondary))
            Text(valueText, style = MaterialTheme.typography.labelMedium.copy(color = TextPrimary, fontWeight = FontWeight.SemiBold))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(ElevatedGunmetal),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0.05f, 1f))
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(color),
            )
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary))
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary, fontWeight = FontWeight.SemiBold))
    }
}
