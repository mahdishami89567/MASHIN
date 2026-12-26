import com.example.engine.*
fun cityCheck() {
    for(v in listOf(2f,20f)){val p=Walker(0f,0f,0f,0);p.step(.016f,0f,-6f,0f,6f,0f,2f,4f,v);check(p.down>0 && p.dead==(v>10));p.step(4f,10f,0f,10f,0f,0f,2f,4f,0f);check((p.down>0)==p.dead)}
    Ahar.load(java.io.File("app/src/main/assets/ahar.txt").inputStream())
    check(Ahar.roads.size>7000 && Ahar.starts.size==8)
    for(p in Ahar.starts){val meshes=Ahar.tiles(p.x,p.z,120f).map{it.generate()};check(meshes.any{tile->tile[0].data.asList().chunked(11).any{v->kotlin.math.hypot(v[0]-p.x,v[2]-p.z)<60f && v[4]>.9f}})}
    val flow=AharTraffic();val ai=mutableListOf<TrafficCar>()
    for(p in Ahar.starts){ai.clear();repeat(140){flow.update(ai,p.x,p.z,10,.05f)};check(ai.size in 1..10 && ai.any{it.wheelTravel>2} && ai.all{it.x.isFinite()&&it.z.isFinite()})}
    for(p in Ahar.starts)check(Ahar.near(p.x,p.z).none{it.minX<p.x+2 && it.maxX>p.x-2 && it.minZ<p.z+2 && it.maxZ>p.z-2})
    println("Ahar: "+Ahar.roads.size+" segments, "+Ahar.starts.size+" arrival points")
    contactCheck()
    val scene=CityBuilder.buildCity()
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
