package com.duodiet.app.ui.screens.recipes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.duodiet.app.data.model.Recipe
import com.duodiet.app.ui.components.MacroBadge
import com.duodiet.app.ui.components.RecipeRatingSection
import com.duodiet.app.ui.theme.*
import com.duodiet.app.ui.utils.CulinaryImageUtils
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipeDetailSheet(
    recipe: Recipe,
    onDismiss: () -> Unit,
    onToggleFavorite: (Recipe) -> Unit = {},
    onAddToMealPlan: (Recipe, String, String, String) -> Unit = { _, _, _, _ -> },
    onCookWithAi: (String) -> Unit = {},
    onAddIngredientsToShopping: ((Recipe) -> Unit)? = null,
    authorLabel: String? = null,
    canEdit: Boolean = false,
    onEdit: ((Recipe) -> Unit)? = null,
    currentUserId: String? = null,
    onRate: ((Recipe, Int) -> Unit)? = null,
    onStartCooking: ((Recipe) -> Unit)? = null
) {
    val modalBottomSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    var showPlanDialog by remember { mutableStateOf(false) }

    val imageUrl = CulinaryImageUtils.getRecipeImageUrl(
        title = recipe.title,
        category = recipe.category,
        ingredients = recipe.ingredients.map { it.name },
        customImageUrl = recipe.imageUrl
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = modalBottomSheetState,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            // Zdjęcie przepisu z nakładką
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(20.dp))
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(imageUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = recipe.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Gradient dolny
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f)),
                                    startY = 180f
                                )
                            )
                    )

                    // Przyciski u góry: Serduszko (Ulubione) i Zamknij (X)
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (canEdit && onEdit != null) {
                            IconButton(
                                onClick = { onEdit(recipe) },
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.55f))
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Edytuj przepis",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = { onToggleFavorite(recipe) },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (recipe.checkIsFavorite) Color.Transparent
                                    else Color.Black.copy(alpha = 0.55f)
                                )
                        ) {
                            Icon(
                                imageVector = if (recipe.checkIsFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = if (recipe.checkIsFavorite) "Usuń z ulubionych" else "Dodaj do ulubionych",
                                tint = if (recipe.checkIsFavorite) Color(0xFFEF4444) else Color.White,
                                modifier = Modifier.size(if (recipe.checkIsFavorite) 26.dp else 22.dp)
                            )
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Zamknij",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Kategoria i czas na zdjęciu
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = Emerald600.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = when (recipe.category.lowercase()) {
                                    "breakfast" -> "Śniadanie"
                                    "lunch" -> "Drugie śniadanie"
                                    "dinner" -> "Obiad"
                                    "snack" -> "Przekąska / Kolacja"
                                    else -> recipe.category
                                },
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        Surface(
                            color = Color.Black.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Timer,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${recipe.prepTime} min",
                                    color = Color.White,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        Surface(
                            color = Color.Black.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.RestaurantMenu,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${recipe.servings} porcje",
                                    color = Color.White,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            // Tytuł i Serduszko obok tytułu
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = recipe.title,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Slate900,
                        modifier = Modifier.weight(1f)
                    )

                    if (recipe.checkIsFavorite) {
                        Surface(
                            color = Rose50,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Favorite, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Ulubione", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFEF4444))
                            }
                        }
                    }
                }
                if (authorLabel != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Person, contentDescription = null, tint = Slate400, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Autor: $authorLabel", fontSize = 12.sp, color = Slate500)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                RecipeRatingSection(
                    averageStars = recipe.averageStars,
                    count = if (recipe.ratingsCount > 0) recipe.ratingsCount else recipe.ratings.size,
                    userStars = recipe.userStars(currentUserId),
                    canRate = onRate != null && !currentUserId.isNullOrBlank() && recipe.id.isNotBlank(),
                    onRate = { stars -> onRate?.invoke(recipe, stars) }
                )
                Spacer(modifier = Modifier.height(12.dp))

                if (onStartCooking != null) {
                    Button(
                        onClick = { onStartCooking(recipe) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                    ) {
                        Icon(Icons.Filled.SoupKitchen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Tryb gotowania", fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }

            // Podsumowanie garnka (Dual-Portion / Wspólny garnek)
            if (!recipe.potSummary.isNullOrBlank()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Emerald50)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SoupKitchen,
                                contentDescription = null,
                                tint = Emerald700,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Wspólny garnek (DuoDiet)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = Emerald700
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = recipe.potSummary,
                                    fontSize = 12.sp,
                                    color = Slate700,
                                    lineHeight = 17.sp
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }

            // Makroskładniki bazy
            item {
                Text(
                    text = "Wartości odżywcze bazy",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Slate800
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MacroBadge("Kcal", "${recipe.baseMacros.kcal.toInt()}", KcalRose)
                    MacroBadge("B", "${recipe.baseMacros.protein.toInt()}g", ProteinBlue)
                    MacroBadge("T", "${recipe.baseMacros.fat.toInt()}g", FatAmber)
                    MacroBadge("W", "${recipe.baseMacros.carbs.toInt()}g", CarbsPurple)
                }
                Spacer(modifier = Modifier.height(18.dp))
            }

            // Składniki
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Składniki bazy (${recipe.ingredients.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = Slate900
                    )
                    if (onAddIngredientsToShopping != null && recipe.ingredients.isNotEmpty()) {
                        TextButton(
                            onClick = { onAddIngredientsToShopping(recipe) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Filled.AddShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp), tint = Emerald700)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Do zakupów", fontSize = 12.sp, color = Emerald700)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (recipe.ingredients.isEmpty()) {
                item {
                    Text(
                        text = "Brak podanych składników w bazie.",
                        fontSize = 13.sp,
                        color = Slate500
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            } else {
                itemsIndexed(recipe.ingredients) { index, ingredient ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Emerald600)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = ingredient.name,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Slate900
                                )
                            }
                            Text(
                                text = "${if (ingredient.amount % 1.0 == 0.0) ingredient.amount.toInt() else ingredient.amount} ${ingredient.unit}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate700
                            )
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }

            // Sposób przygotowania
            item {
                Text(
                    text = "Sposób przygotowania (${recipe.instructions.size} kroków)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Slate900
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (recipe.instructions.isEmpty()) {
                item {
                    Text(
                        text = "Brak szczegółowej instrukcji przygotowania.",
                        fontSize = 13.sp,
                        color = Slate500
                    )
                }
            } else {
                itemsIndexed(recipe.instructions) { index, step ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Emerald100,
                            modifier = Modifier.size(26.dp)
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
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = step,
                                fontSize = 14.sp,
                                color = Slate800,
                                lineHeight = 20.sp
                            )
                            val stepImg = recipe.stepImages.getOrNull(index)
                            if (!stepImg.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                AsyncImage(
                                    model = if (stepImg.startsWith("http") || stepImg.startsWith("content:")) stepImg else File(stepImg),
                                    contentDescription = "Zdjęcie kroku ${index + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            }
                        }
                    }
                }
            }

            // Przyciski akcji na dole
            item {
                Spacer(modifier = Modifier.height(24.dp))

                // Przycisk "Dodaj do planu dnia"
                Button(
                    onClick = { showPlanDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Teal600)
                ) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Dodaj do planu dnia", fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Przycisk "Dopasuj porcje z Asystentem AI"
                FilledTonalButton(
                    onClick = {
                        val prompt = "Chcę ugotować przepis '${recipe.title}'. Składniki: ${recipe.ingredients.joinToString { "${it.name} (${it.amount} ${it.unit})" }}. Jak dopasować porcje dla domowników i co mogę zmienić?"
                        onCookWithAi(prompt)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Emerald50,
                        contentColor = Emerald700
                    )
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Dopasuj porcje z Asystentem AI", fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Zamknij", color = Slate700)
                }
            }
        }
    }

    // Modal wyboru dnia i pory posiłku
    if (showPlanDialog) {
        val today = remember { LocalDate.now() }
        val tomorrow = remember { today.plusDays(1) }
        val dayAfter = remember { today.plusDays(2) }

        var selectedDate by remember { mutableStateOf(today.toString()) }
        var selectedMealType by remember { mutableStateOf(recipe.category.ifBlank { "dinner" }) }
        var selectedTime by remember {
            mutableStateOf(
                when (recipe.category.lowercase()) {
                    "breakfast" -> "08:30"
                    "lunch" -> "13:00"
                    "snack" -> "19:00"
                    else -> "14:30"
                }
            )
        }

        Dialog(onDismissRequest = { showPlanDialog = false }) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.background,
                tonalElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Dodaj do Planera",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Slate900
                        )
                        IconButton(onClick = { showPlanDialog = false }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Zamknij")
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text("Wybierz dzień:", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Slate700)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            today.toString() to "Dzisiaj",
                            tomorrow.toString() to "Jutro",
                            dayAfter.toString() to "Pojutrze"
                        ).forEach { (dateVal, label) ->
                            FilterChip(
                                selected = selectedDate == dateVal,
                                onClick = { selectedDate = dateVal },
                                label = { Text(label, fontSize = 12.sp) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text("Pora posiłku:", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Slate700)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "breakfast" to "Śniadanie",
                            "lunch" to "Lunch",
                            "dinner" to "Obiad",
                            "snack" to "Kolacja"
                        ).forEach { (mealKey, label) ->
                            FilterChip(
                                selected = selectedMealType == mealKey,
                                onClick = {
                                    selectedMealType = mealKey
                                    selectedTime = when (mealKey) {
                                        "breakfast" -> "08:30"
                                        "lunch" -> "12:30"
                                        "dinner" -> "15:00"
                                        else -> "19:00"
                                    }
                                },
                                label = { Text(label, fontSize = 11.sp) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = selectedTime,
                        onValueChange = { selectedTime = it },
                        label = { Text("Planowana godzina") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        leadingIcon = {
                            Icon(Icons.Filled.Schedule, contentDescription = null, tint = Emerald600)
                        }
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showPlanDialog = false },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Anuluj", color = Slate600)
                        }

                        Button(
                            onClick = {
                                onAddToMealPlan(recipe, selectedDate, selectedMealType, selectedTime)
                                showPlanDialog = false
                            },
                            modifier = Modifier.weight(1.5f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                        ) {
                            Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Zaplanuj", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
