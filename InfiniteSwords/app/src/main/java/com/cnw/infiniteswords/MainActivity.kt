package com.cnw.infiniteswords

import android.app.Activity
import android.os.Bundle
import android.graphics.*
import android.view.*
import android.widget.*
import kotlin.math.*
import kotlin.random.Random

class MainActivity : Activity() {
    private var level=1; private var coins=0; private var shards=0
    private lateinit var scene:SwordScene
    private lateinit var stats:TextView
    private lateinit var merge:Button

    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        val save=getSharedPreferences("save",MODE_PRIVATE)
        level=save.getInt("level",1); coins=save.getInt("coins",0); shards=save.getInt("shards",0)
        window.statusBarColor=Color.rgb(10,12,27); window.navigationBarColor=Color.rgb(10,12,27)
        val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(22,18,22,18); setBackgroundColor(Color.rgb(10,12,27)) }
        root.addView(TextView(this).apply {
            text="INFINITE  SWORDS ³ᴰ"; textSize=23f; setTextColor(Color.WHITE); gravity=Gravity.CENTER
            typeface=Typeface.create("sans-serif-black",Typeface.BOLD); letterSpacing=.12f
        },LinearLayout.LayoutParams(-1,54))
        stats=TextView(this).apply { textSize=15f; setTextColor(Color.rgb(175,190,225)); gravity=Gravity.CENTER; setPadding(0,5,0,12) }
        root.addView(stats)
        scene=SwordScene(this) { level }
        root.addView(scene,LinearLayout.LayoutParams(-1,0,1f))
        root.addView(TextView(this).apply { text="MERGE TWO IDENTICAL BLADES"; textSize=12f; letterSpacing=.16f; gravity=Gravity.CENTER; setTextColor(Color.rgb(115,145,210)); setPadding(0,14,0,10) })
        merge=Button(this).apply {
            text="⚔  MERGE SWORDS"; textSize=17f; isAllCaps=false; setTextColor(Color.WHITE)
            background=android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,intArrayOf(Color.rgb(80,65,220),Color.rgb(25,155,220))).apply { cornerRadius=28f }
            setOnClickListener {
                level++; coins+=10*level; if(level%5==0) shards++
                refresh(); scene.invalidate()
                Toast.makeText(this@MainActivity,"NEW SWORD UNLOCKED · LEVEL "+level,Toast.LENGTH_SHORT).show()
            }
        }
        root.addView(merge,LinearLayout.LayoutParams(-1,62).apply { bottomMargin=10 })
        root.addView(Button(this).apply {
            text="✦  COLLECT COINS"; isAllCaps=false; textSize=14f; setTextColor(Color.rgb(225,230,255))
            background=android.graphics.drawable.GradientDrawable().apply { setColor(Color.rgb(27,35,65)); cornerRadius=22f; setStroke(1,Color.rgb(65,85,145)) }
            setOnClickListener { coins+=level*2; refresh() }
        },LinearLayout.LayoutParams(-1,52))
        setContentView(root); refresh()
    }
    private fun refresh() { stats.text="LEVEL  $level      ◆  $coins COINS      ✧  $shards SHARDS"; merge.text="⚔  MERGE SWORDS  ·  NEXT: "+(level+1) }
    override fun onPause() { super.onPause(); getSharedPreferences("save",MODE_PRIVATE).edit().putInt("level",level).putInt("coins",coins).putInt("shards",shards).apply() }

    inner class SwordScene(context:android.content.Context,val currentLevel:()->Int):View(context) {
        private val paint=Paint(Paint.ANTI_ALIAS_FLAG); private val path=Path(); private var angle=0f
        private val stars=List(95) { Triple(Random.nextFloat(),Random.nextFloat(),Random.nextFloat()*2+.5f) }
        private val tick=object:Runnable { override fun run(){ angle+=.012f; invalidate(); postDelayed(this,32) } }
        init { setLayerType(View.LAYER_TYPE_SOFTWARE,null); post(tick) }
        override fun onDraw(canvas:Canvas) {
            super.onDraw(canvas); val w=width.toFloat(); val h=height.toFloat()
            val bg=Paint().apply { shader=LinearGradient(0f,0f,w,h,intArrayOf(Color.rgb(12,18,48),Color.rgb(23,16,54),Color.rgb(8,24,43)),null,Shader.TileMode.CLAMP) }
            canvas.drawRect(0f,0f,w,h,bg)
            stars.forEachIndexed { i,s -> paint.color=Color.argb((100+130*abs(sin(angle*2+i))).toInt(),170,205,255); canvas.drawCircle(s.first*w,s.second*h,s.third,paint) }
            val cx=w/2f; val cy=h*.49f; val scale=min(w,h)*.0031f
            val glow=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=Color.HSVToColor(floatArrayOf((currentLevel()*29f)%360f,.8f,1f)); alpha=45; maskFilter=BlurMaskFilter(48f,BlurMaskFilter.Blur.NORMAL) }
            canvas.drawCircle(cx,cy,92f*scale,glow)
            canvas.save(); canvas.translate(cx,cy); canvas.rotate(sin(angle)*5f); canvas.scale(scale,scale); drawSword(canvas,currentLevel()); canvas.restore()
            paint.shader=null; paint.color=Color.argb(90,110,150,255); paint.style=Paint.Style.STROKE; paint.strokeWidth=1.2f
            canvas.drawCircle(cx,cy,min(w,h)*.32f,paint); canvas.drawCircle(cx,cy,min(w,h)*.37f,paint)
            paint.style=Paint.Style.FILL; paint.color=Color.WHITE; paint.textAlign=Paint.Align.CENTER; paint.textSize=13f
            canvas.drawText("ANCIENT FORGE  •  TIER "+currentLevel(),cx,h-24f,paint)
        }
        private fun drawSword(c:Canvas,lv:Int) {
            val hue=(lv*31f)%360f; val blade=Color.HSVToColor(floatArrayOf(hue,.38f,1f)); val dark=Color.HSVToColor(floatArrayOf(hue,.85f,.42f))
            val metal=Paint(Paint.ANTI_ALIAS_FLAG).apply { shader=LinearGradient(-20f,-250f,25f,30f,intArrayOf(Color.WHITE,blade,dark),floatArrayOf(0f,.45f,1f),Shader.TileMode.CLAMP) }
            path.reset(); path.moveTo(0f,-300f); path.lineTo(31f,-235f); path.lineTo(21f,-30f); path.lineTo(0f,0f); path.lineTo(-21f,-30f); path.lineTo(-31f,-235f); path.close()
            c.drawPath(path,metal); paint.shader=null; paint.color=Color.argb(180,255,255,255); paint.strokeWidth=2.5f; c.drawLine(-2f,-275f,-2f,-45f,paint)
            paint.color=dark; path.reset(); path.moveTo(-78f,-24f); path.quadTo(-45f,-8f,-23f,-20f); path.lineTo(0f,-8f); path.lineTo(23f,-20f); path.quadTo(45f,-8f,78f,-24f); path.lineTo(66f,5f); path.lineTo(0f,18f); path.lineTo(-66f,5f); path.close(); c.drawPath(path,paint)
            paint.color=blade; c.drawCircle(0f,4f,12f,paint); paint.color=Color.rgb(75,43,35); c.drawRoundRect(-10f,14f,10f,91f,5f,5f,paint)
            paint.color=blade; paint.strokeWidth=5f; for(i in 0..5)c.drawLine(-9f,22f+i*11,9f,29f+i*11,paint)
            paint.color=dark; c.drawCircle(0f,103f,17f,paint); paint.color=blade; c.drawCircle(0f,103f,8f,paint)
            val count=min(3+lv/2,18)
            for(i in 0 until count){ val y=-210f+i*(150f/max(1,count-1)); val size=3f+(lv%7); paint.color=if(i%2==0)blade else Color.WHITE; c.drawCircle(if(i%2==0)-25f else 25f,y,size,paint) }
            if(lv>=5){ paint.color=blade; paint.style=Paint.Style.STROKE; paint.strokeWidth=3f+lv%5; c.drawCircle(0f,-135f,42f+(lv%6)*5f,paint); paint.style=Paint.Style.FILL }
        }
    }
}
