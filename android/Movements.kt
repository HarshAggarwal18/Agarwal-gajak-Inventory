package `in`.agarwalgajak.stock

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalTime
import java.time.format.DateTimeFormatter

enum class Action(val en:String,val hi:String){
    SALE("Sold","बिक्री"), REDUCTION("Reduced","कटौती"), CARRY("Carried in","पिछला स्टॉक");
    fun title(h:Boolean)=if(h)hi else en
}

data class Change(val key:String,val en:String,val hi:String,val label:String,val before:Int,val after:Int){
    val count get()=kotlin.math.abs(after-before)
    fun title(h:Boolean)=if(h)hi else en
    fun encode()=JSONArray().put(key).put(en).put(hi).put(label).put(before).put(after)
}

data class Movement(val kind:Action,val lines:List<Change>,val time:String=LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))){
    val count get()=lines.sumOf{it.count.toLong()}
    fun encode()=JSONObject().put("kind",kind.name).put("time",time).put("lines",JSONArray().apply{
        lines.forEach{put(it.encode())}
    })
    fun describe(h:Boolean)=lines.joinToString("\n"){l->
        "${l.title(h)} · ${l.label}\n${l.before} → ${l.after}   (${if(kind==Action.CARRY)"+" else "−"}${l.count})"
    }
}
fun List<Movement>.toJson()=JSONArray().also{array->forEach{array.put(it.encode())}}
fun readMovements(data:JSONArray):List<Movement> = (0 until data.length()).map{n->
    val json=data.getJSONObject(n)
    val kind=Action.valueOf(json.getString("kind"))
    val rows=json.getJSONArray("lines")
    val lines=(0 until rows.length()).map{r->
        val row=rows.getJSONArray(r)
        val l=Change(row.getString(0),row.getString(1),row.getString(2),parseWeight(row.getString(3)).first,
            quantity(row.get(4).toString()),quantity(row.get(5).toString()))
        require(l.count>0 && (l.after>l.before)==(kind==Action.CARRY))
        l
    }
    require(lines.isNotEmpty() && lines.distinctBy{it.key}.size==lines.size)
    Movement(kind,lines,json.getString("time"))
}
fun List<Movement>.units(kind:Action,key:String?=null)=asSequence().filter{it.kind==kind}
    .flatMap{it.lines.asSequence()}.filter{key==null || key==it.key}.sumOf{it.count.toLong()}

private fun change(c:Category,i:Item,v:Variant,q:Int)=Change(v.id,"${c.en} / ${i.en}","${c.hi} / ${i.hi}",v.label,v.qty,q)

// Plans are built on a copy. Only the confirmed plan is written to the selected date.
data class Plan(val next:Stock,val movement:Movement)
fun Stock.deduction(kind:Action,amounts:Map<String,Int>):Plan {
    require(kind!=Action.CARRY && amounts.isNotEmpty())
    val next=decode(encode())
    val pending=amounts.toMutableMap()
    val rows=mutableListOf<Change>()
    for(c in next)for(i in c.items)for(v in i.sizes){
        val q=pending.remove(v.id) ?: continue
        require(q in 1..v.qty){"${i.en} ${v.label} • 1–${v.qty}"}
        rows.add(change(c,i,v,v.qty-q))
        v.qty-=q
    }
    require(pending.isEmpty())
    return Plan(next,Movement(kind,rows))
}

fun Stock.carryFrom(previous:Stock,history:List<Movement>):Plan {
    require(history.none{it.kind==Action.CARRY}){"Already carried / पहले ही जोड़ा गया"}
    val next=decode(encode())
    val rows=mutableListOf<Change>()
    val ids=next.sizes().map{it.id}.toMutableSet()
    for(source in previous)for(old in source.items){
        val live=old.sizes.filter{it.qty>0}
        if(live.isEmpty()) continue
        // A moved product keeps its identity. Independently imported dates match by CSV names.
        var c=next.find{cat->cat.items.any{it.id==old.id}}
        if(c==null)c=next.find{it.id==source.id} ?: next.find{it.en.equals(source.en,true)}
            ?: Category(source.en,source.hi,source.id).also{next.add(it)}
        val item=c.items.find{it.id==old.id} ?: c.items.find{it.en.equals(old.en,true)}
            ?: Item(old.en,old.hi,old.id).also{c.items.add(it)}
        for(incoming in live){
            val v=item.sizes.find{it.label==incoming.label} ?: (
                if(ids.add(incoming.id))Variant(incoming.label,id=incoming.id) else Variant(incoming.label)
            ).also{item.sizes.add(it)}
            require(v.qty+incoming.qty<=9999999){"${item.en} ${v.label} • max 9999999"}
            rows.add(change(c,item,v,v.qty+incoming.qty))
            v.qty+=incoming.qty
        }
    }
    require(rows.isNotEmpty()){"No remaining units / स्टॉक नहीं बचा"}
    require(rows.distinctBy{it.key}.size==rows.size)
    return Plan(next,Movement(Action.CARRY,rows))
}
fun Stock.undo(last:Movement):Stock{
    val next=decode(encode())
    val sizes=next.sizes().associateBy{it.id}
    for(l in last.lines){
        val v=sizes[l.key]
        require(v!=null && v.qty==l.after && v.label==l.label){"Stock changed since entry / स्टॉक बदल चुका है"}
        v.qty=l.before
    }
    return next
}

fun List<Movement>.note(hi:Boolean):String {
    if(isEmpty())return ""
    val sold=units(Action.SALE)
    val reduced=units(Action.REDUCTION)
    val carried=units(Action.CARRY)
    return buildString{
        if(carried>0)append(if(hi)"\nपिछला स्टॉक +$carried" else "\nCarried in +$carried")
        if(sold+reduced>0)append(if(hi)"\nबिक्री −$sold · अन्य कटौती −$reduced" else "\nSold −$sold · Other reductions −$reduced")
    }
}
