package com.cnw.infiniteswords

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import kotlin.math.sin

/** Animated, custom-drawn sword token used directly in each forge-grid cell. */
class SwordCellView(context: Context, private val onTap: () -> Unit) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var tier = 0
    private var selected = false
    private var phase = Math.random().toFloat() * 6.28f
    private var lastFrame = 0L

    init {
        isClickable = true
        setOnClickListener { onTap() }
        contentDescription = "Empty forge cell"
    }

    fun setSword(level: Int, isSelected: Boolean) {
        tier = level
        selected = isSelected
        contentDescription = if (level > 0) "Sword tier $level" else "Empty forge cell"
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val now = System.nanoTime()
        val dt = if (lastFrame == 0L) 0f else ((now - lastFrame) / 1e9f).coerceAtMost(.05f)
        lastFrame = now
        phase += dt * 1.65f
        val pulse = (sin(phase) * .5f + .5f)
        val bg = if (tier == 0) 0xFF111B35.toInt() else 0xFF172747.toInt()
        paint.style = Paint.Style.FILL
        paint.color = bg
        canvas.drawRoundRect(RectF(1f, 1f, w-1f, h-1f), w*.16f, w*.16f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = if (selected) 3f else 1.2f
        paint.color = if (selected) Color.WHITE else if (tier > 0) tint(tier, 150) else 0xFF35466C.toInt()
        canvas.drawRoundRect(RectF(1.5f,1.5f,w-1.5f,h-1.5f),w*.16f,w*.16f,paint)
        if (tier > 0) {
            val color = tint(tier, 255)
            val cx = w*.5f
            val bob = sin(phase).toFloat() * h*.025f
            if (tier >= 4) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1f + pulse*1.5f
                paint.color = tint(tier, (55 + pulse*80).toInt())
                canvas.drawCircle(cx,h*.43f,w*(.27f+pulse*.025f),paint)
            }
            paint.style = Paint.Style.FILL
            paint.color = tint(tier, (35 + pulse*35).toInt())
            canvas.drawCircle(cx,h*.43f,w*.31f,paint)
            // blade
            val blade = Path().apply {
                moveTo(cx-w*.055f,h*.65f+bob)
                lineTo(cx-w*.075f,h*.30f+bob)
                lineTo(cx,h*.13f+bob)
                lineTo(cx+w*.075f,h*.30f+bob)
                lineTo(cx+w*.055f,h*.65f+bob)
                close()
            }
            paint.color = color
            canvas.drawPath(blade,paint)
            paint.color = 0xFFE7F2FF.toInt()
            canvas.drawRect(cx-w*.012f,h*.27f+bob,cx+w*.012f,h*.57f+bob,paint)
            // crossguard, grip and pommel
            paint.color = if (tier % 3 == 0) 0xFFFFD27A.toInt() else 0xFFB7C7DA.toInt()
            canvas.drawRoundRect(RectF(cx-w*.19f,h*.62f+bob,cx+w*.19f,h*.68f+bob),w*.025f,w*.025f,paint)
            paint.color = 0xFF5C3B32.toInt()
            canvas.drawRoundRect(RectF(cx-w*.035f,h*.67f+bob,cx+w*.035f,h*.82f+bob),w*.02f,w*.02f,paint)
            paint.color = 0xFFFFD27A.toInt()
            canvas.drawCircle(cx,h*.84f+bob,w*.045f,paint)
            paint.textAlign = Paint.Align.CENTER
            paint.typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
            paint.textSize = (w*.19f).coerceAtLeast(9f)
            paint.color = Color.WHITE
            canvas.drawText("T$tier",cx,h*.96f,paint)
            postInvalidateOnAnimation()
        } else {
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = w*.28f
            paint.color = 0xFF4A5C80.toInt()
            canvas.drawText("+",w*.5f,h*.59f,paint)
        }
    }

    private fun tint(level: Int, alpha: Int): Int {
        val colors = intArrayOf(0xFF72C8FF.toInt(),0xFF9B8CFF.toInt(),0xFFFFB85C.toInt(),0xFFFF78B7.toInt(),0xFF71E0B2.toInt())
        val c = colors[(level-1).mod(colors.size)]
        return (alpha.coerceIn(0,255) shl 24) or (c and 0x00FFFFFF)
    }
}
