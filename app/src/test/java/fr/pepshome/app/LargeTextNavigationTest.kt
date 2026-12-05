package fr.pepshome.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33], qualifiers="fr-rFR-w320dp-h740dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class LargeTextNavigationTest {
    @get:Rule(order=0) val fontScale = object : ExternalResource() {
        override fun before() { RuntimeEnvironment.setFontScale(2f) }
        override fun after() { RuntimeEnvironment.setFontScale(1f) }
    }
    @get:Rule(order=1) val ui = createAndroidComposeRule<HomeActivity>()

    @Test fun switchHomeAndOpenCalendarWithLargeText() {
        assertEquals(2f, ui.activity.resources.configuration.fontScale, 0.001f)
        val old = Home(name="Studio du canal")
        val upcoming = Home(name="Appartement de la place du Marché", contractEnd=LocalDate.now().plusDays(2).toString())
        runBlocking {
            val dao = HomeDb.get(ui.activity)
            dao.save(old)
            dao.save(upcoming)
        }
        ui.waitUntil(10_000) { ui.onAllNodesWithText("Mes compteurs").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("Paramètres").performClick()
        fun select(home: Home) {
            ui.onNodeWithText("▾",substring=true).performScrollTo().performClick()
            val option = ui.onAllNodes(hasText(home.name,substring=true) and hasClickAction()).onLast()
            option.performClick()
            ui.onNodeWithText(home.name+" ▾").assertExists()
        }
        select(old)
        select(upcoming)
        ui.onNodeWithText("Fermer").performClick()
        ui.onNodeWithText("Fin du contrat").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Calendrier du logement").performScrollTo().performClick()
        ui.onNodeWithText("Tous mes logements").assertExists()
        ui.onNodeWithText("Fermer").performClick()
        ui.onNode(hasText("Dossiers") and hasClickAction()).performScrollTo().performClick()
        ui.onNodeWithText("Déménagement").performScrollTo().performClick()
        ui.onNodeWithText("Cartons").performScrollTo().performClick()
        ui.onNodeWithText("Ajouter · Carton").performScrollTo().assertIsDisplayed()
    }
}
