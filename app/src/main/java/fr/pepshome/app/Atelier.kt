package fr.pepshome.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val plum = Color(0xff30253a)
private val parchment = Color(0xfffff2d8)
private val tabs = listOf("Accueil", "Énergie", "Inventaire", "Entretien", "Plus")
private val tints = listOf(0xfff28473, 0xfff8c962, 0xffa4d9bd, 0xffcbb4ed, 0xffa9d8e6).map { Color(it) }
internal fun atelierTint(area: String) = tints[tabs.indexOf(area).coerceAtLeast(0)]
private val symbols = listOf(R.drawable.nav_accueil, R.drawable.nav_energie, R.drawable.nav_inventaire,
    R.drawable.nav_entretien, R.drawable.nav_plus)

@Composable
internal fun AtelierTheme(colors: ColorScheme, content: @Composable () -> Unit) {
    val base = Typography()
    val display = base.headlineLarge.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
    MaterialTheme(colorScheme = colors, shapes = Shapes(
        small = RoundedCornerShape(6.dp), medium = RoundedCornerShape(10.dp), large = RoundedCornerShape(14.dp)
    ), typography = base.copy(
        headlineLarge = display,
        headlineMedium = display.copy(fontSize = 28.sp),
        headlineSmall = display.copy(fontSize = 24.sp),
        titleLarge = display.copy(fontSize = 22.sp)
    ), content = content)
}

@Composable
internal fun AtelierNavigation(area: String?, wide: Boolean, change: (String) -> Unit) {
    val items: @Composable (Modifier) -> Unit = { itemModifier ->
        tabs.forEachIndexed { index, title ->
            val selected = title == area
            val progress by animateFloatAsState(if (selected) 1f else 0f, tween(180), label = "Onglet actif")
            Column(itemModifier.selectable(selected = selected, role = Role.Tab, onClick = { change(title) })
                .heightIn(min = 60.dp).padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                Box(Modifier.clip(RoundedCornerShape(9.dp)).background(if (selected) tints[index] else plum)
                    .padding(horizontal = 10.dp, vertical = 3.dp), contentAlignment = Alignment.Center) {
                    Icon(painterResource(symbols[index]), null, Modifier.size(21.dp).graphicsLayer {
                        scaleX = 1f + progress * .08f
                        scaleY = scaleX
                    }, tint = if (selected) plum else tints[index])
                }
                Text(title, color = parchment, style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
    if (wide) Column(Modifier.fillMaxHeight().width(90.dp).background(plum).selectableGroup()) {
        items(Modifier.fillMaxWidth())
    } else Row(Modifier.fillMaxWidth().background(plum).navigationBarsPadding().selectableGroup()) {
        items(Modifier.weight(1f))
    }
}

@Composable
internal fun AtelierCover(area: String, homeName: String?) {
    val tint = tints[tabs.indexOf(area).coerceAtLeast(0)]
    val entrance = remember(area) { Animatable(0f) }
    LaunchedEffect(area) { entrance.animateTo(1f, tween(200)) }
    Surface(modifier = Modifier.graphicsLayer {
        translationY = (1f - entrance.value) * 4.dp.toPx()
    }, color = plum, contentColor = parchment, shape = RoundedCornerShape(14.dp)) {
        Column {
            Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    if (homeName != null) Text(homeName, color = tint, style = MaterialTheme.typography.labelLarge)
                    Text(if (area == "Accueil") "Mes logements" else area, style = MaterialTheme.typography.headlineLarge,
                        modifier = Modifier.semantics { heading() })
                }
                if (area == "Accueil") Image(painterResource(R.drawable.maison), null, Modifier.fillMaxWidth(.42f).heightIn(max = 146.dp))
                else Icon(painterResource(symbols[tabs.indexOf(area)]), null, Modifier.padding(12.dp).size(40.dp), tint = tint)
            }
            Spacer(Modifier.fillMaxWidth().height(5.dp).background(tint))
        }
    }
}

@Composable
internal fun AtelierShortcuts(change: (String) -> Unit) {
    Text("Accès rapides", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((index, label) in listOf(1 to "Mes compteurs", 2 to "Mes équipements", 3 to "Mon entretien")) {
            Surface(onClick = { change(tabs[index]) }, color = tints[index], contentColor = plum,
                shape = RoundedCornerShape(8.dp)) {
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(symbols[index]), null, Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(label, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text("›", Modifier.clearAndSetSemantics {}, fontSize = 23.sp)
                }
            }
        }
    }
}
