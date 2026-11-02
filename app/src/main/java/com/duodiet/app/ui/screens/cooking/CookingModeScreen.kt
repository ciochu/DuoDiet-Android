package com.duodiet.app.ui.screens.cooking

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.duodiet.app.data.model.*
import com.duodiet.app.ui.components.MacroBadge
import com.duodiet.app.ui.components.RecipeRatingSection
import com.duodiet.app.ui.theme.*
import com.duodiet.app.ui.utils.CulinaryImageUtils
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Tryb gotowania na żywo — odpowiednik CookingModeModal z wersji WEB:
 * minutnik kuchenny, skalowanie dania (mnożnik / cel kcal), odhaczanie składników,
 * modyfikacja garnka w trakcie gotowania, podział na talerze i instrukcja krok po kroku.
 */
@Composable
fun CookingModeScreen(
    recipe: Recipe?,
    mealPlan: MealPlan?,
    profiles: List<DietProfile>,
    currentUserId: String?,
    onDismiss: () -> Unit,
    onRate: ((Recipe, Int) -> Unit)? = null,
    onAddToShopping: ((List<Ingredient>) -> Unit)? = null,
    onSaveLiveChanges: ((List<Ingredient>, List<PortionInstruction>) -> Unit)? = null,
    onFinish: ((List<PortionInstruction>) -> Unit)? = null
) {
    val title = recipe?.title ?: mealPlan?.recipeTitle ?: "Wybrane danie"
    val baseIngredients = recipe?.ingredients ?: mealPlan?.baseIngredients ?: emptyList()
    val instructions = (recipe?.instructions ?: mealPlan?.instructions).orEmpty().ifEmpty {
        listOf(
            "Przygotuj i odważ wszystkie składniki podane na liście.",
            "Ugotuj, upiecz lub podsmaż potrawę doprawiając ulubionymi ziołami i przyprawami.",
            "Przełóż na talerze zgodnie z wyliczonymi proporcjami i oznacz porcję jako zjedzoną!"
        )
    }
    val stepImages = recipe?.stepImages ?: mealPlan?.stepImages ?: emptyList()
    val potSummary = recipe?.potSummary ?: mealPlan?.potSummary?.ifBlank { null } ?: "Wspólna baza gotowana w jednym garnku."
    val prepTime = recipe?.prepTime ?: 30
    val baseMacros = recipe?.baseMacros ?: MacroSummary(
        kcal = mealPlan?.portions?.sumOf { it.finalKcal } ?: 0.0,
        protein = mealPlan?.portions?.sumOf { it.finalProtein } ?: 0.0,
        fat = mealPlan?.portions?.sumOf { it.finalFat } ?: 0.0,
        carbs = mealPlan?.portions?.sumOf { it.finalCarbs } ?: 0.0
    )
    val imageUrl = CulinaryImageUtils.getRecipeImageUrl(
        title = title,
        category = recipe?.category ?: mealPlan?.mealType ?: "dinner",
        ingredients = baseIngredients.map { it.name },
        customImageUrl = recipe?.imageUrl ?: mealPlan?.imageUrl
    )

    // Ekran nie gaśnie podczas gotowania
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    // --- Stan garnka ---
    var liveIngredients by remember(title) { mutableStateOf(baseIngredients) }
    var scaleMultiplier by remember(title) { mutableDoubleStateOf(1.0) }
    var isCustomKcalMode by remember(title) { mutableStateOf(false) }
    var targetKcalInput by remember(title) { mutableStateOf("") }
    var isEditingIngredients by remember { mutableStateOf(false) }
    var checkedIngredients by remember(title) { mutableStateOf(setOf<Int>()) }
    var completedSteps by remember(title) { mutableStateOf(setOf<Int>()) }
    var isFinished by remember(title) { mutableStateOf(mealPlan?.isEaten == true) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(infoMessage) {
        if (infoMessage != null) {
            delay(3500)
            infoMessage = null
        }
    }

    fun applyScaling(multiplier: Double) {
        liveIngredients = baseIngredients.map { scaleIngredient(it, multiplier) }
    }

    // Makro garnka: z sumy składników, a gdy składniki nie mają makro — z wartości bazowych przepisu
    val ingredientKcal = liveIngredients.sumOf { it.kcal }
    val potMacros = if (ingredientKcal > 0) {
        MacroSummary(
            kcal = ingredientKcal,
            protein = liveIngredients.sumOf { it.protein },
            fat = liveIngredients.sumOf { it.fat },
            carbs = liveIngredients.sumOf { it.carbs }
        )
    } else {
        MacroSummary(
            kcal = baseMacros.kcal * scaleMultiplier,
            protein = baseMacros.protein * scaleMultiplier,
            fat = baseMacros.fat * scaleMultiplier,
            carbs = baseMacros.carbs * scaleMultiplier
        )
    }

    // --- Podział na talerze ---
    val eatingProfiles = remember(profiles) { profiles.filter { it.id.isNotBlank() } }
    val totalTargetKcal = eatingProfiles.sumOf { it.targetKcal }.takeIf { it > 0 } ?: 4000.0
    var percentages by remember(title, eatingProfiles) {
        mutableStateOf(
            if (!mealPlan?.portions.isNullOrEmpty()) {
                mealPlan!!.portions.associate { it.profileId to it.percentage.roundToInt() }
            } else {
                eatingProfiles.associate { it.id to ((it.targetKcal / totalTargetKcal) * 100).roundToInt() }
            }
        )
    }
    val livePortions = eatingProfiles.map { p ->
        val pct = percentages[p.id] ?: ((p.targetKcal / totalTargetKcal) * 100).roundToInt()
        val eaten = mealPlan?.portions?.find { it.profileId == p.id }?.isEaten == true
        PortionInstruction(
            profileId = p.id,
            profileName = p.displayNameClean,
            percentage = pct.toDouble(),
            portionGramsDesc = "$pct% dania z garnka",
            finalKcal = (potMacros.kcal * pct / 100.0).roundToInt().toDouble(),
            finalProtein = (potMacros.protein * pct / 100.0).roundToInt().toDouble(),
            finalFat = (potMacros.fat * pct / 100.0).roundToInt().toDouble(),
            finalCarbs = (potMacros.carbs * pct / 100.0).roundToInt().toDouble(),
            isEaten = eaten || isFinished
        )
    }

    // --- Minutnik ---
    var timerEndAt by remember { mutableLongStateOf(0L) }
    var timerPausedRemaining by remember { mutableLongStateOf(0L) }
    var timerRunning by remember { mutableStateOf(false) }
    var remainingSeconds by remember { mutableLongStateOf(0L) }

    LaunchedEffect(timerRunning, timerEndAt) {
        while (timerRunning) {
            val left = ((timerEndAt - System.currentTimeMillis()) / 1000).coerceAtLeast(0)
            remainingSeconds = left
            if (left <= 0L) {
                timerRunning = false
                playTimerChime()
                infoMessage = "⏰ Minutnik zakończył odliczanie!"
                break
            }
            delay(250)
        }
    }

    fun startTimer(minutes: Int) {
        timerEndAt = System.currentTimeMillis() + minutes * 60_000L
        remainingSeconds = minutes * 60L
        timerRunning = true
    }

    fun toggleTimer() {
        if (timerRunning) {
            timerPausedRemaining = (timerEndAt - System.currentTimeMillis()).coerceAtLeast(0)
            timerRunning = false
        } else if (remainingSeconds > 0) {
            val resumeMs = if (timerPausedRemaining > 0) timerPausedRemaining else remainingSeconds * 1000
            timerEndAt = System.currentTimeMillis() + resumeMs
            timerPausedRemaining = 0
            timerRunning = true
        }
    }

    fun resetTimer() {
        timerRunning = false
        remainingSeconds = 0
        timerPausedRemaining = 0
    }

    var showAddIngredient by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Slate50) {
            Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
                // Pasek górny
                Surface(color = Color.White, shadowElevation = 2.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Wróć", tint = Slate700)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("🍲 Tryb Gotowania", fontWeight = FontWeight.Black, fontSize = 16.sp, color = Slate900)
                            Text(title, fontSize = 11.sp, color = Slate500, maxLines = 1)
                        }
                        Button(
                            onClick = {
                                if (!isFinished) {
                                    isFinished = true
                                    onFinish?.invoke(livePortions.map { it.copy(isEaten = true) })
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (isFinished) Emerald800 else Emerald600),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isFinished) "Zjedzone ✓" else "Zakończ", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Karta tytułowa
                    item {
                        SectionCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AsyncImage(
                                    model = imageUrl,
                                    contentDescription = title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(84.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(color = Emerald100, shape = RoundedCornerShape(6.dp)) {
                                            Text(
                                                "Gotowanie w 1 garnku",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Emerald800,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(Icons.Filled.Schedule, contentDescription = null, tint = Slate400, modifier = Modifier.size(13.dp))
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text("$prepTime min", fontSize = 11.sp, color = Slate500, fontWeight = FontWeight.SemiBold)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(title, fontSize = 18.sp, fontWeight = FontWeight.Black, color = Slate900, lineHeight = 22.sp)
                                    Text(potSummary, fontSize = 12.sp, color = Slate600, lineHeight = 16.sp, maxLines = 3)
                                }
                            }
                            if (recipe != null && onRate != null) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Slate100)
                                RecipeRatingSection(
                                    averageStars = recipe.averageStars,
                                    count = if (recipe.ratingsCount > 0) recipe.ratingsCount else recipe.ratings.size,
                                    userStars = recipe.userStars(currentUserId),
                                    canRate = !currentUserId.isNullOrBlank() && recipe.id.isNotBlank(),
                                    onRate = { onRate(recipe, it) }
                                )
                            }
                        }
                    }

                    // Minutnik kuchenny
                    item {
                        KitchenTimerCard(
                            remainingSeconds = remainingSeconds,
                            running = timerRunning,
                            onToggle = { toggleTimer() },
                            onReset = { resetTimer() },
                            onPreset = { startTimer(it) }
                        )
                    }

                    infoMessage?.let { msg ->
                        item {
                            Surface(
                                color = Emerald50,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, Emerald300),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(msg, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Emerald900, modifier = Modifier.padding(12.dp))
                            }
                        }
                    }

                    // Składniki w garnku + skalowanie
                    item {
                        SectionCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Składniki w garnku (${liveIngredients.size})", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = Slate900)
                                    Text("Dotknij, aby odhaczyć dodane do garnka", fontSize = 11.sp, color = Slate500)
                                }
                                Surface(color = Emerald50, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, Emerald200)) {
                                    Text(
                                        "${potMacros.kcal.roundToInt()} kcal",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Emerald800,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))

                            ScalingControls(
                                multiplier = scaleMultiplier,
                                isCustomKcalMode = isCustomKcalMode,
                                targetKcalInput = targetKcalInput,
                                onTargetKcalChange = { targetKcalInput = it },
                                onStep = { delta ->
                                    val next = ((scaleMultiplier + delta) * 10).roundToInt() / 10.0
                                    scaleMultiplier = next.coerceIn(0.5, 5.0)
                                    isCustomKcalMode = false
                                    applyScaling(scaleMultiplier)
                                },
                                onPreset = { m ->
                                    scaleMultiplier = m
                                    isCustomKcalMode = false
                                    applyScaling(m)
                                },
                                onApplyKcal = {
                                    val target = targetKcalInput.replace(',', '.').toDoubleOrNull()
                                    if (target != null && target > 50) {
                                        val m = multiplierForTargetKcal(baseIngredients, baseMacros.kcal, target)
                                        scaleMultiplier = m
                                        isCustomKcalMode = true
                                        applyScaling(m)
                                    }
                                },
                                onReset = {
                                    scaleMultiplier = 1.0
                                    isCustomKcalMode = false
                                    targetKcalInput = ""
                                    applyScaling(1.0)
                                }
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { isEditingIngredients = !isEditingIngredients }) {
                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp), tint = Emerald700)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (isEditingIngredients) "Zakończ edycję" else "Modyfikuj garnek", fontSize = 12.sp, color = Emerald700)
                                }
                            }

                            liveIngredients.forEachIndexed { idx, ing ->
                                IngredientRow(
                                    ingredient = ing,
                                    checked = idx in checkedIngredients,
                                    editing = isEditingIngredients,
                                    onToggle = {
                                        checkedIngredients = if (idx in checkedIngredients) checkedIngredients - idx else checkedIngredients + idx
                                    },
                                    onAmountChange = { newAmt ->
                                        liveIngredients = liveIngredients.toMutableList().also { list ->
                                            val old = list[idx]
                                            val ratio = if (old.amount > 0) newAmt / old.amount else 1.0
                                            list[idx] = old.copy(
                                                amount = newAmt,
                                                kcal = old.kcal * ratio,
                                                protein = old.protein * ratio,
                                                fat = old.fat * ratio,
                                                carbs = old.carbs * ratio
                                            )
                                        }
                                    },
                                    onRemove = {
                                        liveIngredients = liveIngredients.filterIndexed { i, _ -> i != idx }
                                        checkedIngredients = emptySet()
                                    }
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                            }

                            if (isEditingIngredients) {
                                if (showAddIngredient) {
                                    AddIngredientForm(
                                        onAdd = { ing ->
                                            liveIngredients = liveIngredients + ing
                                            showAddIngredient = false
                                        },
                                        onCancel = { showAddIngredient = false }
                                    )
                                } else {
                                    OutlinedButton(
                                        onClick = { showAddIngredient = true },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = Emerald600)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Dodaj składnik do garnka", fontSize = 12.sp, color = Slate700)
                                    }
                                }
                                if (onSaveLiveChanges != null) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Button(
                                        onClick = {
                                            onSaveLiveChanges(liveIngredients, livePortions)
                                            infoMessage = "Zapisano zmodyfikowane składniki i proporcje w planie garnka! 🎉"
                                            isEditingIngredients = false
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                                    ) {
                                        Text("✓ Zapisz składniki i przelicz talerze", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            if (onAddToShopping != null && liveIngredients.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                TextButton(onClick = {
                                    onAddToShopping(liveIngredients)
                                    infoMessage = "Składniki trafiły na wspólną listę zakupów 🛒"
                                }) {
                                    Icon(Icons.Filled.AddShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp), tint = Emerald700)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Dodaj składniki do listy zakupów", fontSize = 12.sp, color = Emerald700)
                                }
                            }
                        }
                    }

                    // Podział na talerze
                    if (livePortions.isNotEmpty()) {
                        item {
                            SectionCard {
                                Text(
                                    "Podział na talerze (${livePortions.size})",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    color = Slate900
                                )
                                Text("Gramatury i makro ze wspólnego garnka", fontSize = 11.sp, color = Slate500)
                                Spacer(modifier = Modifier.height(10.dp))

                                if (livePortions.size == 2) {
                                    val a = livePortions[0]
                                    val b = livePortions[1]
                                    val pctA = percentages[a.profileId] ?: 50
                                    fun setRatio(newA: Int) {
                                        val clampedA = newA.coerceIn(10, 90)
                                        percentages = percentages + (a.profileId to clampedA) + (b.profileId to 100 - clampedA)
                                    }
                                    Surface(color = Slate50, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, Slate200)) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("${a.profileName}: $pctA%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Slate800)
                                                Text("${b.profileName}: ${100 - pctA}%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Slate800)
                                            }
                                            Slider(
                                                value = pctA.toFloat(),
                                                onValueChange = { setRatio((it / 5).roundToInt() * 5) },
                                                valueRange = 10f..90f,
                                                colors = SliderDefaults.colors(thumbColor = Emerald600, activeTrackColor = Emerald600)
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                listOf(50, 60, 40, 70).forEach { preset ->
                                                    FilterChip(
                                                        selected = pctA == preset,
                                                        onClick = { setRatio(preset) },
                                                        label = { Text("$preset/${100 - preset}", fontSize = 11.sp) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                }

                                livePortions.forEach { portion ->
                                    PlateCard(portion)
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                            }
                        }
                    }

                    // Instrukcja krok po kroku
                    item {
                        val doneCount = completedSteps.size
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Instrukcja krok po kroku", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = Slate900)
                                Text("Ukończono $doneCount z ${instructions.size} kroków", fontSize = 11.sp, color = Slate500)
                            }
                            Text(
                                "${(doneCount * 100 / max(1, instructions.size))}%",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = Emerald700
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { completedSteps.size.toFloat() / max(1, instructions.size) },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = Emerald600,
                            trackColor = Slate200
                        )
                    }

                    itemsIndexed(instructions) { idx, step ->
                        val done = idx in completedSteps
                        val minutes = remember(step) { extractMinutes(step) }
                        StepCard(
                            index = idx,
                            text = step,
                            done = done,
                            imagePath = stepImages.getOrNull(idx)?.takeIf { it.isNotBlank() },
                            timerMinutes = minutes,
                            onToggle = { completedSteps = if (done) completedSteps - idx else completedSteps + idx },
                            onStartTimer = { minutes?.let { startTimer(it) } }
                        )
                    }

                    if (isFinished) {
                        item {
                            Surface(color = Emerald600, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("Smacznego! Posiłek ugotowany 🎉", fontWeight = FontWeight.Black, color = Color.White, fontSize = 16.sp)
                                    Text(
                                        if (mealPlan != null) "Porcje zostały oznaczone jako zjedzone w planerze." else "Nie zapomnij ocenić przepisu ⭐",
                                        color = Emerald100,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    }
}

@Composable
private fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Slate200),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), content = content)
    }
}

@Composable
private fun KitchenTimerCard(
    remainingSeconds: Long,
    running: Boolean,
    onToggle: () -> Unit,
    onReset: () -> Unit,
    onPreset: (Int) -> Unit
) {
    Surface(color = Slate900, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (running) Emerald500 else Slate800),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Timer, contentDescription = null, tint = Color.White)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("MINUTNIK KUCHENNY", fontSize = 10.sp, color = Slate400, fontWeight = FontWeight.Bold)
                    Text(
                        "%02d:%02d".format(remainingSeconds / 60, remainingSeconds % 60),
                        fontSize = 32.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        color = Emerald400
                    )
                }
                IconButton(
                    onClick = onToggle,
                    enabled = remainingSeconds > 0,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Emerald600, disabledContainerColor = Slate800)
                ) {
                    Icon(if (running) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = if (running) "Wstrzymaj" else "Start", tint = Color.White)
                }
                IconButton(onClick = onReset, enabled = remainingSeconds > 0) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = "Resetuj", tint = Slate300)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf(1, 3, 5, 10, 15, 20, 30)) { m ->
                    Surface(
                        color = Slate800,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Slate700),
                        modifier = Modifier.clickable { onPreset(m) }
                    ) {
                        Text("${m} min", fontSize = 12.sp, color = Slate300, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ScalingControls(
    multiplier: Double,
    isCustomKcalMode: Boolean,
    targetKcalInput: String,
    onTargetKcalChange: (String) -> Unit,
    onStep: (Double) -> Unit,
    onPreset: (Double) -> Unit,
    onApplyKcal: () -> Unit,
    onReset: () -> Unit
) {
    Surface(color = Slate50, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, Slate200)) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Wielkość dania:", fontSize = 12.sp, fontWeight = FontWeight.Black, color = Slate800)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    "${formatMultiplier(multiplier)}x${if (isCustomKcalMode) " • cel kcal" else ""}",
                    fontSize = 12.sp,
                    color = Emerald700,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (multiplier != 1.0) {
                    TextButton(onClick = onReset, contentPadding = PaddingValues(horizontal = 6.dp)) {
                        Text("Reset (1x)", fontSize = 11.sp, color = Slate500)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onStep(-0.5) }, enabled = multiplier > 0.5, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.Remove, contentDescription = "Zmniejsz porcję")
                }
                IconButton(onClick = { onStep(0.5) }, enabled = multiplier < 5.0, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = "Zwiększ porcję")
                }
                Spacer(modifier = Modifier.width(4.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(listOf(0.5, 1.0, 1.5, 2.0, 3.0)) { m ->
                        FilterChip(
                            selected = multiplier == m && !isCustomKcalMode,
                            onClick = { onPreset(m) },
                            label = { Text("${formatMultiplier(m)}x", fontSize = 11.sp) }
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = Amber500, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Maks. kcal:", fontSize = 11.sp, color = Slate600, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(6.dp))
                OutlinedTextField(
                    value = targetKcalInput,
                    onValueChange = { v -> onTargetKcalChange(v.filter { it.isDigit() }.take(5)) },
                    placeholder = { Text("np. 700", fontSize = 12.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                TextButton(onClick = onApplyKcal, enabled = targetKcalInput.isNotBlank()) {
                    Text("Dopasuj", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Emerald700)
                }
            }
        }
    }
}

@Composable
private fun IngredientRow(
    ingredient: Ingredient,
    checked: Boolean,
    editing: Boolean,
    onToggle: () -> Unit,
    onAmountChange: (Double) -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        color = if (checked) Emerald50 else Slate50,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (checked) Emerald200 else Slate200),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .clickable(enabled = !editing) { onToggle() }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (checked) Emerald600 else Color.White),
                contentAlignment = Alignment.Center
            ) {
                if (checked) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                else Box(modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)).background(Slate200.copy(alpha = 0.4f)))
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                ingredient.name,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (checked) Slate400 else Slate800,
                textDecoration = if (checked) TextDecoration.LineThrough else null,
                modifier = Modifier.weight(1f)
            )
            if (editing) {
                var text by remember(ingredient.amount) { mutableStateOf(formatAmount(ingredient.amount)) }
                OutlinedTextField(
                    value = text,
                    onValueChange = { v ->
                        text = v
                        // Pomijamy 0, aby nie wyzerować makro składnika podczas wpisywania (np. "0.5")
                        v.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }?.let(onAmountChange)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                    modifier = Modifier.width(78.dp)
                )
                Text(" ${ingredient.unit}", fontSize = 12.sp, color = Slate500)
                IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.Delete, contentDescription = "Usuń składnik", tint = Slate400, modifier = Modifier.size(18.dp))
                }
            } else {
                Text(
                    "${formatAmount(ingredient.amount)} ${ingredient.unit}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    color = if (checked) Slate400 else Slate900
                )
            }
        }
    }
}

@Composable
private fun AddIngredientForm(onAdd: (Ingredient) -> Unit, onCancel: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("100") }
    var unit by remember { mutableStateOf("g") }
    Surface(color = Emerald50, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, Emerald200)) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text("Nowy składnik do garnka:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Slate800)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nazwa") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row {
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Ilość") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("j.m.") }, singleLine = true, modifier = Modifier.width(90.dp))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onCancel) { Text("Anuluj", color = Slate500) }
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onAdd(
                                Ingredient(
                                    name = name.trim(),
                                    amount = amount.replace(',', '.').toDoubleOrNull() ?: 100.0,
                                    unit = unit.trim().ifEmpty { "g" }
                                )
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                ) { Text("Dodaj do garnka", fontSize = 12.sp) }
            }
        }
    }
}

@Composable
private fun PlateCard(portion: PortionInstruction) {
    Surface(
        color = if (portion.isEaten) Emerald50 else Slate50,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (portion.isEaten) Emerald300 else Slate200),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(28.dp).clip(CircleShape).background(Emerald100),
                    contentAlignment = Alignment.Center
                ) {
                    Text(portion.profileName.take(1).uppercase(), fontWeight = FontWeight.Bold, color = Emerald700, fontSize = 13.sp)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(portion.profileName, fontWeight = FontWeight.Black, fontSize = 14.sp, color = Slate900, modifier = Modifier.weight(1f))
                if (portion.isEaten) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = "Zjedzone", tint = Emerald600, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Surface(color = Emerald100, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        "${portion.finalKcal.roundToInt()} kcal (${portion.percentage.roundToInt()}%)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = Emerald800,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MacroBadge("B", "${portion.finalProtein.roundToInt()}g", ProteinBlue)
                MacroBadge("T", "${portion.finalFat.roundToInt()}g", FatAmber)
                MacroBadge("W", "${portion.finalCarbs.roundToInt()}g", CarbsPurple)
            }
        }
    }
}

@Composable
private fun StepCard(
    index: Int,
    text: String,
    done: Boolean,
    imagePath: String?,
    timerMinutes: Int?,
    onToggle: () -> Unit,
    onStartTimer: () -> Unit
) {
    Surface(
        color = if (done) Slate100 else Color.White,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Slate200),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (done) Emerald600 else Slate100)
                    .clickable { onToggle() },
                contentAlignment = Alignment.Center
            ) {
                if (done) Icon(Icons.Filled.Check, contentDescription = "Krok ukończony", tint = Color.White, modifier = Modifier.size(18.dp))
                else Text("${index + 1}", fontWeight = FontWeight.Bold, color = Slate700)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f).clickable { onToggle() }) {
                Text("KROK ${index + 1}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Emerald800)
                Text(
                    text,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    color = if (done) Slate400 else Slate800,
                    textDecoration = if (done) TextDecoration.LineThrough else null
                )
                if (imagePath != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    AsyncImage(
                        model = if (imagePath.startsWith("http") || imagePath.startsWith("content:")) imagePath else File(imagePath),
                        contentDescription = "Zdjęcie kroku ${index + 1}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(12.dp))
                    )
                }
                AnimatedVisibility(visible = timerMinutes != null && !done) {
                    AssistChip(
                        onClick = onStartTimer,
                        label = { Text("Minutnik ${timerMinutes} min", fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Filled.Timer, contentDescription = null, tint = Amber700, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }
    }
}

// --- Logika skalowania (port nutritionUnits.ts) ---

private val DISCRETE_UNITS = setOf("szt", "szt.", "sztuka", "sztuki", "sztuk", "puszka", "puszki", "opak", "opak.", "opakowanie", "ząbek", "ząbki", "plaster", "plastry")

private fun isIndivisible(ing: Ingredient): Boolean {
    val unit = ing.unit.trim().lowercase()
    val name = ing.name.lowercase()
    return unit in DISCRETE_UNITS || (name.contains("jaj") && (unit.isEmpty() || unit.startsWith("szt")))
}

internal fun scaleIngredient(ing: Ingredient, multiplier: Double): Ingredient {
    if (ing.amount <= 0 || multiplier <= 0) return ing.copy(amount = 0.0, kcal = 0.0, protein = 0.0, fat = 0.0, carbs = 0.0)
    val raw = ing.amount * multiplier
    val unit = ing.unit.trim().lowercase()
    val scaled = when {
        isIndivisible(ing) -> max(1.0, if (abs(multiplier - multiplier.roundToInt()) < 0.001) ing.amount * multiplier.roundToInt() else raw.roundToInt().toDouble())
        unit == "g" || unit == "ml" -> if (raw >= 50) raw.roundToInt().toDouble() else (raw * 10).roundToInt() / 10.0
        unit == "kg" || unit == "l" -> (raw * 100).roundToInt() / 100.0
        unit.startsWith("łyż") || unit.startsWith("szklan") || unit.startsWith("garś") -> (raw * 2).roundToInt() / 2.0
        else -> (raw * 10).roundToInt() / 10.0
    }
    val ratio = scaled / ing.amount
    return ing.copy(
        amount = scaled,
        kcal = ing.kcal * ratio,
        protein = ing.protein * ratio,
        fat = ing.fat * ratio,
        carbs = ing.carbs * ratio
    )
}

/** Mnożnik dopasowany do docelowej liczby kcal (z korektą w dół dla składników w sztukach). */
internal fun multiplierForTargetKcal(base: List<Ingredient>, fallbackKcal: Double, target: Double): Double {
    val currentKcal = base.sumOf { it.kcal }.takeIf { it > 0 } ?: fallbackKcal.takeIf { it > 0 } ?: 500.0
    var best = ((target / currentKcal) * 100).roundToInt() / 100.0
    best = best.coerceIn(0.25, 5.0)
    val hasIngredientKcal = base.sumOf { it.kcal } > 0
    if (hasIngredientKcal) {
        var kcal = base.sumOf { scaleIngredient(it, best).kcal }
        var step = 0
        while (kcal > target && best > 0.27 && step < 12) {
            best = ((best - 0.02) * 100).roundToInt() / 100.0
            kcal = base.sumOf { scaleIngredient(it, best).kcal }
            step++
        }
    }
    return best
}

private fun extractMinutes(text: String): Int? =
    Regex("""(\d+)\s*(min|minut|minuty)""", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)?.toIntOrNull()

private fun formatAmount(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else "%.1f".format(v).replace(',', '.')

private fun formatMultiplier(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else v.toString()

private fun playTimerChime() {
    try {
        val tone = ToneGenerator(AudioManager.STREAM_ALARM, 90)
        tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 1500)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ tone.release() }, 1700)
    } catch (_: Exception) {
        // Dźwięk może być niedostępny (np. tryb cichy)
    }
}
