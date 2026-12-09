package com.cnw.infiniteswords

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.*
import kotlin.random.Random

/**
 * Deterministic procedural 3D boss, animated attacks and a generated dungeon scene.
 * A boss mesh is rebuilt only when a new encounter is selected, never on a hit.
 */
class BossView(context: Context) : GLSurfaceView(context) {
    private val bossRenderer = BossRenderer()

    init {
        setEGLContextClientVersion(2)
        setRenderer(bossRenderer)
        renderMode = RENDERMODE_CONTINUOUSLY
        preserveEGLContextOnPause = true
    }

    fun setBoss(seed: Int, archetype: Int, biome: Int) {
        queueEvent { bossRenderer.setBoss(seed, archetype, biome) }
    }
    fun playPlayerAttack(kind: String, critical: Boolean) {
        queueEvent { bossRenderer.playerAttack(kind, critical) }
    }
    fun playBossAttack(kind: String) {
        queueEvent { bossRenderer.bossAttack(kind) }
    }
    fun playAbility(kind: String) {
        queueEvent { bossRenderer.playerAttack(kind, false) }
    }
    fun pauseAnimation() = onPause()
    fun resumeAnimation() = onResume()

    private class BossRenderer : Renderer {
        private var program = 0
        private var positionAttribute = 0
        private var colorAttribute = 0
        private var mvpUniform = 0
        private var flashUniform = 0
        private var alphaUniform = 0

        private var bossBuffer: FloatBuffer? = null
        private var bossVertexCount = 0
        private var dungeonBuffer: FloatBuffer? = null
        private var dungeonVertexCount = 0
        private var floorBuffer: FloatBuffer? = null
        private var floorVertexCount = 0
        private var playerEffectBuffer: FloatBuffer? = null
        private var playerEffectCount = 0
        private var criticalBuffer: FloatBuffer? = null
        private var criticalCount = 0
        private var bossAttackBuffer: FloatBuffer? = null
        private var bossAttackCount = 0

        private val projection = FloatArray(16)
        private val view = FloatArray(16)
        private val model = FloatArray(16)
        private val viewProjection = FloatArray(16)
        private val mvp = FloatArray(16)

        private var encounterSeed = 0
        private var archetype = 0
        private var biome = 0
        private var attackStyle = "SLAM"
        private var time = 0f
        private var hitTime = 0f
        private var criticalTime = 0f
        private var enemyAttackTime = 0f
        private var playerEffectTime = 0f
        private var playerEffectKind = "QUICK"

        private val biomeBackgrounds = arrayOf(
            floatArrayOf(.018f, .045f, .065f, 1f),
            floatArrayOf(.075f, .025f, .018f, 1f),
            floatArrayOf(.018f, .045f, .09f, 1f),
            floatArrayOf(.045f, .025f, .09f, 1f),
            floatArrayOf(.025f, .018f, .06f, 1f),
            floatArrayOf(.018f, .055f, .035f, 1f),
            floatArrayOf(.075f, .055f, .018f, 1f),
            floatArrayOf(.012f, .025f, .075f, 1f)
        )

        override fun onSurfaceCreated(
            gl: javax.microedition.khronos.opengles.GL10?,
            config: javax.microedition.khronos.egl.EGLConfig?
        ) {
            GLES20.glClearColor(.018f, .027f, .065f, 1f)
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
                    vec3 normalHint = normalize(aPosition + vec3(.001, .001, .12));
                    vLight = .48 + .52 * max(0.0, dot(normalHint, normalize(vec3(-.45, .75, 1.0))));
                }
            """.trimIndent()
            val fragmentShader = """
                precision mediump float;
                varying vec3 vColor;
                varying float vLight;
                uniform float uFlash;
                uniform float uAlpha;
                void main() {
                    vec3 lit = vColor * vLight;
                    vec3 color = mix(lit, vec3(1.0, .93, .78), uFlash);
                    gl_FragColor = vec4(color, uAlpha);
                }
            """.trimIndent()

            program = GLES20.glCreateProgram()
            GLES20.glAttachShader(program, compile(GLES20.GL_VERTEX_SHADER, vertexShader))
            GLES20.glAttachShader(program, compile(GLES20.GL_FRAGMENT_SHADER, fragmentShader))
            GLES20.glLinkProgram(program)
            val linked = IntArray(1)
            GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linked, 0)
            if (linked[0] == 0) throw IllegalStateException(GLES20.glGetProgramInfoLog(program))

            positionAttribute = GLES20.glGetAttribLocation(program, "aPosition")
            colorAttribute = GLES20.glGetAttribLocation(program, "aColor")
            mvpUniform = GLES20.glGetUniformLocation(program, "uMvp")
            flashUniform = GLES20.glGetUniformLocation(program, "uFlash")
            alphaUniform = GLES20.glGetUniformLocation(program, "uAlpha")

            Matrix.setLookAtM(view, 0, 0f, .8f, 7.7f, 0f, -.05f, 0f, 0f, 1f, 0f)
            rebuildScene()
        }

        private fun compile(type: Int, source: String): Int {
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, source)
            GLES20.glCompileShader(shader)
            val status = IntArray(1)
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
            if (status[0] == 0) throw IllegalStateException(GLES20.glGetShaderInfoLog(shader))
            return shader
        }

        override fun onSurfaceChanged(gl: javax.microedition.khronos.opengles.GL10?, width: Int, height: Int) {
            GLES20.glViewport(0, 0, width, height)
            Matrix.perspectiveM(projection, 0, 39f, width.toFloat() / max(1, height), .1f, 40f)
        }

        override fun onDrawFrame(gl: javax.microedition.khronos.opengles.GL10?) {
            val clear = biomeBackgrounds[biome.coerceIn(0, biomeBackgrounds.lastIndex)]
            GLES20.glClearColor(clear[0], clear[1], clear[2], clear[3])
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

            time += .026f
            hitTime = (hitTime - .055f).coerceAtLeast(0f)
            criticalTime = (criticalTime - .045f).coerceAtLeast(0f)
            enemyAttackTime = (enemyAttackTime - .035f).coerceAtLeast(0f)
            playerEffectTime = (playerEffectTime - .035f).coerceAtLeast(0f)

            Matrix.multiplyMM(viewProjection, 0, projection, 0, view, 0)

            // Dungeon scenery is drawn first and remains behind the boss model.
            Matrix.setIdentityM(model, 0)
            draw(dungeonBuffer, dungeonVertexCount, model, 0f, 1f)
            draw(floorBuffer, floorVertexCount, model, 0f, .95f)

            Matrix.setIdentityM(model, 0)
            val bob = sin(time * 1.55f) * .065f
            Matrix.translateM(model, 0, 0f, bob.toFloat(), 0f)
            Matrix.rotateM(model, 0, sin(time * .62f) * 2.2f, 0f, 1f, 0f)
            Matrix.rotateM(model, 0, sin(time * 1.1f) * 1.4f, 1f, 0f, 0f)

            if (enemyAttackTime > 0f) {
                val progress = 1f - enemyAttackTime / 1.05f
                val pulse = sin(progress * PI).toFloat()
                when (attackStyle) {
                    "SLAM", "CRUSH" -> {
                        Matrix.translateM(model, 0, 0f, pulse * .32f, pulse * .08f)
                        Matrix.rotateM(model, 0, -pulse * 13f, 1f, 0f, 0f)
                    }
                    "CHARGE", "DIVE" -> {
                        Matrix.translateM(model, 0, 0f, pulse * .04f, pulse * .58f)
                        Matrix.rotateM(model, 0, pulse * 8f, 0f, 1f, 0f)
                    }
                    "SWEEP", "TAIL" -> Matrix.rotateM(model, 0, pulse * 28f, 0f, 1f, 0f)
                    "BLAST", "RIFT" -> Matrix.scaleM(model, 0, 1f + pulse * .12f, 1f + pulse * .12f, 1f + pulse * .12f)
                    "ROAR", "SPIKES" -> Matrix.rotateM(model, 0, sin(time * 80f) * pulse * 5f, 0f, 0f, 1f)
                    else -> Matrix.translateM(model, 0, 0f, pulse * .2f, 0f)
                }
            }
            if (hitTime > 0f || criticalTime > 0f) {
                val shake = sin(time * 95f) * (hitTime + criticalTime) * 2.8f
                Matrix.rotateM(model, 0, shake, 0f, 0f, 1f)
            }
            val flash = max(hitTime * .35f, criticalTime * 1.2f).coerceIn(0f, 1f)
            draw(bossBuffer, bossVertexCount, model, flash, 1f)

            if (playerEffectTime > 0f) {
                Matrix.setIdentityM(model, 0)
                val elapsed = 1f - playerEffectTime / 1.05f
                val scale = when (playerEffectKind) {
                    "SHIELD" -> 1f + elapsed * .36f
                    "HEAL" -> .72f + elapsed * .62f
                    else -> .76f + elapsed * .5f
                }
                Matrix.translateM(model, 0, 0f, .02f, .12f)
                Matrix.rotateM(model, 0, time * 48f, 0f, 1f, 0f)
                Matrix.scaleM(model, 0, scale, scale, scale)
                draw(playerEffectBuffer, playerEffectCount, model, 0f, (playerEffectTime / 1.05f).coerceIn(0f, 1f) * .9f)
            }
            if (criticalTime > 0f) {
                Matrix.setIdentityM(model, 0)
                val pulse = 1f + (1f - criticalTime / 1.15f) * .6f
                Matrix.scaleM(model, 0, pulse, pulse, pulse)
                draw(criticalBuffer, criticalCount, model, .15f, (criticalTime / 1.15f).coerceIn(0f, 1f))
            }
            if (enemyAttackTime > 0f) {
                Matrix.setIdentityM(model, 0)
                val pulse = 1f + (1f - enemyAttackTime / 1.05f) * .55f
                Matrix.translateM(model, 0, 0f, -.12f, .05f)
                Matrix.scaleM(model, 0, pulse, pulse, pulse)
                draw(bossAttackBuffer, bossAttackCount, model, 0f, (enemyAttackTime / 1.05f).coerceIn(0f, 1f) * .9f)
            }
        }

        private fun draw(buffer: FloatBuffer?, count: Int, transform: FloatArray, flash: Float, alpha: Float) {
            if (buffer == null || count <= 0) return
            Matrix.multiplyMM(mvp, 0, viewProjection, 0, transform, 0)
            GLES20.glUseProgram(program)
            GLES20.glUniformMatrix4fv(mvpUniform, 1, false, mvp, 0)
            GLES20.glUniform1f(flashUniform, flash)
            GLES20.glUniform1f(alphaUniform, alpha.coerceIn(0f, 1f))

            buffer.position(0)
            GLES20.glEnableVertexAttribArray(positionAttribute)
            GLES20.glVertexAttribPointer(positionAttribute, 3, GLES20.GL_FLOAT, false, 24, buffer)
            buffer.position(3)
            GLES20.glEnableVertexAttribArray(colorAttribute)
            GLES20.glVertexAttribPointer(colorAttribute, 3, GLES20.GL_FLOAT, false, 24, buffer)
            buffer.position(0)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count)
            GLES20.glDisableVertexAttribArray(positionAttribute)
            GLES20.glDisableVertexAttribArray(colorAttribute)
        }

        fun setBoss(seed: Int, bossArchetype: Int, bossBiome: Int) {
            if (seed == encounterSeed && bossArchetype == archetype && bossBiome == biome) return
            encounterSeed = seed
            archetype = bossArchetype.coerceIn(0, 11)
            biome = bossBiome.coerceIn(0, biomeBackgrounds.lastIndex)
            hitTime = 0f
            criticalTime = 0f
            enemyAttackTime = 0f
            playerEffectTime = 0f
            rebuildScene()
        }

        fun playerAttack(kind: String, critical: Boolean) {
            playerEffectKind = when (kind.uppercase()) {
                "ARCANE", "SECRET", "MAGIC" -> "ARCANE"
                "SHIELD", "AEGIS" -> "SHIELD"
                "HEAL", "VITAL" -> "HEAL"
                "CRITICAL" -> "CRITICAL"
                else -> "QUICK"
            }
            playerEffectBuffer = buildPlayerEffect(playerEffectKind)
            playerEffectCount = playerEffectBuffer?.limit()?.div(6) ?: 0
            playerEffectTime = if (playerEffectKind == "HEAL" || playerEffectKind == "SHIELD") 1.05f else .82f
            hitTime = .46f
            if (critical) criticalTime = 1.15f
        }

        fun bossAttack(style: String) {
            attackStyle = style.uppercase()
            enemyAttackTime = 1.05f
        }

        private fun rebuildScene() {
            val random = Random(encounterSeed)
            val palette = palettes[biome]
            fun tint(color: FloatArray, amount: Float): FloatArray =
                color.map { (it * amount).coerceIn(.02f, 1f) }.toFloatArray()
            val primary = tint(palette[0], .86f + random.nextFloat() * .28f)
            val secondary = palette[1]
            val glow = palette[2]
            val dark = tint(primary, .34f)
            val metal = floatArrayOf(.62f, .70f, .78f)

            val boss = Mesh()
            val bodyScale = .88f + random.nextFloat() * .26f
            when (archetype) {
                0 -> { // armored golem
                    boss.box(0f, .12f, 0f, .64f * bodyScale, .72f * bodyScale, .42f, primary)
                    boss.sphere(0f, 1.03f, .05f, .42f * bodyScale, metal)
                    boss.cylinder(-.46f, -.72f, 0f, .22f, .78f, dark)
                    boss.cylinder(.46f, -.72f, 0f, .22f, .78f, dark)
                    boss.box(-.92f, .28f, 0f, .31f, .38f, .34f, secondary)
                    boss.box(.92f, .28f, 0f, .31f, .38f, .34f, secondary)
                    boss.box(0f, .2f, .45f, .22f, .25f, .06f, glow)
                    boss.cone(-.25f, 1.43f, 0f, .14f, .43f, glow)
                    boss.cone(.25f, 1.43f, 0f, .14f, .43f, glow)
                }
                1 -> { // segmented wyrm
                    for (i in 0..6) boss.sphere(sin(i * .6f) * .28f, -.94f + i * .29f, 0f, .36f - i * .022f, primary)
                    boss.sphere(.23f, .92f, .04f, .45f, secondary)
                    boss.cone(.58f, 1.0f, .02f, .2f, .5f, glow)
                    boss.wing(-1f, .35f, -.15f, secondary); boss.wing(1f, .35f, -.15f, secondary)
                    boss.cone(.05f, 1.38f, 0f, .13f, .38f, glow)
                }
                2 -> { // many-legged aberration
                    boss.sphere(0f, .22f, 0f, .72f, dark)
                    boss.sphere(0f, .28f, .48f, .47f, primary)
                    boss.sphere(0f, .35f, .86f, .2f, glow)
                    for (side in -1..1) for (row in 0..1) {
                        val x = side * (1.05f + row * .12f)
                        val y = .2f - row * .55f
                        boss.tentacle(x, y, -.05f, .92f + random.nextFloat() * .42f, secondary)
                    }
                    boss.cone(-.28f, .82f, .2f, .12f, .42f, glow)
                    boss.cone(.28f, .82f, .2f, .12f, .42f, glow)
                }
                3 -> { // winged dragon
                    boss.sphere(0f, -.05f, 0f, .7f, primary)
                    boss.sphere(0f, .72f, .1f, .42f, secondary)
                    boss.sphere(0f, 1.02f, .43f, .29f, metal)
                    boss.wing(-1f, .48f, -.14f, primary); boss.wing(1f, .48f, -.14f, primary)
                    boss.cone(-.25f, 1.48f, .25f, .14f, .45f, glow)
                    boss.cone(.25f, 1.48f, .25f, .14f, .45f, glow)
                    boss.tentacle(0f, -.46f, -.08f, 1.4f, dark)
                }
                4 -> { // crystal elemental
                    boss.sphere(0f, .12f, 0f, .72f, dark)
                    boss.sphere(0f, .18f, .22f, .52f, primary)
                    boss.cone(0f, 1.22f, .1f, .36f, 1.0f, glow)
                    for (i in 0..6) {
                        val angle = i * PI.toFloat() / 3.5f
                        boss.cone(cos(angle) * .78f, sin(angle) * .72f, .12f, .13f, .52f, secondary)
                    }
                    boss.torus(0f, .08f, 0f, 1.02f, .045f, glow)
                }
                5 -> { // horned brute
                    boss.sphere(0f, -.08f, 0f, .84f, primary)
                    boss.box(0f, .05f, .28f, .64f, .63f, .35f, secondary)
                    boss.sphere(0f, .86f, .12f, .43f, dark)
                    boss.cone(-.52f, 1.17f, .1f, .2f, .68f, glow)
                    boss.cone(.52f, 1.17f, .1f, .2f, .68f, glow)
                    boss.cylinder(-.82f, -.42f, 0f, .2f, .7f, metal)
                    boss.cylinder(.82f, -.42f, 0f, .2f, .7f, metal)
                }
                6 -> { // floating wraith
                    boss.sphere(0f, .3f, 0f, .76f, dark)
                    boss.sphere(0f, .42f, .48f, .36f, primary)
                    boss.torus(0f, .1f, 0f, .95f, .06f, glow)
                    for (i in 0..5) {
                        val angle = i * PI.toFloat() / 3f
                        boss.tentacle(cos(angle) * .55f, sin(angle) * .45f, .05f, 1.18f + random.nextFloat() * .4f, secondary)
                    }
                    boss.sphere(-.14f, .47f, .77f, .07f, glow)
                    boss.sphere(.14f, .47f, .77f, .07f, glow)
                }
                7 -> { // armored beetle
                    boss.sphere(0f, .12f, 0f, .9f, primary)
                    boss.sphere(0f, .34f, .36f, .62f, secondary)
                    boss.cone(0f, 1.15f, .5f, .18f, .58f, glow)
                    for (side in -1..1) {
                        boss.cylinder(side * .92f, -.58f, 0f, .13f, .86f, dark)
                        boss.cone(side * 1.0f, .1f, .28f, .15f, .5f, metal)
                    }
                }
                8 -> { // hydra
                    boss.sphere(0f, -.12f, 0f, .78f, primary)
                    for (neck in -1..1) {
                        boss.cylinder(neck * .42f, .55f, 0f, .16f, 1.15f, secondary)
                        boss.sphere(neck * .42f, 1.12f, .12f, .27f, primary)
                        boss.cone(neck * .42f - .13f, 1.4f, .12f, .08f, .3f, glow)
                        boss.cone(neck * .42f + .13f, 1.4f, .12f, .08f, .3f, glow)
                    }
                }
                9 -> { // abyssal sentinel
                    boss.sphere(0f, .1f, 0f, .78f, dark)
                    boss.box(0f, .1f, .08f, .65f, .78f, .32f, primary)
                    boss.torus(0f, .12f, .42f, .65f, .055f, glow)
                    boss.box(-.92f, .24f, .1f, .25f, .48f, .24f, secondary)
                    boss.box(.92f, .24f, .1f, .25f, .48f, .24f, secondary)
                    boss.cone(0f, 1.32f, .08f, .18f, .56f, glow)
                }
                10 -> { // spider queen
                    boss.sphere(0f, .18f, 0f, .58f, dark)
                    boss.sphere(0f, .72f, .22f, .43f, primary)
                    for (side in -1..1) {
                        boss.tentacle(side * .48f, .28f, 0f, 1.4f, secondary)
                        boss.tentacle(side * .48f, -.12f, -.16f, 1.0f, glow)
                    }
                    boss.sphere(-.13f, .78f, .58f, .07f, glow)
                    boss.sphere(.13f, .78f, .58f, .07f, glow)
                }
                else -> { // astral colossus
                    boss.sphere(0f, .16f, 0f, .96f, primary)
                    boss.box(0f, .15f, 0f, .66f, .75f, .44f, secondary)
                    boss.torus(0f, .18f, 0f, 1.2f, .055f, glow)
                    for (i in 0..4) {
                        val angle = i * PI.toFloat() / 2.5f
                        boss.cone(cos(angle) * .8f, sin(angle) * .9f, .1f, .13f, .52f, glow)
                    }
                }
            }

            // Randomized armor plates, spikes, eyes and floating shards make each encounter distinct.
            repeat(3 + random.nextInt(5)) {
                val side = if (random.nextBoolean()) 1f else -1f
                val x = side * (.28f + random.nextFloat() * .88f)
                val y = -.48f + random.nextFloat() * 1.5f
                val z = .35f + random.nextFloat() * .18f
                boss.cone(x, y, z, .065f + random.nextFloat() * .09f, .25f + random.nextFloat() * .42f, if (it % 2 == 0) glow else metal)
            }
            repeat(2 + random.nextInt(4)) {
                val x = (random.nextFloat() - .5f) * 1.9f
                val y = .25f + random.nextFloat() * 1.3f
                boss.sphere(x, y, -.12f, .045f + random.nextFloat() * .075f, glow)
            }

            val bossData = boss.data()
            bossVertexCount = bossData.size / 6
            bossBuffer = toBuffer(bossData)

            val dungeon = Mesh()
            val wall = palette[0].map { (it * .48f).coerceIn(.02f, .7f) }.toFloatArray()
            val stone = palette[1].map { (it * .56f).coerceIn(.02f, .8f) }.toFloatArray()
            val runes = palette[2]
            dungeon.box(0f, .05f, -2.35f, 3.75f, 2.15f, .13f, wall)
            dungeon.box(-2.2f, -.3f, -1.65f, .32f, 1.45f, .34f, stone)
            dungeon.box(2.2f, -.3f, -1.65f, .32f, 1.45f, .34f, stone)
            dungeon.cylinder(-2.2f, -.1f, -1.3f, .25f, 2.4f, runes)
            dungeon.cylinder(2.2f, -.1f, -1.3f, .25f, 2.4f, runes)
            dungeon.torus(0f, 1.5f, -2.18f, 1.35f, .045f, runes)
            repeat(7) {
                val x = -2.6f + it * .86f
                dungeon.cone(x, -1.0f + (it % 2) * .22f, -1.05f, .16f, .58f, stone)
            }
            val dungeonData = dungeon.data()
            dungeonVertexCount = dungeonData.size / 6
            dungeonBuffer = toBuffer(dungeonData)

            val floor = Mesh()
            floor.box(0f, -1.57f, -.25f, 3.35f, .13f, 2.1f, wall)
            floor.torus(0f, -1.39f, 0f, 2.32f, .025f, runes)
            floor.torus(0f, -1.38f, 0f, 1.64f, .018f, stone)
            val floorData = floor.data()
            floorVertexCount = floorData.size / 6
            floorBuffer = toBuffer(floorData)

            playerEffectBuffer = buildPlayerEffect("QUICK")
            playerEffectCount = playerEffectBuffer?.limit()?.div(6) ?: 0
            criticalBuffer = buildCriticalEffect()
            criticalCount = criticalBuffer?.limit()?.div(6) ?: 0
            bossAttackBuffer = buildBossAttackEffect()
            bossAttackCount = bossAttackBuffer?.limit()?.div(6) ?: 0
        }

        private fun buildPlayerEffect(kind: String): FloatBuffer? {
            val mesh = Mesh()
            when (kind) {
                "ARCANE" -> {
                    mesh.sphere(0f, .08f, .12f, .48f, floatArrayOf(.32f, .58f, 1f))
                    mesh.torus(0f, .08f, 0f, .92f, .065f, floatArrayOf(.35f, .8f, 1f))
                    repeat(8) { i ->
                        val angle = i * PI.toFloat() / 4f
                        mesh.sphere(cos(angle) * .9f, .08f + sin(angle) * .68f, .06f, .1f, floatArrayOf(.65f, .9f, 1f))
                    }
                }
                "SHIELD" -> {
                    mesh.torus(0f, .05f, 0f, 1.24f, .08f, floatArrayOf(.2f, .75f, 1f))
                    mesh.sphere(0f, .05f, 0f, 1.02f, floatArrayOf(.1f, .38f, .88f))
                }
                "HEAL" -> {
                    mesh.torus(0f, -.5f, 0f, .76f, .09f, floatArrayOf(.25f, 1f, .5f))
                    mesh.torus(0f, .15f, 0f, 1.0f, .05f, floatArrayOf(.55f, 1f, .65f))
                    mesh.sphere(0f, .08f, 0f, .18f, floatArrayOf(.35f, 1f, .55f))
                }
                else -> {
                    mesh.torus(0f, .05f, .08f, .95f, .085f, floatArrayOf(1f, .72f, .28f))
                    mesh.box(0f, .05f, .18f, .07f, .86f, .055f, floatArrayOf(1f, .92f, .66f))
                    mesh.box(-.55f, .12f, .12f, .045f, .52f, .04f, floatArrayOf(1f, .52f, .22f))
                    mesh.box(.55f, .12f, .12f, .045f, .52f, .04f, floatArrayOf(1f, .52f, .22f))
                }
            }
            return toBuffer(mesh.data())
        }

        private fun buildCriticalEffect(): FloatBuffer? {
            val mesh = Mesh()
            for (i in 0..15) {
                val angle = i * PI.toFloat() / 8f
                mesh.box(cos(angle) * .84f, sin(angle) * .84f, .22f, .035f, .42f, .035f, floatArrayOf(1f, .78f, .2f))
            }
            mesh.torus(0f, .05f, .12f, .88f, .065f, floatArrayOf(1f, .94f, .48f))
            return toBuffer(mesh.data())
        }

        private fun buildBossAttackEffect(): FloatBuffer? {
            val mesh = Mesh()
            mesh.torus(0f, -.05f, .04f, 1.12f, .07f, floatArrayOf(1f, .28f, .22f))
            mesh.box(0f, -.05f, .12f, .045f, .68f, .04f, floatArrayOf(1f, .47f, .24f))
            return toBuffer(mesh.data())
        }

        private fun toBuffer(data: FloatArray): FloatBuffer =
            ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                put(data)
                position(0)
            }

        companion object {
            private val palettes = arrayOf(
                arrayOf(floatArrayOf(.31f, .42f, .55f), floatArrayOf(.48f, .57f, .68f), floatArrayOf(.28f, .82f, .72f)),
                arrayOf(floatArrayOf(.58f, .19f, .12f), floatArrayOf(.8f, .35f, .16f), floatArrayOf(1f, .57f, .16f)),
                arrayOf(floatArrayOf(.17f, .34f, .58f), floatArrayOf(.35f, .64f, .82f), floatArrayOf(.5f, .86f, 1f)),
                arrayOf(floatArrayOf(.34f, .21f, .55f), floatArrayOf(.57f, .42f, .78f), floatArrayOf(.83f, .62f, 1f)),
                arrayOf(floatArrayOf(.22f, .18f, .38f), floatArrayOf(.43f, .28f, .58f), floatArrayOf(.81f, .43f, 1f)),
                arrayOf(floatArrayOf(.15f, .35f, .22f), floatArrayOf(.32f, .53f, .27f), floatArrayOf(.49f, .9f, .45f)),
                arrayOf(floatArrayOf(.48f, .37f, .18f), floatArrayOf(.72f, .57f, .29f), floatArrayOf(1f, .78f, .32f)),
                arrayOf(floatArrayOf(.12f, .21f, .48f), floatArrayOf(.25f, .38f, .7f), floatArrayOf(.32f, .74f, 1f))
            )
        }
    }

    private class Mesh {
        private val vertices = ArrayList<Float>()

        private fun vertex(position: FloatArray, color: FloatArray) {
            position.forEach { vertices.add(it) }
            color.forEach { vertices.add(it) }
        }
        fun tri(a: FloatArray, b: FloatArray, c: FloatArray, color: FloatArray) {
            vertex(a, color); vertex(b, color); vertex(c, color)
        }
        fun quad(a: FloatArray, b: FloatArray, c: FloatArray, d: FloatArray, color: FloatArray) {
            tri(a, b, c, color); tri(a, c, d, color)
        }
        fun box(x: Float, y: Float, z: Float, hx: Float, hy: Float, hz: Float, color: FloatArray) {
            val p = arrayOf(
                floatArrayOf(x-hx,y-hy,z-hz), floatArrayOf(x+hx,y-hy,z-hz),
                floatArrayOf(x+hx,y+hy,z-hz), floatArrayOf(x-hx,y+hy,z-hz),
                floatArrayOf(x-hx,y-hy,z+hz), floatArrayOf(x+hx,y-hy,z+hz),
                floatArrayOf(x+hx,y+hy,z+hz), floatArrayOf(x-hx,y+hy,z+hz)
            )
            quad(p[0],p[1],p[2],p[3],color); quad(p[5],p[4],p[7],p[6],color)
            quad(p[4],p[0],p[3],p[7],color); quad(p[1],p[5],p[6],p[2],color)
            quad(p[3],p[2],p[6],p[7],color); quad(p[4],p[5],p[1],p[0],color)
        }
        fun sphere(x: Float, y: Float, z: Float, radius: Float, color: FloatArray) {
            for (i in 0 until 10) for (j in 0 until 16) {
                val a = -PI/2 + i*PI/10; val aa = -PI/2 + (i+1)*PI/10
                val q = j*2*PI/16; val qq = (j+1)*2*PI/16
                fun p(t: Double, u: Double) = floatArrayOf(
                    x + (radius*cos(t)*cos(u)).toFloat(),
                    y + (radius*sin(t)).toFloat(),
                    z + (radius*cos(t)*sin(u)).toFloat()
                )
                quad(p(a,q), p(a,qq), p(aa,qq), p(aa,q), color)
            }
        }
        fun cylinder(x: Float, y: Float, z: Float, radius: Float, height: Float, color: FloatArray) {
            for (i in 0 until 12) {
                val a = i*2*PI/12; val b = (i+1)*2*PI/12
                val p0 = floatArrayOf(x+(cos(a)*radius).toFloat(), y-height/2, z+(sin(a)*radius).toFloat())
                val p1 = floatArrayOf(x+(cos(b)*radius).toFloat(), y-height/2, z+(sin(b)*radius).toFloat())
                val p2 = floatArrayOf(p1[0],y+height/2,p1[2]); val p3 = floatArrayOf(p0[0],y+height/2,p0[2])
                quad(p0,p1,p2,p3,color)
            }
        }
        fun cone(x: Float, y: Float, z: Float, radius: Float, height: Float, color: FloatArray) {
            val tip = floatArrayOf(x,y+height/2,z)
            for (i in 0 until 12) {
                val a = i*2*PI/12; val b = (i+1)*2*PI/12
                val p0 = floatArrayOf(x+(cos(a)*radius).toFloat(),y-height/2,z+(sin(a)*radius).toFloat())
                val p1 = floatArrayOf(x+(cos(b)*radius).toFloat(),y-height/2,z+(sin(b)*radius).toFloat())
                tri(p0,p1,tip,color)
            }
        }
        fun torus(x: Float, y: Float, z: Float, radius: Float, thickness: Float, color: FloatArray) {
            for (i in 0 until 32) for (j in 0 until 8) {
                fun point(a: Double, b: Double) = floatArrayOf(
                    x+((radius+thickness*cos(b))*cos(a)).toFloat(),
                    y+(thickness*sin(b)).toFloat(),
                    z+((radius+thickness*cos(b))*sin(a)).toFloat()
                )
                val a = i*2*PI/32; val aa = (i+1)*2*PI/32
                val b = j*2*PI/8; val bb = (j+1)*2*PI/8
                quad(point(a,b),point(aa,b),point(aa,bb),point(a,bb),color)
            }
        }
        fun wing(side: Float, x: Float, z: Float, color: FloatArray) {
            val root = floatArrayOf(side*.28f,x,z)
            val tip = floatArrayOf(side*1.7f,x+.78f,z-.12f)
            val low = floatArrayOf(side*1.28f,x-.44f,z+.08f)
            val inner = floatArrayOf(side*.55f,x-.12f,z+.12f)
            tri(root,tip,low,color); tri(root,low,inner,color)
        }
        fun tentacle(x: Float, y: Float, z: Float, length: Float, color: FloatArray) {
            var px=x; var py=y
            for (i in 0..4) {
                val nx=x+sin(i*.7f)*.38f
                val ny=y-length*(i+1)/5f
                cylinder((px+nx)/2f,(py+ny)/2f,z,.07f,hypot(nx-px,ny-py)+.06f,color)
                px=nx; py=ny
            }
            sphere(px,py,z,.08f,color)
        }
        fun data(): FloatArray = vertices.toFloatArray()
    }
}
