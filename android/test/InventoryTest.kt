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
val days=List(2){decode(catalog.encode()).withDefaults()}
check(days[0].sizes().size==41)
val cat=days[0].first()
val product=cat.items.first()
val size=product.sizes.last()
check(size.grams==5000)
check(days[0].first{it.en=="Punjabi"}.sizes.last().grams==4000)
size.qty=5
days[1].first().items.first().sizes.last().qty=2
val edit=BundleChange(cat,product,size,bundleLabel("200g","4.5kg"))
days.forEach{check(edit.applyTo(it))}
check(days[0].sizes().sumOf{it.total}==22500L)
check(days[1].sizes().sumOf{it.total}==9000L)
val unfinished=BundleChange(cat,product,null,bundleLabel("90g",""))
unfinished.applyTo(days[1])
val pending=days[1].first().items.first().sizes.last()
pending.qty=3
check(pending.unknown && pending.total==0L)
check(decode(days[1].encode()).csv()==days[1].csv())
check(readCsv(days[1].csv()).csv()==days[1].csv())
val complete=BundleChange(cat,product,pending,bundleLabel("90g","3kg"))
check(complete.applyTo(days[1]))
check(days[1].sizes().sumOf{it.total}==18000L)
check(days[0].sizes().sumOf{it.total}==22500L)
val conflict=BundleChange(cat,product,days[1].first().items.first().sizes.last(),"200g (4.5kg)")
check(runCatching{conflict.applyTo(days[1])}.isFailure)
println("Bundle corrections and missing weights passed")
}
