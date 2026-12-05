package fr.pepshome.app

import androidx.compose.runtime.saveable.rememberSaveable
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

internal val plum = Color(0xff202e2a)
private val parchment = Color(0xfff7f5ef)
private val tabs = listOf("Accueil", "Énergie", "Inventaire", "Entretien", "Plus")
private val tints = listOf(0xfff3ab93, 0xffebc873, 0xffacd3bb, 0xffcdbddd, 0xffacd2de).map { Color(it) }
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
                Text(if(title=="Plus")"Dossiers" else title, color = parchment, style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
    if (wide) Column(Modifier.fillMaxHeight().width(90.dp).background(plum).selectableGroup()) {
        items(Modifier.fillMaxWidth())
    } else BoxWithConstraints(Modifier.fillMaxWidth().background(plum).navigationBarsPadding()) {
        val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale
        if(scale > 1.45f) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup()) {
                items(Modifier.widthIn(min = 60.dp).padding(horizontal=4.dp))
            }
        } else Row(Modifier.fillMaxWidth().selectableGroup()) { items(Modifier.weight(1f)) }
    }
}

@Composable
internal fun AtelierTitle(title: String) {
    Text(title, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
}

@Composable
internal fun Disclosure(title: String, initiallyOpen: Boolean = false, summary: String? = null, content: @Composable ColumnScope.() -> Unit) {
    var expanded by rememberSaveable(title, initiallyOpen) { mutableStateOf(initiallyOpen) }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider(color = colors.outlineVariant)
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = { expanded = !expanded })
            .semantics { stateDescription = if (expanded) "Déplié" else "Replié" }
            .heightIn(min = 52.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if(!summary.isNullOrEmpty()) Text(summary, style=MaterialTheme.typography.bodyMedium,color=colors.onSurfaceVariant)
            }
            Text(if (expanded) "−" else "+", Modifier.clearAndSetSemantics {}, color = colors.primary,
                style = MaterialTheme.typography.headlineSmall)
        }
        if (expanded) Column(Modifier.fillMaxWidth().padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
internal fun AtelierShortcuts(change: (String) -> Unit) {
    Text("Accès rapides", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
    BoxWithConstraints {
        val compact = maxWidth < 310.dp || androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f
        val actions = listOf(1 to "Mes compteurs", 2 to "Mes équipements", 3 to "Mon entretien")
        val item: @Composable (Int, String, Modifier) -> Unit = { index, label, modifier ->
            Surface(onClick = { change(tabs[index]) }, modifier = modifier, color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(tints[index]), contentAlignment = Alignment.Center) {
                        Icon(painterResource(symbols[index]), null, Modifier.size(19.dp), tint = plum)
                    }
                    Text(label, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        if (compact) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            actions.forEach { (index, label) -> item(index, label, Modifier.fillMaxWidth()) }
        } else Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            actions.forEach { (index, label) -> item(index, label, Modifier.weight(1f).fillMaxHeight()) }
        }
    }
}
