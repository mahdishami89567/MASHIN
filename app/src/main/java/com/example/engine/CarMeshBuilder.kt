package com.example.engine

import com.example.data.CarBodyStyle
import com.example.data.CarSpec
import com.example.data.RimStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.abs
import kotlin.math.max

class CarModel(
    val spec: CarSpec,
    val bodyMesh: GpuMesh,
    val roofMesh: GpuMesh,
    val hoodMesh: GpuMesh,
    val trunkMesh: GpuMesh,
    val leftDoorMesh: GpuMesh,
    val rightDoorMesh: GpuMesh,
    val glassMesh: GpuMesh,
    val trimMesh: GpuMesh,
    val interiorMesh: GpuMesh,
    val steeringWheelMesh: GpuMesh,
    val headlightsMesh: GpuMesh,
    val taillightsMesh: GpuMesh,
    val brakeLightsMesh: GpuMesh,
    val reverseLightsMesh: GpuMesh,
    val leftSignalMesh: GpuMesh,
    val rightSignalMesh: GpuMesh,
    val wiperMesh: GpuMesh,
    val spoilerLipMesh: GpuMesh,
    val spoilerGtMesh: GpuMesh,
    val plateFrontMesh: GpuMesh,
    val plateRearMesh: GpuMesh,
    val tireMesh: GpuMesh,
    val rimSteelMesh: GpuMesh,
    val rimFiveSpokeMesh: GpuMesh,
    val rimMultiSpokeMesh: GpuMesh,
    val rimDeepDishMesh: GpuMesh,
    val caliperMesh: GpuMesh,
    val shadowQuad: GpuMesh,
    val neonQuad: GpuMesh,
    // Pivot positions in car local space (relative to chassis base)
    val hoodPivotY: Float,
    val hoodPivotZ: Float,
    val trunkPivotY: Float,
    val trunkPivotZ: Float,
    val doorPivotX: Float,
    val doorPivotY: Float,
    val doorPivotZ: Float,
    val steerPivotX: Float,
    val steerPivotY: Float,
    val steerPivotZ: Float,
    val wiperPivotY: Float,
    val wiperPivotZ: Float,
    val exhaustX: Float,
    val exhaustY: Float,
    val exhaustZ: Float,
) {
    fun rimMeshFor(style: RimStyle): GpuMesh = when (style) {
        RimStyle.STEEL -> rimSteelMesh
        RimStyle.FIVE_SPOKE -> rimFiveSpokeMesh
        RimStyle.MULTI_SPOKE -> rimMultiSpokeMesh
        RimStyle.DEEP_DISH -> rimDeepDishMesh
    }

    fun dispose() {
        listOf(
            bodyMesh, roofMesh, hoodMesh, trunkMesh, leftDoorMesh, rightDoorMesh,
            glassMesh, trimMesh, interiorMesh, steeringWheelMesh, headlightsMesh,
            taillightsMesh, brakeLightsMesh, reverseLightsMesh, leftSignalMesh,
            rightSignalMesh, wiperMesh, spoilerLipMesh, spoilerGtMesh, plateFrontMesh,
            plateRearMesh, tireMesh, rimSteelMesh, rimFiveSpokeMesh, rimMultiSpokeMesh,
            rimDeepDishMesh, caliperMesh, shadowQuad, neonQuad,
        ).forEach { it.dispose() }
    }
}

object CarMeshBuilder {
    fun buildCar(spec: CarSpec): CarModel {
        val L = spec.length
        val W = spec.width
        val H = spec.height
        val hw = W * 0.5f
        val hl = L * 0.5f
        val wb = spec.wheelBase
        val wr = spec.wheelRadius
        val ww = spec.wheelWidth

        // Local vertical layout: y = 0 is bottom of lower chassis/sill
        val bodyH = when (spec.bodyStyle) {
            CarBodyStyle.SUV_OFFROAD -> H * 0.49f
            CarBodyStyle.PICKUP -> H * 0.455f
            else -> H * when(spec.id){
                "samand" -> 0.493f
                "pride_131","pride_111","peykan_classic"->0.46f
                "shahin","tara_v4","dena_plus_turbo","quick"->0.51f
                else->0.485f
            }
        }
        val cabinH = when (spec.bodyStyle) {
            CarBodyStyle.SUV_OFFROAD -> H * 0.43f
            CarBodyStyle.PICKUP -> H * 0.44f
            else -> H * 0.42f
        }
        val beltY = bodyH
        val roofY = H - spec.clearance - 0.01f
        val modern = spec.id in setOf("dena_plus_turbo","shahin","tara_v4","peugeot_207","quick","super_azar")
        val classic = spec.bodyStyle == CarBodyStyle.CLASSIC_SEDAN || spec.bodyStyle == CarBodyStyle.PICKUP
        val grille = when(spec.id){
            "peugeot_206" -> 0.28f
            "peugeot_207" -> 0.35f
            "pride_111","pride_131" -> 0.39f
            "shahin","dena_plus_turbo" -> 0.51f
            "tiba" -> 0.32f
            else -> 0.45f
        }

        // Longitudinal profile zones (car faces +Z)
        val (hoodStartZ, windBottomZ, windTopZ, roofBackZ, rearGlassBottomZ) = when(spec.id){
            "pride_131"-> floatArrayOf(hl*.965f,hl*.38f,hl*.135f,-hl*.40f,-hl*.64f)
            "pride_111"-> floatArrayOf(hl*.965f,hl*.41f,hl*.116f,-hl*.75f,-hl*.925f)
            "tara_v4"-> floatArrayOf(hl*.97f,hl*.465f,hl*.074f,-hl*.42f,-hl*.74f)
            "shahin"-> floatArrayOf(hl*.96f,hl*.44f,hl*.05f,-hl*.38f,-hl*.73f)
            "tiba"-> floatArrayOf(hl*.958f,hl*.432f,hl*.085f,-hl*.36f,-hl*.676f)
            "quick"-> floatArrayOf(hl*.96f,hl*.44f,hl*.093f,-hl*.655f,-hl*.913f)
            "peugeot_207"-> floatArrayOf(hl*.94f,hl*.53f,hl*.025f,-hl*.65f,-hl*.914f)
            else -> when (spec.bodyStyle) {
            CarBodyStyle.HATCHBACK -> floatArrayOf(hl * 0.96f, hl * 0.47f, hl * 0.055f, -hl * 0.72f, -hl * 0.92f)
            CarBodyStyle.PICKUP -> floatArrayOf(hl * 0.95f, hl * 0.38f, hl * 0.14f, -hl * 0.08f, -hl * 0.12f)
            CarBodyStyle.SUV_OFFROAD -> floatArrayOf(hl * 0.95f, hl * 0.38f, hl * 0.14f, -hl * 0.78f, -hl * 0.93f)
            CarBodyStyle.CLASSIC_SEDAN -> floatArrayOf(hl * 0.97f, hl * 0.34f, hl * 0.12f, -hl * 0.32f, -hl * 0.54f)
            CarBodyStyle.SPORT_SEDAN -> floatArrayOf(hl * 0.98f, hl * 0.435f, hl * 0.06f, -hl * 0.34f, -hl * 0.64f)
            CarBodyStyle.MID_SEDAN -> floatArrayOf(hl*0.977f,hl*0.43f,hl*0.078f,-hl*0.39f,-hl*0.692f)
            else -> floatArrayOf(hl * 0.96f, hl * 0.425f, hl * 0.105f, -hl * 0.36f, -hl * 0.62f)
        }

        }
        val body = MeshBuilder()
        val roof = MeshBuilder()
        val hood = MeshBuilder()
        val trunk = MeshBuilder()
        val leftDoor = MeshBuilder()
        val rightDoor = MeshBuilder()
        val glass = MeshBuilder()
        val trim = MeshBuilder()
        val interior = MeshBuilder()
        val steerWheel = MeshBuilder()
        val headlights = MeshBuilder()
        val taillights = MeshBuilder()
        val brakeLights = MeshBuilder()
        val reverseLights = MeshBuilder()
        val leftSig = MeshBuilder()
        val rightSig = MeshBuilder()
        val wiper = MeshBuilder()
        val spoilerLip = MeshBuilder()
        val spoilerGt = MeshBuilder()
        val plateFront = MeshBuilder()
        val plateRear = MeshBuilder()

        // Contoured body with open wheel wells, varying shoulders and rounded bumpers.
        sculptBody(body, spec, beltY, rearGlassBottomZ, windBottomZ)
        body.smoothPanel()
        // Pickup open cargo bed walls & floor
        if (spec.bodyStyle == CarBodyStyle.PICKUP) {
            val bedStart = -hl * 0.14f
            val bedEnd = -hl * 0.96f
            val bedMid = (bedStart + bedEnd) * 0.5f
            val bedLen = bedStart - bedEnd
            body.box(hw * 0.89f, beltY + 0.12f, bedMid, 0.11f, 0.28f, bedLen, 0.96f, 0.96f, 0.96f)
            body.box(-hw * 0.89f, beltY + 0.12f, bedMid, 0.11f, 0.28f, bedLen, 0.96f, 0.96f, 0.96f)
            body.box(0f, beltY + 0.12f, bedEnd + 0.06f, hw * 1.84f, 0.28f, 0.11f, 0.92f, 0.92f, 0.92f)
            trim.box(0f, beltY + 0.02f, bedMid, hw * 1.66f, 0.06f, bedLen - 0.10f, 0.16f, 0.17f, 0.19f)
            // Nissan-blue style side bed rail bars
            trim.cylinderZ(hw * 0.90f, beltY + 0.34f, bedEnd + 0.12f, bedStart - 0.05f, 0.022f, 8, 0.80f, 0.82f, 0.86f)
            trim.cylinderZ(-hw * 0.90f, beltY + 0.34f, bedEnd + 0.12f, bedStart - 0.05f, 0.022f, 8, 0.80f, 0.82f, 0.86f)
        }

        // Front & Rear bumpers + Side skirts + Grille + Diffuser
        // Wrap the bumper around each corner, with a recessed rub strip and a rolled lower lip.
        for(end in listOf(-1f,1f)){
            val profile=listOf(0.025f to -0.002f,0.055f to 0.032f,0.136f to 0.051f,
                0.156f to 0.044f,0.19f to 0.046f,0.235f to 0.025f,0.255f to -0.024f)
            fun depth(u:Float,d:Float):Float{
                val edge=((abs(u)-0.76f)/0.24f).coerceIn(0f,1f)
                return end*(hl+d-0.018f*u*u-0.215f*edge*edge)
            }
            for(i in -24 until 24)for(j in 0 until profile.lastIndex){
                val a=i/24f;val b=(i+1)/24f
                val (y,d)=profile[j];val (h,e)=profile[j+1]
                val panel=if(!classic && j!=3 && j!=2) body else trim
                val tone=if(panel===body)1f else if(j==2 || j==0)0.055f else 0.145f
                panel.quadDoubleSided(hw*a,y,depth(a,d),hw*b,y,depth(b,d),
                    hw*b,h,depth(b,e),hw*a,h,depth(a,e),tone,tone,tone)
            }
        }
        trim.box(0f,0.11f,hl+0.052f,W*0.47f,0.085f,0.015f,0.035f,0.04f,0.045f)
        for(side in listOf(-1f,1f)){
            trim.box(hw*side*0.66f,0.122f,hl+0.045f,0.17f,0.071f,0.021f,0.045f,0.05f,0.06f)
            trim.box(hw*side*0.66f,0.122f,hl+0.057f,0.138f,0.045f,0.012f,0.67f,0.69f,0.7f)
        }
        trim.box(hw * 0.97f, 0.05f, 0f, 0.08f, 0.06f, wb * 0.82f, 0.10f, 0.11f, 0.13f)
        trim.box(-hw * 0.97f, 0.05f, 0f, 0.08f, 0.06f, wb * 0.82f, 0.10f, 0.11f, 0.13f)
        // Front radiator grille with horizontal slats
        trim.box(0f, beltY * 0.56f, hl * 0.985f, W * grille, beltY * (if(modern) 0.43f else 0.32f), 0.06f, 0.07f, 0.08f, 0.09f)
        trim.box(0f, beltY * 0.62f, hl * 1.00f, W * (grille-0.02f), 0.014f, 0.04f, 0.78f, 0.80f, 0.84f)
        trim.box(0f, beltY * 0.50f, hl * 1.00f, W * (grille-0.02f), 0.014f, 0.04f, 0.78f, 0.80f, 0.84f)
        for(i in 0..4)trim.box(0f,beltY*(0.47f+i*0.056f),hl+0.021f,W*(grille-0.035f),0.009f,0.01f,0.34f,0.36f,0.40f)
        trim.box(0f,beltY*0.59f,hl+0.035f,0.09f,0.069f,0.016f,0.86f,0.88f,0.91f)
        trim.box(0f,beltY*0.59f,hl+0.046f,0.058f,0.038f,0.009f,0.12f,0.16f,0.18f)
        // Rear diffuser & exhaust tip(s)
        val exhaustX = -hw * 0.58f
        val exhaustY = 0.08f
        val exhaustZ = -hl * 1.04f
        trim.box(0f, 0.06f, -hl * 1.01f, W * 0.56f, 0.10f, 0.08f, 0.07f, 0.07f, 0.09f)
        trim.cylinderZ(exhaustX, exhaustY, -hl * 0.96f, -hl * 1.08f, 0.042f, 10, 0.72f, 0.74f, 0.78f)
        if (spec.bodyStyle == CarBodyStyle.SPORT_SEDAN || spec.bodyStyle == CarBodyStyle.SUV_OFFROAD) {
            trim.cylinderZ(-exhaustX, exhaustY, -hl * 0.96f, -hl * 1.08f, 0.042f, 10, 0.72f, 0.74f, 0.78f)
        }
        // Dark underbody floor pan & wheel wells so you never see through the car
        trim.box(0f, 0.01f, 0f, W * 0.86f, 0.04f, L * 0.90f, 0.05f, 0.06f, 0.07f)

        // 2) Hinged Hood panel (pivot at windBottomZ so hood tilts open upward from front)
        val hoodPivotY = beltY + 0.02f
        val hoodPivotZ = windBottomZ
        val hoodLen = hoodStartZ - windBottomZ
        // Crown and two swage lines following the taper of the nose.
        fun skin(panel:MeshBuilder,length:Float,drop:Float){
            fun width(t:Float)=hw*(0.88f-0.112f*t*t)
            fun rise(u:Float,t:Float):Float {
                val ridge=(1f-abs(abs(u)-0.66f)*7f).coerceAtLeast(0f)
                return 0.022f-0.03f*u*u+ridge*0.012f-drop*t*t
            }
            for(i in -9 until 9)for(j in 0..5){
                val a=i/9f;val b=(i+1)/9f
                val f=j/6f;val g=(j+1)/6f
                val t=if(length>0)g else f
                val v=if(length>0)f else g
                panel.quadDoubleSided(a*width(t),rise(a,t),length*t,b*width(t),rise(b,t),length*t,
                    b*width(v),rise(b,v),length*v,a*width(v),rise(a,v),length*v,1f,1f,1f)
            }
        }
        skin(hood,hoodLen,if(classic)0.019f else 0.052f)

        // 3) Hinged Trunk lid (for sedans) or tailgate/hatch
        val trunkPivotY = beltY + 0.02f
        val trunkPivotZ = rearGlassBottomZ
        val trunkLen = (rearGlassBottomZ - (-hl * 0.94f)).coerceAtLeast(0.20f)
        if (spec.bodyStyle != CarBodyStyle.PICKUP && spec.bodyStyle != CarBodyStyle.HATCHBACK && spec.bodyStyle != CarBodyStyle.SUV_OFFROAD) {
            skin(trunk,-trunkLen,0.03f)
        } else {
            // Small rear cap lip for hatchback/SUV/pickup
            trunk.box(0f, 0f, -0.08f, W * 0.76f, 0.05f, 0.16f, 0.95f, 0.95f, 0.95f)
        }

        hood.smoothPanel()
        trunk.smoothPanel()
        // 4) Hinged Left & Right Doors (pivot at front A-pillar edge so they swing outward)
        val doorPivotX = hw * 0.95f
        val doorPivotY = beltY * 0.5f
        val doorPivotZ = windBottomZ - 0.06f
        val doorLen = (windBottomZ - (roofBackZ.coerceAtLeast(-hl * 0.28f))).coerceIn(0.85f, 1.35f)
        // Left door (+X)
        leftDoor.box(0.012f, 0f, -doorLen * 0.5f, 0.025f, beltY * 0.67f, doorLen, 1f, 1f, 1f)
        leftDoor.box(0.045f, beltY * 0.25f, -doorLen * 0.72f, 0.03f, 0.04f, 0.16f, 0.15f, 0.16f, 0.18f) // handle
        // Left side mirror

        // Right door (-X)
        rightDoor.box(-0.012f, 0f, -doorLen * 0.5f, 0.025f, beltY * 0.67f, doorLen, 1f, 1f, 1f)
        rightDoor.box(-0.045f, beltY * 0.25f, -doorLen * 0.72f, 0.03f, 0.04f, 0.16f, 0.15f, 0.16f, 0.18f)
        for(side in listOf(-1f,1f)){
            val door=if(side>0f)leftDoor else rightDoor
            val my=beltY*0.56f
            door.box(side*0.045f,my-0.035f,-0.16f,0.125f,0.034f,0.068f,0.11f,0.12f,0.13f)
            for(i in 0 until 24){
                val a=i*PI.toFloat()/12;val b=(i+1)*PI.toFloat()/12
                val x=side*0.138f
                val w=if(classic)0.087f else 0.104f
                val h=if(spec.bodyStyle==CarBodyStyle.HATCHBACK)0.049f else 0.055f
                door.quadDoubleSided(x+cos(a)*w,my+sin(a)*h,-0.206f,x+cos(b)*w,my+sin(b)*h,-0.206f,
                    x+cos(b)*w*0.9f,my+sin(b)*h*0.9f,-0.127f,x+cos(a)*w*0.9f,my+sin(a)*h*0.9f,-0.127f)
                door.tri(x,my,-0.208f,x+cos(b)*w,my+sin(b)*h,-0.208f,x+cos(a)*w,my+sin(a)*h,-0.208f,0.42f,0.49f,0.55f)
                door.tri(x,my,-0.086f,x+cos(a)*w*0.9f,my+sin(a)*h*0.9f,-0.127f,x+cos(b)*w*0.9f,my+sin(b)*h*0.9f,-0.127f)
            }
        }

        // Cross sections follow belt, window seals, roof rail, crown and the opposite rail.
        // The same edges are shared by the windscreen and side panels.
        val hatch=spec.bodyStyle==CarBodyStyle.HATCHBACK
        val railWidth=when(spec.id){
            "samand"->0.764f
            "peugeot_405"->0.786f
            "peugeot_pars"->0.773f
            "pride_131"->0.804f
            "pride_111"->0.783f
            "tiba"->0.728f
            "shahin"->0.718f
            "quick"->0.748f
            "tara_v4"->0.757f
            "dena_plus_turbo"->0.77f
            "peugeot_207"->0.734f
            else->if(classic)0.798f else if(hatch)0.719f else 0.746f
        }
        val frontSlope=windBottomZ-windTopZ
        val backSlope=roofBackZ-rearGlassBottomZ
        val rise=roofY-beltY-0.036f
        val split=doorPivotZ-doorLen
        data class Point(val x:Float,val y:Float,val z:Float)
        fun surface(m:MeshBuilder,a:Point,b:Point,c:Point,d:Point,tone:Float=1f){
            m.quadDoubleSided(a.x,a.y,a.z,b.x,b.y,b.z,c.x,c.y,c.z,d.x,d.y,d.z,tone,tone,tone)
        }
        fun rail(z:Float,u:Float):Point{
            val f=((z-windTopZ)/frontSlope).coerceIn(0f,1f)
            val r=((roofBackZ-z)/backSlope).coerceIn(0f,1f)
            val t=((z-roofBackZ)/(windTopZ-roofBackZ)).coerceIn(0f,1f)
            val arch=sin(t*PI.toFloat())
            val w=f+r
            val dip=if(classic)w else w*(0.72f+0.28f*w)
            val width=railWidth+(0.893f-railWidth)*w+arch*0.018f
            val y=beltY+0.026f+(1f-dip)*(rise-(if(classic)0.025f else 0.065f)*(1f-arch)
                -0.058f*u*u-0.022f*u*u*u*u)
            return Point(hw*width*u,y,z+0.042f*(f-r)*(1f-u*u))
        }
        val rings=mutableListOf<Float>()
        fun zone(a:Float,b:Float,n:Int){ for(i in 0 until n)rings.add(a+(b-a)*i/n) }
        zone(rearGlassBottomZ,roofBackZ,12)
        zone(roofBackZ,windTopZ,12)
        zone(windTopZ,windBottomZ,14)
        rings.add(windBottomZ)
        for(i in 0 until rings.lastIndex){
            val z=rings[i];val next=rings[i+1]
            val mid=(z+next)*0.5f
            val front=mid>windTopZ
            val rear=mid<roofBackZ
            for(j in -12 until 12){
                val a=j/12f;val b=(j+1)/12f
                val edge=j==-12 || j==11
                val m=when{
                    !front && !rear -> roof
                    edge -> body
                    i==0 || i==rings.lastIndex-1 -> trim
                    else -> glass
                }
                surface(m,rail(z,a),rail(next,a),rail(next,b),rail(z,b),if(m===trim)0.07f else 1f)
            }
            for(side in listOf(-1f,1f)){
                fun window(k:Float,h:Float):Point{
                    val top=rail(k,side)
                    val base=hw*0.893f*side
                    return Point(base+(top.x-base)*h+side*0.018f*h*(1f-h),beltY+0.014f+(top.y-beltY-0.014f)*h,k)
                }
                val post=abs(mid-split)<0.05f && spec.bodyStyle!=CarBodyStyle.PICKUP
                val cPillar=mid<roofBackZ-backSlope*(if(hatch)0.31f else 0.23f)
                val bands=floatArrayOf(0f,0.048f,0.46f,0.88f,0.949f,1f)
                for(j in 0 until bands.lastIndex){
                    val l=bands[j];val h=bands[j+1]
                    val m=when{
                        cPillar || j==4 || (rear && j==3) -> body
                        post || j==0 || j==3 -> trim
                        else -> glass
                    }
                    surface(m,window(z,l),window(z,h),window(next,h),window(next,l),if(m===trim)0.065f else 1f)
                }
            }
        }
        roof.smoothPanel()
        glass.smoothPanel()
        for(side in listOf(-1f,1f)){
            trim.box(side*hw*0.888f,beltY+0.016f,(windBottomZ+rearGlassBottomZ)/2,
                0.022f,0.022f,windBottomZ-rearGlassBottomZ,0.24f,0.26f,0.28f)
            if(!modern)trim.box(side*hw*1.005f,beltY*0.54f,0f,0.016f,0.042f,wb-2.3f*wr,0.09f,0.10f,0.12f)
        }
        if(spec.id=="tara_v4")taillights.box(0f,beltY*0.69f,-hl*1.005f,W*0.66f,0.032f,0.024f,0.53f,0.02f,0.02f)
        if(classic)for(i in -9..9)trim.box(i*0.036f,beltY*0.56f,hl*1.012f,0.009f,0.14f,0.012f,0.65f,0.67f,0.70f)
        if(spec.bodyStyle!=CarBodyStyle.PICKUP)for(side in listOf(-1f,1f)){
            for(z in listOf(split,doorPivotZ*0.92f)){
                trim.box(side*hw*0.999f,beltY*0.52f,z,0.012f,beltY*0.59f,0.009f,0.035f,0.04f,0.05f)
            }
            trim.box(side*hw*0.996f,beltY*0.75f,split-0.52f,0.027f,0.034f,0.15f,0.10f,0.11f,0.14f)
        }
        // 7) Interior Cockpit (dashboard, instrument cluster, console, seats, shifter, mirror)
        val dashZ = windBottomZ - 0.16f
        interior.box(0f,0.055f,0f,W*0.83f,0.06f,wb*0.77f,0.06f,0.075f,0.09f)
        for(side in listOf(-1f,1f)){
            interior.box(side*hw*0.84f,beltY*0.53f,0f,0.05f,beltY*0.9f,wb*0.70f,0.1f,0.12f,0.14f)
        }
        interior.box(0f, beltY * 0.88f, dashZ, W * 0.82f, 0.24f, 0.34f, 0.11f, 0.12f, 0.14f)
        // Upper door pads close the gaps at the sides of the dashboard.
        for(side in listOf(-1f,1f)){
            interior.box(side*hw*0.825f,beltY*0.96f,0f,0.13f,0.098f,windBottomZ*1.96f,0.12f,0.125f,0.13f)
            interior.box(side*hw*0.765f,beltY*0.88f,0f,0.02f,0.024f,windBottomZ*1.9f,0.36f,0.265f,0.18f)
        }
        // Instrument cluster hood & glowing dial strip on driver (+X) side
        interior.box(hw * 0.42f, beltY * 1.02f, dashZ + 0.06f, 0.34f, 0.11f, 0.16f, 0.08f, 0.09f, 0.11f)
        interior.box(hw * 0.42f, beltY * 1.00f, dashZ - 0.01f, 0.28f, 0.06f, 0.02f, 0.95f, 0.35f, 0.25f)
        val accent=when(spec.id){
            "samand","peugeot_pars","peykan_classic"->0.47f
            "dena_plus_turbo","tara_v4","shahin"->0.35f
            "peugeot_206","peugeot_207"->0.55f
            else->0.17f
        }
        val vents=when(spec.id){"peugeot_206","peugeot_207","quick"->2;"nissan_blue","pride_131"->1;else->3}
        for(i in 0 until vents){
            val x=(i-(vents-1)*0.5f)*0.084f
            interior.box(x,beltY*1.03f,dashZ-0.194f,0.007f,0.081f,0.018f,accent,accent,accent)
        }
        interior.box(0f,beltY*0.94f,dashZ-0.179f,W*0.79f,0.034f,0.018f,accent,if(classic)0.16f else accent,if(classic)0.07f else accent)
        for(i in -3..3)interior.box(0f,beltY*1.025f+i*0.009f,dashZ-0.186f,0.24f,0.004f,0.014f,0.28f,0.31f,0.34f)
        if(modern){
            interior.box(0f,beltY*1.19f,dashZ-0.13f,0.28f,0.157f,0.03f,0.03f,0.035f,0.04f)
            interior.box(0f,beltY*1.19f,dashZ-0.148f,0.252f,0.135f,0.01f,0.06f,0.23f,0.32f)
        }
        // Instrument bezels, indexed dials, ventilation slots and fascia.
        val faceZ=dashZ-0.195f
        val gaugeY=beltY*1.02f
        val gaugeX=hw*0.42f
        interior.box(gaugeX,gaugeY,faceZ+0.024f,0.376f,0.162f,0.046f,0.08f,0.09f,0.105f)
        for(sign in listOf(-1f,1f)){
            val center=gaugeX+sign*0.081f
            interior.cylinderZ(center,gaugeY,faceZ-0.004f,faceZ,0.074f,36,0.62f,0.64f,0.65f)
            interior.cylinderZ(center,gaugeY,faceZ-0.007f,faceZ-0.005f,0.069f,36,0.025f,0.039f,0.048f)
            for(i in 0 until 36){
                val a=i*PI.toFloat()/18f;val b=(i+1)*PI.toFloat()/18f
                val face=faceZ-0.007f
                interior.tri(center,gaugeY,face,center+0.069f*cos(b),gaugeY+0.069f*sin(b),face,
                    center+0.069f*cos(a),gaugeY+0.069f*sin(a),face,0.03f,0.06f,0.08f)
            }
            for(i in 0..32){
                val a=(-0.77f+4.68f*i/32)
                val x=center+cos(a)*0.059f;val y=gaugeY+sin(a)*0.059f
                val w=if(i%4==0)0.006f else 0.0025f
                interior.box(x,y,faceZ-0.009f,w,w,0.002f,0.91f,if(i<28)0.98f else 0.18f,0.72f)
            }
            interior.box(sign*hw*0.742f,beltY*0.92f,faceZ,0.108f,0.083f,0.021f,0.04f,0.045f,0.05f)
            for(i in -3..3)interior.box(sign*hw*0.742f,beltY*0.92f+i*0.01f,faceZ-0.012f,0.10f,0.003f,0.004f,0.38f,0.4f,0.41f)
        }
        interior.box(-hw*0.38f,beltY*0.88f,faceZ,0.48f,0.029f,0.016f,0.38f,0.205f,0.105f)
        for(i in -1..1)interior.cylinderZ(0.077f*i,beltY*0.85f,faceZ-0.029f,faceZ+0.03f,0.028f,18,0.35f,0.36f,0.38f)
        // Recessed climate controls and backlit scales.
        for(k in -1..1){
            val x=k*.077f
            interior.cylinderZ(x,beltY*.85f,faceZ-.037f,faceZ-.029f,.024f,20,.055f,.062f,.068f)
            interior.box(x+.004f*k,beltY*.85f+.014f,faceZ-.038f,.003f,.012f,.003f,.95f,.97f,1f)
            for(i in 0..10){
                val angle=-.5f+i*.41f
                interior.box(x+.033f*cos(angle),beltY*.85f+.033f*sin(angle),faceZ-.005f,.004f,.004f,.007f,
                    if(i<5)1f else .18f,.54f,if(i<5).16f else 1f)
            }
        }
        if(!modern){
            interior.box(0f,beltY*.72f,faceZ,.245f,.065f,.035f,.04f,.05f,.06f)
            interior.box(0f,beltY*.72f,faceZ-.019f,.133f,.032f,.005f,.03f,.23f,.27f)
            for(i in -4..4)interior.box(i*.012f,beltY*.72f,faceZ-.023f,.006f,.009f+.012f*kotlin.math.abs(sin(i*1.8f)),.004f,.45f,.94f,.87f)
        }
        // Center vents, hazard switch and stitched passenger fascia
        for(side in listOf(-1f,1f)){
            val x=.078f*side
            interior.box(x,beltY*.963f,faceZ-.008f,.117f,.062f,.019f,.035f,.04f,.05f)
            for(j in -2..2)interior.box(x,beltY*.963f+j*.011f,faceZ-.019f,.11f,.003f,.006f,.33f,.34f,.36f)
            interior.box(x,beltY*.963f,faceZ-.024f,.023f,.009f,.009f,.57f,.59f,.61f)
        }
        interior.box(0f,beltY*.96f,faceZ-.012f,.026f,.036f,.019f,.77f,.055f,.025f)
        for(j in 0..36)interior.box(-hw*.38f+(j-18)*.012f,beltY*.914f,faceZ-.009f,.007f,.002f,.003f,.61f,.59f,.54f)
        interior.cylinderY(0f,beltY*.69f,beltY*.8f,dashZ-.30f,.069f,.021f,18,.065f,.069f,.076f)
        // Center console & gear shifter
        interior.box(0f, beltY * 0.56f, dashZ - 0.36f, 0.24f, 0.26f, 0.72f, 0.10f, 0.11f, 0.13f)
        interior.cylinderY(0f, beltY * 0.68f, beltY * 0.88f, dashZ - 0.30f, 0.014f, 0.014f, 8, 0.65f, 0.68f, 0.72f)
        interior.cylinderY(0f, beltY * 0.88f, beltY * 0.93f, dashZ - 0.30f, 0.032f, 0.028f, 8, 0.85f, 0.22f, 0.20f)
        // Driver & passenger seats
        for (sx in listOf(hw * 0.40f, -hw * 0.40f)) {
            interior.box(sx, beltY * 0.48f, dashZ - 0.58f, 0.46f, 0.14f, 0.48f, 0.18f, 0.19f, 0.22f)
            interior.box(sx, beltY * 0.84f, dashZ - 0.82f, 0.44f, 0.58f, 0.13f, 0.18f, 0.19f, 0.22f)
            interior.box(sx, beltY * 1.20f, dashZ - 0.83f, 0.22f, 0.14f, 0.10f, 0.16f, 0.17f, 0.20f)
        }
        // Rear bench seat (except pickup)
        if (spec.bodyStyle != CarBodyStyle.PICKUP) {
            interior.box(0f, beltY * 0.50f, roofBackZ + 0.16f, W * 0.74f, 0.16f, 0.42f, 0.15f, 0.16f, 0.19f)
            interior.box(0f, beltY * 0.85f, roofBackZ - 0.04f, W * 0.72f, 0.52f, 0.14f, 0.15f, 0.16f, 0.19f)
        }
        // Rear-view mirror hanging at top center of windshield
        interior.box(0f, roofY - 0.13f, windTopZ + 0.02f, 0.18f, 0.055f, 0.04f, 0.10f, 0.11f, 0.13f)

        // Upholstered brow with a curved lip that shades the gauges.
        for(k in 0 until 36){
            fun contour(j:Int):Float{
                val t=j/18f-1f
                return gaugeY+.079f+.044f*(1f-t*t)
            }
            val left=gaugeX-.204f+k*.01133f
            val right=left+.0114f
            val a=contour(k);val b=contour(k+1)
            interior.quadDoubleSided(left,a,faceZ-.044f,right,b,faceZ-.044f,right,b-.034f,faceZ+.182f,left,a-.034f,faceZ+.182f,.125f,.133f,.146f)
            interior.quadDoubleSided(left,a,faceZ-.044f,right,b,faceZ-.044f,right,b-.011f,faceZ-.044f,left,a-.011f,faceZ-.044f,.19f,.193f,.20f)
        }
        for(side in listOf(-1f,1f)){
            interior.box(gaugeX+side*.155f,gaugeY-.106f,faceZ-.04f,.133f,.012f,.02f,.06f,.065f,.069f)
            interior.cylinderZ(gaugeX+side*.21f,gaugeY-.105f,faceZ-.073f,faceZ-.024f,.014f,14,.095f,.1f,.112f)
        }
        // Glove compartment, inset latch and console rails.
        interior.box(-hw*.425f,beltY*.794f,faceZ+.012f,hw*.465f,.121f,.017f,.13f,.137f,.15f)
        interior.box(-hw*.43f,beltY*.834f,faceZ,.085f,.018f,.012f,.046f,.05f,.06f)
        interior.box(-hw*.43f,beltY*.834f,faceZ-.008f,.075f,.007f,.006f,.55f,.57f,.59f)
        for(side in listOf(-1f,1f)){
            interior.box(side*.148f,beltY*.86f,faceZ-.016f,.007f,.278f,.014f,accent,accent*.95f,accent*.86f)
        }
        if(modern)for(j in -4..4){
            interior.box(j*.024f,beltY*1.18f, dashZ-.156f,.009f,.018f+.044f*kotlin.math.abs(sin(j*2.15f)),.004f,.23f,.78f,.96f)
        }
        // Steering wheel mesh (centered at origin, rotates around Z axis!)
        val steerPivotX = hw * 0.42f
        val steerPivotY = beltY * 0.94f
        val steerPivotZ = dashZ - 0.22f
        val swRadius = if(classic) .182f else if(modern) .163f else .172f
        val swSegs = 48
        for (i in 0 until swSegs) {
            val a0 = (i * 2.0 * PI / swSegs).toFloat()
            val a1 = ((i + 1) * 2.0 * PI / swSegs).toFloat()
            fun leather(a:Float,b:Float):Point{
                val r=swRadius+0.017f*cos(b)
                return Point(cos(a)*r,sin(a)*r,0.019f*sin(b))
            }
            for(k in 0..9){
                val b=k*PI.toFloat()/5f;val c=(k+1)*PI.toFloat()/5f
                surface(steerWheel,leather(a0,b),leather(a1,b),leather(a1,c),leather(a0,c),0.14f)
            }
        }
        steerWheel.smoothPanel()
        if(!classic)for(side in listOf(-1f,1f)){
            steerWheel.box(.091f*side,0f,-.015f,.054f,.039f,.013f,.058f,.064f,.079f)
            for(k in -1..1){
                steerWheel.box((.091f+k*.015f)*side,0f,-.023f,.013f,.026f,.006f,.17f,.18f,.19f)
                steerWheel.box((.091f+k*.015f)*side,0f,-.027f,.007f,.0016f,.001f,.81f,.86f,.91f)
            }
        }
        if(modern)steerWheel.box(0f,swRadius,-.013f,.016f,.026f,.017f,.82f,.16f,.08f)
        // Spokes & hub
        steerWheel.box(0f, 0f, 0f, 0.09f, 0.08f, 0.045f, 0.16f, 0.17f, 0.20f)
        steerWheel.box(0f, -swRadius * 0.48f, 0f, 0.038f, swRadius * 0.85f, 0.025f, 0.55f, 0.58f, 0.62f)
        steerWheel.box(swRadius * 0.48f, 0f, 0f, swRadius * 0.85f, 0.036f, 0.025f, 0.55f, 0.58f, 0.62f)
        steerWheel.box(-swRadius * 0.48f, 0f, 0f, swRadius * 0.85f, 0.036f, 0.025f, 0.55f, 0.58f, 0.62f)

        steerWheel.cylinderZ(0f,0f,-0.034f,-0.012f,0.058f,32,0.12f,0.13f,0.14f)
        steerWheel.cylinderZ(0f,0f,-0.036f,-0.034f,0.019f,24,0.63f,0.66f,0.69f)
        for(i in 0 until 36){
            val a=i*PI.toFloat()/18f;val b=(i+1)*PI.toFloat()/18f
            for(radius in listOf(0.058f,0.018f)){
                val z=if(radius>0.02f)-0.035f else -0.037f
                val tone=if(radius>0.02f)0.18f else 0.72f
                steerWheel.tri(0f,0f,z,radius*cos(b),radius*sin(b),z,radius*cos(a),radius*sin(a),z,tone,tone,tone)
            }
        }
        // 8) Lights (Headlights, Taillights, Brake Lights, Reverse Lights, Turn Signals)
        val lightY = beltY * when(spec.id){
            "samand"->0.672f
            "peugeot_405","peugeot_pars"->0.7f
            "tara_v4","shahin"->0.75f
            else->0.724f
        }
        // Distinct tapered lenses and inset reflectors for each family.
        val lampHeight = when (spec.id) {
            "peykan_classic", "nissan_blue" -> 0.19f
            "pride_131", "pride_111" -> 0.13f
            "peugeot_206" -> 0.20f
            "peugeot_207","tiba" -> 0.165f
            "peugeot_405", "peugeot_pars" -> 0.115f
            "samand","tara_v4" -> 0.172f
            else -> 0.14f
        }
        // A separate silhouette for each Iranian headlight family: the dimensions specify
        // inner and outer edges, taper, sweep and reflector type (not rectangular overlays).
        val profile=when(spec.id){
            "pride_131"->floatArrayOf(.24f,.94f,.49f,.52f,-.5f,-.44f,.0f)
            "pride_111"->floatArrayOf(.25f,.94f,.43f,.64f,-.43f,-.54f,.10f)
            "nissan_blue"->floatArrayOf(.49f,.94f,.55f,.52f,-.51f,-.48f,.0f)
            "peugeot_207"->floatArrayOf(.19f,.99f,.38f,1.10f,-.49f,.05f,.19f)
            "tiba"->floatArrayOf(.32f,.99f,.30f,.83f,-.45f,-.21f,.13f)
            "quick"->floatArrayOf(.28f,.98f,.30f,.79f,-.51f,-.13f,.13f)
            "tara_v4"->floatArrayOf(.36f,.98f,.32f,.78f,-.41f,-.14f,.15f)
            "shahin"->floatArrayOf(.33f,.98f,.38f,.94f,-.40f,-.25f,.18f)
            "drift_coupe_rwd"->floatArrayOf(.26f,.98f,.34f,.72f,-.31f,-.13f,.22f)
            "suv_alborz"->floatArrayOf(.43f,.97f,.61f,.63f,-.65f,-.52f,.03f)
            "super_azar"->floatArrayOf(.27f,.99f,.35f,1.02f,-.31f,.09f,.22f)
            else->floatArrayOf(.28f,.96f,.45f,.68f,-.48f,-.40f,.10f)
        }
        for (side in listOf(-1f, 1f)) {
            val cx=side*hw*.68f
            val wide=W*.23f
            val z=hl*1.003f
            fun edge(u:Float,v:Float,offset:Float=0f):FloatArray{
                val xx=side*hw*(profile[0]+(profile[1]-profile[0])*u)
                val lower=profile[4]+(profile[5]-profile[4])*u
                val upper=profile[2]+(profile[3]-profile[2])*u
                val bevel=.13f*(1-(2*u-1)*(2*u-1))
                val yy=lightY+lampHeight*(lower+(upper-lower)*v + bevel)
                val zz=z+.014f+offset-profile[6]*u*u*(.25f+.75f*v)
                return floatArrayOf(xx,yy,zz)
            }
            fun panel(m:MeshBuilder,u:Float,v:Float,lo:Float,hi:Float,offset:Float,r:Float,g:Float,b:Float){
                val a=edge(u,lo,offset);val c=edge(v,lo,offset);val d=edge(v,hi,offset);val e=edge(u,hi,offset)
                m.quadDoubleSided(a[0],a[1],a[2],c[0],c[1],c[2],d[0],d[1],d[2],e[0],e[1],e[2],r,g,b)
            }
            for(i in 0 until 18){
                val u=i/18f;val v=(i+1)/18f
                panel(trim,u,v,-.07f,1.07f,-.006f,.065f,.075f,.083f)
                panel(headlights,u,v,0f,1f,.005f,.50f+.20f*(1-u),.56f+.19f*(1-u),.60f+.17f*(1-u))
                panel(headlights,u,v,.7f,.79f,.009f,.93f,.96f,1f)
                panel(headlights,u,v,.12f,.20f,.010f,.8f,.84f,.90f)
            }
            val projector=spec.id in setOf("peugeot_207","shahin","quick","tara_v4","drift_coupe_rwd","super_azar")
            for(u in listOf(.28f,.61f)){
                val point=edge(u,.45f,.012f)
                val radius=lampHeight*if(projector).24f else .20f
                headlights.cylinderZ(point[0],point[1],point[2],point[2]+.006f,radius,24,.25f,.29f,.33f)
                headlights.cylinderZ(point[0],point[1],point[2]+.005f,point[2]+.011f,radius*.81f,24,.72f,.81f,.86f)
                headlights.cylinderZ(point[0],point[1],point[2]+.010f,point[2]+.016f,radius*.37f,20,.96f,.98f,1f)
            }
            val indicator=if(side>0)leftSig else rightSig
            panel(indicator,.79f,.98f,.14f,.69f,.018f,.94f,.46f,.055f)
            val rearH=if(spec.id in setOf("peugeot_207","quick","pride_111")) .19f else .115f
            taillights.trapezoid(lightY - .037f,lightY+rearH,
                -hl*1.01f,-hl*.96f,wide*.43f,-hl*1.006f,-hl*.96f,wide*.48f,.54f,.034f,.041f,cx)
            indicator.box(cx+side*wide*.32f,lightY+.043f,-hl*1.014f,wide*.21f,.045f,.012f,.95f,.39f,.055f)
        }
        if(spec.id=="nissan_blue"){
            for(k in -4..4)trim.box(k*.18f,beltY*.52f,-hl*.993f,.035f,.25f,.04f,.12f,.19f,.32f)
            for(side in listOf(-1f,1f)){
                trim.box(side*hw*.94f,beltY+.03f,-hl*.54f,.045f,.055f,hl*.82f,.24f,.33f,.44f)
                for(k in 0..4)trim.box(side*hw*.975f,beltY*.76f,-hl*(.24f+.16f*k),.04f,.073f,.059f,.19f,.2f,.21f)
            }
        }
        if(spec.id=="quick" || spec.id=="suv_alborz"){
            for(side in listOf(-1f,1f)){
                val x=side*hw*.6f
                trim.box(x,roofY+.055f,-hl*.33f,.046f,.036f,hl*.57f,.36f,.38f,.4f)
                for(z in listOf(-.59f,-.076f))trim.box(x,roofY+.01f,hl*z,.055f,.1f,.12f,.08f,.1f,.12f)
            }
        }
        // Vehicle-specific nose and tail details, in local metres.
        when(spec.id){
            "nissan_blue"->{
                for(k in -8..8)trim.box(k*.084f,beltY+.057f,-hl*.55f,.029f,.024f,hl*.71f,.25f,.28f,.31f)
                for(side in listOf(-1f,1f)){
                    for(j in 0..3)trim.box(side*hw*.9f,beltY+.225f,-hl*(.21f+.21f*j),.034f,.245f,.04f,.62f,.64f,.66f)
                    trim.box(side*.46f,beltY+.25f,-hl*.162f,.036f,.53f,.036f,.22f,.25f,.29f)
                    for(i in 0..1){
                        val x=side*(.507f+.167f*i)
                        trim.cylinderZ(x,lightY+.022f,hl-.114f,hl+.029f,.084f,28,.72f,.75f,.77f)
                        headlights.cylinderZ(x,lightY+.022f,hl+.029f,hl+.038f,.068f,28,.81f,.85f,.87f)
                    }
                }
                for(j in 1..3)trim.box(0f,beltY+.28f+j*.093f,-hl*.16f,hw*1.8f,.026f,.028f,.27f,.28f,.31f)
            }
            "shahin"->{
                for(j in -3..3){
                    val half=.33f-.015f*abs(j)
                    for(k in -8..8){
                        val x=(k+(j and 1)*.5f)*half/9f
                        trim.box(x,beltY*.563f+j*.026f,hl+.053f,.026f,.014f,.009f,.038f,.045f,.058f)
                    }
                }
                for(side in listOf(-1f,1f))for(j in 0..13)
                    trim.box(side*(.14f+j*.026f),beltY*.405f+j*.0055f,hl+.058f,.031f,.013f,.009f,.75f,.76f,.77f)
            }
            "tara_v4"->{
                for(j in -12..12)taillights.box(j*.039f,beltY*.69f,-hl*1.013f,.028f,.021f,.01f,.88f,.045f,.035f)
                for(side in listOf(-1f,1f))for(j in 0..11)
                    headlights.box(side*(.323f+j*.03f),lightY+.042f+j*.004f,hl+.027f-.0005f*j*j,.031f,.012f,.015f,.9f,.95f,1f)
            }
            "quick"->{
                for(side in listOf(-1f,1f)){
                    trim.box(side*hw*.992f,.121f,0f,.033f,.133f,wb-.72f,.065f,.07f,.079f)
                    for(axle in listOf(-1f,1f))for(j in 0..28){
                        val a=j*PI.toFloat()/28
                        val y=wr-spec.clearance+(wr+.058f)*sin(a)
                        val z=axle*wb/2+(wr+.058f)*cos(a)
                        trim.box(side*hw*.987f,y,z,.043f,.048f,.048f,.072f,.077f,.084f)
                    }
                }
            }
            "tiba"->{
                for(k in -5..5)trim.box(k*.039f,beltY*.55f,hl+.038f,.008f,.106f-.002f*k*k,.016f,.46f,.47f,.48f)
                for(side in listOf(-1f,1f)){
                    trim.box(side*hw*.986f,beltY*.46f,0f,.028f,.041f,wb*.66f,.105f,.118f,.125f)
                    for(j in 0..8)taillights.box(side*(hw*.674f+.013f*j),lightY+.028f+.014f*j,-hl*.998f+.0011f*j*j,.126f-.008f*j,.021f,.027f,.62f,.04f,.038f)
                }
            }
        }
        // Brake lights (center + outer high glow)
        brakeLights.box(hw * 0.69f, lightY + 0.02f, -hl * 0.99f, W * 0.22f, beltY * 0.14f, 0.06f, 1f, 0.06f, 0.06f)
        brakeLights.box(-hw * 0.69f, lightY + 0.02f, -hl * 0.99f, W * 0.22f, beltY * 0.14f, 0.06f, 1f, 0.06f, 0.06f)
        brakeLights.box(0f, roofY - 0.09f, roofBackZ - 0.04f, W * 0.28f, 0.035f, 0.04f, 1f, 0.06f, 0.06f)
        // Reverse lights
        reverseLights.box(hw * 0.50f, lightY - 0.02f, -hl * 0.99f, 0.13f, 0.07f, 0.05f, 0.95f, 0.96f, 1f)
        reverseLights.box(-hw * 0.50f, lightY - 0.02f, -hl * 0.99f, 0.13f, 0.07f, 0.05f, 0.95f, 0.96f, 1f)
        // 9) Wiper blade mesh (pivots around Z)
        val wiperPivotY = beltY + 0.04f
        val wiperPivotZ = windBottomZ + 0.03f
        wiper.box(0.22f, 0.01f, 0.01f, 0.44f, 0.022f, 0.022f, 0.08f, 0.09f, 0.10f)

        // 10) Spoilers (Lip + GT Wing)
        val spZ = -hl * 0.92f
        val spY = if (spec.bodyStyle == CarBodyStyle.HATCHBACK || spec.bodyStyle == CarBodyStyle.SUV_OFFROAD) roofY else beltY + 0.05f
        spoilerLip.box(0f, spY + 0.035f, spZ, W * 0.82f, 0.05f, 0.14f, 1f, 1f, 1f)
        // GT Wing
        spoilerGt.box(hw * 0.46f, spY + 0.14f, spZ, 0.045f, 0.28f, 0.14f, 0.10f, 0.11f, 0.13f)
        spoilerGt.box(-hw * 0.46f, spY + 0.14f, spZ, 0.045f, 0.28f, 0.14f, 0.10f, 0.11f, 0.13f)
        spoilerGt.box(0f, spY + 0.29f, spZ - 0.03f, W * 0.98f, 0.035f, 0.28f, 1f, 1f, 1f)
        spoilerGt.box(hw * 0.50f, spY + 0.29f, spZ - 0.03f, 0.025f, 0.14f, 0.30f, 0.10f, 0.11f, 0.13f)
        spoilerGt.box(-hw * 0.50f, spY + 0.29f, spZ - 0.03f, 0.025f, 0.14f, 0.30f, 0.10f, 0.11f, 0.13f)

        // 11) Iranian License Plates (front & rear, UV mapped upright)
        val pw = 0.26f; val ph = 0.06f
        plateFront.quad(-pw, 0.14f - ph, hl + 0.064f, pw, 0.14f - ph, hl + 0.064f, pw, 0.14f + ph, hl + 0.064f, -pw, 0.14f + ph, hl + 0.064f, 1f, 1f, 1f, 1f, 1f, 0f, 0f)
        plateRear.quad(pw, beltY * 0.46f - ph, -hl * 1.004f, -pw, beltY * 0.46f - ph, -hl * 1.004f, -pw, beltY * 0.46f + ph, -hl * 1.004f, pw, beltY * 0.46f + ph, -hl * 1.004f, 1f, 1f, 1f, 1f, 1f, 0f, 0f)

        // 12) Wheels (centered at origin, rotates around X axis!)
        val tire = MeshBuilder()
        tire.cylinderX(-ww * 0.38f, ww * 0.38f, 0f, 0f, wr, 48, 0.085f, 0.09f, 0.095f)
        tire.cylinderX(-ww * 0.5f, ww * 0.5f, 0f, 0f, wr * 0.90f, 48, 0.12f, 0.125f, 0.13f)
        // Rounded tire shoulders and visible circumferential tread grooves.
        tire.cylinderX(-ww * 0.44f, ww * 0.44f, 0f, 0f, wr * 0.975f, 48, 0.095f, 0.10f, 0.105f)
        for (i in -2..2) {
            val tx = i * ww * 0.145f
            tire.cylinderX(tx - 0.006f, tx + 0.006f, 0f, 0f, wr * 1.001f, 48, 0.035f, 0.037f, 0.04f, false, false)
        }
        val caliper = MeshBuilder()
        caliper.box(0f, wr * 0.26f, wr * 0.28f, ww * 0.72f, wr * 0.32f, wr * 0.22f, 1f, 1f, 1f)

        val rimSteel = buildRimMesh(wr, ww, 0, 0.62f)
        val rimFive = buildRimMesh(wr, ww, 5, 0.70f)
        val rimMulti = buildRimMesh(wr, ww, 10, 0.72f)
        val rimDeep = buildRimMesh(wr, ww, 8, 0.74f)

        // 13) Ground Shadow & Neon Underglow Quads
        val shadow = MeshBuilder()
        shadow.planeY(0f, 0.015f, 0f, W * 1.50f, L * 1.22f, 0f, 0f, 0f)
        val neon = MeshBuilder()
        neon.planeY(0f, 0.025f, 0f, W * 1.32f, L * 1.16f, 1f, 1f, 1f)

        val curve=when{
            classic->0.075f
            hatch->0.245f
            else->0.188f
        }
        for(m in listOf(body,trim,headlights,leftSig,rightSig,plateFront))m.roundNose(hl,hw,beltY,curve)
        hood.roundNose(hl,hw,beltY,curve,hoodPivotY,hoodPivotZ)
        return CarModel(
            spec = spec,
            bodyMesh = body.buildGpuMesh(),
            roofMesh = roof.buildGpuMesh(),
            hoodMesh = hood.buildGpuMesh(),
            trunkMesh = trunk.buildGpuMesh(),
            leftDoorMesh = leftDoor.buildGpuMesh(),
            rightDoorMesh = rightDoor.buildGpuMesh(),
            glassMesh = glass.buildGpuMesh(),
            trimMesh = trim.buildGpuMesh(),
            interiorMesh = interior.buildGpuMesh(),
            steeringWheelMesh = steerWheel.buildGpuMesh(),
            headlightsMesh = headlights.buildGpuMesh(),
            taillightsMesh = taillights.buildGpuMesh(),
            brakeLightsMesh = brakeLights.buildGpuMesh(),
            reverseLightsMesh = reverseLights.buildGpuMesh(),
            leftSignalMesh = leftSig.buildGpuMesh(),
            rightSignalMesh = rightSig.buildGpuMesh(),
            wiperMesh = wiper.buildGpuMesh(),
            spoilerLipMesh = spoilerLip.buildGpuMesh(),
            spoilerGtMesh = spoilerGt.buildGpuMesh(),
            plateFrontMesh = plateFront.buildGpuMesh(),
            plateRearMesh = plateRear.buildGpuMesh(),
            tireMesh = tire.buildGpuMesh(),
            rimSteelMesh = rimSteel.buildGpuMesh(),
            rimFiveSpokeMesh = rimFive.buildGpuMesh(),
            rimMultiSpokeMesh = rimMulti.buildGpuMesh(),
            rimDeepDishMesh = rimDeep.buildGpuMesh(),
            caliperMesh = caliper.buildGpuMesh(),
            shadowQuad = shadow.buildGpuMesh(),
            neonQuad = neon.buildGpuMesh(),
            hoodPivotY = hoodPivotY,
            hoodPivotZ = hoodPivotZ,
            trunkPivotY = trunkPivotY,
            trunkPivotZ = trunkPivotZ,
            doorPivotX = doorPivotX,
            doorPivotY = doorPivotY,
            doorPivotZ = doorPivotZ,
            steerPivotX = steerPivotX,
            steerPivotY = steerPivotY,
            steerPivotZ = steerPivotZ,
            wiperPivotY = wiperPivotY,
            wiperPivotZ = wiperPivotZ,
            exhaustX = exhaustX,
            exhaustY = exhaustY,
            exhaustZ = exhaustZ,
        )
    }

    private fun sculptBody(mesh: MeshBuilder, spec: CarSpec, belt: Float, rear: Float, front: Float) {
        val hl = spec.length * 0.5f
        val hw = spec.width * 0.5f
        val archRadius = spec.wheelRadius * 1.16f
        val axle = spec.wheelBase * 0.5f
        val smooth = when (spec.id) {
            "peugeot_206", "peugeot_207", "tiba", "tara_v4", "super_azar" -> 0.15f
            "peykan_classic", "nissan_blue" -> 0.055f
            else -> 0.10f
        }
        val sections = (0..100).map { -hl * 0.993f + 1.986f * hl * it / 100f }.toMutableList()
        for (center in listOf(-axle, axle)) {
            sections.add((center - archRadius).coerceIn(-hl * 0.993f, hl * 0.993f))
            sections.add((center + archRadius).coerceIn(-hl * 0.993f, hl * 0.993f))
        }
        val zs = sections.distinct().sorted()
        fun contour(z: Float): Array<FloatArray> {
            val end = abs(z / hl)
            val nose = ((end - 0.72f) / 0.28f).coerceIn(0f, 1f)
            val width = hw * (1f - smooth * nose * nose)
            val dw = minOf(abs(z - axle), abs(z + axle))
            val opening = if (dw < archRadius) spec.wheelRadius - spec.clearance +
                sqrt((archRadius * archRadius - dw * dw).coerceAtLeast(0f)) else 0f
            val bottom = max(0.035f, opening).coerceAtMost(belt * 0.91f)
            val top = belt * (1f - 0.045f * nose)
            val span = top - bottom
            val flare = if (dw < archRadius * 1.22f) 0.015f * (1f - dw / (archRadius * 1.22f)) else 0f
            return arrayOf(
                floatArrayOf(width * 0.89f, bottom),
                floatArrayOf(width * (0.985f + flare), bottom + span * 0.20f),
                floatArrayOf(width * 1.004f, bottom + span * 0.57f),
                floatArrayOf(width * 0.975f, bottom + span * 0.84f),
                floatArrayOf(width * 0.91f, top),
                floatArrayOf(width * 0.72f, top + 0.012f)
            )
        }
        for (j in 0 until zs.lastIndex) {
            val a = zs[j]; val b = zs[j+1]
            val pa = contour(a); val pb = contour(b)
            for (k in 0 until pa.lastIndex) {
                val u = pa[k]; val v = pa[k+1]; val w = pb[k]; val t = pb[k+1]
                mesh.quad(w[0],w[1],b,u[0],u[1],a,v[0],v[1],a,t[0],t[1],b)
                mesh.quad(-u[0],u[1],a,-w[0],w[1],b,-t[0],t[1],b,-v[0],v[1],a)
            }
            val u = pa.last(); val v = pb.last()
            if(a>rear && b<front)continue
            mesh.quad(-v[0],v[1],b,v[0],v[1],b,u[0],u[1],a,-u[0],u[1],a)
            // Inner wheel-well flange shades the lip, preserving real silhouette.
            val k = pa[0]; val m = pb[0]
            mesh.quad(k[0],k[1],a,m[0],m[1],b,m[0]*0.85f,m[1],b,k[0]*0.85f,k[1],a,0.30f,0.30f,0.30f)
            mesh.quad(-m[0],m[1],b,-k[0],k[1],a,-k[0]*0.85f,k[1],a,-m[0]*0.85f,m[1],b,0.30f,0.30f,0.30f)
        }
        for (front in listOf(false,true)) {
            val z = if (front) zs.last() else zs.first()
            val p = contour(z)
            for (i in 0 until p.lastIndex) {
                val a = p[i]; val b = p[i+1]
                if(front){
                    for(j in -16 until 16){
                        val u=j/16f;val v=(j+1)/16f
                        mesh.quad(a[0]*u,a[1],z,a[0]*v,a[1],z,b[0]*v,b[1],z,b[0]*u,b[1],z)
                    }
                }
                else mesh.quad(a[0],a[1],z,-a[0],a[1],z,-b[0],b[1],z,b[0],b[1],z)
            }
        }
    }

    private fun buildRimMesh(wr: Float, ww: Float, spokes: Int, rimRatio: Float): MeshBuilder {
        val m = MeshBuilder()
        val rr = wr * rimRatio
        // Outer hub & inner disc lip
        m.cylinderX(-ww * 0.54f, ww * 0.54f, 0f, 0f, rr * 0.34f, 32, 1f, 1f, 1f)
        if (spokes == 0) {
            // Classic steel rim disc with small lug holes effect
            m.cylinderX(-ww * 0.515f, ww * 0.515f, 0f, 0f, rr * 0.94f, 40, 0.85f, 0.85f, 0.85f)
            for(i in 0..9){
                val angle=i*PI.toFloat()/5f
                m.cylinderX(-ww*0.52f,ww*0.52f,rr*0.69f*sin(angle),rr*0.69f*cos(angle),rr*0.105f,10,0.10f,0.11f,0.12f)
            }
            for(i in 0..3){
                val angle=i*PI.toFloat()/2f
                m.cylinderX(-ww*0.555f,ww*0.555f,rr*0.24f*sin(angle),rr*0.24f*cos(angle),rr*0.075f,6,0.18f,0.19f,0.2f)
            }
            m.cylinderX(-ww*0.56f,ww*0.56f,0f,0f,rr*0.14f,16,0.35f,0.36f,0.39f)
            return m
        }
        // Spokes
        val thick = if (spokes >= 10) 0.025f else 0.044f
        for (i in 0 until spokes) {
            val a = (i * 2.0 * PI / spokes).toFloat()
            val c = cos(a); val s = sin(a)
            for(side in listOf(-1f,1f)){
                val x=side*ww*0.53f
                val root=rr*0.25f;val tip=rr*0.96f
                val w=thick*0.56f
                m.quadDoubleSided(x,s*root+c*w,c*root-s*w,x,s*tip+c*w*0.65f,c*tip-s*w*0.65f,
                    x,s*tip-c*w*0.65f,c*tip+s*w*0.65f,x,s*root-c*w,c*root+s*w,1f,1f,1f)
            }
        }
        // Outer barrel ring segments
        val segs = 42
        for (i in 0 until segs) {
            val a = (i * 2.0 * PI / segs).toFloat()
            val cy = sin(a) * rr * 0.95f
            val cz = cos(a) * rr * 0.95f
            m.box(0f, cy, cz, ww * 1.08f, rr * 0.17f, rr * 0.17f, 0.96f, 0.96f, 0.96f)
        }
        return m
    }

    private fun pillarSegment(
        m: MeshBuilder,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        thick: Float,
        shade: Float,
    ) {
        val r=thick*0.52f
        for(i in 0..11){
            val a=i*PI.toFloat()/6f
            val b=(i+1)*PI.toFloat()/6f
            val ax=r*cos(a);val az=r*sin(a)
            val bx=r*cos(b);val bz=r*sin(b)
            m.quad(x0+ax,y0,z0+az,x1+ax,y1,z1+az,x1+bx,y1,z1+bz,x0+bx,y0,z0+bz,shade,shade,shade+0.02f)
        }
    }
}
