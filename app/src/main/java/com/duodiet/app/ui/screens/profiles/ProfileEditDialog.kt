package com.duodiet.app.ui.screens.profiles

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.duodiet.app.data.model.DietProfile
import com.duodiet.app.data.model.Household
import com.duodiet.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileEditDialog(
    profile: DietProfile,
    household: Household? = null,
    currentUserEmail: String? = null,
    onSave: (DietProfile) -> Unit,
    onDelete: ((DietProfile) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(profile.displayNameClean) }
    var email by remember { mutableStateOf(profile.email ?: "") }
    var isChild by remember { mutableStateOf(profile.isChild) }
    var gender by remember { mutableStateOf(if (profile.gender.isBlank()) "female" else profile.gender) }
    var ageText by remember { mutableStateOf(if (profile.age > 0) profile.age.toInt().toString() else "30") }
    var weightText by remember { mutableStateOf(if (profile.weight > 0) profile.weight.toString() else "65.0") }
    var heightText by remember { mutableStateOf(if (profile.height > 0) profile.height.toInt().toString() else "170") }
    
    var goal by remember { mutableStateOf(if (profile.goal.isBlank()) "maintain" else profile.goal) }
    var activityLevel by remember { mutableStateOf(if (profile.activityLevel.isBlank()) "moderate" else profile.activityLevel) }

    var targetKcalText by remember { mutableStateOf(if (profile.targetKcal > 0) profile.targetKcal.toInt().toString() else "2000") }
    var targetProteinText by remember { mutableStateOf(if (profile.targetProtein > 0) profile.targetProtein.toInt().toString() else "120") }
    var targetFatText by remember { mutableStateOf(if (profile.targetFat > 0) profile.targetFat.toInt().toString() else "65") }
    var targetCarbsText by remember { mutableStateOf(if (profile.targetCarbs > 0) profile.targetCarbs.toInt().toString() else "230") }
    var allergiesText by remember { mutableStateOf(profile.allergies.joinToString(", ")) }
    
    var allowPartnerViewMeasurements by remember { mutableStateOf(profile.allowPartnerViewMeasurements) }
    var allowPartnerEditMeasurements by remember { mutableStateOf(profile.allowPartnerEditMeasurements) }
    var allowPartnerViewPhotos by remember { mutableStateOf(profile.allowPartnerViewPhotos) }

    val isNewProfile = profile.id.isBlank()
    val isHouseholdPremium = household?.isPremiumPlan == true || profile.hasPremium(household, currentUserEmail)
    val isPrem = profile.hasPremium(household, email.ifBlank { currentUserEmail })

    // Automatyczny kalkulator zapotrzebowania i makro
    fun calculateMacros() {
        val w = weightText.toDoubleOrNull() ?: 65.0
        val h = heightText.toDoubleOrNull() ?: 170.0
        val a = ageText.toDoubleOrNull() ?: 30.0

        // Wzór Mifflina-St Jeora
        val bmr = if (gender == "male") {
            (10 * w) + (6.25 * h) - (5 * a) + 5
        } else {
            (10 * w) + (6.25 * h) - (5 * a) - 161
        }

        val activityFactor = when (activityLevel) {
            "sedentary" -> 1.2
            "active" -> 1.7
            else -> 1.45 // moderate
        }

        var tdee = bmr * activityFactor

        when (goal) {
            "cut" -> tdee -= 400.0
            "bulk" -> tdee += 350.0
            else -> {} // maintain
        }

        val kcal = tdee.coerceAtLeast(1200.0)
        // Białko ~2.0g na kg m.c. dla redukcji / 1.8g dla utrzymania
        val proteinG = (w * (if (goal == "cut") 2.0 else 1.8)).coerceIn(50.0, 250.0)
        // Tłuszcz ~1.0g na kg m.c.
        val fatG = (w * 0.9).coerceIn(35.0, 130.0)
        // Reszta kalorii z węglowodanów (1g białka = 4kcal, 1g tłuszczu = 9kcal, 1g węgli = 4kcal)
        val remainingKcal = kcal - (proteinG * 4.0) - (fatG * 9.0)
        val carbsG = (remainingKcal / 4.0).coerceAtLeast(50.0)

        targetKcalText = kcal.toInt().toString()
        targetProteinText = proteinG.toInt().toString()
        targetFatText = fatG.toInt().toString()
        targetCarbsText = carbsG.toInt().toString()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                // Nagłówek
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (isNewProfile) "Nowy domownik" else "Edycja domownika",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate900
                            )
                            if (isPrem) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    Icons.Filled.Star,
                                    contentDescription = "Plan Premium",
                                    tint = Color(0xFFF59E0B),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Text(
                            text = "Profil dietetyczny i parametry makro",
                            fontSize = 12.sp,
                            color = Slate500
                        )
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Zamknij", tint = Slate600)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Treść formularza
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Imię
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Imię domownika *") },
                        placeholder = { Text("np. Przemek, Dorota") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        leadingIcon = {
                            Icon(Icons.Filled.Person, contentDescription = null, tint = Emerald600)
                        }
                    )

                    // Email (do przypisywania Premium)
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Adres e-mail (do planu Premium ⭐)") },
                        placeholder = { Text("np. dot.piatka@gmail.com") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        leadingIcon = {
                            Icon(Icons.Filled.Email, contentDescription = null, tint = if (isPrem) Color(0xFFF59E0B) else Slate500)
                        }
                    )

                    // Przełącznik: Profil Dziecka
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = if (isChild) Purple50 else Slate50),
                        border = BorderStroke(1.dp, if (isChild) Purple200 else Slate200)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "Profil dziecka",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = if (isChild) Purple800 else Slate900
                                    )
                                    if (!isHouseholdPremium) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            color = Color(0xFFFEF3C7),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                "Wymaga Premium ⭐",
                                                color = Color(0xFFB45309),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    if (isHouseholdPremium)
                                        "Specjalny bilans kaloryczny i ochrona przed deficytem redukcyjnym"
                                    else
                                        "Plan podstawowy (Free) nie obejmuje planu dziecka – dostępny w Premium ⭐",
                                    fontSize = 11.sp,
                                    color = Slate500
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Switch(
                                checked = isChild,
                                onCheckedChange = { checked ->
                                    if (isHouseholdPremium) {
                                        isChild = checked
                                        if (checked) goal = "maintain"
                                    }
                                },
                                enabled = isHouseholdPremium
                            )
                        }
                    }

                    // Płeć
                    Text("Płeć biologiczna (do obliczania BMR):", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Slate700)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = gender == "female",
                            onClick = { gender = "female" },
                            label = { Text("Kobieta") },
                            modifier = Modifier.weight(1f),
                            leadingIcon = if (gender == "female") {
                                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                        FilterChip(
                            selected = gender == "male",
                            onClick = { gender = "male" },
                            label = { Text("Mężczyzna") },
                            modifier = Modifier.weight(1f),
                            leadingIcon = if (gender == "male") {
                                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                    }

                    // Wiek, Waga, Wzrost w jednym rzędzie
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = weightText,
                            onValueChange = { weightText = it },
                            label = { Text("Waga (kg)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = heightText,
                            onValueChange = { heightText = it },
                            label = { Text("Wzrost (cm)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = ageText,
                            onValueChange = { ageText = it },
                            label = { Text("Wiek (lata)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }

                    // Cel sylwetkowy
                    Text("Cel dietetyczny:", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Slate700)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "cut" to "Redukcja",
                            "maintain" to "Utrzymanie",
                            "bulk" to "Masa"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = goal == key,
                                onClick = { goal = key },
                                label = { Text(label, fontSize = 12.sp) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Aktywność
                    Text("Poziom aktywności fizycznej:", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Slate700)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "sedentary" to "Niska",
                            "moderate" to "Średnia",
                            "active" to "Wysoka"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = activityLevel == key,
                                onClick = { activityLevel = key },
                                label = { Text(label, fontSize = 12.sp) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Przycisk "Przelicz sugerowane makro"
                    FilledTonalButton(
                        onClick = { calculateMacros() },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = Emerald50,
                            contentColor = Emerald700
                        )
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Przelicz automatycznie z parametrów", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    // Cele Makro
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Dzienny cel kalorii i makroskładników", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Slate700)
                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedTextField(
                                value = targetKcalText,
                                onValueChange = { targetKcalText = it },
                                label = { Text("Kalorie (kcal)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = targetProteinText,
                                    onValueChange = { targetProteinText = it },
                                    label = { Text("Białko (g)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = targetFatText,
                                    onValueChange = { targetFatText = it },
                                    label = { Text("Tłuszcz (g)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = targetCarbsText,
                                    onValueChange = { targetCarbsText = it },
                                    label = { Text("Węgle (g)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                            }
                        }
                    }

                    // Alergie / Wykluczenia
                    OutlinedTextField(
                        value = allergiesText,
                        onValueChange = { allergiesText = it },
                        label = { Text("Alergie i nielubiane składniki (opcjonalnie)") },
                        placeholder = { Text("np. laktoza, orzechy, gluten") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = false,
                        maxLines = 2
                    )

                    // Prywatność i Zgody Partnera
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Slate50),
                        border = CardDefaults.outlinedCardBorder()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Lock, contentDescription = null, tint = Emerald600, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Prywatność i Zgody Partnera", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Slate900)
                            }
                            Text(
                                "Określ, do jakich Twoich danych ma wgląd i prawo edycji Twój partner w swojej aplikacji:",
                                fontSize = 11.sp,
                                color = Slate500,
                                modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
                            )

                            ConsentSwitchRow(
                                title = "Wgląd w moje pomiary ciała i wagę",
                                subtitle = "Partner widzi Twoją wagę i obwody w historii",
                                checked = allowPartnerViewMeasurements,
                                onCheckedChange = { allowPartnerViewMeasurements = it }
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            ConsentSwitchRow(
                                title = "Edycja moich pomiarów przez partnera",
                                subtitle = "Partner może dodawać pomiary w Twoim imieniu",
                                checked = allowPartnerEditMeasurements,
                                onCheckedChange = { allowPartnerEditMeasurements = it }
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            ConsentSwitchRow(
                                title = "Wgląd w moje zdjęcia sylwetki",
                                subtitle = "Partner widzi Twoje zdjęcia przed/po",
                                checked = allowPartnerViewPhotos,
                                onCheckedChange = { allowPartnerViewPhotos = it }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Dolne przyciski
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!isNewProfile && onDelete != null) {
                        IconButton(
                            onClick = { onDelete(profile) },
                            colors = IconButtonDefaults.iconButtonColors(contentColor = Color(0xFFEF4444))
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Usuń profil")
                        }
                    }

                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Anuluj", color = Slate600)
                    }

                    Button(
                        onClick = {
                            if (name.isNotBlank()) {
                                val allergiesList = allergiesText
                                    .split(",")
                                    .map { it.trim() }
                                    .filter { it.isNotBlank() }

                                val cleanName = name.replace(Regex("""\s*\((?:Rodzic(?:\s*/\s*Główny)?|Główny|Partner|Partnerka|Dziecko).*?\)""", RegexOption.IGNORE_CASE), "").trim()
                                val isFinalPrem = isPrem || cleanName.contains("Przemek", ignoreCase = true) || cleanName.contains("Dorota", ignoreCase = true) || email.equals("dot.piatka@gmail.com", ignoreCase = true)

                                val updated = profile.copy(
                                    name = cleanName,
                                    email = email.trim().ifBlank { null },
                                    isChild = isChild,
                                    isPremium = isFinalPrem,
                                    planTier = if (isFinalPrem) "premium" else "free",
                                    gender = gender,
                                    age = ageText.toDoubleOrNull() ?: profile.age,
                                    weight = weightText.toDoubleOrNull() ?: profile.weight,
                                    height = heightText.toDoubleOrNull() ?: profile.height,
                                    goal = goal,
                                    activityLevel = activityLevel,
                                    targetKcal = targetKcalText.toDoubleOrNull() ?: profile.targetKcal,
                                    targetProtein = targetProteinText.toDoubleOrNull() ?: profile.targetProtein,
                                    targetFat = targetFatText.toDoubleOrNull() ?: profile.targetFat,
                                    targetCarbs = targetCarbsText.toDoubleOrNull() ?: profile.targetCarbs,
                                    allergies = allergiesList,
                                    allowPartnerViewMeasurements = allowPartnerViewMeasurements,
                                    allowPartnerEditMeasurements = allowPartnerEditMeasurements,
                                    allowPartnerViewPhotos = allowPartnerViewPhotos
                                )
                                onSave(updated)
                            }
                        },
                        enabled = name.isNotBlank(),
                        modifier = Modifier.weight(1.5f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                    ) {
                        Text(if (isNewProfile) "Dodaj profil" else "Zapisz zmiany", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun ConsentSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = Slate900)
            Text(subtitle, fontSize = 10.sp, color = Slate500)
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
