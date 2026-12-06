package com.cnw.infiniteswords

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.LinearGradient
import android.graphics.Shader
import android.view.View

/** Small illustrated equipment icon. Each artifact slot has its own silhouette and rarity frame. */
class ArtifactView(context: Context, private val type: String, private val rarity: String) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private fun d(v: Float) = v * resources.displayMetrics.density

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val frame = when (rarity) {
            "MYTHIC" -> 0xFFFF65E8.toInt()
            "LEGENDARY" -> 0xFFFFD166.toInt()
            "EPIC" -> 0xFFB18CFF.toInt()
            "RARE" -> 0xFF65D9FF.toInt()
            else -> 0xFF9BA8BC.toInt()
        }
        val cx = w * .5f
        val cy = h * .49f
        val unit = minOf(w, h) * .34f
        p.style = Paint.Style.FILL
        p.color = 0xFF101A32.toInt()
        canvas.drawRoundRect(RectF(1f, 1f, w - 1f, h - 1f), d(10f), d(10f), p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = d(1.7f)
        p.color = frame
        canvas.drawRoundRect(RectF(2f, 2f, w - 2f, h - 2f), d(9f), d(9f), p)
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(cx-unit,cy-unit,cx+unit,cy+unit,0xFFEAF2FF.toInt(),frame,Shader.TileMode.CLAMP)
        when (type) {
            "RING" -> {
                p.style = Paint.Style.STROKE; p.strokeWidth = d(5f)
                canvas.drawCircle(cx, cy, unit*.72f, p)
                p.style = Paint.Style.FILL; p.shader = null; p.color = frame
                val gem = Path().apply { moveTo(cx,cy-unit*1.05f); lineTo(cx+unit*.34f,cy-unit*.7f); lineTo(cx,cy-unit*.35f); lineTo(cx-unit*.34f,cy-unit*.7f); close() }
                canvas.drawPath(gem,p)
            }
            "SHIELD" -> {
                val shield = Path().apply { moveTo(cx,cy-unit*1.1f); lineTo(cx+unit*.9f,cy-unit*.75f); lineTo(cx+unit*.78f,cy+unit*.35f); lineTo(cx,cy+unit*1.1f); lineTo(cx-unit*.78f,cy+unit*.35f); lineTo(cx-unit*.9f,cy-unit*.75f); close() }
                canvas.drawPath(shield,p); p.shader=null; p.style=Paint.Style.STROKE; p.strokeWidth=d(2f); p.color=0xFFFFFFFF.toInt(); canvas.drawPath(shield,p)
                p.style=Paint.Style.FILL; p.color=frame; canvas.drawRoundRect(cx-d(2f),cy-unit*.75f,cx+d(2f),cy+unit*.65f,d(2f),d(2f),p)
            }
            "AMULET" -> {
                p.shader=null; p.color=frame; p.style=Paint.Style.STROKE; p.strokeWidth=d(3f)
                canvas.drawArc(RectF(cx-unit*.45f,cy-unit*1.1f,cx+unit*.45f,cy-unit*.1f),200f,140f,false,p)
                p.style=Paint.Style.FILL; p.shader=LinearGradient(cx-unit,cy-unit,cx+unit,cy+unit,0xFFFFFFFF.toInt(),frame,Shader.TileMode.CLAMP)
                val gem=Path().apply { moveTo(cx,cy-unit*.65f); lineTo(cx+unit*.72f,cy); lineTo(cx,cy+unit); lineTo(cx-unit*.72f,cy); close() }
                canvas.drawPath(gem,p)
            }
            "HAT" -> {
                p.shader=null; p.color=frame
                val hat=Path().apply { moveTo(cx-unit*.95f,cy+unit*.35f); cubicTo(cx-unit*.6f,cy+unit*.1f,cx-unit*.25f,cy-unit*1.35f,cx+unit*.25f,cy-unit*.95f); lineTo(cx+unit*.9f,cy+unit*.35f); close() }
                canvas.drawPath(hat,p); canvas.drawRoundRect(cx-unit*1.15f,cy+unit*.25f,cx+unit*1.15f,cy+unit*.58f,d(5f),d(5f),p)
                p.color=0xFF342A48.toInt(); canvas.drawRect(cx-unit*.7f,cy+unit*.05f,cx+unit*.72f,cy+unit*.2f,p)
            }
            "HELMET" -> {
                p.shader=null; p.color=frame
                val helm=Path().apply { moveTo(cx-unit,cy+unit*.55f); lineTo(cx-unit*.85f,cy-unit*.35f); quadraticTo(cx,cy-unit*1.35f,cx+unit*.85f,cy-unit*.35f); lineTo(cx+unit,cy+unit*.55f); lineTo(cx+unit*.25f,cy+unit*.38f); lineTo(cx,cy+unit*.9f); lineTo(cx-unit*.25f,cy+unit*.38f); close() }
                canvas.drawPath(helm,p); p.color=0xFF18243B.toInt(); canvas.drawRoundRect(cx-unit*.55f,cy-unit*.05f,cx+unit*.55f,cy+unit*.25f,d(4f),d(4f),p)
            }
            "ARMOR" -> {
                p.shader=null; p.color=frame
                val chest=Path().apply { moveTo(cx-unit,cy-unit*.8f); lineTo(cx-unit*.35f,cy-unit*1.1f); lineTo(cx,cy-unit*.65f); lineTo(cx+unit*.35f,cy-unit*1.1f); lineTo(cx+unit,cy-unit*.8f); lineTo(cx+unit*.7f,cy+unit); lineTo(cx-unit*.7f,cy+unit); close() }
                canvas.drawPath(chest,p); p.color=0xFF26334C.toInt(); canvas.drawRect(cx-d(2f),cy-unit*.55f,cx+d(2f),cy+unit*.85f,p)
            }
            else -> {
                p.shader=null; p.color=frame
                canvas.drawRoundRect(cx-unit*.8f,cy-unit*.85f,cx-unit*.05f,cy+unit*.85f,d(7f),d(7f),p)
                canvas.drawRoundRect(cx+unit*.05f,cy-unit*.85f,cx+unit*.8f,cy+unit*.85f,d(7f),d(7f),p)
                p.color=0xFF27354C.toInt(); canvas.drawRoundRect(cx-unit*.7f,cy+unit*.25f,cx-unit*.15f,cy+unit*.48f,d(3f),d(3f),p); canvas.drawRoundRect(cx+unit*.15f,cy+unit*.25f,cx+unit*.7f,cy+unit*.48f,d(3f),d(3f),p)
            }
        }
        p.shader=null; p.style=Paint.Style.FILL
        p.color=0xFFFFE6A3.toInt(); canvas.drawCircle(w*.5f,h*.89f,d(2f),p)
    }
}
