package fr.pepshome.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

// La consultation partagée reste en mémoire. Chaque action est autorisée par le serveur.
class SharedHousing(val account:AccountStore,val id:String,val share:String,val role:String):HomeStore{
    private val gate=Mutex()
    private val houses=MutableStateFlow(emptyList<Home>())
    private val visits=MutableStateFlow(emptyList<Inspection>())
    private val dossier=MutableStateFlow<Book?>(null)
    private var revision=0
    private fun path(suffix:String="")="/v1/home/properties/"+id+suffix+"?share="+share
    override fun homes()=houses
    override fun inspections()=visits
    override fun book(id:String)=dossier
    suspend fun reload()=gate.withLock{
        val p=account.service(path())
        val b=account.service(path("/book"))
        revision=p.getInt("version")
        houses.value=listOf(Home(id,p.getString("name"),if(p.isNull("contractEnd"))null else p.getString("contractEnd"),p.getString("zone"),p.optBoolean("archived")))
        val list=p.getJSONArray("inspections")
        visits.value=(0 until list.length()).map{val v=list.getJSONObject(it);Inspection(v.getString("id"),id,Instant.parse(v.getString("at")).toEpochMilli(),v.getString("note"),false)}
        dossier.value=Book(id,b.getInt("version"),b.getJSONArray("records").toString())
    }
    private suspend fun write(home:Home,entries:List<Inspection>){
        val body=JSONObject().put("name",home.name).put("zone",home.zone).put("archived",home.archived).put("contractEnd",home.contractEnd?:JSONObject.NULL).put("version",revision)
        body.put("inspections",JSONArray().apply{entries.forEach{put(JSONObject().put("id",it.id).put("at",Instant.ofEpochMilli(it.at).toString()).put("note",it.note))}})
        revision=account.service(path(),"PUT",body).getInt("version")
        houses.value=listOf(home);visits.value=entries.sortedBy{it.at}
    }
    override suspend fun putBook(book:Book)=gate.withLock{
        val res=account.service(path("/book"),"PUT",JSONObject().put("records",JSONArray(book.records)).put("version",book.version))
        dossier.value=book.copy(version=res.getInt("version"))
    }
    override suspend fun save(home:Home)=gate.withLock{require(home.id==id);write(home,visits.value)}
    override suspend fun save(inspection:Inspection)=gate.withLock{write(houses.value.single(),visits.value.filterNot{it.id==inspection.id}+inspection)}
    override suspend fun remove(inspection:Inspection)=gate.withLock{write(houses.value.single(),visits.value.filterNot{it.id==inspection.id})}
    override suspend fun remove(home:Home){error("Suppression réservée au propriétaire.")}
    override suspend fun file(home:String,doc:String):HomeFile?{
        return try{val f=account.service(path("/documents/"+doc+"/file"))
            HomeFile(id,doc,f.getInt("version"),f.getString("mime"),android.util.Base64.decode(f.getString("content"),android.util.Base64.DEFAULT))
        }catch(e:ApiFailure){if(e.status==404)null else throw e}
    }
    override suspend fun putFile(file:HomeFile){
        account.service(path("/documents/"+file.documentId+"/file"),"PUT",JSONObject().put("version",file.version)
            .put("content",android.util.Base64.encodeToString(file.content,android.util.Base64.NO_WRAP)))
    }
}
