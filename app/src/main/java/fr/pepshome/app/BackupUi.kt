package fr.pepshome.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import android.util.Base64
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.*
import java.time.*
import java.util.UUID
import java.io.InputStream

internal fun limited(input:InputStream,limit:Int):ByteArray=input.use { stream ->
    val out=java.io.ByteArrayOutputStream(); val bytes=ByteArray(16384)
    while(true){val n=stream.read(bytes);if(n<0)break;require(out.size()+n<=limit){"Sauvegarde trop volumineuse."};out.write(bytes,0,n)}
    out.toByteArray()
}
private const val limit=40*1024*1024
private fun JSONArray.objects()=(0 until length()).map(::getJSONObject)
internal suspend fun exportHome(dao:HomeStore,h:Home):JSONObject{
    val rows=unpack(dao.book(h.id).first()?.records?:"[]")
    val files=JSONArray();var total=0L
    for(r in rows.filter{it.kind=="document"}){
        dao.file(h.id,r.id)?.let{f->total+=f.content.size;require(total<28L*1024*1024){"Ce dossier dépasse la limite de sauvegarde (28 Mio de pièces)."}
            files.put(JSONObject().put("documentId",r.id).put("mime",f.mime).put("content",Base64.encodeToString(f.content,Base64.NO_WRAP)))}
    }
    val visits=JSONArray()
    dao.inspections().first().filter{it.homeId==h.id}.forEach{visits.put(JSONObject().put("id",it.id).put("at",Instant.ofEpochMilli(it.at).toString()).put("note",it.note).put("reminder",it.reminder))}
    return JSONObject().put("id",h.id).put("name",h.name).put("zone",h.zone).put("archived",h.archived).put("contractEnd",h.contractEnd?:JSONObject.NULL)
        .put("inspections",visits).put("records",JSONArray(pack(rows))).put("attachments",files)
}
data class ImportedHome(val home:Home,val rows:List<Entry>,val visits:List<Inspection>,val files:List<HomeFile>)
internal fun importHome(raw:JSONObject,sections:List<Section>,copy:Boolean):ImportedHome{
    val old=UUID.fromString(raw.getString("id")).toString()
    val id=if(copy)UUID.randomUUID().toString() else old
    val name=raw.getString("name").trim();require(name.length in 1..100)
    val end=if(raw.isNull("contractEnd"))null else LocalDate.parse(raw.getString("contractEnd")).toString()
    val home=Home(id,if(copy)name.take(90)+" · copie" else name,end,ZoneId.of(raw.getString("zone")).id,raw.optBoolean("archived"))
    val rows=unpack(raw.getJSONArray("records").toString())
    rows.forEach{UUID.fromString(it.id)};validateEntries(rows,sections)
    val visits=raw.getJSONArray("inspections").objects().map{
        val oldId=UUID.fromString(it.getString("id")).toString()
        Inspection(if(copy)UUID.randomUUID().toString() else oldId,id,Instant.parse(it.getString("at")).toEpochMilli(),it.getString("note").also{n->require(n.length<=1000)},it.optBoolean("reminder"))
    }
    require(visits.size<=250 && visits.distinctBy{it.id}.size==visits.size)
    val files=raw.getJSONArray("attachments").objects().map{
        val doc=it.getString("documentId");require(rows.any{r->r.id==doc && r.kind=="document"})
        val (mime,data)=readDocument(Base64.decode(it.getString("content"),Base64.DEFAULT).inputStream())
        require(mime==it.getString("mime"));HomeFile(id,doc,0,mime,data)
    }
    require(files.distinctBy{it.documentId}.size==files.size)
    return ImportedHome(home,rows,visits,files)
}
@Composable
internal fun BackupTools(dao:HomeDao,home:Home?,homes:List<Home>,select:(Home)->Unit){
    val ctx=LocalContext.current;val scope=rememberCoroutineScope()
    var preview by remember{mutableStateOf<JSONArray?>(null)};var picked by remember{mutableIntStateOf(-1)}
    var note by remember{mutableStateOf("")};var busy by remember{mutableStateOf(false)}
    fun work(block:suspend()->Unit){scope.launch{busy=true;try{block()}catch(e:Exception){note=e.localizedMessage?:"Fichier invalide."}finally{busy=false}}}
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->
        if(uri!=null && home!=null)work{withContext(Dispatchers.IO){
            val obj=JSONObject().put("schemaVersion",1).put("properties",JSONArray().put(exportHome(dao,home)))
            requireNotNull(ctx.contentResolver.openOutputStream(uri)).bufferedWriter().use{it.write(obj.toString())}
        };note="Sauvegarde exportée."}
    }
    val load=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)work{
        val data=withContext(Dispatchers.IO){JSONObject(limited(requireNotNull(ctx.contentResolver.openInputStream(uri)),limit).decodeToString())}
        require(data.getInt("schemaVersion")==1);val props=data.getJSONArray("properties");require(props.length() in 1..250)
        props.objects().forEach{it.getString("id");it.getString("name");it.getJSONArray("records")}
        picked=-1;preview=props
    }}
    AtelierOutline(enabled=!busy&&home!=null,onClick={save.launch("PepsHome-sauvegarde.json")}){Text("Sauvegarder le logement actif")}
    AtelierOutline(enabled=!busy,onClick={load.launch(arrayOf("application/json","text/plain","application/octet-stream"))}){Text("Restaurer un logement")}
    preview?.let{list->
        val raw=list.optJSONObject(picked)
        val duplicate=raw!=null && homes.any{it.id==raw.getString("id")}
        AtelierDialog(onDismissRequest={preview=null},title={Text("Aperçu de la sauvegarde")},text={Column{
            list.objects().forEachIndexed{i,o->AtelierLink(onClick={picked=i}){Text(o.getString("name")+" · "+o.getJSONArray("records").length()+" fiches")}}
            if(raw!=null)Text(raw.getString("name")+if(duplicate)" existe déjà. Seule une copie distincte sera ajoutée." else " sera ajouté sur cet appareil.")
            AtelierNotice(note)
        }},confirmButton={AtelierButton(enabled=!busy&&raw!=null,onClick={if(raw!=null)work{
            val imported=withContext(Dispatchers.IO){importHome(raw,catalog(ctx),duplicate)}
            dao.restoreNew(imported)
            imported.visits.forEach{Reminder.schedule(ctx,it)}
            MaintenanceAlert.reconcile(ctx,imported.home,"guest",emptyList(),imported.rows)
            select(imported.home);preview=null;note="Logement restauré."
        }}){Text(if(duplicate)"Restaurer une copie" else "Restaurer la sélection")}},dismissButton={AtelierLink(onClick={preview=null}){Text("Annuler")}})
    }
    if(note.isNotEmpty())AtelierNotice(note)
}
