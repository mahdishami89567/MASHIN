import com.example.engine.*
fun cityCheck() {
    for(v in listOf(2f,20f)){val p=Walker(0f,0f,0f,0);p.step(.016f,0f,-6f,0f,6f,0f,2f,4f,v);check(p.down>0 && p.dead==(v>10));p.step(4f,10f,0f,10f,0f,0f,2f,4f,0f);check((p.down>0)==p.dead)}
    val stock=com.example.data.CarCatalog.cars
    check(stock.size==20 && stock.none{it.id in setOf("super_azar","suv_alborz")})
    val start=com.example.data.PlayerProfile()
    check(start.selectedCarId=="peykan_classic" && start.selectedCarId in start.ownedCarIds)
    check(stock.count{it.priceToman<=80_000_000L && (it.id !in start.ownedCarIds || it.id==start.selectedCarId)}>=5)
    check(start.ownedCarIds.containsAll(listOf("peugeot_405","peugeot_206","peugeot_pars","samand")))
    check(com.example.data.TuningLevels().costOf("engine")==3000000L)
    check(Iran.nearAhar(Iran.towns.last().x,Iran.towns.last().z))
    contactCheck()
    val scene=CityBuilder.buildCity()
    poleCheck(scene.colliders)
    check(Iran.towns.drop(1).all { t -> Iran.segments.any { it.a==t || it.b==t } })
    check(scene.colliders.none { it.minX<=40f && it.maxX>=40f && it.minZ < -75f && it.maxZ > -103f })
    check(scene.worldHalfSize==9200f)
    check(scene.signs.size>=250)
    check(Streets.guides.size==43+Iran.towns.size)
    check(scene.signs.filter { it.isRoadSign }.all { it.texIndex in Streets.guides.indices })
    check(Districts.signals.size>=60)
    check(scene.minimapBuildings.size>=100)
    check(scene.roadsMesh.data.size>0 && scene.markingsMesh.data.size>0)
    check(scene.signs.all { it.x in -9200f..9200f && it.z in -9200f..9200f })
    println("City: "+scene.signs.size+" signs, "+Districts.signals.size+" signal heads, "+
        scene.minimapBuildings.size+" map footprints, "+scene.markingsMesh.data.size/33+" painted triangles")
}

fun contactCheck(){
    val settings=com.example.data.GameSettings()
    for(spec in com.example.data.CarCatalog.cars){
        val p=VehiclePhysics(spec,com.example.data.TuningLevels())
        val car=TrafficCar(0f,-40f,0f,0f,0f,0,4.4f,1.8f,false,false,1f,0f)
        fun advance()=p.step(.05f,com.example.data.ControlInput(),settings,emptyList(),CylinderCollider(0f,0f,10f),9200f)
        p.opponents=listOf(car)
        p.resetToRoad(0f,-46f,0f);p.vz=88f
        advance()
        check(p.z<=car.z-(spec.length+car.length)*.5f+.01f && p.crashedThisFrame)
        p.resetToRoad(0f,-46f,0f);p.vz=88f
        p.opponents=emptyList();p.obstacles=listOf(car);car.yawRad=1.5707964f
        advance()
        check(p.z<=car.z-(spec.length+car.width)*.5f+.01f && p.crashedThisFrame)
        p.resetToRoad(0f,-40f,0f)
        check(p.hitCar(car,settings))
        check(!p.hitCar(car,settings))
        p.obstacles=emptyList()
        p.resetToRoad(0f,Routes.passZ(0f)+9f,0f);p.vz=80f
        advance()
        check(p.z<Routes.passZ(0f)+12f)
        p.resetToRoad(350f,0f,0f);p.y=7.2f
        car.x=350f;car.z=0f;car.axisX=true
        check(!p.hitCar(car,settings))
    }
    println("PASS head-on, crossing, coincident body, mountain and bridge contacts for every vehicle")
}

private fun poleCheck(boxes:List<AabbCollider>) {
    fun base(x:Float,z:Float,r:Float) = boxes.first { b ->
        kotlin.math.abs(b.minX-(x-r))<.001f && kotlin.math.abs(b.maxX-(x+r))<.001f &&
        kotlin.math.abs(b.minZ-(z-r))<.001f && kotlin.math.abs(b.maxZ-(z+r))<.001f
    }
    Districts.signals.forEach { base(it.x,it.z,.21f) }
    base(-136f,-285f,.16f)
    val x=CityBuilder.ROAD_HALF_W+1.2f
    val z=55f
    val lamp=base(x,z,.16f)
    check(boxes.count { kotlin.math.abs(it.maxX-it.minX-.26f)<.001f }>400)
    for (spec in com.example.data.CarCatalog.cars) {
        val car=VehiclePhysics(spec,com.example.data.TuningLevels())
        fun run(offset:Float,speed:Float) {
            car.resetToRoad(x+offset,z-spec.length*.5f-.55f,0f)
            car.vz=speed
            car.step(.05f,com.example.data.ControlInput(),com.example.data.GameSettings(),
                listOf(lamp),CylinderCollider(0f,0f,10f),9200f)
        }
        for(speed in listOf(16f,88f)){
            run(0f,speed)
            check(car.crashedThisFrame && car.z+spec.length*.5f<=lamp.minZ+.01f) { "Lamp contact: "+spec.id }
        }
        run(spec.width*.5f+.25f,88f)
        check(!car.crashedThisFrame && car.z+spec.length*.5f>z) { "Side clearance: "+spec.id }
    }
    println("Lamp contacts and clearance passed for all 20 cars")
}
