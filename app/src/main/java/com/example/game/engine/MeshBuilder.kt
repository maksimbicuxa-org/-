package com.example.game.engine

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Interleaved mesh buffer: [posX, posY, posZ, normX, normY, normZ, u, v] = 8 floats / vertex.
 */
class GlMesh(val buffer: FloatBuffer, val vertexCount: Int)

class MeshBuilder {
    private val data = ArrayList<Float>(1024)

    fun addVertex(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float) {
        data.add(x); data.add(y); data.add(z)
        data.add(nx); data.add(ny); data.add(nz)
        data.add(u); data.add(v)
    }

    fun addQuad(
        x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
        x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
        x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
        x3: Float, y3: Float, z3: Float, u3: Float, v3: Float,
        nx: Float, ny: Float, nz: Float
    ) {
        addVertex(x0, y0, z0, nx, ny, nz, u0, v0)
        addVertex(x1, y1, z1, nx, ny, nz, u1, v1)
        addVertex(x2, y2, z2, nx, ny, nz, u2, v2)
        addVertex(x0, y0, z0, nx, ny, nz, u0, v0)
        addVertex(x2, y2, z2, nx, ny, nz, u2, v2)
        addVertex(x3, y3, z3, nx, ny, nz, u3, v3)
    }

    fun addBox(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, uvX: Float = 1f, uvY: Float = 1f) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz
        // Front (+Z)
        addQuad(x0, y0, z1, 0f, uvY, x1, y0, z1, uvX, uvY, x1, y1, z1, uvX, 0f, x0, y1, z1, 0f, 0f, 0f, 0f, 1f)
        // Back (-Z)
        addQuad(x1, y0, z0, 0f, uvY, x0, y0, z0, uvX, uvY, x0, y1, z0, uvX, 0f, x1, y1, z0, 0f, 0f, 0f, 0f, -1f)
        // Right (+X)
        addQuad(x1, y0, z1, 0f, uvY, x1, y0, z0, uvX, uvY, x1, y1, z0, uvX, 0f, x1, y1, z1, 0f, 0f, 1f, 0f, 0f)
        // Left (-X)
        addQuad(x0, y0, z0, 0f, uvY, x0, y0, z1, uvX, uvY, x0, y1, z1, uvX, 0f, x0, y1, z0, 0f, 0f, -1f, 0f, 0f)
        // Top (+Y)
        addQuad(x0, y1, z1, 0f, uvY, x1, y1, z1, uvX, uvY, x1, y1, z0, uvX, 0f, x0, y1, z0, 0f, 0f, 0f, 1f, 0f)
        // Bottom (-Y)
        addQuad(x0, y0, z0, 0f, uvY, x1, y0, z0, uvX, uvY, x1, y0, z1, uvX, 0f, x0, y0, z1, 0f, 0f, 0f, -1f, 0f)
    }

    fun build(): GlMesh {
        val arr = FloatArray(data.size) { data[it] }
        val buf = ByteBuffer.allocateDirect(arr.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(arr)
        buf.position(0)
        return GlMesh(buf, arr.size / 8)
    }

    companion object {
        fun unitBox(): GlMesh {
            val b = MeshBuilder()
            b.addBox(0f, 0f, 0f, 1f, 1f, 1f)
            return b.build()
        }
    }
}
