package com.duodiet.app.ui.screens.fridge

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duodiet.app.data.model.PantryItem
import com.duodiet.app.ui.theme.*

private val PANTRY_CATEGORIES = listOf(
    "veggies_fruits" to "🥦 Warzywa i owoce",
    "dairy_eggs" to "🥛 Nabiał i jaja",
    "meat_fish" to "🍗 Mięso i ryby",
    "dry_grains" to "🌾 Sypkie",
    "bread_bakery" to "🍞 Pieczywo",
    "canned_jars" to "🥫 Konserwy",
    "fats_sauces" to "🫒 Tłuszcze i sosy",
    "frozen" to "🧊 Mrożonki",
    "sweets_snacks" to "🍫 Przekąski"
)

private val UNITS = listOf("szt", "g", "kg", "ml", "l", "opak")

/** Dialog dodawania produktu do lodówki / spiżarni. */
@Composable
fun AddPantryItemDialog(
    onAdd: (PantryItem) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("1") }
    var unit by remember { mutableStateOf("szt") }
    var category by remember { mutableStateOf("veggies_fruits") }
    var expiresAt by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Dodaj do lodówki", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nazwa produktu") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { v -> amount = v.filter { it.isDigit() || it == '.' || it == ',' }.take(7) },
                        label = { Text("Ilość") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.width(100.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(UNITS) { u ->
                            FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u, fontSize = 12.sp) })
                        }
                    }
                }
                Text("Kategoria", fontSize = 12.sp, color = Slate600, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PANTRY_CATEGORIES) { (key, label) ->
                        FilterChip(selected = category == key, onClick = { category = key }, label = { Text(label, fontSize = 12.sp) })
                    }
                }
                OutlinedTextField(
                    value = expiresAt,
                    onValueChange = { v -> expiresAt = v.filter { it.isDigit() || it == '-' }.take(10) },
                    label = { Text("Data ważności (RRRR-MM-DD, opcjonalnie)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onAdd(
                        PantryItem(
                            name = name.trim(),
                            amount = amount.replace(',', '.').toDoubleOrNull() ?: 1.0,
                            unit = unit,
                            category = category,
                            expiresAt = expiresAt.takeIf { Regex("""\d{4}-\d{2}-\d{2}""").matches(it) }
                        )
                    )
                },
                enabled = name.isNotBlank(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
            ) { Text("Dodaj") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Anuluj", color = Slate600) } }
    )
}
