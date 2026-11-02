package com.duodiet.app.ui.screens.settings

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.duodiet.app.data.model.BodyMeasurement
import com.duodiet.app.data.model.DietProfile
import com.duodiet.app.data.repository.AppSettingsRepository
import com.duodiet.app.ui.theme.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Model danych podpowiedzi dla pola
data class MeasurementHelpInfo(
    val title: String,
    val description: String,
    val goldenRule: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMeasurementDialog(
    householdId: String,
    profiles: List<DietProfile>,
    settingsRepo: AppSettingsRepository,
    onDismiss: () -> Unit,
    onSave: (BodyMeasurement) -> Unit,
    onUpdateProfileConsent: ((DietProfile) -> Unit)? = null
) {
    val context = LocalContext.current
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()) }

    var selectedProfileId by remember { mutableStateOf(profiles.firstOrNull()?.id ?: "") }
    val selectedProfile = profiles.firstOrNull { it.id == selectedProfileId } ?: profiles.firstOrNull()
    var date by remember { mutableStateOf(today) }

    var weightText by remember { mutableStateOf(selectedProfile?.weight?.toString() ?: "75.0") }
    var waistText by remember { mutableStateOf("") }
    var chestText by remember { mutableStateOf("") }
    var hipsText by remember { mutableStateOf("") }
    var bicepsText by remember { mutableStateOf("") }
    var thighText by remember { mutableStateOf("") }
    var bodyFatText by remember { mutableStateOf("") }
    var notesText by remember { mutableStateOf("") }

    // Dialog pomocy (i)
    var activeHelpInfo by remember { mutableStateOf<MeasurementHelpInfo?>(null) }

    // Sprawdzenie zgody Partnera na edycję/dodawanie pomiarów
    // Jeśli profil to partner (np. role == "partner" lub inny profil niż pierwszy), sprawdzamy allowPartnerEditMeasurements
    val isPartnerProfile = selectedProfile != null && profiles.isNotEmpty() && selectedProfile.id != profiles.first().id
    val hasPartnerEditConsent = !isPartnerProfile || (selectedProfile?.allowPartnerEditMeasurements == true)

    // Ścieżki do zdjęć
    var photoFrontPath by remember { mutableStateOf<String?>(null) }
    var photoSidePath by remember { mutableStateOf<String?>(null) }
    var photoBackPath by remember { mutableStateOf<String?>(null) }
    var activePhotoType by remember { mutableStateOf("front") }

    // Launchery kamery i galerii
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            val savedPath = settingsRepo.saveProgressPhotoBitmap(bitmap, date, activePhotoType)
            if (savedPath != null) {
                when (activePhotoType) {
                    "front" -> photoFrontPath = savedPath
                    "side" -> photoSidePath = savedPath
                    "back" -> photoBackPath = savedPath
                }
                Toast.makeText(context, "Zapisano zdjęcie sylwetki!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            takePictureLauncher.launch(null)
        } else {
            Toast.makeText(context, "Aparat wymaga uprawnień", Toast.LENGTH_SHORT).show()
        }
    }

    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val savedPath = settingsRepo.saveProgressPhotoFromUri(uri, date, activePhotoType)
            if (savedPath != null) {
                when (activePhotoType) {
                    "front" -> photoFrontPath = savedPath
                    "side" -> photoSidePath = savedPath
                    "back" -> photoBackPath = savedPath
                }
                Toast.makeText(context, "Dodano zdjęcie z galerii!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun launchCamera(type: String) {
        activePhotoType = type
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            takePictureLauncher.launch(null)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun launchGallery(type: String) {
        activePhotoType = type
        pickImageLauncher.launch("image/*")
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.94f),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp)
            ) {
                // Nagłówek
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
                                .background(Teal50),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.FitnessCenter, contentDescription = null, tint = Teal600, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Wpisz Pomiar & Zdjęcia",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Slate900
                            )
                            Text(
                                text = "Śledź zmiany wagi, obwodów i sylwetki",
                                fontSize = 11.sp,
                                color = Slate500
                            )
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Zamknij", tint = Slate500)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Wybór Domownika
                    if (profiles.isNotEmpty()) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Slate50)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Dla kogo zapisujesz pomiar?", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Slate700)
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    profiles.forEach { profile ->
                                        val isSelected = selectedProfileId == profile.id
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                selectedProfileId = profile.id
                                                if (weightText.isBlank() || weightText == "75.0") {
                                                    weightText = profile.weight.toString()
                                                }
                                            },
                                            label = {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(profile.displayNameClean, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                    if (profile.hasPremium()) {
                                                        Spacer(modifier = Modifier.width(3.dp))
                                                        Text("⭐", fontSize = 11.sp)
                                                    }
                                                    if (profile.id != profiles.first().id) {
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Icon(
                                                            imageVector = if (profile.allowPartnerEditMeasurements) Icons.Filled.CheckCircle else Icons.Filled.Lock,
                                                            contentDescription = null,
                                                            tint = if (profile.allowPartnerEditMeasurements) Emerald600 else Slate400,
                                                            modifier = Modifier.size(13.dp)
                                                        )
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
                    }

                    // Alert braku zgody partnera na edycję/dodawanie pomiarów
                    if (!hasPartnerEditConsent && selectedProfile != null) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Rose50),
                            border = BorderStroke(1.dp, Color(0xFFFCA5A5))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Wymagana zgoda Partnera na edycję", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF991B1B))
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${selectedProfile.displayNameClean} nie wyraził(a) jeszcze zgody w swojej aplikacji na dodawanie lub modyfikowanie swoich pomiarów z Twojego telefonu.",
                                    fontSize = 11.sp,
                                    color = Color(0xFF7F1D1D)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = {
                                        val updated = selectedProfile.copy(allowPartnerEditMeasurements = true, allowPartnerViewMeasurements = true)
                                        onUpdateProfileConsent?.invoke(updated)
                                        Toast.makeText(context, "Wyrażono zgodę w imieniu ${selectedProfile.displayNameClean}!", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Udziel zgody (jako ${selectedProfile.displayNameClean})", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Data pomiaru
                    OutlinedTextField(
                        value = date,
                        onValueChange = { date = it },
                        label = { Text("Data pomiaru (RRRR-MM-DD)") },
                        leadingIcon = { Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = Emerald600) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    // SEKСJA 1: WAGA & SKŁAD CIAŁA
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, Slate200)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Speed, contentDescription = null, tint = Emerald600, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Masa ciała i skład", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Slate900)
                                }
                                Text("Rano na czczo", fontSize = 11.sp, color = Emerald700, fontWeight = FontWeight.SemiBold)
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                IntuitiveInputField(
                                    label = "Waga ciała",
                                    value = weightText,
                                    onValueChange = { weightText = it },
                                    unitSuffix = "kg",
                                    isRequired = true,
                                    onHelpClick = {
                                        activeHelpInfo = MeasurementHelpInfo(
                                            title = "Jak prawidłowo ważyć ciało?",
                                            description = "Waż się zawsze rano, bezpośrednio po wstaniu z łóżka i skorzystaniu z toalety, na czczo (przed wypiciem szklanki wody i śniadaniem). Waż się nago lub w samej bieliźnie.",
                                            goldenRule = "Złota zasada: Postaw wagę na twardej podłodze (płytki/panele), nigdy na dywanie ani łączeniach fug. Waż się zawsze na tej samej wadze.",
                                            icon = Icons.Filled.Speed
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )

                                IntuitiveInputField(
                                    label = "Tkanka tłuszczowa",
                                    value = bodyFatText,
                                    onValueChange = { bodyFatText = it },
                                    unitSuffix = "%",
                                    onHelpClick = {
                                        activeHelpInfo = MeasurementHelpInfo(
                                            title = "Jak mierzyć poziom tkanki tłuszczowej?",
                                            description = "Wprowadź wynik z wagi z analizą bioimpedancji (BIA, np. Garmin Index, Withings) lub z pomiaru fałdomierzem (caliperem).",
                                            goldenRule = "Złota zasada: Wynik zależy od poziomu nawodnienia organizmu. Mierz o tej samej porze i unikaj alkoholu dzień wcześniej.",
                                            icon = Icons.Filled.WaterDrop
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // SEKCJA 2: OBWODY CIAŁA (CENTYMETR KRAWIECKI)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, Slate200)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Straighten, contentDescription = null, tint = Teal600, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Obwody ciała (centymetr krawiecki)", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Slate900)
                                }
                                Text("Kliknij (i) po instrukcję", fontSize = 10.sp, color = Slate500)
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Rząd 1: Pas / Talia, Klatka piersiowa
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                IntuitiveInputField(
                                    label = "Pas / Talia",
                                    value = waistText,
                                    onValueChange = { waistText = it },
                                    unitSuffix = "cm",
                                    onHelpClick = {
                                        activeHelpInfo = MeasurementHelpInfo(
                                            title = "Jak mierzyć obwód pasa / talii?",
                                            description = "Stań swobodnie ze złączonymi stopami. Owiń taśmę krawiecką na wysokości pępka lub w najwęższym wcięciu tułowia. Zrób swobodny, naturalny wydech.",
                                            goldenRule = "Złota zasada: Nie wciągaj i nie napinaj brzucha! Taśma musi przylegać płasko do skóry, bez uciskania.",
                                            icon = Icons.Filled.Straighten
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )

                                IntuitiveInputField(
                                    label = "Klatka piersiowa",
                                    value = chestText,
                                    onValueChange = { chestText = it },
                                    unitSuffix = "cm",
                                    onHelpClick = {
                                        activeHelpInfo = MeasurementHelpInfo(
                                            title = "Jak mierzyć obwód klatki piersiowej?",
                                            description = "Poprowadź taśmę pod pachami, przez środek łopatek z tyłu i na wysokości brodawek sutkowych z przodu. Ramiona trzymaj swobodnie opuszczone.",
                                            goldenRule = "Złota zasada: Mierz przy neutralnym, spokojnym wydechu – nie bierz głębokiego wdechu.",
                                            icon = Icons.Filled.Straighten
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Rząd 2: Biodra, Ramię / Biceps
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                IntuitiveInputField(
                                    label = "Biodra / Pośladki",
                                    value = hipsText,
                                    onValueChange = { hipsText = it },
                                    unitSuffix = "cm",
                                    onHelpClick = {
                                        activeHelpInfo = MeasurementHelpInfo(
                                            title = "Jak mierzyć obwód bioder?",
                                            description = "Złącz stopy razem. Znajdź najszerszy punkt bioder i pośladków. Poprowadź taśmę krawiecką równolegle do podłoża.",
                                            goldenRule = "Złota zasada: Upewnij się w lustrze, że taśma z tyłu nie zsunęła się w dół ani nie podwinęła.",
                                            icon = Icons.Filled.Straighten
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )

                                IntuitiveInputField(
                                    label = "Ramię / Biceps",
                                    value = bicepsText,
                                    onValueChange = { bicepsText = it },
                                    unitSuffix = "cm",
                                    onHelpClick = {
                                        activeHelpInfo = MeasurementHelpInfo(
                                            title = "Jak mierzyć obwód ramienia (bicepsa)?",
                                            description = "Mierz w najszerszym punkcie ramienia (w połowie między barkiem a łokciem). Zawsze mierz to samo ramię (np. prawe).",
                                            goldenRule = "Złota zasada: Wybierz stan (swobodnie opuszczone lub ugięte pod kątem 90° w napięciu) i powtarzaj zawsze ten sam.",
                                            icon = Icons.Filled.FitnessCenter
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Rząd 3: Udo
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                IntuitiveInputField(
                                    label = "Udo",
                                    value = thighText,
                                    onValueChange = { thighText = it },
                                    unitSuffix = "cm",
                                    onHelpClick = {
                                        activeHelpInfo = MeasurementHelpInfo(
                                            title = "Jak mierzyć obwód uda?",
                                            description = "Stań w lekkim rozkroku, równomiernie opierając ciężar na obu stopach. Mierz w najszerszym miejscu uda (tuż pod pośladkiem).",
                                            goldenRule = "Złota zasada: Nie napinaj mięśnia czworogłowego podczas pomiaru. Mierz zawsze tę samą nogę.",
                                            icon = Icons.Filled.Straighten
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(0.5f)
                                )
                            }
                        }
                    }

                    // SEKCJA 3: ZDJĘCIA SYLWETKI DO PORÓWNAŃ
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, Slate200)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.PhotoCamera, contentDescription = null, tint = Emerald600, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Zdjęcia sylwetki do porównań", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Slate900)
                                }
                                IconButton(
                                    onClick = {
                                        activeHelpInfo = MeasurementHelpInfo(
                                            title = "Jak robić idealne zdjęcia sylwetki?",
                                            description = "Ustaw aparat na wysokości klatki piersiowej lub pępka (np. na półce z samowyzwalaczem na 5 sekund). Zachowaj wyprostowaną, zrelaksowaną postawę.",
                                            goldenRule = "Złota zasada: Używaj naturalnego światła z przodu (przy oknie), zawsze w tej samej bieliźnie lub stroju, o tej samej porze rano.",
                                            icon = Icons.Filled.PhotoCamera
                                        )
                                    },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Outlined.Info, contentDescription = "Wskazówki fotograficzne", tint = Emerald600, modifier = Modifier.size(18.dp))
                                }
                            }

                            Text(
                                text = "Stały kadr i oświetlenie gwarantują rzetelne porównanie postępów:",
                                fontSize = 11.sp,
                                color = Slate500,
                                modifier = Modifier.padding(bottom = 10.dp)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PhotoSlotCard(
                                    label = "Przód",
                                    photoPath = photoFrontPath,
                                    onCamera = { launchCamera("front") },
                                    onGallery = { launchGallery("front") },
                                    onRemove = { photoFrontPath = null },
                                    modifier = Modifier.weight(1f)
                                )

                                PhotoSlotCard(
                                    label = "Bok",
                                    photoPath = photoSidePath,
                                    onCamera = { launchCamera("side") },
                                    onGallery = { launchGallery("side") },
                                    onRemove = { photoSidePath = null },
                                    modifier = Modifier.weight(1f)
                                )

                                PhotoSlotCard(
                                    label = "Tył",
                                    photoPath = photoBackPath,
                                    onCamera = { launchCamera("back") },
                                    onGallery = { launchGallery("back") },
                                    onRemove = { photoBackPath = null },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // SEKCJA 4: NOTATKA
                    OutlinedTextField(
                        value = notesText,
                        onValueChange = { notesText = it },
                        label = { Text("Notatka (np. samopoczucie, na czczo, po cheat mealu)") },
                        leadingIcon = { Icon(Icons.Filled.EditNote, contentDescription = null, tint = Slate500) },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 2,
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Dolne przyciski
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Anuluj", color = Slate600)
                    }

                    Button(
                        onClick = {
                            if (!hasPartnerEditConsent) {
                                Toast.makeText(context, "Partner nie wyraził zgody na wpisywanie pomiarów z Twojego telefonu!", Toast.LENGTH_LONG).show()
                                return@Button
                            }

                            val w = weightText.replace(",", ".").toDoubleOrNull()
                            if (w == null || w <= 0.0) {
                                Toast.makeText(context, "Podaj prawidłową wagę (np. 74.5)", Toast.LENGTH_SHORT).show()
                                return@Button
                            }

                            val measurement = BodyMeasurement(
                                id = "",
                                householdId = householdId,
                                profileId = selectedProfile?.id ?: selectedProfileId,
                                profileName = selectedProfile?.displayNameClean ?: "Użytkownik",
                                date = date.trim(),
                                weightKg = w,
                                waistCm = waistText.replace(",", ".").toDoubleOrNull(),
                                chestCm = chestText.replace(",", ".").toDoubleOrNull(),
                                hipsCm = hipsText.replace(",", ".").toDoubleOrNull(),
                                bicepsCm = bicepsText.replace(",", ".").toDoubleOrNull(),
                                thighCm = thighText.replace(",", ".").toDoubleOrNull(),
                                bodyFatPercent = bodyFatText.replace(",", ".").toDoubleOrNull(),
                                photoFront = photoFrontPath,
                                photoSide = photoSidePath,
                                photoBack = photoBackPath,
                                notes = notesText.trim().ifEmpty { null }
                            )

                            onSave(measurement)
                            Toast.makeText(context, "Pomyślnie zapisano pomiar ciała dla ${measurement.profileName}!", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        },
                        enabled = hasPartnerEditConsent,
                        modifier = Modifier.weight(1.5f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (hasPartnerEditConsent) Emerald600 else Slate400
                        )
                    ) {
                        Icon(
                            imageVector = if (hasPartnerEditConsent) Icons.Filled.Check else Icons.Filled.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (hasPartnerEditConsent) "Zapisz pomiar" else "Brak zgody partnera",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    // Modal z podpowiedzią (i) jak wykonać pomiar
    activeHelpInfo?.let { help ->
        AlertDialog(
            onDismissRequest = { activeHelpInfo = null },
            icon = {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Emerald50),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(help.icon, contentDescription = null, tint = Emerald600, modifier = Modifier.size(24.dp))
                }
            },
            title = {
                Text(
                    text = help.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Slate900
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = help.description,
                        fontSize = 13.sp,
                        color = Slate700,
                        lineHeight = 18.sp
                    )

                    Surface(
                        color = Emerald50,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Emerald200)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(Icons.Filled.Lightbulb, contentDescription = null, tint = Emerald700, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = help.goldenRule,
                                fontSize = 11.sp,
                                color = Emerald900,
                                fontWeight = FontWeight.Medium,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { activeHelpInfo = null },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Rozumiem")
                }
            }
        )
    }
}

/**
 * Intuicyjne pole formularza pomiarowego z ikoną (i) i jednostką
 */
@Composable
fun IntuitiveInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    unitSuffix: String,
    onHelpClick: () -> Unit,
    modifier: Modifier = Modifier,
    isRequired: Boolean = false
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = label,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Slate700
                )
                if (isRequired) {
                    Text(" *", color = Color(0xFFEF4444), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            IconButton(
                onClick = onHelpClick,
                modifier = Modifier.size(20.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = "Instrukcja: $label",
                    tint = Teal600,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text("0.0", color = Slate400, fontSize = 13.sp) },
            suffix = {
                Text(
                    text = unitSuffix,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Slate600
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Emerald600,
                unfocusedBorderColor = Slate300
            )
        )
    }
}

@Composable
fun PhotoSlotCard(
    label: String,
    photoPath: String?,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.height(130.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = if (photoPath != null) Color.Black else Slate100),
        border = BorderStroke(1.dp, if (photoPath != null) Emerald600 else Slate200)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (photoPath != null && File(photoPath).exists()) {
                AsyncImage(
                    model = File(photoPath),
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Pasek nazwy i usunięcia
                Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        IconButton(onClick = onRemove, modifier = Modifier.size(20.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Usuń", tint = Color.White, modifier = Modifier.size(12.dp))
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Slate700)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = onCamera,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Emerald50)
                        ) {
                            Icon(Icons.Filled.PhotoCamera, contentDescription = "Zrób zdjęcie", tint = Emerald600, modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            onClick = onGallery,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Teal50)
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = "Z galerii", tint = Teal600, modifier = Modifier.size(16.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Aparat / Galeria", fontSize = 8.sp, color = Slate400)
                }
            }
        }
    }
}
