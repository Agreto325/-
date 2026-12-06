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
    fun setAiModel(model: LocalSwordAI) { queueEvent { rendererImpl.setAiModel(model) } }
    fun setDesignParameters(masteryRank: Int, seed: Int) {
        queueEvent { rendererImpl.setDesignParameters(masteryRank, seed) }
    }

    private class SwordRenderer(private val tierProvider: () -> Int) : GLSurfaceView.Renderer {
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
        private var builtSeed = Int.MIN_VALUE
        private var builtRank = Int.MIN_VALUE
        private var designSeed = 104729
        private var designRank = 0
        private var aiModel: LocalSwordAI? = null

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
            buildMesh(1, designSeed, designRank)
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
            if (tier != builtTier || designSeed != builtSeed || designRank != builtRank) {
                buildMesh(tier, designSeed, designRank)
            }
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
        fun setAiModel(model: LocalSwordAI) { aiModel = model; builtTier = -1 }
        fun setDesignParameters(rank: Int, seed: Int) {
            designRank = rank.coerceAtLeast(0)
            designSeed = seed
            builtTier = -1
        }

        private fun colorToArray(color: Int): FloatArray = floatArrayOf(
            Color.red(color) / 255f, Color.green(color) / 255f, Color.blue(color) / 255f
        )

        private fun buildMesh(tier: Int, seed: Int, rank: Int) {
            builtTier = tier
            builtSeed = seed
            builtRank = rank
            val b = MeshBuilder()
            val d = aiModel?.design(tier, seed + tier * 7919, rank) ?: run {
                val fallbackStage = (tier + rank / 3).coerceIn(1, 1000)
                SwordDesign(
                    (.11f + fallbackStage * .006f).coerceAtMost(.30f),
                    (1.50f + fallbackStage * .065f).coerceAtMost(3.45f),
                    .48f, .48f, (.30f + fallbackStage * .025f).coerceAtMost(.95f),
                    (.015f + fallbackStage * .006f).coerceAtMost(.22f), .5f,
                    (.38f + fallbackStage * .012f).coerceAtMost(.72f), .09f + fallbackStage * .003f,
                    if (fallbackStage >= 12) 2 else 0,
                    if (fallbackStage >= 13) 2 else 0,
                    (fallbackStage / 30f).coerceIn(.02f, .95f)
                )
            }
            val stage = (tier + rank / 3).coerceIn(1, 1000)
            val variant = kotlin.math.abs(seed % 12)
            val bladeColor = when {
                stage <= 3 -> floatArrayOf(.48f, .52f, .55f)
                stage <= 7 -> floatArrayOf(.62f, .68f, .72f)
                stage <= 14 -> floatArrayOf(.76f, .82f, .86f)
                stage <= 20 -> floatArrayOf(.72f, .80f, .92f)
                else -> colorToArray(Color.HSVToColor(floatArrayOf(((stage * 17 + variant * 31) % 360).toFloat(), .62f, 1f)))
            }
            val darkColor = if (stage <= 20) floatArrayOf(.19f, .21f, .23f)
                else colorToArray(Color.HSVToColor(floatArrayOf(((stage * 17 + variant * 31) % 360).toFloat(), .78f, .30f)))
            val leather = floatArrayOf(.24f, .14f, .09f)
            val wood = floatArrayOf(.34f, .22f, .13f)
            val silver = floatArrayOf(.82f, .86f, .88f)
            val gold = if (stage <= 7) floatArrayOf(.48f, .43f, .34f) else floatArrayOf(.78f, .66f, .40f)
            val bright = if (stage <= 20) floatArrayOf(.92f, .94f, .95f)
                else colorToArray(Color.HSVToColor(floatArrayOf(((stage * 17 + variant * 31 + 145) % 360).toFloat(), .55f, 1f)))

            val w = d.bladeWidth
            val len = d.bladeLength
            val bend = if (stage <= 7) 0f else (d.curve - .5f) * .28f
            val shoulder = w * (.55f + d.tipShape * .42f)
            val tipX = bend * .55f
            val bladePoints = bladeShape(variant, w, len, bend, shoulder, tipX)
            b.prism(bladePoints, .035f + d.ornament * .025f, bladeColor, darkColor)
            b.box(bend*.10f,len*.43f,.052f,.009f+d.ornament*.008f,len*.30f,.008f,silver)
            b.box(-w*.78f+bend*.1f,len*.43f,.046f,.007f,len*.27f,.006f,bright)
            b.box(w*.78f+bend*.1f,len*.43f,.046f,.007f,len*.27f,.006f,bright)

            val gw = d.guardWidth
            val drop = d.guardDrop
            val sweep = if (stage <= 7) 0f else (d.guardStyle - .5f) * .16f
            val guardColor = if (stage <= 7) darkColor else gold
            b.box(-gw*.43f,-.02f-drop,0f,gw*.48f,.045f,.07f,guardColor)
            b.box(gw*.43f,-.02f-drop,0f,gw*.48f,.045f,.07f,guardColor)
            if (stage > 7) {
                b.box(-gw*.68f,-.02f-drop-sweep,0f,.075f,.065f,.07f,silver)
                b.box(gw*.68f,-.02f-drop+sweep,0f,.075f,.065f,.07f,silver)
            }
            b.box(0f,-.01f,0f,.13f,.11f,.12f,darkColor)
            val gripY = -.12f - d.gripLength / 2f
            b.cylinder(0f,gripY,0f,.078f,d.gripLength,leather,12)
            for (i in 0..5) {
                val yy = -.22f - i * (d.gripLength / 6f)
                b.box(0f,yy,.079f,.085f,.009f,.012f,if (stage <= 7) wood else darkColor)
            }
            val pommelY = -.18f - d.gripLength - d.pommelSize
            b.cylinder(0f,-.18f-d.gripLength,0f,d.pommelSize*.70f,.055f,guardColor,12)
            b.sphere(0f,pommelY,0f,d.pommelSize*.82f,guardColor,12,10)

            if (stage >= 12) {
                for (i in 0 until d.gemCount.coerceAtMost(8)) {
                    val y = .35f + (i % 5) * (len * .105f)
                    val side = if (i % 2 == 0) -1f else 1f
                    val gemColor = if (i % 3 == 0) bright else if (i % 3 == 1) gold else silver
                    b.sphere(side * (w * 1.18f), y, .075f, .025f + d.ornament * .025f, gemColor, 8, 7)
                }
            }
            if (stage >= 13) {
                for (i in 0 until d.runeCount.coerceAtMost(10)) {
                    val y = .48f + i * (len * .075f)
                    val side = if (i % 2 == 0) -1f else 1f
                    b.box(side * (w * .55f), y, .062f, .012f, .028f, .008f, if (i % 2 == 0) gold else bright)
                }
            }
            if (stage >= 21) {
                b.torus(0f,len*.42f,0f,.30f+d.ornament*.16f,.012f+d.ornament*.012f,gold,32,7)
                b.torus(0f,len*.27f,0f,.42f+d.ornament*.12f,.010f,silver,32,6)
                b.sphere(0f,len*.84f,.06f,.07f+d.ornament*.05f,bright,10,8)
            }
            if (stage >= 25) {
                b.sphere(-w*1.8f,len*.58f,0f,.08f,silver,10,8)
                b.sphere(w*1.8f,len*.58f,0f,.08f,silver,10,8)
            }
            val data = b.toFloatArray()
            vertexCount = data.size / 6
            mesh = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                put(data); position(0)
            }
        }
        private fun bladeShape(variant: Int, w: Float, len: Float, bend: Float, shoulder: Float, tipX: Float): List<FloatArray> {
            fun p(x: Float, y: Float) = floatArrayOf(x, y, 0f)
            val b = bend
            return when (variant % 12) {
                0 -> listOf(p(-w,.05f),p(w,.05f),p(w*.78f+b*.15f,len*.78f),p(tipX,len),p(-w*.78f+b*.15f,len*.78f))
                1 -> listOf(p(-w,.05f),p(w,.05f),p(w*1.35f+b*.2f,len*.48f),p(w*.82f+b*.2f,len*.84f),p(tipX,len),p(-w*.82f+b*.2f,len*.84f),p(-w*1.35f+b*.2f,len*.48f))
                2 -> listOf(p(-w*.72f,.05f),p(w*.72f,.05f),p(w*.68f+b*.15f,len*.86f),p(tipX,len),p(-w*.68f+b*.15f,len*.86f))
                3 -> listOf(p(-w,.05f),p(w,.05f),p(w*1.55f+b*.2f,len*.70f),p(w*1.35f+b*.2f,len*.88f),p(tipX,len),p(-w*.75f+b*.2f,len*.82f))
                4 -> listOf(p(-w,.05f),p(w,.05f),p(w*.92f+b*.3f,len*.36f),p(w*.58f+b*.3f,len*.78f),p(tipX,len),p(-w*.55f+b*.3f,len*.73f),p(-w*.78f+b*.3f,len*.38f))
                5 -> listOf(p(-w,.05f),p(w,.05f),p(w*.65f+b*.1f,len*.55f),p(w*.95f+b*.1f,len*.77f),p(tipX,len),p(-w*.65f+b*.1f,len*.80f))
                6 -> listOf(p(-w*1.15f,.05f),p(w*1.15f,.05f),p(w*.95f+b*.1f,len*.72f),p(tipX,len),p(-w*.95f+b*.1f,len*.72f))
                7 -> listOf(p(-w,.05f),p(w,.05f),p(w*.9f+b*.2f,len*.38f),p(w*.45f+b*.2f,len*.72f),p(tipX,len),p(-w*.45f+b*.2f,len*.72f),p(-w*.9f+b*.2f,len*.38f))
                8 -> listOf(p(-w,.05f),p(w,.05f),p(w*1.2f+b*.2f,len*.82f),p(tipX,len),p(-w*.55f+b*.2f,len*.70f))
                9 -> listOf(p(-w,.05f),p(w,.05f),p(w*.7f+b*.1f,len*.26f),p(w*1.05f+b*.1f,len*.55f),p(w*.55f+b*.1f,len*.82f),p(tipX,len),p(-w*.55f+b*.1f,len*.82f),p(-w*1.05f+b*.1f,len*.55f),p(-w*.7f+b*.1f,len*.26f))
                10 -> listOf(p(-w,.05f),p(w,.05f),p(shoulder+b*.25f,len*.68f),p(tipX,len),p(-shoulder+b*.25f,len*.68f))
                else -> listOf(p(-w,.05f),p(w,.05f),p(w*.58f+b*.25f,len*.52f),p(w*.92f+b*.25f,len*.78f),p(tipX,len),p(-w*.92f+b*.25f,len*.78f),p(-w*.58f+b*.25f,len*.52f))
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

}
