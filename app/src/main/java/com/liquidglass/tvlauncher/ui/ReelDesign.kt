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
    fun clear() = art.clear()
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

    private fun Canvas.disc(cx: Float,cy: Float,r: Float,fraction: Float,turn: Float=0f) {
        save()
        translate(cx,cy)
        scale(r/310f,r/310f)
        save()
        rotate(35f*turn)
        drawCircle(0f,0f,310f,paint(Color.WHITE,0f,shine))
        restore()
        for (i in 104..303 step 4) drawCircle(0f,0f,i.toFloat(),paint(0x16ffffff,1f))
        drawCircle(0f,0f,309f,paint(0x88ffffff.toInt(),2f))
        drawCircle(0f,0f,301f,paint(black,7f))
        drawCircle(0f,0f,101f,paint(black))
        drawCircle(0f,0f,96f,paint(0x44ffffff,2f))
        drawCircle(0f,0f,27f,paint(0x55ffffff,7f))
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
        accent = art.accent(v.selected)
        drawColor(black)
        if (v.wallpaper in wallpapers.indices && v.page in listOf(ReelPage.Home,ReelPage.Control)) {
            image(art.local(wallpapers[v.wallpaper],true),0f,0f,1920f,1080f)
            drawColor(0xb0091019.toInt())
        }
        val glow = RadialGradient(1410f,458f,910f,alpha(accent,if(v.dim) 33 else 107),0,Shader.TileMode.CLAMP)
        drawRect(0f,0f,1920f,1080f,paint(Color.WHITE,0f,glow))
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
        val item = v.selected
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
        disc(1470f-turn*182,536f,310f,item?.progress ?: 0f,turn)
        sleeve(bitmap,title,1007f+turn*57,192f,462f-turn*37,688f)
        restore()
        val temp = m.weather.tempF?.let { "$it°" }.orEmpty()
        if(idle>0) {
            saveLayerAlpha(0f,300f,990f,780f,(idle*255).toInt())
            text(day.format(Date()).uppercase(),111f,415f,25f,810f,accent,true)
            text(clock.format(Date()),105f,585f,132f,815f)
            text("$temp   ${m.weather.condition}",111f,667f,32f,800f,muted)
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
        if (item?.remainingMs != null && !m.usingStarters && item.programTable != "local") {
            val end = Date(System.currentTimeMillis() + item.remainingMs)
            drawCircle(752f,718f,13f,paint(accent,2f))
            drawLine(752f,710f,752f,718f,paint(accent,2f))
            drawLine(752f,718f,758f,721f,paint(accent,2f))
            text("Ends ${clock.format(end)}",778f,727f,24f,212f,muted)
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
        val match = if(card==null || m.usingStarters) null else m.cw.firstOrNull {
            it.id==card.id || (card.imdbId!=null && it.imdbId==card.imdbId)
        }
        val title = card?.name ?: m.catalogMessage(tv)
        text(title,103f,312f,if(title.length>22) 60f else 84f,980f,white,true)
        text(match?.subtitle ?: card?.meta.orEmpty(),106f,368f,27f,880f)
        description(match?.synopsis ?: card?.synopsis.orEmpty(),106f,422f,830f)
        text(v.shelvesNames[v.row],106f,554f,33f,825f,white,true)
        text("↑ ↓  Categories     ·     ${if(card==null) 0 else v.index+1} / ${cards.size}    ·    OK to play",1260f,554f,23f,560f,muted)
        val first = (v.index-2).coerceIn(0,(cards.size-5).coerceAtLeast(0))
        var x = 107f
        for(i in first until min(first+5,cards.size)) {
            val c = cards[i]
            val active = i==v.index
            val w = if(active) 251f else 232f
            val y = 816f-w*.75f
            if(active) {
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
        val panel=LinearGradient(1080f,48f,1740f,1026f,0xff25313f.toInt(),0xff10151d.toInt(),Shader.TileMode.CLAMP)
        drawRoundRect(1080f,45f,1875f,1035f,42f,42f,paint(Color.WHITE,0f,panel))
        box(1080f,45f,795f,990f,42f,0x44ffffff,2f)
        text("Control Center",1132f,145f,49f,695f,white,true)
        val quick=listOf(if(v.dim) "Dim light" else "Full light",if(v.arc) "Arc on" else "Arc off","Idle preview")
        quick.forEachIndexed { i,n ->
            val x=1130f+237*i
            val f=i==v.index
            box(x,190f,219f,127f,22f,if(f) white else 0x18ffffff)
            text(listOf("☀","◔","☾")[i],x+110,246f,38f,130f,if(f) black else white,true,true)
            text(n,x+110,290f,24f,215f,if(f) black else white,true,true)
        }
        text("Home background    ·    "+(names.getOrNull(v.wallpaper) ?: "Reel lighting"),1131f,383f,27f,680f)
        wallpapers.forEachIndexed { i,res ->
            val x=1130f+178*i
            image(art.local(res),x,416f,160f,116f,15f)
            box(x,416f,160f,116f,15f,0x66000000)
            text((if(v.wallpaper==i) "✓ " else "")+names[i],x+11,514f,22f,145f,white,true)
            if(v.index==i+3) box(x-5,411f,170f,126f,18f,accent,4f)
        }
        val options = listOf("Motion" to if(v.reduced) "Reduced" else "Standard",
            "CineLive" to "TV Listings", "Apps & dock" to "Manage",
            "Check for Updates" to "GitHub Releases", "More settings" to "System & layout")
        options.forEachIndexed { i,entry ->
            val y=582f+i*83
            val f=i+7==v.index
            if(f) box(1127f,y,700f,77f,15f,white)
            text(entry.first,1143f,y+49,26f,420f,if(f) black else white,true)
            text(entry.second,1580f,y+48,22f,230f,if(f) black else muted)
        }
        restore()
    }
}
