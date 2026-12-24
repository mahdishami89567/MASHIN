import com.example.engine.*
fun cityCheck() {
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
