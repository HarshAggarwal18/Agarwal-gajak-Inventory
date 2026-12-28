package `in`.agarwalgajak.stock

val Variant.isBundle get() = '(' in label
val Variant.pack get() = label.substringBefore(" (")
val Variant.bundle get() = label.substringAfter('(',"").removeSuffix(")")
val Variant.unknown get() = grams==0 && qty>0
fun List<Variant>.warning(hi:Boolean)=if(none{it.unknown}) "" else if(hi) " + अज्ञात" else " + pending"

fun bundleLabel(pack:String,weight:String):String{
    val p=parseWeight(pack)
    require('(' !in p.first){"Pack / पैक • 200g"}
    if(weight.isBlank())return "${p.first} (?)"
    val w=parseWeight(weight)
    require('(' !in w.first && w.second>=p.second){"Bundle must weigh at least one pack / बंडल का वजन जाँचें"}
    return "${p.first} (${w.first})"
}

// Add shortcuts with zero counts only. Legacy packs and cartons keep their recorded counts.
fun Stock.withDefaults():Stock=apply{
    for(c in this)for(i in c.items){
        val size=when{
            c.en.equals("Khasta",true) && i.en.lowercase() in setOf("gajak","til mungfali","til patti","roll","tikki")->"5kg"
            c.en.equals("Punjabi",true) && i.en.equals("Punjabi",true)->"4kg"
            else->continue
        }
        val label=bundleLabel("200g",size)
        val key=i.id+"-bundle-default"
        if(i.sizes.none{it.label==label || it.id==key})i.sizes.add(Variant(label,id=key))
    }
}

class BundleChange(val category:Category,val product:Item,val old:Variant?,val label:String){
    private val newId=java.util.UUID.randomUUID().toString()
    // Stable IDs survive renames. Imports generate new IDs so fall back to the original CSV key.
    fun applyTo(a:Stock):Boolean {
        val item=a.flatMap{it.items}.singleOrNull{it.id==product.id}
            ?:a.find{it.en.equals(category.en,true)}?.items?.find{it.en.equals(product.en,true)}
            ?:return false
        val previous=old?.let{v->item.sizes.find{it.id==v.id} ?: item.sizes.find{it.label==v.label}}
        val target=item.sizes.find{it.label==label}
        if(previous==null){
            if(target!=null)return false
            item.sizes.add(Variant(label,id=newId))
        }else{
            if(previous===target)return false
            if(target!=null){
                require(target.qty==0 || previous.qty==0){"${item.en} • $label already has stock / स्टॉक पहले से है"}
                item.sizes.remove(target)
            }
            item.sizes[item.sizes.indexOf(previous)]=Variant(label,previous.qty+(target?.qty?:0),previous.id)
        }
        return true
    }
}

// An unrelated rename or add must not promote a day-only correction to the template.
fun Stock.preserveScopedSizes(previous:Stock,template:Stock){
    val before=previous.flatMap{it.items}.associateBy{it.id}
    val defaults=template.flatMap{it.items}.associateBy{it.id}
    for(item in flatMap{it.items}){
        val old=before[item.id] ?: continue
        val base=defaults[item.id] ?: continue
        val removed=old.sizes.filter{v->item.sizes.none{it.id==v.id}}
        val added=item.sizes.filter{v->old.sizes.none{it.id==v.id}}
        item.sizes.clear()
        item.sizes.addAll(base.sizes.filter{b->removed.none{it.id==b.id}})
        for(v in added)if(item.sizes.none{it.label==v.label})item.sizes.add(v)
    }
}
