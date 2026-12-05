package fr.pepshome.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun Preferences(theme: String, setTheme: (String)->Unit, accent: String, setAccent: (String)->Unit) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var release by remember { mutableStateOf<Delivery?>(null) }
    var apk by remember { mutableStateOf<File?>(null) }
    var status by remember { mutableStateOf("") }
    Text("Paramètres",style=MaterialTheme.typography.headlineMedium,modifier=Modifier.semantics { heading() })
    val prefs=remember{context.getSharedPreferences("appearance",android.content.Context.MODE_PRIVATE)}
    var quietStart by remember{mutableIntStateOf(prefs.getInt("quietStart",21))}
    var quietEnd by remember{mutableIntStateOf(prefs.getInt("quietEnd",8))}
    val notifications=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->status=if(granted)"Notifications autorisées." else "Notifications désactivées dans les réglages Android."}
    PreferenceOptions("Apparence",listOf("Système","Clair","Sombre"),theme,setTheme)
    PreferenceOptions("Couleur d’accent",listOf("Lagune","Terre cuite","Encre"),accent,setAccent)
    OutlinedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp)){
        Text("Rappels d’entretien",style=MaterialTheme.typography.titleMedium)
        if(android.os.Build.VERSION.SDK_INT>=33)TextButton(onClick={notifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)}){Text("Autoriser les notifications")}
        listOf(true,false).forEach{start->
            val value=if(start)quietStart else quietEnd
            TextButton(onClick={android.app.TimePickerDialog(context,{_,h,_->
                if(start)quietStart=h else quietEnd=h
                prefs.edit().putInt(if(start)"quietStart" else "quietEnd",h).apply()
            },value,0,true).show()}){Text((if(start)"Début du silence · " else "Fin du silence · ")+value+" h")}
        }
    }}
    OutlinedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("Mises à jour",style=MaterialTheme.typography.titleLarge)
        Text("Version installée · "+BuildConfig.VERSION_NAME)
        Button(enabled=!checking,onClick={
            checking=true; release=null; apk=null; status="Recherche en cours…"
            scope.launch {
                try { val next=checkRelease(); release=next?.takeIf { it.code>BuildConfig.VERSION_CODE }
                    status=when { next==null -> "Aucune version publiée pour ce canal."
                        release!=null -> "Version disponible · "+next.version
                        else -> "Vous utilisez la dernière version." }
                } catch(e:Exception) { status=e.localizedMessage ?: "Connexion impossible." }
                finally { checking=false }
            }
        }) { Text("Rechercher une mise à jour") }
        if(status.isNotBlank()) Text(status,modifier=Modifier.semantics { liveRegion=LiveRegionMode.Polite })
        release?.let { available ->
            if(apk==null) OutlinedButton(enabled=!checking,onClick={
                checking=true; status="Téléchargement et vérification de l’APK…"
                scope.launch { try { apk=downloadRelease(context,available); status="APK vérifié et prêt à installer." }
                    catch(e:Exception){status=e.localizedMessage ?: "Téléchargement interrompu."}
                    finally {checking=false} }
            }) {Text("Télécharger la version "+available.version)}
        }
        apk?.let { file -> Button(onClick={
            try { if(context.packageManager.canRequestPackageInstalls()) installer(context,file)
                else {
                    status="Autorisez PepsHome comme source puis revenez ici pour installer."
                    context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+context.packageName)))
                }
            } catch(e:Exception){status="Impossible d’ouvrir l’installateur."}
        }) {Text("Installer la mise à jour")} }
    } }
}
@Composable
private fun PreferenceOptions(label:String,values:List<String>,selected:String,choose:(String)->Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
        Text(label,style=MaterialTheme.typography.titleMedium)
        values.forEach { v -> Row(Modifier.fillMaxWidth().heightIn(min=48.dp)
            .selectable(selected==v,role=Role.RadioButton,onClick={choose(v)}),verticalAlignment=Alignment.CenterVertically) {
            RadioButton(selected==v,onClick=null); Spacer(Modifier.width(10.dp)); Text(v)
        } }
    } }
}

@Composable
fun AccountSettings(store:AccountStore){
    val scope=rememberCoroutineScope()
    var consent by remember{mutableStateOf<Boolean?>(null)}
    var message by remember{mutableStateOf("")}
    val pending by remember(store){store.syncState()}.collectAsState(emptyList())
    var discard by remember{mutableStateOf<CachedRow?>(null)}
    LaunchedEffect(store){try{consent=store.summaryConsent()}catch(e:Exception){message=e.localizedMessage.orEmpty()}}
    Text("Compte et synchronisation",style=MaterialTheme.typography.titleLarge)
    Text(if(pending.isEmpty())"Modifications synchronisées" else pending.size.toString()+" modifications en attente")
    OutlinedButton(onClick={scope.launch{try{store.flush();store.reload();message="Actualisation terminée."}catch(e:Exception){message=e.localizedMessage.orEmpty()}}}){Text("Synchroniser maintenant")}
    pending.filter{it.conflict}.forEach {row->TextButton(onClick={discard=row}){Text("Résoudre le conflit · "+row.kind+" "+row.id.take(8))} }
    discard?.let{row->AlertDialog(onDismissRequest={discard=null},title={Text("Reprendre la version du serveur ?")},text={Text("Les modifications locales de cette fiche seront abandonnées.")},
        confirmButton={TextButton(onClick={scope.launch{try{store.discardConflict(row);discard=null}catch(e:Exception){message=e.localizedMessage.orEmpty()}}}){Text("Reprendre la version serveur")}},
        dismissButton={TextButton(onClick={discard=null}){Text("Conserver mes modifications")}})}
    consent?.let{allow->OutlinedButton(onClick={scope.launch{try{store.consent(!allow);consent=!allow}catch(e:Exception){message=e.localizedMessage.orEmpty()}}}){
        Text(if(allow)"Révoquer le résumé Peps Suite" else "Partager le résumé avec Peps Suite")}}
    if(consent==true) TextButton(onClick={scope.launch{try{val s=store.summary();message=if(s==null)"Résumé indisponible." else s.getInt("tasksDue").toString()+" tâches dues · "+s.getInt("warrantiesNear")+" garanties proches"}catch(e:Exception){message=e.localizedMessage.orEmpty()}}}){Text("Consulter le résumé")}
    if(message.isNotEmpty())Text(message,modifier=Modifier.semantics{liveRegion=LiveRegionMode.Polite})
}
