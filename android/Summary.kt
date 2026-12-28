package `in`.agarwalgajak.stock

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun Variant.description(item:Item,hi:Boolean)=when {
    !isBundle -> label
    unknown -> pack+if(hi)" / वजन बाकी" else " / pending"
    item.en.equals("Punjabi",true) && pack=="200g" -> bundle+if(hi)" बंडल" else " bundle"
    else -> "$pack / $bundle"
}

data class ReportLine(val text:String,val x:Int=0,val space:Int=0,val rule:Boolean=false)

// Logical column offsets keep quantities aligned even when product names wrap.
fun Stock.reportLines(day:LocalDate,hi:Boolean,limit:Int):List<ReportLine>{
    fun t(en:String,h:String)=if(hi)h else en
    val lines=mutableListOf<ReportLine>()
    val date=day.format(DateTimeFormatter.ofPattern("dd MMM yyyy",if(hi) Locale("hi","IN") else Locale.ENGLISH)).uppercase(Locale.ENGLISH)
    lines.add(ReportLine("*"+t("GAJAK STOCK","गजक स्टॉक")+" – $date*"))
    val low=mutableListOf<Pair<String,Int>>()
    val zero=mutableListOf<String>()
    val groups=listOf("🍪 "+t("KHASTA","खस्ता"),"🍘 "+t("KADAKA","कड़का"),"📦 "+t("OTHER","अन्य"))
    val entries=flatMap{c->c.items.map{c to it}}
    val duplicates=entries.groupingBy{it.second.title(hi)}.eachCount()
    for((idx,header) in groups.withIndex()){
        var started=false
        for((c,item) in entries){
            val group=when(c.en.lowercase()){"khasta"->0;"kadaka"->1;else->2}
            if(group!=idx)continue
            var name=item.title(hi)
            if(duplicates.getValue(name)>1)name=c.title(hi)+" "+name
            val live=item.sizes.filter{it.qty>0}
            if(live.isEmpty()){zero.add(name);continue}
            if(!started){lines.add(ReportLine(header,space=1));started=true}
            for((n,v) in live.withIndex()){
                val title=if(n==0)"$name:" else ""
                val desc=v.description(item,hi)
                val value=v.qty.toString().padStart(3)+" ($desc)"
                lines.add(ReportLine(title+"\t"+value))
                if(v.qty<=limit)low.add("$name ${v.label}" to v.qty)
            }
        }
    }
    lines.add(ReportLine("",space=1,rule=true))
    lines.add(ReportLine("🚨 "+t("ZERO STOCK","स्टॉक खत्म")))
    if(zero.isEmpty())lines.add(ReportLine(t("None","कोई नहीं")))
    else zero.forEach{lines.add(ReportLine("• $it"))}
    lines.add(ReportLine("⚠️ "+t("LOW STOCK (Banana hai)","कम स्टॉक (बनाना है)"),space=1))
    if(low.isEmpty())lines.add(ReportLine(t("None","कोई नहीं")))
    else low.sortedBy{it.second}.forEach{(name,q)->lines.add(ReportLine("• $name\t– $q",26))}
    if(sizes().any{it.unknown})lines.add(ReportLine(t("Pending weights excluded from totals","अज्ञात वजन कुल में शामिल नहीं है"),space=1))
    return lines
}

@JvmOverloads fun Stock.image(day:LocalDate,hi:Boolean,limit:Int,events:List<Movement> = emptyList()):Bitmap {
    val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{
        color=Color.WHITE;typeface=Typeface.MONOSPACE;textSize=40f
    }
    val width=1080
    val margin=24f
    val cell=paint.measureText("0")
    val step=if(hi)66f else 55f
    var y=margin-paint.ascent()
    val draws=mutableListOf<Triple<String,Float,Float>>()
    var ruleY=0f
    fun write(text:String,start:Float){
        var rest=text
        while(rest.isNotEmpty()){
            val end=paint.breakText(rest,true,width-margin-start,null)
            require(end>0){"Text is too wide"}
            draws.add(Triple(rest.take(end),start,y))
            rest=rest.drop(end)
            if(rest.isNotEmpty())y+=step
        }
    }
    for(line in reportLines(day,hi,limit)){
        y+=line.space*step
        if(line.rule){ruleY=y-step*0.35f;y+=step*.55f;continue}
        val first=line.text.substringBefore('\t')
        write(first,margin)
        if('\t' in line.text){
            val second=line.text.substringAfter('\t')
            val x=margin+cell*(if(line.x==0)13 else line.x)
            val indent=second.length-second.trimStart().length
            if(paint.measureText(first)+margin>x+cell*(indent-0.5f))y+=step
            write(second,x)
        }
        y+=step
    }
    val activityStart=draws.size
    for(line in events.note(hi).lines().filter{it.isNotBlank()}){
        y+=step;write(line,margin)
    }
    if(events.isNotEmpty())y+=step
    require(y<=16000){"Report too long. Use CSV / CSV इस्तेमाल करें"}
    val bitmap=Bitmap.createBitmap(width,y.toInt(),Bitmap.Config.ARGB_8888)
    val canvas=Canvas(bitmap)
    canvas.drawColor(Color.BLACK)
    draws.forEachIndexed{idx,(text,x,baseline)->
        if(idx==activityStart)paint.color=0xff79dfaa.toInt()
        canvas.drawText(text,x,baseline,paint)
    }
    paint.strokeWidth=5f
    canvas.drawLine(margin,ruleY,margin+cell*28,ruleY,paint)
    return bitmap
}
