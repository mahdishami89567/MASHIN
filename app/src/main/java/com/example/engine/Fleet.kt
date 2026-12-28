package com.example.engine

import android.content.res.AssetManager
import com.example.data.CarSpec
import java.nio.*
import org.json.JSONObject

// Only reads the bundled, interleaved glTF layout emitted by tools/pack.py.
class Fleet(private val assets:AssetManager){
    companion object {
        val externalBodies=setOf("drift_coupe_rwd","r8_track","pars_turbo","peugeot_pars","peugeot_405","peugeot_206","peykan_classic","dena_plus_turbo","samand","samand_soren","r8_v10","gallardo","atlas_4x4","paykan_deluxe","nissan_blue","tara_v4","peugeot_207","quick","tiba","shahin")
    }
    fun load(spec:CarSpec):CarModel{
        val bytes=try{assets.open("fleet/${spec.id}.glb").use{it.readBytes()}}
            catch(e:java.io.FileNotFoundException){return CarMeshBuilder.buildCar(spec)}
        val buf=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        require(buf.int==0x46546c67 && buf.int==2 && buf.int==bytes.size)
        val n=buf.int
        require(buf.int==0x4e4f534a)
        val doc=JSONObject(String(bytes,20,n,Charsets.UTF_8))
        buf.position(20+n)
        require(buf.int==bytes.size-28-n && buf.int==0x004e4942)
        val views=doc.getJSONArray("bufferViews")
        val meshes=doc.getJSONArray("meshes")
        val piv=doc.getJSONObject("extras")
        val byName=(0 until meshes.length()).associateBy{meshes.getJSONObject(it).getString("name")}
        fun mesh(name:String):GpuMesh{
            val view=views.getJSONObject(byName.getValue(name))
            val array=FloatArray(view.getInt("byteLength")/4)
            buf.position(28+n+view.getInt("byteOffset"))
            buf.asFloatBuffer().get(array)
            return GpuMesh(array)
        }
        return CarModel(spec,
            bodyMesh = mesh("bodyMesh"),
            roofMesh = mesh("roofMesh"),
            hoodMesh = mesh("hoodMesh"),
            trunkMesh = mesh("trunkMesh"),
            leftDoorMesh = mesh("leftDoorMesh"),
            rightDoorMesh = mesh("rightDoorMesh"),
            glassMesh = mesh("glassMesh"),
            trimMesh = mesh("trimMesh"),
            interiorMesh = mesh("interiorMesh"),
            steeringWheelMesh = mesh("steeringWheelMesh"),
            headlightsMesh = mesh("headlightsMesh"),
            taillightsMesh = mesh("taillightsMesh"),
            brakeLightsMesh = mesh("brakeLightsMesh"),
            reverseLightsMesh = mesh("reverseLightsMesh"),
            leftSignalMesh = mesh("leftSignalMesh"),
            rightSignalMesh = mesh("rightSignalMesh"),
            wiperMesh = mesh("wiperMesh"),
            spoilerLipMesh = mesh("spoilerLipMesh"),
            spoilerGtMesh = mesh("spoilerGtMesh"),
            plateFrontMesh = mesh("plateFrontMesh"),
            plateRearMesh = mesh("plateRearMesh"),
            tireMesh = mesh("tireMesh"),
            rimSteelMesh = mesh("rimSteelMesh"),
            rimFiveSpokeMesh = mesh("rimFiveSpokeMesh"),
            rimMultiSpokeMesh = mesh("rimMultiSpokeMesh"),
            rimDeepDishMesh = mesh("rimDeepDishMesh"),
            caliperMesh = mesh("caliperMesh"),
            shadowQuad = mesh("shadowQuad"),
            neonQuad = mesh("neonQuad"),
            hoodPivotY = piv.getDouble("hoodPivotY").toFloat(),
            hoodPivotZ = piv.getDouble("hoodPivotZ").toFloat(),
            trunkPivotY = piv.getDouble("trunkPivotY").toFloat(),
            trunkPivotZ = piv.getDouble("trunkPivotZ").toFloat(),
            doorPivotX = piv.getDouble("doorPivotX").toFloat(),
            doorPivotY = piv.getDouble("doorPivotY").toFloat(),
            doorPivotZ = piv.getDouble("doorPivotZ").toFloat(),
            steerPivotX = piv.getDouble("steerPivotX").toFloat(),
            steerPivotY = piv.getDouble("steerPivotY").toFloat(),
            steerPivotZ = piv.getDouble("steerPivotZ").toFloat(),
            wiperPivotY = piv.getDouble("wiperPivotY").toFloat(),
            wiperPivotZ = piv.getDouble("wiperPivotZ").toFloat(),
            exhaustX = piv.getDouble("exhaustX").toFloat(),
            exhaustY = piv.getDouble("exhaustY").toFloat(),
            exhaustZ = piv.getDouble("exhaustZ").toFloat(),
        )
    }
}
