package com.cnw.infiniteswords

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import kotlin.math.sin

/** Animated, original fantasy boss illustration for the in-game arena. */
class BossView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var frame = 0
    private var impact = 0f
    private val animator = object : Runnable {
        override fun run() {
            frame++
            impact = (impact - .07f).coerceAtLeast(0f)
            invalidate()
            postDelayed(this, 32)
        }
    }

    init { post(animator) }
    fun playHit() { impact = 1f; invalidate() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val bob = sin(frame * .045).toFloat() * h * .012f
        paint.style = Paint.Style.FILL
        paint.color = 0xFF101A35.toInt()
        canvas.drawRoundRect(0f, 0f, w, h, dp(18), dp(18), paint)
        paint.color = 0xFF25264C.toInt()
        canvas.drawOval(w*.19f, h*.12f+bob, w*.81f, h*.94f+bob, paint)
        paint.color = 0xFF6D3A54.toInt()
        val mantle = Path().apply {
            moveTo(w*.27f,h*.48f+bob); lineTo(w*.73f,h*.48f+bob)
            lineTo(w*.91f,h*.95f); lineTo(w*.09f,h*.95f); close()
        }
        canvas.drawPath(mantle, paint)
        paint.color = 0xFF8794AD.toInt()
        canvas.drawRoundRect(w*.27f,h*.30f+bob,w*.73f,h*.76f+bob,dp(18),dp(18),paint)
        paint.color = 0xFF303B5D.toInt()
        canvas.drawCircle(w*.5f,h*.23f+bob,w*.20f,paint)
        paint.color = 0xFFFF5B66.toInt()
        canvas.drawCircle(w*.43f,h*.23f+bob,dp(5),paint)
        canvas.drawCircle(w*.57f,h*.23f+bob,dp(5),paint)
        paint.color = 0xFFE0B66C.toInt()
        val horns = Path().apply {
            moveTo(w*.36f,h*.17f+bob); lineTo(w*.22f,h*.02f+bob); lineTo(w*.31f,h*.25f+bob); close()
            moveTo(w*.64f,h*.17f+bob); lineTo(w*.78f,h*.02f+bob); lineTo(w*.69f,h*.25f+bob); close()
        }
        canvas.drawPath(horns,paint)
        paint.color = 0xFF6EDBFF.toInt()
        canvas.drawCircle(w*.5f,h*.53f+bob,dp(12)+impact*dp(10),paint)
        if (impact > 0f) {
            paint.color = ((impact*90).toInt().coerceIn(0,90) shl 24) or 0x00FFFFFF
            canvas.drawRoundRect(0f,0f,w,h,dp(18),dp(18),paint)
        }
    }

    private fun dp(value: Int): Float = value * resources.displayMetrics.density
    override fun onDetachedFromWindow() {
        removeCallbacks(animator)
        super.onDetachedFromWindow()
    }
}
