package `in`.agarwalgajak.stock

import android.app.*
import android.content.*
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.*
import android.view.*
import android.widget.*
import org.json.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.io.ByteArrayOutputStream

class MainActivity: Activity() {
    private val prefs by lazy { getSharedPreferences("daily", MODE_PRIVATE) }
    private var day=LocalDate.now()
    private var hi=false
    private var active:Category?=null
    private var query=""
    private var filter=0
    private var stock:Stock=mutableListOf()
    private val tags=linkedSetOf<String>()
    private lateinit var cards:LinearLayout
    private lateinit var scroll:ScrollView
    private lateinit var grand:TextView
    private lateinit var weightTotal:TextView
    private lateinit var inventoryHeading:View
    private val plate by lazy { assets.open("gajak.png").use { BitmapFactory.decodeStream(it) }.apply{setHasMipMap(true)} }
    private fun symbol(name:String,size:Int=20,color:Int=wine) =
        requireNotNull(getDrawable(resources.getIdentifier(name,"drawable",packageName))).mutate().apply {
            setTint(color)
            setBounds(0,0,dp(size),dp(size))
        }
    private fun <V:TextView> V.icon(name:String,color:Int=wine,size:Int=17):V=apply{
        setCompoundDrawables(symbol(name,size,color),null,null,null)
        compoundDrawablePadding=dp(6)
    }
    private fun serif(s:String,size:Int,color:Int=ink)=label(s,size,color).apply{
        typeface=Typeface.create("serif",Typeface.BOLD)
    }
    private fun surface()=bg(white,16).apply{setStroke(dp(1),0xffeae3da.toInt())}
    private fun editButton(what:String,fn:()->Unit)=button("",white,wine,fn).apply{
        contentDescription=t("Edit ","बदलें ")+what
        setCompoundDrawables(symbol("edit",17,muted),null,null,null)
        pad(12,8)
    }
    private fun LinearLayout.divider()=addView(View(this@MainActivity).apply{
        setBackgroundColor(0xffefe9e2.toInt())
    },LinearLayout.LayoutParams(-1,dp(1)).apply{topMargin=dp(7);bottomMargin=dp(3)})
    private fun roundedDialog(d:AlertDialog){
        d.window?.setBackgroundDrawable(android.graphics.drawable.InsetDrawable(bg(white,22),dp(10)))
        for(code in listOf(-1,-2,-3)) d.getButton(code)?.setTextColor(wine)
    }
    private val wine=Color.rgb(115,26,50)
    private val peach=Color.rgb(252,239,233)
    private val cream=Color.rgb(250,248,243)
    private val ink=Color.rgb(49,34,37)
    private val muted=Color.rgb(102,87,83)
    private val gold=Color.rgb(255,220,149)
    private val white=Color.WHITE
    private fun t(en:String,h:String)=if(hi) h else en
    private fun dp(x:Int)=(x*resources.displayMetrics.density+0.5f).toInt()
    private fun View.pad(x:Int,y:Int=x)=setPadding(dp(x),dp(y),dp(x),dp(y))
    private fun bg(c:Int,r:Int=12)=GradientDrawable().apply{setColor(c);cornerRadius=dp(r).toFloat()}
    private fun panel(horizontal:Boolean=false)=LinearLayout(this).apply{
        orientation=if(horizontal) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        gravity=Gravity.CENTER_VERTICAL
    }
    private fun LinearLayout.put(v:View,w:Float=0f,gap:Int=0){
        val row=orientation==LinearLayout.HORIZONTAL
        val width=if(!row) -1 else if(w>0) 0 else -2
        addView(v,LinearLayout.LayoutParams(width,if(!row && w>0) 0 else -2,w).apply{
            if(row) leftMargin=dp(gap) else topMargin=dp(gap)
        })
    }
    private fun label(s:String,size:Int=15,color:Int=ink,bold:Boolean=false)=TextView(this).apply{
        text=s;textSize=size.toFloat();setTextColor(color)
        if(bold) setTypeface(Typeface.DEFAULT_BOLD)
    }
    private fun button(s:String,c:Int=peach,fg:Int=wine,action:()->Unit)=label(s,14,fg,true).apply{
        gravity=Gravity.CENTER;pad(9,7);minHeight=dp(42);minimumWidth=dp(38)
        background=android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x22000000),bg(c),null)
        isFocusable=true
        setOnClickListener{action()}
    }
    private fun input(h:String,s:String="")=EditText(this).apply{
        hint=h;setText(s);setSingleLine();setTextColor(ink);textSize=16f
        setHintTextColor(muted);background=bg(cream);pad(11,10)
    }
    private fun EditText.watch(fn:(String)->Unit)=addTextChangedListener(object:TextWatcher{
        override fun afterTextChanged(e:Editable?){fn(e.toString())}
        override fun beforeTextChanged(s:CharSequence?,a:Int,b:Int,c:Int){}
        override fun onTextChanged(s:CharSequence?,a:Int,b:Int,c:Int){}
    })
    private fun toast(msg:String)=Toast.makeText(this,msg,Toast.LENGTH_SHORT).show()
    private fun dialog(title:String)=AlertDialog.Builder(this).setTitle(title).setNegativeButton(t("Cancel","रद्द करें"),null)
    private fun confirm(msg:String,fn:()->Unit){
        dialog(msg).setPositiveButton(t("Confirm","पुष्टि करें")){_,_->fn()}.show()
    }
    private fun choose(title:String,options:List<Pair<String,()->Unit>>){
        dialog(title).setItems(options.map{it.first}.toTypedArray()){_,n->options[n].second()}.show()
    }
    private fun editor(title:String,body:LinearLayout,save:()->Unit){
        body.pad(18,9)
        val d=dialog(title).setView(ScrollView(this).apply{addView(body)}).setPositiveButton(t("Save","सेव करें"),null).show()
        roundedDialog(d)
        body.tag=d
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            try{save();d.dismiss()}catch(e:Exception){toast(e.message.orEmpty())}
        }
    }
    private fun load(d:LocalDate):Stock?=prefs.getString("day:$d",null)?.let{decode(JSONArray(it))}
    private fun defaultCatalog()=assets.open("catalog.csv").bufferedReader().use{readCsv(it.readText())}.withDefaults()
    private fun catalog()=prefs.getString("catalog",null)?.let{decode(JSONArray(it))} ?: defaultCatalog()

    private fun upgradeBundles(){
        if(prefs.getBoolean("bundles",false))return
        val edit=prefs.edit()
        for((key,value) in prefs.all)if(key.startsWith("day:")){
            edit.putString(key,decode(JSONArray(value as String)).withDefaults().encode().toString())
        }
        edit.putString("catalog",catalog().withDefaults().encode(true).toString())
        edit.putBoolean("bundles",true).apply()
    }
    private fun bundleEditor(c:Category,i:Item,v:Variant?=null){
        val body=panel()
        val pack=input("200g",v?.pack ?: i.sizes.firstOrNull{it.pack=="200g"}?.pack ?: i.sizes.firstOrNull()?.pack ?: "200g")
        val mass=input("5kg, 3.5kg",v?.bundle?.takeUnless{it=="?"}.orEmpty())
        body.put(label(i.title(hi),18,wine,true))
        body.put(label(t("Retail pack","पैक का वजन"),14,muted),gap=10)
        body.put(pack,gap=5)
        body.put(label(t("Whole bundle weight","पूरे बंडल का वजन"),14,muted),gap=12)
        body.put(mass,gap=5)
        val quick=panel(true)
        for(w in listOf("3kg","3.5kg","4kg","5kg")) quick.put(button(w){mass.setText(w)},1f,2)
        body.put(quick,gap=6)
        body.put(label(t("Leave blank to enter later. Pending bundles count as units only.",
            "वजन बाद में देने के लिए खाली छोड़ें। अभी केवल गिनती जुड़ेगी।"),13,muted),gap=8)
        if(v!=null && !v.isBundle)body.put(label(t("Convert these pack counts into bundles. Use + Bundle to keep loose packs separate.",
            "इन पैकों की गिनती बंडल में बदलें। अलग रखने के लिए + बंडल चुनें।"),14,wine,true),gap=8)
        val all=CheckBox(this).apply{text=t("Apply to all dates, including new days","सभी पुराने और नए दिनों पर लागू करें")}
        body.put(all,gap=10)
        editor(t("Bundle size","बंडल का वजन"),body){
            fun unit(s:String,u:String)=s.trim().let{if(it.toBigDecimalOrNull()!=null)it+u else it}
            val label=bundleLabel(unit(pack.text.toString(),"g"),unit(mass.text.toString(),"kg"))
            val change=BundleChange(c,i,v,label)
            val current=decode(stock.encode())
            val applied=change.applyTo(current)
            require(applied || all.isChecked){t("This size already exists","यह वजन पहले से है")}
            val changes=mutableMapOf<String,String>()
            if(all.isChecked){
                for((key,value) in prefs.all)if(key.startsWith("day:") && key!="day:$day"){
                    val a=decode(JSONArray(value as String))
                    if(change.applyTo(a))changes[key]=a.encode().toString()
                }
            }
            val template=if(all.isChecked)catalog() else null
            template?.let{change.applyTo(it)}
            val count=changes.size+1
            val scope=if(all.isChecked)t("All dates • $count including $day + new days","सभी दिन • $day सहित $count दिन और नए दिन") else date(day)
            val msg=i.title(hi)+" • "+(v?.let{it.label+" → "} ?: "")+label+"\n"+scope+
                "\n"+t("Selected day","चुना दिन")+" • "+current.sizes().total(hi)
            confirm(msg){
                val edit=prefs.edit()
                for((key,value) in changes)edit.putString(key,value)
                if(template!=null)edit.putString("catalog",template.encode(true).toString())
                edit.putString("day:$day",current.encode().toString()).apply()
                val selected=active?.id
                stock=current;active=stock.find{it.id==selected}
                filter=0;render(true)
            }
        }
    }

    private fun exportSummary(){
        val limit=input("6",prefs.getInt("lowLimit",6).toString()).apply{
            inputType=InputType.TYPE_CLASS_NUMBER
        }
        val body=panel().apply{pad(16,10)}
        body.put(label(date(day),17,wine,true))
        body.put(label(t("Low stock • units up to","कम स्टॉक • अधिकतम यूनिट"),14,muted),gap=14)
        body.put(limit,gap=6)
        body.put(label(t("Zero stock lists products with no units in any size.",
            "जिस उत्पाद के सभी वजन खाली हैं वह शून्य स्टॉक में दिखेगा।"),14,muted),gap=8)
        val d=dialog(t("Day summary • PNG","दिन का सारांश • PNG")).setView(body)
            .setPositiveButton(t("Save PNG","PNG सेव करें"),null).show()
        roundedDialog(d)
        d.getButton(-1).setOnClickListener{
            try{
                val n=quantity(limit.text.toString())
                val bitmap=stock.image(day,hi,n,history)
                try{
                    cacheDir.resolve("summary.png").outputStream().use{check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))}
                }finally{bitmap.recycle()}
                prefs.edit().putInt("lowLimit",n).apply()
                d.dismiss()
                startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("image/png").putExtra(Intent.EXTRA_TITLE,"gajak_summary_$day.png"),4)
            }catch(e:Exception){toast(e.message.orEmpty())}
        }
    }

    private val green=0xff146445.toInt()
    private val mint=0xffe2f4eb.toInt()
    private var history=listOf<Movement>()
    private fun historyFor(date:LocalDate)=readMovements(JSONArray(prefs.getString("moves:$date","[]")))
    private fun commitStock(next:Stock,events:List<Movement>){
        val selected=active?.id
        stock=next
        history=events
        active=stock.find{it.id==selected}
        save()
        render(true)
    }
    private fun showHistory()=manager(t("Stock activity","स्टॉक का रिकॉर्ड")){body,d->
        body.put(label(date(day),14,wine,true))
        val sold=history.units(Action.SALE)
        val reduced=history.units(Action.REDUCTION)
        body.put(label(t("Total deducted","कुल कटौती")+"  −${sold+reduced}",20,green,true),gap=10)
        body.put(label(t("Sold $sold  ·  Other reductions $reduced","बिक्री $sold  ·  अन्य कटौती $reduced"),14,green))
        if(history.isEmpty())body.put(label(t("No entries yet","अभी कोई एंट्री नहीं"),14,muted),gap=12)
        for((n,event) in history.asReversed().withIndex()){
            body.divider()
            val color=if(event.kind==Action.CARRY)wine else green
            body.put(label("${event.time}   ${event.kind.title(hi)}  ·  ${event.count}",16,color,true))
            body.put(label(event.describe(hi),14,ink),gap=6)
            if(n==0)body.put(button(t("Undo last entry","पिछली एंट्री वापस लें"),cream){
                confirm(t("Undo this entry?","एंट्री वापस लें?")+"\n"+event.describe(hi)){
                    try{
                        val next=stock.undo(event)
                        d.dismiss()
                        commitStock(next,history.dropLast(1))
                    }catch(e:Exception){toast(e.message.orEmpty())}
                }
            },gap=6)
        }
    }
    private fun review(plan:Plan,editor:Dialog?=null){
        val e=plan.movement
        val carry=e.kind==Action.CARRY
        val title=when(e.kind){
            Action.SALE->t("Confirm sale","बिक्री की पुष्टि")
            Action.REDUCTION->t("Confirm reduction","कटौती की पुष्टि")
            Action.CARRY->t("Carry remaining stock","बचा स्टॉक जोड़ें")
        }
        val intro=if(carry)t("Add ${e.count} units from ${day.minusDays(1)} to $day? Existing counts will increase. Skip if already counted.",
            "${day.minusDays(1)} से ${e.count} यूनिट $day में जोड़ें? पहले से गिना है तो न जोड़ें।")
            else t("Deduct ${e.count} units on $day?","$day को ${e.count} यूनिट घटाएँ?")
        val target=day
        val original=stock
        val d=dialog(title).setMessage(intro+"\n\n"+e.describe(hi)+"\n\n"+
            t("Stock after","बाद में स्टॉक")+" • "+plan.next.sizes().total(hi))
            .setPositiveButton(t("Confirm","पुष्टि करें")){_,_->
                if(target==day && original===stock){
                    editor?.dismiss()
                    commitStock(plan.next,history+e)
                    toast("✓ "+e.kind.title(hi)+" · "+e.count)
                }
            }.show()
        roundedDialog(d)
    }
    private fun movementPanel(body:LinearLayout,last:Stock?){
        val actions=panel(true)
        actions.put(button(t("+ Add sale","+ बिक्री"),green,white){entry(Action.SALE)},1f)
        actions.put(button(t("− Reduce stock","− स्टॉक घटाएँ"),mint,green){entry(Action.REDUCTION)},1f,7)
        body.put(actions,gap=9)
        val sold=history.units(Action.SALE)
        val reduced=history.units(Action.REDUCTION)
        if(history.isNotEmpty()){
            val box=panel().apply{background=bg(mint);pad(12,9);setOnClickListener{showHistory()}}
            val row=panel(true)
            row.put(label(t("Deducted","कुल कटौती")+"   −${sold+reduced}",16,green,true),1f)
            row.put(label(t("Activity ›","रिकॉर्ड ›"),14,green,true))
            box.put(row)
            box.put(label(t("Sold $sold   ·   Other reductions $reduced","बिक्री $sold   ·   अन्य कटौती $reduced"),13,green))
            body.put(box,gap=6)
        }
        val carried=history.units(Action.CARRY)
        if(carried>0){
            body.put(button(t("Carried in  +$carried units  ✓","पिछला स्टॉक  +$carried यूनिट  ✓"),white){showHistory()},gap=6)
        }else if(last!=null && last.sizes().any{it.qty>0}){
            body.put(button(t("Carry over from ","बचा स्टॉक जोड़ें • ")+date(day.minusDays(1)),white){
                try{review(stock.carryFrom(last,history))}catch(e:Exception){toast(e.message.orEmpty())}
            }.icon("history"),gap=6)
        }
    }

    private fun entry(kind:Action){
        val sale=kind==Action.SALE
        val live=stock.flatMap{c->c.items.flatMap{i->i.sizes.filter{it.qty>0}.map{Triple(c,i,it)}}}
        if(live.isEmpty()){
            toast(t("Enter or carry over stock first","पहले स्टॉक भरें या पिछले दिन से जोड़ें"))
            return
        }
        val sheet=Dialog(this,android.R.style.Theme_Material_Light_NoActionBar)
        val root=panel().apply{setBackgroundColor(cream);isFocusableInTouchMode=true}
        val head=panel().apply{pad(14,10);setBackgroundColor(white)}
        val bar=panel(true)
        bar.put(serif(if(sale)t("Add sale","बिक्री") else t("Reduce stock","स्टॉक घटाएँ"),21,wine),1f)
        bar.put(button(t("Cancel","रद्द करें"),cream){sheet.dismiss()})
        head.put(bar)
        head.put(label(date(day),14,muted))
        val search=input(t("Search items or sizes","उत्पाद या वजन खोजें")).icon("search",muted)
        head.put(search,gap=9)
        val closing=CheckBox(this).apply{text=t("Enter remaining counts instead","बची हुई मात्रा भरें")}
        if(!sale)head.put(closing,gap=5)
        val hint=label("",13,muted)
        head.put(hint,gap=5)
        root.put(head)
        val list=panel().apply{pad(12,6)}
        val area=ScrollView(this).apply{addView(list)}
        root.put(area,1f)
        val bottom=panel().apply{setBackgroundColor(white);pad(14,10)}
        val total=label("",15,green,true)
        bottom.put(total)
        val reviewButton=button(t("Review","जाँचें"),green,white){}
        bottom.put(reviewButton,gap=7)
        root.put(bottom)
        val amounts=mutableMapOf<String,Int>()
        val invalid=mutableSetOf<String>()
        val fields=mutableListOf<EditText>()
        val refresh=mutableListOf<()->Unit>()
        val cards=mutableListOf<Pair<String,View>>()
        fun summarize(){
            val units=amounts.values.sumOf{it.toLong()}
            total.setTextColor(if(invalid.isEmpty())green else wine)
            total.text=if(invalid.isEmpty())t("Selected: ${amounts.size} sizes  ·  −$units units","${amounts.size} वजन चुने  ·  −$units यूनिट")
                else t("Check ${invalid.size} quantities above stock","${invalid.size} मात्रा स्टॉक से अधिक")
            reviewButton.isEnabled=invalid.isEmpty() && units>0
            reviewButton.alpha=if(reviewButton.isEnabled)1f else .46f
        }
        for((c,i,v) in live){
            val card=panel().apply{background=surface();pad(11,9)}
            val row=panel(true)
            val info=panel()
            info.put(label(i.title(hi),16,ink,true))
            info.put(label(c.title(hi)+"  ·  "+v.label,13,muted))
            row.put(info,1f)
            val qty=input("0").apply{
                gravity=Gravity.CENTER;pad(1,7);inputType=InputType.TYPE_CLASS_NUMBER
                filters=arrayOf(InputFilter.LengthFilter(7));setSelectAllOnFocus(true)
                contentDescription=i.title(hi)+" "+v.label
            }
            fields.add(qty)
            fun adjust(n:Int){
                val start=qty.text.toString().toIntOrNull() ?: if(closing.isChecked)v.qty else 0
                qty.setText((start+n).coerceIn(0,v.qty).toString())
                qty.setSelection(qty.length())
            }
            row.put(button("−",mint,green){adjust(-1)})
            row.addView(qty,LinearLayout.LayoutParams(dp(62),-2).apply{leftMargin=dp(3)})
            row.put(button("+",mint,green){adjust(1)},gap=3)
            card.put(row)
            val preview=label("",13,green,true)
            card.put(preview,gap=5)
            val refreshLine:()->Unit={
                val value=qty.text.toString().toIntOrNull()
                val amount=if(value==null)0 else if(closing.isChecked)v.qty-value else value
                val bad=amount !in 0..v.qty
                if(bad)invalid.add(v.id) else invalid.remove(v.id)
                if(!bad && amount>0)amounts[v.id]=amount else amounts.remove(v.id)
                preview.setTextColor(if(bad)wine else if(amount==0)muted else green)
                preview.text=when{
                    bad->t("Only ${v.qty} available","सिर्फ ${v.qty} उपलब्ध")
                    amount==0->t("Available: ${v.qty}","उपलब्ध: ${v.qty}")
                    else->t("${v.qty} available  −$amount  →  ${v.qty-amount} left","${v.qty} उपलब्ध  −$amount  →  ${v.qty-amount} शेष")
                }
                summarize()
            }
            refresh.add(refreshLine)
            qty.watch{refreshLine()}
            list.put(card,gap=6)
            cards.add("${i.en} ${i.hi} ${c.en} ${c.hi} ${v.label}" to card)
        }
        val empty=label(t("No matches","कोई उत्पाद नहीं"),15,muted).apply{visibility=View.GONE}
        list.put(empty,gap=12)
        search.watch{s->
            cards.forEach{(key,v)->v.visibility=if(key.contains(s.trim(),true))View.VISIBLE else View.GONE}
            empty.visibility=if(cards.none{it.second.visibility==View.VISIBLE})View.VISIBLE else View.GONE
            area.scrollTo(0,0)
        }
        fun mode(){
            hint.text=when{
                sale->t("Enter sold units. Each bundle counts as one.","बिकी यूनिट भरें। हर बंडल एक यूनिट है।")
                closing.isChecked->t("Enter what is left. Blank keeps current stock.","बची मात्रा भरें। खाली छोड़ने पर बदलाव नहीं होगा।")
                else->t("Enter units to deduct, excluding recorded sales.","दर्ज बिक्री को छोड़कर घटाने वाली मात्रा भरें।")
            }
            fields.forEachIndexed{n,f->
                val q=f.text.toString().toIntOrNull()
                if(q!=null && q<=live[n].third.qty)f.setText((live[n].third.qty-q).toString())
                f.hint=if(closing.isChecked)live[n].third.qty.toString() else "0"
                refresh[n]()
            }
        }
        mode()
        closing.setOnCheckedChangeListener{_,_->mode()}
        reviewButton.setOnClickListener{
            try{review(stock.deduction(kind,amounts),sheet)}catch(e:Exception){toast(e.message.orEmpty())}
        }
        sheet.setContentView(root)
        sheet.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        if(android.os.Build.VERSION.SDK_INT>=35)root.setOnApplyWindowInsetsListener{v,insets->
            val b=insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
            v.setPadding(b.left,b.top,b.right,b.bottom);insets
        }
        root.requestFocus()
        sheet.show()
    }

    private fun openDate(d:LocalDate){
        day=d
        stock=load(d) ?: catalog()
        history=historyFor(d)
        active=null;filter=0;query=""
        render()
    }
    private fun save(catalog:Boolean=false){
        val edit=prefs.edit().putString("day:$day",stock.encode().toString())
        edit.putString("moves:$day",history.toJson().toString())
        if(catalog) {
            val previous=load(day)
            val template=this.catalog()
            val next=decode(stock.encode(true))
            if(previous!=null) next.preserveScopedSizes(previous,template)
            edit.putString("catalog",next.encode(true).toString())
        }
        edit.apply()
    }
    private fun changed(){
        save(true);filter=0;query="";render(true)
    }
    private fun date(d:LocalDate)=d.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy",if(hi) Locale("hi","IN") else Locale.ENGLISH))
    private fun copy(s:String){
        getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Stock",s))
        toast(t("Summary copied","सारांश कॉपी हुआ"))
    }
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        hi=prefs.getBoolean("hi",false)
        tags.addAll(prefs.getStringSet("tags",emptySet()).orEmpty().sorted())
        window.statusBarColor=wine
        window.navigationBarColor=wine
        upgradeBundles()
        openDate(state?.getString("day")?.let{LocalDate.parse(it)} ?: LocalDate.now())
        if(!prefs.contains("started")){
            prefs.edit().putBoolean("started",true).apply()
            val info=packageManager.getPackageInfo(packageName,0)
            if(info.lastUpdateTime>info.firstInstallTime) dialog("Agarwal Gajak • 2.3")
                .setMessage("Each date starts at zero. Restore your previous JSON backup on the correct date from Data.\n\nहर दिन स्टॉक शून्य से शुरू होता है। सही तारीख चुनकर डेटा से पुराना JSON बैकअप लाएँ।")
                .setPositiveButton("OK",null).show()
        }
    }
    override fun onSaveInstanceState(out:Bundle){out.putString("day",day.toString());super.onSaveInstanceState(out)}
    private fun update(){
        val v=stock.sizes()
        grand.text=v.sumOf{it.qty.toLong()}.toString()
        weightTotal.text=kg(v.sumOf{it.total})+" kg"+v.warning(hi)
    }
    private fun render(keep:Boolean=false){
        val y=if(keep && ::scroll.isInitialized) scroll.scrollY else 0
        val root=panel()
        root.setBackgroundColor(cream)
        if(android.os.Build.VERSION.SDK_INT>=35) root.setOnApplyWindowInsetsListener{v,insets->
            val b=insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
            v.setPadding(b.left,b.top,b.right,b.bottom);insets
        }
        val head=panel().apply{setBackgroundColor(white);pad(12,6);isFocusableInTouchMode=true}
        val bar=panel(true)
        bar.addView(ImageView(this).apply{setImageDrawable(applicationInfo.loadIcon(packageManager))},dp(36),dp(36))
        bar.put(serif("Agarwal Gajak",20,wine),1f,8)
        bar.put(button(t("हिन्दी","English"),white){hi=!hi;prefs.edit().putBoolean("hi",hi).apply();render(true)})

        head.put(bar)
        val days=panel(true)
        days.put(button("‹",cream){openDate(day.minusDays(1))})
        days.put(button(date(day),white){
            DatePickerDialog(this,{_,a,b,c->openDate(LocalDate.of(a,b+1,c))},day.year,day.monthValue-1,day.dayOfMonth).show()
        }.icon("calendar").apply{textSize=13f},1f)
        days.put(button("›",cream){openDate(day.plusDays(1))})
        if(day!=LocalDate.now()) days.put(button(t("Today","आज"),peach){openDate(LocalDate.now())},gap=3)
        head.put(days,gap=4)
        root.put(head)
        val body=panel().apply{pad(12,10)}
        scroll=ScrollView(this).apply{isVerticalScrollBarEnabled=false;addView(body)}
        root.put(scroll,1f)
        val nav=panel(true).apply{
            setBackgroundColor(white);elevation=dp(5).toFloat();pad(5,5)
        }
        fun tab(title:String,image:String,fn:()->Unit){
            val primary=image=="stock"
            val tint=if(primary)wine else muted
            nav.put(button(title,if(primary)peach else white,tint,fn).apply{
                setCompoundDrawables(null,symbol(image,21,tint),null,null)
                compoundDrawablePadding=dp(3)
                textSize=12f;pad(1,5)
            },1f)
        }
        tab(t("Stock","स्टॉक"),"stock"){scroll.smoothScrollTo(0,0)}
        tab(t("Categories","श्रेणियाँ"),"categories"){categories()}
        tab(t("Weights","वजन"),"tags"){manageTags()}
        tab(t("Data","डेटा"),"data"){dataMenu()}
        root.put(nav)
        val hero=panel(true).apply{
            background=GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xff541327.toInt(),0xff8e2841.toInt(),0xff69162d.toInt())).apply{cornerRadius=dp(20).toFloat()}
            clipToOutline=true
        }
        val left=panel().apply{setPadding(dp(16),dp(15),0,dp(14))}
        left.put(label(t("STOCK OVERVIEW","स्टॉक विवरण"),11,gold,true).apply{letterSpacing=.12f})
        val metrics=panel(true)
        val count=panel()
        val weight=panel()
        count.put(label(t("Units","यूनिट"),12,white).icon("stock",gold,15))
        weight.put(label(t("Weight","वजन"),12,white).icon("scale",gold,15))
        fun amount()=serif("",26,white).apply{
            setSingleLine()
            setAutoSizeTextTypeUniformWithConfiguration(11,26,1,android.util.TypedValue.COMPLEX_UNIT_SP)
            height=dp(40)
        }
        grand=amount();weightTotal=amount()
        count.put(grand);weight.put(weightTotal)
        metrics.put(count,0.95f);metrics.put(weight,1.35f,6)
        left.put(metrics,gap=12)
        update()
        left.put(button(t("Copy summary","सारांश कॉपी करें"),gold){copy(stock.report(day.toString())+history.note(hi))}
            .icon("copy").apply{textSize=13f;minHeight=dp(39)},gap=5)
        hero.put(left,1.22f)
        val art=ImageView(this).apply{
            setImageBitmap(plate)
            drawable.setFilterBitmap(true)
            scaleX=1.08f;scaleY=1.08f
            scaleType=ImageView.ScaleType.FIT_CENTER
            adjustViewBounds=true
        }
        hero.addView(art,LinearLayout.LayoutParams(0,dp(144),1f))
        body.put(hero)
        val prev=day.minusDays(1)
        val last=load(prev)
        movementPanel(body,last)
        body.put(button(t("Save day summary as PNG","दिन का सारांश PNG में सेव करें"),peach){exportSummary()}.icon("copy"),gap=8)
        val summary=last?.sizes()?.total(hi) ?: t("No entry","कोई रिकॉर्ड नहीं")
        body.put(button(t("Previous day","पिछला दिन")+"  ·  "+summary+"  ›",white){
            val report=last?.let{it.report(prev.toString())+historyFor(prev).note(hi)} ?: t("No saved entry","कोई रिकॉर्ड नहीं")
            dialog(date(prev)).setMessage(report).setPositiveButton(t("Open date","दिन खोलें")){_,_->openDate(prev)}
                .setNeutralButton(t("Copy","कॉपी")){_,_->copy(report)}.show()
        }.icon("history").apply{textSize=13f;background=surface()},gap=7)
        val tools=panel(true)
        inventoryHeading=tools
        tools.put(serif(t("Inventory","स्टॉक सूची"),23),1f)
        tools.put(button(t("+ Add item","+ उत्पाद जोड़ें"),wine,white){addItem()}.apply{pad(15,7)})
        body.put(tools,gap=14)
        val search=panel(true)
        val field=input(t("Search inventory","उत्पाद खोजें"),query).icon("search",muted).apply{
            background=surface();textSize=14f;minHeight=dp(44)
            watch{query=it;drawCards()}
        }
        search.put(field,1f)
        val filters=listOf(t("All stock","सभी स्टॉक"),t("In stock","उपलब्ध"),t("Out of stock","खाली"))
        search.put(button(filters[filter]+" ▾",white){
            choose(t("Filter","फ़िल्टर"),filters.mapIndexed{n,f->f to {filter=n;render(true)}})
        },gap=6)
        body.put(search,gap=8)
        val chips=panel(true)
        fun chip(c:Category?){
            chips.put(button(c?.title(hi) ?: t("All","सभी"),if(active===c) wine else white,if(active===c) white else wine){
                active=c;render(true);scroll.post{scroll.scrollTo(0,minOf(y,inventoryHeading.top))}
            },gap=4)
        }
        chip(null);stock.forEach{chip(it)}
        chips.put(button(t("+ Category","+ श्रेणी")){editName(null,null)},gap=5)
        body.put(HorizontalScrollView(this).apply{
            isHorizontalScrollBarEnabled=false
            addView(chips)
            val index=stock.indexOf(active)+1
            post{scrollTo((chips.getChildAt(index)?.left ?: 0)-dp(40),0)}
        },gap=9)
        cards=panel();body.put(cards)
        drawCards()
        setContentView(root)
        head.requestFocus()
        scroll.post {scroll.scrollTo(0,y)}
    }
    private fun drawCards(){
        cards.removeAllViews()
        for(c in stock){
            if(active!=null && active!==c) continue
            val items=c.items.filter{i->listOf(c.en,c.hi,i.en,i.hi).any{it.contains(query.trim(),true)} &&
                (filter==0 || i.sizes.any{(it.qty>0)==(filter==1)})}
            if(items.isEmpty() && (filter!=0 || query.isNotBlank())) continue
            val title=panel(true)
            title.addView(View(this).apply{background=bg(0xffd89a39.toInt(),3)},dp(4),dp(22))
            title.put(serif(c.title(hi),19,wine).apply{setOnClickListener{editName(c,null)}},1f,7)
            title.put(editButton(c.title(hi)){editName(c,null)}.apply{background=bg(cream)},gap=3)
            val ct=label(c.sizes.total(hi),13,muted,true)
            title.put(ct,gap=4);cards.put(title,gap=8)
            if(c.items.isEmpty()) cards.put(button(t("+ Add first item","+ पहला उत्पाद जोड़ें")){editName(c,null,true)})
            for(i in items){
                val card=panel().apply{background=surface();pad(12,6)}
                val name=panel(true)
                name.put(label(i.title(hi),18,ink,true),1f)
                name.put(label(i.title(!hi),13,muted),1f,5)
                name.put(editButton(i.title(hi)){editName(c,i)})
                card.put(name)
                val itotal=label(i.sizes.total(hi),13,wine,true)
                for(v in i.sizes){
                    if(filter!=0 && (v.qty>0)!=(filter==1)) continue
                    card.divider()
                    val narrow=resources.configuration.screenWidthDp<365 || resources.configuration.fontScale>1.15
                    val line=panel(true)
                    val details=panel(narrow)
                    details.put(label(v.pack,14,ink,true))
                    details.setOnClickListener{bundleEditor(c,i,v)}
                    val mass=label(if(v.unknown)t("Pending","बाकी") else format(v.total),12,muted)
                    details.put(mass,if(narrow)1f else 0f,if(narrow)14 else 0)
                    if(v.isBundle) details.put(label(v.bundle+t("/bundle","/बंडल")+" ✎",11,wine,true).apply{
                        background=bg(peach,6);pad(4,3);gravity=Gravity.CENTER
                        setOnClickListener{bundleEditor(c,i,v)}
                    })
                    if(narrow) card.put(details,gap=5) else line.put(details,1f)
                    val qty=input("",v.qty.toString()).apply{
                        gravity=Gravity.CENTER;pad(1,8);inputType=InputType.TYPE_CLASS_NUMBER
                        background=bg(cream,9);setTypeface(Typeface.DEFAULT_BOLD)
                        filters=arrayOf(InputFilter.LengthFilter(7));setSelectAllOnFocus(true)
                        contentDescription=i.title(hi)+" "+v.label
                        setOnFocusChangeListener{_,focused->if(!focused && text.isEmpty())setText("0")}
                    }
                    qty.watch{
                        v.qty=it.toIntOrNull() ?: 0
                        mass.text=if(v.unknown)t("Pending","बाकी") else format(v.total);ct.text=c.sizes.total(hi);itotal.text=i.sizes.total(hi)
                        update();save()
                    }
                    fun step(s:String,n:Int){
                        line.put(button(s){qty.setText((v.qty+n).coerceIn(0,9999999).toString());qty.setSelection(qty.length())}.apply{
                            pad(4,6);minimumWidth=dp(39);minHeight=dp(44)
                            contentDescription=i.title(hi)+" "+v.label+" "+s
                            if(n==1 || n== -1)textSize=18f
                        },if(narrow)1f else 0f,3)
                    }
                    step("−",-1)
                    line.addView(qty,LinearLayout.LayoutParams(dp(if(narrow)68 else 54),-2).apply{leftMargin=dp(3)})
                    step("+",1);step("+5",5);step("+10",10)
                    card.put(line,gap=8)
                    val sold=history.units(Action.SALE,v.id)
                    val reduced=history.units(Action.REDUCTION,v.id)
                    if(sold+reduced>0){
                        val note=listOfNotNull(
                            if(sold>0)t("Sold −$sold","बिक्री −$sold") else null,
                            if(reduced>0)t("Reduced −$reduced","कटौती −$reduced") else null
                        ).joinToString("   ·   ")
                        card.put(label(note,13,green,true).apply{
                            background=bg(mint,8);pad(8,4);setOnClickListener{showHistory()}
                        },gap=4)
                    }
                }
                card.divider()
                val foot=panel(true)
                foot.put(button(t("+ Weight","+ वजन"),white){weights(i)})
                foot.put(button(t("+ Bundle","+ बंडल"),peach){bundleEditor(c,i)}.apply{textSize=13f;pad(6,6)})
                foot.put(itotal.apply{gravity=Gravity.END},1f)
                card.put(foot,gap=5);cards.put(card,gap=7)
            }
        }
        if(cards.childCount==0) cards.put(button(t("No items · Clear filters","कोई उत्पाद नहीं · फ़िल्टर हटाएँ"),white){
            filter=0;query="";active=null;render()
        },gap=10)
    }
    private fun manager(title:String,build:(LinearLayout,AlertDialog)->Unit){
        val content=panel().apply{pad(12,8)}
        val d=AlertDialog.Builder(this).setTitle(title)
            .setView(ScrollView(this).apply{addView(content)})
            .setNegativeButton(t("Close","बंद करें"),null).create()
        build(content,d)
        d.show();roundedDialog(d)
    }
    private fun categories()=manager(t("Categories","श्रेणियाँ")){content,d->
        content.put(button(t("+ Add category","+ श्रेणी जोड़ें"),wine,white){d.dismiss();editName(null,null)})
        stock.forEach{c->
            val row=panel(true)
            val summary=panel().apply{
                pad(6,7)
                put(label(c.title(hi),17,ink,true))
                put(label(c.items.size.toString()+t(if(c.items.size==1)" item · " else " items · "," उत्पाद · ")+c.sizes.total(hi),12,muted),gap=3)
                setOnClickListener{
                    d.dismiss();active=c;filter=0;query="";render()
                    scroll.post{scroll.scrollTo(0,inventoryHeading.top)}
                }
            }
            row.put(summary,1f)
            row.put(button("+"){d.dismiss();editName(c,null,true)}.apply{
                textSize=20f;contentDescription=t("Add item to ","उत्पाद जोड़ें ")+c.title(hi)
            })
            row.put(editButton(c.title(hi)){d.dismiss();editName(c,null)})
            content.divider();content.put(row)
        }
    }
    private fun manageTags()=manager(t("Weight tags","वजन टैग")){content,d->
        content.put(button(t("+ New weight tag","+ नया वजन टैग"),wine,white){d.dismiss();newTag()})
        content.put(label(t("Custom tags","अपने टैग"),15,ink,true),gap=16)
        if(tags.isEmpty()) content.put(label(t("Add a size once to reuse it on every item.","हर उत्पाद के लिए नया वजन एक बार जोड़ें।"),14,muted),gap=8)
        for(tag in tags){
            val row=panel(true)
            row.put(label(tag,15,wine,true),1f)
            row.put(button(t("Remove","हटाएँ"),cream){
                confirm(t("Remove tag only? Stock will stay unchanged.","केवल टैग हटाएँ? स्टॉक नहीं बदलेगा।")+" "+tag){
                    tags.remove(tag);prefs.edit().putStringSet("tags",tags.toSet()).apply()
                    d.dismiss()
                }
            })
            content.put(row,gap=6)
        }
        content.put(label(t("Standard sizes","मानक वजन"),15,ink,true),gap=16)
        content.put(label(presets.joinToString("   ·   "),14,muted).apply{setLineSpacing(dp(6).toFloat(),1f)},gap=8)
    }
    private fun addItem(){
        if(active!=null) editName(active,null,true)
        else if(stock.isEmpty()) editName(null,null)
        else choose(t("Select category","श्रेणी चुनें"),stock.map{c->c.title(hi) to {editName(c,null,true)}}+
            (t("+ Category","+ श्रेणी") to {editName(null,null)}))
    }
    private fun editName(c:Category?,i:Item?,newItem:Boolean=false){
        val obj:Named?=if(newItem) null else i ?: c
        val body=panel()
        val en=input("English name",obj?.en.orEmpty())
        val hindi=input("हिन्दी नाम",obj?.hi.orEmpty())
        body.put(en);body.put(hindi,gap=8)
        val destinations=stock.toList()
        val destination=Spinner(this)
        if(i!=null){
            body.put(label(t("Category","श्रेणी"),14,muted,true),gap=12)
            destination.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,destinations.map{it.title(hi)})
            destination.setSelection(destinations.indexOf(c))
            body.put(destination)
        }
        val selected=mutableListOf<CheckBox>()
        val custom=input("75g, 1.5kg, 250g (5kg)")
        if(newItem) tagPicker(body,selected,custom,null)
        val title=when {
            newItem -> c!!.title(hi)+" • "+t("Add item","उत्पाद जोड़ें")
            obj==null -> t("Add category","श्रेणी जोड़ें")
            else -> t("Edit","बदलें")
        }
        editor(title,body){
            val a=clean(en.text.toString())
            val b=clean(hindi.text.toString())
            val dest=if(i==null)c else destinations[destination.selectedItemPosition]
            val siblings:List<Named> = if(i!=null || newItem) dest!!.items else stock
            require(siblings.none{it!==obj && it.en.equals(a,true)}){"Already exists / पहले से है"}
            when {
                newItem -> {
                    val item=Item(a,b)
                    addSizes(item,selected,custom)
                    c!!.items.add(item);active=c
                }
                obj!=null -> {
                    obj.en=a;obj.hi=b
                    if(i!=null && dest!==c){c!!.items.remove(i);dest!!.items.add(i);active=dest}
                }
                else -> {val cat=Category(a,b);stock.add(cat);active=cat}
            }
            changed()
            if(newItem || obj==null || dest!==c) scroll.post{
                val last=cards.getChildAt(cards.childCount-1)
                scroll.smoothScrollTo(0,cards.top+(last?.top ?: 0))
            }
        }
        if(obj!=null){
            if(i!=null) for(v in i.sizes){
                val row=panel(true)
                val action=if(v.isBundle)t("Edit ","बदलें ") else t("Convert ","बंडल बनाएँ ")
                row.put(button(action+v.label,peach){
                    closeEditor(body);bundleEditor(c!!,i,v)
                },1f)
                row.put(button(t("Remove","हटाएँ"),cream){
                    confirm("$day • ${obj.en} • ${v.label} × ${v.qty} ?"){
                        i.sizes.remove(v);changed();closeEditor(body)
                    }
                },gap=6)
                body.put(row,gap=7)
            }
            body.put(button(t("Delete ","हटाएँ ")+obj.title(hi)){
                confirm(t("Delete with stock?","स्टॉक सहित हटाएँ?")+" $day • "+obj.title(hi)){
                    if(i!=null) c!!.items.remove(i) else {stock.remove(c);active=null}
                    changed();closeEditor(body)
                }
            },gap=10)
        }
    }
    private fun closeEditor(body:View){(body.tag as? Dialog)?.dismiss()}
    private fun remember(s:String){
        if(s !in presets) tags.add(s)
        prefs.edit().putStringSet("tags",tags.toSet()).apply()
    }
    private fun newTag(){
        val body=panel()
        val field=input("75g, 1.5kg, 250g (5kg)")
        body.put(label(t("Available for every item and date","हर उत्पाद और दिन के लिए उपलब्ध"),14,muted))
        body.put(field,gap=8)
        if(tags.isNotEmpty()) body.put(label(tags.joinToString("   ·   ")),gap=10)
        editor(t("New weight tag","नया वजन टैग"),body){
            val s=parseWeight(field.text.toString()).first
            require(s !in tags && s !in presets){"Already exists / पहले से है"}
            remember(s);toast("✓ $s")
        }
    }
    private fun tagPicker(body:LinearLayout,checks:MutableList<CheckBox>,custom:EditText,i:Item?){
        body.put(label(t("Select weights","वजन चुनें"),16,wine,true),gap=10)
        body.put(custom,gap=7)
        for(pair in (tags+presets).chunked(2)){
            val row=panel(true)
            for(s in pair){
                val box=CheckBox(this).apply{text=s;isEnabled=i?.sizes?.none{it.label==s} ?: true}
                checks.add(box);row.put(box,1f)
            }
            body.put(row)
        }
    }
    private fun addSizes(i:Item,checks:List<CheckBox>,custom:EditText){
        val list=checks.filter{it.isChecked}.map{it.text.toString()}.toMutableList()
        val extra=custom.text.toString().trim().takeIf{it.isNotEmpty()}?.let{parseWeight(it).first}
        if(extra!=null) list.add(extra)
        require(list.isNotEmpty()){t("Choose a weight","वजन चुनें")}
        require(list.distinct().size==list.size && i.sizes.none{it.label in list}){"Duplicate weight / वजन पहले से है"}
        if(extra!=null) remember(extra)
        list.forEach{i.sizes.add(Variant(it))}
    }
    private fun weights(i:Item){
        val body=panel()
        val custom=input("75g, 1.5kg, 250g (5kg)")
        val selected=mutableListOf<CheckBox>()
        tagPicker(body,selected,custom,i)
        editor(i.title(hi),body){addSizes(i,selected,custom);changed()}
    }
    private fun reset(){
        confirm(t("Clear quantities and stock activity for ","मात्रा और रिकॉर्ड हटाएँ • ")+date(day)+"?"){
            history=emptyList()
            stock.sizes().forEach{it.qty=0};save();filter=0;render(true)
        }
    }
    private fun dataMenu(){
        choose(t("Data","डेटा")+" • $day",listOf(
            t("Day summary • PNG","दिन का सारांश • PNG") to {exportSummary()},
            t("Stock activity","स्टॉक का रिकॉर्ड") to {showHistory()},
            t("Import CSV","CSV इम्पोर्ट") to {pick(1)},
            t("Export CSV • all","CSV • सभी") to {export("gajak_stock_$day.csv",stock.csv())},
            t("Export CSV • in stock","CSV • उपलब्ध") to {export("gajak_in_stock_$day.csv",stock.csv(true))},
            t("Sample CSV","CSV नमूना") to {export("sample.csv",stock.csv().lines().take(3).joinToString("\r\n"))},
            t("Back up all days • JSON","सभी दिन • JSON बैकअप") to {export("gajak_backup_$day.json",backup())},
            t("Restore JSON","JSON वापस लाएँ") to {pick(2)},
            t("Add category","श्रेणी जोड़ें") to {editName(null,null)},
            t("Add weight tag","वजन टैग जोड़ें") to {newTag()},
            t("Reset day to zero","दिन शून्य करें") to {reset()}
        ))
    }
    private fun backup():String{
        val dates=JSONObject()
        val events=JSONObject()
        for((k,v) in prefs.all)if(k.startsWith("moves:"))events.put(k.drop(6),JSONArray(v as String))
        for((k,v) in prefs.all) if(k.startsWith("day:")) dates.put(k.drop(4),JSONArray(v as String))
        dates.put(day.toString(),stock.encode())
        val catalog=prefs.getString("catalog",null)?.let{JSONArray(it)} ?: stock.encode(true)
        return JSONObject().put("activity",events).put("bundles",true).put("days",dates).put("tags",JSONArray(tags.toList())).put("catalog",catalog).put("hi",hi).toString()
    }
    private fun pick(code:Int){
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),code)
    }
    private fun export(name:String,data:String){
        cacheDir.resolve("export").writeText(data)
        startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType(if(name.endsWith("csv")) "text/csv" else "application/json").putExtra(Intent.EXTRA_TITLE,name),3)
    }
    override fun onActivityResult(code:Int,result:Int,intent:Intent?){
        super.onActivityResult(code,result,intent)
        val uri=intent?.data ?: return
        if(result!=RESULT_OK || uri.scheme!="content") return
        Thread {
            try {
                if(code==3 || code==4){
                    requireNotNull(contentResolver.openOutputStream(uri,"wt")).use{out->cacheDir.resolve(if(code==4)"summary.png" else "export").inputStream().use{it.copyTo(out)}}
                    runOnUiThread{toast(t("Exported","सेव हुआ"))}
                } else {
                    val text=requireNotNull(contentResolver.openInputStream(uri)).use{stream->
                        val buf=ByteArray(8192)
                        val out=ByteArrayOutputStream()
                        while(true){
                            val n=stream.read(buf)
                            if(n<0)break
                            require(out.size()+n<=20_000_000){"20 MB"}
                            out.write(buf,0,n)
                        }
                        out.toString("UTF-8").removePrefix("\uFEFF")
                    }
                    val json=if(code==2) JSONObject(text) else null
                    if(json!=null && json.has("days")) restore(json)
                    else {
                        val incoming=if(json==null) readCsv(text) else decode(json.getJSONArray("stock"))
                        runOnUiThread{preview(incoming)}
                    }
                }
            }catch(e:Exception){runOnUiThread{dialog(t("File error","फ़ाइल त्रुटि")).setMessage(e.message).show()}}
        }.start()
    }
    private fun preview(incoming:Stock){
        val target=day
        val info="$target\n${incoming.size} "+t("categories","श्रेणी")+" · ${incoming.sumOf{it.items.size}} "+t("items","उत्पाद")+"\n"+incoming.sizes().total(hi)
        fun applyImport(replace:Boolean){
            if(day!=target) return
            if(replace){
                history=emptyList()
                stock=incoming.withDefaults()
            }else stock.merge(incoming)
            active=null;changed()
        }
        dialog(t("Preview","पूर्वावलोकन")).setMessage(info)
            .setNeutralButton(t("Replace day","दिन बदलें")){_,_->confirm(t("Replace stock and clear activity on ","स्टॉक बदलें और रिकॉर्ड हटाएँ • ")+target+"?"){applyImport(true)}}
            .setPositiveButton(t("Merge","मिलाएँ")){_,_->applyImport(false)}.show()
    }
    private fun restore(json:JSONObject){
        val dates=json.getJSONObject("days")
        fun restoreStock(a:JSONArray)=decode(a).apply{if(!json.optBoolean("bundles"))withDefaults()}
        val verified=dates.keys().asSequence().associate { key ->
            LocalDate.parse(key) to restoreStock(dates.getJSONArray(key)).encode().toString()
        }
        require(verified.isNotEmpty())
        val events=json.optJSONObject("activity") ?: JSONObject()
        val log=events.keys().asSequence().associate{key->
            val d=LocalDate.parse(key)
            require(d in verified)
            d to readMovements(events.getJSONArray(key)).toJson().toString()
        }
        val catalog=restoreStock(json.getJSONArray("catalog")).encode(true).toString()
        val arr=json.getJSONArray("tags")
        val saved=(0 until arr.length()).map{parseWeight(arr.getString(it)).first}.toSet()
        runOnUiThread{
            confirm(t("Replace ALL saved dates? Backup days: ","सभी दिन बदलें? बैकअप में दिन: ")+verified.size){
                val edit=prefs.edit().clear().putBoolean("bundles",true).putBoolean("started",true).putString("catalog",catalog).putStringSet("tags",saved)
                verified.forEach{(d,data)->edit.putString("day:$d",data)}
                log.forEach{(d,data)->edit.putString("moves:$d",data)}
                hi=json.optBoolean("hi",false)
                edit.putBoolean("hi",hi).apply()
                tags.clear();tags.addAll(saved)
                openDate(if(day in verified) day else verified.keys.maxOrNull()!!)
            }
        }
    }
}
