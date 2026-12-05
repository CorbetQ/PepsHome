package fr.pepshome.app

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.time.*
import java.util.UUID

data class Field(val key:String,val label:String,val type:String,val required:Boolean,val options:List<String>)
data class Section(val key:String,val area:String,val label:String,val singular:String,val fields:List<Field>)
data class Entry(val kind:String,val id:String=UUID.randomUUID().toString(),val data:Map<String,String>) {
    fun value(key:String)=data[key].orEmpty()
    val name get()=value("name").ifBlank { value("day")+" "+value("time") }
    fun json()=JSONObject().put("kind",kind).put("id",id).put("data",JSONObject(data))
}
fun catalog(context:Context):List<Section> {
    val obj=JSONObject(context.assets.open("sections.json").bufferedReader().use {it.readText()})
    return obj.keys().asSequence().map { key ->
        val s=obj.getJSONObject(key); val fields=s.getJSONArray("fields")
        Section(key,s.getString("area"),s.getString("label"),s.getString("singular"),(0 until fields.length()).map {
            val f=fields.getJSONObject(it); val o=f.optJSONArray("options")?:JSONArray()
            Field(f.getString("key"),f.getString("label"),f.getString("type"),f.getBoolean("required"),(0 until o.length()).map(o::getString))
        })
    }.toList()
}
fun unpack(raw:String):List<Entry> {
    val a=JSONArray(raw)
    return (0 until a.length()).map { val e=a.getJSONObject(it); val d=e.getJSONObject("data")
        Entry(e.getString("kind"),e.getString("id"),d.keys().asSequence().associateWith(d::getString)) }
}
fun pack(rows:List<Entry>)=JSONArray().apply { rows.forEach {put(it.json())} }.toString()

@Entity(tableName="books",foreignKeys=[ForeignKey(entity=Home::class,parentColumns=["id"],childColumns=["homeId"],onDelete=ForeignKey.CASCADE)])
data class Book(@PrimaryKey val homeId:String,val version:Int=0,val records:String="[]")
fun validateEntries(rows:List<Entry>,sections:List<Section>) {
    require(rows.size<=1200 && rows.distinctBy {it.id}.size==rows.size) {"Nombre de fiches ou identifiants invalides."}
    require(rows.count {it.kind=="profile"}<=1) {"La fiche descriptive existe déjà."}
    val ids=rows.associateBy { it.id }
    for(row in rows) {
        val section=sections.first {it.key==row.kind}
        require(row.data.keys.all { key -> section.fields.any {it.key==key} }) {"Champ inconnu."}
        if(row.kind=="handover" && row.value("status")=="Terminée") require(handoverGaps(row).isEmpty() && ids[row.value("reading")]?.value("move")=="Sortie") {"Complétez les clés, badges, réserves et un relevé de sortie."}
        if(row.kind=="bill" && row.value("start").isNotBlank() && row.value("end").isNotBlank()) require(row.value("start")<=row.value("end")) {"Période de facture inversée."}
        for(f in section.fields) {
            val v=row.value(f.key)
            if(v.isBlank()){require(!f.required) {"Renseignez « "+f.label+" »."}; continue}
            val good=when {
                f.type=="date" -> runCatching {LocalDate.parse(v)}.isSuccess
                f.type=="time" -> Regex("([01]\\d|2[0-3]):[0-5]\\d").matches(v)
                f.type=="decimal" -> Regex("\\d{1,9}(\\.\\d{1,6})?").matches(v)
                f.type=="money" -> Regex("\\d{1,9}(\\.\\d{1,2})?").matches(v)
                f.type=="integer" -> Regex("\\d{1,9}").matches(v)
                f.type=="choice" -> v in f.options
                f.type.startsWith("ref:") -> ids[v]?.kind==f.type.substringAfter(":")
                else -> v.length <= if(f.type=="long") 2000 else 160
            }
            require(good) {"Vérifiez « "+f.label+" » et les fiches liées."}
        }
        if(row.kind=="asset" && row.value("depreciation").isNotEmpty()) require(row.value("depreciation").toBigDecimal()<=100.toBigDecimal() && row.value("valuation").isNotBlank()) {"Précisez un pourcentage entre 0 et 100 et sa justification."}
        if(row.kind=="profile" && row.value("departure").isNotEmpty() && row.value("arrival").isNotEmpty())
            require(row.value("departure")>=row.value("arrival")) {"La sortie précède l’entrée."}
        if(row.kind=="meter" && row.value("factor").isNotEmpty()) require(row.value("factor").toBigDecimal().signum()>0 && row.value("source").isNotBlank()) {"Précisez la source et un coefficient gaz positif."}
        if(row.kind in setOf("layout","furniture")) require(row.value("width").toBigDecimal().signum()>0 && row.value("depth").toBigDecimal().signum()>0) {"Les dimensions doivent être positives."}
    }
    for(kind in listOf("completion","tariff")){
        val items=rows.filter{it.kind==kind}
        require(items.distinctBy {it.value(if(kind=="completion") "task" else "meter")+it.value("day")}.size==items.size) {"Cette échéance existe déjà."}
    }
    rows.filter {it.kind=="reading"}.groupBy {it.value("meter")}.values.forEach { group ->
        group.sortedBy {it.name}.zipWithNext().forEach { (a,b) ->
            require(a.name!=b.name) {"Un relevé existe déjà à cet instant."}
            require(b.value("change")=="Remplacement du compteur" || b.value("value").toBigDecimal()>=a.value("value").toBigDecimal()) {"Index en baisse. Vérifiez la saisie ou indiquez le remplacement."}
        }
    }
}
fun complete(rows:List<Entry>,task:Entry,today:LocalDate,actor:String=""):List<Entry> {
    val due=task.value("day")
    if(rows.any {it.kind=="completion" && it.value("task")==task.id && it.value("day")==due}) return rows
    val date=LocalDate.parse(due)
    val next=when(task.value("cadence")) {"Chaque semaine"->date.plusWeeks(1);"Chaque mois"->date.plusMonths(1);"Chaque année"->date.plusYears(1);else->null}
    val done=Entry("completion",data=mapOf("name" to task.name,"task" to task.id,"day" to due,"done" to today.toString()) + if(actor.isBlank()) emptyMap() else mapOf("actor" to actor))
    return rows.map {if(it.id==task.id && next!=null) it.copy(data=(it.data-"postponed")+("day" to next.toString())) else it}+done
}
