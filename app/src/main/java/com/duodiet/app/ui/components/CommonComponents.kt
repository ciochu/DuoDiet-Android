package com.duodiet.app.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.SoupKitchen
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.TextUnit
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.duodiet.app.data.model.PortionInstruction
import com.duodiet.app.ui.theme.*
import com.duodiet.app.ui.utils.CulinaryImageUtils

/**
 * Zwraca parę (skrót, pełna nazwa) dla etykiety makroskładnika,
 * np. "Białko" / "B" -> ("B", "Białko").
 */
fun macroLabels(label: String): Pair<String, String> {
    val key = label.trim().lowercase()
    return when {
        key == "b" || key.startsWith("biał") -> "B" to "Białko"
        key == "t" || key.startsWith("tłuszcz") -> "T" to "Tłuszcze"
        key == "w" || key.startsWith("węgl") -> "W" to "Węglowodany"
        key == "kcal" || key.startsWith("kalor") -> "Kcal" to "Kalorie"
        else -> label to label
    }
}

/**
 * Kompaktowa etykieta makro ("B: 169g"). Po kliknięciu rozwija się do pełnej nazwy
 * ("Białko: 169g") i zwija automatycznie po 5 sekundach.
 */
@Composable
fun CollapsibleMacroLabel(
    label: String,
    value: String,
    textColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier,
    showDot: Boolean = true,
    fontSize: TextUnit = 12.sp
) {
    val (short, full) = macroLabels(label)
    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(expanded) {
        if (expanded) {
            delay(5000)
            expanded = false
        }
    }
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = short != full) { expanded = !expanded }
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .animateContentSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(textColor)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = "${if (expanded) full else short}: $value",
                fontSize = fontSize,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun MacroBadge(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    CollapsibleMacroLabel(
        label = label,
        value = value,
        textColor = color,
        containerColor = color.copy(alpha = 0.12f),
        modifier = modifier
    )
}

@Composable
fun PotSummaryBanner(
    title: String,
    potSummary: String,
    imageUrl: String? = null,
    modifier: Modifier = Modifier
) {
    val effectiveUrl = CulinaryImageUtils.getRecipeImageUrl(title = title, customImageUrl = imageUrl)
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            AsyncImage(
                model = effectiveUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Gradient overlay dla czytelności
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.2f),
                                Color.Black.copy(alpha = 0.85f)
                            )
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Emerald600),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.SoupKitchen,
                        contentDescription = "Garnek Wspólny",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = potSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f),
                        maxLines = 2
                    )
                }
            }
        }
    }
}

@Composable
fun MemberPortionCard(
    portion: PortionInstruction,
    onEatenClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Starsze plany mają w nazwie dopiski ról, np. "Przemek (Rodzic / Główny)"
    val profileName = remember(portion.profileName) {
        com.duodiet.app.data.model.DietProfile(name = portion.profileName).displayNameClean
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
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
                        Text(
                            text = profileName.take(1).uppercase(),
                            fontWeight = FontWeight.Bold,
                            color = Emerald700
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = profileName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = portion.portionGramsDesc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Slate500
                        )
                    }
                }

                IconButton(onClick = onEatenClick) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Oznacz jako zjedzone",
                        tint = if (portion.isEaten) Emerald600 else Slate300,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Makroskładniki
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MacroBadge("Kcal", "${portion.finalKcal.toInt()}", KcalRose)
                MacroBadge("B", "${portion.finalProtein.toInt()}g", ProteinBlue)
                MacroBadge("T", "${portion.finalFat.toInt()}g", FatAmber)
                MacroBadge("W", "${portion.finalCarbs.toInt()}g", CarbsPurple)
            }

            // Wyrównywacze (Equalizers)
            if (portion.customAddons.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = Amber100Light,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                tint = FatAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Wyrównywacz na talerz:",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Slate800
                            )
                        }
                        for (addon in portion.customAddons) {
                            Text(
                                text = "• ${addon.amount.toInt()} ${addon.unit} ${addon.name} (${addon.reason ?: ""})",
                                fontSize = 12.sp,
                                color = Slate700
                            )
                        }
                    }
                }
            }
        }
    }
}

val Amber100Light = Color(0xFFFEF3C7)
