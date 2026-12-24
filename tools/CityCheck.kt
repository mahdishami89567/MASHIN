import com.example.engine.*
fun cityCheck() {
    val scene=CityBuilder.buildCity()
    check(scene.worldHalfSize==560f)
    check(scene.signs.size>=250)
    check(Streets.guides.size==42)
    check(scene.signs.filter { it.isRoadSign }.all { it.texIndex in Streets.guides.indices })
    check(Districts.signals.size>=60)
    check(scene.minimapBuildings.size>=100)
    check(scene.roadsMesh.data.size>0 && scene.markingsMesh.data.size>0)
    check(scene.signs.all { it.x in -560f..560f && it.z in -560f..560f })
    println("City: "+scene.signs.size+" signs, "+Districts.signals.size+" signal heads, "+
        scene.minimapBuildings.size+" map footprints, "+scene.markingsMesh.data.size/33+" painted triangles")
}
