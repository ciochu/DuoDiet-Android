package com.duodiet.app.ui.screens.planner

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duodiet.app.data.model.*
import com.duodiet.app.data.repository.AppSettingsRepository
import com.duodiet.app.ui.theme.*
import kotlinx.coroutines.flow.Flow

/**
 * Ekran główny: zakładka "Mój dzień" (bilans, napoje, posiłki dnia)
 * oraz "Harmonogram" (godziny posiłków, treningi, zakupy).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlannerScreen(
    profiles: List<DietProfile>,
    myProfileId: String?,
    recipes: List<Recipe>,
    weeklySchedule: WeeklySchedule,
    mealPlans: List<MealPlan>,
    pantryItems: List<PantryItem>,
    settingsRepo: AppSettingsRepository,
    drinkLogFlow: (profileId: String, date: String) -> Flow<DrinkLog?>,
    onSaveDrinkLog: (DrinkLog) -> Unit,
    onUpdateProfile: (DietProfile) -> Unit,
    onPlanRecipe: (recipe: Recipe, date: String, slot: String, time: String) -> Unit,
    onToggleEaten: (plan: MealPlan, profileId: String) -> Unit,
    onDeletePlan: (MealPlan) -> Unit,
    onOpenRecipe: (Recipe) -> Unit,
    onStartCooking: (MealPlan) -> Unit,
    onOpenAiChat: (String) -> Unit,
    onSaveDayOverride: (String, DaySchedule) -> Unit,
    onSaveWeeklyTemplate: (WeeklySchedule) -> Unit,
    onAddMissingToShoppingList: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedPlannerTab by rememberSaveable { mutableIntStateOf(0) }

    Column(modifier = modifier.fillMaxSize()) {
        // Zakładki są jednocześnie nagłówkiem ekranu (bez powielonego tytułu)
        PrimaryTabRow(
            selectedTabIndex = selectedPlannerTab,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = Emerald700
        ) {
            Tab(
                selected = selectedPlannerTab == 0,
                onClick = { selectedPlannerTab = 0 },
                text = { Text("📅 Mój dzień", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            )
            Tab(
                selected = selectedPlannerTab == 1,
                onClick = { selectedPlannerTab = 1 },
                text = { Text("⏰ Harmonogram", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            )
        }

        if (selectedPlannerTab == 0) {
            TodayDashboard(
                profiles = profiles,
                myProfileId = myProfileId,
                mealPlans = mealPlans,
                recipes = recipes,
                weeklySchedule = weeklySchedule,
                drinkLogFlow = drinkLogFlow,
                onSaveDrinkLog = onSaveDrinkLog,
                onUpdateProfile = onUpdateProfile,
                onPlanRecipe = onPlanRecipe,
                onToggleEaten = onToggleEaten,
                onDeletePlan = onDeletePlan,
                onOpenRecipe = onOpenRecipe,
                onStartCooking = onStartCooking,
                onAskAi = {
                    onOpenAiChat("Przeanalizuj mój dzisiejszy plan posiłków i zaproponuj, co zjeść, aby domknąć cel kalorii i makro.")
                }
            )
        } else {
            DailyScheduleTimelineView(
                weeklySchedule = weeklySchedule,
                mealPlans = mealPlans,
                pantryItems = pantryItems,
                settingsRepo = settingsRepo,
                onSaveDayOverride = onSaveDayOverride,
                onSaveWeeklyTemplate = onSaveWeeklyTemplate,
                onAddMissingToShoppingList = onAddMissingToShoppingList
            )
        }
    }
}
