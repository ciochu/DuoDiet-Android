package com.duodiet.app.ui.screens.profiles

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duodiet.app.data.model.DietProfile
import com.duodiet.app.data.model.Household
import com.duodiet.app.ui.components.MacroBadge
import com.duodiet.app.ui.theme.*

@Composable
fun ProfilesScreen(
    profiles: List<DietProfile>,
    inviteCode: String,
    household: Household? = null,
    currentUserEmail: String? = null,
    onAddProfileClick: () -> Unit,
    onEditProfile: (DietProfile) -> Unit,
    onOpenSettings: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showFreeLimitDialog by remember { mutableStateOf(false) }

    val isHouseholdPremium = household?.isPremiumPlan == true || profiles.any { it.hasPremium(household, currentUserEmail) }

    val handleAddClick = {
        if (!isHouseholdPremium && profiles.size >= 2) {
            showFreeLimitDialog = true
        } else {
            onAddProfileClick()
        }
    }

    Scaffold(
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    ) {
                        Text(
                            text = "Domownicy & Cele Makro",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Slate900
                        )
                        Text(
                            text = "Profile dietetyczne do wspólnego garnka",
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate500
                        )
                    }

                    FilledTonalButton(
                        onClick = handleAddClick,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = Emerald50,
                            contentColor = Emerald700
                        )
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Dodaj", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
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

            // Kod zaproszenia rodziny
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Teal50)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Wspólne konto rodzinne",
                                fontWeight = FontWeight.Bold,
                                color = Teal600,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Kod zaproszenia partnera: $inviteCode",
                                color = Slate700,
                                fontSize = 13.sp
                            )
                        }

                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = "Udostępnij kod",
                            tint = Teal600,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Karta Statusu Planu (Free vs Premium ⭐)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isHouseholdPremium) Color(0xFFFFFBEB) else Slate50
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isHouseholdPremium) Color(0xFFFDE68A) else Slate200
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (isHouseholdPremium) Color(0xFFF59E0B) else Slate400),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isHouseholdPremium) Icons.Filled.Star else Icons.Filled.Group,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (isHouseholdPremium) "Plan Rodzinny Premium" else "Plan Podstawowy (Free)",
                                        fontWeight = FontWeight.Bold,
                                        color = if (isHouseholdPremium) Color(0xFF92400E) else Slate800,
                                        fontSize = 14.sp
                                    )
                                    if (isHouseholdPremium) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("⭐", fontSize = 14.sp)
                                    }
                                }
                                Text(
                                    text = if (isHouseholdPremium)
                                        "Nielimitowana rodzina • Profil dziecka • Wbudowane AI"
                                    else
                                        "Maks. 2 osoby w rodzinie • Bez planu dziecka • Własny klucz API",
                                    color = if (isHouseholdPremium) Color(0xFFB45309) else Slate500,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Surface(
                            color = if (isHouseholdPremium) Color(0xFFFEF3C7) else Slate200,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "${profiles.size}${if (!isHouseholdPremium) "/2" else ""} osób",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isHouseholdPremium) Color(0xFFB45309) else Slate700,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Karta Pomiarów Sylwetki & Postępów
            item {
                Card(
                    onClick = { onOpenSettings(1) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Emerald50),
                    border = CardDefaults.outlinedCardBorder()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Emerald600),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.FitnessCenter, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Pomiary ciała i zdjęcia sylwetki",
                                    fontWeight = FontWeight.Bold,
                                    color = Emerald900,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Wpisz wagę, obwody, rób zdjęcia i porównuj postępy",
                                    color = Emerald700,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = Emerald700)
                    }
                }
            }

            // Karty domowników
            items(profiles) { profile ->
                val isProfilePremium = profile.hasPremium(household, currentUserEmail)
                val goalLabel = when (profile.goal.lowercase()) {
                    "cut" -> "Redukcja"
                    "bulk" -> "Masa"
                    "maintain" -> "Utrzymanie"
                    else -> profile.goal
                }
                val activityLabel = when (profile.activityLevel.lowercase()) {
                    "sedentary" -> "Niska"
                    "moderate" -> "Średnia"
                    "active" -> "Wysoka"
                    else -> profile.activityLevel
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEditProfile(profile) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(if (profile.gender == "male") Emerald100 else Teal50),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (profile.isChild) Icons.Filled.ChildCare else Icons.Filled.Person,
                                        contentDescription = null,
                                        tint = if (profile.gender == "male") Emerald700 else Teal600,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = profile.displayNameClean,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Slate900
                                        )
                                        if (isProfilePremium) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(
                                                imageVector = Icons.Filled.Star,
                                                contentDescription = "Plan Premium",
                                                tint = Color(0xFFF59E0B),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        if (profile.isChild) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                color = Purple50,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    "Dziecko",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Purple700,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${if (profile.weight % 1.0 == 0.0) profile.weight.toInt() else profile.weight} kg • ${profile.height.toInt()} cm • Cel: $goalLabel",
                                        color = Slate500,
                                        fontSize = 12.sp
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = Emerald50,
                                    shape = RoundedCornerShape(20.dp)
                                ) {
                                    Text(
                                        text = "${profile.targetKcal.toInt()} kcal",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = Emerald700,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                IconButton(
                                    onClick = { onEditProfile(profile) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = "Edytuj profil",
                                        tint = Slate600,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Rozbicie makro
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MacroBadge("B", "${profile.targetProtein.toInt()}g", ProteinBlue)
                            MacroBadge("T", "${profile.targetFat.toInt()}g", FatAmber)
                            MacroBadge("W", "${profile.targetCarbs.toInt()}g", CarbsPurple)
                        }

                        if (profile.activityLevel.isNotBlank() || profile.allergies.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                if (profile.activityLevel.isNotBlank()) {
                                    Text(
                                        text = "Aktywność: $activityLabel",
                                        fontSize = 12.sp,
                                        color = Slate600
                                    )
                                }
                                if (profile.allergies.isNotEmpty()) {
                                    Text(
                                        text = "Alergie: ${profile.allergies.joinToString()}",
                                        fontSize = 11.sp,
                                        color = Slate500,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(40.dp)) }
        }
    }

    if (showFreeLimitDialog) {
        AlertDialog(
            onDismissRequest = { showFreeLimitDialog = false },
            icon = {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = Color(0xFFF59E0B), modifier = Modifier.size(28.dp))
            },
            title = {
                Text("Ograniczenie Planu Podstawowego", fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Center)
            },
            text = {
                Column {
                    Text(
                        "W planie podstawowym (Free) możesz zaprosić do rodziny maksymalnie 2 osoby bez możliwości dodania profilu dziecka.",
                        fontSize = 13.sp,
                        color = Slate700
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = Color(0xFFFFFBEB),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFFFDE68A))
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Korzyści Planu Premium ⭐:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF92400E))
                            Text("• Nielimitowana liczba domowników w rodzinie\n• Specjalny profil i plan diety dla dziecka\n• Wbudowany wspólny klucz Gemini AI (bez wpisywania własnego)", fontSize = 11.sp, color = Color(0xFFB45309))
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showFreeLimitDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                ) {
                    Text("Rozumiem")
                }
            }
        )
    }
}
