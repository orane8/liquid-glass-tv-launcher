package com.liquidglass.tvlauncher.ui

import android.graphics.*
import android.os.SystemClock
import android.text.TextPaint
import android.text.TextUtils
import com.liquidglass.tvlauncher.R
import com.liquidglass.tvlauncher.logic.*
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.*

/** A fixed 16:9 stage. All measurements below are design pixels at 1080p. */
internal class ReelDesign(private val v: ReelView) {
    private val m = v.model
    private val art = ReelArt(v)
    private val ink = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val bold = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val white = Color.rgb(244,248,255)
    private val muted = Color.rgb(192,204,219)
    private val black = Color.rgb(10,15,22)
    private val clock = android.text.format.DateFormat.getTimeFormat(v.context)
    private val day = SimpleDateFormat("EEEE  ·  MMMM d", Locale.getDefault())
    private var accent = white
    private val wallpapers = intArrayOf(R.drawable.lumen_scenic,R.drawable.wp_city,R.drawable.wp_nature,R.drawable.wp_space)
    private val names = listOf("Scenic","City","Nature","Space")
    private val shine = SweepGradient(0f,0f,intArrayOf(
        0xff16202e.toInt(),0xff394656.toInt(),0xff889aac.toInt(),0xffdccada.toInt(),
        0xffc18a80.toInt(),0xff677878.toInt(),0xff445065.toInt(),0xff141b26.toInt(),
        0xff090e17.toInt(),0xff647f95.toInt(),0xffb6cccd.toInt(),0xff37384c.toInt(),
        0xff0f1520.toInt(),0xff2a3447.toInt(),0xff6376a2.toInt(),0xff74becb.toInt(),
        0xffc7e3d2.toInt(),0xffc1a193.toInt(),0xff8b7497.toInt(),0xff394562.toInt(),0xff16202e.toInt()
    ),floatArrayOf(0f,.052f,.088f,.099f,.108f,.122f,.135f,.22f,.34f,.53f,.568f,.59f,.69f,.79f,.825f,.837f,.848f,.857f,.866f,.89f,1f))
    private val hub = RadialGradient(0f,0f,104f,intArrayOf(0,0,0x99ffffff.toInt(),0x55030d18,0x55344257,0x99f5fcff.toInt(),0xdd09111c.toInt(),0xee0f1525.toInt()),floatArrayOf(0f,.19f,.2f,.25f,.52f,.535f,.57f,1f),Shader.TileMode.CLAMP)
    private val discMask = Path().apply {
        fillType=Path.FillType.EVEN_ODD
        addCircle(0f,0f,310f,Path.Direction.CW)
        addCircle(0f,0f,100f,Path.Direction.CW)
    }
    private var scene: Bitmap? = null
    private var oldScene: Bitmap? = null
    private var sceneAt = -1000L
    private val ejectTime get() = if(v.ejectItem==null) 0f else
        ((SystemClock.uptimeMillis()-v.ejectAt)/v.launchMs.toFloat()).coerceIn(0f,1f)
    private fun alpha(color: Int, a: Int) = (color and 0xffffff) or (a shl 24)
    private val current get() = v.ejectItem ?: (if(v.idle) m.cw.getOrNull(v.idleIndex) else null) ?: v.selected
    private var tint = 0
    private var lastTint = 0
    private var changed = -1000L
    private var frost: Bitmap? = null
    private var frostId = -1
    fun clear() { scene=null; oldScene=null; frost = null; frostId = -1; art.clear() }

    private fun spin(): Float {
        if (v.reduced) return 1f
        val t = (SystemClock.uptimeMillis()-v.spinAt)/1180f
        if (t < 1) v.postInvalidateOnAnimation()
        return easeOut(t)
    }

    private fun Canvas.wash(x: Float,y: Float,r: Float,color: Int) {
        val light = RadialGradient(x,y,r,color,alpha(color,0),Shader.TileMode.CLAMP)
        drawRect(x-r,y-r,x+r,y+r,paint(Color.WHITE,0f,light))
    }

    private fun Canvas.lighting() {
        val item = current
        val now = SystemClock.uptimeMillis()
        val hsv = FloatArray(3)
        Color.colorToHSV(accent,hsv)
        hsv[1] = .78f
        hsv[2] = .96f
        val target = Color.HSVToColor(hsv)
        if (target != tint) {
            lastTint = if(tint==0) target else tint
            tint = target
            changed = now
        }
        val mix = if(v.reduced) 1f else easeOut((now-changed)/560f)
        if(mix<1) v.postInvalidateOnAnimation()
        val hue = android.animation.ArgbEvaluator().evaluate(mix,lastTint,tint) as Int
        val custom = v.wallpaper in wallpapers.indices
        val incoming = if(custom) art.local(wallpapers[v.wallpaper],true)
            else item?.let { art.backdrop(it.backgroundUri,it.imdbId) }
        val drift = if(v.idle && !v.reduced) ((now-max(v.lastIdle,v.spinAt))/14000f).coerceIn(0f,1f) else 0f
        if(v.idle && !v.reduced && drift<1f) v.postInvalidateDelayed(50L)
        if(custom && v.ejectItem!=null) item?.let { art.backdrop(it.backgroundUri,it.imdbId) }
        if(incoming!==scene) {
            if(scene!=null) oldScene=scene
            scene=incoming
            sceneAt=now
        }
        val blend=if(v.reduced || (scene==null && oldScene==null)) 1f else easeOut((now-sceneAt)/520f)
        val offset=if(v.reduced || !v.browsing) 0f else 46*v.direction*(1-easeOut((now-v.lastTurn)/620f))
        if(blend<1f || offset!=0f) v.postInvalidateOnAnimation()
        if(blend<1f) oldScene?.let {
            drawBitmap(it,null,RectF(-45f,0f,1965f,1080f),paint(alpha(white,if(scene==null) ((1-blend)*255).toInt() else 255)))
        } else oldScene=null
        scene?.let {
            drawBitmap(it,null,RectF(-46f+offset-110*drift,-26f-45*drift,1966f+offset+50*drift,1106f+45*drift),
                paint(alpha(white,if(oldScene==null) 255 else (255*blend).toInt())))
        }
        val shade = LinearGradient(0f,0f,1910f,0f,intArrayOf(alpha(black,247),alpha(black,234),alpha(black,103),alpha(black,113)),floatArrayOf(0f,.39f,.7f,1f),Shader.TileMode.CLAMP)
        drawPaint(paint(Color.WHITE,0f,shade))
        val floor = LinearGradient(0f,0f,0f,1080f,intArrayOf(alpha(black,168),0,0,alpha(black,225)),floatArrayOf(0f,.3f,.62f,1f),Shader.TileMode.CLAMP)
        drawPaint(paint(Color.WHITE,0f,floor))
        wash(1380f,526f,1130f,alpha(hue,if(custom) 85 else 148))
        wash(220f,1140f,810f,alpha(hue,90))
        wash(120f,-40f,635f,alpha(hue,53))
        wash(1430f,1002f,490f,alpha(hue,65))
        drawColor(alpha(black,(100-v.light)*2))
    }
    fun dispose() = art.dispose()

    private fun paint(c: Int, stroke: Float = 0f, shade: Shader? = null): Paint {
        ink.shader = shade
        ink.color = c
        ink.style = if (stroke == 0f) Paint.Style.FILL else Paint.Style.STROKE
        ink.strokeWidth = stroke
        ink.strokeCap = Paint.Cap.ROUND
        return ink
    }

    private fun Canvas.box(x: Float,y: Float,w: Float,h: Float,r: Float,c: Int,stroke: Float=0f) {
        drawRoundRect(x,y,x+w,y+h,r,r,paint(c,stroke))
    }

    private fun Canvas.text(s: String,x: Float,y: Float,size: Float,w: Float,
                            c: Int=white, strong: Boolean=false, center: Boolean=false) {
        paint(c)
        ink.typeface = if (strong) bold else Typeface.DEFAULT
        ink.textSize = size
        ink.letterSpacing = if (size > 65f) -.045f else 0f
        ink.textAlign = if (center) Paint.Align.CENTER else Paint.Align.LEFT
        val title = TextUtils.ellipsize(s.replace('\n',' '),ink,w,TextUtils.TruncateAt.END).toString()
        drawText(title, x, y, ink)
    }

    private fun Canvas.description(s: String,x: Float,y: Float,width: Float) {
        ink.typeface = Typeface.DEFAULT
        ink.letterSpacing = 0f
        ink.textSize = 29f
        val n = ink.breakText(s,true,width,null)
        val end = if (n == s.length) n else s.lastIndexOf(' ',n).takeIf { it>0 } ?: n
        text(s.take(end),x,y,29f,width,muted)
        text(s.drop(end).trim(),x,y+42,29f,width,muted)
    }

    private fun Canvas.pill(s: String,x: Float,y: Float,w: Float,h: Float,active: Boolean,size: Float=26f) {
        box(x,y,w,h,h/2,if(active) white else 0x21ffffff)
        box(x,y,w,h,h/2,0x35ffffff,1.5f)
        text(s,x+w/2,y+h/2+size*.34f,size,w-18,if(active) black else white,true,true)
    }

    private fun Canvas.image(b: Bitmap?,x: Float,y: Float,w: Float,h: Float,r: Float=0f) {
        if (b == null || b.isRecycled) return
        val dest = RectF(x,y,x+w,y+h)
        save()
        if (r>0) clipPath(Path().apply { addRoundRect(dest,r,r,Path.Direction.CW) })
        drawBitmap(b,null,dest,paint(Color.WHITE))
        restore()
    }

    private fun Canvas.sleeve(b: Bitmap?,title: String,x: Float,y: Float,w: Float,h: Float) {
        box(x+8,y+12,w,h,16f,0x66000000)
        box(x,y,w,h,16f,0xff18232e.toInt())
        if (b == null) text(title,x+w/2,y+h/2,25f,w-32,muted,true,true)
        else image(b,x,y,w,h,16f)
        box(x,y,w,h,16f,0x65ffffff,2f)
        drawLine(x+w*.025f,y+5,x+w*.025f,y+h-5,paint(0x55000000,w*.01f))
        drawLine(x+w*.033f,y+4,x+w*.033f,y+h-4,paint(0x44ffffff,w*.006f))
    }

    private fun Canvas.disc(cx: Float,cy: Float,r: Float,fraction: Float) {
        save()
        translate(cx,cy)
        scale(r/310f,r/310f)
        save()
        val spin = spin()
        val angle = spin*360f + 2.6f*sin(PI*((SystemClock.uptimeMillis()-v.spinAt-830L)/350f).coerceIn(0f,1f)).toFloat()*(if(v.reduced) 0 else 1) + 760*ejectTime*ejectTime
        rotate(angle)
        drawPath(discMask,paint(Color.WHITE,0f,shine))
        restore()
        for (i in 104..303 step 6) drawCircle(0f,0f,i.toFloat(),paint(0x1fffffff,1f))
        drawCircle(0f,0f,309f,paint(0xaaffffff.toInt(),2f))
        drawCircle(0f,0f,304f,paint(black,5f))
        drawCircle(0f,0f,298f,paint(alpha(accent,175),1.7f))
        drawCircle(0f,0f,102f,paint(white,0f,hub))
        drawCircle(0f,0f,98f,paint(0x88ffffff.toInt(),1.6f))
        save()
        rotate(angle)
        for(i in 0..27) {
            drawLine(0f,-89f,0f,if(i%4==0) -75f else -82f,paint(alpha(accent,175),if(i%3==0) 3f else 1f))
            rotate(2.8f)
        }
        rotate(-78.4f)
        drawArc(-78f,-78f,78f,78f,10f,126f,false,paint(alpha(accent,160),2f))
        drawCircle(78f,0f,4f,paint(white))
        restore()
        if(v.arc && fraction>0) {
            val degrees = 160f*fraction.coerceIn(0f,1f)
            val rad = Math.toRadians((degrees-80).toDouble())
            drawArc(-336f,-336f,336f,336f,-80f,160f,false,paint(0x44ffffff,4f))
            drawArc(-336f,-336f,336f,336f,-80f,degrees,false,paint(accent,6f))
            drawCircle(336*cos(rad).toFloat(),336*sin(rad).toFloat(),9f,paint(white))
        }
        restore()
    }

    fun render(canvas: Canvas) = with(canvas) {
        val scale = min(width/1920f,height/1080f)
        if (scale <= 0) return@with
        drawColor(Color.BLACK)
        save()
        translate((width-1920*scale)/2,(height-1080*scale)/2)
        scale(scale,scale)
        clipRect(0,0,1920,1080)
        if(v.page==ReelPage.Home || v.page==ReelPage.Control) current?.let { art.cover(it.posterUri,it.imdbId) }
        accent = art.accent(current)
        drawColor(black)
        if (v.page==ReelPage.Home || v.page==ReelPage.Control) lighting()
        else wash(1410f,458f,910f,alpha(accent,v.light))
        when(v.page) {
            ReelPage.Home -> {
                home()
                val expand = easeOut((ejectTime-.49f)/.48f)
                if(expand>0) {
                    val w=640f+1280f*expand
                    val h=w*9/16
                    val left=1200f*(1-expand)
                    val top=350f*(1-expand)
                    val frame=RectF(left,top,left+w,top+h)
                    val radius=130f*(1-expand)
                    save()
                    clipPath(Path().apply { addRoundRect(frame,radius,radius,Path.Direction.CW) })
                    val b=if(v.wallpaper<0) scene else current?.let { art.backdrop(it.backgroundUri,it.imdbId) }
                    if(b!=null) drawBitmap(b,null,frame,paint(alpha(white,(255*expand).toInt())))
                    else drawColor(alpha(black,(255*expand).toInt()))
                    restore()
                }
            }
            ReelPage.Control -> { home(); control() }
            ReelPage.Movies,ReelPage.Shows -> shelf()
            ReelPage.Search -> search()
            ReelPage.Apps -> apps()
        }
        restore()
        art.endFrame()
    }

    private fun Canvas.home() {
        val now = SystemClock.uptimeMillis()
        val t = if (v.reduced || !v.browsing) 1f else ((now-v.lastTurn)/300f).coerceIn(0f,1f)
        val turn = sin(t*PI).toFloat()
        val idle = if (!v.idle) 0f else if(v.reduced) 1f else ((now-v.lastIdle)/590f).coerceIn(0f,1f)
        if (t<1 || (v.idle && idle<1f)) v.postInvalidateOnAnimation()
        val item = current
        val title = item?.title ?: "Up Next"
        val bitmap = art.cover(item?.posterUri,item?.imdbId)
        if (item != null) {
            accent = art.accent(item)
            val items = m.cw
            val pos = items.indexOfFirst { it.id == item.id }
            if (pos >= 0 && items.size > 1 && t == 1f && (!v.browsing || now-v.lastTurn>360L)) {
                for (step in listOf(1,-1)) {
                    val next = items[(pos+step+items.size)%items.size]
                    art.cover(next.posterUri,next.imdbId)
                    if(step==v.direction && v.wallpaper<0 && !v.idle && v.ejectItem==null)
                        art.backdrop(next.backgroundUri,next.imdbId)
                }
            }
        }
        save()
        scale(1+.06f*idle,1+.06f*idle,1390f,540f)
        val eject = if(v.ejectItem==null) 0f else easeOut(ejectTime/.57f)
        if(v.ejectItem!=null && ejectTime<1) v.postInvalidateOnAnimation()
        disc(1470f-turn*120+81*eject,536f,310f+14*eject,item?.progress ?: 0f)
        val left=1007f+turn*44-98*eject
        val w=462f-turn*30
        scale(1-.23f*eject,1-.23f*eject,left+w/2,536f)
        sleeve(bitmap,title,left,192f,w,688f)
        val phase = (now-v.spinAt)/900f
        if(!v.reduced && phase in 0f..1f) {
            val edge=left-480+phase*1150
            val beam=LinearGradient(edge,192f,edge+225,269f,intArrayOf(0,0x38ffffff,0x10ffffff,0),floatArrayOf(0f,.53f,.58f,1f),Shader.TileMode.CLAMP)
            drawRoundRect(left,192f,left+w,880f,16f,16f,paint(Color.WHITE,0f,beam))
        }
        restore()
        val temp = m.weather.tempF?.let { "$it°" }.orEmpty()
        if(idle>0) {
            saveLayerAlpha(0f,300f,990f,780f,(idle*255).toInt())
            text(day.format(Date()).uppercase(),111f,415f,25f,810f,accent,true)
            text(clock.format(Date()),105f,585f,132f,815f)
            text(if(temp.isEmpty()) title else "$temp   ${m.weather.condition}",111f,667f,32f,800f,muted)
            restore()
            if(idle>=1) return
            saveLayerAlpha(0f,0f,1920f,1080f,((1-idle)*255).toInt())
        }
        val p = if (v.page==ReelPage.Home) v.primary else -1
        drawPath(Path().apply {
            moveTo(103f,117f);lineTo(123f,74f);lineTo(137f,74f);lineTo(117f,117f);close()
            moveTo(125f,117f);lineTo(141f,84f);lineTo(154f,84f);lineTo(142f,108f);lineTo(159f,108f);lineTo(155f,117f);close()
        },paint(accent))
        text("Lumen",174f,115f,44f,340f,white,true)
        pill("Search",1190f,62f,168f,62f,p==2)
        pill("Control",1374f,62f,172f,62f,p==3)
        text(temp,1582f,103f,26f,85f)
        text(clock.format(Date()),1690f,103f,26f,185f)
        text(if(m.usingStarters) "S P O T L I G H T" else "U P   N E X T",111f,294f,24f,770f,accent,true)
        ink.typeface=bold
        ink.textSize=116f
        ink.letterSpacing=-.045f
        val size = (116f*798/ink.measureText(title).coerceAtLeast(1f)).coerceIn(62f,116f)
        text(title,105f,427f,size,825f,white,true)
        val info = item?.let {
            listOf(it.genreLine,it.subtitle).flatMap { line -> line.split('·') }
                .map(String::trim).filter { part -> part.isNotBlank() && !part.endsWith("m left") }
                .distinct().joinToString("   ·   ")
        }
        text(info ?: m.syncMessage,111f,499f,27f,806f,muted)
        description(item?.synopsis ?: "Connect CineLive to see your viewing progress here.",111f,572f,768f)
        val status = item?.remainingMs?.let { remainingLabel(it,0) }
            ?: item?.percentLabel?.takeIf { item.programTable != "local" }.orEmpty()
        val resume = when { item==null -> "Sync CineLive"; m.usingStarters -> "▶   Play"; status.isBlank() -> "▶   Resume"; else -> "▶   Resume    ·    $status" }
        pill(resume,111f,674f,387f,88f,p==0,28f)
        pill("Details",522f,674f,178f,88f,p==1,28f)
        if (v.ejectItem == null && item?.remainingMs != null && !m.usingStarters && item.programTable != "local") {
            val end = Date(System.currentTimeMillis() + item.remainingMs)
            drawCircle(752f,718f,13f,paint(accent,2f))
            drawLine(752f,710f,752f,718f,paint(accent,2f))
            drawLine(752f,718f,758f,721f,paint(accent,2f))
            text("Ends ${clock.format(end)}",778f,727f,24f,212f,muted)
        }
        if(v.page==ReelPage.Control) return
        val pins = v.pins
        val endX = 169f+157*(pins.size+2)+85
        val rail = LinearGradient(0f,846f,0f,1016f,intArrayOf(0x48ffffff,0x17ffffff,0x0dffffff,0x25ffffff),floatArrayOf(0f,.09f,.78f,1f),Shader.TileMode.CLAMP)
        box(86f,854f,endX-86,172f,56f,0x48020a13)
        drawRoundRect(84f,846f,endX,1016f,56f,56f,paint(white,0f,rail))
        box(84f,846f,endX-84,170f,56f,0x66ffffff,1.6f)
        if(pins.size==2) drawLine(405f,877f,405f,980f,paint(0x35ffffff,1.5f))
        val markerX=169f+157*(v.dockPosition(now)-4)
        if(p>=4) {
            if(!v.reduced && now-v.dockAt<260) v.postInvalidateOnAnimation()
            val stretch=if(v.reduced) 0f else sin(PI*((now-v.dockAt)/235f).coerceIn(0f,1f)).toFloat()*29
            wash(markerX,944f,117f,alpha(accent,115))
            save()
            translate(markerX,1014f)
            scale(1+stretch/44f,1f)
            val marker=Path().apply {
                moveTo(-51f,1f); cubicTo(-13f,1f,-15f,-13f,0f,-13f)
                cubicTo(15f,-13f,13f,1f,51f,1f)
                quadTo(0f,10f,-51f,1f); close()
            }
            drawPath(marker,paint(white,0f,LinearGradient(0f,-13f,0f,6f,white,accent,Shader.TileMode.CLAMP)))
            drawPath(marker,paint(white,1f))
            restore()
        }
        (pins.map { it.label }+listOf("Movies","Shows","All apps")).forEachIndexed { i,label ->
            val x = 169f+157*i
            val on = p==4+i
            val fg = if(on) black else white
            val lift = if(p<4) 0f else (1-abs(x-markerX)/157).coerceIn(0f,1f)
            save()
            translate(0f,-12*lift)
            scale(1+.13f*lift,1+.13f*lift,x,911f)
            box(x-41,873f,82f,74f,23f,if(on) white else 0x19ffffff)
            box(x-41,873f,82f,74f,23f,0x33ffffff,1f)
            val entry = pins.getOrNull(i)
            if(entry!=null) image(art.icon(entry),x-26,884f,52f,52f,10f)
            else when(i-pins.size) {
                2 -> for(j in 0..3) box(x-17+20*(j%2),893f+20*(j/2),14f,14f,3f,fg)
                else -> {
                    box(x-20,897f,40f,26f,4f,fg,3f)
                    if(i==pins.size) drawLine(x-20,892f,x+18,885f,paint(fg,4f))
                    else drawLine(x-9,929f,x+9,929f,paint(fg,3f))
                }
            }
            restore()
            text(label,x,981f,23f,146f,white,true,true)
        }
        val pos = m.cw.indexOfFirst { it.id==item?.id }.coerceAtLeast(0)
        if (v.browsing && m.cw.size > 1) {
            queue(pos)
            if (idle>0) restore()
            return
        }
        val last = m.cw.lastIndex.coerceAtLeast(1)
        text("‹",1122f,963f,56f,60f)
        for (i in 0..20) {
            val hot = i==(20f*pos/last).roundToInt()
            val h = if(hot) 23f else if(i%5==0) 13f else 6f
            val x=1208f+13*i
            drawLine(x,949-h,x,949+h,paint(if(hot) accent else 0x77ffffff,3f))
        }
        text("${if(item==null) 0 else pos+1}  /  ${m.cw.size}",1511f,959f,26f,131f,white,true)
        text("›",1661f,963f,56f,60f)
        if(idle>0) restore()
    }

    private fun Canvas.queue(pos: Int) {
        val visible = min(5,m.cw.size)
        val start = (pos - visible/2).coerceIn(0,m.cw.size-visible)
        val left = 1386f - (visible*99 + 130)/2f
        box(left-22,894f,visible*99+174f,138f,31f,0x88090e15.toInt())
        box(left-22,894f,visible*99+174f,138f,31f,0x32ffffff,1.4f)
        for (j in 0 until visible) {
            val entry = m.cw[start+j]
            val active = start+j == pos
            val x = left+99*j
            val w = if (active) 72f else 60f
            val top = 963f-w*.75f
            val bmp = art.cover(entry.posterUri,entry.imdbId)
            box(x,top,w,w*1.5f,8f,0xff202d3a.toInt())
            if (bmp != null) image(bmp,x,top,w,w*1.5f,8f)
            else text((start+j+1).toString(),x+w/2,972f,24f,w,muted,true,true)
            if (active) box(x-5,top-5,w+10,w*1.5f+10,12f,accent,3f)
            else box(x,top,w,w*1.5f,8f,0x33000000)
        }
        val x = left+visible*99
        drawLine(x,932f,x,994f,paint(0x44ffffff,1.5f))
        text("${pos+1}  /  ${m.cw.size}",x+76,973f,26f,128f,white,true,true)
    }

    private fun Canvas.header(title: String) {
        text("‹   Home",104f,102f,27f,270f,white,true)
        text(title,960f,102f,30f,800f,white,true,true)
        text(clock.format(Date()),1655f,102f,27f,205f)
    }

    private fun Canvas.shelf() {
        val card = v.card
        val tv = v.page==ReelPage.Shows
        val cards = v.cards
        if (card!=null) {
            val bg = art.backdrop(card.backgroundUri,card.imdbId)
            image(bg,500f,0f,1420f,799f)
            val fade = LinearGradient(515f,0f,1320f,0f,black,0,Shader.TileMode.CLAMP)
            drawRect(500f,0f,1920f,800f,paint(Color.WHITE,0f,fade))
            val floor = LinearGradient(0f,0f,0f,610f,intArrayOf(0xbb000000.toInt(),0,black),floatArrayOf(0f,.4f,1f),Shader.TileMode.CLAMP)
            drawRect(0f,0f,1920f,1080f,paint(Color.WHITE,0f,floor))
        }
        header(if(tv) "Shows" else "Movies")
        text(if(tv) "S E R I E S" else "M O V I E",106f,219f,24f,510f,accent,true)
        if(tv) v.extras.countdown()?.let { text(it,295f,219f,25f,610f,white,true) }
        val match = if(card==null || m.usingStarters) null else m.cw.firstOrNull {
            it.id==card.id || (card.imdbId!=null && it.imdbId==card.imdbId)
        }
        val title = card?.name ?: m.catalogMessage(tv)
        text(title,103f,312f,if(title.length>22) 60f else 84f,980f,white,true)
        text(match?.subtitle ?: card?.meta.orEmpty(),106f,368f,27f,880f)
        description(match?.synopsis ?: card?.synopsis.orEmpty(),106f,422f,830f)
        text(v.shelvesNames[v.row],106f,554f,33f,825f,white,true)
        text("↑ ↓  Categories     ·     ${if(card==null) 0 else v.index+1} / ${cards.size}    ·    OK to play",1260f,554f,23f,560f,muted)
        val action = if(card?.id in m.watchlist) "Remove" else "Save"
        if(card!=null) text("Menu · "+action+if(v.row==0 && v.box.isNotEmpty()) "     ↑ My box set" else "",630f,554f,25f,599f,accent,true)
        val first = (v.index-2).coerceIn(0,(cards.size-5).coerceAtLeast(0))
        var x = 107f
        for(i in first until min(first+5,cards.size)) {
            val c = cards[i]
            val active = i==v.index
            val w = if(active) 251f else 232f
            val y = 816f-w*.75f
            if(active) {
                if(v.row==6) {
                    for(k in 2 downTo 1) {
                        save()
                        rotate(-4f*k,x+w/2,816f)
                        box(x-12*k,y,w,w*1.5f,16f,black)
                        box(x-12*k,y,w,w*1.5f,16f,alpha(accent,180),3f)
                        restore()
                    }
                }
                disc(x+232,816f,150f,match?.progress ?: 0f)
                box(x-8,y-8,w+16,w*1.5f+16,22f,accent,3f)
            }
            sleeve(art.cover(c.posterUri,c.imdbId),c.name,x,y,w,w*1.5f)
            x += if(active) 447f else 305f
        }
    }

    private fun Canvas.search() {
        header("Search")
        text(v.query.ifEmpty {"Find a movie, show or app"}+" │",109f,269f,60f,1680f,if(v.query.isEmpty()) muted else white)
        drawLine(108f,308f,1812f,308f,paint(0x44ffffff,2f))
        v.keys.forEachIndexed { i, key ->
            val x = if(i<36) 108f+(i%6)*100 else 108f+(i-36)*300
            val y = 385f+(i/6)*85
            val w = if(i<36) 88f else 288f
            val active = v.result<0 && v.index==i
            box(x,y,w,73f,15f,if(active) white else 0x17ffffff)
            text(key,x+w/2,y+46,27f,w-4,if(active) black else white,true,true)
        }
        text(if(v.query.isEmpty()) "Apps" else "Matches",825f,403f,28f,850f,muted)
        val first = (v.result-3).coerceAtLeast(0)
        for(i in first until min(first+4,v.hits.size)) {
            val y = 434f+(i-first)*144
            val active = i==v.result
            val fg = if(active) black else white
            box(825f,y,982f,132f,19f,if(active) white else 0x10ffffff)
            val (title,meta) = when(val hit=v.hits[i]) {
                is SearchHit.TitleHit -> {
                    image(art.cover(hit.posterUri,hit.imdbId),841f,y+12,72f,108f,8f)
                    hit.name to hit.meta
                }
                is SearchHit.AppHit -> {
                    val a=m.apps.find { it.packageName==hit.packageName }
                    if(a!=null) image(art.icon(a),841f,y+30,72f,72f)
                    hit.label to "App"
                }
                is SearchHit.CineLiveQuery -> hit.query to "Search in CineLive"
            }
            text(title,948f,y+59,31f,770f,fg,true)
            text(meta,948f,y+98,23f,770f,fg)
            text("›",1751f,y+82,40f,40f,fg)
        }
    }

    private fun Canvas.apps() {
        header("Apps")
        text("All apps",101f,244f,82f,735f,white,true)
        text("Menu: pin or unpin   ·   Hold OK: move pin to front",1035f,240f,26f,780f,muted)
        val apps = v.apps
        val start = v.index/10*10
        for(i in start until min(start+10,apps.size)) {
            val app=apps[i]
            val active=i==v.index
            val x=100f+(i%5)*349
            val y=314f+((i-start)/5)*333
            box(x,y,315f,293f,41f,if(active) white else 0x17ffffff)
            image(art.icon(app),207f+(i%5)*349,y+58,101f,101f,18f)
            text(app.label,x+157,y+213,29f,288f,if(active) black else white,true,true)
            if(m.dock.any { it.packageName==app.packageName })
                text("Pinned",x+157,y+255,21f,260f,if(active) black else accent,false,true)
        }
    }

    private fun Canvas.control() {
        val t=if(v.reduced) 1f else ((SystemClock.uptimeMillis()-v.opened)/240f).coerceIn(0f,1f)
        if(t<1f) v.postInvalidateOnAnimation()
        drawColor(alpha(black,(t*118).toInt()))
        save()
        translate(68f*(1-t)*(1-t),0f)
        scale(.965f+.035f*easeOut(t),.965f+.035f*easeOut(t),1477f,540f)
        val cover = art.cover(current?.posterUri,current?.imdbId)
        if (cover==null) { frost=null; frostId=-1 }
        if (cover!=null && frostId!=cover.generationId) {
            frost = Bitmap.createScaledBitmap(cover,9,13,true)
            frostId = cover.generationId
        }
        val rect=RectF(1080f,45f,1875f,1035f)
        val rim=LinearGradient(1110f,55f,1750f,1020f,intArrayOf(white,0x22ffffff,0x88ffffff.toInt(),0x18ffffff,alpha(accent,223)),null,Shader.TileMode.CLAMP)
        box(1071f,51f,813f,998f,67f,0x33000000)
        save()
        clipPath(Path().apply { addRoundRect(rect,60f,60f,Path.Direction.CW) })
        image(frost,1080f,45f,795f,990f)
        // Refract the low-resolution color layer around the bevel. Keep text sharp.
        save()
        clipOutPath(Path().apply { addRoundRect(RectF(1093f,58f,1862f,1022f),48f,48f,Path.Direction.CW) })
        image(frost,1020f,-110f,940f,1250f)
        restore()
        drawColor(0xb508101e.toInt())
        wash(1170f,85f,648f,alpha(accent,91))
        wash(1875f,964f,460f,alpha(accent,50))
        drawRoundRect(rect,60f,60f,paint(white,16f,rim))
        restore()
        drawRoundRect(rect,60f,60f,paint(white,2.6f,rim))
        fun glass(x:Float,y:Float,w:Float,h:Float,r:Float,on:Boolean) {
            val fill=LinearGradient(x,y,x+w*.25f,y+h,if(on) Color.WHITE else 0x36ffffff,if(on) alpha(accent,241) else 0x0cffffff,Shader.TileMode.CLAMP)
            drawRoundRect(x,y,x+w,y+h,r,r,paint(Color.WHITE,0f,fill))
            box(x,y,w,h,r,if(on) white else 0x4affffff,1.6f)
        }
        fun icon(i:Int,x:Float,y:Float,color:Int,scale:Float=1.5f) {
            save()
            translate(x-12*scale,y-12*scale)
            scale(scale,scale)
            drawPath(symbols[i],paint(color,1.65f))
            restore()
        }
        text("Control Center",1134f,146f,49f,590f,white,true)
        icon(8,1786f,129f,white)
        val quick=listOf("Cinematic start","Progress arc","Idle preview")
        quick.forEachIndexed { i,n ->
            val x=1130f+237*i
            val f=i==v.index
            val fg=if(f) black else white
            glass(x,177f,219f,112f,32f,f)
            if(i==2) icon(2,x+110,213f,fg,1.43f)
            else {
                val state = if(i==0) v.cinematic else v.arc
                val phase = if(v.reduced || v.switched!=i) 1f else easeOut((SystemClock.uptimeMillis()-v.switchedAt)/210f)
                if(phase<1) v.postInvalidateOnAnimation()
                box(x+77,198f,66f,34f,17f,if(state) fg else alpha(fg,80))
                drawCircle(x+94+32*(if(state) phase else 1-phase),215f,13f,paint(if(f) white else black))
            }
            text(n,x+110,266f,23f,211f,fg,true,true)
        }
        fun slider(i:Int,y:Float,label:String,value:Float?) {
            val focused=v.index==i
            val color=if(focused) black else white
            glass(1129f,y,698f,71f,32f,focused)
            text(label,1155f,y+44,24f,245f,color,true)
            if(value==null) text("Use TV remote",1555f,y+44,23f,240f,color)
            else {
                box(1402f,y+31,293f,9f,4f,alpha(color,53))
                box(1402f,y+31,293*value,9f,4f,color)
                drawCircle(1402+293*value,y+35f,11f,paint(color))
                text((value*100).roundToInt().toString()+"%",1724f,y+44,23f,96f,color)
            }
        }
        slider(12,308f,"Home brightness",v.light/100f)
        slider(13,391f,"Media volume",v.panel.volume)
        text("Background",1131f,511f,27f,335f,white,true)
        text(names.getOrNull(v.wallpaper) ?: "Match artwork",1621f,511f,23f,208f,white)
        wallpapers.forEachIndexed { i,res ->
            val x=1130f+178*i
            image(art.local(res),x,533f,160f,100f,24f)
            box(x,533f,160f,100f,24f,0x55000000)
            box(x,533f,160f,100f,24f,0x66ffffff,1.5f)
            text((if(v.wallpaper==i) "✓ " else "")+names[i],x+14,615f,22f,141f,white,true)
            if(v.index==i+3) box(x-5,528f,170f,110f,28f,white,4f)
        }
        val audio=m.audio
        val status = when {
            audio.permissionNeeded -> "Access off"
            !audio.adapterOn -> "Off"
            else -> audio.connectedName ?: "No audio device"
        }
        val media=v.panel.media
        val widgets = listOf(
            Triple("Bluetooth",status,if(audio.permissionNeeded) "Allow nearby devices" else "Audio settings"),
            Triple("Now Playing",media?.title ?: if(v.panel.blocked) "Access off" else "No active media",
                media?.subtitle ?: "Notification access")
        )
        widgets.forEachIndexed { i,entry ->
            val x=91f+i*437
            val active=v.index==14+i
            val color=if(active) black else white
            box(x,830f,413f,170f,44f,0x88081019.toInt())
            glass(x,830f,413f,170f,44f,active)
            text(entry.first,x+31,875f,23f,305f,if(active) black else accent,true)
            if(i==0) {
                save()
                translate(x+365,868f)
                drawPath(Path().apply {moveTo(-11f,-9f);lineTo(9f,9f);lineTo(0f,18f);lineTo(0f,-18f);lineTo(9f,-9f);lineTo(-11f,9f)},paint(color,2.6f))
                restore()
            } else for(j in 0..4) {
                val h=listOf(4f,11f,16f,7f,12f)[j]
                drawLine(x+343+8*j,866-h,x+343+8*j,866+h,paint(color,4f))
            }
            text(entry.second,x+31,928f,31f,356f,color,true)
            text(entry.third,x+31,970f,22f,353f,alpha(color,201))
        }
        val options = listOf("Motion" to if(v.reduced) "Reduced" else "Standard",
            "CineLive" to "TV Listings", "Apps & dock" to "Manage",
            "Check for Updates" to "GitHub Releases", "More settings" to "System & layout")
        glass(1128f,657f,698f,341f,36f,false)
        options.forEachIndexed { i,entry ->
            val y=658f+i*67
            val f=i+7==v.index
            if(f) glass(1133f,y,688f,66f,30f,true)
            else if(i>0) drawLine(1213f,y,1795f,y,paint(0x22ffffff,1.5f))
            icon(i+3,1176f,y+34,if(f) black else white,1.28f)
            text(entry.first,1215f,y+43,26f,333f,if(f) black else white,true)
            text(entry.second,1556f,y+42,22f,213f,if(f) black else white)
            text("›",1780f,y+44,36f,32f,if(f) black else white)
        }
        restore()
    }

    private val symbols = listOf(
        "M7 12a5 5 0 1 0 10 0a5 5 0 1 0 -10 0 M12 1v2 M12 21v2 M1 12h2 M21 12h2 M4 4l2 2 M18 18l2 2 M4 20l2 -2 M18 6l2 -2",
        "M12 2a10 10 0 1 0 10 10 M12 2v10h10 M16 3l1 0.5 M20 6l1 1",
        "M21 14A10 10 0 0 1 10 3A10 10 0 1 0 21 14Z",
        "M1 9h7 M3 13h5 M11 5l7 7 -7 7 M17 5l6 7 -6 7",
        "M2 4h20v14h-20Z M9 22h6 M10 8l5 3 -5 3Z",
        "M2 2h8v8h-8Z M14 2h8v8h-8Z M2 14h8v8h-8Z M14 14h8v8h-8Z",
        "M21 10a9 9 0 1 0 0 5 M21 4v6h-6",
        "M4 6h16 M4 12h16 M4 18h16",
        "M2 7h4 M12 7h10 M2 17h10 M18 17h4 M6 7a3 3 0 1 0 6 0a3 3 0 1 0 -6 0 M12 17a3 3 0 1 0 6 0a3 3 0 1 0 -6 0"
    ).map { androidx.core.graphics.PathParser.createPathFromPathData(it)!! }
}
