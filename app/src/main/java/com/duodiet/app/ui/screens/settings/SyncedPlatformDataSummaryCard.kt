package com.duodiet.app.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duodiet.app.data.model.SyncedPlatformDetails
import com.duodiet.app.ui.theme.*

@Composable
fun SyncedPlatformDataSummaryCard(
    garminDetails: SyncedPlatformDetails?,
    healthConnectDetails: SyncedPlatformDetails?,
    onSyncAndImportNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Zgodnie z wymaganiem użytkownika: domyślnie zwinięte
    var isExpanded by remember { mutableStateOf(false) }

    val lastSyncTime = garminDetails?.lastSyncFormatted
        ?: healthConnectDetails?.lastSyncFormatted
        ?: "Brak synchronizacji"

    val latestWeight = garminDetails?.weightKg ?: healthConnectDetails?.weightKg

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (latestWeight != null) Emerald300 else Slate200)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Nagłówek - kliknięcie zwija/rozwija
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { isExpanded = !isExpanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(if (latestWeight != null) Emerald100 else Slate100),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudDone,
                            contentDescription = null,
                            tint = if (latestWeight != null) Emerald700 else Slate500,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Dane z platform (Garmin & Google Fit)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Slate900
                            )
                            if (latestWeight != null) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    color = Emerald50,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "$latestWeight kg",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = Emerald700,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Ostatnia aktualizacja: $lastSyncTime",
                            fontSize = 11.sp,
                            color = Slate500
                        )
                    }
                }

                IconButton(onClick = { isExpanded = !isExpanded }) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (isExpanded) "Zwiń" else "Rozwiń",
                        tint = Slate600
                    )
                }
            }

            // Zawartość rozwijana
            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(modifier = Modifier.padding(top = 14.dp)) {
                    HorizontalDivider(color = Slate200)
                    Spacer(modifier = Modifier.height(12.dp))

                    // Karta Garmin Connect
                    PlatformSyncItemBox(
                        title = "Garmin Connect",
                        icon = Icons.Filled.Watch,
                        iconTint = Teal600,
                        iconBg = Teal50,
                        details = garminDetails,
                        emptyMsg = "Połącz konto Garmin w Ustawieniach, aby pobierać wagę z wagi Garmin Index i aktywne kalorie."
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Karta Google Health Connect / Google Fit
                    PlatformSyncItemBox(
                        title = "Google Health Connect / Google Fit",
                        icon = Icons.Filled.Favorite,
                        iconTint = Color(0xFFEF4444),
                        iconBg = Color(0xFFFFF1F2),
                        details = healthConnectDetails,
                        emptyMsg = "Połącz Google Health Connect w Ustawieniach, aby importować wagę i tętno."
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Przycisk wymuszenia synchronizacji i zapisu wagi
                    Button(
                        onClick = onSyncAndImportNow,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                    ) {
                        Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Pobierz najnowszą wagę i zaktualizuj pomiary",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PlatformSyncItemBox(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    iconBg: Color,
    details: SyncedPlatformDetails?,
    emptyMsg: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Slate50),
        border = CardDefaults.outlinedCardBorder()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(iconBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(title, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Slate900)
                }

                Surface(
                    color = if (details?.isConnected == true) Emerald50 else Slate200,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (details?.isConnected == true) "Połączono" else "Niepołączono",
                        color = if (details?.isConnected == true) Emerald700 else Slate600,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (details != null && details.rawItems.isNotEmpty()) {
                details.rawItems.forEach { itemText ->
                    Row(
                        modifier = Modifier.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(Emerald600)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(itemText, fontSize = 11.sp, color = Slate700)
                    }
                }
            } else {
                Text(emptyMsg, fontSize = 11.sp, color = Slate500)
            }
        }
    }
}
