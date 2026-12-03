package com.cnw.infiniteswords

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.graphics.Color
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.*

class Sword3DView(context: Context, private val tierProvider: () -> Int) : GLSurfaceView(context) {
    private val rendererImpl = SwordRenderer(tierProvider)
    init {
        setEGLContextClientVersion(2)
        setRenderer(rendererImpl)
        renderMode = RENDERMODE_CONTINUOUSLY
        preserveEGLContextOnPause = true
    }
    fun playMergeEffect() { rendererImpl.pulse() }

    private class SwordRenderer(private val tierProvider: () -> Int) : Renderer {
        private var program = 0
        private var positionHandle = 0
        private var colorHandle = 0
        private var mvpHandle = 0
        private var mesh: FloatBuffer? = null
        private var vertexCount = 0
        private val projection = FloatArray(16)
        private val view = FloatArray(16)
        private val model = FloatArray(16)
        private val vp = FloatArray(16)
        private val mvp = FloatArray(16)
        private var angle = 0f
        private var pulse = 0f
        private var builtTier = -1

        override fun onSurfaceCreated(gl: javax.microedition.khronos.opengles.GL10?, config: javax.microedition.khronos.egl.EGLConfig?) {
            GLES20.glClearColor(.025f, .035f, .085f, 1f)
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            val vertexShader = """
                attribute vec3 aPosition;
                attribute vec3 aColor;
                uniform mat4 uMvp;
                varying vec3 vColor;
                varying float vLight;
                void main() {
                    gl_Position = uMvp * vec4(aPosition, 1.0);
                    vColor = aColor;
                    vLight = 0.72 + 0.28 * max(0.0, dot(normalize(aPosition + vec3(0.0,0.0,1.0)), normalize(vec3(-0.4,0.7,1.0))));
                }
            """.trimIndent()
            val fragmentShader = """
                precision mediump float;
                varying vec3 vColor;
                varying float vLight;
                void main() { gl_FragColor = vec4(vColor * vLight, 1.0); }
            """.trimIndent()
            program = GLES20.glCreateProgram()
            GLES20.glAttachShader(program, compile(GLES20.GL_VERTEX_SHADER, vertexShader))
            GLES20.glAttachShader(program, compile(GLES20.GL_FRAGMENT_SHADER, fragmentShader))
            GLES20.glLinkProgram(program)
            positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
            colorHandle = GLES20.glGetAttribLocation(program, "aColor")
            mvpHandle = GLES20.glGetUniformLocation(program, "uMvp")
            Matrix.setLookAtM(view, 0, 0f, .15f, 8.5f, 0f, .35f, 0f, 0f, 1f, 0f)
            buildMesh(1)
        }

        private fun compile(type: Int, code: String): Int {
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, code)
            GLES20.glCompileShader(shader)
            val status = IntArray(1)
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
            if (status[0] == 0) throw IllegalStateException(GLES20.glGetShaderInfoLog(shader))
            return shader
        }

        override fun onSurfaceChanged(gl: javax.microedition.khronos.opengles.GL10?, width: Int, height: Int) {
            GLES20.glViewport(0, 0, width, height)
            Matrix.perspectiveM(projection, 0, 42f, width.toFloat() / max(1, height), .1f, 60f)
        }

        override fun onDrawFrame(gl: javax.microedition.khronos.opengles.GL10?) {
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            val tier = tierProvider().coerceAtLeast(1)
            if (tier != builtTier) buildMesh(tier)
            angle += .45f
            if (pulse > 0f) pulse = max(0f, pulse - .025f)
            Matrix.setIdentityM(model, 0)
            Matrix.rotateM(model, 0, -12f, 1f, 0f, 0f)
            Matrix.rotateM(model, 0, angle, 0f, 1f, 0f)
            val scale = 1f + pulse * .12f
            Matrix.scaleM(model, 0, scale, scale, scale)
            Matrix.multiplyMM(vp, 0, projection, 0, view, 0)
            Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)
            GLES20.glUseProgram(program)
            GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvp, 0)
            val buffer = mesh ?: return
            buffer.position(0)
            GLES20.glEnableVertexAttribArray(positionHandle)
            GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 24, buffer)
            buffer.position(3)
            GLES20.glEnableVertexAttribArray(colorHandle)
            GLES20.glVertexAttribPointer(colorHandle, 3, GLES20.GL_FLOAT, false, 24, buffer)
            buffer.position(0)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
            GLES20.glDisableVertexAttribArray(positionHandle)
            GLES20.glDisableVertexAttribArray(colorHandle)
        }

        fun pulse() { pulse = 1f }

        private fun buildMesh(tier: Int) {
            builtTier = tier
            val b = MeshBuilder()
            val hue = ((tier * 31) % 360).toFloat()
            val hsv = floatArrayOf(hue, .62f, 1f)
            val bladeColor = Color.colorToArray(Color.HSVToColor(hsv))
            val darkColor = Color.colorToArray(Color.HSVToColor(floatArrayOf(hue, .85f, .42f)))
            val gold = floatArrayOf(1f, .72f, .25f)
            val silver = floatArrayOf(.82f, .9f, 1f)

            // Faceted, beveled blade with a pointed tip and visible thickness.
            b.prism(
                listOf(floatArrayOf(-.24f,.05f,0f), floatArrayOf(.24f,.05f,0f),
                    floatArrayOf(.17f,2.25f,0f), floatArrayOf(0f,2.9f,0f), floatArrayOf(-.17f,2.25f,0f)),
                .085f, bladeColor, darkColor
            )
            b.box(0f, 1.35f, .095f, .035f, .95f, .012f, silver)
            b.box(0f, .28f, .11f, .09f, .11f, .018f, gold)

            // Curved-looking multi-segment crossguard.
            b.box(-.48f, -.02f, 0f, .34f, .095f, .12f, gold)
            b.box(.48f, -.02f, 0f, .34f, .095f, .12f, gold)
            b.box(0f, -.01f, 0f, .2f, .15f, .16f, darkColor)
            b.sphere(-.78f, -.02f, 0f, .12f, gold, 8, 8)
            b.sphere(.78f, -.02f, 0f, .12f, gold, 8, 8)

            // Wrapped grip, collars and pommel.
            b.cylinder(0f, -.58f, 0f, .115f, .58f, darkColor, 12)
            for (i in 0..5) b.box(0f, -.27f - i * .095f, .11f, .13f, .025f, .025f, gold)
            b.cylinder(0f, -.94f, 0f, .19f, .12f, gold, 12)
            b.sphere(0f, -1.12f, 0f, .19f, bladeColor, 12, 10)
            b.sphere(0f, -.01f, .18f, .105f, gold, 12, 10)

            // Tier ornaments and a changing aura ring make higher tiers visually distinct.
            val gems = min(2 + tier / 2, 10)
            for (i in 0 until gems) {
                val y = .35f + (i % 5) * .38f
                val side = if (i % 2 == 0) -.27f else .27f
                b.sphere(side, y, .12f, .055f + (tier % 4) * .008f, if (i % 2 == 0) gold else silver, 8, 7)
            }
            if (tier >= 3) b.torus(0f, 1.1f, 0f, .42f + (tier % 4) * .045f, .025f, gold, 36, 8)
            if (tier >= 6) {
                b.torus(0f, .7f, 0f, .62f, .018f, silver, 36, 6)
                b.sphere(0f, 2.35f, .08f, .14f, gold, 12, 10)
            }
            if (tier >= 10) {
                b.sphere(-.42f, 1.55f, 0f, .11f, silver, 10, 8)
                b.sphere(.42f, 1.55f, 0f, .11f, silver, 10, 8)
            }
            val data = b.toFloatArray()
            vertexCount = data.size / 6
            mesh = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                put(data); position(0)
            }
        }
    }

    private class MeshBuilder {
        private val data = ArrayList<Float>()
        private fun vertex(x: Float, y: Float, z: Float, c: FloatArray) {
            data.add(x); data.add(y); data.add(z); data.add(c[0]); data.add(c[1]); data.add(c[2])
        }
        fun tri(a: FloatArray, b: FloatArray, c: FloatArray, color: FloatArray) {
            vertex(a[0],a[1],a[2],color); vertex(b[0],b[1],b[2],color); vertex(c[0],c[1],c[2],color)
        }
        fun quad(a: FloatArray,b: FloatArray,c: FloatArray,d: FloatArray,color: FloatArray) {
            tri(a,b,c,color); tri(a,c,d,color)
        }
        fun box(x: Float,y: Float,z: Float,hx: Float,hy: Float,hz: Float,color: FloatArray) {
            val p = arrayOf(
                floatArrayOf(x-hx,y-hy,z-hz),floatArrayOf(x+hx,y-hy,z-hz),
                floatArrayOf(x+hx,y+hy,z-hz),floatArrayOf(x-hx,y+hy,z-hz),
                floatArrayOf(x-hx,y-hy,z+hz),floatArrayOf(x+hx,y-hy,z+hz),
                floatArrayOf(x+hx,y+hy,z+hz),floatArrayOf(x-hx,y+hy,z+hz)
            )
            quad(p[0],p[1],p[2],p[3],color); quad(p[5],p[4],p[7],p[6],color)
            quad(p[4],p[0],p[3],p[7],color); quad(p[1],p[5],p[6],p[2],color)
            quad(p[3],p[2],p[6],p[7],color); quad(p[4],p[5],p[1],p[0],color)
        }
        fun prism(points: List<FloatArray>, depth: Float, front: FloatArray, side: FloatArray) {
            val f = points.map { floatArrayOf(it[0],it[1],depth) }
            val r = points.map { floatArrayOf(it[0],it[1],-depth) }
            for (i in 1 until f.size-1) tri(f[0],f[i],f[i+1],front)
            for (i in 1 until r.size-1) tri(r[0],r[i+1],r[i],side)
            for (i in f.indices) quad(f[i],f[(i+1)%f.size],r[(i+1)%r.size],r[i],side)
        }
        fun cylinder(x: Float,y: Float,z: Float,r: Float,height: Float,color: FloatArray,segments: Int) {
            for (i in 0 until segments) {
                val a=i*2.0*PI/segments; val n=(i+1)*2.0*PI/segments
                val p0=floatArrayOf(x+(cos(a)*r).toFloat(),y-height/2,z+(sin(a)*r).toFloat())
                val p1=floatArrayOf(x+(cos(n)*r).toFloat(),y-height/2,z+(sin(n)*r).toFloat())
                val p2=floatArrayOf(p1[0],y+height/2,p1[2]); val p3=floatArrayOf(p0[0],y+height/2,p0[2])
                quad(p0,p1,p2,p3,color)
                tri(floatArrayOf(x,y-height/2,z),p1,p0,color)
                tri(floatArrayOf(x,y+height/2,z),p3,p2,color)
            }
        }
        fun sphere(cx: Float,cy: Float,cz: Float,r: Float,color: FloatArray,lat: Int,lon: Int) {
            for (i in 0 until lat) for (j in 0 until lon) {
                val a0=-PI/2+i*PI/lat; val a1=-PI/2+(i+1)*PI/lat
                val b0=j*2*PI/lon; val b1=(j+1)*2*PI/lon
                fun point(a: Double,b: Double)=floatArrayOf(
                    cx+(r*cos(a)*cos(b)).toFloat(),cy+(r*sin(a)).toFloat(),cz+(r*cos(a)*sin(b)).toFloat())
                quad(point(a0,b0),point(a0,b1),point(a1,b1),point(a1,b0),color)
            }
        }
        fun torus(cx: Float,cy: Float,cz: Float,major: Float,minor: Float,color: FloatArray,majorSteps: Int,minorSteps: Int) {
            for (i in 0 until majorSteps) for (j in 0 until minorSteps) {
                fun point(a: Double,b: Double)=floatArrayOf(
                    cx+((major+minor*cos(b))*cos(a)).toFloat(),
                    cy+(minor*sin(b)).toFloat(),
                    cz+((major+minor*cos(b))*sin(a)).toFloat())
                val a0=i*2*PI/majorSteps; val a1=(i+1)*2*PI/majorSteps
                val b0=j*2*PI/minorSteps; val b1=(j+1)*2*PI/minorSteps
                quad(point(a0,b0),point(a1,b0),point(a1,b1),point(a0,b1),color)
            }
        }
        fun toFloatArray(): FloatArray = data.toFloatArray()
    }

    private companion object {
        fun Color.colorToArray(color: Int): FloatArray = floatArrayOf(
            android.graphics.Color.red(color)/255f,
            android.graphics.Color.green(color)/255f,
            android.graphics.Color.blue(color)/255f
        )
    }
}
