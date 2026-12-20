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
        0xff0b0f16.toInt(),0xff35404c.toInt(),0xff9a887c.toInt(),0xff30303f.toInt(),
        0xff0c1017.toInt(),0xff2c3641.toInt(),0xff121620.toInt(),0xff658190.toInt(),
        0xff786d81.toInt(),0xff0b0f16.toInt()
    ),floatArrayOf(0f,.08f,.13f,.16f,.26f,.5f,.74f,.858f,.879f,1f))
    private fun alpha(color: Int, a: Int) = (color and 0xffffff) or (a shl 24)
    private val current get() = v.ejectItem ?: (if(v.idle) m.cw.getOrNull(v.idleIndex) else null) ?: v.selected
    private var tint = 0
    private var lastTint = 0
    private var changed = -1000L
    private var frost: Bitmap? = null
    private var frostId = -1
    fun clear() { frost = null; frostId = -1; art.clear() }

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
        val scene = if(custom) art.local(wallpapers[v.wallpaper],true)
            else item?.let { art.backdrop(it.backgroundUri,it.imdbId) }
        val drift = if(v.idle && !v.reduced) ((now-max(v.lastIdle,v.spinAt))/14000f).coerceIn(0f,1f) else 0f
        if(v.idle && !v.reduced && drift<1f) v.postInvalidateDelayed(50L)
        image(scene,-110f*drift,-45f*drift,1920f+160f*drift,1080f+90f*drift)
        val shade = LinearGradient(0f,0f,1910f,0f,intArrayOf(alpha(black,247),alpha(black,234),alpha(black,103),alpha(black,113)),floatArrayOf(0f,.39f,.7f,1f),Shader.TileMode.CLAMP)
        drawPaint(paint(Color.WHITE,0f,shade))
        val floor = LinearGradient(0f,0f,0f,1080f,intArrayOf(alpha(black,168),0,0,alpha(black,225)),floatArrayOf(0f,.3f,.62f,1f),Shader.TileMode.CLAMP)
        drawPaint(paint(Color.WHITE,0f,floor))
        wash(1380f,526f,1130f,alpha(hue,if(custom) 85 else 148))
        wash(220f,1140f,810f,alpha(hue,90))
        wash(120f,-40f,635f,alpha(hue,53))
        if(v.dim) drawColor(0x88040910.toInt())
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
        val angle = spin()*360f
        rotate(angle)
        drawCircle(0f,0f,310f,paint(Color.WHITE,0f,shine))
        restore()
        for (i in 104..303 step 4) drawCircle(0f,0f,i.toFloat(),paint(0x16ffffff,1f))
        drawCircle(0f,0f,309f,paint(0x88ffffff.toInt(),2f))
        drawCircle(0f,0f,301f,paint(black,7f))
        drawCircle(0f,0f,101f,paint(black))
        drawCircle(0f,0f,96f,paint(0x44ffffff,2f))
        drawCircle(0f,0f,27f,paint(0x55ffffff,7f))
        save()
        rotate(angle)
        for (i in 0..2) drawArc(-74f,-74f,74f,74f,120f*i,75f,false,paint(alpha(accent,160),4f))
        drawCircle(62f,0f,7f,paint(accent))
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
        else wash(1410f,458f,910f,alpha(accent,if(v.dim) 33 else 107))
        when(v.page) {
            ReelPage.Home -> home()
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
            if (pos >= 0 && items.size > 1 && t == 1f && !v.browsing) {
                for (step in listOf(1,-1)) {
                    val next = items[(pos+step+items.size)%items.size]
                    art.cover(next.posterUri,next.imdbId)
                }
            }
        }
        save()
        scale(1+.06f*idle,1+.06f*idle,1390f,540f)
        val eject = if(v.ejectItem==null) 0f else easeOut((now-v.ejectAt)/340f)
        if(v.ejectItem!=null && eject<1) v.postInvalidateOnAnimation()
        disc(1470f-turn*120+81*eject,536f,310f+14*eject,item?.progress ?: 0f)
        val left=1007f+turn*44-110*eject
        val w=462f-turn*30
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
        if(p>=4) {
            val x = 169f+157*(v.dockPosition(now)-4)
            if(!v.reduced && now-v.dockAt<210) v.postInvalidateOnAnimation()
            wash(x,874f,122f,alpha(accent,110))
            val marker = Path().apply {
                moveTo(x-50,838f); cubicTo(x-12,838f,x-16,858f,x,858f)
                cubicTo(x+16,858f,x+12,838f,x+50,838f)
                quadTo(x,828f,x-50,838f); close()
            }
            drawPath(marker,paint(Color.WHITE,0f,LinearGradient(x,833f,x,858f,white,accent,Shader.TileMode.CLAMP)))
            drawPath(marker,paint(white,1.6f))
            box(x-46,868f,92f,84f,28f,accent,2.5f)
        }
        val pins = v.pins
        (pins.map { it.label }+listOf("Movies","Shows","All apps")).forEachIndexed { i,label ->
            val x = 169f+157*i
            val on = p==4+i
            val fg = if(on) black else white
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
            text(label,x,986f,23f,146f,white,true,true)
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
        drawColor(0x66000000)
        save()
        translate(160f*(1-t)*(1-t),0f)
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
        val quick=listOf(if(v.dim) "Dim light" else "Full light",if(v.arc) "Arc on" else "Arc off","Idle preview")
        quick.forEachIndexed { i,n ->
            val x=1130f+237*i
            val f=i==v.index
            glass(x,190f,219f,136f,36f,f)
            icon(i,x+110,236f,if(f) black else white,1.8f)
            text(n,x+110,295f,24f,215f,if(f) black else white,true,true)
        }
        text("Background",1131f,391f,29f,335f,white,true)
        text(names.getOrNull(v.wallpaper) ?: "Match artwork",1621f,390f,24f,208f,white)
        wallpapers.forEachIndexed { i,res ->
            val x=1130f+178*i
            image(art.local(res),x,416f,160f,116f,24f)
            box(x,416f,160f,116f,24f,0x55000000)
            box(x,416f,160f,116f,24f,0x66ffffff,1.5f)
            text((if(v.wallpaper==i) "✓ " else "")+names[i],x+14,510f,22f,141f,white,true)
            if(v.index==i+3) box(x-5,411f,170f,126f,28f,white,4f)
        }
        val options = listOf("Motion" to if(v.reduced) "Reduced" else "Standard",
            "CineLive" to "TV Listings", "Apps & dock" to "Manage",
            "Check for Updates" to "GitHub Releases", "More settings" to "System & layout")
        glass(1128f,571f,698f,412f,36f,false)
        options.forEachIndexed { i,entry ->
            val y=574f+i*81
            val f=i+7==v.index
            if(f) glass(1133f,y,688f,80f,30f,true)
            else if(i>0) drawLine(1213f,y,1795f,y,paint(0x22ffffff,1.5f))
            icon(i+3,1176f,y+41,if(f) black else white,1.28f)
            text(entry.first,1215f,y+50,26f,333f,if(f) black else white,true)
            text(entry.second,1556f,y+49,22f,213f,if(f) black else white)
            text("›",1780f,y+51,36f,32f,if(f) black else white)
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
