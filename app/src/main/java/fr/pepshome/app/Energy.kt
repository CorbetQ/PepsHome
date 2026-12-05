package fr.pepshome.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ImportPreview(val added:List<Entry>,val duplicates:Int)
fun previewCsv(text:String,rows:List<Entry>):ImportPreview {
    val lines=text.removePrefix("\uFEFF").trim().lines()
    require(lines.firstOrNull()=="compteur;date;heure;index;remplacement"){"En-tête attendu : compteur;date;heure;index;remplacement"}
    require(lines.size<=1001){"Limite de 1 000 relevés."}
    fun key(r:Entry)=listOf(r.value("meter"),r.value("day"),r.value("time"))
    val known=rows.filter{it.kind=="reading"}.associateBy(::key).toMutableMap()
    val added=mutableListOf<Entry>();var duplicates=0
    lines.drop(1).filter{it.isNotBlank()}.forEachIndexed{i,line->
        val cols=line.split(';').map{it.trim()}
        require(cols.size==5 && cols[4] in listOf("oui","non","")){"Ligne incorrecte · "+(i+2)}
        val r=Entry("reading",data=mapOf("meter" to cols[0],"day" to cols[1],"time" to cols[2],"value" to cols[3].replace(',','.'),
            "change" to if(cols[4]=="oui")"Remplacement du compteur" else "Relevé courant"))
        val old=known[key(r)]
        if(old!=null){
            require(old.value("value").toBigDecimal().compareTo(r.value("value").toBigDecimal())==0 &&
                (old.value("change")=="Remplacement du compteur")==(cols[4]=="oui")){"Valeur contradictoire à la ligne "+(i+2)}
            duplicates++
        }else{known[key(r)]=r;added.add(r)}
    }
    return ImportPreview(added,duplicates)
}
@Composable
fun ImportReadings(rows:List<Entry>,version:Int,sections:List<Section>,save:(List<Entry>,Int)->Unit){
    val context=LocalContext.current;val scope=rememberCoroutineScope()
    var preview by remember{mutableStateOf<ImportPreview?>(null)}
    var base by remember{mutableIntStateOf(0)};var message by remember{mutableStateOf("")}
    val pick=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null)scope.launch{try{
            val text=withContext(Dispatchers.IO){context.contentResolver.openInputStream(uri)!!.bufferedReader().use{r->
                val out=StringBuilder();val buf=CharArray(4096);while(true){val n=r.read(buf);if(n<0)break;out.append(buf,0,n);require(out.length<=1048576){"Limite de 1 Mo."}};out.toString()
            }}
            val data=previewCsv(text,rows);validateEntries(rows+data.added,sections);base=version;preview=data;message=""
        }catch(e:Exception){message=e.localizedMessage.orEmpty()}}
    }
    AtelierOutline(onClick={pick.launch(arrayOf("text/*","application/csv","application/vnd.ms-excel"))}){Text("Importer un CSV")}
    Text("Colonnes : compteur;date;heure;index;remplacement. Utilisez l’identifiant CSV du compteur.")
    if(message.isNotEmpty())AtelierNotice(message)
    preview?.let{batch->AtelierDialog(onDismissRequest={preview=null},title={Text("Aperçu de l’import")},text={Text(
        batch.added.size.toString()+" nouveaux relevés · "+batch.duplicates+" doublons\n"+batch.added.take(6).joinToString("\n"){it.value("day")+" · "+it.value("value")})},
        confirmButton={AtelierLink(onClick={if(batch.added.isNotEmpty())save(rows+batch.added,base);preview=null}){Text("Confirmer l’import")}},
        dismissButton={AtelierLink(onClick={preview=null}){Text("Annuler")}})}
}
