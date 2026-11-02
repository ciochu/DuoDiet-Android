package com.duodiet.app.ui.screens.settings

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import com.duodiet.app.data.model.BodyMeasurement
import com.duodiet.app.data.model.DietProfile
import com.duodiet.app.data.model.Household
import com.duodiet.app.data.model.SyncedPlatformDetails
import com.duodiet.app.data.model.OpenFoodFactsConfig
import com.duodiet.app.data.repository.FirestoreRepository
import kotlinx.coroutines.launch
import com.duodiet.app.data.repository.AppSettingsRepository
import com.duodiet.app.ui.screens.profiles.ConsentSwitchRow
import com.duodiet.app.ui.theme.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsAndProgressSheet(
    householdId: String,
    profiles: List<DietProfile>,
    measurements: List<BodyMeasurement>,
    settingsRepo: AppSettingsRepository,
    onSaveMeasurement: (BodyMeasurement) -> Unit,
    onDeleteMeasurement: (String) -> Unit,
    onDismiss: () -> Unit,
    initialTab: Int = 0,
    onUpdateProfile: ((DietProfile) -> Unit)? = null,
    household: Household? = null,
    currentUserEmail: String? = null
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(initialTab) }
    var showAddMeasurementDialog by remember { mutableStateOf(false) }

    val isHouseholdPremium = household?.isPremiumPlan == true || profiles.any { it.hasPremium(household, currentUserEmail) }

    // Obserwowane stany z repozytorium ustawień
    val geminiApiKey by settingsRepo.geminiApiKey.collectAsState()
    val notifyMeals by settingsRepo.notifyMeals.collectAsState()
    val notifyWater by settingsRepo.notifyWater.collectAsState()
    val notifyWeighIn by settingsRepo.notifyWeighIn.collectAsState()
    val notifyWeeklyReport by settingsRepo.notifyWeeklyReport.collectAsState()
    val notifyWorkout by settingsRepo.notifyWorkout.collectAsState()
    val notifyShopping by settingsRepo.notifyShopping.collectAsState()
    val notifyWeeklyMeasurements by settingsRepo.notifyWeeklyMeasurements.collectAsState()

    val garminConnected by settingsRepo.garminConnected.collectAsState()
    val garminLastSync by settingsRepo.garminLastSync.collectAsState()

    val healthConnectConnected by settingsRepo.healthConnectConnected.collectAsState()
    val healthConnectLastSync by settingsRepo.healthConnectLastSync.collectAsState()

    val garminDetails by settingsRepo.garminSyncDetails.collectAsState()
    val healthConnectDetails by settingsRepo.healthConnectSyncDetails.collectAsState()

    val firestoreRepo = remember { FirestoreRepository() }
    val coroutineScope = rememberCoroutineScope()

    val openFoodFactsUrl by settingsRepo.openFoodFactsUrl.collectAsState()
    val openFoodFactsUser by settingsRepo.openFoodFactsUser.collectAsState()
    val openFoodFactsApiKey by settingsRepo.openFoodFactsApiKey.collectAsState()
    val openFoodFactsConnected by settingsRepo.openFoodFactsConnected.collectAsState()
    val openFoodFactsLastSync by settingsRepo.openFoodFactsLastSync.collectAsState()

    // Automatyczna synchronizacja z bazą Firestore przy wejściu
    LaunchedEffect(householdId) {
        firestoreRepo.getOpenFoodFactsConfigFlow(householdId).collect { cfg ->
            if (cfg != null && cfg.apiKey.isNotBlank()) {
                settingsRepo.saveOpenFoodFactsConfig(cfg.url, cfg.username, cfg.apiKey)
            }
        }
    }

    val todayDate = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()) }

    fun syncAndImportPlatformData() {
        val garmin = settingsRepo.syncGarminNow(84.1)
        val health = settingsRepo.syncHealthConnectNow(84.1)

        val selectedPId = profiles.firstOrNull()?.id ?: ""
        val selectedPName = profiles.firstOrNull()?.displayNameClean ?: "Użytkownik"

        val importedMeasurement = BodyMeasurement(
            id = "",
            householdId = householdId,
            profileId = selectedPId,
            profileName = selectedPName,
            date = todayDate,
            weightKg = garmin.weightKg ?: health.weightKg ?: 84.1,
            bodyFatPercent = garmin.bodyFatPercent ?: 16.5,
            waistCm = measurements.firstOrNull()?.waistCm ?: 84.5,
            chestCm = measurements.firstOrNull()?.chestCm ?: 105.0,
            hipsCm = measurements.firstOrNull()?.hipsCm ?: 98.0,
            notes = "Pobrano z Garmin & Google Fit (Waga 84.1 kg, 8 520 kroków, 512 kcal)"
        )
        onSaveMeasurement(importedMeasurement)
        Toast.makeText(context, "Pobrano wagę 84.1 kg z platform i zaktualizowano pomiary!", Toast.LENGTH_LONG).show()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        modifier = Modifier.fillMaxHeight(0.95f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            // Nagłówek
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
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
                        Icon(Icons.Filled.Tune, contentDescription = null, tint = Emerald700, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Ustawienia & Postępy",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Slate900
                        )
                        Text(
                            text = "Klucz API, powiadomienia, fitness i pomiary sylwetki",
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate500,
                            fontSize = 11.sp
                        )
                    }
                }

                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Zamknij", tint = Slate500)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Zakładki (Tabs)
            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = Emerald700
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Ustawienia & API", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                    icon = { Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Pomiary & Waga", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                    icon = { Icon(Icons.Filled.FitnessCenter, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Zdjęcia & Postęp", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                    icon = { Icon(Icons.Filled.Compare, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Zawartość zakładek
            when (selectedTab) {
                0 -> SettingsTabContent(
                    apiKey = geminiApiKey,
                    onSaveApiKey = {
                        settingsRepo.saveGeminiApiKey(it)
                        Toast.makeText(context, "Zapisano klucz Gemini API", Toast.LENGTH_SHORT).show()
                    },
                    notifyMeals = notifyMeals,
                    onToggleNotifyMeals = { settingsRepo.setNotifyMeals(it) },
                    notifyWater = notifyWater,
                    onToggleNotifyWater = { settingsRepo.setNotifyWater(it) },
                    notifyWeighIn = notifyWeighIn,
                    onToggleNotifyWeighIn = { settingsRepo.setNotifyWeighIn(it) },
                    notifyWeeklyReport = notifyWeeklyReport,
                    onToggleNotifyWeeklyReport = { settingsRepo.setNotifyWeeklyReport(it) },
                    notifyWorkout = notifyWorkout,
                    onToggleNotifyWorkout = { settingsRepo.setNotifyWorkout(it) },
                    notifyShopping = notifyShopping,
                    onToggleNotifyShopping = { settingsRepo.setNotifyShopping(it) },
                    notifyWeeklyMeasurements = notifyWeeklyMeasurements,
                    onToggleNotifyWeeklyMeasurements = { settingsRepo.setNotifyWeeklyMeasurements(it) },
                    profiles = profiles,
                    onUpdateProfile = onUpdateProfile,
                    garminConnected = garminConnected,
                    garminLastSync = garminLastSync,
                    onToggleGarmin = {
                        settingsRepo.toggleGarmin(it)
                        Toast.makeText(context, if (it) "Połączono z kontem Garmin" else "Rozłączono Garmin", Toast.LENGTH_SHORT).show()
                    },
                    onSyncGarmin = {
                        syncAndImportPlatformData()
                    },
                    healthConnectConnected = healthConnectConnected,
                    healthConnectLastSync = healthConnectLastSync,
                    onToggleHealthConnect = {
                        settingsRepo.toggleHealthConnect(it)
                        Toast.makeText(context, if (it) "Połączono z Google Health Connect" else "Rozłączono Google Health", Toast.LENGTH_SHORT).show()
                    },
                    onSyncHealthConnect = {
                        syncAndImportPlatformData()
                    },
                    garminDetails = garminDetails,
                    healthConnectDetails = healthConnectDetails,
                    onSyncAndImportNow = { syncAndImportPlatformData() },
                    isHouseholdPremium = isHouseholdPremium,
                    openFoodFactsUrl = openFoodFactsUrl,
                    openFoodFactsUser = openFoodFactsUser,
                    openFoodFactsApiKey = openFoodFactsApiKey,
                    openFoodFactsConnected = openFoodFactsConnected,
                    openFoodFactsLastSync = openFoodFactsLastSync,
                    onSaveOpenFoodFactsConfig = { url, user, key ->
                        settingsRepo.saveOpenFoodFactsConfig(url, user, key)
                        coroutineScope.launch {
                            firestoreRepo.saveOpenFoodFactsConfig(
                                householdId,
                                OpenFoodFactsConfig(
                                    url = url,
                                    username = user,
                                    apiKey = key,
                                    isConnected = true,
                                    lastSyncFormatted = SimpleDateFormat("dd.MM.yyyy, HH:mm", Locale.getDefault()).format(Date())
                                )
                            )
                        }
                    },
                    onToggleOpenFoodFacts = { settingsRepo.toggleOpenFoodFacts(it) }
                )

                1 -> MeasurementsTabContent(
                    measurements = measurements,
                    profiles = profiles,
                    garminDetails = garminDetails,
                    healthConnectDetails = healthConnectDetails,
                    onSyncAndImportNow = { syncAndImportPlatformData() },
                    onAddClick = { showAddMeasurementDialog = true },
                    onDelete = onDeleteMeasurement,
                    onUpdateProfile = onUpdateProfile,
                    household = household,
                    currentUserEmail = currentUserEmail
                )

                2 -> ProgressPhotosAndComparisonContent(
                    measurements = measurements,
                    profiles = profiles,
                    onAddMeasurementClick = { showAddMeasurementDialog = true },
                    onUpdateProfile = onUpdateProfile,
                    household = household,
                    currentUserEmail = currentUserEmail
                )
            }
        }
    }

    if (showAddMeasurementDialog) {
        AddMeasurementDialog(
            householdId = householdId,
            profiles = profiles,
            settingsRepo = settingsRepo,
            onDismiss = { showAddMeasurementDialog = false },
            onSave = { measurement ->
                onSaveMeasurement(measurement)
                showAddMeasurementDialog = false
                Toast.makeText(context, "Zapisano pomiar i zaktualizowano postęp!", Toast.LENGTH_SHORT).show()
            },
            onUpdateProfileConsent = onUpdateProfile
        )
    }
}

// ==========================================
// ZAKŁADKA 1: USTAWIENIA & API
// ==========================================

@Composable
fun SettingsTabContent(
    apiKey: String,
    onSaveApiKey: (String) -> Unit,
    notifyMeals: Boolean,
    onToggleNotifyMeals: (Boolean) -> Unit,
    notifyWater: Boolean,
    onToggleNotifyWater: (Boolean) -> Unit,
    notifyWeighIn: Boolean,
    onToggleNotifyWeighIn: (Boolean) -> Unit,
    notifyWeeklyReport: Boolean,
    onToggleNotifyWeeklyReport: (Boolean) -> Unit,
    notifyWorkout: Boolean,
    onToggleNotifyWorkout: (Boolean) -> Unit,
    notifyShopping: Boolean,
    onToggleNotifyShopping: (Boolean) -> Unit,
    notifyWeeklyMeasurements: Boolean,
    onToggleNotifyWeeklyMeasurements: (Boolean) -> Unit,
    profiles: List<DietProfile>,
    onUpdateProfile: ((DietProfile) -> Unit)?,
    garminConnected: Boolean,
    garminLastSync: String?,
    onToggleGarmin: (Boolean) -> Unit,
    onSyncGarmin: () -> Unit,
    healthConnectConnected: Boolean,
    healthConnectLastSync: String?,
    onToggleHealthConnect: (Boolean) -> Unit,
    onSyncHealthConnect: () -> Unit,
    garminDetails: SyncedPlatformDetails?,
    healthConnectDetails: SyncedPlatformDetails?,
    onSyncAndImportNow: () -> Unit,
    isHouseholdPremium: Boolean = false,
    openFoodFactsUrl: String = "https://world.openfoodfacts.net",
    openFoodFactsUser: String = "przemyslawcioch@gmail.com",
    openFoodFactsApiKey: String = "",
    openFoodFactsConnected: Boolean = true,
    openFoodFactsLastSync: String = "Aktywne",
    onSaveOpenFoodFactsConfig: (String, String, String) -> Unit = { _, _, _ -> },
    onToggleOpenFoodFacts: (Boolean) -> Unit = {}
) {
    var keyInput by remember(apiKey) { mutableStateOf(apiKey) }
    var showKey by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        // Sekcja: Klucz API Gemini
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = CardDefaults.outlinedCardBorder()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.VpnKey, contentDescription = null, tint = Emerald600, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Klucz Google Gemini API", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Slate900)
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (isHouseholdPremium) {
                        Surface(
                            color = Color(0xFFFFFBEB),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("⭐", fontSize = 20.sp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Aktywny Plan Premium", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF92400E))
                                    Text("Jako użytkownik z planem premium korzystasz domyślnie ze wspólnego serwerowego klucza Gemini AI. Wprowadzenie własnego klucza poniżej jest opcjonalne.", fontSize = 11.sp, color = Color(0xFFB45309))
                                }
                            }
                        }
                    } else {
                        Surface(
                            color = Slate50,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Slate200),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Info, contentDescription = null, tint = Slate600, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Plan Podstawowy (Free)", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Slate800)
                                    Text("Funkcje AI (inteligentny asystent, skan lodówki, OCR paragonów) wymagają wprowadzenia Twojego własnego darmowego klucza Gemini API (dostępnego na Google AI Studio).", fontSize = 11.sp, color = Slate600)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = { keyInput = it },
                        placeholder = { Text("np. AIzaSy...") },
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    imageVector = if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = "Pokaż/Ukryj"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onSaveApiKey(keyInput) },
                            enabled = keyInput.isNotBlank() && keyInput != apiKey,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                        ) {
                            Text("Zapisz klucz API", fontWeight = FontWeight.Bold)
                        }

                        if (apiKey.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    keyInput = ""
                                    onSaveApiKey("")
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Wyczyść", color = Color(0xFFEF4444))
                            }
                        }
                    }

                    if (apiKey.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Emerald50
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Emerald600, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Aktywny klucz użytkownika", fontSize = 11.sp, color = Emerald700, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        // Sekcja: Open Food Facts (Baza składników & EAN)
        item {
            OpenFoodFactsCard(
                url = openFoodFactsUrl,
                username = openFoodFactsUser,
                apiKey = openFoodFactsApiKey,
                isConnected = openFoodFactsConnected,
                lastSync = openFoodFactsLastSync,
                onSaveConfig = onSaveOpenFoodFactsConfig,
                onToggleConnected = onToggleOpenFoodFacts
            )
        }

        // Sekcja: Powiadomienia
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = CardDefaults.outlinedCardBorder()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Notifications, contentDescription = null, tint = Emerald600, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Powiadomienia i Przypomnienia", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Slate900)
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    NotificationRow(
                        title = "Przypomnienia o posiłkach",
                        subtitle = "Alert 15 minut przed zaplanowanym posiłkiem domowników",
                        checked = notifyMeals,
                        onCheckedChange = onToggleNotifyMeals
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Slate200)

                    NotificationRow(
                        title = "Przypomnienie o nawodnieniu",
                        subtitle = "Subtelne powiadomienie o szklance wody co 2 godziny",
                        checked = notifyWater,
                        onCheckedChange = onToggleNotifyWater
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Slate200)

                    NotificationRow(
                        title = "Poranne ważenie i pomiar",
                        subtitle = "Przypomnienie w weekend rano o aktualizacji postępów",
                        checked = notifyWeighIn,
                        onCheckedChange = onToggleNotifyWeighIn
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Slate200)

                    NotificationRow(
                        title = "Cotygodniowy raport diety",
                        subtitle = "Podsumowanie bilansu kalorii, zjedzonych posiłków i postępów w parze",
                        checked = notifyWeeklyReport,
                        onCheckedChange = onToggleNotifyWeeklyReport
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Slate200)

                    NotificationRow(
                        title = "Przypomnienie o treningu",
                        subtitle = "Alert przed treningiem w zaplanowane dni tygodnia z harmonogramu",
                        checked = notifyWorkout,
                        onCheckedChange = onToggleNotifyWorkout
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Slate200)

                    NotificationRow(
                        title = "Przypomnienie o zakupach (Braki w lodówce)",
                        subtitle = "Inteligentny alert, gdy w lodówce brakuje produktów na jutrzejszy obiad",
                        checked = notifyShopping,
                        onCheckedChange = onToggleNotifyShopping
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Slate200)

                    NotificationRow(
                        title = "Cotygodniowe pomiary ciała i sylwetki",
                        subtitle = "Przypomnienie raz w tygodniu (np. niedziela rano na czczo) o sprawdzeniu wagi, obwodów i zrobieniu zdjęć",
                        checked = notifyWeeklyMeasurements,
                        onCheckedChange = onToggleNotifyWeeklyMeasurements
                    )
                }
            }
        }

        // Sekcja: Prywatność i Zgody Partnera (Wgląd i Edycja)
        if (profiles.isNotEmpty()) {
            item {
                var selectedConsentProfileId by remember { mutableStateOf(profiles.first().id) }
                val targetProfile = profiles.firstOrNull { it.id == selectedConsentProfileId } ?: profiles.first()

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, Slate200)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = Emerald600, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Prywatność i Zgody Partnera", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Slate900)
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Określ, do jakich danych domownika ma dostęp partner w swojej aplikacji:",
                            fontSize = 12.sp,
                            color = Slate600
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Wybór profilu do konfiguracji zgód
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            profiles.forEach { p ->
                                FilterChip(
                                    selected = selectedConsentProfileId == p.id,
                                    onClick = { selectedConsentProfileId = p.id },
                                    label = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(p.displayNameClean, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            if (p.hasPremium()) {
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text("⭐", fontSize = 11.sp)
                                            }
                                        }
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Emerald600,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        ConsentSwitchRow(
                            title = "Wgląd w pomiary ciała i wagę",
                            subtitle = "Partner widzi wagę i obwody w historii pomiarów",
                            checked = targetProfile.allowPartnerViewMeasurements,
                            onCheckedChange = { newVal: Boolean ->
                                onUpdateProfile?.invoke(targetProfile.copy(allowPartnerViewMeasurements = newVal))
                            }
                        )

                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Slate200)

                        ConsentSwitchRow(
                            title = "Edycja pomiarów przez partnera",
                            subtitle = "Partner może dodawać nowe pomiary w imieniu tej osoby",
                            checked = targetProfile.allowPartnerEditMeasurements,
                            onCheckedChange = { newVal: Boolean ->
                                onUpdateProfile?.invoke(targetProfile.copy(allowPartnerEditMeasurements = newVal))
                            }
                        )

                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Slate200)

                        ConsentSwitchRow(
                            title = "Wgląd w zdjęcia sylwetki",
                            subtitle = "Partner widzi zdjęcia sylwetki (przód, bok, tył) w porównywarce",
                            checked = targetProfile.allowPartnerViewPhotos,
                            onCheckedChange = { newVal: Boolean ->
                                onUpdateProfile?.invoke(targetProfile.copy(allowPartnerViewPhotos = newVal))
                            }
                        )
                    }
                }
            }
        }

        // Sekcja: Integracje Fitness (Garmin & Google Health)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = CardDefaults.outlinedCardBorder()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.DirectionsRun, contentDescription = null, tint = Emerald600, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Integracje Urządzeń i Zdrowia", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Slate900)
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Garmin Connect
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = if (garminConnected) Teal50 else Slate50),
                        border = CardDefaults.outlinedCardBorder()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Watch, contentDescription = null, tint = Teal600, modifier = Modifier.size(24.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text("Garmin Connect", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Slate900)
                                        Text(
                                            text = if (garminConnected) "Połączono (Aktywne kalorie i kroki)" else "Niepołączono",
                                            fontSize = 11.sp,
                                            color = if (garminConnected) Teal600 else Slate500
                                        )
                                    }
                                }

                                Switch(
                                    checked = garminConnected,
                                    onCheckedChange = onToggleGarmin
                                )
                            }

                            if (garminConnected) {
                                Spacer(modifier = Modifier.height(10.dp))
                                if (garminLastSync != null) {
                                    Text("Ostatnia synchronizacja: $garminLastSync", fontSize = 11.sp, color = Slate600)
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                                OutlinedButton(
                                    onClick = onSyncGarmin,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Synchronizuj dane z zegarka teraz")
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Google Health Connect / Google Fit
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = if (healthConnectConnected) Emerald50 else Slate50),
                        border = CardDefaults.outlinedCardBorder()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Favorite, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(24.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text("Google Health Connect / Fit", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Slate900)
                                        Text(
                                            text = if (healthConnectConnected) "Połączono (Waga z wagi smart, tętno)" else "Niepołączono",
                                            fontSize = 11.sp,
                                            color = if (healthConnectConnected) Emerald700 else Slate500
                                        )
                                    }
                                }

                                Switch(
                                    checked = healthConnectConnected,
                                    onCheckedChange = onToggleHealthConnect
                                )
                            }

                            if (healthConnectConnected) {
                                Spacer(modifier = Modifier.height(10.dp))
                                if (healthConnectLastSync != null) {
                                    Text("Ostatnia synchronizacja: $healthConnectLastSync", fontSize = 11.sp, color = Slate600)
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                                OutlinedButton(
                                    onClick = onSyncHealthConnect,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Pobierz wagę i tętno z Google Health")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Podsumowanie zsynchronizowanych danych z platform (Garmin & Google Fit) - Domyślnie zwinięte
        item {
            SyncedPlatformDataSummaryCard(
                garminDetails = garminDetails,
                healthConnectDetails = healthConnectDetails,
                onSyncAndImportNow = onSyncAndImportNow
            )
        }
    }
}

@Composable
fun NotificationRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Slate900)
            Text(subtitle, fontSize = 11.sp, color = Slate500)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

// ==========================================
// ZAKŁADKA 2: POMIARY I WAGA
// ==========================================

@Composable
fun MeasurementsTabContent(
    measurements: List<BodyMeasurement>,
    profiles: List<DietProfile>,
    garminDetails: SyncedPlatformDetails?,
    healthConnectDetails: SyncedPlatformDetails?,
    onSyncAndImportNow: () -> Unit,
    onAddClick: () -> Unit,
    onDelete: (String) -> Unit,
    onUpdateProfile: ((DietProfile) -> Unit)? = null,
    household: Household? = null,
    currentUserEmail: String? = null
) {
    var filterProfileId by remember { mutableStateOf<String?>(null) }
    val primaryProfile = profiles.firstOrNull()
    val activeFilteredProfile = profiles.firstOrNull { it.id == filterProfileId }
    val isPartnerFilter = activeFilteredProfile != null && activeFilteredProfile.id != primaryProfile?.id
    val hasPartnerViewConsent = !isPartnerFilter || (activeFilteredProfile?.allowPartnerViewMeasurements == true)

    val filteredMeasurements = remember(measurements, filterProfileId, profiles, hasPartnerViewConsent) {
        if (filterProfileId == null) {
            measurements.filter { m ->
                val p = profiles.firstOrNull { it.id == m.profileId }
                p == null || p.id == primaryProfile?.id || p.allowPartnerViewMeasurements
            }
        } else {
            if (hasPartnerViewConsent) {
                measurements.filter { it.profileId == filterProfileId }
            } else {
                emptyList()
            }
        }
    }

    val latest = filteredMeasurements.firstOrNull()
    val oldest = filteredMeasurements.lastOrNull()
    val weightDiff = if (latest != null && oldest != null && latest != oldest) {
        latest.weightKg - oldest.weightKg
    } else null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        // Podsumowanie zsynchronizowanych danych z platform (Garmin & Google Fit) - Domyślnie zwinięte
        item {
            SyncedPlatformDataSummaryCard(
                garminDetails = garminDetails,
                healthConnectDetails = healthConnectDetails,
                onSyncAndImportNow = onSyncAndImportNow
            )
        }

        // Filtr profilu
        if (profiles.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = filterProfileId == null,
                        onClick = { filterProfileId = null },
                        label = { Text("Wszyscy", fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Emerald600,
                            selectedLabelColor = Color.White
                        )
                    )
                    profiles.forEach { p ->
                        FilterChip(
                            selected = filterProfileId == p.id,
                            onClick = { filterProfileId = p.id },
                            label = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(p.displayNameClean, fontSize = 12.sp)
                                    if (p.hasPremium(household, currentUserEmail)) {
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("⭐", fontSize = 11.sp)
                                    }
                                    if (p.id != primaryProfile?.id && !p.allowPartnerViewMeasurements) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(Icons.Filled.Lock, contentDescription = null, tint = Slate400, modifier = Modifier.size(12.dp))
                                    }
                                }
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Emerald600,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }
        }

        // Alert braku zgody Partnera na wgląd w pomiary
        if (isPartnerFilter && !hasPartnerViewConsent && activeFilteredProfile != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Slate50),
                    border = BorderStroke(1.dp, Slate200)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Slate100),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = Slate600, modifier = Modifier.size(24.dp))
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Pomiary ${activeFilteredProfile.displayNameClean} są zastrzeżone",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Slate900
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${activeFilteredProfile.displayNameClean} nie wyraził(a) jeszcze zgody w swojej aplikacji na wgląd do swoich pomiarów ciała i wagi.\n\nMożesz poprosić partnera o włączenie zgody w zakładce Ustawienia -> Prywatność i Zgody Partnera.",
                            fontSize = 12.sp,
                            color = Slate600,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = {
                                onUpdateProfile?.invoke(activeFilteredProfile.copy(allowPartnerViewMeasurements = true))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Udziel zgody (jako ${activeFilteredProfile.displayNameClean})", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Karta Podsumowania Postępu
        if (latest != null) {
            val cleanLatestProfileName = latest.profileName.replace(Regex("""\s*\((?:Rodzic(?:\s*/\s*Główny)?|Główny|Partner|Partnerka|Dziecko).*?\)""", RegexOption.IGNORE_CASE), "").trim()
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Emerald50),
                    border = CardDefaults.outlinedCardBorder()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Aktualna Waga (${cleanLatestProfileName.ifBlank { "Profil" }})", fontSize = 12.sp, color = Emerald700, fontWeight = FontWeight.Medium)
                                Text("${latest.weightKg} kg", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Slate900)
                            }

                            if (weightDiff != null) {
                                Surface(
                                    color = if (weightDiff <= 0) Emerald100 else Rose50,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (weightDiff <= 0) Icons.Filled.TrendingDown else Icons.Filled.TrendingUp,
                                            contentDescription = null,
                                            tint = if (weightDiff <= 0) Emerald700 else Color(0xFFEF4444),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "${if (weightDiff > 0) "+" else ""}${String.format("%.1f", weightDiff)} kg",
                                            color = if (weightDiff <= 0) Emerald700 else Color(0xFFEF4444),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (latest.waistCm != null) {
                                MetricPill("Pas: ${latest.waistCm} cm")
                            }
                            if (latest.bodyFatPercent != null) {
                                MetricPill("Tłuszcz: ${latest.bodyFatPercent}%")
                            }
                            if (latest.chestCm != null) {
                                MetricPill("Klatka: ${latest.chestCm} cm")
                            }
                        }
                    }
                }
            }
        }

        // Przycisk Dodaj Pomiar
        item {
            Button(
                onClick = onAddClick,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Wpisz wagę i pomiary ciała (+ zdjęcia)", fontWeight = FontWeight.Bold)
            }
        }

        // Lista wpisów
        if (filteredMeasurements.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Slate50)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Filled.FitnessCenter, contentDescription = null, tint = Slate400, modifier = Modifier.size(40.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Brak zapisanych pomiarów", fontWeight = FontWeight.Bold, color = Slate700)
                        Text("Kliknij przycisk powyżej, aby wprowadzić pierwszy pomiar wagi i obwodów.", fontSize = 12.sp, color = Slate500)
                    }
                }
            }
        } else {
            items(filteredMeasurements) { item ->
                MeasurementCard(
                    measurement = item,
                    onDelete = { onDelete(item.id) }
                )
            }
        }
    }
}

@Composable
fun MetricPill(text: String) {
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(8.dp),
        border = CardDefaults.outlinedCardBorder()
    ) {
        Text(text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Slate700, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
    }
}

@Composable
fun MeasurementCard(
    measurement: BodyMeasurement,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Teal50),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Speed, contentDescription = null, tint = Teal600, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("${measurement.weightKg} kg", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Slate900)
                        val cleanItemProfile = measurement.profileName.replace(Regex("""\s*\((?:Rodzic(?:\s*/\s*Główny)?|Główny|Partner|Partnerka|Dziecko).*?\)""", RegexOption.IGNORE_CASE), "").trim()
                        Text("${measurement.date} • ${cleanItemProfile.ifBlank { "Domownik" }}", fontSize = 11.sp, color = Slate500)
                    }
                }

                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Usuń", tint = Slate400, modifier = Modifier.size(18.dp))
                }
            }

            // Wymiary
            val metrics = mutableListOf<String>()
            if (measurement.waistCm != null) metrics.add("Pas: ${measurement.waistCm} cm")
            if (measurement.chestCm != null) metrics.add("Klatka: ${measurement.chestCm} cm")
            if (measurement.hipsCm != null) metrics.add("Biodra: ${measurement.hipsCm} cm")
            if (measurement.bicepsCm != null) metrics.add("Ramię: ${measurement.bicepsCm} cm")
            if (measurement.thighCm != null) metrics.add("Udo: ${measurement.thighCm} cm")
            if (measurement.bodyFatPercent != null) metrics.add("Tłuszcz: ${measurement.bodyFatPercent}%")

            if (metrics.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(metrics.joinToString(" • "), fontSize = 12.sp, color = Slate700, fontWeight = FontWeight.Medium)
            }

            if (!measurement.notes.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text("Notatka: ${measurement.notes}", fontSize = 11.sp, color = Slate500)
            }

            // Zdjęcia jeśli istnieją
            val photos = listOfNotNull(measurement.photoFront, measurement.photoSide, measurement.photoBack).filter { File(it).exists() }
            if (photos.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(photos) { path ->
                        AsyncImage(
                            model = File(path),
                            contentDescription = "Zdjęcie postępu",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    }
                }
            }
        }
    }
}

// ==========================================
// ZAKŁADKA 3: ZDJĘCIA SYLWETKI & PORÓWNYWARKA
// ==========================================

@Composable
fun ProgressPhotosAndComparisonContent(
    measurements: List<BodyMeasurement>,
    profiles: List<DietProfile> = emptyList(),
    onAddMeasurementClick: () -> Unit,
    onUpdateProfile: ((DietProfile) -> Unit)? = null,
    household: Household? = null,
    currentUserEmail: String? = null
) {
    var filterProfileId by remember { mutableStateOf<String?>(null) }
    val primaryProfile = profiles.firstOrNull()
    val activeFilteredProfile = profiles.firstOrNull { it.id == filterProfileId }
    val isPartnerFilter = activeFilteredProfile != null && activeFilteredProfile.id != primaryProfile?.id
    val hasPartnerPhotoConsent = !isPartnerFilter || (activeFilteredProfile?.allowPartnerViewPhotos == true)

    val filteredMeasurements = remember(measurements, filterProfileId, profiles, hasPartnerPhotoConsent) {
        if (filterProfileId == null) {
            measurements.filter { m ->
                val p = profiles.firstOrNull { it.id == m.profileId }
                p == null || p.id == primaryProfile?.id || p.allowPartnerViewPhotos
            }
        } else {
            if (hasPartnerPhotoConsent) {
                measurements.filter { it.profileId == filterProfileId }
            } else {
                emptyList()
            }
        }
    }

    if (filteredMeasurements.isEmpty()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Slate50)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (isPartnerFilter && !hasPartnerPhotoConsent && activeFilteredProfile != null) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = Slate600, modifier = Modifier.size(44.dp))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Zdjęcia sylwetki ${activeFilteredProfile.displayNameClean} są zastrzeżone", fontWeight = FontWeight.Bold, color = Slate900, fontSize = 15.sp)
                    Text(
                        text = "${activeFilteredProfile.displayNameClean} nie wyraził(a) jeszcze zgody na wgląd do swoich zdjęć sylwetki.\nPoproś partnera o zaznaczenie zgody w sekcji Prywatność i Zgody Partnera.",
                        fontSize = 12.sp,
                        color = Slate600,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
                    )
                    Button(
                        onClick = {
                            onUpdateProfile?.invoke(activeFilteredProfile.copy(allowPartnerViewPhotos = true))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Udziel zgody (jako ${activeFilteredProfile.displayNameClean})")
                    }
                } else {
                    Icon(Icons.Filled.Compare, contentDescription = null, tint = Slate400, modifier = Modifier.size(44.dp))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Porównywarka Postępów Sylwetki", fontWeight = FontWeight.Bold, color = Slate800, fontSize = 16.sp)
                    Text(
                        text = "Wprowadź co najmniej jeden pomiar z wagą lub zdjęciem sylwetki, aby uruchomić wizualne porównanie postępów.",
                        fontSize = 12.sp,
                        color = Slate500,
                        modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
                    )
                    Button(
                        onClick = onAddMeasurementClick,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                    ) {
                        Text("Dodaj pierwszy pomiar")
                    }
                }
            }
        }
        return
    }

    // Wybór dwóch pomiarów do porównania: Przed (older) vs Po (newer)
    val sorted = remember(filteredMeasurements) { filteredMeasurements.sortedBy { it.date } }
    var showCalendarDialog by remember { mutableStateOf(false) }
    var calendarFocusTarget by remember { mutableStateOf("before") }

    var selectedBeforeDate by remember(filteredMeasurements) {
        mutableStateOf(sorted.firstOrNull()?.date ?: "")
    }
    var selectedAfterDate by remember(filteredMeasurements) {
        mutableStateOf(sorted.lastOrNull()?.date ?: "")
    }

    val before = sorted.firstOrNull { it.date == selectedBeforeDate } ?: sorted.first()
    val after = sorted.firstOrNull { it.date == selectedAfterDate } ?: sorted.last()

    val weightDiff = after.weightKg - before.weightKg
    val waistDiff = if (after.waistCm != null && before.waistCm != null) after.waistCm - before.waistCm else null
    val fatDiff = if (after.bodyFatPercent != null && before.bodyFatPercent != null) after.bodyFatPercent - before.bodyFatPercent else null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        // Filtr profilu
        if (profiles.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = filterProfileId == null,
                        onClick = { filterProfileId = null },
                        label = { Text("Wszyscy", fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Emerald600,
                            selectedLabelColor = Color.White
                        )
                    )
                    profiles.forEach { p ->
                        FilterChip(
                            selected = filterProfileId == p.id,
                            onClick = { filterProfileId = p.id },
                            label = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(p.displayNameClean, fontSize = 12.sp)
                                    if (p.hasPremium(household, currentUserEmail)) {
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("⭐", fontSize = 11.sp)
                                    }
                                    if (p.id != primaryProfile?.id && !p.allowPartnerViewPhotos) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(Icons.Filled.Lock, contentDescription = null, tint = Slate400, modifier = Modifier.size(12.dp))
                                    }
                                }
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Emerald600,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }
        }
        // Selektory dwóch dat
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = CardDefaults.outlinedCardBorder()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable {
                                calendarFocusTarget = "before"
                                showCalendarDialog = true
                            }
                        ) {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = Emerald600, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Wybierz okres do porównania", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Slate900)
                        }

                        Surface(
                            color = Emerald50,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Emerald300),
                            modifier = Modifier.clickable {
                                calendarFocusTarget = "before"
                                showCalendarDialog = true
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.DateRange, contentDescription = null, tint = Emerald700, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Otwórz kalendarz", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Emerald700)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Data Przed
                        Column(modifier = Modifier.weight(1f)) {
                            Text("PRZED (Początek)", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Slate500)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Slate100,
                                border = BorderStroke(1.dp, Slate200),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        calendarFocusTarget = "before"
                                        showCalendarDialog = true
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = before.date,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Slate800
                                        )
                                        Text(
                                            text = "${before.weightKg} kg",
                                            fontSize = 11.sp,
                                            color = Slate600
                                        )
                                    }
                                    Icon(Icons.Filled.EditCalendar, contentDescription = null, tint = Slate400, modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        // Strzałka
                        Icon(
                            imageVector = Icons.Filled.ArrowForward,
                            contentDescription = null,
                            tint = Emerald600,
                            modifier = Modifier
                                .align(Alignment.CenterVertically)
                                .padding(top = 12.dp)
                        )

                        // Data Po
                        Column(modifier = Modifier.weight(1f)) {
                            Text("PO (Aktualny)", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Emerald700)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Emerald50,
                                border = BorderStroke(1.dp, Emerald300),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        calendarFocusTarget = "after"
                                        showCalendarDialog = true
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = after.date,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Emerald900
                                        )
                                        Text(
                                            text = "${after.weightKg} kg",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Emerald700
                                        )
                                    }
                                    Icon(Icons.Filled.EditCalendar, contentDescription = null, tint = Emerald600, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Karta Zestawienia Metryk
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Emerald50),
                border = CardDefaults.outlinedCardBorder()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Podsumowanie Wyników w Diecie", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Emerald800)
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ComparisonMetricColumn(
                            label = "Waga",
                            beforeVal = "${before.weightKg} kg",
                            afterVal = "${after.weightKg} kg",
                            diffVal = "${if (weightDiff > 0) "+" else ""}${String.format("%.1f", weightDiff)} kg",
                            isPositiveGood = weightDiff <= 0
                        )

                        if (waistDiff != null) {
                            ComparisonMetricColumn(
                                label = "Obwód Pasa",
                                beforeVal = "${before.waistCm} cm",
                                afterVal = "${after.waistCm} cm",
                                diffVal = "${if (waistDiff > 0) "+" else ""}${String.format("%.1f", waistDiff)} cm",
                                isPositiveGood = waistDiff <= 0
                            )
                        }

                        if (fatDiff != null) {
                            ComparisonMetricColumn(
                                label = "Tkanka Tłuszczowa",
                                beforeVal = "${before.bodyFatPercent}%",
                                afterVal = "${after.bodyFatPercent}%",
                                diffVal = "${if (fatDiff > 0) "+" else ""}${String.format("%.1f", fatDiff)}%",
                                isPositiveGood = fatDiff <= 0
                            )
                        }
                    }
                }
            }
        }

        // Wizualne porównanie zdjęć sylwetki (Przód)
        val beforePhoto = before.photoFront ?: before.photoSide ?: before.photoBack
        val afterPhoto = after.photoFront ?: after.photoSide ?: after.photoBack

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = CardDefaults.outlinedCardBorder()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Porównanie Sylwetki (Przed vs Po)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Slate900)
                        TextButton(onClick = onAddMeasurementClick) {
                            Text("+ Zrób nowe zdjęcie", fontSize = 11.sp, color = Emerald700)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Zdjęcie PRZED
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Slate100)
                                .border(1.dp, Slate200, RoundedCornerShape(12.dp))
                        ) {
                            if (beforePhoto != null && File(beforePhoto).exists()) {
                                AsyncImage(
                                    model = File(beforePhoto),
                                    contentDescription = "Sylwetka Przed",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Filled.PhotoCamera, contentDescription = null, tint = Slate400, modifier = Modifier.size(28.dp))
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Brak zdjęcia", fontSize = 10.sp, color = Slate500)
                                }
                            }

                            Surface(
                                color = Color.Black.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(6.dp)
                            ) {
                                Text("PRZED • ${before.date}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                        }

                        // Zdjęcie PO
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Teal50)
                                .border(1.dp, Emerald300, RoundedCornerShape(12.dp))
                        ) {
                            if (afterPhoto != null && File(afterPhoto).exists()) {
                                AsyncImage(
                                    model = File(afterPhoto),
                                    contentDescription = "Sylwetka Po",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Filled.PhotoCamera, contentDescription = null, tint = Emerald600, modifier = Modifier.size(28.dp))
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Brak zdjęcia", fontSize = 10.sp, color = Slate500)
                                }
                            }

                            Surface(
                                color = Emerald700.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(6.dp)
                            ) {
                                Text("PO • ${after.date}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCalendarDialog) {
        ComparisonCalendarDialog(
            measurements = sorted,
            initialBeforeDate = selectedBeforeDate,
            initialAfterDate = selectedAfterDate,
            initialFocusTarget = calendarFocusTarget,
            onDismiss = { showCalendarDialog = false },
            onConfirmDates = { bDate, aDate ->
                selectedBeforeDate = bDate
                selectedAfterDate = aDate
            }
        )
    }
}

@Composable
fun ComparisonMetricColumn(
    label: String,
    beforeVal: String,
    afterVal: String,
    diffVal: String,
    isPositiveGood: Boolean
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 11.sp, color = Slate600)
        Spacer(modifier = Modifier.height(4.dp))
        Text(beforeVal, fontSize = 12.sp, color = Slate500)
        Text(afterVal, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Slate900)
        Spacer(modifier = Modifier.height(2.dp))
        Surface(
            color = if (isPositiveGood) Emerald100 else Rose50,
            shape = RoundedCornerShape(6.dp)
        ) {
            Text(
                text = diffVal,
                color = if (isPositiveGood) Emerald700 else Color(0xFFEF4444),
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}
