import com.example.data.CarCatalog
import com.example.engine.*
import java.io.*
import java.nio.*
fun main(args:Array<String>){
 cityCheck()
 for(spec in CarCatalog.cars){
  val m=CarMeshBuilder.buildCar(spec)
  val dir=File(args[0],spec.id)
  dir.mkdirs()
  for(f in m.javaClass.declaredFields){
   f.isAccessible=true
   when(val v=f.get(m)){
    is Float->File(dir,f.name+".txt").writeText(v.toString())
    is GpuMesh->{
     val b=ByteBuffer.allocate(v.data.size*4).order(ByteOrder.LITTLE_ENDIAN)
     b.asFloatBuffer().put(v.data)
     File(dir,f.name+".bin").writeBytes(b.array())
    }
   }
  }
  File(dir,"wheel.txt").writeText(listOf(spec.wheelBase,spec.width,spec.wheelWidth,spec.wheelRadius,spec.clearance).joinToString(" "))
 }
}
