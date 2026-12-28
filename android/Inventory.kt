package `in`.agarwalgajak.stock

import java.math.RoundingMode
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

val presets = "90g|100g|120g|140g|175g|180g|200g|200g (3kg)|200g (4kg)|250g|500g|1kg|2kg|3kg|4kg".split('|')
private val pattern = Regex("""(\d{1,7}(?:\.\d{1,3})?)\s*(kg|g)(?:\s*\(\s*(\d{1,7}(?:\.\d{1,3})?)\s*(kg|g)\s*\))?""")
fun parseWeight(input:String): Pair<String,Int> {
    if(input.trim().endsWith(" (?)")){
        val p=input.trim().removeSuffix(" (?)")
        require("(" !in p)
        return parseWeight(p).first+" (?)" to 0
    }
    val m = pattern.matchEntire(input.lowercase().trim())?.groupValues ?: error("75g, 1.5kg, 250g (5kg)")
    fun part(i:Int):Pair<String,Int> {
        val n = m[i].toBigDecimal()
        val g = n.movePointRight(if(m[i+1]=="kg") 3 else 0).intValueExact()
        require(g in 1..1000000) { "1g – 1000kg" }
        return n.stripTrailingZeros().toPlainString()+m[i+1] to g
    }
    val pack=part(1)
    if(m[3].isEmpty()) return pack
    val box=part(3)
    return "${pack.first} (${box.first})" to box.second
}
fun kg(g:Long) = g.toBigDecimal().movePointLeft(3).setScale(2,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
fun format(g:Long) = if(g<1000) "$g g" else kg(g)+" kg"
fun clean(s:String):String = s.trim().also {
    require(it.isNotBlank() && it.first() !in "=+@-" && it.none(Char::isISOControl)) { "Invalid name / नाम जाँचें" }
}
fun quantity(s:String) = s.toIntOrNull()?.takeIf { it in 0..9999999 } ?: error("Quantity / मात्रा 0–9999999")
open class Named(var en:String,var hi:String,val id:String=UUID.randomUUID().toString()){
    fun title(h:Boolean)=if(h) hi else en
    fun json()=JSONObject().put("id",id).put("nameEn",en).put("nameHi",hi)
}
class Variant(input:String,var qty:Int=0,val id:String=UUID.randomUUID().toString()){
    private val parsed=parseWeight(input)
    val label=parsed.first
    val grams=parsed.second
    val total get()=qty.toLong()*grams
}
class Item(en:String,hi:String,id:String=UUID.randomUUID().toString()):Named(en,hi,id){
    val sizes=mutableListOf<Variant>()
}
class Category(en:String,hi:String,id:String=UUID.randomUUID().toString()):Named(en,hi,id){
    val items=mutableListOf<Item>()
    val sizes get()=items.flatMap{it.sizes}
}
typealias Stock=MutableList<Category>
fun Stock.sizes()=flatMap{it.sizes}
fun List<Variant>.total(h:Boolean)=sumOf{it.qty.toLong()}.toString()+(if(h)" यूनिट" else " units")+"  ·  "+format(sumOf{it.total})+warning(h)
fun Stock.report(day:String)= buildString {
    appendLine("*Agarwal Gajak | अग्रवाल गजक*")
    appendLine("Stock / स्टॉक • $day")
    for(c in this@report) {
        if(c.sizes.none{it.qty>0}) continue
        appendLine("\n*${c.en} / ${c.hi}*")
        for(i in c.items){
            val live=i.sizes.filter{it.qty>0}
            if(live.isNotEmpty()) appendLine("• ${i.en} / ${i.hi} — "+live.joinToString { "${it.label} × ${it.qty}" })
        }
    }
    append("\n*Total / कुल • ${this@report.sizes().total(false)}*")
}
fun Stock.encode(blank:Boolean=false)=JSONArray().also { root ->
    for(c in this) {
        val items=JSONArray()
        root.put(c.json().put("items",items))
        for(i in c.items){
            val sizes=JSONArray()
            items.put(i.json().put("variants",sizes))
            for(v in i.sizes) sizes.put(JSONObject().put("id",v.id).put("label",v.label)
                .put("unitWeightGrams",v.grams).put("qty",if(blank) 0 else v.qty))
        }
    }
}
fun decode(a:JSONArray):Stock {
    val stock=mutableListOf<Category>()
    fun JSONArray.objects()=(0 until length()).map {getJSONObject(it)}
    for(c in a.objects()){
        val cat=Category(clean(c.getString("nameEn")),clean(c.getString("nameHi")),c.getString("id"))
        require(stock.none{it.en.equals(cat.en,true)})
        stock.add(cat)
        for(i in c.getJSONArray("items").objects()){
            val item=Item(clean(i.getString("nameEn")),clean(i.getString("nameHi")),i.getString("id"))
            require(cat.items.none{it.en.equals(item.en,true)})
            cat.items.add(item)
            for(v in i.getJSONArray("variants").objects()){
                val size=Variant(v.getString("label"),quantity(v.get("qty").toString()),v.getString("id"))
                require(size.grams==v.getInt("unitWeightGrams") && item.sizes.none{it.label==size.label})
                item.sizes.add(size)
            }
        }
    }
    return stock
}
const val header="Category_EN,Category_HI,Item_EN,Item_HI,Weight_Label,Unit_Weight_Grams,Quantity,Total_Weight_Kg"
fun Stock.csv(onlyLive:Boolean=false)=buildString {
    append("\uFEFF$header\r\n")
    fun row(vararg fields:String) {
        append(fields.joinToString(","){ "\""+it.replace("\"","\"\"")+"\"" }+"\r\n")
    }
    for(c in this@csv){
        if(!onlyLive && c.items.isEmpty()) row(c.en,c.hi,"","","","","","")
        for(i in c.items){
            if(!onlyLive && i.sizes.isEmpty()) row(c.en,c.hi,i.en,i.hi,"","","","")
            for(v in i.sizes){
                if(onlyLive && v.qty==0) continue
                row(c.en,c.hi,i.en,i.hi,v.label,v.grams.toString(),v.qty.toString(),if(v.unknown)"" else v.total.toBigDecimal().movePointLeft(3).toPlainString())
            }
        }
    }
}
private fun rows(text:String):List<List<String>> {
    val result=mutableListOf<List<String>>()
    var row=mutableListOf<String>()
    val field=StringBuilder()
    var quoted=false
    var closed=false
    val s=text.removePrefix("\uFEFF")+"\n"
    var p=0
    while(p<s.length){
        val ch=s[p++]
        when {
            quoted && ch=='"' && s.getOrNull(p)=='"' -> {field.append('"');p++}
            quoted && ch=='"' -> {quoted=false;closed=true}
            quoted -> field.append(ch)
            ch in ",\r\n" -> {
                row.add(field.toString().trim())
                field.clear()
                closed=false
                if(ch!=','){
                    if(row.any{it.isNotBlank()}) result.add(row)
                    row=mutableListOf()
                }
            }
            ch=='"' && field.isEmpty() && !closed -> quoted=true
            else -> {require(!closed && ch!='"'){"Row ${result.size+1}: quotes"};field.append(ch)}
        }
    }
    require(!quoted){"Unclosed quote / अधूरा उद्धरण"}
    return result
}
fun readCsv(text:String):Stock {
    val data=rows(text)
    require(data.size>1 && data.first()==header.split(',')){"Check CSV header and rows / CSV जाँचें"}
    val stock=mutableListOf<Category>()
    val errors=mutableListOf<String>()
    data.drop(1).forEachIndexed { index,r ->
        try {
            require(r.size==8){"8 columns"}
            val en=clean(r[0])
            val cat=stock.find{it.en.equals(en,true)} ?: Category(en,clean(r[1])).also{stock.add(it)}
            if(r.drop(2).all{it.isBlank()}) return@forEachIndexed
            val name=clean(r[2])
            val item=cat.items.find{it.en.equals(name,true)} ?: Item(name,clean(r[3])).also{cat.items.add(it)}
            if(r.drop(4).all{it.isBlank()}) return@forEachIndexed
            val v=Variant(r[4],quantity(r[6]))
            require(r[5].isBlank() || r[5].toDoubleOrNull()==v.grams.toDouble()){"Weight / वजन"}
            require(item.sizes.none{it.label==v.label}){"Duplicate / दोबारा"}
            item.sizes.add(v)
        } catch(e:Exception){errors.add("#${index+2} ${e.message}")}
    }
    require(errors.isEmpty()){errors.take(20).joinToString("\n")}
    return stock
}
fun Stock.merge(source:Stock){
    for(c in source){
        val cat=find{it.en.equals(c.en,true)}
        if(cat==null){add(c);continue}
        for(i in c.items){
            val item=cat.items.find{it.en.equals(i.en,true)}
            if(item==null){cat.items.add(i);continue}
            for(v in i.sizes){
                val old=item.sizes.find{it.label==v.label}
                if(old==null) item.sizes.add(v) else old.qty=v.qty
            }
        }
    }
}
