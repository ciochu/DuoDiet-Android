package com.duodiet.app.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.automirrored.filled.StarHalf
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duodiet.app.ui.theme.*
import java.util.Locale

private val StarGold = Color(0xFFF59E0B)

/** Tylko do odczytu: średnia w skali 0-5 z połówkami gwiazdek. */
@Composable
fun StarRatingDisplay(
    averageStars: Double,
    count: Int,
    modifier: Modifier = Modifier,
    starSize: Dp = 14.dp
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        for (i in 1..5) {
            val icon = when {
                averageStars >= i - 0.25 -> Icons.Filled.Star
                averageStars >= i - 0.75 -> Icons.AutoMirrored.Filled.StarHalf
                else -> Icons.Outlined.StarOutline
            }
            Icon(icon, contentDescription = null, tint = StarGold, modifier = Modifier.size(starSize))
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = if (count > 0) String.format(Locale.US, "%.1f (%d)", averageStars, count) else "Brak ocen",
            fontSize = 11.sp,
            color = Slate500,
            fontWeight = FontWeight.Medium
        )
    }
}

/**
 * Ocena przepisu: średnia + możliwość oddania jednego głosu.
 * Po oddaniu głosu gwiazdki są zablokowane (jeden użytkownik = jedna ocena).
 */
@Composable
fun RecipeRatingSection(
    averageStars: Double,
    count: Int,
    userStars: Int?,
    canRate: Boolean,
    onRate: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var pending by remember(userStars) { mutableStateOf<Int?>(null) }
    val shown = userStars ?: pending ?: 0
    val locked = userStars != null || pending != null || !canRate

    Column(modifier = modifier) {
        StarRatingDisplay(averageStars = averageStars, count = count)
        Spacer(modifier = Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = when {
                    userStars != null -> "Twoja ocena:"
                    !canRate -> "Zaloguj się, aby ocenić:"
                    else -> "Oceń przepis:"
                },
                fontSize = 12.sp,
                color = Slate600,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.width(6.dp))
            for (i in 1..5) {
                IconButton(
                    onClick = {
                        if (!locked) {
                            pending = i
                            onRate(i)
                        }
                    },
                    enabled = !locked,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = if (i <= shown) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = "$i gwiazdek",
                        tint = if (i <= shown) StarGold else Slate300,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
        if (userStars != null) {
            Text("Dziękujemy! Każdy domownik może ocenić przepis tylko raz.", fontSize = 10.sp, color = Slate400)
        }
    }
}
