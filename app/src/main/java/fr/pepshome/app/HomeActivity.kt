package fr.pepshome.app

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.activity.compose.BackHandler
import kotlinx.coroutines.launch
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

private val frenchDay = DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.FRENCH)
private val frenchTime = DateTimeFormatter.ofPattern("d MMM uuuu · HH:mm", Locale.FRENCH)

class HomeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val dao = HomeDb.get(this)
        setContent {
            val prefs=remember { getSharedPreferences("appearance",MODE_PRIVATE) }
            var theme by remember { mutableStateOf(prefs.getString("theme","Système") ?: "Système") }
            var accent by remember { mutableStateOf(prefs.getString("accent","Lagune") ?: "Lagune") }
            val dark=theme=="Sombre" || (theme=="Système" && isSystemInDarkTheme())
            val colors=when(accent) {
                "Terre cuite" -> Color(0xff963F29) to Color(0xffffb49d)
                "Encre" -> Color(0xff374D86) to Color(0xffb6c6ff)
                else -> Color(0xff00685c) to Color(0xff83dbc5)
            }
            val scheme=if(dark) darkColorScheme(primary=colors.second,background=Color(0xff101e1c),surface=Color(0xff152421),
                surfaceVariant=Color(0xff293a35),onSurface=Color(0xffeef4ed),onPrimary=Color(0xff15241f))
                else lightColorScheme(primary=colors.first,onPrimary=Color.White,background=Color(0xfff7f6f0),
                    surface=Color(0xfffcfbf6),surfaceVariant=Color(0xffe6eee6),onSurface=Color(0xff162e28),
                    secondaryContainer=Color(0xffd5ecdf),onSecondaryContainer=Color(0xff143d31))
            MaterialTheme(colorScheme=scheme) {
                Workspace(dao,intent.getStringExtra("home")) {
                    Preferences(theme,{theme=it;prefs.edit().putString("theme",it).apply()},
                        accent,{accent=it;prefs.edit().putString("accent",it).apply()})
                }
            }
        }
    }
}

@Composable
private fun Workspace(local: HomeDao, initialId: String?, preferences:@Composable ()->Unit) {
    var account by remember { mutableStateOf<AccountStore?>(null) }
    var shared by remember{mutableStateOf<SharedHousing?>(null)}
    var sso by remember {mutableStateOf(false)}
    var login by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context=LocalContext.current
    LaunchedEffect(Unit){
        if(BuildConfig.HOME_API.isNotEmpty())try{account=AccountStore.restore(context);account?.let{HomeSync.enqueue(context,it.accountId)}}catch(e:Exception){error="Session indisponible. Reconnectez-vous."}
    }
    key(account,shared) {
        HomeScreen(shared ?: account ?: local, initialId, {preferences();account?.let{SharedInvitations(it){s->shared=s}}}, onAccount = {
            if(shared!=null){shared=null}
            else if (account == null) scope.launch {
                try{val caps=AccountStore.capabilities();if(caps.optInt("schemaVersion")==1){sso=caps.optBoolean("sso");login=true;error=""}else error="Le service PepsHome n’est pas encore activé sur cette plateforme."}
                catch(e:Exception){error="Plateforme indisponible. Le mode local reste accessible."}
            }
            else scope.launch {
                try { account?.logout(); account = null } catch (e: Exception) { error = e.localizedMessage.orEmpty() }
            }
        })
    }
    if (login) AlertDialog(onDismissRequest = { if (!busy) { login = false; password = ""; error = "" } },
        title = { Text("Compte PepsGoal") }, text = { Column {
            if(sso) OidcSignIn({store->account=store;login=false;password="";error=""},{error=it})
            OutlinedTextField(username, { username = it }, singleLine = true, label = { Text("Identifiant") })
            OutlinedTextField(password, { password = it }, singleLine = true, label = { Text("Mot de passe") },
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
            if (error.isNotBlank()) Text(error)
        } }, confirmButton = { TextButton(enabled = !busy && username.isNotBlank() && password.isNotEmpty(), onClick = {
            busy = true
            scope.launch {
                try { account = AccountStore.connect(context,username.trim(),password)
                    login = false; password = ""; error = ""
                } catch (e: Exception) { error = e.localizedMessage ?: "Connexion impossible." }
                finally { busy = false }
            }
        }) { Text("Se connecter") } }, dismissButton = { TextButton(enabled = !busy, onClick = {
            login = false; password = ""; error = ""
        }) { Text("Annuler") } })
    if (!login && error.isNotBlank()) AlertDialog(onDismissRequest = { error = "" }, text = { Text(error) },
        confirmButton = { TextButton(onClick = { error = "" }) { Text("Fermer") } })
}

@Composable
private fun HomeScreen(dao: HomeStore, initialId: String?, preferences:@Composable ()->Unit, onAccount: () -> Unit) {
    val homes by remember(dao){dao.homes()}.collectAsState(emptyList())
    val visits by remember(dao){dao.inspections()}.collectAsState(emptyList())
    var selected by rememberSaveable { mutableStateOf(initialId) }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    val visible = homes.filter { showArchived || !it.archived || dao is SharedHousing }
    val home = visible.find { it.id == selected } ?: visible.firstOrNull()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val readOnly=dao is SharedHousing && dao.role=="reader"
    var dialog by rememberSaveable { mutableStateOf("") }
    var visitId by rememberSaveable { mutableStateOf("") }
    val visit = visits.find { it.id == visitId }
    var menu by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    fun perform(block: suspend () -> Unit) {
        if (saving) return
        saving = true
        scope.launch {
            try { block() } catch (e: Exception) { problem = e.localizedMessage ?: "Enregistrement impossible." }
            finally { saving = false }
        }
    }
    val destinations=listOf("Accueil","Énergie","Inventaire","Entretien","Plus")
    val icons=listOf(R.drawable.nav_accueil,R.drawable.nav_energie,R.drawable.nav_inventaire,R.drawable.nav_entretien,R.drawable.nav_plus)
    var area by rememberSaveable {mutableStateOf("Accueil")}
    var settings by rememberSaveable {mutableStateOf(false)}
    BackHandler(enabled=settings || area!="Accueil"){ if(settings) settings=false else area="Accueil" }
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val wide=maxWidth>=760.dp
    val change:(String)->Unit={area=it;settings=false}
    Scaffold(bottomBar={if(!wide) NavigationBar {destinations.forEachIndexed{i,d->
        NavigationBarItem(selected=area==d,onClick={change(d)},icon={Icon(painterResource(icons[i]),null)},label={Text(d)})
    }}}) { inset ->
        Row(Modifier.fillMaxSize().padding(inset)){
        if(wide) NavigationRail{destinations.forEachIndexed{i,d->
            NavigationRailItem(selected=area==d,onClick={change(d)},icon={Icon(painterResource(icons[i]),null)},label={Text(d)})
        }}
        key(area,settings){Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Icon(painterResource(R.drawable.nav_accueil),null,tint=MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp));Text("PepsHome",style=MaterialTheme.typography.titleLarge)
                }
                TextButton(onClick={settings=!settings}){Text(if(settings) "Fermer" else "Paramètres")}
            }
            if(settings){ preferences();if(dao is AccountStore) AccountSettings(dao);return@Column }
            if(area=="Accueil") Surface(color=Color(0xff164b41),contentColor=Color.White,shape=RoundedCornerShape(24.dp)){
                Column(Modifier.fillMaxWidth().padding(20.dp)){
                    Text("Mes logements",style=MaterialTheme.typography.headlineLarge,modifier=Modifier.semantics{heading()})
                    Image(painterResource(R.drawable.maison),null,modifier=Modifier.fillMaxWidth().height(100.dp))
                }
            }
            if (area=="Accueil" && BuildConfig.HOME_API.isNotEmpty()) {
                TextButton(onClick = onAccount) { Text(if(dao is SharedHousing) "Revenir à mes logements" else if (dao is AccountStore) "Déconnexion" else "Connexion PepsGoal") }
                if (dao is AccountStore) TextButton(onClick = { perform { dao.reload() } }) { Text("Actualiser") }
            }
            Text(if(dao is SharedHousing)"Foyer partagé" else if (dao is AccountStore) "Compte PepsGoal" else "Sur cet appareil", style = MaterialTheme.typography.labelMedium)
            if(dao !is SharedHousing && homes.any { it.archived }) TextButton(onClick={showArchived=!showArchived}) {Text(if(showArchived) "Masquer les logements archivés" else "Afficher les logements archivés")}
            if (homes.isEmpty()) Text("Ajoutez votre premier logement pour organiser votre déménagement.")
            if(dao !is SharedHousing) OutlinedButton(onClick = { dialog = "add" }) { Text("Ajouter un logement") }
            if (home != null) {
                Box {
                    Button(onClick = { menu = true }) { Text(home.name + " ▾") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        visible.forEach { item -> DropdownMenuItem(text = { Text(item.name + if(item.archived) " · Archivé" else "") },
                            onClick = { selected = item.id; menu = false }) }
                    }
                }
                if(area!="Accueil"){
                    key(home.id,area){RecordsUi(dao,home,area)}
                    return@Column
                }
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Fin de contrat", style = MaterialTheme.typography.titleMedium)
                        Text(home.contractEnd?.let { LocalDate.parse(it).format(frenchDay) } ?: "Date à définir")
                        if(!readOnly) TextButton(onClick = { dialog = "edit" }) { Text("Modifier le logement") }
                    }
                }
                Text("États des lieux de sortie", style = MaterialTheme.typography.headlineSmall)
                Text("Horaires du logement · " + home.zone, style = MaterialTheme.typography.bodySmall)
                val entries = visits.filter { it.homeId == home.id }
                if (entries.isEmpty()) Text("Aucun rendez-vous prévu.")
                entries.forEach { item ->
                    OutlinedCard(enabled=!readOnly,onClick = { visitId = item.id; dialog = "visit" }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(Instant.ofEpochMilli(item.at).atZone(ZoneId.of(home.zone)).format(frenchTime),
                                style = MaterialTheme.typography.titleMedium)
                            if (item.note.isNotBlank()) Text(item.note)
                            if (item.reminder) Text("Rappel activé", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                if(!readOnly) Button(onClick = { visitId = ""; dialog = "visit" }) { Text("Planifier un rendez-vous") }
                if(dao is AccountStore) HouseholdControls(dao,home)
                key(home.id){RecordsUi(dao,home,"Accueil")}
            }
        }
    }
    } } }
    val close = { dialog = "" }
    if (problem.isNotBlank()) AlertDialog(onDismissRequest = { problem = "" }, text = { Text(problem) },
        confirmButton = { TextButton(onClick = { problem = "" }) { Text("Fermer") } })
    when (dialog) {
        "add", "edit" -> HomeEditor(if (dialog == "edit") home else null, dao !is SharedHousing, close, onSave = {
            perform { dao.save(it); selected = it.id; close() }
        }, onDelete = { dialog = "deleteHome" })
        "visit" -> if (home != null) VisitEditor(home, visit, dao is HomeDao, close, onSave = {
            perform { dao.save(it); if (dao is HomeDao) Reminder.schedule(context, it); close() }
        }, onDelete = { dialog = "deleteVisit" })
        "deleteHome", "deleteVisit" -> AlertDialog(onDismissRequest = close,
            title = { Text(if (dialog == "deleteHome") "Supprimer ce logement et ses rendez-vous ?" else "Supprimer ce rendez-vous ?") },
            confirmButton = { TextButton(onClick = {
                perform {
                    if (dialog == "deleteHome" && home != null) dao.remove(home)
                    else if (visit != null) dao.remove(visit)
                    close()
                }
            }) { Text("Supprimer") } }, dismissButton = { TextButton(onClick = close) { Text("Annuler") } })
    }
}

@Composable
internal fun DateField(label: String, date: String, onChange: (String) -> Unit) {
    val context = LocalContext.current
    OutlinedButton(onClick = {
        val d = date.takeIf { it.isNotEmpty() }?.let(LocalDate::parse) ?: LocalDate.now()
        DatePickerDialog(context, { _, y, m, day -> onChange(LocalDate.of(y, m + 1, day).toString()) },
            d.year, d.monthValue - 1, d.dayOfMonth).show()
    }) { Text(label + " · " + (date.takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it).format(frenchDay) } ?: "Choisir")) }
}

@Composable
private fun HomeEditor(home: Home?, canDelete:Boolean, close: () -> Unit, onSave: (Home) -> Unit, onDelete: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(home?.name.orEmpty()) }
    var end by rememberSaveable { mutableStateOf(home?.contractEnd.orEmpty()) }
    var zone by rememberSaveable { mutableStateOf(home?.zone ?: "Europe/Paris") }
    var archived by rememberSaveable { mutableStateOf(home?.archived ?: false) }
    val valid = zone in ZoneId.getAvailableZoneIds()
    AlertDialog(onDismissRequest = close, title = { Text(if (home == null) "Nouveau logement" else "Modifier le logement") },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it.take(100) }, label = { Text("Nom du logement") }, singleLine = true)
            DateField("Fin de contrat", end) { end = it }
            if (end.isNotEmpty()) TextButton(onClick = { end = "" }) { Text("Retirer la date de fin") }
            OutlinedTextField(zone, { zone = it }, label = { Text("Fuseau horaire") }, singleLine = true, isError = !valid)
            if (home != null && canDelete) FilterChip(selected=archived,onClick={archived=!archived},label={Text("Logement archivé")})
            if (home != null && canDelete) TextButton(onClick = onDelete) { Text("Supprimer le logement") }
        } },
        confirmButton = { TextButton(enabled = name.isNotBlank() && valid, onClick = {
            onSave((home ?: Home(name = name.trim())).copy(name = name.trim(), contractEnd = end.ifEmpty { null }, zone = zone, archived = archived))
        }) { Text("Enregistrer") } }, dismissButton = { TextButton(onClick = close) { Text("Annuler") } })
}

@Composable
private fun VisitEditor(home: Home, visit: Inspection?, localReminders: Boolean, close: () -> Unit, onSave: (Inspection) -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    val zone = ZoneId.of(home.zone)
    val existing = visit?.let { Instant.ofEpochMilli(it.at).atZone(zone) }
    var date by rememberSaveable { mutableStateOf(existing?.toLocalDate()?.toString().orEmpty()) }
    var time by rememberSaveable { mutableStateOf(existing?.toLocalTime()?.toString() ?: "09:00") }
    var note by rememberSaveable { mutableStateOf(visit?.note.orEmpty()) }
    var reminder by rememberSaveable { mutableStateOf(visit?.reminder ?: false) }
    var denied by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        reminder = granted
        denied = !granted
    }
    val instant = runCatching { inspectionInstant(LocalDate.parse(date), LocalTime.parse(time), zone) }.getOrNull()
    AlertDialog(onDismissRequest = close, title = { Text("État des lieux de sortie") },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(home.name)
            DateField("Date", date) { date = it }
            OutlinedButton(onClick = {
                val t = LocalTime.parse(time)
                TimePickerDialog(context, { _, h, m -> time = LocalTime.of(h, m).toString() }, t.hour, t.minute, true).show()
            }) { Text("Heure · " + time) }
            if (instant == null && date.isNotEmpty()) Text("Heure inexistante dans ce fuseau.")
            OutlinedTextField(note, { note = it.take(1000) }, label = { Text("Notes du rendez-vous") })
            if (localReminders) Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Checkbox(checked = reminder, onCheckedChange = {
                    if (it && Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(
                        Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else { reminder = it; denied = false }
                })
                Text("Me rappeler une heure avant")
            }
            if (denied) Text("Autorisez les notifications dans les réglages pour activer le rappel.")
            if (visit != null) TextButton(onClick = onDelete) { Text("Supprimer le rendez-vous") }
        } },
        confirmButton = { TextButton(enabled = instant != null, onClick = {
            instant?.let {
                onSave((visit ?: Inspection(homeId = home.id, at = it.toEpochMilli(), note = "", reminder = false))
                    .copy(at = it.toEpochMilli(), note = note.trim(), reminder = reminder))
            }
        }) { Text("Enregistrer") } }, dismissButton = { TextButton(onClick = close) { Text("Annuler") } })
}
