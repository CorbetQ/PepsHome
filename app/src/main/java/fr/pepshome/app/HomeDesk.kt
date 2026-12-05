package fr.pepshome.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import java.time.format.DateTimeFormatter
import java.util.Locale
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
    var expanded by remember{mutableStateOf(false)}
    AtelierPanel(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("Logement actif",style=MaterialTheme.typography.titleMedium)
        if(homes.isEmpty())Text("Aucun logement enregistré.")
        else Box {
            AtelierOutline(onClick={expanded=true}){Text((current?.name?:"Changer de logement")+" ▾")}
            AtelierMenu(expanded,{expanded=false}){
                homes.forEach{h->AtelierOption(text={Text(h.name+if(h.id==current?.id)" · Sélectionné" else if(h.archived)" · Archivé" else "")},onClick={select(h);expanded=false})}
            }
        }
        if(add!=null)AtelierButton(onClick=add){Text("Ajouter un logement")}
    } }
}

@Composable
internal fun HomeDesk(dao:HomeStore,home:Home,homes:List<Home>,visits:List<Inspection>,plan:(()->Unit)?,open:(Deadline)->Unit){
    val book by remember(dao,home.id){dao.book(home.id)}.collectAsState(null)
    val rows=remember(book){unpack(book?.records?:"[]")}
    val today=LocalDate.now(ZoneId.of(home.zone))
    val dates=deadlines(home,rows,visits)
    val next=dates.firstOrNull{it.day>=today || it.entry?.kind=="task"}
    var mode by rememberSaveable {mutableStateOf("")}
    var loadError by remember(home.id){mutableStateOf(false)}
    LaunchedEffect(dao,home.id) {
        if(dao is AccountStore) runCatching { dao.fetchBook(home.id) }.onFailure { loadError=true }
    }
    val darkGreen=Color(0xff184f41)
    val cream=Color(0xfffffefa)
    Surface(Modifier.fillMaxWidth(),color=darkGreen,contentColor=cream,shape=RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("Prochaine échéance",style=MaterialTheme.typography.labelLarge)
            if(next!=null) {
                Row(Modifier.fillMaxWidth().clickable(role=Role.Button,onClick={open(next)}).heightIn(min=56.dp),
                    verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.widthIn(min=48.dp).background(Color(0xffdfede3),RoundedCornerShape(12.dp)).padding(8.dp),
                        horizontalAlignment=Alignment.CenterHorizontally) {
                        Text(next.day.dayOfMonth.toString(),color=darkGreen,style=MaterialTheme.typography.titleLarge)
                        Text(next.day.format(DateTimeFormatter.ofPattern("MMM",Locale.FRENCH)),color=darkGreen,style=MaterialTheme.typography.labelSmall)
                    }
                    Column(Modifier.weight(1f).padding(horizontal=12.dp)){
                        Text(next.label,style=MaterialTheme.typography.titleLarge)
                        Text(when{next.day<today->"En retard";next.day==today->"Aujourd’hui";else->next.day.format(DateTimeFormatter.ofPattern("EEEE d MMMM uuuu",Locale.FRENCH))},style=MaterialTheme.typography.bodyMedium)
                    }
                    Text("›",Modifier.clearAndSetSemantics {},style=MaterialTheme.typography.headlineSmall)
                }
            } else Text(if(loadError)"Le dossier est indisponible." else "Aucune échéance prévue",style=MaterialTheme.typography.titleLarge)
            if(next==null && plan!=null && !loadError) Row(Modifier.clickable(role=Role.Button,onClick=plan).heightIn(min=48.dp),
                verticalAlignment=Alignment.CenterVertically){Text("Planifier un rendez-vous",style=MaterialTheme.typography.labelLarge)}
            HorizontalDivider(color=Color(0xff78998c))
            Row(Modifier.fillMaxWidth().clickable(role=Role.Button,onClick={mode="Calendrier du logement"}).heightIn(min=48.dp),
                horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                Text("Calendrier du logement",style=MaterialTheme.typography.labelLarge)
                Text("›",Modifier.clearAndSetSemantics {},style=MaterialTheme.typography.titleLarge)
            }
        }
    }
    Disclosure("Recherche et comparaison") {
        AtelierOutline(onClick={mode="Recherche transversale"}){Text("Recherche transversale")}
        AtelierOutline(onClick={mode="Comparer les logements"}){Text("Comparer les logements")}
    }
    if(mode.isEmpty())return
    var other by remember(mode,home.id){mutableStateOf(homes.firstOrNull{it.id!=home.id}?.id)}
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
                if(query.isBlank())Text("Saisissez un nom pour chercher dans les fiches.")
                else if(sets.isNotEmpty() && sets.none{(_,r)->findRows(r,query).isNotEmpty()})Text("Aucune fiche ne correspond à cette recherche.")
                sets.forEach{(h,r)->findRows(r,query).forEach{entry->AtelierLink(onClick={mode="";open(Deadline(today,entry.name,h,entry))}){Text(h.name+" · "+entry.name)}}}
            }
        }
    }},confirmButton={AtelierLink(onClick={mode=""}){Text("Fermer")}})
}
