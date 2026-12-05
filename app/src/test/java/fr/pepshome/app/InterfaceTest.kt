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
        ui.onNodeWithText("Sombre").performScrollTo().performClick()
        ui.onNodeWithText("Rechercher une mise à jour").performScrollTo().assertHasClickAction()
        ui.onNodeWithText("Version installée · "+BuildConfig.VERSION_NAME).assertExists()
    }
}
