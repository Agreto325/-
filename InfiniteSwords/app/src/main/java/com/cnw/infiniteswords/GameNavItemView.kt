package com.cnw.infiniteswords

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import kotlin.math.min

/** Illustrated fantasy-game navigation tile. All artwork is vector-drawn and scales with density. */
class GameNavItemView(
    context: Context,
    private val icon: Int,
    private val caption: String,
    selectedInitially: Boolean = false,
    private val onSelected: () -> Unit
) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var selected = selectedInitially

    init {
        isClickable = true
        isFocusable = true
        setOnClickListener { onSelected() }
        setLayerType(LAYER_TYPE_SOFTWARE, null)
        contentDescription = caption
    }

    fun setActive(value: Boolean) {
        if (selected != value) {
            selected = value
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val tile = RectF(3f, 3f, w - 3f, h - 2f)
        p.style = Paint.Style.FILL
        p.color = if (selected) 0xFF344A79.toInt() else 0xFF151F3A.toInt()
        p.setShadowLayer(if (selected) dp(4) else dp(1), 0f, dp(2), 0x99000000.toInt())
        canvas.drawRoundRect(tile, dp(13), dp(13), p)
        p.clearShadowLayer()

        p.style = Paint.Style.STROKE
        p.strokeWidth = dp(if (selected) 1.8f else 1f)
        p.color = if (selected) 0xFFFFD77D.toInt() else 0xFF35496F.toInt()
        canvas.drawRoundRect(tile, dp(13), dp(13), p)

        val iconScale = min(w / dp(66), h / dp(76))
        // A layered magical medallion makes the five dock symbols read clearly at small size.
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(w*.5f, h*.37f, dp(if (selected) 31f else 27f),
            intArrayOf(if (selected) 0x8879CFFF.toInt() else 0x445C83C8.toInt(), 0x00304C80, 0x00000000),
            floatArrayOf(0f, .68f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(w*.5f, h*.37f, dp(if (selected) 31f else 27f), p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = dp(if (selected) 1.5f else .8f)
        p.color = if (selected) 0xFFFFD77D.toInt() else 0x665E79A9
        canvas.drawCircle(w*.5f, h*.37f, dp(22f), p)
        p.style = Paint.Style.FILL
        p.color = if (selected) 0xFFFFE6A6.toInt() else 0xFF8DA8D3.toInt()
        canvas.drawCircle(w*.5f-dp(18f), h*.37f-dp(17f), dp(1.3f), p)
        canvas.drawCircle(w*.5f+dp(18f), h*.37f-dp(17f), dp(1.3f), p)
        canvas.save()
        canvas.translate(w * .5f, h * .39f)
        canvas.scale(iconScale, iconScale)
        drawIllustration(canvas)
        canvas.restore()

        p.style = Paint.Style.FILL
        p.textAlign = Paint.Align.CENTER
        p.typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
        p.textSize = dp(if (w < dp(70)) 9f else 10f)
        p.color = if (selected) 0xFFFFE5A8.toInt() else 0xFFB5C3DF.toInt()
        canvas.drawText(caption, w * .5f, h - dp(8), p)

        if (selected) {
            p.color = 0xFFFFD77D.toInt()
            canvas.drawRoundRect(w*.39f, dp(2), w*.61f, dp(4), dp(2), dp(2), p)
        }
    }

    private fun drawIllustration(c: Canvas) {
        when (icon) {
            0 -> drawForge(c)
            1 -> drawShop(c)
            2 -> drawArsenal(c)
            3 -> drawHero(c)
            4 -> drawBoss(c)
            else -> drawSettings(c)
        }
    }

    private fun drawForge(c: Canvas) {
        p.style = Paint.Style.FILL
        p.color = 0xFF8B9CB9.toInt()
        val anvil = Path().apply {
            moveTo(-23f, 7f); lineTo(-14f, 1f); lineTo(13f, 1f); lineTo(22f, 8f)
            lineTo(9f, 12f); lineTo(5f, 18f); lineTo(-12f, 18f); lineTo(-15f, 11f); close()
        }
        c.drawPath(anvil,p)
        p.color = 0xFF52627E.toInt()
        c.drawRoundRect(RectF(-11f,17f,11f,22f),2f,2f,p)
        p.color = 0xFFFFC45E.toInt()
        val flame=Path().apply{
            moveTo(-9f,-3f); cubicTo(-14f,-14f,-1f,-19f,0f,-29f)
            cubicTo(13f,-17f,13f,-8f,7f,-2f); close()
        }
        c.drawPath(flame,p)
        p.color = 0xFFFFF0B1.toInt()
        c.drawOval(RectF(-3f,-12f,4f,-2f),p)
        p.color = 0xFFD7E7FF.toInt()
        c.save(); c.rotate(38f,12f,-17f)
        c.drawRoundRect(RectF(8f,-22f,16f,7f),2f,2f,p)
        p.color = 0xFF9D6B46.toInt()
        c.drawRoundRect(RectF(8f,2f,16f,18f),2f,2f,p)
        c.restore()
    }

    private fun drawShop(c: Canvas) {
        p.style=Paint.Style.FILL
        p.color=0xFF8D5436.toInt()
        c.drawRoundRect(RectF(-23f,-8f,23f,18f),5f,5f,p)
        p.color=0xFFFFC66B.toInt()
        c.drawRoundRect(RectF(-25f,-13f,25f,-4f),4f,4f,p)
        c.drawRect(-20f,-1f,20f,3f,p)
        p.color=0xFF513B3B.toInt()
        c.drawRect(-2f,-12f,2f,17f,p)
        p.color=0xFF67D9EF.toInt()
        val gem=Path().apply{
            moveTo(0f,-29f); lineTo(13f,-19f); lineTo(8f,-7f); lineTo(-8f,-7f); lineTo(-13f,-19f); close()
        }
        c.drawPath(gem,p)
        p.style=Paint.Style.STROKE; p.strokeWidth=2f; p.color=0xFFE8FFFF.toInt()
        c.drawPath(gem,p)
        p.style=Paint.Style.FILL; p.color=0xFFFFE6A0.toInt()
        c.drawCircle(-15f,3f,2f,p); c.drawCircle(15f,3f,2f,p)
    }

    private fun blade(c: Canvas, angle: Float, color: Int) {
        c.save()
        c.rotate(angle)
        p.style=Paint.Style.FILL
        p.color=color
        val b=Path().apply{
            moveTo(-3f,15f); lineTo(-4f,-17f); lineTo(0f,-30f); lineTo(4f,-17f); lineTo(3f,15f); close()
        }
        c.drawPath(b,p)
        p.color=0xFFEAF5FF.toInt()
        c.drawRect(-1f,-19f,1f,10f,p)
        p.color=0xFFFFD47B.toInt()
        c.drawRoundRect(RectF(-10f,13f,10f,17f),2f,2f,p)
        p.color=0xFF684638.toInt()
        c.drawRoundRect(RectF(-2.5f,17f,2.5f,27f),2f,2f,p)
        p.color=0xFFFFD47B.toInt()
        c.drawCircle(0f,28f,3.5f,p)
        c.restore()
    }

    private fun drawArsenal(c: Canvas) {
        blade(c,-32f,0xFF75CFFF.toInt())
        blade(c,32f,0xFFBEA2FF.toInt())
        p.style=Paint.Style.FILL
        p.color=0xFFFFD47B.toInt()
        c.drawCircle(0f,1f,5f,p)
        p.color=0xFF5D729A.toInt()
        c.drawCircle(0f,1f,2f,p)
    }

    private fun drawHero(c: Canvas) {
        p.style=Paint.Style.FILL
        p.color=0xFF5E83B8.toInt()
        val shield=Path().apply{
            moveTo(0f,-29f); lineTo(23f,-20f); lineTo(19f,8f)
            lineTo(0f,27f); lineTo(-19f,8f); lineTo(-23f,-20f); close()
        }
        c.drawPath(shield,p)
        p.color=0xFFFFD27C.toInt()
        c.drawPath(shield,Paint(p).apply{style=Paint.Style.STROKE;strokeWidth=2.5f},)
        p.color=0xFFD9A47A.toInt()
        c.drawCircle(0f,-6f,10f,p)
        p.color=0xFF34435F.toInt()
        val helm=Path().apply{
            moveTo(-12f,-10f); lineTo(-8f,-24f); lineTo(0f,-29f); lineTo(9f,-22f)
            lineTo(13f,-9f); lineTo(0f,-14f); close()
        }
        c.drawPath(helm,p)
        p.color=0xFFFFD27C.toInt()
        c.drawRect(-11f,-8f,11f,-5f,p)
        p.color=0xFF26344C.toInt()
        c.drawCircle(-4f,-5f,1.7f,p); c.drawCircle(4f,-5f,1.7f,p)
    }

    private fun drawSettings(c: Canvas) {
        p.style = Paint.Style.STROKE
        p.strokeWidth = 4f
        p.strokeCap = Paint.Cap.ROUND
        p.color = 0xFFB8C9E8.toInt()
        c.drawCircle(0f, 0f, 16f, p)
        c.drawCircle(0f, 0f, 6f, p)
        p.style = Paint.Style.FILL
        for (i in 0 until 8) {
            c.save()
            c.rotate(i * 45f)
            c.drawRoundRect(RectF(-4f, -27f, 4f, -12f), 2f, 2f, p)
            c.restore()
        }
    }

    private fun drawBoss(c: Canvas) {
        p.style=Paint.Style.FILL
        p.color=0xFF68788F.toInt()
        c.drawOval(RectF(-20f,-14f,20f,24f),p)
        p.color=0xFF39465F.toInt()
        val horns=Path().apply{
            moveTo(-14f,-13f); lineTo(-27f,-29f); lineTo(-24f,-5f); close()
            moveTo(14f,-13f); lineTo(27f,-29f); lineTo(24f,-5f); close()
        }
        c.drawPath(horns,p)
        p.color=0xFFFF6B68.toInt()
        c.drawOval(RectF(-12f,-5f,-3f,2f),p)
        c.drawOval(RectF(3f,-5f,12f,2f),p)
        p.color=0xFF202B42.toInt()
        c.drawOval(RectF(-5f,8f,5f,17f),p)
        p.color=0xFFD6E0EF.toInt()
        c.drawRoundRect(RectF(-12f,17f,-7f,24f),1f,1f,p)
        c.drawRoundRect(RectF(7f,17f,12f,24f),1f,1f,p)
    }

    private fun dp(value: Int): Float = value * resources.displayMetrics.density
    private fun dp(value: Float): Float = value * resources.displayMetrics.density
}
