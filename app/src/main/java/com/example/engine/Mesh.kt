package com.example.engine

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

// Vertex layout: x, y, z, nx, ny, nz, u, v, r, g, b  (11 floats = 44 bytes)
const val VERTEX_STRIDE_FLOATS = 11
const val VERTEX_STRIDE_BYTES = VERTEX_STRIDE_FLOATS * 4

class GpuMesh(data: FloatArray) {
    val vertexCount: Int = data.size / VERTEX_STRIDE_FLOATS
    private val vboId: Int

    init {
        val buf = ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(data)
        buf.position(0)

        val ids = IntArray(1)
        GLES20.glGenBuffers(1, ids, 0)
        vboId = ids[0]
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, data.size * 4, buf, GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    fun drawLit(shader: LitShaderProgram) {
        if (vertexCount == 0) return
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)

        GLES20.glEnableVertexAttribArray(shader.aPos)
        GLES20.glVertexAttribPointer(shader.aPos, 3, GLES20.GL_FLOAT, false, VERTEX_STRIDE_BYTES, 0)

        GLES20.glEnableVertexAttribArray(shader.aNormal)
        GLES20.glVertexAttribPointer(shader.aNormal, 3, GLES20.GL_FLOAT, false, VERTEX_STRIDE_BYTES, 3 * 4)

        GLES20.glEnableVertexAttribArray(shader.aUv)
        GLES20.glVertexAttribPointer(shader.aUv, 2, GLES20.GL_FLOAT, false, VERTEX_STRIDE_BYTES, 6 * 4)

        GLES20.glEnableVertexAttribArray(shader.aColor)
        GLES20.glVertexAttribPointer(shader.aColor, 3, GLES20.GL_FLOAT, false, VERTEX_STRIDE_BYTES, 8 * 4)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)

        GLES20.glDisableVertexAttribArray(shader.aPos)
        GLES20.glDisableVertexAttribArray(shader.aNormal)
        GLES20.glDisableVertexAttribArray(shader.aUv)
        GLES20.glDisableVertexAttribArray(shader.aColor)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    fun drawUnlit(shader: UnlitShaderProgram) {
        if (vertexCount == 0) return
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)

        GLES20.glEnableVertexAttribArray(shader.aPos)
        GLES20.glVertexAttribPointer(shader.aPos, 3, GLES20.GL_FLOAT, false, VERTEX_STRIDE_BYTES, 0)

        GLES20.glEnableVertexAttribArray(shader.aColor)
        GLES20.glVertexAttribPointer(shader.aColor, 3, GLES20.GL_FLOAT, false, VERTEX_STRIDE_BYTES, 8 * 4)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)

        GLES20.glDisableVertexAttribArray(shader.aPos)
        GLES20.glDisableVertexAttribArray(shader.aColor)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    fun dispose() {
        GLES20.glDeleteBuffers(1, intArrayOf(vboId), 0)
    }
}

class MeshBuilder {
    private var arr = FloatArray(1024 * VERTEX_STRIDE_FLOATS)
    private var count = 0

    private fun ensure(extraVerts: Int) {
        val needed = (count + extraVerts) * VERTEX_STRIDE_FLOATS
        if (needed > arr.size) {
            arr = arr.copyOf(maxOf(arr.size * 2, needed + 512 * VERTEX_STRIDE_FLOATS))
        }
    }

    fun vert(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float, r: Float = 1f, g: Float = 1f, b: Float = 1f) {
        ensure(1)
        var i = count * VERTEX_STRIDE_FLOATS
        arr[i++] = x; arr[i++] = y; arr[i++] = z
        arr[i++] = nx; arr[i++] = ny; arr[i++] = nz
        arr[i++] = u; arr[i++] = v
        arr[i++] = r; arr[i++] = g; arr[i] = b
        count++
    }

    fun tri(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        u1: Float = 0f, v1: Float = 0f, u2: Float = 1f, v2: Float = 0f, u3: Float = 0.5f, v3: Float = 1f,
    ) {
        val ax = x2 - x1; val ay = y2 - y1; val az = z2 - z1
        val bx = x3 - x1; val by = y3 - y1; val bz = z3 - z1
        var nx = ay * bz - az * by
        var ny = az * bx - ax * bz
        var nz = ax * by - ay * bx
        val len = sqrt(nx * nx + ny * ny + nz * nz)
        if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { ny = 1f }
        vert(x1, y1, z1, nx, ny, nz, u1, v1, r, g, b)
        vert(x2, y2, z2, nx, ny, nz, u2, v2, r, g, b)
        vert(x3, y3, z3, nx, ny, nz, u3, v3, r, g, b)
    }

    // CCW quad facing outward along (p1->p2) x (p1->p3)
    fun quad(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        x4: Float, y4: Float, z4: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        u0: Float = 0f, v0: Float = 0f, u1: Float = 1f, v1: Float = 1f,
    ) {
        tri(x1, y1, z1, x2, y2, z2, x3, y3, z3, r, g, b, u0, v0, u1, v0, u1, v1)
        tri(x1, y1, z1, x3, y3, z3, x4, y4, z4, r, g, b, u0, v0, u1, v1, u0, v1)
    }

    fun quadDoubleSided(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        x4: Float, y4: Float, z4: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        u0: Float = 0f, v0: Float = 0f, u1: Float = 1f, v1: Float = 1f,
    ) {
        quad(x1, y1, z1, x2, y2, z2, x3, y3, z3, x4, y4, z4, r, g, b, u0, v0, u1, v1)
        quad(x1, y1, z1, x4, y4, z4, x3, y3, z3, x2, y2, z2, r, g, b, u0, v0, u1, v1)
    }

    fun box(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        uScale: Float = 1f, vScale: Float = 1f,
    ) {
        val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz
        // +Z front
        quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, 0f, vScale, uScale, 0f)
        // -Z back
        quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r, g, b, 0f, vScale, uScale, 0f)
        // +X left
        quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r, g, b, 0f, vScale, uScale, 0f)
        // -X right
        quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, 0f, vScale, uScale, 0f)
        // +Y top
        quad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b, 0f, 0f, uScale, vScale)
        // -Y bottom
        quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, 0f, 0f, uScale, vScale)
    }

    /** Tapered box between bottom rect (at y0, zB0..zB1, half-width wB) and top rect (at y1, zT0..zT1, half-width wT). */
    fun trapezoid(
        y0: Float, y1: Float,
        zB0: Float, zB1: Float, wB: Float,
        zT0: Float, zT1: Float, wT: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        cx: Float = 0f,
    ) {
        val bx0 = cx - wB; val bx1 = cx + wB
        val tx0 = cx - wT; val tx1 = cx + wT
        // Front (+Z)
        quad(bx0, y0, zB1, bx1, y0, zB1, tx1, y1, zT1, tx0, y1, zT1, r, g, b)
        // Back (-Z)
        quad(bx1, y0, zB0, bx0, y0, zB0, tx0, y1, zT0, tx1, y1, zT0, r, g, b)
        // Left (+X)
        quad(bx1, y0, zB1, bx1, y0, zB0, tx1, y1, zT0, tx1, y1, zT1, r, g, b)
        // Right (-X)
        quad(bx0, y0, zB0, bx0, y0, zB1, tx0, y1, zT1, tx0, y1, zT0, r, g, b)
        // Top
        quad(tx0, y1, zT1, tx1, y1, zT1, tx1, y1, zT0, tx0, y1, zT0, r, g, b)
        // Bottom
        quad(bx0, y0, zB0, bx1, y0, zB0, bx1, y0, zB1, bx0, y0, zB1, r, g, b)
    }

    /** Vertical cylinder along Y axis. */
    fun cylinderY(
        cx: Float, y0: Float, y1: Float, cz: Float,
        radiusBottom: Float, radiusTop: Float, segments: Int,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        capTop: Boolean = true, capBottom: Boolean = true,
    ) {
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val x0b = cx + c0 * radiusBottom; val z0b = cz + s0 * radiusBottom
            val x1b = cx + c1 * radiusBottom; val z1b = cz + s1 * radiusBottom
            val x0t = cx + c0 * radiusTop; val z0t = cz + s0 * radiusTop
            val x1t = cx + c1 * radiusTop; val z1t = cz + s1 * radiusTop
            val u0 = i.toFloat() / segments
            val u1 = (i + 1).toFloat() / segments

            vert(x0b, y0, z0b, c0, 0f, s0, u0, 1f, r, g, b)
            vert(x1t, y1, z1t, c1, 0f, s1, u1, 0f, r, g, b)
            vert(x1b, y0, z1b, c1, 0f, s1, u1, 1f, r, g, b)

            vert(x0b, y0, z0b, c0, 0f, s0, u0, 1f, r, g, b)
            vert(x0t, y1, z0t, c0, 0f, s0, u0, 0f, r, g, b)
            vert(x1t, y1, z1t, c1, 0f, s1, u1, 0f, r, g, b)

            if (capTop) {
                vert(cx, y1, cz, 0f, 1f, 0f, 0.5f, 0.5f, r, g, b)
                vert(x1t, y1, z1t, 0f, 1f, 0f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, r, g, b)
                vert(x0t, y1, z0t, 0f, 1f, 0f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f, r, g, b)
            }
            if (capBottom) {
                vert(cx, y0, cz, 0f, -1f, 0f, 0.5f, 0.5f, r, g, b)
                vert(x0b, y0, z0b, 0f, -1f, 0f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f, r, g, b)
                vert(x1b, y0, z1b, 0f, -1f, 0f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, r, g, b)
            }
        }
    }

    /** Horizontal cylinder along X axis (used for car wheels/axles). */
    fun cylinderX(
        x0: Float, x1: Float, cy: Float, cz: Float,
        radius: Float, segments: Int,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        capLeft: Boolean = true, capRight: Boolean = true,
    ) {
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val y0 = cy + s0 * radius; val z0 = cz + c0 * radius
            val y1 = cy + s1 * radius; val z1 = cz + c1 * radius
            val u0 = i.toFloat() / segments
            val u1 = (i + 1).toFloat() / segments

            vert(x0, y0, z0, 0f, s0, c0, 0f, u0, r, g, b)
            vert(x1, y0, z0, 0f, s0, c0, 1f, u0, r, g, b)
            vert(x1, y1, z1, 0f, s1, c1, 1f, u1, r, g, b)

            vert(x0, y0, z0, 0f, s0, c0, 0f, u0, r, g, b)
            vert(x1, y1, z1, 0f, s1, c1, 1f, u1, r, g, b)
            vert(x0, y1, z1, 0f, s1, c1, 0f, u1, r, g, b)

            if (capLeft) {
                vert(x1, cy, cz, 1f, 0f, 0f, 0.5f, 0.5f, r, g, b)
                vert(x1, y1, z1, 1f, 0f, 0f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, r, g, b)
                vert(x1, y0, z0, 1f, 0f, 0f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f, r, g, b)
            }
            if (capRight) {
                vert(x0, cy, cz, -1f, 0f, 0f, 0.5f, 0.5f, r, g, b)
                vert(x0, y0, z0, -1f, 0f, 0f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f, r, g, b)
                vert(x0, y1, z1, -1f, 0f, 0f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, r, g, b)
            }
        }
    }

    /** Horizontal cylinder along Z axis (exhaust pipes, steering column). */
    fun cylinderZ(
        cx: Float, cy: Float, z0: Float, z1: Float,
        radius: Float, segments: Int,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
    ) {
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step; val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val x0 = cx + c0 * radius; val y0 = cy + s0 * radius
            val x1 = cx + c1 * radius; val y1 = cy + s1 * radius
            vert(x0, y0, z0, c0, s0, 0f, 0f, 0f, r, g, b)
            vert(x0, y0, z1, c0, s0, 0f, 1f, 0f, r, g, b)
            vert(x1, y1, z1, c1, s1, 0f, 1f, 1f, r, g, b)
            vert(x0, y0, z0, c0, s0, 0f, 0f, 0f, r, g, b)
            vert(x1, y1, z1, c1, s1, 0f, 1f, 1f, r, g, b)
            vert(x1, y1, z0, c1, s1, 0f, 0f, 1f, r, g, b)
        }
    }

    /** Flat horizontal plane facing +Y. */
    fun planeY(
        cx: Float, y: Float, cz: Float,
        sx: Float, sz: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        uTile: Float = 1f, vTile: Float = 1f,
    ) {
        val hx = sx * 0.5f; val hz = sz * 0.5f
        quad(
            cx - hx, y, cz + hz,
            cx + hx, y, cz + hz,
            cx + hx, y, cz - hz,
            cx - hx, y, cz - hz,
            r, g, b,
            0f, vTile, uTile, 0f,
        )
    }

    // Blend normals only within a continuous metal panel. Preserve hard seams and back faces.
    fun smoothPanel() {
        val groups=HashMap<Triple<Float,Float,Float>,MutableList<Int>>()
        for(i in 0 until count*VERTEX_STRIDE_FLOATS step VERTEX_STRIDE_FLOATS){
            groups.getOrPut(Triple(arr[i],arr[i+1],arr[i+2])){mutableListOf()}.add(i+3)
        }
        val src=arr.copyOf(count*VERTEX_STRIDE_FLOATS)
        for(group in groups.values)for(i in group){
            var x=0f;var y=0f;var z=0f
            for(j in group){
                if(src[i]*src[j]+src[i+1]*src[j+1]+src[i+2]*src[j+2]<0.62f)continue
                x+=src[j];y+=src[j+1];z+=src[j+2]
            }
            val length=sqrt(x*x+y*y+z*z)
            if(length>0.001f){
                arr[i]=x/length;arr[i+1]=y/length;arr[i+2]=z/length
            }
        }
    }

    // Bend the nose across all attached panels in chassis space, including hinged parts.
    fun roundNose(halfLength:Float,halfWidth:Float,belt:Float,curvature:Float,yOffset:Float=0f,zOffset:Float=0f){
        for(i in 0 until count*VERTEX_STRIDE_FLOATS step VERTEX_STRIDE_FLOATS){
            val z=arr[i+2]+zOffset
            val t=((z/halfLength-0.79f)/0.20f).coerceIn(0f,1f)
            if(t==0f)continue
            val u=arr[i]/halfWidth
            val y=arr[i+1]+yOffset
            val high=((y/belt-0.54f)/0.46f).coerceIn(0f,1f)
            val blend=t*t*(3f-2f*t)
            val bow=curvature*(0.39f*u*u+0.61f*u*u*u*u)
            arr[i+2]-=blend*(bow+high*high*0.057f)
            arr[i+1]-=blend*high*(0.045f+0.028f*u*u)
            arr[i+3]+=arr[i+5]*blend*curvature*(0.78f*u+2.44f*u*u*u)/halfWidth
            arr[i+4]+=arr[i+5]*blend*0.114f*high/(belt*0.46f)
        }
    }

    fun buildFloatArray(): FloatArray = arr.copyOf(count * VERTEX_STRIDE_FLOATS)
    fun buildGpuMesh(): GpuMesh = GpuMesh(buildFloatArray())
}

fun makeDirectBuffer(data: FloatArray): FloatBuffer =
    ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
        put(data)
        position(0)
    }
