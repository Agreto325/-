package com.cnw.infiniteswords

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import kotlin.math.max

/** Stylized original fantasy hero portrait and a short magical attack arc. */
class HeroView(context: Context) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var health = 1f
    private var attack = 0f
    private var frame = 0
    private val animator = object : Runnable {
        override fun run() {
            attack = max(0f, attack - .12f)
            frame++
            invalidate()
            if (attack > 0f) postDelayed(this, 16)
        }
    }

    fun setHealth(value: Float) { health = value.coerceIn(0f, 1f); invalidate() }
    fun playAttack() { attack = 1f; removeCallbacks(animator); post(animator) }

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val w = width.toFloat()
        val h = height.toFloat()
        val x = w * .5f
        val bob = if (attack > 0f) -h * .025f else kotlin.math.sin(frame * .045f).toFloat() * h * .008f
        p.style = Paint.Style.FILL
        p.color = 0xFF17294C.toInt()
        c.drawRoundRect(RectF(2f, 2f, w-2f, h-2f), 14f, 14f, p)
        p.color = 0xFF263D68.toInt()
        c.drawOval(RectF(w*.18f, h*.72f, w*.82f, h*.98f), p)
        p.color = 0xFF7C355B.toInt()
        val cape = Path().apply {
            moveTo(x-w*.19f,h*.48f+bob); lineTo(x+w*.19f,h*.48f+bob)
            lineTo(x+w*.34f,h*.92f); lineTo(x-w*.31f,h*.92f); close()
        }
        c.drawPath(cape,p)
        p.color = 0xFFB7C7DA.toInt()
        c.drawRoundRect(RectF(x-w*.27f,h*.47f+bob,x+w*.27f,h*.82f),9f,9f,p)
        p.color = 0xFF405C82.toInt()
        c.drawRoundRect(RectF(x-w*.055f,h*.48f+bob,x+w*.055f,h*.81f),4f,4f,p)
        p.color = 0xFFD8A77D.toInt()
        c.drawCircle(x,h*.34f+bob,w*.16f,p)
        p.color = 0xFF26344F.toInt()
        val helm = Path().apply {
            moveTo(x-w*.19f,h*.32f+bob); lineTo(x-w*.13f,h*.15f+bob)
            lineTo(x,h*.10f+bob); lineTo(x+w*.15f,h*.17f+bob)
            lineTo(x+w*.19f,h*.32f+bob); lineTo(x,h*.27f+bob); close()
        }
        c.drawPath(helm,p)
        p.color = 0xFFE7BD63.toInt()
        c.drawRect(x-w*.17f,h*.28f+bob,x+w*.17f,h*.32f+bob,p)
        p.color = 0xFF18253D.toInt()
        c.drawCircle(x-w*.055f,h*.35f+bob,2.2f,p)
        c.drawCircle(x+w*.055f,h*.35f+bob,2.2f,p)
        if (attack > 0f) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = 3f + attack*3f
            p.color = 0xFF6EDBFF.toInt()
            val arc = Path().apply {
                moveTo(x+w*.13f,h*.57f+bob)
                cubicTo(x+w*.55f,h*.24f,x+w*.58f,h*.76f,x+w*.28f,h*.68f)
            }
            c.drawPath(arc,p)
            p.style = Paint.Style.FILL
        }
        if (health < .3f) {
            p.color = 0x55FF6B6B
            c.drawRoundRect(RectF(2f,2f,w-2f,h-2f),14f,14f,p)
        }
    }
}