package fr.pepshome.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun SharedInvitations(account:AccountStore,open:(SharedHousing)->Unit){
    val scope=rememberCoroutineScope()
    var shares by remember { mutableStateOf<JSONArray?>(null) }
    var info by remember {mutableStateOf("")}
    suspend fun refresh(){shares=account.service("/v1/home/shares").getJSONArray("items")}
    AtelierLink(onClick={scope.launch{try{refresh()}catch(e:Exception){info=e.localizedMessage.orEmpty()}}}){Text("Invitations et logements partagés")}
    shares?.let{arr->
        if(arr.length()==0) Text("Aucun partage reçu.")
        for(i in 0 until arr.length()){
            val v=arr.getJSONObject(i);val label=v.getString("name");val accepted=v.getBoolean("accepted");val share=v.getString("share")
            AtelierOutline(onClick={scope.launch{try{
                if(!accepted)account.service("/v1/home/shares/"+share+"/accept","POST",JSONObject())
                val shared=SharedHousing(account,v.getString("id"),share,v.getString("role"));shared.reload();open(shared)
            }catch(e:Exception){info=e.localizedMessage.orEmpty()}}}){Text((if(accepted)"Ouvrir · " else "Accepter · ")+label)}
        }
    }
    if(info.isNotBlank())AtelierNotice(info)
}
@Composable
fun HouseholdControls(account:AccountStore,home:Home){
    val scope=rememberCoroutineScope()
    var showing by remember {mutableStateOf(false)}
    var members by remember {mutableStateOf(JSONArray())}
    var username by remember {mutableStateOf("")};var editor by remember {mutableStateOf(false)}
    var error by remember {mutableStateOf("")}
    val path="/v1/home/properties/"+home.id+"/members"
    suspend fun list(){members=account.service(path).getJSONArray("items")}
    fun perform(f:suspend()->Unit){scope.launch{try{f();error=""}catch(e:Exception){error=e.localizedMessage.orEmpty()}}}
    AtelierLink(onClick={showing=true;perform{list()}}){Text("Gérer le partage du foyer")}
    if(showing)AtelierDialog(onDismissRequest={showing=false},title={Text("Partage du foyer")},text={Column(Modifier){
        for(i in 0 until members.length()){
            val m=members.getJSONObject(i)
            Text(m.getString("username")+" · "+(if(m.getString("role")=="editor")"Édition" else "Lecture"))
            AtelierLink(onClick={perform{account.service("/v1/home/shares/"+m.getString("id"),"DELETE");list()}}){Text("Révoquer l’accès")}
        }
        AtelierField(username,{username=it},label={Text("Identifiant PepsGoal")})
        AtelierCheck("Autoriser les modifications", editor) { editor = it }
        if(error.isNotEmpty())AtelierNotice(error, error = true)
    }},confirmButton={AtelierLink(enabled=username.isNotBlank(),onClick={perform{account.service(path,"POST",JSONObject().put("username",username.trim()).put("role",if(editor)"editor" else "reader"));username="";list()}}){Text("Inviter")}},
        dismissButton={AtelierLink(onClick={showing=false}){Text("Fermer")}})
}
