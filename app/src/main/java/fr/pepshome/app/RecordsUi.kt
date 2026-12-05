package fr.pepshome.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

private fun csv(value:String):String {
    val safe=if(value.trimStart().firstOrNull() in listOf('=','+','-','@')) "'"+value else value
    return "\""+safe.replace("\"","\"\"")+"\""
}
@Composable
fun RecordsUi(dao:HomeStore,home:Home,area:String,initial:Entry?=null) {
    val readonly=dao is SharedHousing && dao.role=="reader"
    val context=LocalContext.current
    val definitions=remember {catalog(context)}
    val sections=definitions.filter {it.area==area}
    val stream=remember(dao,home.id){dao.book(home.id)}
    val book by stream.collectAsState(null)
    val rows=remember(book){unpack(book?.records?:"[]")}
    val namesById=remember(rows){rows.associate{it.id to it.name}}
    val scope=rememberCoroutineScope()
    var problem by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var active by rememberSaveable(area,home.id){mutableStateOf(when(area) { "Énergie" -> "meter"; "Inventaire" -> "asset"; "Entretien" -> "task"; else -> sections.first().key })}
    var pinned by remember(home.id,initial){mutableStateOf(initial?.id)}
    LaunchedEffect(initial){if(initial!=null)active=initial.kind}
    val section=sections.firstOrNull {it.key==active}?:sections.first()
    var editing by remember { mutableStateOf<Entry?>(null) }
    var baseline by remember {mutableIntStateOf(0)}
    var removing by remember { mutableStateOf<Entry?>(null) }
    var query by rememberSaveable(section.key) {mutableStateOf("")}
    suspend fun refresh(){ if(dao is AccountStore) dao.fetchBook(home.id) }
    LaunchedEffect(dao,home.id){try {refresh()} catch(e:Exception){problem=e.localizedMessage.orEmpty()}}
    fun write(next:List<Entry>, version:Int) {
        if(busy) return
        busy=true
        scope.launch { try { validateEntries(next,definitions); dao.putBook(Book(home.id,version,pack(next)))
                if(dao !is SharedHousing)MaintenanceAlert.reconcile(context,home,(dao as? AccountStore)?.accountId?:"guest",rows,next)
                editing=null; removing=null;problem="" }
            catch(e:Exception){problem=e.localizedMessage ?: "Enregistrement impossible."}
            finally{busy=false} }
    }
    fun open(item:Entry){baseline=book?.version?:0; editing=item;problem=""}
    val today=LocalDate.now(ZoneId.of(home.zone))
    val entries=rows.filter{it.kind==section.key}
    var uncovered by rememberSaveable(section.key){mutableStateOf(false)}
    val visible=entries.filter{pinned==null || it.id==pinned}
        .filter{!uncovered || gaps(it).isNotEmpty()}
        .filter{entry->query.isBlank() || entry.data.values.any{value->
            value.contains(query,true) || namesById[value]?.contains(query,true)==true
        }}
        .sortedBy {it.name.lowercase()}
    val output=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")){uri->
        if(uri!=null) runCatching {context.contentResolver.openOutputStream(uri)!!.bufferedWriter(Charsets.UTF_8).use { writer->
            writer.write("\uFEFF"+section.fields.joinToString(";"){csv(it.label)}+"\r\n")
            visible.forEach {r->writer.write(section.fields.joinToString(";"){f->
                val v=r.value(f.key); csv(if(f.type.startsWith("ref:")) rows.find {it.id==v}?.name.orEmpty() else v)
            }+"\r\n")}
        }}.onFailure{problem="Écriture du fichier impossible."}
    }

    if(area=="Accueil"){
        val amount=confirmedMonthly(rows,java.time.YearMonth.from(today))
        AtelierPanel(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp)){
            Text("Vue du logement",style=MaterialTheme.typography.titleLarge)
            Text(rows.count{it.kind=="room"}.toString()+" pièces · "+rows.count{it.kind=="asset"}+" équipements · "+rows.count{it.kind=="meter"}+" compteurs")
            if(amount!=null)Text("Facturation confirmée du mois · "+amount.toPlainString()+" €")
        }}
    }
    if(pinned!=null)AtelierLink(onClick={pinned=null}){Text("Afficher toute la rubrique")}
    var menu by remember{mutableStateOf(false)}
    if(area=="Plus") {
        val groups=listOf("Documents et état des lieux" to listOf("document","condition","handover"),
            "Déménagement" to listOf("check","box","moveCost"), "Plans du logement" to listOf("layout","furniture"))
        groups.forEach{(label,keys)->
            Disclosure(label) {
                for(kind in keys){
                    val type=sections.first{it.key==kind}
                    AtelierOutline(onClick={active=kind;pinned=null;query=""}){Text(type.label+if(active==kind)" · Sélectionné" else "")}
                }
            }
        }
        Text(section.label,style=MaterialTheme.typography.headlineSmall,modifier=Modifier.semantics{heading()})
    } else Box { AtelierOutline(onClick={menu=true}){ Text(section.label+" ▾") }
        AtelierMenu(expanded=menu,onDismissRequest={menu=false}){
            sections.forEach{s->AtelierOption(text={Text(s.label)},onClick={active=s.key;pinned=null;menu=false})}
        }
    }
    if(dao is AccountStore) AtelierLink(onClick={scope.launch{try{refresh();problem=""}catch(e:Exception){problem=e.localizedMessage.orEmpty()}}}){Text("Actualiser le dossier")}
    if(!readonly && section.key!="completion" && (section.key!="profile" || entries.isEmpty())) AtelierButton(enabled=!busy && (dao !is AccountStore || book!=null),onClick={
        open(Entry(section.key,data=emptyMap())) }){Text("Ajouter · "+section.singular)}

    if(section.key=="moveCost")movingBudget(rows).forEach{Text(it)}
    if(section.key=="box")ScanBox(home,rows){pinned=it.id;query=""}

    if(!readonly && section.key=="reading") ImportReadings(rows,book?.version?:0,definitions,::write)
    if(entries.isNotEmpty()){
        AtelierField(query,{query=it},label={Text("Rechercher dans "+section.label.lowercase())},singleLine=true,modifier=Modifier.fillMaxWidth())

    }
    if(visible.isEmpty()) AtelierNotice(if(entries.isEmpty()) "Aucune fiche dans « "+section.label+" » pour ce logement." else "Aucune fiche ne correspond à cette recherche.")
    visible.forEach {r-> key(r.id){
        AtelierPanel(Modifier.fillMaxWidth()){Column(Modifier.padding(horizontal=16.dp)){
            val summaryKeys=when(r.kind){
                "bill","moveCost"->listOf("amount","day","stage")
                "box"->listOf("destination","room","status")
                "reading"->listOf("meter","value","day")
                "task","check","handover"->listOf("day","status","assignee")
                else->listOf("room","status","day","unit","category","state","brand","time")
            }
            val summary=summaryKeys.mapNotNull{field->
                r.value(field).takeIf{it.isNotBlank()}?.let{value->when(field){
                    "amount"->"$value €"
                    "day"->runCatching{java.time.LocalDate.parse(value).format(java.time.format.DateTimeFormatter.ofPattern("d MMM uuuu",java.util.Locale.FRENCH))}.getOrDefault(value)
                    else->namesById[value]?:value
                }}
            }.distinct().take(2).joinToString(" · ")
            Disclosure(r.name, initiallyOpen=pinned==r.id, summary=summary) {
            section.fields.filter {it.key!="name" && r.value(it.key).isNotEmpty()}.forEach { f->
                val value=r.value(f.key)
                Text(f.label+" · "+if(f.type.startsWith("ref:")) rows.find{it.id==value}?.name.orEmpty() else value)
            }
            if(r.kind=="room"){
                val linked=linkedRows(rows,r)
                Text("Carnet de la pièce",style=MaterialTheme.typography.titleMedium)
                linked.forEach{item->AtelierLink(onClick={open(item)}){Text(definitions.first{it.key==item.kind}.singular+" · "+item.name)}}
                if(!readonly)AtelierLink(onClick={open(Entry("asset",data=mapOf("room" to r.id)))}){Text("Ajouter un équipement ici")}
            }
            if(r.kind=="asset"){
                val repairs=rows.filter{it.kind=="repair" && it.value("asset")==r.id}.sortedBy{it.value("day")}
                Text("Historique de l’équipement",style=MaterialTheme.typography.titleMedium)
                if(r.value("purchase").isNotBlank())Text(r.value("purchase")+" · Achat · "+r.value("amount")+" €")
                repairs.forEach{Text(it.value("day")+" · "+it.name+" · "+it.value("status")+" · "+it.value("cost")+" €")}
                Text("Frais de réparation renseignés · "+repairs.sumOf{it.value("cost").toBigDecimalOrNull()?:java.math.BigDecimal.ZERO}+" €")
                if(!readonly){
                    AtelierLink(onClick={open(Entry("repair",data=mapOf("asset" to r.id,"day" to today.toString())))}){Text("Ajouter une réparation")}
                    seasonalModels(r).forEach{model->AtelierLink(onClick={open(Entry("task",data=mapOf("name" to model,"asset" to r.id,"day" to today.toString(),"cadence" to "Chaque année","type" to "Entretien courant","notes" to "Adapter à la notice du fabricant.")))}){Text(model)}}
                }
            }
            if(r.kind=="bill")billAnalysis(r,rows).forEach{Text(it)}
            if(r.kind=="condition")ConditionPhotos(dao,home,r,rows)
            if(r.kind=="handover")AtelierNotice(if(handoverGaps(r).isEmpty())"Informations de remise renseignées." else "À compléter · "+handoverGaps(r).values.joinToString())
            if(r.kind=="box")BoxLabel(home,r,rows)
            if(r.kind=="meter"&&!readonly){
                val now=java.time.LocalTime.now(ZoneId.of(home.zone)).withSecond(0).withNano(0)
                AtelierLink(onClick={open(Entry("reading",data=mapOf("meter" to r.id,"day" to today.toString(),"time" to now.toString())))}){Text("Saisir un relevé de ce compteur")}
                val last=intervals(rows,r.id).filter{it.end>it.start}.lastOrNull()
                val limit=r.value("alertRate").toDoubleOrNull()
                if(last!=null && limit!=null && last.value.toDouble()/java.time.temporal.ChronoUnit.DAYS.between(last.start,last.end)>limit)
                    AtelierLink(onClick={open(Entry("task",data=mapOf("name" to ("Contrôler "+r.name),"meter" to r.id,"day" to today.plusDays(1).toString(),"cadence" to "Une fois","type" to "Entretien courant")))}){Text("Programmer un relevé de contrôle")}
                if(limit!=null && last!=null && rows.any{it.kind=="task" && it.value("meter")==r.id && it.value("day")<=last.end.toString()})
                    Text(if(last.value.toDouble()/java.time.temporal.ChronoUnit.DAYS.between(last.start,last.end)>limit)"Contrôle · seuil toujours dépassé" else "Contrôle · retour sous le seuil")
            }
            if(r.kind=="asset" && r.value("warranty").isNotEmpty() && r.value("warranty")<today.toString()) Text("Garantie expirée")
            if(r.kind=="supply" && r.value("stock").toLong()<=r.value("threshold").toLong()) Text("À réapprovisionner")
            if(r.kind=="meter"){
                EnergyHistory(rows,r)
                Text("Identifiant CSV · "+r.id,style=MaterialTheme.typography.bodySmall)
                val readings=rows.filter{it.kind=="reading" && it.value("meter")==r.id}.sortedBy{it.name}
                if(readings.size>=2){
                    val delta=readings.zipWithNext().sumOf{(a,b)->if(b.value("change")=="Remplacement du compteur") java.math.BigDecimal.ZERO else b.value("value").toBigDecimal()-a.value("value").toBigDecimal()}
                    Text("Consommation relevée · "+delta.stripTrailingZeros().toPlainString()+" "+r.value("unit").substringAfter("· "))
                    if(r.value("unit")=="Gaz · m³" && r.value("factor").isNotEmpty()) Text("Équivalent · "+(delta*r.value("factor").toBigDecimal()).stripTrailingZeros().toPlainString()+" kWh")
                }
            }
            if(r.kind=="document") key(r.id){DocumentFile(dao,home,r,!readonly){notes->open(r.copy(data=r.data+("notes" to notes)))}}
            if(r.kind=="layout"){
                val objects=rows.filter{it.kind=="furniture" && it.value("layout")==r.id}
                FloorPlan(r,objects){obj->rows.find{it.kind=="room" && it.id==obj.value("room")}?.let{open(it)}}
                objects.mapNotNull{o->rows.find{it.kind=="room" && it.id==o.value("room")}}.distinctBy{it.id}.forEach{room->AtelierLink(onClick={open(room)}){Text("Carnet · "+room.name)}}
                planWarnings(r,objects).forEach{Text("Collision indicative · "+it)}
                if(!readonly)AtelierLink(onClick={
                    val copy=r.copy(id=UUID.randomUUID().toString(),data=r.data+("name" to (r.name+" · variante")))
                    write(rows+copy+objects.map{it.copy(id=UUID.randomUUID().toString(),data=it.data+("layout" to copy.id))},book?.version?:0)
                }){Text("Dupliquer la variante")}
            }
            if(r.kind=="task") {
                val actor=when(dao){is AccountStore->dao.accountId;is SharedHousing->dao.account.accountId;else->"Sur cet appareil"}
                if(!readonly)AtelierLink(onClick={write(rows.map{if(it.id==r.id)it.copy(data=it.data+("assignee" to actor))else it},book?.version?:0)}){Text("Prendre en charge")}
                if(dao is AccountStore)GoalLink(dao,home,r)
                val done=rows.any{it.kind=="completion" && it.value("task")==r.id && it.value("day")==r.value("day")}
                if(done) Text("Tâche validée") else if(!readonly) AtelierLink(enabled=!busy,onClick={write(complete(rows,r,today,actor),book?.version?:0)}){Text("Valider la réalisation")}
            }
            if(!readonly) Row { if(r.kind!="completion") AtelierLink(onClick={open(r)}){Text("Modifier")}
                AtelierDanger(onClick={removing=r;baseline=book?.version?:0}){Text("Supprimer")} }
            }
        }}
    }}
    if(entries.isNotEmpty() || area=="Plus") Disclosure("Outils de la rubrique") {
        if(section.key=="asset")AtelierCheck("Équipements à couverture incomplète",uncovered){uncovered=it}
        if(section.key=="asset" && entries.isNotEmpty()) InsuranceExport(home,rows,visible,section.fields)
        if(entries.isNotEmpty()) AtelierLink(onClick={output.launch("PepsHome-"+section.key+".csv")}){Text("Exporter en CSV")}
        if(area=="Plus"){
            InterventionPack(dao,home,rows,definitions)
            if(dao is AccountStore)Connections(dao,home)
        }
    }
    val current=editing
    if(current!=null) key(current.id){RecordEditor(definitions.first{it.key==current.kind},current,rows,busy,problem,readonly,::open,{problem="";editing=null}){replacement->
        write(rows.filterNot{it.id==replacement.id}+replacement,baseline)
    }}
    if(removing!=null) AtelierDialog(onDismissRequest={removing=null},title={Text("Supprimer cette fiche ?")},
        text={Text(problem.ifEmpty{removing!!.name})},confirmButton={AtelierDanger(enabled=!busy,onClick={write(rows.filterNot{it.id==removing?.id},baseline)}){Text("Supprimer")}},
        dismissButton={AtelierLink(onClick={removing=null;problem=""}){Text("Annuler")}})
    if(problem.isNotEmpty() && editing==null && removing==null) AtelierNotice(problem, error = true)
}

@Composable
private fun RecordEditor(section:Section,item:Entry,rows:List<Entry>,busy:Boolean,problem:String,readonly:Boolean,openLinked:(Entry)->Unit,close:()->Unit,save:(Entry)->Unit){
    val values=remember{mutableStateMapOf<String,String>().apply{putAll(item.data)}}
    AtelierDialog(onDismissRequest={if(!busy) close()},title={Text(section.singular)},text={
        Column(Modifier,verticalArrangement=Arrangement.spacedBy(8.dp)){
            if(readonly) section.fields.filter{item.value(it.key).isNotEmpty()}.forEach{f->Text(f.label+" · "+(rows.find{it.id==item.value(f.key)}?.name?:item.value(f.key)))}
            if(section.key=="room")linkedRows(rows,item).forEach{entry->AtelierLink(onClick={openLinked(entry)}){Text(entry.name)}}
            if(!readonly && section.key=="reading"){
                val meter=rows.find{it.id==values["meter"]}
                val prior=rows.filter{it.kind=="reading" && it.value("meter")==meter?.id}.maxByOrNull{it.name}
                Text("Dernier index · "+(prior?.value("value")?:"Aucun")+" · "+meter?.value("unit").orEmpty())
                MeterPhoto{values["value"]=it}
            }
            val essential = section.fields.filter { it.required || item.value(it.key).isNotBlank() || it.key in setOf("room","meter","status","day") }
            var showOptional by rememberSaveable(item.id){mutableStateOf(false)}
            val shownFields=if(showOptional)section.fields else essential
            if(!readonly)shownFields.forEach{f->key(f.key){
                val label=f.label+if(f.required) " (requis)" else ""
                val v=values[f.key].orEmpty()
                when {
                    f.type=="date"->{DateField(label,v){values[f.key]=it}; if(!f.required && v.isNotEmpty()) AtelierLink(onClick={values.remove(f.key)}){Text("Retirer la date")}}
                    f.type=="choice" || f.type.startsWith("ref:")->{
                        val opts=if(f.type=="choice") f.options.map{it to it} else rows.filter{it.kind==f.type.substringAfter(":")}.map{it.id to it.name}
                        var expanded by remember{mutableStateOf(false)}
                        Text(label,style=MaterialTheme.typography.labelLarge)
                        Box{AtelierOutline(onClick={expanded=true},enabled=opts.isNotEmpty()){
                            Text(opts.find{it.first==v}?.second ?: if(opts.isEmpty()) "Fiche à créer · "+f.label else "Choisir")
                        };AtelierMenu(expanded,{expanded=false}){
                            if(!f.required) AtelierOption(text={Text("Aucun")},onClick={values.remove(f.key);expanded=false})
                            opts.forEach{(key,title)->AtelierOption(text={Text(title)},onClick={values[f.key]=key;expanded=false})}
                        }}
                    }
                    else->AtelierField(v,{values[f.key]=if(f.type in listOf("decimal","money")) it.replace(',','.') else it},
                        label={Text(label)},singleLine=f.type!="long",modifier=Modifier.fillMaxWidth(),
                        supportingText=if(f.type=="time") {{Text("Format 24 h · HH:mm")}} else null)
                }
            }}
            if(!readonly && essential.size<section.fields.size)AtelierOutline(onClick={showOptional=!showOptional}){Text(if(showOptional)"Masquer les champs complémentaires" else "Champs complémentaires ("+(section.fields.size-essential.size)+")")}
            if(problem.isNotBlank()) AtelierNotice(problem, error = true)
        }},confirmButton={if(readonly)AtelierLink(onClick=close){Text("Fermer")}else AtelierLink(enabled=!busy,onClick={save(item.copy(data=values.mapValues{it.value.trim()}.filterValues{it.isNotEmpty()}))}){Text("Enregistrer")}},
        dismissButton={AtelierLink(enabled=!busy,onClick=close){Text("Annuler")}})
}

@Composable
private fun FloorPlan(plan:Entry,objects:List<Entry>,onRoom:(Entry)->Unit){
    val w=plan.value("width").toFloat();val h=plan.value("depth").toFloat()
    val ink=MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(170.dp).pointerInput(plan,objects){detectTapGestures{pt->
        val scale=minOf(size.width/w,size.height/h)
        objects.lastOrNull{o->val rot=o.value("angle") in listOf("90°","270°");val x=o.value("x").toFloat();val y=o.value("y").toFloat()
            o.value("room").isNotEmpty() && pt.x/scale in x..(x+o.value(if(rot)"depth" else "width").toFloat()) && pt.y/scale in y..(y+o.value(if(rot)"width" else "depth").toFloat())}?.let(onRoom)
    }}.semantics{contentDescription="Plan de "+w+" par "+h+" mètres, "+objects.size+" éléments"}){
        val scale=minOf(size.width/w,size.height/h)
        drawRect(ink.copy(alpha=.12f),size=Size(w*scale,h*scale))
        objects.forEach { o->
            val rotated=o.value("angle") in listOf("90°","270°")
            val width=o.value(if(rotated) "depth" else "width").toFloat()
            val depth=o.value(if(rotated) "width" else "depth").toFloat()
            drawRect(ink.copy(alpha=.75f),Offset(o.value("x").toFloat()*scale,o.value("y").toFloat()*scale),Size(width*scale,depth*scale))
        }
    }
}

@Composable
private fun DocumentFile(dao:HomeStore,home:Home,record:Entry,editable:Boolean,review:(String)->Unit) {
    val context=LocalContext.current; val scope=rememberCoroutineScope()
    var current by remember(record.id){mutableStateOf<HomeFile?>(null)}
    var message by remember{mutableStateOf("")};var busy by remember{mutableStateOf(false)}
    // Fichiers chargés uniquement à la demande : parcourir la liste ne télécharge aucun contenu.
    val read=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null) scope.launch {busy=true;try {
            val (mime,bytes)=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){
                readDocument(requireNotNull(context.contentResolver.openInputStream(uri)))}
            val file=HomeFile(home.id,record.id,current?.version?:0,mime,bytes)
            dao.putFile(file);current=file.copy(version=file.version+1);message="Fichier enregistré."
        }catch(e:Exception){message=e.localizedMessage.orEmpty()}finally{busy=false}}
    }
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(current?.mime?:"application/octet-stream")){uri->
        val file=current
        if(uri!=null && file!=null) scope.launch{try{kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){
            requireNotNull(context.contentResolver.openOutputStream(uri)).use{it.write(file.content)}}
            message="Fichier exporté."}catch(e:Exception){message="Échec de l’export."}}
    }
    var checked by remember{mutableStateOf(false)}
    if(!checked) AtelierLink(enabled=!busy,onClick={scope.launch{busy=true;try{current=dao.file(home.id,record.id);checked=true;message=if(current==null)"Aucun fichier joint." else "Fichier disponible."}catch(e:Exception){message=e.localizedMessage.orEmpty()}finally{busy=false}}}){Text("Consulter la pièce jointe")}
    if(checked){
        if(dao !is SharedHousing || dao.role!="reader") AtelierLink(enabled=!busy,onClick={read.launch(arrayOf("application/pdf","image/png","image/jpeg"))}){Text(if(current==null)"Joindre un fichier" else "Remplacer le fichier")}
        current?.let { f->
            if(editable)AtelierLink(enabled=!busy,onClick={scope.launch{busy=true;try{
                val notes=recognizeLocal(context,f)
                if(notes.isBlank())message="Aucun texte détecté." else review(notes)
            }catch(e:Exception){message="Lecture du texte impossible."}finally{busy=false}}}){
                Text(if(f.mime=="application/pdf")"Lire la première page sur cet appareil (OCR)" else "Lire le texte sur cet appareil (OCR)")
            }
            AtelierLink(onClick={export.launch("PepsHome-"+record.name.take(40).replace(Regex("[^\\p{L}0-9 -]"),"_")+"."+f.mime.substringAfter("/"))}){Text("Exporter la version "+f.version)} }
    }
    if(message.isNotEmpty())AtelierNotice(message)
}
