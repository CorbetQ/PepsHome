package fr.pepshome.app

import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

// Les données du compte utilisent un cache distinct de la base invitée.
class ApiFailure(val status:Int,message:String):Exception(message)

class AccountStore private constructor(private val context:android.content.Context) : HomeStore {
    private val db=AccountDatabase.get(context)
    private val cache=db.cache()
    private val vault=SessionVault(context)
    private var access=""
    private var refresh=""
    var accountId=""
        private set
    private val lock=Mutex()
    private val renew=Mutex()
    private val io=Mutex()
    companion object {
        @Volatile private var active:AccountStore?=null
        private val lifecycle=Mutex()
        suspend fun restore(context:android.content.Context)=lifecycle.withLock {
            active ?: withContext(Dispatchers.IO){
                val store=AccountStore(context.applicationContext)
                store.vault.read()?.let { session->
                    store.accountId=session.getString("id");store.access=session.getString("access");store.refresh=session.getString("refresh")
                    active=store;store
                }
            }
        }
        suspend fun capabilities():JSONObject=withContext(Dispatchers.IO){
            val conn=URL(BuildConfig.HOME_API+"/v1/home/status").openConnection() as HttpURLConnection
            conn.connectTimeout=5000;conn.readTimeout=5000;conn.instanceFollowRedirects=false
            try{if(conn.responseCode==200)conn.inputStream.bufferedReader().use{JSONObject(it.readText())} else JSONObject()}
            finally{conn.disconnect()}
        }
        suspend fun connect(context:android.content.Context,user:String,password:String)=lifecycle.withLock {
            val store=AccountStore(context.applicationContext)
            val res=store.call("/v1/auth/login","POST",JSONObject().put("username",user).put("password",password))
            store.activate(res)
        }
        suspend fun startOidc(context:android.content.Context)=AccountStore(context.applicationContext)
            .call("/v1/pepsid/mobile/start","POST",JSONObject())
        suspend fun finishOidc(context:android.content.Context,flow:String,token:String)=lifecycle.withLock{
            val store=AccountStore(context.applicationContext)
            store.activate(store.call("/v1/pepsid/mobile/exchange","POST",JSONObject().put("flow",flow).put("idToken",token)))
        }
    }
    private suspend fun activate(res:JSONObject):AccountStore{
        accountId=res.getJSONObject("user").getString("id");session(res)
        try{reload();active=this;HomeSync.enqueue(context,accountId);return this}
        catch(e:Exception){logout();throw e}
    }
    private fun rowHome(row:CachedRow):Home {
        val v=JSONObject(row.payload)
        return Home(row.id,v.getString("name"),if(v.isNull("contractEnd"))null else v.getString("contractEnd"),v.getString("zone"),v.optBoolean("archived"))
    }
    private fun visits(row:CachedRow):List<Inspection>{
        val arr=JSONObject(row.payload).getJSONArray("inspections")
        return (0 until arr.length()).map{val v=arr.getJSONObject(it);Inspection(v.getString("id"),row.id,
            Instant.parse(v.getString("at")).toEpochMilli(),v.getString("note"),false)}
    }
    override fun homes()=cache.observe(accountId,"property").map{list->list.map(::rowHome).sortedBy{it.name}}
    override fun inspections()=cache.observe(accountId,"property").map{list->list.flatMap(::visits).sortedBy{it.at}}
    override fun book(id:String)=cache.observeOne(accountId,"book",id).map{it?.let{r->Book(id,r.generation,r.payload)}}
    fun syncState()=cache.changes(accountId)
    suspend fun fetchBook(id:String)=io.withLock {
        val current=cache.one(accountId,"book",id)
        if(current?.dirty==true)return@withLock
        val parent=cache.one(accountId,"property",id)?:return@withLock
        if(parent.remote==0) {
            if(current==null) cache.put(CachedRow(accountId,"book",id,"[]"))
            return@withLock
        }
        val response=call("/v1/home/properties/"+id+"/book")
        val version=response.getInt("version")
        lock.withLock{
            val latest=cache.one(accountId,"book",id)
            if(latest?.dirty!=true && (latest==null || latest.remote!=version))
                cache.put(CachedRow(accountId,"book",id,response.getJSONArray("records").toString(),version,(latest?.generation?:0)+1))
        }
    }
    override suspend fun putBook(book:Book)=lock.withLock {
        val current=cache.one(accountId,"book",book.homeId)?:CachedRow(accountId,"book",book.homeId,"[]")
        check(!current.conflict && current.generation==book.version){"Le dossier a changé. Consultez la version actuelle."}
        cache.put(current.copy(payload=book.records,generation=current.generation+1,dirty=true))
        HomeSync.enqueue(context,accountId)
    }
    override suspend fun file(home:String,doc:String):HomeFile? {
        return try{
            val row=call("/v1/home/properties/"+home+"/documents/"+doc+"/file")
            HomeFile(home,doc,row.getInt("version"),row.getString("mime"),android.util.Base64.decode(row.getString("content"),android.util.Base64.DEFAULT))
        }catch(e:ApiFailure){if(e.status==404)null else throw e}
    }
    override suspend fun putFile(file:HomeFile) {
        call("/v1/home/properties/"+file.homeId+"/documents/"+file.documentId+"/file","PUT",
            JSONObject().put("version",file.version).put("content",android.util.Base64.encodeToString(file.content,android.util.Base64.NO_WRAP)))
    }
    private suspend fun call(path: String, method: String = "GET", data: JSONObject? = null,
                             retry: Boolean = true): JSONObject = withContext(Dispatchers.IO) {
        val usedAccess=access
        val conn = URL(BuildConfig.HOME_API + path).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = false
        conn.requestMethod = method
        conn.connectTimeout = 10000
        conn.readTimeout = 15000
        try {
            if (path.startsWith("/v1/home/")||path.startsWith("/v1/suite/")) conn.setRequestProperty("Authorization", "Bearer " + usedAccess)
            if (data != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type","application/json")
                conn.outputStream.use { it.write(data.toString().toByteArray(Charsets.UTF_8)) }
            }
            if (conn.responseCode == 401 && retry && (path.startsWith("/v1/home/")||path.startsWith("/v1/suite/"))) {
                renew.withLock { if(access==usedAccess) session(call("/v1/auth/refresh","POST",JSONObject().put("refreshToken",refresh),false)) }
                return@withContext call(path,method,data,false)
            }
            if (conn.responseCode !in 200..299) {
                val msg = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw ApiFailure(conn.responseCode,runCatching { JSONObject(msg).getString("message") }.getOrDefault("Service PepsHome indisponible."))
            }
            if (conn.responseCode == 204) JSONObject()
            else JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        } finally { conn.disconnect() }
    }
    private suspend fun session(json:JSONObject){
        access=json.getString("accessToken");refresh=json.getString("refreshToken")
        withContext(Dispatchers.IO){vault.write(accountId,access,refresh)}
    }
    suspend fun logout()=io.withLock {
        renew.withLock {
            try { call("/v1/auth/logout","POST",JSONObject().put("refreshToken",refresh)) }
            catch(_:java.io.IOException){ /* La déconnexion locale fonctionne aussi hors ligne. */ }
            finally { withContext(Dispatchers.IO){vault.clear()};access="";refresh="";active=null }
        }
    }
    suspend fun reload()=io.withLock {
        val incoming=mutableListOf<JSONObject>();var cursor=""
        do{val page=call("/v1/home/properties"+cursor);val entries=page.getJSONArray("items")
            for(i in 0 until entries.length()) incoming.add(entries.getJSONObject(i))
            cursor=if(page.isNull("next")) "" else "?after="+page.getString("next")
        }while(cursor.isNotEmpty())
        lock.withLock { db.withTransaction {
            val known=incoming.map{it.getString("id")}.toSet()
            for(row in cache.all(accountId,"property")) if(row.id !in known && !row.dirty) {
                val book=cache.one(accountId,"book",row.id)
                if(book?.dirty==true) cache.put(book.copy(conflict=true)) else cache.removeProperty(accountId,row.id)
            }
            for(json in incoming){val id=json.getString("id");val version=json.getInt("version")
                val row=cache.one(accountId,"property",id)
                if(row?.dirty!=true && (row==null || row.remote!=version)){
                    json.remove("version");json.remove("id")
                    cache.put(CachedRow(accountId,"property",id,json.toString(),version,(row?.generation?:0)+1))
                }
            }
        }}
    }
    private suspend fun stage(home:Home,entries:List<Inspection>){
        val existing=cache.one(accountId,"property",home.id)?:CachedRow(accountId,"property",home.id,"{}")
        check(!existing.conflict){"Résolvez le conflit de synchronisation."}
        val data=JSONObject().put("name",home.name).put("zone",home.zone).put("archived",home.archived).put("contractEnd",home.contractEnd?:JSONObject.NULL)
        data.put("inspections",JSONArray().apply{ entries.forEach{put(JSONObject().put("id",it.id).put("at",Instant.ofEpochMilli(it.at).toString()).put("note",it.note))} })
        db.withTransaction { cache.put(existing.copy(payload=data.toString(),generation=existing.generation+1,dirty=true))
            if(existing.remote==0 && cache.one(accountId,"book",home.id)==null)cache.put(CachedRow(accountId,"book",home.id,"[]")) }
        HomeSync.enqueue(context,accountId)
    }
    override suspend fun save(home:Home)=lock.withLock {stage(home,cache.one(accountId,"property",home.id)?.let(::visits)?:emptyList())}
    override suspend fun save(inspection:Inspection)=change(inspection,false)
    override suspend fun remove(inspection:Inspection)=change(inspection,true)
    private suspend fun change(v:Inspection,remove:Boolean)=lock.withLock {
        val row=requireNotNull(cache.one(accountId,"property",v.homeId));val others=visits(row).filterNot{it.id==v.id}
        stage(rowHome(row),if(remove)others else others+v)
    }
    override suspend fun remove(home:Home)=lock.withLock {
        val row=requireNotNull(cache.one(accountId,"property",home.id))
        cache.put(row.copy(deleted=true,dirty=true,generation=row.generation+1))
        HomeSync.enqueue(context,accountId)
    }
    suspend fun flush()=io.withLock {
        lock.withLock {
            for(row in cache.pending(accountId)){
                if(row.conflict || cache.one(accountId,row.kind,row.id)==null)continue
                val path="/v1/home/properties/"+row.id
                try{
                    if(row.kind=="property" && row.deleted){
                        if(row.remote>0)try{call(path+"?version="+row.remote,"DELETE")}catch(e:ApiFailure){if(e.status!=404)throw e}
                        cache.removeProperty(accountId,row.id);continue
                    }
                    val property=row.kind=="property"
                    if(!property && cache.one(accountId,"property",row.id)?.let{it.deleted||it.remote==0}!=false)continue
                    val payload=if(property) JSONObject(row.payload) else JSONObject().put("records",JSONArray(row.payload))
                    val result=call(if(property)path else path+"/book","PUT",payload.put("version",row.remote))
                    cache.put(row.copy(remote=result.getInt("version"),dirty=false))
                }catch(e:ApiFailure){if(e.status in listOf(400,404,409))cache.put(row.copy(conflict=true)) else throw e}
            }
        }
    }
    suspend fun discardConflict(row:CachedRow)=io.withLock { lock.withLock {
        require(row.account==accountId && row.conflict)
        val path="/v1/home/properties/"+row.id
        if(row.kind=="book"){
            val server=try{call(path+"/book")}catch(e:ApiFailure){if(e.status==404){cache.removeProperty(accountId,row.id);return@withLock}else throw e}
            cache.put(row.copy(payload=server.getJSONArray("records").toString(),remote=server.getInt("version"),generation=row.generation+1,dirty=false,conflict=false))
        }else {
            val server=try{call(path)}catch(e:ApiFailure){if(e.status==404){cache.removeProperty(accountId,row.id);return@withLock}else throw e}
            val version=server.getInt("version");server.remove("id");server.remove("version")
            cache.put(row.copy(payload=server.toString(),remote=version,generation=row.generation+1,dirty=false,conflict=false,deleted=false))
        }
    }}
    internal suspend fun service(path:String,method:String="GET",body:JSONObject?=null)=call(path,method,body)
    suspend fun summaryConsent()=call("/v1/suite/preferences").getBoolean("homeSummary")
    suspend fun consent(allow:Boolean){call("/v1/suite/preferences","PUT",JSONObject().put("homeSummary",allow))}
    suspend fun summary()=call("/v1/suite/summary").optJSONObject("home")
}
