package fr.pepshome.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
fun RecordsUi(dao:HomeStore,home:Home,area:String) {
    val readonly=dao is SharedHousing && dao.role=="reader"
    val context=LocalContext.current
    val definitions=remember {catalog(context)}
    val sections=definitions.filter {it.area==area}
    val stream=remember(dao,home.id){dao.book(home.id)}
    val book by stream.collectAsState(null)
    val rows=remember(book){unpack(book?.records?:"[]")}
    val scope=rememberCoroutineScope()
    var problem by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var active by rememberSaveable(area,home.id){mutableStateOf(if(area=="Entretien") "task" else sections.first().key)}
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
    val visible=entries.filter{e->e.data.values.any {it.contains(query,true)}}.sortedBy {it.name.lowercase()}
    val output=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")){uri->
        if(uri!=null) runCatching {context.contentResolver.openOutputStream(uri)!!.bufferedWriter(Charsets.UTF_8).use { writer->
            writer.write("\uFEFF"+section.fields.joinToString(";"){csv(it.label)}+"\r\n")
            visible.forEach {r->writer.write(section.fields.joinToString(";"){f->
                val v=r.value(f.key); csv(if(f.type.startsWith("ref:")) rows.find {it.id==v}?.name.orEmpty() else v)
            }+"\r\n")}
        }}.onFailure{problem="Écriture du fichier impossible."}
    }
    Text(area,style=MaterialTheme.typography.headlineMedium,modifier=Modifier.semantics{heading()})
    if(area=="Accueil"){
        val amount=confirmedMonthly(rows,java.time.YearMonth.from(today))
        OutlinedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp)){
            Text("Vue du logement",style=MaterialTheme.typography.titleLarge)
            Text(rows.count{it.kind=="room"}.toString()+" pièces · "+rows.count{it.kind=="asset"}+" équipements · "+rows.count{it.kind=="meter"}+" compteurs")
            if(amount!=null)Text("Facturation confirmée du mois · "+amount.toPlainString()+" €")
        }}
    }
    var menu by remember{mutableStateOf(false)}
    Box { OutlinedButton(onClick={menu=true}){ Text(section.label+" ▾") }
        DropdownMenu(expanded=menu,onDismissRequest={menu=false}){sections.forEach {s->
            DropdownMenuItem(text={Text(s.label)},onClick={active=s.key;menu=false}) }} }
    if(dao is AccountStore) TextButton(onClick={scope.launch{try{refresh();problem=""}catch(e:Exception){problem=e.localizedMessage.orEmpty()}}}){Text("Actualiser le dossier")}
    if(!readonly && section.key!="completion" && (section.key!="profile" || entries.isEmpty())) Button(enabled=!busy && (dao !is AccountStore || book!=null),onClick={
        open(Entry(section.key,data=emptyMap())) }){Text("Ajouter · "+section.singular)}
    if(area=="Plus" && dao is AccountStore)Connections(dao,home)
    if(!readonly && section.key=="reading") ImportReadings(rows,book?.version?:0,definitions,::write)
    if(entries.isNotEmpty()){
        OutlinedTextField(query,{query=it},label={Text("Rechercher dans "+section.label.lowercase())},singleLine=true,modifier=Modifier.fillMaxWidth())
        if(section.key=="asset") InsuranceExport(home,rows,visible,section.fields)
        TextButton(onClick={output.launch("PepsHome-"+section.key+".csv")}){Text("Exporter en CSV")}
    }
    if(visible.isEmpty()) Text(if(entries.isEmpty()) "Aucune fiche pour ce logement." else "Aucun résultat.")
    visible.forEach {r->
        OutlinedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
            Text(r.name,style=MaterialTheme.typography.titleLarge)
            section.fields.filter {it.key!="name" && r.value(it.key).isNotEmpty()}.forEach { f->
                val value=r.value(f.key)
                Text(f.label+" · "+if(f.type.startsWith("ref:")) rows.find{it.id==value}?.name.orEmpty() else value)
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
                FloorPlan(r,objects);planWarnings(r,objects).forEach{Text("Collision indicative · "+it)}
                if(!readonly)TextButton(onClick={
                    val copy=r.copy(id=UUID.randomUUID().toString(),data=r.data+("name" to (r.name+" · variante")))
                    write(rows+copy+objects.map{it.copy(id=UUID.randomUUID().toString(),data=it.data+("layout" to copy.id))},book?.version?:0)
                }){Text("Dupliquer la variante")}
            }
            if(r.kind=="task") {
                if(dao is AccountStore)GoalLink(dao,home,r)
                val done=rows.any{it.kind=="completion" && it.value("task")==r.id && it.value("day")==r.value("day")}
                if(done) Text("Tâche validée") else if(!readonly) TextButton(enabled=!busy,onClick={write(complete(rows,r,today),book?.version?:0)}){Text("Valider la réalisation")}
            }
            if(!readonly) Row { if(r.kind!="completion") TextButton(onClick={open(r)}){Text("Modifier")}
                TextButton(onClick={removing=r;baseline=book?.version?:0}){Text("Supprimer")} }
        }}
    }
    val current=editing
    if(current!=null) key(current.id){RecordEditor(section,current,rows,busy,problem,{problem="";editing=null}){replacement->
        write(rows.filterNot{it.id==replacement.id}+replacement,baseline)
    }}
    if(removing!=null) AlertDialog(onDismissRequest={removing=null},title={Text("Supprimer cette fiche ?")},
        text={Text(problem.ifEmpty{removing!!.name})},confirmButton={TextButton(enabled=!busy,onClick={write(rows.filterNot{it.id==removing?.id},baseline)}){Text("Supprimer")}},
        dismissButton={TextButton(onClick={removing=null;problem=""}){Text("Annuler")}})
    if(problem.isNotEmpty() && editing==null && removing==null) Text(problem,color=MaterialTheme.colorScheme.error,modifier=Modifier.semantics{liveRegion=LiveRegionMode.Polite})
}

@Composable
private fun RecordEditor(section:Section,item:Entry,rows:List<Entry>,busy:Boolean,problem:String,close:()->Unit,save:(Entry)->Unit){
    val values=remember{mutableStateMapOf<String,String>().apply{putAll(item.data)}}
    AlertDialog(onDismissRequest={if(!busy) close()},title={Text(section.singular)},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            section.fields.forEach{f->key(f.key){
                val label=f.label+if(f.required) " (requis)" else ""
                val v=values[f.key].orEmpty()
                when {
                    f.type=="date"->{DateField(label,v){values[f.key]=it}; if(!f.required && v.isNotEmpty()) TextButton(onClick={values.remove(f.key)}){Text("Retirer la date")}}
                    f.type=="choice" || f.type.startsWith("ref:")->{
                        val opts=if(f.type=="choice") f.options.map{it to it} else rows.filter{it.kind==f.type.substringAfter(":")}.map{it.id to it.name}
                        var expanded by remember{mutableStateOf(false)}
                        Text(label,style=MaterialTheme.typography.labelLarge)
                        Box{OutlinedButton(onClick={expanded=true},enabled=opts.isNotEmpty()){
                            Text(opts.find{it.first==v}?.second ?: if(opts.isEmpty()) "Créez d’abord la fiche associée" else "Choisir")
                        };DropdownMenu(expanded,{expanded=false}){
                            if(!f.required) DropdownMenuItem(text={Text("Aucun")},onClick={values.remove(f.key);expanded=false})
                            opts.forEach{(key,title)->DropdownMenuItem(text={Text(title)},onClick={values[f.key]=key;expanded=false})}
                        }}
                    }
                    else->OutlinedTextField(v,{values[f.key]=if(f.type in listOf("decimal","money")) it.replace(',','.') else it},
                        label={Text(label)},singleLine=f.type!="long",modifier=Modifier.fillMaxWidth(),
                        supportingText=if(f.type=="time") {{Text("Format 24 h · HH:mm")}} else null)
                }
            }}
            if(problem.isNotBlank()) Text(problem,color=MaterialTheme.colorScheme.error,modifier=Modifier.semantics{liveRegion=LiveRegionMode.Polite})
        }},confirmButton={TextButton(enabled=!busy,onClick={save(item.copy(data=values.mapValues{it.value.trim()}.filterValues{it.isNotEmpty()}))}){Text("Enregistrer")}},
        dismissButton={TextButton(enabled=!busy,onClick=close){Text("Annuler")}})
}

@Composable
private fun FloorPlan(plan:Entry,objects:List<Entry>){
    val w=plan.value("width").toFloat();val h=plan.value("depth").toFloat()
    val ink=MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(170.dp).semantics{contentDescription="Plan de "+w+" par "+h+" mètres, "+objects.size+" éléments"}){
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
    if(!checked) TextButton(enabled=!busy,onClick={scope.launch{busy=true;try{current=dao.file(home.id,record.id);checked=true;message=if(current==null)"Aucun fichier joint." else "Fichier disponible."}catch(e:Exception){message=e.localizedMessage.orEmpty()}finally{busy=false}}}){Text("Consulter la pièce jointe")}
    if(checked){
        if(dao !is SharedHousing || dao.role!="reader") TextButton(enabled=!busy,onClick={read.launch(arrayOf("application/pdf","image/png","image/jpeg"))}){Text(if(current==null)"Joindre un fichier" else "Remplacer le fichier")}
        current?.let { f->
            if(editable)TextButton(enabled=!busy,onClick={scope.launch{busy=true;try{
                val notes=recognizeLocal(context,f)
                if(notes.isBlank())message="Aucun texte détecté." else review(notes)
            }catch(e:Exception){message="Lecture du texte impossible."}finally{busy=false}}}){
                Text(if(f.mime=="application/pdf")"Lire la première page sur cet appareil (OCR)" else "Lire le texte sur cet appareil (OCR)")
            }
            TextButton(onClick={export.launch("PepsHome-"+record.name.take(40).replace(Regex("[^\\p{L}0-9 -]"),"_")+"."+f.mime.substringAfter("/"))}){Text("Exporter la version "+f.version)} }
    }
    if(message.isNotEmpty())Text(message,modifier=Modifier.semantics{liveRegion=LiveRegionMode.Polite})
}
