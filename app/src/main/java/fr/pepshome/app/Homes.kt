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
    val zone: String = "Europe/Paris",
    @ColumnInfo(defaultValue = "0") val archived: Boolean = false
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
    suspend fun file(home:String,doc:String):HomeFile?
    suspend fun putFile(file:HomeFile)
    fun book(id:String): Flow<Book?>
    suspend fun putBook(book:Book)
    fun homes(): Flow<List<Home>>
    fun inspections(): Flow<List<Inspection>>
    suspend fun save(home: Home)
    suspend fun save(inspection: Inspection)
    suspend fun remove(home: Home)
    suspend fun remove(inspection: Inspection)
}

@Dao
interface HomeDao : HomeStore {
    @Query("SELECT * FROM homeFiles WHERE homeId=:home AND documentId=:doc") override suspend fun file(home:String,doc:String):HomeFile?
    @Query("SELECT * FROM books WHERE homeId=:id") suspend fun currentBook(id:String):Book?
    @Upsert suspend fun upsertFile(file:HomeFile)
    @Query("DELETE FROM homeFiles WHERE homeId=:home AND documentId NOT IN (:docs)") suspend fun pruneFiles(home:String,docs:List<String>)
    @Transaction override suspend fun putFile(file:HomeFile) {
        require(unpack(currentBook(file.homeId)?.records?:"[]").any {it.id==file.documentId && it.kind=="document"}) {"Document introuvable."}
        check((file(file.homeId,file.documentId)?.version?:0)==file.version) {"Le fichier a changé."}
        upsertFile(file.copy(version=file.version+1))
    }
    @Query("SELECT * FROM books WHERE homeId=:id") override fun book(id:String):Flow<Book?>
    @Insert(onConflict=OnConflictStrategy.IGNORE) suspend fun insertBook(book:Book):Long
    @Query("UPDATE books SET version=version+1, records=:records WHERE homeId=:id AND version=:version")
    suspend fun updateBook(id:String,version:Int,records:String):Int
    @Transaction override suspend fun putBook(book:Book) {
        val ok=if(book.version==0) insertBook(book.copy(version=1))!=-1L else updateBook(book.homeId,book.version,book.records)==1
        check(ok) {"Le dossier a changé. Rouvrez la fiche pour la modifier."}
        pruneFiles(book.homeId,unpack(book.records).filter{it.kind=="document"}.map{it.id})
    }
    @Query("SELECT * FROM homes ORDER BY name COLLATE NOCASE, id") override fun homes(): Flow<List<Home>>
    @Query("SELECT * FROM inspections ORDER BY at, id") override fun inspections(): Flow<List<Inspection>>
    @Query("SELECT * FROM inspections WHERE id = :id") suspend fun inspection(id: String): Inspection?
    @Insert suspend fun insertNewHome(home:Home)
    @Insert suspend fun insertVisits(items:List<Inspection>)
    @Transaction suspend fun restoreNew(data:ImportedHome) {
        insertNewHome(data.home)
        insertVisits(data.visits)
        putBook(Book(data.home.id,0,pack(data.rows)))
        data.files.forEach { putFile(it) }
    }
    @Upsert override suspend fun save(home: Home)
    @Upsert override suspend fun save(inspection: Inspection)
    @Delete override suspend fun remove(home: Home)
    @Delete override suspend fun remove(inspection: Inspection)
}

@Database(entities = [Home::class, Inspection::class, Book::class, HomeFile::class], version = 2, exportSchema = false)
abstract class HomeDb : RoomDatabase() {
    abstract fun homes(): HomeDao
    companion object {
        @Volatile private var instance: HomeDb? = null
        fun get(context: Context): HomeDao = (instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, HomeDb::class.java, "pepshome.db")
                .addMigrations(MIGRATION_1_2).build().also { instance = it }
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


val MIGRATION_1_2 = object:androidx.room.migration.Migration(1,2) {
    override fun migrate(db:androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE homes ADD COLUMN archived INTEGER NOT NULL DEFAULT 0")
        db.execSQL("CREATE TABLE homeFiles (homeId TEXT NOT NULL, documentId TEXT NOT NULL, version INTEGER NOT NULL, mime TEXT NOT NULL, content BLOB NOT NULL, PRIMARY KEY(homeId, documentId), FOREIGN KEY(homeId) REFERENCES homes(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
        db.execSQL("CREATE TABLE books (homeId TEXT NOT NULL PRIMARY KEY, version INTEGER NOT NULL, records TEXT NOT NULL, FOREIGN KEY(homeId) REFERENCES homes(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
    }
}
