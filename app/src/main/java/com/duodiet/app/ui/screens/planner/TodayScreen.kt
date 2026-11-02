package com.duodiet.app.ui.screens.planner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.duodiet.app.data.model.*
import com.duodiet.app.domain.engine.MealSlot
import com.duodiet.app.ui.components.MacroBadge
import com.duodiet.app.ui.theme.*
import com.duodiet.app.ui.utils.CulinaryImageUtils
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val WaterBlue = Color(0xFF0EA5E9)
private val CoffeeBrown = Color(0xFF92400E)
private val TeaGreen = Color(0xFF65A30D)
private const val GLASS_ML = 250

/**
 * Ekran główny "Mój dzień": bilans kalorii, napoje i lista posiłków dnia
 * (zaplanowane dania + puste pory z przyciskiem "Zaplanuj").
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayDashboard(
    profiles: List<DietProfile>,
    myProfileId: String?,
    mealPlans: List<MealPlan>,
    recipes: List<Recipe>,
    weeklySchedule: WeeklySchedule,
    drinkLogFlow: (profileId: String, date: String) -> Flow<DrinkLog?>,
    onSaveDrinkLog: (DrinkLog) -> Unit,
    onUpdateProfile: (DietProfile) -> Unit,
    onPlanRecipe: (recipe: Recipe, date: String, slot: String, time: String) -> Unit,
    onToggleEaten: (plan: MealPlan, profileId: String) -> Unit,
    onDeletePlan: (MealPlan) -> Unit,
    onOpenRecipe: (Recipe) -> Unit,
    onStartCooking: (MealPlan) -> Unit,
    onAskAi: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var date by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    val localDate = LocalDate.parse(date)
    val isToday = localDate == LocalDate.now()

    var selectedProfileId by rememberSaveable(myProfileId) { mutableStateOf(myProfileId ?: profiles.firstOrNull()?.id) }
    val profile = profiles.find { it.id == selectedProfileId } ?: profiles.firstOrNull()

    val dayPlans = remember(mealPlans, date) { mealPlans.filter { it.date == date } }
    val daySchedule = weeklySchedule.getScheduleFor(date, localDate.dayOfWeek.value)

    var previewPlan by remember { mutableStateOf<MealPlan?>(null) }
    var pickerSlot by remember { mutableStateOf<Pair<MealSlot, String>?>(null) }
    var showDrinkSettings by remember { mutableStateOf(false) }

    // Bilans wybranego domownika
    val myPortions = dayPlans.mapNotNull { plan -> portionFor(plan, profile)?.let { plan to it } }
    val eaten = myPortions.filter { (plan, _) -> isPlanEatenBy(plan, profile) }.map { it.second }
    val eatenKcal = eaten.sumOf { it.finalKcal }
    val plannedKcal = myPortions.sumOf { it.second.finalKcal }

    val drinkFlow = remember(profile?.id, date) { profile?.let { drinkLogFlow(it.id, date) } }
    val drinkLog = drinkFlow?.collectAsState(initial = null)?.value
        ?: DrinkLog(profileId = profile?.id ?: "", date = date)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Wybór dnia
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = { date = localDate.minusDays(1).toString() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Poprzedni dzień", tint = Slate600)
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        when (localDate) {
                            LocalDate.now() -> "Dziś"
                            LocalDate.now().plusDays(1) -> "Jutro"
                            LocalDate.now().minusDays(1) -> "Wczoraj"
                            else -> localDate.format(DateTimeFormatter.ofPattern("EEEE", Locale.forLanguageTag("pl"))).replaceFirstChar { it.uppercase() }
                        },
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp,
                        color = Slate900
                    )
                    Text(
                        localDate.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("pl"))),
                        fontSize = 12.sp,
                        color = Slate500
                    )
                }
                IconButton(onClick = { date = localDate.plusDays(1).toString() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Następny dzień", tint = Slate600)
                }
            }
            if (!isToday) {
                TextButton(onClick = { date = LocalDate.now().toString() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Wróć do dziś", fontSize = 12.sp, color = Emerald700)
                }
            }
        }

        // Przełącznik domownika
        if (profiles.size > 1) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(profiles, key = { it.id }) { p ->
                        FilterChip(
                            selected = p.id == profile?.id,
                            onClick = { selectedProfileId = p.id },
                            label = { Text(p.displayNameClean + if (p.id == myProfileId) " (Ty)" else "", fontSize = 12.sp) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier.size(18.dp).clip(CircleShape).background(Emerald100),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(p.displayNameClean.take(1), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Emerald700)
                                }
                            }
                        )
                    }
                }
            }
        }

        // Bilans kalorii
        if (profile != null) {
            item {
                CalorieSummaryCard(
                    profile = profile,
                    eatenKcal = eatenKcal,
                    plannedKcal = plannedKcal,
                    eatenProtein = eaten.sumOf { it.finalProtein },
                    eatenFat = eaten.sumOf { it.finalFat },
                    eatenCarbs = eaten.sumOf { it.finalCarbs }
                )
            }

            // Napoje
            item {
                DrinksCard(
                    profile = profile,
                    log = drinkLog,
                    onChange = { onSaveDrinkLog(it.copy(profileId = profile.id, date = date)) },
                    onOpenSettings = { showDrinkSettings = true }
                )
            }
        }

        // Posiłki dnia
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                Text(
                    if (isToday) "Posiłki na dziś" else "Posiłki",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp,
                    color = Slate900,
                    modifier = Modifier.weight(1f)
                )
                if (onAskAi != null) {
                    TextButton(onClick = onAskAi) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = Emerald700)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Doradź", fontSize = 12.sp, color = Emerald700, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        val nowTime = LocalTime.now()
        val slots = MealSlot.entries.map { it to slotTime(daySchedule, it) }
        val nextSlot = if (isToday) slots.firstOrNull { (_, t) -> parseTime(t)?.isAfter(nowTime) == true }?.first else null

        slots.forEach { (slot, time) ->
            val plansInSlot = dayPlans.filter { MealSlot.fromKey(it.mealType) == slot }.sortedBy { it.scheduledTime ?: time }
            item(key = "slot_${slot.key}") {
                MealSlotSection(
                    slot = slot,
                    time = time,
                    isNext = slot == nextSlot,
                    isPast = isToday && parseTime(time)?.isBefore(nowTime) == true && slot != nextSlot,
                    plans = plansInSlot,
                    profile = profile,
                    onPlanClick = { previewPlan = it },
                    onAddClick = { pickerSlot = slot to time }
                )
            }
        }

        // Plany z nierozpoznaną porą posiłku
        val other = dayPlans.filter { MealSlot.fromKey(it.mealType) == null }
        if (other.isNotEmpty()) {
            item {
                Text("Inne", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Slate700)
            }
            items(other, key = { "other_${it.id}_${it.recipeTitle}" }) { plan ->
                DishRow(plan = plan, profile = profile, onClick = { previewPlan = plan })
            }
        }
    }

    previewPlan?.let { selected ->
        // Zawsze świeża wersja planu (np. po oznaczeniu jako zjedzone)
        val plan = mealPlans.find { it.id == selected.id && selected.id.isNotBlank() } ?: selected
        val recipe = plan.recipeId?.let { id -> recipes.find { it.id == id } }
            ?: recipes.find { it.title.equals(plan.recipeTitle, ignoreCase = true) }
        DishPreviewSheet(
            plan = plan,
            recipe = recipe,
            profiles = profiles,
            selectedProfile = profile,
            onDismiss = { previewPlan = null },
            onToggleEaten = { profileId -> onToggleEaten(plan, profileId) },
            onOpenRecipe = recipe?.let { r -> { previewPlan = null; onOpenRecipe(r) } },
            onStartCooking = { previewPlan = null; onStartCooking(plan) },
            onDelete = { previewPlan = null; onDeletePlan(plan) }
        )
    }

    pickerSlot?.let { (slot, time) ->
        RecipePickerSheet(
            slot = slot,
            recipes = recipes,
            onDismiss = { pickerSlot = null },
            onPick = { recipe ->
                onPlanRecipe(recipe, date, slot.key, time)
                pickerSlot = null
            }
        )
    }

    if (showDrinkSettings && profile != null) {
        DrinkSettingsDialog(
            profile = profile,
            onDismiss = { showDrinkSettings = false },
            onSave = {
                onUpdateProfile(it)
                showDrinkSettings = false
            }
        )
    }
}

// ---------- Pomocnicze ----------

private fun portionFor(plan: MealPlan, profile: DietProfile?): PortionInstruction? {
    if (profile == null) return null
    return plan.portions.find { it.profileId == profile.id }
        ?: plan.portions.find { DietProfile(name = it.profileName).displayNameClean.equals(profile.displayNameClean, ignoreCase = true) }
}

private fun slotTime(day: DaySchedule, slot: MealSlot): String = when (slot) {
    MealSlot.BREAKFAST -> day.breakfastTime
    MealSlot.LUNCH -> day.lunchTime
    MealSlot.DINNER -> day.dinnerTime
    MealSlot.SNACK -> day.snackTime
    MealSlot.SUPPER -> day.supperTime
}

private fun parseTime(t: String?): LocalTime? = runCatching { LocalTime.parse(t?.trim()?.padStart(5, '0')) }.getOrNull()

private fun isPlanEatenBy(plan: MealPlan, profile: DietProfile?): Boolean {
    val portion = portionFor(plan, profile)
    if (profile != null && profile.id in plan.eatenProfileIds) return true
    return if (portion != null) portion.isEaten || plan.isEaten else plan.isEaten
}

// ---------- Karty ----------

@Composable
private fun CardBox(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Slate200),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), content = content)
    }
}

@Composable
private fun CalorieSummaryCard(
    profile: DietProfile,
    eatenKcal: Double,
    plannedKcal: Double,
    eatenProtein: Double,
    eatenFat: Double,
    eatenCarbs: Double
) {
    val target = profile.targetKcal.takeIf { it > 0 } ?: 2000.0
    val left = (target - eatenKcal).roundToInt()
    CardBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(92.dp)) {
                CircularProgressIndicator(
                    progress = { (eatenKcal / target).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxSize(),
                    color = if (eatenKcal > target * 1.05) KcalRose else Emerald600,
                    trackColor = Slate100,
                    strokeWidth = 9.dp
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${eatenKcal.roundToInt()}", fontWeight = FontWeight.Black, fontSize = 20.sp, color = Slate900)
                    Text("kcal", fontSize = 10.sp, color = Slate500)
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Zjedzone kalorie", fontSize = 12.sp, color = Slate500, fontWeight = FontWeight.SemiBold)
                Text(
                    if (left >= 0) "Zostało $left kcal" else "Ponad cel o ${-left} kcal",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp,
                    color = if (left >= 0) Slate900 else KcalRose
                )
                Text("Cel: ${target.roundToInt()} kcal • zaplanowano ${plannedKcal.roundToInt()} kcal", fontSize = 11.sp, color = Slate500)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MacroProgress("B", eatenProtein, profile.targetProtein, ProteinBlue, Modifier.weight(1f))
            MacroProgress("T", eatenFat, profile.targetFat, FatAmber, Modifier.weight(1f))
            MacroProgress("W", eatenCarbs, profile.targetCarbs, CarbsPurple, Modifier.weight(1f))
        }
    }
}

@Composable
private fun MacroProgress(label: String, value: Double, target: Double, color: Color, modifier: Modifier) {
    Column(modifier = modifier) {
        MacroBadge(label, "${value.roundToInt()}/${target.roundToInt()}g", color)
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { if (target > 0) (value / target).toFloat().coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
            color = color,
            trackColor = color.copy(alpha = 0.15f)
        )
    }
}

@Composable
private fun DrinksCard(
    profile: DietProfile,
    log: DrinkLog,
    onChange: (DrinkLog) -> Unit,
    onOpenSettings: () -> Unit
) {
    val anyTracked = profile.trackWater || profile.trackCoffee || profile.trackTea
    CardBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Napoje", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = Slate900, modifier = Modifier.weight(1f))
            IconButton(onClick = onOpenSettings, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Filled.Tune, contentDescription = "Ustawienia napojów", tint = Slate500, modifier = Modifier.size(18.dp))
            }
        }
        if (!anyTracked) {
            Text(
                "Monitoruj wodę, kawę lub herbatę — włącz to, czego chcesz pilnować.",
                fontSize = 12.sp,
                color = Slate500
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(onClick = onOpenSettings, shape = RoundedCornerShape(12.dp)) {
                Text("💧 ☕ 🍵  Włącz monitorowanie", fontSize = 12.sp, color = Emerald700)
            }
            return@CardBox
        }
        if (profile.trackWater) {
            val goal = profile.waterGoalMl.coerceAtLeast(GLASS_ML)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("💧", fontSize = 20.sp)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Woda: ${log.waterMl} / $goal ml", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Slate800)
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { (log.waterMl.toFloat() / goal).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = WaterBlue,
                        trackColor = WaterBlue.copy(alpha = 0.15f)
                    )
                }
                Counter(
                    onMinus = { onChange(log.copy(waterMl = (log.waterMl - GLASS_ML).coerceAtLeast(0))) },
                    onPlus = { onChange(log.copy(waterMl = log.waterMl + GLASS_ML)) },
                    minusEnabled = log.waterMl > 0,
                    plusLabel = "+ szklanka",
                    color = WaterBlue
                )
            }
        }
        if (profile.trackCoffee) {
            DrinkCountRow("☕", "Kawa", log.coffeeCups, CoffeeBrown,
                onMinus = { onChange(log.copy(coffeeCups = (log.coffeeCups - 1).coerceAtLeast(0))) },
                onPlus = { onChange(log.copy(coffeeCups = log.coffeeCups + 1)) })
        }
        if (profile.trackTea) {
            DrinkCountRow("🍵", "Herbata", log.teaCups, TeaGreen,
                onMinus = { onChange(log.copy(teaCups = (log.teaCups - 1).coerceAtLeast(0))) },
                onPlus = { onChange(log.copy(teaCups = log.teaCups + 1)) })
        }
    }
}

@Composable
private fun DrinkCountRow(emoji: String, label: String, count: Int, color: Color, onMinus: () -> Unit, onPlus: () -> Unit) {
    Spacer(modifier = Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(emoji, fontSize = 20.sp)
        Spacer(modifier = Modifier.width(8.dp))
        Text("$label: $count ${cupsLabel(count)}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Slate800, modifier = Modifier.weight(1f))
        Counter(onMinus = onMinus, onPlus = onPlus, minusEnabled = count > 0, plusLabel = "+ 1", color = color)
    }
}

private fun cupsLabel(n: Int): String = when {
    n == 1 -> "filiżanka"
    n % 10 in 2..4 && n % 100 !in 12..14 -> "filiżanki"
    else -> "filiżanek"
}

@Composable
private fun Counter(onMinus: () -> Unit, onPlus: () -> Unit, minusEnabled: Boolean, plusLabel: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onMinus, enabled = minusEnabled, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Filled.Remove, contentDescription = "Odejmij", tint = if (minusEnabled) Slate500 else Slate300)
        }
        FilledTonalButton(
            onClick = onPlus,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = color.copy(alpha = 0.12f), contentColor = color)
        ) {
            Text(plusLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun MealSlotSection(
    slot: MealSlot,
    time: String,
    isNext: Boolean,
    isPast: Boolean,
    plans: List<MealPlan>,
    profile: DietProfile?,
    onPlanClick: (MealPlan) -> Unit,
    onAddClick: () -> Unit
) {
    Surface(
        color = if (isNext) Emerald50 else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (isNext) Emerald300 else Slate200),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(slot.emoji, fontSize = 18.sp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(slot.label, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = if (isPast && plans.isEmpty()) Slate400 else Slate900)
                Spacer(modifier = Modifier.width(6.dp))
                Text(time, fontSize = 12.sp, color = Slate500)
                if (isNext) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(color = Emerald600, shape = RoundedCornerShape(6.dp)) {
                        Text("Następny", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                if (plans.isNotEmpty()) {
                    IconButton(onClick = onAddClick, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Filled.Add, contentDescription = "Dodaj danie do: ${slot.label}", tint = Slate400, modifier = Modifier.size(18.dp))
                    }
                }
            }
            if (plans.isEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Slate50)
                        .clickable { onAddClick() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Nic nie zaplanowano", fontSize = 13.sp, color = Slate400, modifier = Modifier.weight(1f))
                    Icon(Icons.Filled.Add, contentDescription = null, tint = Emerald700, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Zaplanuj", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Emerald700)
                }
            } else {
                plans.forEach { plan ->
                    Spacer(modifier = Modifier.height(6.dp))
                    DishRow(plan = plan, profile = profile, onClick = { onPlanClick(plan) })
                }
            }
        }
    }
}

@Composable
private fun DishRow(plan: MealPlan, profile: DietProfile?, onClick: () -> Unit) {
    val portion = portionFor(plan, profile)
    val eaten = isPlanEatenBy(plan, profile)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = CulinaryImageUtils.getRecipeImageUrl(title = plan.recipeTitle, customImageUrl = plan.imageUrl),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(46.dp).clip(RoundedCornerShape(10.dp))
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                plan.recipeTitle,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (eaten) Slate400 else Slate900,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                buildString {
                    if (portion != null) append("${portion.finalKcal.roundToInt()} kcal") else append("Brak porcji dla tej osoby")
                    plan.scheduledTime?.let { append(" • $it") }
                },
                fontSize = 12.sp,
                color = Slate500
            )
        }
        Icon(
            imageVector = if (eaten) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
            contentDescription = if (eaten) "Zjedzone" else "Niezjedzone",
            tint = if (eaten) Emerald600 else Slate300,
            modifier = Modifier.size(22.dp)
        )
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = Slate300)
    }
}

// ---------- Podgląd dania ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DishPreviewSheet(
    plan: MealPlan,
    recipe: Recipe?,
    profiles: List<DietProfile>,
    selectedProfile: DietProfile?,
    onDismiss: () -> Unit,
    onToggleEaten: (profileId: String) -> Unit,
    onOpenRecipe: (() -> Unit)?,
    onStartCooking: () -> Unit,
    onDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val slot = MealSlot.fromKey(plan.mealType)
    var confirmDelete by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            AsyncImage(
                model = CulinaryImageUtils.getRecipeImageUrl(
                    title = plan.recipeTitle,
                    ingredients = plan.baseIngredients.map { it.name },
                    customImageUrl = plan.imageUrl ?: recipe?.imageUrl
                ),
                contentDescription = plan.recipeTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(18.dp))
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(plan.recipeTitle, fontSize = 20.sp, fontWeight = FontWeight.Black, color = Slate900)
            Text(
                listOfNotNull(slot?.let { "${it.emoji} ${it.label}" }, plan.scheduledTime, recipe?.let { "${it.prepTime} min" }).joinToString(" • "),
                fontSize = 13.sp,
                color = Slate500
            )

            Spacer(modifier = Modifier.height(14.dp))
            Text("Porcje", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Slate800)
            Spacer(modifier = Modifier.height(6.dp))
            if (plan.portions.isEmpty()) {
                Text("Plan nie ma rozpisanych porcji.", fontSize = 12.sp, color = Slate500)
            }
            plan.portions.forEach { portion ->
                val p = profiles.find { it.id == portion.profileId }
                    ?: profiles.find { it.displayNameClean.equals(DietProfile(name = portion.profileName).displayNameClean, true) }
                val eaten = portion.isEaten || plan.isEaten || (p != null && p.id in plan.eatenProfileIds)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (p?.id == selectedProfile?.id) Emerald50 else Color.Transparent)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            DietProfile(name = portion.profileName).displayNameClean,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Slate900,
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = eaten,
                            onClick = { onToggleEaten(p?.id ?: portion.profileId) },
                            label = { Text(if (eaten) "Zjedzone" else "Zjedz", fontSize = 12.sp) },
                            leadingIcon = if (eaten) {
                                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Emerald100)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        MacroBadge("Kcal", "${portion.finalKcal.roundToInt()}", KcalRose)
                        MacroBadge("B", "${portion.finalProtein.roundToInt()}g", ProteinBlue)
                        MacroBadge("T", "${portion.finalFat.roundToInt()}g", FatAmber)
                        MacroBadge("W", "${portion.finalCarbs.roundToInt()}g", CarbsPurple)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { onOpenRecipe?.invoke() },
                    enabled = onOpenRecipe != null,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Przepis")
                }
                Button(
                    onClick = onStartCooking,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                ) {
                    Icon(Icons.Filled.SoupKitchen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Gotuj", fontWeight = FontWeight.Bold)
                }
            }
            if (plan.id.isNotBlank()) {
                TextButton(onClick = { confirmDelete = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = Slate400, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Usuń z planu", color = Slate500, fontSize = 12.sp)
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Usunąć z planu?") },
            text = { Text("„${plan.recipeTitle}” zniknie z planu tego dnia u wszystkich domowników. Przepis zostaje w książce.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Usuń", color = KcalRose) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Anuluj") } }
        )
    }
}

// ---------- Wybór przepisu do pustej pory ----------

private fun slotCategories(slot: MealSlot): List<String> = when (slot) {
    MealSlot.BREAKFAST -> listOf("breakfast")
    MealSlot.LUNCH -> listOf("lunch", "breakfast", "snack")
    MealSlot.DINNER -> listOf("dinner", "lunch")
    MealSlot.SNACK -> listOf("snack", "dessert")
    MealSlot.SUPPER -> listOf("supper", "dinner", "snack")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecipePickerSheet(
    slot: MealSlot,
    recipes: List<Recipe>,
    onDismiss: () -> Unit,
    onPick: (Recipe) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    val preferred = slotCategories(slot)
    val list = remember(recipes, query) {
        recipes
            .filter { query.isBlank() || it.title.contains(query.trim(), ignoreCase = true) || it.ingredients.any { i -> i.name.contains(query.trim(), true) } }
            .sortedWith(
                compareBy<Recipe> { r ->
                    val cats = (r.categories + r.category).map { it.lowercase() }
                    preferred.indexOfFirst { it in cats }.let { if (it < 0) 99 else it }
                }.thenByDescending { it.checkIsFavorite }.thenByDescending { it.averageStars }
            )
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.padding(horizontal = 16.dp).fillMaxHeight(0.85f)) {
            Text("${slot.emoji} Zaplanuj: ${slot.label}", fontWeight = FontWeight.Black, fontSize = 18.sp, color = Slate900)
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Szukaj przepisu lub składnika…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (list.isEmpty()) {
                Text("Brak pasujących przepisów.", color = Slate500, fontSize = 13.sp, modifier = Modifier.padding(16.dp))
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(list, key = { it.id.ifBlank { it.title } }) { r ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onPick(r) }
                            .padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = CulinaryImageUtils.getRecipeImageUrl(title = r.title, category = r.category, customImageUrl = r.imageUrl),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(r.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Slate900, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${r.baseMacros.kcal.roundToInt()} kcal • ${r.prepTime} min" + if (r.checkIsFavorite) " • ❤" else "",
                                fontSize = 12.sp,
                                color = Slate500
                            )
                        }
                        Icon(Icons.Filled.AddCircleOutline, contentDescription = "Zaplanuj", tint = Emerald600)
                    }
                }
            }
        }
    }
}

// ---------- Ustawienia napojów ----------

@Composable
private fun DrinkSettingsDialog(profile: DietProfile, onDismiss: () -> Unit, onSave: (DietProfile) -> Unit) {
    var water by remember { mutableStateOf(profile.trackWater) }
    var goal by remember { mutableFloatStateOf(profile.waterGoalMl.toFloat().coerceIn(1000f, 4000f)) }
    var coffee by remember { mutableStateOf(profile.trackCoffee) }
    var tea by remember { mutableStateOf(profile.trackTea) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Napoje — ${profile.displayNameClean}") },
        text = {
            Column {
                SwitchRow("💧 Monitoruj wodę", water) { water = it }
                if (water) {
                    Text("Dzienny cel: ${goal.roundToInt()} ml (${(goal / GLASS_ML).roundToInt()} szklanek)", fontSize = 12.sp, color = Slate600)
                    Slider(
                        value = goal,
                        onValueChange = { goal = (it / GLASS_ML).roundToInt() * GLASS_ML.toFloat() },
                        valueRange = 1000f..4000f,
                        colors = SliderDefaults.colors(thumbColor = WaterBlue, activeTrackColor = WaterBlue)
                    )
                }
                SwitchRow("☕ Piję kawę — licz filiżanki", coffee) { coffee = it }
                SwitchRow("🍵 Piję herbatę — licz filiżanki", tea) { tea = it }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(profile.copy(trackWater = water, waterGoalMl = goal.roundToInt(), trackCoffee = coffee, trackTea = tea)) },
                colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
            ) { Text("Zapisz") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Anuluj") } }
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 4.dp)) {
        Text(label, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedTrackColor = Emerald600))
    }
}
