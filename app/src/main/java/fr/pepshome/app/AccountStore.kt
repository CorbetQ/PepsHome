package fr.pepshome.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

// Session conservée en mémoire. Les logements du compte ne sont jamais écrits dans la base invitée.
class AccountStore : HomeStore {
    private var access = ""
    private var refresh = ""
    private val lock = Mutex()
    private val versions = mutableMapOf<String, Int>()
    private val properties = MutableStateFlow(emptyList<Home>())
    private val appointments = MutableStateFlow(emptyList<Inspection>())
    override fun homes() = properties
    override fun inspections() = appointments

    private suspend fun call(path: String, method: String = "GET", data: JSONObject? = null,
                             retry: Boolean = true): JSONObject = withContext(Dispatchers.IO) {
        val conn = URL(BuildConfig.HOME_API + path).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = false
        conn.requestMethod = method
        conn.connectTimeout = 10000
        conn.readTimeout = 15000
        try {
            if (path.startsWith("/v1/home/")) conn.setRequestProperty("Authorization", "Bearer " + access)
            if (data != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type","application/json")
                conn.outputStream.use { it.write(data.toString().toByteArray(Charsets.UTF_8)) }
            }
            if (conn.responseCode == 401 && retry && path.startsWith("/v1/home/")) {
                session(call("/v1/auth/refresh","POST",JSONObject().put("refreshToken",refresh),false))
                return@withContext call(path,method,data,false)
            }
            if (conn.responseCode !in 200..299) {
                val msg = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                error(runCatching { JSONObject(msg).getString("message") }.getOrDefault("Service PepsHome indisponible."))
            }
            if (conn.responseCode == 204) JSONObject()
            else JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        } finally { conn.disconnect() }
    }
    private fun session(json: JSONObject) {
        access = json.getString("accessToken")
        refresh = json.getString("refreshToken")
    }
    suspend fun login(user: String, password: String) {
        session(call("/v1/auth/login","POST", JSONObject().put("username",user).put("password",password)))
        try { reload() } catch (error: Exception) { runCatching { logout() }; throw error }
    }
    suspend fun logout() {
        call("/v1/auth/logout","POST",JSONObject().put("refreshToken",refresh))
        access = ""; refresh = ""; properties.value = emptyList(); appointments.value = emptyList(); versions.clear()
    }
    suspend fun reload() = lock.withLock {
        val result = mutableListOf<Home>()
        val visits = mutableListOf<Inspection>()
        val revisions = mutableMapOf<String, Int>()
        var cursor = ""
        do {
            val page = call("/v1/home/properties" + cursor)
            val rows = page.getJSONArray("items")
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                val id = row.getString("id")
                result.add(Home(id,row.getString("name"), if (row.isNull("contractEnd")) null else row.getString("contractEnd"),row.getString("zone")))
                revisions[id] = row.getInt("version")
                val entries = row.getJSONArray("inspections")
                for (j in 0 until entries.length()) {
                    val v = entries.getJSONObject(j)
                    visits.add(Inspection(v.getString("id"),id,Instant.parse(v.getString("at")).toEpochMilli(),v.getString("note"),false))
                }
            }
            cursor = if (page.isNull("next")) "" else "?after=" + page.getString("next")
        } while (cursor.isNotEmpty())
        versions.clear(); versions.putAll(revisions)
        properties.value = result.sortedBy { it.name }
        appointments.value = visits.sortedBy { it.at }
    }

    private suspend fun write(home: Home, entries: List<Inspection>) {
        val data = JSONObject().put("name",home.name).put("zone",home.zone)
            .put("contractEnd",home.contractEnd ?: JSONObject.NULL).put("version",versions[home.id] ?: 0)
        data.put("inspections",JSONArray().apply { entries.forEach {
            put(JSONObject().put("id",it.id).put("at",Instant.ofEpochMilli(it.at).toString()).put("note",it.note))
        } })
        val stored = call("/v1/home/properties/" + home.id,"PUT",data)
        versions[home.id] = stored.getInt("version")
        properties.value = (properties.value.filterNot { it.id == home.id } + home).sortedBy { it.name }
        appointments.value = (appointments.value.filterNot { it.homeId == home.id } + entries).sortedBy { it.at }
    }
    override suspend fun save(home: Home) = lock.withLock { write(home,appointments.value.filter { it.homeId == home.id }) }
    override suspend fun save(inspection: Inspection) = changeVisit(inspection,false)
    override suspend fun remove(inspection: Inspection) = changeVisit(inspection,true)
    private suspend fun changeVisit(visit: Inspection, remove: Boolean) = lock.withLock {
        val others = appointments.value.filter { it.homeId == visit.homeId && it.id != visit.id }
        write(properties.value.first { it.id == visit.homeId },if (remove) others else others + visit)
    }
    override suspend fun remove(home: Home) = lock.withLock {
        call("/v1/home/properties/" + home.id + "?version=" + versions.getValue(home.id),"DELETE")
        properties.value = properties.value.filterNot { it.id == home.id }
        appointments.value = appointments.value.filterNot { it.homeId == home.id }
        versions.remove(home.id)
        Unit
    }
}
