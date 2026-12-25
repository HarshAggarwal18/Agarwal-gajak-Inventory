import `in`.agarwalgajak.stock.*
import org.json.JSONArray
import java.io.File

fun main(args:Array<String>){
val catalog=readCsv(File("android/assets/catalog.csv").readText())
check(catalog.size==7 && catalog.sumOf{it.items.size}==18)
check(catalog.sizes().size==35 && catalog.sizes().all{it.qty==0})
val first=decode(catalog.encode())
val original=if(args.isNotEmpty())readCsv(File(args[0]).readText()) else readCsv(catalog.csv())
if(args.isNotEmpty()){
    check(original.sizes().sumOf{it.qty}==336)
    check(original.sizes().sumOf{it.total}==234280L)
}
first.merge(original)
first.merge(original)
check(first.sizes().size==35)
first.first().items.first().sizes.add(Variant("250g (5kg)",2))
val second=decode(first.encode(true))
check(second.sizes().all{it.qty==0})
second.sizes().last().qty=9
check(first.first().items.first().sizes.last().total==10000L)
check(first.sizes().last().qty==0)
check(second.sizes().last().total==36000L)
first.first().en="Quoted, \"name\""
check(readCsv(first.csv()).csv()==first.csv())
check(decode(JSONArray(first.encode().toString())).csv()==first.csv())
check(first.report("2026-01-01").contains("250g (5kg) × 2"))
check(runCatching{readCsv(first.csv()+first.csv().lines()[1])}.isFailure)
check(parseWeight(" 1.50 KG ").second==1500)
println("Kotlin checks passed: "+original.sizes().total(false))
}
