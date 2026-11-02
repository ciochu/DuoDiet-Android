package com.duodiet.app.ui.screens.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.SoupKitchen
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duodiet.app.data.model.MealPlan
import com.duodiet.app.ui.components.MacroBadge
import com.duodiet.app.ui.components.MemberPortionCard
import com.duodiet.app.ui.components.PotSummaryBanner
import com.duodiet.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlannerScreen(
    mealPlan: MealPlan?,
    weeklySchedule: com.duodiet.app.data.model.WeeklySchedule,
    mealPlans: List<MealPlan>,
    pantryItems: List<com.duodiet.app.data.model.PantryItem>,
    settingsRepo: com.duodiet.app.data.repository.AppSettingsRepository,
    onOpenAiChat: (String) -> Unit,
    onSaveDayOverride: (String, com.duodiet.app.data.model.DaySchedule) -> Unit,
    onSaveWeeklyTemplate: (com.duodiet.app.data.model.WeeklySchedule) -> Unit,
    onAddMissingToShoppingList: (List<String>) -> Unit,
    onStartCooking: ((MealPlan) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var portionsState by remember(mealPlan) {
        mutableStateOf(mealPlan?.portions ?: emptyList())
    }
    var selectedPlannerTab by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        ) {
                            Text(
                                text = if (selectedPlannerTab == 0) "Planer Wspólnego Gotowania" else "Harmonogram Dnia & Treningi",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Slate900
                            )
                            Text(
                                text = if (selectedPlannerTab == 0) "Jeden garnek • Różne porcje i makro" else "Posiłki, zakupy i treningi z Garminem",
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate500
                            )
                        }

                        FilledTonalButton(
                            onClick = { onOpenAiChat("Dopasuj proporcje dzisiejszego obiadu w garnku") },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Emerald50,
                                contentColor = Emerald700
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "AI Optym.",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    // Zakładki: Garnek & Porcje vs Harmonogram Dnia
                    PrimaryTabRow(
                        selectedTabIndex = selectedPlannerTab,
                        containerColor = MaterialTheme.colorScheme.background,
                        contentColor = Emerald700
                    ) {
                        Tab(
                            selected = selectedPlannerTab == 0,
                            onClick = { selectedPlannerTab = 0 },
                            text = { Text("🍲 Garnek & Porcje", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        )
                        Tab(
                            selected = selectedPlannerTab == 1,
                            onClick = { selectedPlannerTab = 1 },
                            text = { Text("⏰ Harmonogram Dnia", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        if (selectedPlannerTab == 1) {
            DailyScheduleTimelineView(
                weeklySchedule = weeklySchedule,
                mealPlans = mealPlans,
                pantryItems = pantryItems,
                settingsRepo = settingsRepo,
                onSaveDayOverride = onSaveDayOverride,
                onSaveWeeklyTemplate = onSaveWeeklyTemplate,
                onAddMissingToShoppingList = onAddMissingToShoppingList,
                modifier = Modifier.padding(innerPadding)
            )
        } else {
            if (mealPlan == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Brak zaplanowanego posiłku na dziś", color = Slate500)
                }
            } else {
                LazyColumn(
                    modifier = modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                // Nagłówek Garnka
                PotSummaryBanner(
                    title = mealPlan.recipeTitle,
                    potSummary = mealPlan.potSummary.ifBlank { "Przygotuj wszystkie składniki w jednym garnku według instrukcji." },
                    imageUrl = mealPlan.imageUrl
                )
            }

            item {
                // Szczegóły posiłku
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.CalendarMonth,
                            contentDescription = null,
                            tint = Slate500,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Dzisiaj • " + when (mealPlan.mealType.lowercase()) {
                                "breakfast" -> "Śniadanie"
                                "lunch" -> "Lunch"
                                "dinner" -> "Obiad"
                                "snack" -> "Przekąska"
                                "supper" -> "Kolacja"
                                "dessert" -> "Deser"
                                else -> mealPlan.mealType.replaceFirstChar { it.uppercase() }
                            },
                            fontWeight = FontWeight.SemiBold,
                            color = Slate700
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = null,
                            tint = Slate500,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = mealPlan.scheduledTime ?: "14:00",
                            fontWeight = FontWeight.Medium,
                            color = Slate600
                        )
                    }
                }
            }

            if (onStartCooking != null) {
                item {
                    Button(
                        onClick = { onStartCooking(mealPlan.copy(portions = portionsState)) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                    ) {
                        Icon(Icons.Filled.SoupKitchen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Rozpocznij tryb gotowania", fontWeight = FontWeight.Bold)
                    }
                }
            }

            item {
                Text(
                    text = "Porcje dla domowników (Wyliczone z garnka):",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Slate800
                )
            }

            // Karty porcji dla każdego członka rodziny
            items(portionsState) { portion ->
                MemberPortionCard(
                    portion = portion,
                    onEatenClick = {
                        portionsState = portionsState.map {
                            if (it.profileId == portion.profileId) it.copy(isEaten = !it.isEaten) else it
                        }
                    }
                )
            }

            // Składniki w garnku
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Składniki do wrzucenia do garnka:",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Slate800
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        for (ing in mealPlan.baseIngredients) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(text = ing.name, color = Slate700, fontSize = 14.sp)
                                Text(
                                    text = "${ing.amount.toInt()} ${ing.unit}",
                                    fontWeight = FontWeight.Bold,
                                    color = Slate900,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }

            // Instrukcja krok po kroku
            if (mealPlan.instructions.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Instrukcja przygotowania:",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Slate800
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            mealPlan.instructions.forEachIndexed { index, step ->
                                Row(
                                    modifier = Modifier.padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Surface(
                                        color = Emerald100,
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "${index + 1}",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = Emerald700
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = step,
                                        color = Slate700,
                                        fontSize = 14.sp,
                                        lineHeight = 20.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(30.dp))
            }
        }
    }
}
}
}
