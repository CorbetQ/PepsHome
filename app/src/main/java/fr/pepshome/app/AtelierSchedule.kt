package fr.pepshome.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

private val longDay = DateTimeFormatter.ofPattern("EEEE d MMMM uuuu", Locale.FRENCH)
private val monthName = DateTimeFormatter.ofPattern("MMMM uuuu", Locale.FRENCH)
private val writtenDate = DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.FRENCH).withResolverStyle(ResolverStyle.STRICT)

@Composable
internal fun DateField(label: String, date: String, onChange: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val initial = date.takeIf { it.isNotEmpty() }?.let(LocalDate::parse)
    AtelierOutline(onClick = { open = true }) { Text(label + " · " + (initial?.format(longDay) ?: "Choisir")) }
    if (!open) return
    var value by rememberSaveable { mutableStateOf((initial ?: LocalDate.now()).format(writtenDate)) }
    var month by rememberSaveable { mutableStateOf(YearMonth.from(initial ?: LocalDate.now()).toString()) }
    var typing by rememberSaveable { mutableStateOf(false) }
    val selection = runCatching { LocalDate.parse(value, writtenDate) }.getOrNull()?.takeIf { it.year in 1..9999 }
    val page = YearMonth.parse(month)
    AtelierDialog(onDismissRequest = { open = false }, title = { Text(label) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (typing) {
                AtelierField(value, { value = it.take(10) }, label = { Text("Date (JJ/MM/AAAA)") }, singleLine = true,
                    isError = value.length == 10 && selection == null)
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    AtelierLink(onClick = { month = page.minusMonths(1).toString() }, enabled = page > YearMonth.of(1,1)) {
                        Text("‹", Modifier.clearAndSetSemantics { contentDescription = "Mois précédent" })
                    }
                    Text(page.format(monthName), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    AtelierLink(onClick = { month = page.plusMonths(1).toString() }, enabled = page < YearMonth.of(9999,12)) {
                        Text("›", Modifier.clearAndSetSemantics { contentDescription = "Mois suivant" })
                    }
                }
                val offset = page.atDay(1).dayOfWeek.value - 1
                Row {
                    for (day in listOf("lu","ma","me","je","ve","sa","di")) Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(day, style = MaterialTheme.typography.labelSmall)
                    }
                }
                for (week in 0 until (offset + page.lengthOfMonth() + 6) / 7) Row {
                    for (weekday in 0..6) {
                        val day = week * 7 + weekday - offset + 1
                        if (day !in 1..page.lengthOfMonth()) Spacer(Modifier.weight(1f))
                        else {
                            val entry = page.atDay(day)
                            val chosen = entry == selection
                            Box(Modifier.weight(1f).heightIn(min = 46.dp)
                                .background(if (chosen) plum else MaterialTheme.colorScheme.surface, RoundedCornerShape(6.dp))
                                .selectable(chosen, role = Role.RadioButton) { value = entry.format(writtenDate) }
                                .semantics { contentDescription = entry.format(longDay) }, contentAlignment = Alignment.Center) {
                                Text(day.toString(), color = if (chosen) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
            AtelierLink(onClick = { selection?.let { month = YearMonth.from(it).toString() }; typing = !typing }) {
                Text(if (typing) "Afficher le calendrier" else "Saisir la date au clavier")
            }
        }
    }, confirmButton = { AtelierButton(onClick = { selection?.let { onChange(it.toString()); open = false } }, enabled = selection != null) { Text("Choisir") } },
        dismissButton = { AtelierLink(onClick = { open = false }) { Text("Annuler") } })
}

@Composable
internal fun AtelierTime(label: String, time: LocalTime, hourOnly: Boolean = false, onChange: (LocalTime) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    AtelierOutline(onClick = { open = true }) { Text(label + " · " + if (hourOnly) "${time.hour} h" else time.toString()) }
    if (!open) return
    var hour by rememberSaveable { mutableStateOf(time.hour.toString().padStart(2,'0')) }
    var minute by rememberSaveable { mutableStateOf(time.minute.toString().padStart(2,'0')) }
    val valid = hour.toIntOrNull() in 0..23 && minute.toIntOrNull() in 0..59
    AtelierDialog(onDismissRequest = { open = false }, title = { Text(label) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AtelierField(hour, { if (it.length <= 2 && it.all(Char::isDigit)) hour = it },
                label = { Text("Heure (0 à 23)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            if (!hourOnly) AtelierField(minute, { if (it.length <= 2 && it.all(Char::isDigit)) minute = it },
                label = { Text("Minutes (0 à 59)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        }
    }, confirmButton = { AtelierButton(enabled = valid, onClick = { onChange(LocalTime.of(hour.toInt(), minute.toInt())); open = false }) { Text("Choisir") } },
        dismissButton = { AtelierLink(onClick = { open = false }) { Text("Annuler") } })
}
