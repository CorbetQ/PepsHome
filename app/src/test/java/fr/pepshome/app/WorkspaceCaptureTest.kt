package fr.pepshome.app

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33], qualifiers="fr-rFR-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class WorkspaceCaptureTest {
    @get:Rule val ui = createAndroidComposeRule<HomeActivity>()

    @Test fun capturePopulatedWorkspace() {
        val path = System.getenv("PEPSHOME_CAPTURE_DIR")
        assumeTrue(path != null)
        val home = Home(name = "Maison des Tilleuls")
        val today = LocalDate.now(java.time.ZoneId.of(home.zone))
        val room = Entry("room", data = mapOf("name" to "Cuisine"))
        val asset = Entry("asset", data = mapOf("name" to "Lave-vaisselle", "room" to room.id))
        val task = Entry("task", data = mapOf("name" to "Vérifier la chaudière", "day" to today.plusDays(2).toString(), "cadence" to "Chaque année", "type" to "Professionnel"))
        runBlocking {
            val dao = HomeDb.get(ui.activity)
            dao.save(home)
            dao.putBook(Book(home.id, 0, pack(listOf(room, asset, task))))
        }
        ui.waitUntil(10_000) { ui.onAllNodesWithText("Mes compteurs").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("Paramètres").performClick()
        ui.onNodeWithText("▾",substring=true).performScrollTo().performClick()
        ui.onAllNodes(hasText(home.name,substring=true) and hasClickAction()).onLast().performClick()
        ui.onNodeWithText(home.name+" ▾").assertExists()
        ui.onNodeWithText("Fermer").performClick()
        ui.waitUntil(10_000) { ui.onAllNodesWithText("Vérifier la chaudière").fetchSemanticsNodes().isNotEmpty() }
        fun capture(name: String) {
            ui.waitForIdle()
            ui.runOnIdle {
                val view = ui.activity.window.decorView
                val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                view.draw(Canvas(bitmap))
                val directory = File(path!!).also { it.mkdirs() }
                File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                bitmap.recycle()
            }
        }
        capture("accueil")
        ui.onNodeWithText("Inventaire").performClick()
        ui.waitUntil(10_000) { ui.onAllNodesWithText("Lave-vaisselle").fetchSemanticsNodes().isNotEmpty() }
        capture("inventaire")
        ui.onNodeWithText("Paramètres").performClick()
        capture("parametres")
    }
}
