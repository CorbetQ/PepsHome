package fr.pepshome.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
fun GoalLink(account:AccountStore,home:Home,task:Entry){
    var showing by remember{mutableStateOf(false)}
    var choices by remember{mutableStateOf(emptyList<Pair<String,String>>())}
    var message by remember{mutableStateOf("")};val scope=rememberCoroutineScope()
    val path="/v1/home/properties/"+home.id+"/task-links/"+task.id
    AtelierLink(onClick={scope.launch{try{
        val goals=account.service("/v1/home/goals").getJSONArray("items")
        choices=(0 until goals.length()).map{val g=goals.getJSONObject(it);g.getString("id") to g.getString("title")}
        val current=account.service(path).optString("goalId")
        message=choices.find{it.first==current}?.let{"Objectif lié · "+it.second}?:"Aucun objectif lié.";showing=true
    }catch(e:Exception){message=e.localizedMessage.orEmpty()}}}){Text("Lien avec un objectif Goal")}
    if(showing)AtelierDialog(onDismissRequest={showing=false},title={Text("Partager les réalisations avec Goal")},text={Column(Modifier){
        AtelierNotice(message);Text("L’objectif privé choisi recevra les dates des réalisations de cette tâche, y compris les corrections.")
        for((id,title) in choices)AtelierOutline(onClick={scope.launch{try{account.service(path,"PUT",JSONObject().put("goalId",id));showing=false;message="Objectif lié."}catch(e:Exception){message=e.localizedMessage.orEmpty()}}}){Text("Autoriser · "+title)}
        if(choices.isEmpty())Text("Aucune routine privée disponible.")
    }},confirmButton={AtelierLink(onClick={showing=false}){Text("Fermer")}},
        dismissButton={AtelierLink(onClick={scope.launch{try{account.service(path,"PUT",JSONObject().put("goalId",JSONObject.NULL));showing=false;message="Partage révoqué."}catch(e:Exception){message=e.localizedMessage.orEmpty()}}}){Text("Révoquer")}})
    if(!showing && message.isNotBlank())AtelierNotice(message)
}

@Composable
fun Connections(account:AccountStore,home:Home){
    val scope=rememberCoroutineScope();val path="/v1/home/properties/"+home.id+"/connections"
    var config by remember{mutableStateOf<JSONObject?>(null)};var sensors by remember{mutableStateOf(false)}
    var vacation by remember{mutableStateOf(false)};var weather by remember{mutableStateOf(false)}
    var lat by remember{mutableStateOf("")};var lon by remember{mutableStateOf("")};var info by remember{mutableStateOf("")}
    fun run(block:suspend()->Unit){scope.launch{try{block()}catch(e:Exception){info=e.localizedMessage.orEmpty()}}}
    AtelierOutline(onClick={run{
        val c=account.service(path);val opts=c.getJSONObject("options")
        sensors=opts.getBoolean("sensors");vacation=opts.getBoolean("vacation");val w=opts.optJSONObject("weather");weather=w!=null
        lat=w?.getDouble("lat")?.toString().orEmpty();lon=w?.getDouble("lon")?.toString().orEmpty();info="";config=c
    }}){Text("Météo et capteurs")}
    config?.let{c->AtelierDialog(onDismissRequest={config=null},title={Text("Météo et capteurs")},text={Column(Modifier,verticalArrangement=Arrangement.spacedBy(8.dp)){
        if(c.getBoolean("available"))AtelierCheck("Autoriser la lecture Home Assistant", sensors) { sensors = it }else Text("Home Assistant indisponible pour ce logement.")
        AtelierCheck("Mode vacances", vacation) { vacation = it }
        AtelierCheck("Autoriser Open-Meteo avec une position arrondie", weather) { weather = it }
        if(weather){
            AtelierField(lat,{lat=it},label={Text("Latitude approximative")});AtelierField(lon,{lon=it},label={Text("Longitude approximative")})
        }
        val persisted=c.getJSONObject("options")
        if(persisted.getBoolean("sensors")||!persisted.isNull("weather"))AtelierLink(onClick={run{
            val response=account.service(path+"/read","POST",JSONObject());val data=response.optJSONObject("weather")
            val readings=response.getJSONObject("sample").optJSONArray("readings")
            info=buildString{if(data!=null)append("Open-Meteo · "+data.optString("temp")+" °C\n")
                if(readings!=null)for(i in 0 until readings.length()){val r=readings.getJSONObject(i);append(r.getString("name")+" · "+r.optString("value")+" "+r.getString("unit")+"\n")}}
        }}){Text("Lire les conditions actuelles")}
        if(info.isNotBlank())AtelierNotice(info)
    }},confirmButton={AtelierLink(onClick={run{
        val w=if(weather)JSONObject().put("lat",lat.replace(',','.').toDouble()).put("lon",lon.replace(',','.').toDouble()) else JSONObject.NULL
        account.service(path,"PUT",JSONObject().put("sensors",sensors).put("vacation",vacation).put("weather",w));config=null;info="Préférences enregistrées."
    }}){Text("Enregistrer")}},dismissButton={AtelierLink(onClick={config=null}){Text("Fermer")}})}
    if(config==null && info.isNotBlank())AtelierNotice(info)
}
