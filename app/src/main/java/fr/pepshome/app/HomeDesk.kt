package fr.pepshome.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.*
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.flow.first

@Composable
internal fun HousingSettings(homes:List<Home>,current:Home?,select:(Home)->Unit,add:(()->Unit)?) {
    AtelierPanel(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
        Text("Logement actif",style=MaterialTheme.typography.titleLarge)
        if(homes.isEmpty())Text("Aucun logement enregistré.")
        homes.forEach{h->AtelierOutline(onClick={select(h)}){Text(h.name+if(h.id==current?.id)" · Sélectionné" else if(h.archived)" · Archivé" else "")}}
        if(add!=null)AtelierButton(onClick=add){Text("Ajouter un logement")}
    } }
}

@Composable
internal fun HomeDesk(dao:HomeStore,home:Home,homes:List<Home>,visits:List<Inspection>,open:(Deadline)->Unit){
    val book by remember(dao,home.id){dao.book(home.id)}.collectAsState(null)
    val rows=remember(book){unpack(book?.records?:"[]")}
    val today=LocalDate.now(ZoneId.of(home.zone))
    val dates=deadlines(home,rows,visits)
    val next=dates.firstOrNull{it.day>=today || it.entry?.kind=="task"}
    if(next!=null)AtelierPanel(Modifier.fillMaxWidth()) {Column(Modifier.padding(14.dp)){
        Text("Prochaine action",style=MaterialTheme.typography.titleLarge)
        AtelierLink(onClick={open(next)}){Text("${next.day} · ${next.label}")}
    }}
    var mode by rememberSaveable {mutableStateOf("")}
    listOf("Calendrier du logement","Comparer les logements","Recherche transversale").forEach{
        AtelierOutline(onClick={mode=it}){Text(it)}
    }
    if(mode.isEmpty())return
    var other by remember(mode){mutableStateOf<String?>(null)}
    var all by remember(mode){mutableStateOf(false)}
    var week by remember(mode){mutableStateOf(true)}
    var offset by remember(mode,week){mutableIntStateOf(0)}
    var query by remember(mode){mutableStateOf("")}
    val selected=when(mode){
        "Comparer les logements" -> homes.filter{it.id==home.id || it.id==other}
        else -> if(all)homes else listOf(home)
    }
    var sets by remember(mode,selected){mutableStateOf(emptyList<Pair<Home,List<Entry>>>())}
    var warning by remember(mode,selected){mutableStateOf("")}
    LaunchedEffect(dao,selected,book){
        val result=mutableListOf<Pair<Home,List<Entry>>>()
        for(h in selected){
            if(dao is AccountStore && dao.book(h.id).first()==null)runCatching{dao.fetchBook(h.id)}.onFailure{warning="Certains dossiers ne sont pas disponibles hors ligne."}
            val b=dao.book(h.id).first()
            if(dao !is AccountStore || b!=null)result+=h to unpack(b?.records?:"[]")
        };sets=result
    }
    AtelierDialog(onDismissRequest={mode=""},title={Text(mode)},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
        if(warning.isNotEmpty())AtelierNotice(warning)
        if(mode=="Comparer les logements"){
            homes.filter{it.id!=home.id}.forEach{h->AtelierLink(onClick={other=h.id}){Text("Comparer avec "+h.name)}}
            if(homes.size<2)Text("Ajoutez un autre logement dans les paramètres.")
            sets.forEach{(h,list)->val p=list.find{it.kind=="profile"}
                Text(h.name,style=MaterialTheme.typography.titleLarge)
                for((key,label) in listOf("rent" to "Loyer déclaré (€)","charges" to "Charges déclarées (€)","surface" to "Surface déclarée (m²)","energyEstimate" to "Énergie mensuelle estimée (€)"))
                    Text(label+" · "+p?.value(key).orEmpty().ifBlank{"Non renseigné"})
                Text("Factures d’énergie confirmées ce mois · "+(confirmedMonthly(list,YearMonth.from(today))?.toPlainString()?.plus(" €")?:"Indisponible"))
            }
        }else{
            AtelierCheck("Tous mes logements",all){all=it}
            if(mode=="Calendrier du logement"){
                AtelierCheck("Vue semaine (sinon mois)",week){week=it}
                val start=if(week)today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks(offset.toLong()) else today.withDayOfMonth(1).plusMonths(offset.toLong())
                val end=if(week)start.plusWeeks(1) else start.plusMonths(1)
                Text("$start — ${end.minusDays(1)}")
                Row{AtelierLink(onClick={offset--}){Text("Précédent")};AtelierLink(onClick={offset++}){Text("Suivant")}}
                val events=sets.flatMap{(h,r)->deadlines(h,r,visits)}.filter{it.day>=start&&it.day<end}.sortedBy{it.day}
                if(events.isEmpty())Text("Aucune échéance sur cette période.")
                events.forEach{e->AtelierLink(onClick={mode="";open(e)}){Text("${e.day} · ${e.home.name} · ${e.label}")}}
            }else{
                AtelierField(query,{query=it},label={Text("Équipement, document, pièce…")},singleLine=true)
                sets.forEach{(h,r)->findRows(r,query).forEach{entry->AtelierLink(onClick={mode="";open(Deadline(today,entry.name,h,entry))}){Text(h.name+" · "+entry.name)}}}
            }
        }
    }},confirmButton={AtelierLink(onClick={mode=""}){Text("Fermer")}})
}
