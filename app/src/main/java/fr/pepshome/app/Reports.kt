package fr.pepshome.app

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import java.io.OutputStream
import java.math.BigDecimal
import java.time.*
import java.time.temporal.ChronoUnit
import java.util.Locale

fun confirmedMonthly(rows:List<Entry>,month:YearMonth):BigDecimal?{
    val bills=rows.filter{it.kind=="bill" && it.value("status")=="Confirmée" && it.value("type")!="Mensualité" && it.value("day").startsWith(month.toString())}
    return bills.takeIf{it.isNotEmpty()}?.sumOf{it.value("amount").toBigDecimal()*(if(it.value("type")=="Régularisation remboursée") -1 else 1).toBigDecimal()}
}
data class IntervalUse(val start:LocalDate,val end:LocalDate,val value:BigDecimal)
fun intervals(rows:List<Entry>,meter:String):List<IntervalUse> =
    rows.filter{it.kind=="reading" && it.value("meter")==meter}.sortedBy{it.name}.zipWithNext().mapNotNull{(a,b)->
        if(b.value("change")=="Remplacement du compteur") null else IntervalUse(LocalDate.parse(a.value("day")),
            LocalDate.parse(b.value("day")),b.value("value").toBigDecimal()-a.value("value").toBigDecimal())
    }
fun estimatedCost(rows:List<Entry>,id:String):BigDecimal?{
    val readings=rows.filter{it.kind=="reading" && it.value("meter")==id}.sortedBy{it.name}
    val rates=rows.filter{it.kind=="tariff" && it.value("meter")==id}.sortedBy{it.value("day")}
    var amount=BigDecimal.ZERO;var segments=0
    for((a,b) in readings.zipWithNext()){
        if(b.value("change")=="Remplacement du compteur")continue
        val start=LocalDateTime.parse(a.value("day")+"T"+a.value("time"))
        val end=LocalDateTime.parse(b.value("day")+"T"+b.value("time"))
        var rate=rates.lastOrNull{it.value("day")<=a.value("day")}?.value("price")?.toBigDecimal()?:return null
        val delta=b.value("value").toBigDecimal()-a.value("value").toBigDecimal()
        var at=start;val length=ChronoUnit.MINUTES.between(start,end).toBigDecimal()
        if(length.signum()<=0)return null
        for(change in rates){val boundary=LocalDate.parse(change.value("day")).atStartOfDay()
            if(boundary<=start || boundary>=end)continue
            amount+=delta.multiply(rate).multiply(ChronoUnit.MINUTES.between(at,boundary).toBigDecimal()).divide(length,12,java.math.RoundingMode.HALF_UP)
            at=boundary;rate=change.value("price").toBigDecimal()
        }
        amount+=delta.multiply(rate).multiply(ChronoUnit.MINUTES.between(at,end).toBigDecimal()).divide(length,12,java.math.RoundingMode.HALF_UP)
        segments++
    }
    return amount.takeIf{segments>0}?.setScale(2,java.math.RoundingMode.HALF_UP)
}
@Composable
fun EnergyHistory(rows:List<Entry>,meter:Entry){
    val series=intervals(rows,meter.id);if(series.isEmpty())return
    var show by remember{mutableStateOf(false)}
    TextButton(onClick={show=!show}){Text(if(show)"Masquer les statistiques" else "Consulter les statistiques")}
    if(!show)return
    var grouping by remember{mutableStateOf("Mois")};var menu by remember{mutableStateOf(false)}
    OutlinedButton(onClick={menu=true}){Text("Période · "+grouping)}
    DropdownMenu(menu,{menu=false}){listOf("Jour","Mois","Année").forEach{g->DropdownMenuItem(text={Text(g)},onClick={grouping=g;menu=false})}}
    Text("Écarts affectés à la date du relevé de fin.",style=MaterialTheme.typography.bodySmall)
    val groups=series.groupBy{it.end.toString().take(when(grouping){"Jour"->10;"Mois"->7;else->4})}.mapValues{(_,v)->v.sumOf{it.value}}
    val max=groups.values.maxOrNull()?.toFloat()?.coerceAtLeast(.000001f)?:1f
    for((day,q) in groups){Text(day+" · "+q.stripTrailingZeros().toPlainString()+" "+meter.value("unit").substringAfter("· "))
        LinearProgressIndicator(progress={q.toFloat()/max})}
    estimatedCost(rows,meter.id)?.let{Text("Coût variable estimé · "+it.toPlainString()+" € TTC hors abonnement, réparti uniformément entre les relevés.")}
    val surface=rows.find{it.kind=="profile"}?.value("surface")?.toDoubleOrNull()
    if(surface!=null && surface>0)Text(String.format(Locale.FRANCE,"Par mètre carré · %.2f %s/m²",series.sumOf{it.value}.toDouble()/surface,meter.value("unit").substringAfter("· ")))
    val threshold=meter.value("alertRate").toDoubleOrNull()
    val recent=series.last()
    if(threshold!=null && recent.end>recent.start && recent.value.toDouble()/ChronoUnit.DAYS.between(recent.start,recent.end)>threshold)Text("Seuil journalier dépassé sur le dernier intervalle.")
    val observations=series.filter{it.end>it.start}
    if(observations.size>=2){
        fun duration(i:IntervalUse)=ChronoUnit.DAYS.between(i.start,i.end)
        val average=30*observations.sumOf{it.value.toDouble()}/observations.sumOf(::duration)
        val rates=observations.map{30*it.value.toDouble()/duration(it)}
        Text(String.format(Locale.FRANCE,"Projection sur 30 jours · %.1f (plage %.1f à %.1f), si le rythme reste stable.",average,rates.min(),rates.max()))
    }
}
fun insurancePdf(home:Home,entries:List<Entry>,assets:List<Entry>,fields:List<Field>,output:OutputStream){
    val doc=PdfDocument()
    try{
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{textSize=11f}
        var index=1;var page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,index).create());var y=48
        fun next(){doc.finishPage(page);index++;page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,index).create());y=48}
        fun line(text:String,size:Float=11f){paint.textSize=size;for(part in text.lines()){
            var offset=0
            while(offset<part.length){if(y>791)next();val count=paint.breakText(part,offset,part.length,true,507f,null).coerceAtLeast(1)
                page.canvas.drawText(part,offset,offset+count,44f,y.toFloat(),paint);y+=(size+6).toInt();offset+=count}
        }}
        line("PepsHome · Inventaire assurance",22f);line(home.name+" · "+LocalDate.now(),14f)
        for(item in assets){y+=12;line(item.name,15f);for(f in fields.filter{it.key!="name"}){
            val value=item.value(f.key);if(value.isNotEmpty())line(f.label+" · "+if(f.type.startsWith("ref:"))entries.find{it.id==value}?.name.orEmpty() else value)
        }}
        doc.finishPage(page);doc.writeTo(output)
    }finally{doc.close()}
}
@Composable
fun InsuranceExport(home:Home,rows:List<Entry>,assets:List<Entry>,fields:List<Field>){
    val context=LocalContext.current;val scope=rememberCoroutineScope();var status by remember{mutableStateOf("")}
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){uri->
        if(uri!=null)scope.launch{try{withContext(Dispatchers.IO){context.contentResolver.openOutputStream(uri)!!.use{insurancePdf(home,rows,assets,fields,it)}};status="Inventaire exporté."}catch(e:Exception){status="Export impossible."}}
    }
    TextButton(onClick={export.launch("PepsHome-inventaire.pdf")}){Text("Exporter pour l’assurance (PDF)")}
    if(status.isNotEmpty())Text(status)
}

fun planWarnings(plan:Entry,objects:List<Entry>):List<String>{
    fun rect(o:Entry):List<Double>{
        val rotated=o.value("angle") in listOf("90°","270°")
        return listOf(o.value("x").toDouble(),o.value("y").toDouble(),o.value(if(rotated)"depth" else "width").toDouble(),o.value(if(rotated)"width" else "depth").toDouble())
    }
    return buildList{
        objects.forEachIndexed{i,o->
            val (x,y,w,h)=rect(o)
            if(x+w>plan.value("width").toDouble()+1e-8 || y+h>plan.value("depth").toDouble()+1e-8)add(o.name+" dépasse le plan.")
            objects.drop(i+1).forEach{b->val (bx,by,bw,bh)=rect(b)
                if(x<bx+bw-1e-8 && bx<x+w-1e-8 && y<by+bh-1e-8 && by<y+h-1e-8)add(o.name+" et "+b.name+" se chevauchent.")
            }
        }
    }
}
