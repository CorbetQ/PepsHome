package fr.pepshome.app

import android.Manifest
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
                else -> Color(0xff184f41) to Color(0xffa9d7bb)
            }
            val scheme = if (dark) darkColorScheme(
                primary=colors.second, onPrimary=Color(0xff231f28), background=Color(0xff15201d),
                surface=Color(0xff1d2b26), onSurface=Color(0xfffff2e7), surfaceVariant=Color(0xff32463c),
                onSurfaceVariant=Color(0xffccdad1), error=Color(0xffffb3ac), onError=Color(0xff491b29),
                errorContainer=Color(0xff52303b), onErrorContainer=Color(0xffffdcd5), secondaryContainer=Color(0xff563e4b),
                onSecondaryContainer=Color(0xffffe6ce), outline=Color(0xff93a49a), outlineVariant=Color(0xff576b5e)
            ) else lightColorScheme(
                primary=colors.first, onPrimary=Color.White, background=Color(0xfff7f5ef),
                surface=Color(0xfffffefa), onSurface=plum, onBackground=plum,
                surfaceVariant=Color(0xffdfede3), onSurfaceVariant=Color(0xff50635c),
                error=Color(0xff872e41), onError=Color.White, errorContainer=Color(0xffffdcd5),
                onErrorContainer=Color(0xff531e2d), secondaryContainer=Color(0xfff8ceaf), onSecondaryContainer=plum, outline=Color(0xff64776c), outlineVariant=Color(0xffc0cac2)
            )
            SideEffect {
                androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = false
                }
            }
            var comfort by remember { mutableStateOf(prefs.getBoolean("comfort",false)) }
            val density=androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density, density.fontScale * if(comfort) 1.18f else 1f)) {
            AtelierTheme(if(comfort) scheme.copy(outline=scheme.onSurface, outlineVariant=scheme.onSurface) else scheme) {
                Workspace(dao,intent.getStringExtra("home")) {
                    Disclosure("Apparence et lecture") {
                        AtelierCheck("Lecture confort",comfort){comfort=it;prefs.edit().putBoolean("comfort",it).apply()}
                        AppearanceOptions(theme,{theme=it;prefs.edit().putString("theme",it).apply()}, accent,{accent=it;prefs.edit().putString("accent",it).apply()})
                    }
                    Preferences()
                }
            } }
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
    if (login) AtelierDialog(onDismissRequest = { if (!busy) { login = false; password = ""; error = "" } },
        title = { Text("Compte PepsGoal") }, text = { Column {
            if(sso) OidcSignIn({store->account=store;login=false;password="";error=""},{error=it})
            AtelierField(username, { username = it }, singleLine = true, label = { Text("Identifiant") })
            AtelierField(password, { password = it }, singleLine = true, label = { Text("Mot de passe") },
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Password, autoCorrectEnabled = false))
            if (error.isNotBlank()) AtelierNotice(error, error = true)
        } }, confirmButton = { AtelierLink(enabled = !busy && username.isNotBlank() && password.isNotEmpty(), onClick = {
            busy = true
            scope.launch {
                try { account = AccountStore.connect(context,username.trim(),password)
                    login = false; password = ""; error = ""
                } catch (e: Exception) { error = e.localizedMessage ?: "Connexion impossible." }
                finally { busy = false }
            }
        }) { Text("Se connecter") } }, dismissButton = { AtelierLink(enabled = !busy, onClick = {
            login = false; password = ""; error = ""
        }) { Text("Annuler") } })
    if (!login && error.isNotBlank()) AtelierDialog(onDismissRequest = { error = "" }, text = { AtelierNotice(error, error = true) },
        confirmButton = { AtelierLink(onClick = { error = "" }) { Text("Fermer") } })
}

@Composable
private fun HomeScreen(dao: HomeStore, initialId: String?, preferences:@Composable ()->Unit, onAccount: () -> Unit) {
    val homes by remember(dao){dao.homes()}.collectAsState(emptyList())
    val visits by remember(dao){dao.inspections()}.collectAsState(emptyList())
    val housingPrefs = LocalContext.current.getSharedPreferences("housing-selection", 0)
    val selectionKey = when(dao){is AccountStore->dao.accountId; is SharedHousing->dao.account.accountId+"/"+dao.share; else->"local"}
    var selected by rememberSaveable(selectionKey) { mutableStateOf(initialId ?: housingPrefs.getString(selectionKey,null)) }
    LaunchedEffect(selectionKey,selected){selected?.let{housingPrefs.edit().putString(selectionKey,it).apply()}}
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
    var area by rememberSaveable {mutableStateOf("Accueil")}
    var settings by rememberSaveable {mutableStateOf(false)}
    BackHandler(enabled=settings || area!="Accueil"){ if(settings) settings=false else area="Accueil" }
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val wide=maxWidth>=760.dp
    var focus by remember(dao){mutableStateOf<Entry?>(null)}
    val sections=remember{catalog(context)}
    val change:(String)->Unit={focus=null;area=it;settings=false}
    Scaffold(bottomBar={if(!wide) AtelierNavigation(area.takeUnless { settings },false,change)}) { inset ->
        Row(Modifier.fillMaxSize().padding(inset)){
        if(wide) AtelierNavigation(area.takeUnless { settings },true,change)
        CompositionLocalProvider(pageTint provides atelierTint(if(settings) "Plus" else area)) {
            Column(Modifier.fillMaxSize(), horizontalAlignment=Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal=16.dp,vertical=4.dp),
                    verticalAlignment=Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        Row(Modifier.clickable(enabled=home!=null && !settings,role=Role.Button,onClick={menu=true})
                            .heightIn(min=48.dp).padding(horizontal=4.dp),verticalAlignment=Alignment.CenterVertically){
                            Box(Modifier.size(36.dp).background(Color(0xffdfede3),RoundedCornerShape(12.dp)),contentAlignment=Alignment.Center){
                                Icon(painterResource(R.drawable.nav_accueil),null,tint=Color(0xff184f41))
                            }
                            Column(Modifier.weight(1f).padding(horizontal=8.dp)) {
                                Text("PepsHome",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                if(home!=null)Text(home.name,style=MaterialTheme.typography.titleMedium,maxLines=2,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            }
                            if(home!=null && !settings)Text("⌄",Modifier.clearAndSetSemantics {})
                        }
                        AtelierMenu(expanded=menu,onDismissRequest={menu=false}){
                            visible.forEach{item->AtelierOption(text={Text(item.name+if(item.archived)" · Archivé" else "")},onClick={selected=item.id;focus=null;menu=false})}
                            AtelierOption(text={Text("Gérer les logements")},onClick={menu=false;settings=true})
                        }
                    }
                    AtelierLink(onClick={settings=!settings}){Text(if(settings)"Fermer" else "Paramètres")}
                }
                HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
                key(area,settings,home?.id){
                    Column(Modifier.widthIn(max=760.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=20.dp,vertical=16.dp),
                        verticalArrangement=Arrangement.spacedBy(12.dp)) {
            if(settings){
                AtelierTitle("Paramètres")
                HousingSettings(homes,home,{h->showArchived=h.archived;selected=h.id;focus=null},if(dao is SharedHousing)null else {{dialog="add"}})
                preferences()
                if(dao is HomeDao)Disclosure("Sauvegarde et données"){BackupTools(dao,home,homes){h->selected=h.id;showArchived=h.archived}}
                if(BuildConfig.HOME_API.isNotEmpty())Disclosure("Compte et synchronisation"){
                    Text(if(dao is SharedHousing)"Foyer partagé" else if(dao is AccountStore)"Compte PepsGoal" else "Sur cet appareil")
                    AtelierLink(onClick=onAccount){Text(if(dao is SharedHousing)"Revenir à mes logements" else if(dao is AccountStore)"Déconnexion" else "Connexion PepsGoal")}
                    if(dao is AccountStore)AccountSettings(dao)
                }
                return@Column
            }
            if(home==null){
                AtelierTitle(if(homes.isEmpty())"Votre premier logement" else "Mes logements")
                if(homes.isEmpty())Text("Créez son dossier pour y réunir vos pièces, vos compteurs et vos rendez-vous.")
                if(dao !is SharedHousing)AtelierButton(onClick={dialog="add"}){Text("Ajouter un logement")}
                if(homes.any{it.archived})AtelierLink(onClick={showArchived=true}){Text("Afficher les logements archivés")}
            }
            if (home != null) {
                if(area!="Accueil"){
                    AtelierTitle(if(area=="Plus")"Dossiers" else area)
                    key(home.id,area){RecordsUi(dao,home,area,focus)}
                    return@Column
                }
                Text(LocalDate.now(ZoneId.of(home.zone)).format(DateTimeFormatter.ofPattern("EEEE d MMMM",Locale.FRENCH))
                    .replaceFirstChar{it.titlecase(Locale.FRENCH)},style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurfaceVariant)
                AtelierTitle("Aujourd’hui")
                HomeDesk(dao,home,visible,visits,if(readOnly)null else {{visitId="";dialog="visit"}}){target->
                    selected=target.home.id
                    if(target.visit!=null){visitId=target.visit.id;dialog=if(readOnly)"viewVisit" else "visit"}
                    else if(target.entry==null){dialog=if(readOnly)"viewHome" else "edit"}
                    else {focus=target.entry;area=sections.first{it.key==target.entry.kind}.area}
                }
                AtelierShortcuts(change)
                Disclosure("Contrat et états des lieux") {
                AtelierPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Fin de contrat", style = MaterialTheme.typography.titleMedium)
                        Text(home.contractEnd?.let { LocalDate.parse(it).format(frenchDay) } ?: "Date à définir")
                        if(!readOnly) AtelierLink(onClick = { dialog = "edit" }) { Text("Modifier le logement") }
                    }
                }
                Text("États des lieux de sortie", style = MaterialTheme.typography.headlineSmall)
                Text("Horaires du logement · " + home.zone, style = MaterialTheme.typography.bodySmall)
                val entries = visits.filter { it.homeId == home.id }
                if (entries.isEmpty()) AtelierNotice("Aucun rendez-vous prévu.")
                entries.forEach { item ->
                    AtelierPanel(onClick = { visitId = item.id; dialog = if(readOnly)"viewVisit" else "visit" }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(Instant.ofEpochMilli(item.at).atZone(ZoneId.of(home.zone)).format(frenchTime),
                                style = MaterialTheme.typography.titleMedium)
                            if (item.note.isNotBlank()) Text(item.note)
                            if (item.reminder) Text("Rappel activé", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                if(!readOnly) AtelierButton(onClick = { visitId = ""; dialog = "visit" }) { Text("Planifier un rendez-vous") }
                }
                Disclosure("Dossier du logement", initiallyOpen=focus?.kind in setOf("profile","room")){
                    RecordsUi(dao,home,"Accueil",focus)
                    if(dao is AccountStore) HouseholdControls(dao,home)
                }
            }
        }
    }
    } } } } }
    val close = { dialog = "" }
    if (problem.isNotBlank()) AtelierDialog(onDismissRequest = { problem = "" }, text = { AtelierNotice(problem, error = true) },
        confirmButton = { AtelierLink(onClick = { problem = "" }) { Text("Fermer") } })
    when (dialog) {
        "add", "edit" -> HomeEditor(if (dialog == "edit") home else null, dao !is SharedHousing, close, onSave = {
            perform { dao.save(it); selected = it.id; close() }
        }, onDelete = { dialog = "deleteHome" })
        "viewVisit", "viewHome" -> if(home!=null) AtelierDialog(onDismissRequest=close,
            title={Text(if(dialog=="viewVisit")"État des lieux de sortie" else "Fin de contrat")},
            text={Column{Text(home.name);if(dialog=="viewVisit" && visit!=null){Text(Instant.ofEpochMilli(visit.at).atZone(ZoneId.of(home.zone)).format(frenchTime));Text(visit.note)}
                else Text(home.contractEnd?.let{LocalDate.parse(it).format(frenchDay)}?:"Date à définir")}},
            confirmButton={AtelierLink(onClick=close){Text("Fermer")}})
        "visit" -> if (home != null) VisitEditor(home, visit, dao is HomeDao, close, onSave = {
            perform { dao.save(it); if (dao is HomeDao) Reminder.schedule(context, it); close() }
        }, onDelete = { dialog = "deleteVisit" })
        "deleteHome", "deleteVisit" -> AtelierDialog(onDismissRequest = close,
            title = { Text(if (dialog == "deleteHome") "Supprimer ce logement et ses rendez-vous ?" else "Supprimer ce rendez-vous ?") },
            confirmButton = { AtelierDanger(onClick = {
                perform {
                    if (dialog == "deleteHome" && home != null) dao.remove(home)
                    else if (visit != null) dao.remove(visit)
                    close()
                }
            }) { Text("Supprimer") } }, dismissButton = { AtelierLink(onClick = close) { Text("Annuler") } })
    }
}

@Composable
private fun HomeEditor(home: Home?, canDelete:Boolean, close: () -> Unit, onSave: (Home) -> Unit, onDelete: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(home?.name.orEmpty()) }
    var end by rememberSaveable { mutableStateOf(home?.contractEnd.orEmpty()) }
    var zone by rememberSaveable { mutableStateOf(home?.zone ?: "Europe/Paris") }
    var archived by rememberSaveable { mutableStateOf(home?.archived ?: false) }
    val valid = zone in ZoneId.getAvailableZoneIds()
    AtelierDialog(onDismissRequest = close, title = { Text(if (home == null) "Nouveau logement" else "Modifier le logement") },
        text = { Column(Modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AtelierField(name, { name = it.take(100) }, label = { Text("Nom du logement") }, singleLine = true)
            DateField("Fin de contrat", end) { end = it }
            if (end.isNotEmpty()) AtelierLink(onClick = { end = "" }) { Text("Retirer la date de fin") }
            AtelierField(zone, { zone = it }, label = { Text("Fuseau horaire") }, singleLine = true, isError = !valid)
            if (home != null && canDelete) Disclosure("Gestion du logement") { AtelierCheck("Logement archivé", archived) { archived = it }; AtelierDanger(onClick = onDelete) { Text("Supprimer le logement") } }
        } },
        confirmButton = { AtelierLink(enabled = name.isNotBlank() && valid, onClick = {
            onSave((home ?: Home(name = name.trim())).copy(name = name.trim(), contractEnd = end.ifEmpty { null }, zone = zone, archived = archived))
        }) { Text("Enregistrer") } }, dismissButton = { AtelierLink(onClick = close) { Text("Annuler") } })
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
    AtelierDialog(onDismissRequest = close, title = { Text("État des lieux de sortie") },
        text = { Column(Modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(home.name)
            DateField("Date", date) { date = it }
            AtelierTime("Heure", LocalTime.parse(time)) { time = it.toString() }
            if (instant == null && date.isNotEmpty()) Text("Heure inexistante dans ce fuseau.")
            AtelierField(note, { note = it.take(1000) }, label = { Text("Notes du rendez-vous") })
            if (localReminders) AtelierCheck("Me rappeler une heure avant", reminder) {
                    if (it && Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(
                        Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else { reminder = it; denied = false }

            }
            if (denied) Text("Autorisez les notifications dans les réglages pour activer le rappel.")
            if (visit != null) AtelierDanger(onClick = onDelete) { Text("Supprimer le rendez-vous") }
        } },
        confirmButton = { AtelierLink(enabled = instant != null, onClick = {
            instant?.let {
                onSave((visit ?: Inspection(homeId = home.id, at = it.toEpochMilli(), note = "", reminder = false))
                    .copy(at = it.toEpochMilli(), note = note.trim(), reminder = reminder))
            }
        }) { Text("Enregistrer") } }, dismissButton = { AtelierLink(onClick = close) { Text("Annuler") } })
}
