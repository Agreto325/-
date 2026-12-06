package com.cnw.infiniteswords

import android.content.ClipData
import android.content.ClipDescription
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.DragEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.sin

/** Animated sword token with touch-drag support for free board rearrangement. */
class SwordCellView(
    context: Context,
    private val onTap: () -> Unit,
    private val onDropSword: (Int) -> Unit = {}
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var tier = 0
    private var selected = false
    private var masteryRank = 0
    private var variantSeed = 0
    private var phase = Math.random().toFloat() * 6.28f
    private var lastFrame = 0L
    private var downX = 0f
    private var downY = 0f
    private var dragging = false
    private var dropTarget = false
    private var animationEnabled = true
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    init {
        isClickable = true
        isFocusable = true
        contentDescription = "Пустая ячейка кузницы"
        setOnDragListener { _, event ->
            when (event.action) {
                DragEvent.ACTION_DRAG_STARTED ->
                    event.clipDescription?.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) == true
                DragEvent.ACTION_DRAG_ENTERED -> {
                    dropTarget = true
                    invalidate()
                    true
                }
                DragEvent.ACTION_DRAG_EXITED -> {
                    dropTarget = false
                    invalidate()
                    true
                }
                DragEvent.ACTION_DROP -> {
                    val source = event.clipData?.getItemAt(0)?.text?.toString()?.toIntOrNull()
                    if (source != null) onDropSword(source)
                    source != null
                }
                DragEvent.ACTION_DRAG_ENDED -> {
                    dropTarget = false
                    alpha = 1f
                    invalidate()
                    true
                }
                else -> true
            }
        }
    }

    fun setAnimationEnabled(enabled: Boolean) {
        animationEnabled = enabled
        if (enabled && tier > 0) postInvalidateOnAnimation()
    }

    fun setSword(level: Int, isSelected: Boolean, mastery: Int = 0, seed: Int = 0) {
        tier = level
        selected = isSelected
        masteryRank = mastery.coerceAtLeast(0)
        variantSeed = seed
        contentDescription = if (level > 0) "Меч уровня $level, мастерство $masteryRank. Перетащи, чтобы переместить или объединить." else "Пустая ячейка кузницы. Перетащи сюда меч."
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                dragging = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!dragging && tier > 0) {
                    val dx = event.x - downX
                    val dy = event.y - downY
                    if (dx * dx + dy * dy > touchSlop * touchSlop) {
                        dragging = beginSwordDrag()
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!dragging) performClick()
                dragging = false
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                dragging = false
                return true
            }
        }
        return true
    }

    private fun beginSwordDrag(): Boolean {
        val clip = ClipData.newPlainText("sword-cell", id.toString())
        val shadow = DragShadowBuilder(this)
        val started = if (android.os.Build.VERSION.SDK_INT >= 24) {
            startDragAndDrop(clip, shadow, null, 0)
        } else {
            @Suppress("DEPRECATION")
            startDrag(clip, shadow, null, 0)
        }
        if (started) alpha = .35f
        return started
    }

    override fun performClick(): Boolean {
        super.performClick()
        onTap()
        return true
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
        paint.style = Paint.Style.FILL
        paint.color = if (dropTarget) 0xFF294D78.toInt() else if (tier == 0) 0xFF111B35.toInt() else 0xFF172747.toInt()
        canvas.drawRoundRect(RectF(1f, 1f, w-1f, h-1f), w*.16f, w*.16f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = if (selected) 3f else 1.2f
        paint.color = if (dropTarget) 0xFF8CEBFF.toInt() else if (selected) Color.WHITE else if (tier > 0) tint(tier, 150, variantSeed) else 0xFF35466C.toInt()
        canvas.drawRoundRect(RectF(1.5f,1.5f,w-1.5f,h-1.5f),w*.16f,w*.16f,paint)
        if (tier > 0) {
            val visualStage = (tier + masteryRank / 3).coerceIn(1, 30)
            val lateGame = visualStage >= 21
            val crafted = visualStage >= 8
            val color = tint(tier,255,variantSeed)
            val cx = w*.5f
            val bob = sin(phase).toFloat() * h*.018f
            val style = kotlin.math.abs(variantSeed % 5)
            if (lateGame) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1f + pulse*1.5f
                paint.color = tint(tier,(55+pulse*80).toInt(),variantSeed)
                canvas.drawCircle(cx,h*.43f,w*(.27f+pulse*.025f),paint)
            }
            val blade = Path().apply {
                when (style) {
                    0 -> { moveTo(cx-w*.055f,h*.65f+bob); lineTo(cx-w*.065f,h*.31f+bob); lineTo(cx,h*.13f+bob); lineTo(cx+w*.065f,h*.31f+bob); lineTo(cx+w*.055f,h*.65f+bob) }
                    1 -> { moveTo(cx-w*.06f,h*.65f+bob); lineTo(cx-w*.085f,h*.35f+bob); lineTo(cx-w*.02f,h*.13f+bob); lineTo(cx+w*.065f,h*.29f+bob); lineTo(cx+w*.045f,h*.65f+bob) }
                    2 -> { moveTo(cx-w*.07f,h*.65f+bob); lineTo(cx-w*.08f,h*.31f+bob); lineTo(cx,h*.13f+bob); lineTo(cx+w*.08f,h*.31f+bob); lineTo(cx+w*.07f,h*.65f+bob) }
                    3 -> { moveTo(cx-w*.055f,h*.65f+bob); lineTo(cx-w*.07f,h*.32f+bob); lineTo(cx-w*.03f,h*.19f+bob); lineTo(cx,h*.13f+bob); lineTo(cx+w*.07f,h*.30f+bob); lineTo(cx+w*.05f,h*.65f+bob) }
                    else -> { moveTo(cx-w*.07f,h*.65f+bob); lineTo(cx-w*.065f,h*.36f+bob); lineTo(cx,h*.13f+bob); lineTo(cx+w*.065f,h*.36f+bob); lineTo(cx+w*.07f,h*.65f+bob) }
                }
                close()
            }
            paint.color = color
            canvas.drawPath(blade,paint)
            // Faceted steel: a bright bevel and a darker fuller give each small icon more depth.
            val bevel = Path().apply {
                moveTo(cx-w*.045f,h*.34f+bob); lineTo(cx-w*.012f,h*.17f+bob)
                lineTo(cx-w*.008f,h*.57f+bob); lineTo(cx-w*.032f,h*.61f+bob); close()
            }
            paint.color = 0x99F1F6FC.toInt()
            canvas.drawPath(bevel,paint)
            paint.color = 0x66505C6D
            canvas.drawRoundRect(RectF(cx-w*.006f,h*.27f+bob,cx+w*.006f,h*.56f+bob),w*.004f,w*.004f,paint)
            paint.color = 0xFFEAF1F8.toInt()
            canvas.drawRect(cx+w*.025f,h*.29f+bob,cx+w*.035f,h*.55f+bob,paint)
            paint.color = if (tier >= 12) 0xFFB9A17A.toInt() else 0xFF858B90.toInt()
            val guardWidth = if (style == 2 && tier >= 8) .24f else .17f
            canvas.drawRoundRect(RectF(cx-w*guardWidth,h*.62f+bob,cx+w*guardWidth,h*.68f+bob),w*.018f,w*.018f,paint)
            paint.color = 0xFF5C3B32.toInt()
            canvas.drawRoundRect(RectF(cx-w*.035f,h*.67f+bob,cx+w*.035f,h*.82f+bob),w*.02f,w*.02f,paint)
            paint.color = 0x99D8C6A7.toInt()
            for (wrap in 0..2) canvas.drawLine(cx-w*.03f,h*(.70f+wrap*.035f)+bob,cx+w*.03f,h*(.68f+wrap*.035f)+bob,paint)
            paint.color = if (tier >= 21) 0xFFFFD27A.toInt() else 0xFF6D6255.toInt()
            canvas.drawCircle(cx,h*.84f+bob,w*.035f,paint)
            if (lateGame) {
                for (gem in 0 until masteryRank.coerceAtMost(3)) {
                    paint.color = if (gem % 2 == 0) 0xFF7BE8FF.toInt() else 0xFFFFD27A.toInt()
                    canvas.drawCircle(cx + (if (gem % 2 == 0) -1 else 1) * w*.10f,h*(.42f + gem*.055f)+bob,w*.025f,paint)
                }
            }
            paint.textAlign = Paint.Align.CENTER
            paint.typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
            paint.textSize = (w*.19f).coerceAtLeast(8f)
            paint.color = Color.WHITE
            canvas.drawText("У$tier",cx,h*.96f,paint)
            if (animationEnabled) postInvalidateOnAnimation()
        } else {
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = w*.28f
            paint.color = 0xFF4A5C80.toInt()
            canvas.drawText("+",w*.5f,h*.59f,paint)
        }
    }

    private fun tint(level: Int, alpha: Int, seed: Int = variantSeed): Int {
        // Per-cell hue offset prevents two swords of the same tier from sharing a tint.
        val hue = ((level * 41 + kotlin.math.abs(seed % 360) * 137) % 360).toFloat()
        val saturation = if (level >= 21) .72f else if (level >= 8) .48f else .30f
        val value = if (level >= 21) .96f else .78f
        return Color.HSVToColor(alpha.coerceIn(0,255), floatArrayOf(hue,saturation,value))
    }
}
