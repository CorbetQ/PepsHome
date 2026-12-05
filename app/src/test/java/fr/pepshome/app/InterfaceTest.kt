package fr.pepshome.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33],qualifiers="fr-rFR-w360dp-h800dp")
@LooperMode(LooperMode.Mode.PAUSED)
class InterfaceTest {
    @get:Rule val ui=createAndroidComposeRule<HomeActivity>()
    @Test fun installationVersionAndAccessibleThemeControls(){
        ui.onNodeWithText("Paramètres").performClick()
        ui.onNodeWithText("Apparence et lecture").performScrollTo().performClick()
        ui.onNodeWithText("Sombre").performScrollTo().performClick()
        ui.onNodeWithText("Mises à jour").performScrollTo().performClick()
        ui.onNodeWithText("Rechercher une mise à jour").performScrollTo().assertHasClickAction()
        ui.onNodeWithText("Version installée · "+BuildConfig.VERSION_NAME).assertExists()
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun shortcutsOpenTheExpectedHousingSection() {
        kotlinx.coroutines.runBlocking {
            HomeDb.get(ui.activity).save(Home(name = "Maison test"))
        }
        ui.waitUntil(5_000) {
            ui.onAllNodesWithText("Mes compteurs").fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithText("Mes compteurs").performScrollTo().performClick()
        ui.onNodeWithText("Compteurs ▾").assertExists()
        ui.onNodeWithText("Accueil").performClick()
        ui.onNodeWithText("Mes équipements").performScrollTo().performClick()
        ui.onNodeWithText("Équipements ▾").assertExists()
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun dossiersExposeMovingAndOptionalEquipmentFields() {
        kotlinx.coroutines.runBlocking { HomeDb.get(ui.activity).save(Home(name="Appartement test")) }
        ui.waitUntil(5_000) { ui.onAllNodesWithText("Mes compteurs").fetchSemanticsNodes().isNotEmpty() }
        ui.onNode(hasText("Dossiers") and hasClickAction()).performClick()
        ui.onNodeWithText("Déménagement").performScrollTo().performClick()
        ui.onNodeWithText("Cartons").performScrollTo().performClick()
        ui.onNodeWithText("Ajouter · Carton").assertExists()
        ui.onNodeWithText("Inventaire").performClick()
        ui.onNodeWithText("Ajouter · Équipement").performScrollTo().performClick()
        ui.onNodeWithText("Numéro de série").assertDoesNotExist()
        ui.onNodeWithText("Champs complémentaires",substring=true).performScrollTo().performClick()
        ui.onNodeWithText("Numéro de série").assertExists()
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun leaseEditorRetainsTheChosenDateAndCancellationLeavesItUnchanged() {
        ui.onNodeWithText("Paramètres").performClick()
        ui.onNodeWithText("Ajouter un logement").performScrollTo().performClick()
        ui.onNodeWithText("Fin de contrat · Choisir").performClick()
        ui.onNodeWithText("Saisir la date au clavier").performScrollTo().performClick()
        ui.onNode(hasSetTextAction() and hasText("Date (JJ/MM/AAAA)")).performTextReplacement("29/02/2028")
        ui.onNodeWithText("Choisir", substring = false).performClick()
        ui.onNodeWithText("Fin de contrat · mardi 29 février 2028").performClick()
        ui.onNodeWithContentDescription("Mois suivant").performClick()
        ui.onAllNodesWithText("Annuler").onLast().performClick()
        ui.onNodeWithText("Fin de contrat · mardi 29 février 2028").assertExists()
    }
}
