package com.cnw.infiniteswords

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import kotlin.math.max
import kotlin.math.sin

/** Detailed shaded fantasy knight portrait with layered armor and animated attack motion. */
class HeroView(context: Context) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var health = 1f
    private var attack = 0f
    private var frame = 0
    private val animator = object : Runnable {
        override fun run() {
            attack = max(0f, attack - .10f)
            frame++
            invalidate()
            if (attack > 0f) postDelayed(this, 16)
        }
    }

    init { setLayerType(View.LAYER_TYPE_SOFTWARE, null) }
    fun setHealth(value: Float) { health = value.coerceIn(0f,1f); invalidate() }
    fun playAttack() { attack = 1f; removeCallbacks(animator); post(animator) }

    private fun fill(c: Canvas, color: Int, rect: RectF, radius: Float = 0f, light: Int? = null) {
        p.style = Paint.Style.FILL
        p.shader = if (light != null) LinearGradient(rect.left,rect.top,rect.right,rect.bottom,light,color,Shader.TileMode.CLAMP) else null
        p.color = color
        if (radius > 0f) c.drawRoundRect(rect,radius,radius,p) else c.drawRect(rect,p)
        p.shader = null
    }

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val x = w*.5f
        val bob = if (attack > 0f) -h*.025f else sin(frame*.045f).toFloat()*h*.006f
        p.style = Paint.Style.FILL
        p.color = 0xFF101A31.toInt(); c.drawRoundRect(2f,2f,w-2f,h-2f,w*.08f,w*.08f,p)
        p.color = 0xFF1D3152.toInt(); c.drawOval(w*.12f,h*.80f,w*.88f,h*.99f,p)
        p.color = 0x552D4E78; c.drawOval(w*.23f,h*.83f,w*.77f,h*.95f,p)

        // Heavy cloth cape and shoulder silhouette.
        p.color = 0xFF552C3E.toInt()
        val cape = Path().apply { moveTo(x-w*.18f,h*.40f+bob); lineTo(x+w*.18f,h*.40f+bob); lineTo(x+w*.36f,h*.92f); lineTo(x-w*.34f,h*.92f); close() }
        c.drawPath(cape,p)
        p.color = 0xFF8A4550.toInt(); p.strokeWidth = w*.012f; p.style = Paint.Style.STROKE
        c.drawLine(x-w*.14f,h*.48f+bob,x-w*.25f,h*.86f,p); c.drawLine(x+w*.14f,h*.48f+bob,x+w*.25f,h*.86f,p); p.style = Paint.Style.FILL

        // Legs, boots and greaves.
        fill(c,0xFF34445D.toInt(),RectF(x-w*.17f,h*.68f+bob,x-w*.015f,h*.91f),w*.035f,0xFF75869A.toInt())
        fill(c,0xFF34445D.toInt(),RectF(x+w*.015f,h*.68f+bob,x+w*.17f,h*.91f),w*.035f,0xFF75869A.toInt())
        fill(c,0xFF171F30.toInt(),RectF(x-w*.20f,h*.87f,x-w*.005f,h*.96f),w*.025f,0xFF566174.toInt())
        fill(c,0xFF171F30.toInt(),RectF(x+w*.005f,h*.87f,x+w*.20f,h*.96f),w*.025f,0xFF566174.toInt())

        // Torso cuirass with overlapping plates.
        fill(c,0xFF35465D.toInt(),RectF(x-w*.25f,h*.43f+bob,x+w*.25f,h*.77f),w*.07f,0xFFB4C0CC.toInt())
        p.color = 0xFF8797A8.toInt(); p.strokeWidth = w*.012f; p.style = Paint.Style.STROKE
        c.drawRoundRect(RectF(x-w*.22f,h*.46f+bob,x+w*.22f,h*.74f),w*.05f,w*.05f,p); p.style = Paint.Style.FILL
        p.color = 0xFF1C2A3D.toInt()
        val chest = Path().apply { moveTo(x-w*.16f,h*.49f+bob); lineTo(x,h*.55f+bob); lineTo(x+w*.16f,h*.49f+bob); lineTo(x+w*.12f,h*.68f); lineTo(x,h*.73f); lineTo(x-w*.12f,h*.68f); close() }
        c.drawPath(chest,p)
        fill(c,0xFF9EADBA.toInt(),RectF(x-w*.035f,h*.53f+bob,x+w*.035f,h*.68f),w*.018f,0xFFE0E5E8.toInt())
        p.color = 0xFFE2B86D.toInt(); c.drawCircle(x,h*.61f+bob,w*.035f,p)
        p.color = 0xFFB88A4D.toInt(); c.drawCircle(x,h*.61f+bob,w*.018f,p)

        // Layered pauldrons, arms and articulated gauntlets.
        fill(c,0xFF586A7E.toInt(),RectF(x-w*.34f,h*.43f+bob,x-w*.16f,h*.57f),w*.06f,0xFFD2D9DF.toInt())
        fill(c,0xFF586A7E.toInt(),RectF(x+w*.16f,h*.43f+bob,x+w*.34f,h*.57f),w*.06f,0xFFD2D9DF.toInt())
        p.color = 0xFF24344B.toInt(); p.strokeWidth = w*.012f
        c.drawLine(x-w*.25f,h*.55f+bob,x-w*.29f,h*.72f,p); c.drawLine(x+w*.25f,h*.55f+bob,x+w*.29f,h*.72f,p)
        fill(c,0xFF3A4B61.toInt(),RectF(x-w*.32f,h*.68f+bob,x-w*.22f,h*.78f),w*.025f,0xFF9BAAB8.toInt())
        fill(c,0xFF3A4B61.toInt(),RectF(x+w*.22f,h*.68f+bob,x+w*.32f,h*.78f),w*.025f,0xFF9BAAB8.toInt())

        // Face and helmet.
        p.color = 0xFFB98261.toInt(); c.drawOval(RectF(x-w*.14f,h*.20f+bob,x+w*.14f,h*.47f+bob),p)
        fill(c,0xFF28384F.toInt(),RectF(x-w*.19f,h*.16f+bob,x+w*.19f,h*.34f+bob),w*.07f,0xFF9EADBA.toInt())
        p.color = 0xFF1B293E.toInt()
        val helm = Path().apply { moveTo(x-w*.19f,h*.29f+bob); lineTo(x-w*.16f,h*.13f+bob); lineTo(x-w*.07f,h*.09f+bob); lineTo(x,h*.035f+bob); lineTo(x+w*.07f,h*.09f+bob); lineTo(x+w*.16f,h*.13f+bob); lineTo(x+w*.19f,h*.29f+bob); lineTo(x,h*.25f+bob); close() }
        c.drawPath(helm,p)
        p.color = 0xFF9AAAB8.toInt(); p.strokeWidth = w*.012f; p.style = Paint.Style.STROKE; c.drawPath(helm,p); p.style = Paint.Style.FILL
        p.color = 0xFFD8B16B.toInt(); c.drawRoundRect(x-w*.18f,h*.27f+bob,x+w*.18f,h*.31f+bob,w*.018f,w*.018f,p)
        p.color = 0xFF101A2B.toInt(); c.drawRoundRect(x-w*.115f,h*.325f+bob,x+w*.115f,h*.385f+bob,w*.018f,w*.018f,p)
        p.color = 0xFF9EDBEB.toInt(); c.drawRect(x-w*.075f,h*.345f+bob,x-w*.025f,h*.354f+bob,p); c.drawRect(x+w*.025f,h*.345f+bob,x+w*.075f,h*.354f+bob,p)
        p.color = 0xFFE4C98C.toInt(); c.drawCircle(x,h*.29f+bob,w*.025f,p)

        // Sword at the side; it moves forward during the attack.
        val swing = attack * w*.18f
        c.save(); c.rotate(-18f-attack*36f,x+w*.32f+swing,h*.67f)
        p.color = 0xFFB8C6D4.toInt()
        val blade = Path().apply { moveTo(x+w*.31f,h*.67f); lineTo(x+w*.40f,h*.20f); lineTo(x+w*.43f,h*.14f); lineTo(x+w*.42f,h*.70f); close() }
        c.drawPath(blade,p)
        p.color = 0xFFEAF1F5.toInt(); p.strokeWidth = w*.012f; c.drawLine(x+w*.40f,h*.20f,x+w*.42f,h*.66f,p)
        fill(c,0xFFB98A4D.toInt(),RectF(x+w*.29f,h*.66f,x+w*.45f,h*.69f),w*.012f)
        fill(c,0xFF563A2D.toInt(),RectF(x+w*.36f,h*.68f,x+w*.39f,h*.82f),w*.01f)
        c.restore()

        if (health < .3f) { p.color = 0x44FF5555; c.drawRoundRect(2f,2f,w-2f,h-2f,w*.08f,w*.08f,p) }
        if (attack > 0f) {
            p.style = Paint.Style.STROKE; p.strokeWidth = w*.025f; p.color = 0xFF75DFFF.toInt()
            val arc = Path().apply { moveTo(x+w*.15f,h*.58f+bob); cubicTo(x+w*.62f,h*.25f,x+w*.62f,h*.78f,x+w*.32f,h*.70f) }
            c.drawPath(arc,p); p.style = Paint.Style.FILL
        }
    }
}