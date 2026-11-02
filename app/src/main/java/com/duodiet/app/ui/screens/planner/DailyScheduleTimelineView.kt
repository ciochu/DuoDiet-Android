package com.duodiet.app.ui.screens.planner

import android.content.Intent
import android.provider.CalendarContract
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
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
import com.duodiet.app.data.model.*
import com.duodiet.app.data.repository.AppSettingsRepository
import com.duodiet.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun DailyScheduleTimelineView(
    weeklySchedule: WeeklySchedule,
    mealPlans: List<MealPlan>,
    pantryItems: List<PantryItem>,
    settingsRepo: AppSettingsRepository,
    onSaveDayOverride: (String, DaySchedule) -> Unit,
    onSaveWeeklyTemplate: (WeeklySchedule) -> Unit,
    onAddMissingToShoppingList: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val calendar = remember { Calendar.getInstance() }
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }

    val todayStr = remember { dateFormat.format(Date()) }

    var selectedDayOffset by remember { mutableIntStateOf(0) } // 0 = dzisiaj, 1 = jutro, 2 = pojutrze itd.
    var showEditDialog by remember { mutableStateOf(false) }

    // Obliczenie aktualnie wybranej daty i dnia tygodnia (1 = Poniedziałek ... 7 = Niedziela)
    val activeCalendar = remember(selectedDayOffset) {
        Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, selectedDayOffset) }
    }
    val activeDate = remember(selectedDayOffset) { dateFormat.format(activeCalendar.time) }
    val activeDayOfWeek = remember(selectedDayOffset) {
        val calDow = activeCalendar.get(Calendar.DAY_OF_WEEK)
        // Calendar.MONDAY = 2, SUNDAY = 1 -> konwersja na 1 = Poniedziałek ... 7 = Niedziela
        if (calDow == Calendar.SUNDAY) 7 else calDow - 1
    }

    val daySchedule = remember(weeklySchedule, activeDate, activeDayOfWeek) {
        weeklySchedule.getScheduleFor(activeDate, activeDayOfWeek)
    }

    // Garmin weryfikacja
    val garminConnected by settingsRepo.garminConnected.collectAsState()
    val garminWorkoutVerified by settingsRepo.garminTodayWorkoutVerified.collectAsState()
    val garminWorkoutDetails by settingsRepo.garminTodayWorkoutDetails.collectAsState()

    // Sprawdzenie posiłku na kolejny dzień i brakujących składników w lodówce
    val nextDayCalendar = remember(selectedDayOffset) {
        Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, selectedDayOffset + 1) }
    }
    val nextDateStr = remember(selectedDayOffset) { dateFormat.format(nextDayCalendar.time) }

    val nextDayMealPlan = remember(mealPlans, nextDateStr) {
        mealPlans.firstOrNull { it.date == nextDateStr } ?: mealPlans.firstOrNull()
    }

    val missingIngredients = remember(nextDayMealPlan, pantryItems) {
        if (nextDayMealPlan == null) emptyList()
        else {
            nextDayMealPlan.baseIngredients.filter { ing ->
                pantryItems.none { item ->
                    item.name.contains(ing.name, ignoreCase = true) || ing.name.contains(item.name, ignoreCase = true)
                }
            }.map { it.name }
        }
    }

    // Dodanie do Kalendarza Google
    fun exportToGoogleCalendar() {
        try {
            val intent = Intent(Intent.ACTION_INSERT)
                .setData(CalendarContract.Events.CONTENT_URI)
                .putExtra(CalendarContract.Events.TITLE, "DuoDiet: Harmonogram Posiłków & Treningu ($activeDate)")
                .putExtra(
                    CalendarContract.Events.DESCRIPTION,
                    "Harmonogram DuoDiet na $activeDate:\n" +
                            "• Śniadanie: ${daySchedule.breakfastTime}\n" +
                            "• Lunch: ${daySchedule.lunchTime}\n" +
                            "• Obiad: ${daySchedule.dinnerTime} (${nextDayMealPlan?.recipeTitle ?: "Garnek DuoDiet"})\n" +
                            (if (daySchedule.hasWorkout) "• Trening: ${daySchedule.workoutTime} (${daySchedule.workoutType}, ${daySchedule.workoutDurationMin} min)\n" else "") +
                            "• Kolacja: ${daySchedule.supperTime}"
                )
                .putExtra(CalendarContract.Events.EVENT_LOCATION, "Dom / Kuchnia")
            context.startActivity(intent)
            Toast.makeText(context, "Otwarto Kalendarz Google!", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(context, "Nie udało się otworzyć kalendarza: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        item { Spacer(modifier = Modifier.height(2.dp)) }

        // Pasek wyboru dni (Dzisiaj, Jutro, +2, +3, +4 ...)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = CardDefaults.outlinedCardBorder()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Harmonogram Dnia: $activeDate",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Slate900
                        )

                        TextButton(onClick = { showEditDialog = true }) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Modyfikuj", fontSize = 12.sp, color = Emerald700, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val offsets = listOf(0 to "Dzisiaj", 1 to "Jutro", 2 to "Pojutrze", 3 to "+3 dni", 4 to "+4 dni", 5 to "+5 dni", 6 to "+6 dni")
                        items(offsets) { (offset, label) ->
                            val isSel = selectedDayOffset == offset
                            FilterChip(
                                selected = isSel,
                                onClick = { selectedDayOffset = offset },
                                label = { Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Emerald600,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }
        }

        // KARTA INTELIGENTNEGO PRZYPOMNIENIA O ZAKUPACH (Braki w lodówce na kolejny dzień)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (missingIngredients.isNotEmpty()) Color(0xFFFEF3C7) else Emerald50
                ),
                border = CardDefaults.outlinedCardBorder()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (missingIngredients.isNotEmpty()) Color(0xFFF59E0B) else Emerald600),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (missingIngredients.isNotEmpty()) Icons.Filled.ShoppingBag else Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (missingIngredients.isNotEmpty()) "Przypomnienie o zakupach na jutro" else "Lodówka zaopatrzona na jutro!",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (missingIngredients.isNotEmpty()) Color(0xFF92400E) else Emerald900
                                )
                                Text(
                                    text = "Godzina zakupów w harmonogramie: ${daySchedule.shoppingTime}",
                                    fontSize = 11.sp,
                                    color = Slate600
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (missingIngredients.isNotEmpty()) {
                        Text(
                            text = "Do dania '${nextDayMealPlan?.recipeTitle ?: "Danie"}' brakuje w lodówce: ${missingIngredients.joinToString(", ")}",
                            fontSize = 12.sp,
                            color = Color(0xFF78350F),
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        Button(
                            onClick = {
                                onAddMissingToShoppingList(missingIngredients)
                                Toast.makeText(context, "Dodano ${missingIngredients.size} brakujących składników do listy zakupów!", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706))
                        ) {
                            Icon(Icons.Filled.AddShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Dodaj brakujące do Listy Zakupów", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text(
                            text = "Wszystkie składniki do jutrzejszego obiadu w garnku znajdują się w Twojej lodówce.",
                            fontSize = 12.sp,
                            color = Emerald800
                        )
                    }
                }
            }
        }

        // OŚ CZASU DNIA (TIMELINE)
        item {
            Text("Oś czasu dnia (Posiłki & Trening)", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Slate900)
        }

        // 1. Śniadanie
        item {
            ScheduleTimelineItem(
                time = daySchedule.breakfastTime,
                title = "Śniadanie",
                subtitle = "Poranna dawka energii, białko i węglowodany",
                icon = Icons.Filled.WbSunny,
                iconBg = Color(0xFFFEF08A),
                iconTint = Color(0xFFCA8A04)
            )
        }

        // 2. Drugie śniadanie / Lunch
        item {
            ScheduleTimelineItem(
                time = daySchedule.lunchTime,
                title = "Drugie Śniadanie / Lunch",
                subtitle = "Lekki posiłek w ciągu dnia",
                icon = Icons.Filled.Restaurant,
                iconBg = Slate100,
                iconTint = Slate700
            )
        }

        // 3. Obiad (Garnek DuoDiet)
        item {
            ScheduleTimelineItem(
                time = daySchedule.dinnerTime,
                title = "Główny Obiad (Garnek DuoDiet)",
                subtitle = nextDayMealPlan?.recipeTitle ?: "Wspólne gotowanie w jednym garnku",
                icon = Icons.Filled.SoupKitchen,
                iconBg = Emerald100,
                iconTint = Emerald700,
                badge = "Jednogarnkowy"
            )
        }

        // 4. Przypomnienie o zakupach (jeśli są braki)
        if (missingIngredients.isNotEmpty()) {
            item {
                ScheduleTimelineItem(
                    time = daySchedule.shoppingTime,
                    title = "Czas na zakupy",
                    subtitle = "Uzupełnij brakujące składniki na kolejny dzień",
                    icon = Icons.Filled.ShoppingCart,
                    iconBg = Color(0xFFFED7AA),
                    iconTint = Color(0xFFEA580C)
                )
            }
        }

        // 5. Trening (jeśli zaplanowany na ten dzień)
        if (daySchedule.hasWorkout) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = if (garminWorkoutVerified) Teal50 else Color.White),
                    border = BorderStroke(1.dp, if (garminWorkoutVerified) Teal600 else Slate200)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Teal100()),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.FitnessCenter, contentDescription = null, tint = Teal600, modifier = Modifier.size(20.dp))
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(daySchedule.workoutTime, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Teal600)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            color = Teal50,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "${daySchedule.workoutDurationMin} min",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Teal600,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Trening: ${daySchedule.workoutType}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = Slate900
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Sprawdzanie z Garminem
                        if (garminWorkoutVerified) {
                            Surface(
                                color = Emerald100,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Emerald700, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = garminWorkoutDetails ?: "Zweryfikowano z Garmin Connect: Trening zaliczony!",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Emerald900
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (garminConnected) "Garmin połączony" else "Połącz Garmin w Ustawieniach",
                                    fontSize = 11.sp,
                                    color = Slate500
                                )

                                OutlinedButton(
                                    onClick = {
                                        val res = settingsRepo.verifyGarminWorkoutToday()
                                        Toast.makeText(context, res.second, Toast.LENGTH_LONG).show()
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Sprawdź z Garminem", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Kolacja
        item {
            ScheduleTimelineItem(
                time = daySchedule.supperTime,
                title = "Kolacja",
                subtitle = "Lekkostrawny posiłek regeneracyjny przed snem",
                icon = Icons.Filled.NightsStay,
                iconBg = Color(0xFFE0E7FF),
                iconTint = Color(0xFF4338CA)
            )
        }

        // PRZYCISKI INTEGRACJI (Google Calendar & Edycja)
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = CardDefaults.outlinedCardBorder()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Integracja z Kalendarzem Google", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Slate900)
                    Text("Synchronizuj posiłki, zakupy i treningi ze swoim kontem Google:", fontSize = 11.sp, color = Slate500)
                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = { exportToGoogleCalendar() },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Slate900)
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Dodaj harmonogram do Kalendarza Google", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        EditScheduleDialog(
            currentSchedule = weeklySchedule,
            activeDate = activeDate,
            activeDayOfWeek = activeDayOfWeek,
            onDismiss = { showEditDialog = false },
            onSaveDayOverride = onSaveDayOverride,
            onSaveWeeklyTemplate = onSaveWeeklyTemplate
        )
    }
}

@Composable
fun Teal100(): Color = Color(0xFFCCFBF1)

@Composable
fun ScheduleTimelineItem(
    time: String,
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconBg: Color,
    iconTint: Color,
    badge: String? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(time, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Emerald700)
                    if (badge != null) {
                        Surface(
                            color = Emerald50,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(badge, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Emerald700, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                    }
                }
                Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Slate900)
                Text(subtitle, fontSize = 11.sp, color = Slate500)
            }
        }
    }
}
