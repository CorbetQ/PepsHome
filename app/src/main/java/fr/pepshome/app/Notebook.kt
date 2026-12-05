package fr.pepshome.app

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.*
import java.time.temporal.ChronoUnit

data class Deadline(val day:LocalDate, val label:String, val home:Home, val entry:Entry?=null, val visit:Inspection?=null)
fun deadlines(home:Home,rows:List<Entry>,visits:List<Inspection>):List<Deadline> = buildList {
    home.contractEnd?.let { add(Deadline(LocalDate.parse(it),"Fin du contrat",home)) }
    visits.filter { it.homeId==home.id }.forEach {
        add(Deadline(Instant.ofEpochMilli(it.at).atZone(ZoneId.of(home.zone)).toLocalDate(),"État des lieux de sortie",home,visit=it))
    }
    for(r in rows) {
        val date=when(r.kind){
            "task" -> if(rows.any { it.kind=="completion" && it.value("task")==r.id && it.value("day")==r.value("day") }) "" else r.value("postponed").ifBlank { r.value("day") }
            "asset" -> r.value("warranty")
            "document" -> r.value("day")
            "check","handover" -> if(r.value("status")=="Terminée") "" else r.value("day")
            else -> ""
        }
        if(date.isNotEmpty()) add(Deadline(LocalDate.parse(date),(if(r.kind=="asset") "Fin de garantie · " else "")+r.name,home,r))
    }
}.sortedBy { it.day }

fun gaps(asset:Entry)=mapOf("invoice" to "Preuve d’achat","photo" to "Photo","serial" to "Numéro de série").filterKeys {asset.value(it).isBlank()}
fun handoverGaps(row:Entry)=mapOf("keys" to "Nombre de clés","badges" to "Nombre de badges","reading" to "Relevé de sortie","notes" to "Réserves").filterKeys {row.value(it).isBlank()}
fun linkedRows(rows:List<Entry>,entry:Entry):List<Entry> {
    val direct=rows.filter{entry.id in it.data.values || it.id in entry.data.values}
    val equipment=direct.filter{it.kind=="asset"}.map{it.id}.toSet()
    return (direct+rows.filter{it.value("asset") in equipment}).distinctBy{it.id}.filter{it.id!=entry.id}
}
fun findRows(rows:List<Entry>,query:String):List<Entry>{
    if(query.isBlank())return emptyList()
    val hits=rows.filter{it.data.values.any {v->v.contains(query.trim(),true)}}
    return (hits+hits.flatMap{linkedRows(rows,it)}).distinctBy{it.id}
}
private fun money(v:BigDecimal)=v.setScale(2,RoundingMode.HALF_UP).toPlainString()+" €"
fun movingBudget(rows:List<Entry>):List<String>{
    val expenses=rows.filter{it.kind=="moveCost"}
    return listOf("Prévu","Engagé","Payé").map { stage ->
        val group=expenses.filter{it.value("stage").ifBlank{"Prévu"}==stage}
        val (deposits,costs)=group.partition{it.value("category")=="Dépôt de garantie"}
        fun total(items:List<Entry>)=money(items.sumOf{it.value("amount").toBigDecimalOrNull()?:BigDecimal.ZERO})
        "$stage · ${total(costs)} de frais · ${total(deposits)} de dépôt récupérable"
    }
}
fun billAnalysis(current:Entry,rows:List<Entry>):List<String>{
    val meter=current.value("meter")
    if(meter.isBlank())return listOf("Associez un compteur pour comparer ses factures.")
    val old=rows.filter{it.kind=="bill" && it.value("meter")==meter && it.value("day")<current.value("day") && it.value("status")=="Confirmée" && it.value("type")=="Facture"}.maxByOrNull{it.value("day")}
    if(old==null || current.value("type")!="Facture" || current.value("status")!="Confirmée")return listOf("Deux factures confirmées du même compteur sont nécessaires.")
    val delta=current.value("amount").toBigDecimal()-old.value("amount").toBigDecimal()
    val lines= mutableListOf("Écart avec ${old.name} · ${money(delta)}")
    fun period(e:Entry)=runCatching{ChronoUnit.DAYS.between(LocalDate.parse(e.value("start")),LocalDate.parse(e.value("end")))+1}.getOrNull()
    val days=period(current);val prevDays=period(old)
    if(days!=null&&prevDays!=null)lines+="Périodes · $prevDays puis $days jours"
    val q=current.value("quantity").toBigDecimalOrNull();val prior=old.value("quantity").toBigDecimalOrNull()
    val rate=current.value("rate").toBigDecimalOrNull();val prevRate=old.value("rate").toBigDecimalOrNull()
    val fixed=current.value("fixed").toBigDecimalOrNull();val prevFixed=old.value("fixed").toBigDecimalOrNull()
    var remainder=delta
    if(q!=null&&prior!=null&&rate!=null&&prevRate!=null){
        val volume=(q-prior)*prevRate;val price=q*(rate-prevRate)
        if(days!=null&&prevDays!=null&&days>0&&prevDays>0){
            val length=prior.multiply((days-prevDays).toBigDecimal()).divide(prevDays.toBigDecimal(),12,RoundingMode.HALF_UP)*prevRate
            lines+="Durée au rythme antérieur (estimation) · ${money(length)}";lines+="Consommation hors durée · ${money(volume-length)}"
        }else lines+="Consommation, durée comprise · ${money(volume)}"
        lines+="Tarif unitaire · ${money(price)}";remainder-=volume+price
    }else lines+="Volumes ou prix manquants pour isoler la consommation et le tarif."
    if(fixed!=null&&prevFixed!=null){lines+="Part fixe · ${money(fixed-prevFixed)}";remainder-=fixed-prevFixed}
    lines+="Part non attribuée · ${money(remainder)}";return lines
}
fun seasonalModels(asset:Entry):List<String>{
    val label=(asset.name+" "+asset.value("category")).lowercase()
    return when{
        listOf("chauff","radiateur","chaudi").any{it in label}->listOf("Automne · Programmer la vérification du chauffage")
        listOf("clim","ventil","vmc").any{it in label}->listOf("Printemps · Vérifier les consignes d’entretien des filtres")
        listOf("jardin","tondeuse","terrasse").any{it in label}->listOf("Printemps · Préparer la remise en service","Automne · Préparer le rangement")
        else->listOf("Changement de saison · Vérifier l’état de l’équipement")
    }
}
