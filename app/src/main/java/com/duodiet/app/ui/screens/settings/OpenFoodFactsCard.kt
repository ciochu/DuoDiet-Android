package com.duodiet.app.ui.screens.settings

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.duodiet.app.data.model.RecognizeIngredientRequest
import com.duodiet.app.data.model.RecognizedIngredientDto
import com.duodiet.app.data.remote.ApiClient
import com.duodiet.app.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun OpenFoodFactsCard(
    url: String,
    username: String,
    apiKey: String,
    isConnected: Boolean,
    lastSync: String,
    onSaveConfig: (url: String, username: String, apiKey: String) -> Unit,
    onToggleConnected: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var showApiKey by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showTestDialog by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            // Nagłówek
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFFEF3C7)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("🥗", fontSize = 18.sp)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            "Open Food Facts",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Slate900
                        )
                        Text(
                            "Rozpoznawanie składników & EAN",
                            fontSize = 12.sp,
                            color = Slate500
                        )
                    }
                }

                Switch(
                    checked = isConnected,
                    onCheckedChange = onToggleConnected,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = Emerald600
                    )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Informacja o bazie danych i przeznaczeniu
            Surface(
                color = Color(0xFFF0FDF4),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.CloudDone,
                            contentDescription = null,
                            tint = Emerald600,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "Zapisano bezpiecznie w Twojej bazie danych",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Emerald700
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Klucz i dane uwierzytelniające są chronione w kolekcji gospodarstwa Firestore. System używa ich do odczytu składników, kodów kreskowych i automatycznego wyliczania makro.",
                        fontSize = 11.sp,
                        color = Emerald900,
                        lineHeight = 15.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Parametry połączenia
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Slate50)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // URL API
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Adres bazy API:", fontSize = 12.sp, color = Slate600)
                    Text(
                        url,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Slate800
                    )
                }

                Divider(color = Slate200, thickness = 0.5.dp)

                // Użytkownik
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Użytkownik / Login:", fontSize = 12.sp, color = Slate600)
                    Text(
                        username,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Slate800
                    )
                }

                Divider(color = Slate200, thickness = 0.5.dp)

                // Klucz API / Hasło
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Klucz API / Hasło:", fontSize = 12.sp, color = Slate600)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (showApiKey) apiKey else "••••••••••••••••",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Slate800
                        )
                        IconButton(
                            onClick = { showApiKey = !showApiKey },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = if (showApiKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = "Pokaż/Ukryj",
                                tint = Slate500,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Przyciski akcji
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { showTestDialog = true },
                    modifier = Modifier.weight(1.3f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                ) {
                    Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Przetestuj składnik", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = { showEditDialog = true },
                    modifier = Modifier.weight(0.9f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edytuj", fontSize = 12.sp)
                }
            }
        }
    }

    // Dialog edycji poświadczeń Open Food Facts
    if (showEditDialog) {
        var editUrl by remember { mutableStateOf(url) }
        var editUser by remember { mutableStateOf(username) }
        var editKey by remember { mutableStateOf(apiKey) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Konfiguracja Open Food Facts", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Wprowadź dane dostępowe do Open Food Facts. Zostaną one zaszyfrowane i zapisane bezpośrednio w Twojej bazie danych Firestore.",
                        fontSize = 12.sp,
                        color = Slate600
                    )

                    OutlinedTextField(
                        value = editUrl,
                        onValueChange = { editUrl = it },
                        label = { Text("Adres bazy (URL)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )

                    OutlinedTextField(
                        value = editUser,
                        onValueChange = { editUser = it },
                        label = { Text("Login / Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )

                    OutlinedTextField(
                        value = editKey,
                        onValueChange = { editKey = it },
                        label = { Text("Klucz API / Hasło") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveConfig(editUrl, editUser, editKey)
                        showEditDialog = false
                        Toast.makeText(context, "Zapisano dane Open Food Facts w bazie", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                ) {
                    Text("Zapisz w bazie")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("Anuluj")
                }
            }
        )
    }

    // Dialog testowania rozpoznawania składnika
    if (showTestDialog) {
        OpenFoodFactsTestDialog(onDismiss = { showTestDialog = false })
    }
}

@Composable
fun OpenFoodFactsTestDialog(onDismiss: () -> Unit) {
    val coroutineScope = rememberCoroutineScope()
    var queryText by remember { mutableStateOf("pomidory krojone") }
    var isLoading by remember { mutableStateOf(false) }
    var recognizedList by remember { mutableStateOf<List<RecognizedIngredientDto>>(emptyList()) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    fun doSearch() {
        if (queryText.isBlank()) return
        isLoading = true
        statusMessage = null
        coroutineScope.launch {
            try {
                val isBarcode = queryText.trim().all { it.isDigit() } && queryText.trim().length >= 8
                val response = if (isBarcode) {
                    ApiClient.service.getProductByBarcode(queryText.trim())
                } else {
                    ApiClient.service.recognizeIngredient(RecognizeIngredientRequest(query = queryText.trim()))
                }
                recognizedList = response.ingredients
                if (response.ingredients.isEmpty()) {
                    statusMessage = "Nie znaleziono składnika w bazie Open Food Facts."
                }
            } catch (e: Exception) {
                statusMessage = "Błąd połączenia: ${e.message}"
            } finally {
                isLoading = false
            }
        }
    }

    // Automatyczne pierwsze zapytanie testowe
    LaunchedEffect(Unit) {
        doSearch()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🥗", fontSize = 20.sp)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Test rozpoznawania składnika", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Wpisz nazwę składnika (np. 'pomidory', 'oliwa', 'jogurt') lub kod kreskowy EAN (np. '3017620422003'):",
                    fontSize = 12.sp,
                    color = Slate600
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = queryText,
                        onValueChange = { queryText = it },
                        placeholder = { Text("Nazwa lub kod EAN") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    )

                    Button(
                        onClick = { doSearch() },
                        enabled = !isLoading && queryText.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Search, contentDescription = "Szukaj", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                if (statusMessage != null) {
                    Surface(
                        color = Color(0xFFFEF2F2),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            statusMessage ?: "",
                            color = Color(0xFFB91C1C),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (recognizedList.isNotEmpty()) {
                    Text("Rozpoznano z Open Food Facts (${recognizedList.size}):", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Slate700)

                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(recognizedList) { item ->
                            RecognizedIngredientCard(item)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = Slate700)
            ) {
                Text("Zamknij")
            }
        }
    )
}

@Composable
fun RecognizedIngredientCard(item: RecognizedIngredientDto) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Slate50),
        border = BorderStroke(1.dp, Slate200)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Slate900)
                    if (item.brand.isNotBlank()) {
                        Text(item.brand, fontSize = 11.sp, color = Slate500)
                    }
                }

                if (item.nutriscore != null) {
                    val scoreColor = when (item.nutriscore.uppercase()) {
                        "A" -> Color(0xFF16A34A)
                        "B" -> Color(0xFF65A30D)
                        "C" -> Color(0xFFEAB308)
                        "D" -> Color(0xFFEA580C)
                        else -> Color(0xFFDC2626)
                    }
                    Surface(
                        color = scoreColor,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            "Nutri-Score ${item.nutriscore.uppercase()}",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Makroskładniki na 100g
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MacroBadge("Kcal", "${item.kcalPer100g.toInt()}", Color(0xFFEA580C), Color(0xFFFFF7ED))
                MacroBadge("Białko", "${item.proteinPer100g}g", Color(0xFF2563EB), Color(0xFFEFF6FF))
                MacroBadge("Tłuszcz", "${item.fatPer100g}g", Color(0xFFD97706), Color(0xFFFFFBEB))
                MacroBadge("Węgle", "${item.carbsPer100g}g", Color(0xFF059669), Color(0xFFECFDF5))
            }

            if (!item.ingredientsText.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Składniki: ${item.ingredientsText}",
                    fontSize = 10.sp,
                    color = Slate600,
                    maxLines = 2,
                    lineHeight = 13.sp
                )
            }
        }
    }
}

@Composable
fun MacroBadge(label: String, value: String, textColor: Color, bgColor: Color) {
    com.duodiet.app.ui.components.CollapsibleMacroLabel(
        label = label,
        value = value,
        textColor = textColor,
        containerColor = bgColor,
        showDot = false,
        fontSize = 11.sp
    )
}
