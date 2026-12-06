package com.cnw.infiniteswords

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.LinearGradient
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.RectF
import android.view.View
import kotlin.math.sin
import kotlin.math.cos

/** Five distinct animated fantasy boss silhouettes, drawn with lightweight Canvas geometry. */
class BossView(context: Context) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var frame = 0
    private var archetype = 0
    private var hitFlash = 0f
    private var attackMotion = 0f
    private var attackDirection = 1f
    private var animationPaused = false
    private val animator = object : Runnable {
        override fun run() {
            frame++
            hitFlash = (hitFlash - .075f).coerceAtLeast(0f)
            if (attackMotion > 0f) attackMotion = (attackMotion - .085f).coerceAtLeast(0f)
            invalidate()
            postDelayed(this, 32)
        }
    }

    init { setLayerType(View.LAYER_TYPE_SOFTWARE, null); post(animator) }

    fun pauseAnimation() {
        animationPaused = true
        removeCallbacks(animator)
    }

    fun resumeAnimation() {
        if (!animationPaused) return
        animationPaused = false
        if (isAttachedToWindow) post(animator)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        resumeAnimation()
    }

    fun setBoss(stage: Int) { archetype = ((stage % 5) + 5) % 5; invalidate() }
    fun playHit() { hitFlash = 1f; invalidate() }
    fun playAttack() { attackMotion = 1f; attackDirection = -1f; invalidate() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val t = frame * .045f
        val bob = sin(t).toFloat() * h * .012f
        val lunge = sin((1f - attackMotion) * 3.14159f) * attackDirection * w * .055f
        val glow = when (archetype) {
            0 -> 0xFFB88A58.toInt()
            1 -> 0xFF63D8C8.toInt()
            2 -> 0xFF9B78F2.toInt()
            3 -> 0xFFFF805E.toInt()
            else -> 0xFF7CC7FF.toInt()
        }
        val body = when (archetype) {
            0 -> 0xFF68788F.toInt()
            1 -> 0xFF397E7C.toInt()
            2 -> 0xFF55447F.toInt()
            3 -> 0xFF8C4B3E.toInt()
            else -> 0xFF3D527B.toInt()
        }
        val dark = when (archetype) {
            0 -> 0xFF303C56.toInt()
            1 -> 0xFF183D4C.toInt()
            2 -> 0xFF211B42.toInt()
            3 -> 0xFF44232D.toInt()
            else -> 0xFF1B2948.toInt()
        }
        val cx = w * .5f + lunge
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(0f,0f,w,h,0xFF263B5F.toInt(),0xFF080F22.toInt(),Shader.TileMode.CLAMP)
        p.color = 0xFF101A35.toInt()
        canvas.drawRoundRect(0f, 0f, w, h, dp(18), dp(18), p)
        p.shader = null
        p.color = 0xFF1A2A4C.toInt()
        canvas.drawOval(w*.12f, h*.76f, w*.88f, h*.99f, p)
        p.color = 0x223D6EA8
        canvas.drawOval(w*.22f, h*.79f, w*.78f, h*.94f, p)
        p.color = glow
        p.alpha = 38
        canvas.drawCircle(cx, h*.51f+bob, h*.34f, p)
        p.alpha = 255
        canvas.save()
        canvas.translate(cx, h * .5f + bob + if (attackMotion > 0f) -h*.025f else 0f)
        canvas.scale(.88f, .88f)
        when (archetype) {
            0 -> drawIronGolem(canvas, w, h, body, dark, glow, t)
            1 -> drawAshWyrm(canvas, w, h, body, dark, glow, t)
            2 -> drawVoidTitan(canvas, w, h, body, dark, glow, t)
            3 -> drawEternalDragon(canvas, w, h, body, dark, glow, t)
            else -> drawCelestialDevourer(canvas, w, h, body, dark, glow, t)
        }
        canvas.restore()
        if (hitFlash > 0f) {
            p.color = (hitFlash * 72).toInt().coerceIn(0,72) shl 24 or 0x00FFFFFF
            canvas.drawRoundRect(0f,0f,w,h,dp(18),dp(18),p)
            p.color = 0xFFFFE7B5.toInt()
            p.style = Paint.Style.STROKE
            p.strokeWidth = dp(2f + hitFlash*3f)
            canvas.drawCircle(cx, h*.47f+bob, h*(.19f + hitFlash*.07f), p)
            p.style = Paint.Style.FILL
        }
        p.color = glow
        p.alpha = 190
        canvas.drawRoundRect(w*.35f, h*.94f, w*.65f, h*.955f, dp(5), dp(5), p)
        p.alpha = 255
    }

    private fun drawIronGolem(c: Canvas, w: Float, h: Float, body: Int, dark: Int, glow: Int, t: Float) {
        p.color = dark
        val horns = Path().apply {
            moveTo(-w*.15f,-h*.19f); lineTo(-w*.29f,-h*.37f); lineTo(-w*.25f,-h*.12f); close()
            moveTo(w*.15f,-h*.19f); lineTo(w*.29f,-h*.37f); lineTo(w*.25f,-h*.12f); close()
        }
        c.drawPath(horns,p)
        metalRect(c,RectF(-w*.24f,-h*.18f,w*.24f,h*.43f),dp(18),dark,body)
        metalRect(c,RectF(-w*.39f,-h*.09f,-w*.22f,h*.29f),dp(9),dark,body)
        metalRect(c,RectF(w*.22f,-h*.09f,w*.39f,h*.29f),dp(9),dark,body)
        p.color = dark
        c.drawRoundRect(-w*.17f,h*.29f,-w*.04f,h*.48f,dp(5),dp(5),p)
        c.drawRoundRect(w*.04f,h*.29f,w*.17f,h*.48f,dp(5),dp(5),p)
        p.color = glow
        c.drawRoundRect(-w*.13f,-h*.11f,-w*.035f,-h*.075f,dp(3),dp(3),p)
        c.drawRoundRect(w*.035f,-h*.11f,w*.13f,-h*.075f,dp(3),dp(3),p)
        p.color = 0xFFFFD18B.toInt()
        c.drawRoundRect(-w*.12f,h*.07f,w*.12f,h*.105f,dp(4),dp(4),p)
        p.color = dark
        c.drawRoundRect(-w*.28f,h*.12f,-w*.22f,h*.26f,dp(3),dp(3),p)
        c.drawRoundRect(w*.22f,h*.12f,w*.28f,h*.26f,dp(3),dp(3),p)
    }

    private fun drawAshWyrm(c: Canvas, w: Float, h: Float, body: Int, dark: Int, glow: Int, t: Float) {
        p.color = dark
        val wing = Path().apply {
            moveTo(-w*.08f,-h*.05f); cubicTo(-w*.35f,-h*.36f,-w*.42f,-h*.12f,-w*.37f,h*.16f)
            lineTo(-w*.19f,h*.08f); lineTo(-w*.08f,h*.23f); close()
            moveTo(w*.08f,-h*.05f); cubicTo(w*.35f,-h*.36f,w*.42f,-h*.12f,w*.37f,h*.16f)
            lineTo(w*.19f,h*.08f); lineTo(w*.08f,h*.23f); close()
        }
        c.drawPath(wing,p)
        p.shader = LinearGradient(-w*.2f,-h*.45f,w*.25f,h*.4f,0xFFB7C7C4.toInt(),body,Shader.TileMode.CLAMP)
        p.color = body
        val neck = Path().apply {
            moveTo(-w*.12f,h*.38f); cubicTo(-w*.22f,h*.12f,-w*.04f,-h*.08f,w*.08f,-h*.2f)
            cubicTo(w*.24f,-h*.34f,w*.2f,-h*.4f,w*.1f,-h*.4f)
            lineTo(w*.22f,-h*.48f); lineTo(w*.31f,-h*.33f)
            cubicTo(w*.35f,-h*.12f,w*.12f,h*.02f,w*.16f,h*.36f); close()
        }
        c.drawPath(neck,p)
        p.shader = null
        metalOval(c,RectF(-w*.19f,h*.19f,w*.19f,h*.47f),dark,body)
        p.color = dark
        c.drawCircle(w*.2f,-h*.37f,w*.115f,p)
        p.color = glow
        c.drawCircle(w*.245f,-h*.39f,dp(5),p)
        p.color = 0xFFFFD58E.toInt()
        val horns = Path().apply {
            moveTo(w*.15f,-h*.44f); lineTo(w*.06f,-h*.55f); lineTo(w*.2f,-h*.47f)
            moveTo(w*.25f,-h*.44f); lineTo(w*.34f,-h*.53f); lineTo(w*.3f,-h*.4f)
        }
        c.drawPath(horns,p)
        p.color = glow
        p.strokeWidth = dp(3f); p.style = Paint.Style.STROKE
        val spine = Path().apply { moveTo(-w*.12f,h*.28f); cubicTo(-w*.3f,h*.08f,-w*.1f,-h*.04f,w*.12f,-h*.21f) }
        c.drawPath(spine,p); p.style = Paint.Style.FILL
    }

    private fun drawVoidTitan(c: Canvas, w: Float, h: Float, body: Int, dark: Int, glow: Int, t: Float) {
        p.color = glow
        p.style = Paint.Style.STROKE; p.strokeWidth = dp(3f)
        c.drawOval(-w*.34f,-h*.34f,w*.34f,h*.34f,p)
        c.save(); c.rotate((t*28f).toFloat())
        c.drawOval(-w*.4f,-h*.2f,w*.4f,h*.2f,p)
        c.restore(); p.style = Paint.Style.FILL
        p.color = dark
        c.drawCircle(0f,0f,h*.27f,p)
        p.shader = RadialGradient(0f,-h*.08f,h*.27f,intArrayOf(glow,body,dark),null,Shader.TileMode.CLAMP)
        p.color = body
        c.drawCircle(0f,0f,h*.205f,p)
        p.shader = null
        p.color = 0xFF15152F.toInt()
        c.drawCircle(0f,0f,h*.13f,p)
        p.color = glow
        c.drawCircle(0f,0f,h*(.065f + .012f*sin(t*2).toFloat()),p)
        for (i in 0..5) {
            val a = t + i * (Math.PI.toFloat()/3f)
            val x = cos(a)*w*.36f; val y = sin(a)*h*.29f
            p.color = body; c.drawCircle(x,y,dp(8),p)
            p.color = glow; c.drawCircle(x,y,dp(3),p)
        }
    }

    private fun drawEternalDragon(c: Canvas, w: Float, h: Float, body: Int, dark: Int, glow: Int, t: Float) {
        p.color = dark
        val wings = Path().apply {
            moveTo(-w*.12f,-h*.02f); lineTo(-w*.44f,-h*.31f); lineTo(-w*.38f,h*.17f)
            lineTo(-w*.22f,h*.08f); lineTo(-w*.12f,h*.29f); close()
            moveTo(w*.12f,-h*.02f); lineTo(w*.44f,-h*.31f); lineTo(w*.38f,h*.17f)
            lineTo(w*.22f,h*.08f); lineTo(w*.12f,h*.29f); close()
        }
        c.drawPath(wings,p)
        metalOval(c,RectF(-w*.22f,-h*.04f,w*.22f,h*.4f),dark,body)
        metalOval(c,RectF(-h*.16f,-h*.36f,h*.16f,-h*.04f),dark,body)
        val tail = Path().apply {
            moveTo(-w*.1f,h*.3f); cubicTo(-w*.32f,h*.46f,w*.08f,h*.47f,w*.25f,h*.34f)
            lineTo(w*.19f,h*.43f); lineTo(w*.31f,h*.3f); close()
        }
        c.drawPath(tail,p)
        p.color = dark
        val horns = Path().apply {
            moveTo(-w*.1f,-h*.28f); lineTo(-w*.2f,-h*.44f); lineTo(-w*.04f,-h*.35f)
            moveTo(w*.1f,-h*.28f); lineTo(w*.2f,-h*.44f); lineTo(w*.04f,-h*.35f)
        }
        c.drawPath(horns,p)
        p.color = glow
        c.drawCircle(-w*.065f,-h*.2f,dp(5),p); c.drawCircle(w*.065f,-h*.2f,dp(5),p)
        p.color = 0xFFFFD48A.toInt()
        c.drawRoundRect(-w*.11f,h*.01f,w*.11f,h*.055f,dp(4),dp(4),p)
        p.color = glow
        p.alpha = 140
        val flame = Path().apply {
            moveTo(-w*.07f,h*.08f); cubicTo(-w*.13f,h*.2f,w*.13f,h*.2f,w*.07f,h*.08f); close()
        }
        c.drawPath(flame,p); p.alpha = 255
    }

    private fun drawCelestialDevourer(c: Canvas, w: Float, h: Float, body: Int, dark: Int, glow: Int, t: Float) {
        p.color = dark
        c.drawOval(-w*.38f,-h*.25f,w*.38f,h*.42f,p)
        metalOval(c,RectF(-w*.29f,-h*.19f,w*.29f,h*.37f),dark,body)
        for (side in -1..1) {
            val x = side * w*.23f
            p.color = dark
            c.drawCircle(x,-h*.2f,h*.12f,p)
            p.color = glow
            c.drawCircle(x,-h*.2f,dp(5),p)
            p.color = 0xFFFFE5B0.toInt()
            c.drawCircle(x,-h*.2f,dp(2),p)
        }
        p.color = 0xFFB9D8F4.toInt()
        val crown = Path().apply {
            moveTo(-w*.27f,-h*.18f); lineTo(-w*.34f,-h*.4f); lineTo(-w*.13f,-h*.29f)
            lineTo(0f,-h*.47f); lineTo(w*.13f,-h*.29f); lineTo(w*.34f,-h*.4f)
            lineTo(w*.27f,-h*.18f); close()
        }
        c.drawPath(crown,p)
        p.color = dark
        c.drawOval(-w*.12f,h*.08f,w*.12f,h*.3f,p)
        p.color = glow
        p.strokeWidth = dp(4f); p.style = Paint.Style.STROKE
        for (side in -1..1) {
            val x = side*w*.22f
            val tentacle = Path().apply {
                moveTo(x,h*.25f); cubicTo(x+side*w*.18f,h*.38f,x-side*w*.08f,h*.49f,x+side*w*.14f,h*.52f)
            }
            c.drawPath(tentacle,p)
        }
        p.style = Paint.Style.FILL
    }

    private fun metalRect(c: Canvas, rect: RectF, radius: Float, dark: Int, light: Int) {
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(rect.left,rect.top,rect.right,rect.bottom,intArrayOf(0xFFDCE4EA.toInt(),light,dark),null,Shader.TileMode.CLAMP)
        p.color = dark
        c.drawRoundRect(rect,radius,radius,p)
        p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = dp(1.2f); p.color = 0x99D4E0E9.toInt()
        c.drawRoundRect(rect,radius,radius,p)
        p.style = Paint.Style.FILL
    }

    private fun metalOval(c: Canvas, rect: RectF, dark: Int, light: Int) {
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(rect.left,rect.top,rect.right,rect.bottom,intArrayOf(0xFFD8E1E9.toInt(),light,dark),null,Shader.TileMode.CLAMP)
        p.color = dark; c.drawOval(rect,p); p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = dp(1f); p.color = 0x779BAFC2
        c.drawOval(rect,p); p.style = Paint.Style.FILL
    }
    private fun dp(value: Int): Float = value * resources.displayMetrics.density
    private fun dp(value: Float): Float = value * resources.displayMetrics.density

    override fun onDetachedFromWindow() {
        animationPaused = true
        removeCallbacks(animator)
        super.onDetachedFromWindow()
    }
}
