package com.duodiet.app.ui.screens.planner

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.duodiet.app.data.model.DaySchedule
import com.duodiet.app.data.model.WeeklySchedule
import com.duodiet.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditScheduleDialog(
    currentSchedule: WeeklySchedule,
    activeDate: String,
    activeDayOfWeek: Int,
    onDismiss: () -> Unit,
    onSaveDayOverride: (String, DaySchedule) -> Unit,
    onSaveWeeklyTemplate: (WeeklySchedule) -> Unit
) {
    val context = LocalContext.current
    val currentDaySchedule = remember { currentSchedule.getScheduleFor(activeDate, activeDayOfWeek) }

    // Tryb zapisu: tylko ten pojedynczy dzień czy cały szablon tygodnia
    var applyToEntireWeek by remember { mutableStateOf(false) }

    var breakfastTime by remember { mutableStateOf(currentDaySchedule.breakfastTime) }
    var lunchTime by remember { mutableStateOf(currentDaySchedule.lunchTime) }
    var dinnerTime by remember { mutableStateOf(currentDaySchedule.dinnerTime) }
    var supperTime by remember { mutableStateOf(currentDaySchedule.supperTime) }

    // Trening
    var hasWorkout by remember { mutableStateOf(currentDaySchedule.hasWorkout) }
    var workoutTime by remember { mutableStateOf(currentDaySchedule.workoutTime) }
    var workoutType by remember { mutableStateOf(currentDaySchedule.workoutType) }
    var workoutDuration by remember { mutableIntStateOf(currentDaySchedule.workoutDurationMin) }

    // Dni treningowe w tygodniu (1=Pon, 2=Wt, ..., 7=Ndz)
    var trainingDays by remember {
        mutableStateOf(
            setOfNotNull(
                if (currentSchedule.monday.hasWorkout) 1 else null,
                if (currentSchedule.tuesday.hasWorkout) 2 else null,
                if (currentSchedule.wednesday.hasWorkout) 3 else null,
                if (currentSchedule.thursday.hasWorkout) 4 else null,
                if (currentSchedule.friday.hasWorkout) 5 else null,
                if (currentSchedule.saturday.hasWorkout) 6 else null,
                if (currentSchedule.sunday.hasWorkout) 7 else null
            )
        )
    }

    var shoppingTime by remember { mutableStateOf(currentDaySchedule.shoppingTime) }
    var notifyMeals by remember { mutableStateOf(currentDaySchedule.notifyMeals) }
    var notifyWorkout by remember { mutableStateOf(currentDaySchedule.notifyWorkout) }
    var notifyShopping by remember { mutableStateOf(currentDaySchedule.notifyShopping) }

    val workoutTypes = listOf("Siłowy", "Bieganie", "Cardio / Interwały", "Pilates / Joga", "Spacer w parze", "Rower", "Basen")
    val daysLabels = listOf(1 to "Pon", 2 to "Wt", 3 to "Śr", 4 to "Czw", 5 to "Pt", 6 to "Sob", 7 to "Ndz")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Emerald100),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, tint = Emerald700, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Edycja Harmonogramu",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Slate900
                            )
                            Text(
                                text = "Posiłki, treningi i zakupy",
                                fontSize = 11.sp,
                                color = Slate500
                            )
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Zamknij", tint = Slate500)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Wybór zasięgu edycji: ten dzień vs cały tydzień
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Slate50),
                        border = CardDefaults.outlinedCardBorder()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (applyToEntireWeek) "Zastosuj dla całego tygodnia" else "Zastosuj tylko dla: $activeDate",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = Slate900
                                )
                                Text(
                                    text = if (applyToEntireWeek) "Zmienia domyślne godziny w całym tygodniu" else "Zmienia godziny tylko dla tego konkretnego dnia",
                                    fontSize = 11.sp,
                                    color = Slate500
                                )
                            }
                            Switch(
                                checked = applyToEntireWeek,
                                onCheckedChange = { applyToEntireWeek = it }
                            )
                        }
                    }

                    // Sekcja Godzin Posiłków
                    Text("Godziny posiłków", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Slate800)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = breakfastTime,
                            onValueChange = { breakfastTime = it },
                            label = { Text("Śniadanie") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp)
                        )

                        OutlinedTextField(
                            value = lunchTime,
                            onValueChange = { lunchTime = it },
                            label = { Text("Lunch") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = dinnerTime,
                            onValueChange = { dinnerTime = it },
                            label = { Text("Obiad (Garnek)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp)
                        )

                        OutlinedTextField(
                            value = supperTime,
                            onValueChange = { supperTime = it },
                            label = { Text("Kolacja") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp)
                        )
                    }

                    // Sekcja Treningów
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = if (hasWorkout) Teal50 else Slate50),
                        border = CardDefaults.outlinedCardBorder()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.FitnessCenter, contentDescription = null, tint = Teal600, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Trening w ten dzień", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Slate900)
                                }
                                Switch(
                                    checked = hasWorkout,
                                    onCheckedChange = { hasWorkout = it }
                                )
                            }

                            if (hasWorkout) {
                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = workoutTime,
                                        onValueChange = { workoutTime = it },
                                        label = { Text("Godzina treningu") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp)
                                    )

                                    OutlinedTextField(
                                        value = "$workoutDuration min",
                                        onValueChange = {
                                            val digits = it.filter { c -> c.isDigit() }
                                            workoutDuration = digits.toIntOrNull() ?: 60
                                        },
                                        label = { Text("Czas trwania") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Rodzaj treningu:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Slate700)
                                Spacer(modifier = Modifier.height(6.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    workoutTypes.take(4).forEach { type ->
                                        val isSel = workoutType == type
                                        FilterChip(
                                            selected = isSel,
                                            onClick = { workoutType = type },
                                            label = { Text(type, fontSize = 11.sp) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = Teal600,
                                                selectedLabelColor = Color.White
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Dni treningowe w tygodniu (W które dni trenujesz)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = CardDefaults.outlinedCardBorder()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Dni treningowe w tygodniu (nie musisz codziennie):", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Slate900)
                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                daysLabels.forEach { (dInt, dLabel) ->
                                    val isTraining = trainingDays.contains(dInt)
                                    FilterChip(
                                        selected = isTraining,
                                        onClick = {
                                            trainingDays = if (isTraining) trainingDays - dInt else trainingDays + dInt
                                        },
                                        label = { Text(dLabel, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Emerald600,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // Godzina Zakupów i Przypomnienia
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Slate50),
                        border = CardDefaults.outlinedCardBorder()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.ShoppingCart, contentDescription = null, tint = Emerald600, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Inteligentne zakupy & przypomnienia", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Slate900)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Aplikacja sprawdza lodówkę pod kątem dań na kolejny dzień i wysyła alert o brakach.",
                                fontSize = 11.sp,
                                color = Slate600
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedTextField(
                                value = shoppingTime,
                                onValueChange = { shoppingTime = it },
                                label = { Text("Godzina przypomnienia o zakupach") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Przyciski zapisu
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Anuluj")
                    }

                    Button(
                        onClick = {
                            val updatedDay = DaySchedule(
                                dayOfWeek = activeDayOfWeek,
                                specificDate = if (applyToEntireWeek) null else activeDate,
                                breakfastTime = breakfastTime.trim(),
                                lunchTime = lunchTime.trim(),
                                dinnerTime = dinnerTime.trim(),
                                supperTime = supperTime.trim(),
                                hasWorkout = hasWorkout,
                                workoutTime = workoutTime.trim(),
                                workoutType = workoutType,
                                workoutDurationMin = workoutDuration,
                                shoppingTime = shoppingTime.trim(),
                                notifyMeals = notifyMeals,
                                notifyWorkout = notifyWorkout,
                                notifyShopping = notifyShopping
                            )

                            if (applyToEntireWeek) {
                                // Zastosuj dla szablonu tygodniowego
                                val newSched = currentSchedule.copy(
                                    monday = currentSchedule.monday.copy(
                                        breakfastTime = breakfastTime, lunchTime = lunchTime, dinnerTime = dinnerTime, supperTime = supperTime,
                                        hasWorkout = trainingDays.contains(1), workoutTime = workoutTime, workoutType = workoutType
                                    ),
                                    tuesday = currentSchedule.tuesday.copy(
                                        breakfastTime = breakfastTime, lunchTime = lunchTime, dinnerTime = dinnerTime, supperTime = supperTime,
                                        hasWorkout = trainingDays.contains(2), workoutTime = workoutTime, workoutType = workoutType
                                    ),
                                    wednesday = currentSchedule.wednesday.copy(
                                        breakfastTime = breakfastTime, lunchTime = lunchTime, dinnerTime = dinnerTime, supperTime = supperTime,
                                        hasWorkout = trainingDays.contains(3), workoutTime = workoutTime, workoutType = workoutType
                                    ),
                                    thursday = currentSchedule.thursday.copy(
                                        breakfastTime = breakfastTime, lunchTime = lunchTime, dinnerTime = dinnerTime, supperTime = supperTime,
                                        hasWorkout = trainingDays.contains(4), workoutTime = workoutTime, workoutType = workoutType
                                    ),
                                    friday = currentSchedule.friday.copy(
                                        breakfastTime = breakfastTime, lunchTime = lunchTime, dinnerTime = dinnerTime, supperTime = supperTime,
                                        hasWorkout = trainingDays.contains(5), workoutTime = workoutTime, workoutType = workoutType
                                    ),
                                    saturday = currentSchedule.saturday.copy(
                                        breakfastTime = breakfastTime, lunchTime = lunchTime, dinnerTime = dinnerTime, supperTime = supperTime,
                                        hasWorkout = trainingDays.contains(6), workoutTime = workoutTime, workoutType = workoutType
                                    ),
                                    sunday = currentSchedule.sunday.copy(
                                        breakfastTime = breakfastTime, lunchTime = lunchTime, dinnerTime = dinnerTime, supperTime = supperTime,
                                        hasWorkout = trainingDays.contains(7), workoutTime = workoutTime, workoutType = workoutType
                                    )
                                )
                                onSaveWeeklyTemplate(newSched)
                                Toast.makeText(context, "Zaktualizowano harmonogram całego tygodnia!", Toast.LENGTH_SHORT).show()
                            } else {
                                onSaveDayOverride(activeDate, updatedDay)
                                Toast.makeText(context, "Zapisano harmonogram dla $activeDate!", Toast.LENGTH_SHORT).show()
                            }
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Zapisz", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
