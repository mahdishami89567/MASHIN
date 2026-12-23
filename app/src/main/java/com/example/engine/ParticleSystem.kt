package com.example.engine

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.random.Random

class Particle(
    var active: Boolean = false,
    var x: Float = 0f, var y: Float = 0f, var z: Float = 0f,
    var vx: Float = 0f, var vy: Float = 0f, var vz: Float = 0f,
    var life: Float = 0f, var maxLife: Float = 1f,
    var r: Float = 1f, var g: Float = 1f, var b: Float = 1f,
    var size: Float = 0.25f,
)

class ParticleSystem(private val maxParticles: Int = 260) {
    private val pool = Array(maxParticles) { Particle() }
    private val rng = Random(7)
    private var cursor = 0
    private val rainPositions = FloatArray(300 * 3)
    private val rainVerts = FloatArray(300 * 2 * 6) // x,y,z,r,g,b per vertex (2 verts per streak)
    private val rainBuffer: FloatBuffer

    private val pVerts = FloatArray(maxParticles * 6 * 6) // 2 triangles per billboard cube-ish flake? simpler: GL_LINES or tiny quads
    private val pBuffer: FloatBuffer

    init {
        rainBuffer = ByteBuffer.allocateDirect(rainVerts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        pBuffer = ByteBuffer.allocateDirect(pVerts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        for (i in 0 until 300) {
            rainPositions[i * 3] = rng.nextFloat() * 60f - 30f
            rainPositions[i * 3 + 1] = rng.nextFloat() * 24f
            rainPositions[i * 3 + 2] = rng.nextFloat() * 60f - 30f
        }
    }

    fun emit(x: Float, y: Float, z: Float, vx: Float, vy: Float, vz: Float, life: Float, r: Float, g: Float, b: Float, size: Float) {
        val p = pool[cursor]
        cursor = (cursor + 1) % maxParticles
        p.active = true
        p.x = x; p.y = y; p.z = z
        p.vx = vx; p.vy = vy; p.vz = vz
        p.life = life; p.maxLife = life
        p.r = r; p.g = g; p.b = b
        p.size = size
    }

    fun emitSparks(x: Float, y: Float, z: Float, count: Int = 14) {
        for (i in 0 until count) {
            emit(
                x, y, z,
                (rng.nextFloat() - 0.5f) * 9f,
                rng.nextFloat() * 5f + 1.5f,
                (rng.nextFloat() - 0.5f) * 9f,
                0.35f + rng.nextFloat() * 0.25f,
                1f, 0.78f + rng.nextFloat() * 0.2f, 0.2f,
                0.14f,
            )
        }
    }

    fun step(dt: Float) {
        for (p in pool) {
            if (!p.active) continue
            p.life -= dt
            if (p.life <= 0f) { p.active = false; continue }
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            p.size += dt * 0.28f
            p.vy -= 0.4f * dt
        }
    }

    fun drawParticles(shader: UnlitShaderProgram, vpMatrix: FloatArray, camX: Float, camZ: Float) {
        var idx = 0
        var activeCount = 0
        for (p in pool) {
            if (!p.active) continue
            val s = p.size * 0.5f
            val fade = (p.life / p.maxLife).coerceIn(0f, 1f)
            val r = p.r * fade; val g = p.g * fade; val b = p.b * fade
            // Cross quad facing up/camera-ish
            val x = p.x; val y = p.y; val z = p.z
            idx = pushVert(pVerts, idx, x - s, y - s, z, r, g, b)
            idx = pushVert(pVerts, idx, x + s, y - s, z, r, g, b)
            idx = pushVert(pVerts, idx, x + s, y + s, z, r, g, b)
            idx = pushVert(pVerts, idx, x - s, y - s, z, r, g, b)
            idx = pushVert(pVerts, idx, x + s, y + s, z, r, g, b)
            idx = pushVert(pVerts, idx, x - s, y + s, z, r, g, b)
            activeCount++
        }
        if (activeCount == 0) return

        pBuffer.clear()
        pBuffer.put(pVerts, 0, idx)
        pBuffer.position(0)

        GLES20.glUseProgram(shader.programId)
        GLES20.glUniformMatrix4fv(shader.uMvp, 1, false, vpMatrix, 0)
        GLES20.glUniform3f(shader.uColor, 1f, 1f, 1f)
        GLES20.glUniform1f(shader.uAlpha, 0.72f)

        GLES20.glEnableVertexAttribArray(shader.aPos)
        GLES20.glVertexAttribPointer(shader.aPos, 3, GLES20.GL_FLOAT, false, 24, pBuffer)
        pBuffer.position(3)
        GLES20.glEnableVertexAttribArray(shader.aColor)
        GLES20.glVertexAttribPointer(shader.aColor, 3, GLES20.GL_FLOAT, false, 24, pBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, activeCount * 6)
        GLES20.glDisableVertexAttribArray(shader.aPos)
        GLES20.glDisableVertexAttribArray(shader.aColor)
    }

    fun drawRain(shader: UnlitShaderProgram, vpMatrix: FloatArray, targetX: Float, targetZ: Float, count: Int, dt: Float) {
        val n = count.coerceIn(0, 300)
        if (n == 0) return
        var idx = 0
        for (i in 0 until n) {
            var ry = rainPositions[i * 3 + 1] - 28f * dt
            if (ry < 0f) ry = 22f + rng.nextFloat() * 4f
            rainPositions[i * 3 + 1] = ry
            val rx = targetX + rainPositions[i * 3]
            val rz = targetZ + rainPositions[i * 3 + 2]
            idx = pushVert(rainVerts, idx, rx, ry, rz, 0.72f, 0.84f, 0.96f)
            idx = pushVert(rainVerts, idx, rx, ry - 0.85f, rz, 0.55f, 0.70f, 0.88f)
        }
        rainBuffer.clear()
        rainBuffer.put(rainVerts, 0, idx)
        rainBuffer.position(0)

        GLES20.glUseProgram(shader.programId)
        GLES20.glUniformMatrix4fv(shader.uMvp, 1, false, vpMatrix, 0)
        GLES20.glUniform3f(shader.uColor, 1f, 1f, 1f)
        GLES20.glUniform1f(shader.uAlpha, 0.55f)
        GLES20.glEnableVertexAttribArray(shader.aPos)
        GLES20.glVertexAttribPointer(shader.aPos, 3, GLES20.GL_FLOAT, false, 24, rainBuffer)
        rainBuffer.position(3)
        GLES20.glEnableVertexAttribArray(shader.aColor)
        GLES20.glVertexAttribPointer(shader.aColor, 3, GLES20.GL_FLOAT, false, 24, rainBuffer)
        GLES20.glDrawArrays(GLES20.GL_LINES, 0, n * 2)
        GLES20.glDisableVertexAttribArray(shader.aPos)
        GLES20.glDisableVertexAttribArray(shader.aColor)
    }

    private fun pushVert(arr: FloatArray, start: Int, x: Float, y: Float, z: Float, r: Float, g: Float, b: Float): Int {
        var i = start
        arr[i++] = x; arr[i++] = y; arr[i++] = z
        arr[i++] = r; arr[i++] = g; arr[i++] = b
        return i
    }
}
