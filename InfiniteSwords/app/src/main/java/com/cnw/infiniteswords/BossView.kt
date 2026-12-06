package com.cnw.infiniteswords

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.*

/** Procedural 3D boss models and combat effects rendered with OpenGL ES 2.0. */
class BossView(context: Context) : GLSurfaceView(context) {
    private val bossRenderer = BossRenderer()
    init {
        setEGLContextClientVersion(2)
        setRenderer(bossRenderer)
        renderMode = RENDERMODE_CONTINUOUSLY
        preserveEGLContextOnPause = true
    }
    fun setBoss(stage: Int) { queueEvent { bossRenderer.setBoss(stage) } }
    fun playHit() { queueEvent { bossRenderer.hit(false) } }
    fun playCritical() { queueEvent { bossRenderer.hit(true) } }
    fun playAttack() { queueEvent { bossRenderer.attack() } }
    fun playAbility(kind: String) { queueEvent { bossRenderer.ability(kind) } }
    fun pauseAnimation() { onPause() }
    fun resumeAnimation() { onResume() }

    private class BossRenderer : Renderer {
        private var program=0; private var pos=0; private var col=0; private var mvpLoc=0
        private var flashLoc=0; private var alphaLoc=0
        private var boss:FloatBuffer?=null; private var bossCount=0
        private var effect:FloatBuffer?=null; private var effectCount=0
        private var arena:FloatBuffer?=null; private var arenaCount=0
        private val projection=FloatArray(16); private val view=FloatArray(16)
        private val model=FloatArray(16); private val vp=FloatArray(16); private val mvp=FloatArray(16)
        private var stage=0; private var time=0f
        private var hitTime=0f; private var critTime=0f; private var attackTime=0f; private var effectTime=0f
        private var effectKind="ARCANE"

        override fun onSurfaceCreated(gl:javax.microedition.khronos.opengles.GL10?, config:javax.microedition.khronos.egl.EGLConfig?) {
            GLES20.glClearColor(.018f,.027f,.065f,1f)
            GLES20.glEnable(GLES20.GL_DEPTH_TEST); GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA,GLES20.GL_ONE_MINUS_SRC_ALPHA)
            val vs="""
                attribute vec3 aPosition; attribute vec3 aColor; uniform mat4 uMvp;
                varying vec3 vColor; varying float vLight;
                void main(){ gl_Position=uMvp*vec4(aPosition,1.0); vColor=aColor;
                  vec3 n=normalize(aPosition+vec3(.001,.001,.12));
                  vLight=.48+.52*max(0.0,dot(n,normalize(vec3(-.45,.75,1.0)))); }
            """.trimIndent()
            val fs="""
                precision mediump float; varying vec3 vColor; varying float vLight;
                uniform float uFlash; uniform float uAlpha;
                void main(){ vec3 c=mix(vColor*vLight,vec3(1.0,.92,.72),uFlash);
                  gl_FragColor=vec4(c,uAlpha); }
            """.trimIndent()
            program=GLES20.glCreateProgram()
            GLES20.glAttachShader(program,compile(GLES20.GL_VERTEX_SHADER,vs))
            GLES20.glAttachShader(program,compile(GLES20.GL_FRAGMENT_SHADER,fs))
            GLES20.glLinkProgram(program)
            pos=GLES20.glGetAttribLocation(program,"aPosition"); col=GLES20.glGetAttribLocation(program,"aColor")
            mvpLoc=GLES20.glGetUniformLocation(program,"uMvp")
            flashLoc=GLES20.glGetUniformLocation(program,"uFlash"); alphaLoc=GLES20.glGetUniformLocation(program,"uAlpha")
            Matrix.setLookAtM(view,0,0f,1.0f,7.8f,0f,.05f,0f,0f,1f,0f)
            buildBoss(); buildEffect("ARCANE"); buildArena()
        }
        private fun compile(type:Int,src:String):Int {
            val s=GLES20.glCreateShader(type); GLES20.glShaderSource(s,src); GLES20.glCompileShader(s)
            val ok=IntArray(1); GLES20.glGetShaderiv(s,GLES20.GL_COMPILE_STATUS,ok,0)
            if(ok[0]==0) throw IllegalStateException(GLES20.glGetShaderInfoLog(s))
            return s
        }
        override fun onSurfaceChanged(gl:javax.microedition.khronos.opengles.GL10?,w:Int,h:Int) {
            GLES20.glViewport(0,0,w,h); Matrix.perspectiveM(projection,0,39f,w.toFloat()/max(1,h),.1f,40f)
        }
        override fun onDrawFrame(gl:javax.microedition.khronos.opengles.GL10?) {
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            time+=.035f; hitTime=(hitTime-.055f).coerceAtLeast(0f); critTime=(critTime-.045f).coerceAtLeast(0f)
            attackTime=(attackTime-.035f).coerceAtLeast(0f); effectTime=(effectTime-.035f).coerceAtLeast(0f)
            Matrix.multiplyMM(vp,0,projection,0,view,0)
            Matrix.setIdentityM(model,0)
            Matrix.translateM(model,0,0f,sin(time*1.7f)*.07f,if(attackTime>0f) sin((1f-attackTime/1.1f)*PI).toFloat()*.48f else 0f)
            Matrix.rotateM(model,0,sin(time*.65f)*2.5f,0f,1f,0f)
            Matrix.rotateM(model,0,sin(time*1.3f)*2f,1f,0f,0f)
            if(attackTime>0f) {
                val strikeAngle=attackTime*when(stage){0->-24f;1->18f;2->42f;3->27f;else->-20f}
                when(stage) {
                    0->Matrix.rotateM(model,0,strikeAngle,1f,0f,0f)
                    1->Matrix.rotateM(model,0,strikeAngle,0f,1f,0f)
                    2->Matrix.rotateM(model,0,strikeAngle,0f,1f,0f)
                    3->Matrix.rotateM(model,0,strikeAngle,1f,0f,0f)
                    else->Matrix.rotateM(model,0,strikeAngle,0f,0f,1f)
                }
            }
            if(hitTime>0f||critTime>0f) Matrix.rotateM(model,0,sin(time*95f)*(hitTime+critTime)*3f,0f,0f,1f)
            draw(boss,bossCount,model,max(hitTime,critTime*1.4f).coerceIn(0f,1f),1f)
            if(effectTime>0f) {
                Matrix.setIdentityM(model,0)
                val grow=when(effectKind) { "SHIELD"->1f+(1f-effectTime/1.25f)*.45f; "HEAL"->.7f+(1f-effectTime/1.25f)*.65f; else->.75f+(1f-effectTime/1.25f)*.6f }
                Matrix.translateM(model,0,0f,.05f,.04f); Matrix.rotateM(model,0,time*40f,0f,1f,0f)
                Matrix.scaleM(model,0,grow,grow,grow)
                draw(effect,effectCount,model,0f,(effectTime/1.25f).coerceIn(0f,1f)*.88f)
            }
            Matrix.setIdentityM(model,0); draw(arena,arenaCount,model,0f,.9f)
        }
        private fun draw(buf:FloatBuffer?,count:Int,transform:FloatArray,flash:Float,alpha:Float) {
            if(buf==null||count<=0)return
            Matrix.multiplyMM(mvp,0,vp,0,transform,0)
            GLES20.glUseProgram(program); GLES20.glUniformMatrix4fv(mvpLoc,1,false,mvp,0)
            GLES20.glUniform1f(flashLoc,flash); GLES20.glUniform1f(alphaLoc,alpha)
            buf.position(0); GLES20.glEnableVertexAttribArray(pos)
            GLES20.glVertexAttribPointer(pos,3,GLES20.GL_FLOAT,false,24,buf)
            buf.position(3); GLES20.glEnableVertexAttribArray(col)
            GLES20.glVertexAttribPointer(col,3,GLES20.GL_FLOAT,false,24,buf); buf.position(0)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,count)
            GLES20.glDisableVertexAttribArray(pos); GLES20.glDisableVertexAttribArray(col)
        }
        fun setBoss(value:Int) { val n=((value%5)+5)%5; if(n!=stage){stage=n;buildBoss()} }
        fun hit(critical:Boolean) {
            if(critical){critTime=1.1f;effectKind="CRITICAL";buildEffect(effectKind);effectTime=.95f}
            else {hitTime=.7f;effectKind="HIT";buildEffect(effectKind);effectTime=.45f}
        }
        fun attack(){attackTime=1.1f}
        fun ability(kind:String) {
            effectKind=when(kind.uppercase()) { "SHIELD","AEGIS"->"SHIELD";"HEAL","VITAL"->"HEAL";"CRITICAL"->"CRITICAL";"QUICK","SLASH"->"QUICK";else->"ARCANE" }
            buildEffect(effectKind);effectTime=1.25f
        }
        private fun buildBoss() {
            val b=Mesh()
            val base=arrayOf(floatArrayOf(.42f,.50f,.63f),floatArrayOf(.16f,.53f,.52f),floatArrayOf(.36f,.25f,.62f),floatArrayOf(.66f,.27f,.20f),floatArrayOf(.30f,.43f,.68f))
            val glow=arrayOf(floatArrayOf(.95f,.64f,.30f),floatArrayOf(.25f,.92f,.83f),floatArrayOf(.70f,.42f,1f),floatArrayOf(1f,.42f,.20f),floatArrayOf(.46f,.83f,1f))
            val c=base[stage]; val a=glow[stage]; val dark=c.map{it*.4f}.toFloatArray(); val steel=floatArrayOf(.68f,.75f,.84f)
            when(stage) {
                0->{ // iron golem
                    b.sphere(0f,.12f,0f,.83f,c); b.box(0f,.15f,0f,.62f,.72f,.42f,c)
                    b.box(-.9f,.3f,0f,.34f,.42f,.4f,steel);b.box(.9f,.3f,0f,.34f,.42f,.4f,steel)
                    b.cylinder(-.46f,-.78f,0f,.22f,.72f,dark);b.cylinder(.46f,-.78f,0f,.22f,.72f,dark)
                    b.sphere(0f,1.03f,0f,.46f,steel);b.cone(-.28f,1.5f,0f,.15f,.5f,a);b.cone(.28f,1.5f,0f,.15f,.5f,a)
                    b.box(0f,.2f,.47f,.23f,.27f,.06f,a);b.sphere(-.18f,1.1f,.4f,.07f,a);b.sphere(.18f,1.1f,.4f,.07f,a)
                }
                1->{ // ash wyrm
                    for(i in 0..5)b.sphere(sin(i*.62f)*.25f,-.82f+i*.29f,0f,.38f-i*.025f,c)
                    b.sphere(.25f,.92f,0f,.46f,c);b.cone(.58f,1.02f,0f,.22f,.55f,steel)
                    b.cone(.02f,1.34f,0f,.12f,.4f,a);b.wing(-1f,.35f,-.18f,a);b.wing(1f,.35f,-.18f,a)
                    b.sphere(.42f,.98f,.39f,.075f,a);b.cone(.7f,.72f,.22f,.1f,.34f,dark)
                }
                2->{ // void titan
                    b.sphere(0f,.15f,0f,1f,dark);b.sphere(0f,.15f,.12f,.74f,c);b.sphere(0f,.15f,.78f,.33f,a)
                    b.torus(0f,.15f,0f,1.22f,.055f,a);b.torus(0f,.15f,0f,.9f,.035f,steel)
                    for(i in 0..5){val ang=i*PI.toFloat()/3f;val x=cos(ang)*.95f;val y=sin(ang)*.72f;b.sphere(x,y,0f,.2f,c);b.cone(x*1.12f,y*1.15f,0f,.12f,.48f,a)}
                    for(i in -1..1)b.tentacle(i*.42f,-.72f,.15f,if(i==0)1f else .75f,a)
                }
                3->{ // eternal dragon
                    b.sphere(0f,-.12f,0f,.76f,c);b.sphere(0f,.72f,.02f,.42f,c);b.sphere(0f,1.1f,.32f,.33f,steel)
                    b.cone(-.24f,1.46f,.25f,.13f,.46f,a);b.cone(.24f,1.46f,.25f,.13f,.46f,a)
                    b.wing(-1f,.42f,-.1f,c);b.wing(1f,.42f,-.1f,c);b.tentacle(0f,-.52f,-.08f,1.75f,a)
                    b.cylinder(-.48f,-.85f,0f,.18f,.55f,dark);b.cylinder(.48f,-.85f,0f,.18f,.55f,dark)
                    b.sphere(-.12f,1.15f,.6f,.07f,a);b.sphere(.12f,1.15f,.6f,.07f,a)
                }
                else->{ // celestial devourer
                    b.sphere(0f,.05f,0f,.9f,dark);b.sphere(0f,.05f,.08f,.73f,c)
                    for(i in -1..1){b.sphere(i*.48f,.48f,.58f,.23f,steel);b.sphere(i*.48f,.48f,.8f,.1f,a);b.tentacle(i*.42f,-.5f,.1f,1.3f,a)}
                    b.cone(-.48f,1f,0f,.12f,.4f,a);b.cone(0f,1.18f,0f,.16f,.52f,a);b.cone(.48f,1f,0f,.12f,.4f,a)
                    b.torus(0f,.05f,0f,1.04f,.045f,a)
                }
            }
            val data=b.data();bossCount=data.size/6;boss=toBuffer(data)
        }
        private fun buildEffect(kind:String) {
            val b=Mesh()
            when(kind) {
                "SHIELD"->{b.torus(0f,.05f,0f,1.25f,.075f,floatArrayOf(.2f,.75f,1f));b.sphere(0f,.05f,0f,1.08f,floatArrayOf(.12f,.4f,.9f))}
                "HEAL"->{b.torus(0f,-.5f,0f,.75f,.09f,floatArrayOf(.25f,1f,.5f));b.torus(0f,.15f,0f,1f,.045f,floatArrayOf(.55f,1f,.65f));b.sphere(0f,.1f,0f,.18f,floatArrayOf(.35f,1f,.55f))}
                "QUICK"->{b.torus(0f,.05f,.05f,.98f,.085f,floatArrayOf(1f,.72f,.28f));b.box(0f,.05f,.15f,.055f,.82f,.045f,floatArrayOf(1f,.9f,.62f))}
                "CRITICAL"->{for(i in 0..11){val q=i*PI.toFloat()/6f;b.box(cos(q)*.8f,sin(q)*.8f,.15f,.035f,.38f,.035f,floatArrayOf(1f,.78f,.24f))};b.torus(0f,.05f,.05f,.88f,.055f,floatArrayOf(1f,.9f,.4f))}
                "HIT"->b.torus(0f,.05f,.05f,.92f,.045f,floatArrayOf(1f,.45f,.35f))
                else->{b.sphere(0f,.05f,.05f,.54f,floatArrayOf(.3f,.55f,1f));b.torus(0f,.05f,0f,.95f,.055f,floatArrayOf(.35f,.78f,1f));for(i in 0..5){val q=i*PI.toFloat()/3f;b.sphere(cos(q)*.92f,.05f+sin(q)*.62f,.05f,.1f,floatArrayOf(.62f,.86f,1f))}}
            }
            val data=b.data();effectCount=data.size/6;effect=toBuffer(data)
        }
        private fun buildArena(){val b=Mesh();b.torus(0f,-1.42f,0f,2.25f,.025f,floatArrayOf(.12f,.28f,.52f));val d=b.data();arenaCount=d.size/6;arena=toBuffer(d)}
        private fun toBuffer(d:FloatArray):FloatBuffer=ByteBuffer.allocateDirect(d.size*4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply{put(d);position(0)}
    }

    private class Mesh {
        private val v=ArrayList<Float>()
        private fun vertex(p:FloatArray,c:FloatArray){p.forEach{v.add(it)};c.forEach{v.add(it)}}
        fun tri(a:FloatArray,b:FloatArray,c:FloatArray,k:FloatArray){vertex(a,k);vertex(b,k);vertex(c,k)}
        fun quad(a:FloatArray,b:FloatArray,c:FloatArray,d:FloatArray,k:FloatArray){tri(a,b,c,k);tri(a,c,d,k)}
        fun box(x:Float,y:Float,z:Float,hx:Float,hy:Float,hz:Float,k:FloatArray){
            val p=arrayOf(floatArrayOf(x-hx,y-hy,z-hz),floatArrayOf(x+hx,y-hy,z-hz),floatArrayOf(x+hx,y+hy,z-hz),floatArrayOf(x-hx,y+hy,z-hz),floatArrayOf(x-hx,y-hy,z+hz),floatArrayOf(x+hx,y-hy,z+hz),floatArrayOf(x+hx,y+hy,z+hz),floatArrayOf(x-hx,y+hy,z+hz))
            quad(p[0],p[1],p[2],p[3],k);quad(p[5],p[4],p[7],p[6],k);quad(p[4],p[0],p[3],p[7],k);quad(p[1],p[5],p[6],p[2],k);quad(p[3],p[2],p[6],p[7],k);quad(p[4],p[5],p[1],p[0],k)
        }
        fun sphere(x:Float,y:Float,z:Float,r:Float,k:FloatArray){
            for(i in 0 until 12)for(j in 0 until 18){val a=-PI/2+i*PI/12;val aa=-PI/2+(i+1)*PI/12;val q=j*2*PI/18;val qq=(j+1)*2*PI/18
                fun p(t:Double,u:Double)=floatArrayOf(x+(r*cos(t)*cos(u)).toFloat(),y+(r*sin(t)).toFloat(),z+(r*cos(t)*sin(u)).toFloat())
                quad(p(a,q),p(a,qq),p(aa,qq),p(aa,q),k)}
        }
        fun cylinder(x:Float,y:Float,z:Float,r:Float,h:Float,k:FloatArray) {
            for(i in 0 until 10) {
                val a=i*2*PI/10; val q=(i+1)*2*PI/10
                val p0=floatArrayOf(x+(cos(a)*r).toFloat(),y-h/2,z+(sin(a)*r).toFloat())
                val p1=floatArrayOf(x+(cos(q)*r).toFloat(),y-h/2,z+(sin(q)*r).toFloat())
                val p2=floatArrayOf(p1[0],y+h/2,p1[2]); val p3=floatArrayOf(p0[0],y+h/2,p0[2])
                quad(p0,p1,p2,p3,k)
            }
        }
        fun cone(x:Float,y:Float,z:Float,r:Float,h:Float,k:FloatArray) {
            val tip=floatArrayOf(x,y+h/2,z)
            for(i in 0 until 9) {
                val a=i*2*PI/9; val q=(i+1)*2*PI/9
                val p0=floatArrayOf(x+(cos(a)*r).toFloat(),y-h/2,z+(sin(a)*r).toFloat())
                val p1=floatArrayOf(x+(cos(q)*r).toFloat(),y-h/2,z+(sin(q)*r).toFloat())
                tri(p0,p1,tip,k)
            }
        }
        fun torus(x:Float,y:Float,z:Float,r:Float,t:Float,k:FloatArray) {
            for(i in 0 until 36) for(j in 0 until 8) {
                fun point(a:Double,b:Double):FloatArray = floatArrayOf(
                    x+((r+t*cos(b))*cos(a)).toFloat(),
                    y+(t*sin(b)).toFloat(),
                    z+((r+t*cos(b))*sin(a)).toFloat()
                )
                val a=i*2*PI/36; val aa=(i+1)*2*PI/36
                val b=j*2*PI/8; val bb=(j+1)*2*PI/8
                quad(point(a,b),point(aa,b),point(aa,bb),point(a,bb),k)
            }
        }
        fun wing(s:Float,x:Float,z:Float,k:FloatArray){val root=floatArrayOf(s*.28f,.28f,z);val tip=floatArrayOf(s*1.65f,1.05f,z-.12f);val low=floatArrayOf(s*1.25f,-.25f,z+.08f);val inner=floatArrayOf(s*.55f,-.1f,z+.12f);tri(root,tip,low,k);tri(root,low,inner,k)}
        fun tentacle(x:Float,y:Float,z:Float,len:Float,k:FloatArray){var px=x;var py=y;for(i in 0..4){val nx=x+sin(i*.7f)*.38f;val ny=y-len*(i+1)/5f;cylinder((px+nx)/2f,(py+ny)/2f,z,.07f,hypot(nx-px,ny-py)+.06f,k);px=nx;py=ny};sphere(px,py,z,.08f,k)}
        fun data()=v.toFloatArray()
    }
}
