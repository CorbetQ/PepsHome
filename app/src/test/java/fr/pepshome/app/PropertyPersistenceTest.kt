package fr.pepshome.app

import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PropertyPersistenceTest {
    @Test fun movingKeepsEachHomesDatesAfterReopening() = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val file = "move-test.db"
        fun open() = Room.databaseBuilder(context, HomeDb::class.java, file).allowMainThreadQueries().build()
        val old = Home(name = "Départ", contractEnd = "2027-01-31")
        val next = Home(name = "Arrivée")
        val appointment = Inspection(homeId = old.id, at = 1801301400000L, note = "Clés", reminder = true)
        val second = appointment.copy(id = java.util.UUID.randomUUID().toString(), at = appointment.at + 3600000L)
        open().also { db ->
            db.homes().save(old)
            db.homes().save(next)
            db.homes().save(appointment)
            db.homes().save(second)
        }.close()
        open().also { db ->
            val dao = db.homes()
            assertEquals(setOf(old,next),dao.homes().first().toSet())
            assertEquals(listOf(appointment,second),dao.inspections().first())
            dao.remove(appointment)
            dao.save(old.copy(contractEnd = null))
            assertNull(dao.homes().first().first { it.id == old.id }.contractEnd)
            dao.remove(old)
            assertEquals(listOf(next),dao.homes().first())
            assertTrue(dao.inspections().first().isEmpty())
        }.close()
        context.deleteDatabase(file)
        Unit
    }
}
