package com.duodiet.app.ui.screens.recipes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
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
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.duodiet.app.data.model.Recipe
import com.duodiet.app.ui.components.MacroBadge
import com.duodiet.app.ui.components.StarRatingDisplay
import com.duodiet.app.ui.theme.*
import com.duodiet.app.ui.utils.CulinaryImageUtils

@Composable
fun RecipesBookScreen(
    recipes: List<Recipe>,
    onSelectRecipe: (Recipe) -> Unit,
    onAddRecipeClick: () -> Unit,
    onAiImportClick: () -> Unit,
    onToggleFavorite: (Recipe) -> Unit = {},
    authorLabelFor: (Recipe) -> String? = { null },
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("all") }

    val categories = listOf(
        "all" to "Wszystkie",
        "favorites" to "❤️ Ulubione",
        "dinner" to "Obiady",
        "breakfast" to "Śniadania",
        "lunch" to "Luncze",
        "supper" to "Kolacje",
        "snack" to "Przekąski"
    )

    val filteredRecipes = recipes.filter { recipe ->
        val matchesCategory = when (selectedCategory) {
            "all" -> true
            "favorites" -> recipe.checkIsFavorite
            else -> recipe.category.equals(selectedCategory, ignoreCase = true) ||
                    recipe.categories.any { it.equals(selectedCategory, ignoreCase = true) } ||
                    recipe.tags.any { it.equals(selectedCategory, ignoreCase = true) }
        }
        val matchesSearch = recipe.title.contains(searchQuery, ignoreCase = true) ||
                recipe.tags.any { it.contains(searchQuery, ignoreCase = true) }
        matchesCategory && matchesSearch
    }

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    ) {
                        Text(
                            text = "Książka Przepisów",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Slate900
                        )
                        Text(
                            text = "${recipes.size} przepisów w bazie",
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate500
                        )
                    }

                    FilledTonalButton(
                        onClick = onAiImportClick,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = Teal50,
                            contentColor = Teal600
                        )
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("AI Import", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Wyszukiwarka
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Szukaj przepisu, składnika lub tagu...", fontSize = 14.sp) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = Slate400) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedBorderColor = Emerald600,
                        unfocusedBorderColor = Slate200
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Filtry kategorii
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(categories) { (id, label) ->
                        val isSelected = selectedCategory == id
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedCategory = id },
                            label = { Text(label, fontSize = 13.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Emerald600,
                                selectedLabelColor = Color.White,
                                containerColor = Slate100,
                                labelColor = Slate700
                            ),
                            border = null,
                            shape = RoundedCornerShape(20.dp)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { Spacer(modifier = Modifier.height(4.dp)) }

            if (filteredRecipes.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (selectedCategory == "favorites") "Brak ulubionych przepisów. Kliknij serduszko na przepisie!" else "Nie znaleziono przepisów.",
                            color = Slate500,
                            fontSize = 14.sp
                        )
                    }
                }
            } else {
                items(filteredRecipes) { recipe ->
                    RecipeCard(
                        recipe = recipe,
                        onClick = { onSelectRecipe(recipe) },
                        onToggleFavorite = { onToggleFavorite(recipe) },
                        authorLabel = authorLabelFor(recipe)
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(60.dp)) }
        }
    }
}

@Composable
fun RecipeCard(
    recipe: Recipe,
    onClick: () -> Unit,
    onToggleFavorite: (() -> Unit)? = null,
    authorLabel: String? = null,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            // Zdjęcie potrawy
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            ) {
                val context = LocalContext.current
                val targetUrl = CulinaryImageUtils.getRecipeImageUrl(
                    title = recipe.title,
                    category = recipe.category,
                    ingredients = recipe.ingredients.map { it.name },
                    customImageUrl = recipe.imageUrl
                )

                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(targetUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = recipe.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                // Gradient dla czytelności etykiety
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.5f)),
                                startY = 80f
                            )
                        )
                )

                // Etykieta kategorii
                Surface(
                    color = Emerald600.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .padding(10.dp)
                        .align(Alignment.TopStart)
                ) {
                    Text(
                        text = when (recipe.category.lowercase()) {
                            "dinner" -> "Obiad"
                            "breakfast" -> "Śniadanie"
                            "lunch" -> "Lunch"
                            "snack" -> "Przekąska"
                            else -> recipe.category.replaceFirstChar { it.uppercase() }
                        },
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                // Serduszko ulubionych
                if (onToggleFavorite != null) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                if (recipe.checkIsFavorite) Color.Transparent
                                else Color.Black.copy(alpha = 0.45f)
                            )
                    ) {
                        Icon(
                            imageVector = if (recipe.checkIsFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (recipe.checkIsFavorite) "Usuń z ulubionych" else "Dodaj do ulubionych",
                            tint = if (recipe.checkIsFavorite) Color(0xFFEF4444) else Color.White,
                            modifier = Modifier.size(if (recipe.checkIsFavorite) 22.dp else 18.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = recipe.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Slate900,
                            lineHeight = 20.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Timer,
                                contentDescription = null,
                                tint = Slate400,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${recipe.prepTime} min • ${recipe.servings} porcje",
                                fontSize = 12.sp,
                                color = Slate500
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        StarRatingDisplay(
                            averageStars = recipe.averageStars,
                            count = if (recipe.ratingsCount > 0) recipe.ratingsCount else recipe.ratings.size,
                            starSize = 13.dp
                        )
                        if (authorLabel != null) {
                            Text(
                                text = "Autor: $authorLabel",
                                fontSize = 11.sp,
                                color = Slate400
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Wartości odżywcze bazy
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MacroBadge("Kcal", "${recipe.baseMacros.kcal.toInt()}", KcalRose)
                    MacroBadge("B", "${recipe.baseMacros.protein.toInt()}g", ProteinBlue)
                    MacroBadge("T", "${recipe.baseMacros.fat.toInt()}g", FatAmber)
                    MacroBadge("W", "${recipe.baseMacros.carbs.toInt()}g", CarbsPurple)
                }

                if (recipe.tags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        recipe.tags.take(3).forEach { tag ->
                            Surface(
                                color = Slate100,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "#$tag",
                                    fontSize = 11.sp,
                                    color = Slate600,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
