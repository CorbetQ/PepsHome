package fr.pepshome.app

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.time.*
import java.util.UUID

@Entity(tableName = "homes")
data class Home(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val contractEnd: String? = null,
    val zone: String = "Europe/Paris"
)

@Entity(tableName = "inspections", foreignKeys = [ForeignKey(entity = Home::class,
    parentColumns = ["id"], childColumns = ["homeId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("homeId")])
data class Inspection(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val homeId: String,
    val at: Long,
    val note: String,
    val reminder: Boolean
)

interface HomeStore {
    fun homes(): Flow<List<Home>>
    fun inspections(): Flow<List<Inspection>>
    suspend fun save(home: Home)
    suspend fun save(inspection: Inspection)
    suspend fun remove(home: Home)
    suspend fun remove(inspection: Inspection)
}

@Dao
interface HomeDao : HomeStore {
    @Query("SELECT * FROM homes ORDER BY name COLLATE NOCASE, id") override fun homes(): Flow<List<Home>>
    @Query("SELECT * FROM inspections ORDER BY at, id") override fun inspections(): Flow<List<Inspection>>
    @Query("SELECT * FROM inspections WHERE id = :id") suspend fun inspection(id: String): Inspection?
    @Upsert override suspend fun save(home: Home)
    @Upsert override suspend fun save(inspection: Inspection)
    @Delete override suspend fun remove(home: Home)
    @Delete override suspend fun remove(inspection: Inspection)
}

@Database(entities = [Home::class, Inspection::class], version = 1, exportSchema = false)
abstract class HomeDb : RoomDatabase() {
    abstract fun homes(): HomeDao
    companion object {
        @Volatile private var instance: HomeDb? = null
        fun get(context: Context): HomeDao = (instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, HomeDb::class.java, "pepshome.db")
                .build().also { instance = it }
        }).homes()
    }
}

// Le premier décalage identifie la première occurrence lors du passage à l’heure d’hiver.
fun inspectionInstant(day: LocalDate, time: LocalTime, zone: ZoneId): Instant {
    val local = LocalDateTime.of(day, time)
    val offset = requireNotNull(zone.rules.getValidOffsets(local).firstOrNull()) {
        "Cette heure n’existe pas lors du changement d’heure."
    }
    return local.toInstant(offset)
}
