package fr.pepshome.app

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33])
class ManagementTest {
    private val context get()=RuntimeEnvironment.getApplication()
    @Test fun csvAndReplacement(){
        val m=Entry("meter",data=mapOf("name" to "Eau","unit" to "Eau · m³"))
        val head="compteur;date;heure;index;remplacement\n"
        val first=previewCsv(head+m.id+";2026-02-01;08:00;12;non",emptyList()).added
        val rows=listOf(m)+first
        assertEquals(1,previewCsv(head+m.id+";2026-02-01;08:00;12,0;non",rows).duplicates)
        val lower=previewCsv(head+m.id+";2026-02-02;08:00;1;non",rows).added
        assertThrows(IllegalArgumentException::class.java){validateEntries(rows+lower,catalog(context))}
        validateEntries(rows+lower.first().copy(data=lower.first().data+("change" to "Remplacement du compteur")),catalog(context))
    }
    @Test fun recurringValidationIsIdempotent(){
        val t=Entry("task",data=mapOf("name" to "Filtre","day" to "2024-01-31","cadence" to "Chaque mois"))
        val now=LocalDate.parse("2024-02-02")
        val next=complete(listOf(t),t,now);assertEquals("2024-02-29",next.first().value("day"))
        assertEquals(next,complete(next,t,now))
    }
    @Test fun updateCatalogAndContent(){
        val digest="a".repeat(64)
        val json="""{"channels":{"debug":{"versionCode":3,"versionName":"0.3.0","sha256":"$digest"}}}"""
        assertEquals(distribution+"v0.3.0/downloads/v0.3.0/PepsHome-0.3.0-debug.apk",parseDelivery(json,"debug")!!.url)
        assertNull(parseDelivery(json,"release"));assertThrows(IllegalArgumentException::class.java){parseDelivery(json.replace("0.3.0","../"),"debug")}
        assertThrows(IllegalStateException::class.java){readDocument("hello".byteInputStream())}
    }
    @Test fun migrationPreservesLegacyHomesAndDocuments()=runBlocking{
        val file="previous-install.db";context.deleteDatabase(file)
        context.openOrCreateDatabase(file,0,null).use{db->
            db.execSQL("CREATE TABLE homes(id TEXT NOT NULL PRIMARY KEY,name TEXT NOT NULL,contractEnd TEXT,zone TEXT NOT NULL)")
            db.execSQL("CREATE TABLE inspections(id TEXT NOT NULL PRIMARY KEY,homeId TEXT NOT NULL,at INTEGER NOT NULL,note TEXT NOT NULL,reminder INTEGER NOT NULL,FOREIGN KEY(homeId) REFERENCES homes(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
            db.execSQL("CREATE INDEX index_inspections_homeId ON inspections(homeId)")
            db.execSQL("INSERT INTO homes VALUES('old','Départ',NULL,'Europe/Paris')");db.version=1
        }
        val db=Room.databaseBuilder(context,HomeDb::class.java,file).addMigrations(MIGRATION_1_2).allowMainThreadQueries().build()
        try{
            val d=Entry("document",data=mapOf("name" to "Bail","category" to "Bail"));val dao=db.homes()
            dao.putBook(Book("old",0,pack(listOf(d))));val bytes="%PDF-test".toByteArray()
            dao.putFile(HomeFile("old",d.id,0,"application/pdf",bytes));assertArrayEquals(bytes,dao.file("old",d.id)!!.content)
            assertThrows(IllegalStateException::class.java){runBlocking{dao.putBook(Book("old",0,"[]"))}}
            dao.putBook(Book("old",1,"[]"));assertNull(dao.file("old",d.id))
        }finally{db.close();context.deleteDatabase(file)}
    }
}
