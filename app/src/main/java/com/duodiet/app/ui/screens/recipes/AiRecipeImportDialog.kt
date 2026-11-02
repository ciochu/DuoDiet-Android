package com.duodiet.app.ui.screens.recipes

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.duodiet.app.data.model.DietProfile
import com.duodiet.app.data.model.ImagePayload
import com.duodiet.app.data.model.ParseRecipeRequest
import com.duodiet.app.data.model.ProfileBrief
import com.duodiet.app.data.model.Recipe
import com.duodiet.app.data.remote.ApiClient
import com.duodiet.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiRecipeImportDialog(
    profiles: List<DietProfile> = emptyList(),
    onRecipeParsed: (Recipe) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) } // 0: Zdjęcie / Zrzut, 1: Wklejony tekst
    var recipeText by remember { mutableStateOf("") }
    var userNote by remember { mutableStateOf("") }

    var selectedPhotoPath by remember { mutableStateOf<String?>(null) }
    var selectedPhotoBase64 by remember { mutableStateOf<String?>(null) }
    var selectedPhotoMime by remember { mutableStateOf<String>("image/jpeg") }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            val savedPath = saveImportPhotoBitmap(context, bitmap)
            val base64 = bitmapToBase64(bitmap)
            selectedPhotoPath = savedPath
            selectedPhotoBase64 = base64
            selectedPhotoMime = "image/jpeg"
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val savedPath = saveImportPhotoUri(context, uri)
            val pair = uriToBase64(context, uri)
            if (pair != null) {
                selectedPhotoPath = savedPath
                selectedPhotoMime = pair.first
                selectedPhotoBase64 = pair.second
            }
        }
    }

    fun startAiAnalysis() {
        val hasText = recipeText.isNotBlank()
        val hasImage = selectedPhotoBase64 != null

        if (!hasText && !hasImage) {
            Toast.makeText(context, "Dodaj zdjęcie przepisu lub wklej tekst", Toast.LENGTH_SHORT).show()
            return
        }

        isLoading = true
        errorMessage = null

        coroutineScope.launch {
            try {
                val fullText = buildString {
                    if (hasText) append(recipeText.trim())
                    if (userNote.isNotBlank()) {
                        if (isNotEmpty()) append("\n\n")
                        append("Dodatkowe wytyczne użytkownika: ").append(userNote.trim())
                    }
                }.ifEmpty { null }

                val imagePayload = if (hasImage) {
                    ImagePayload(
                        mimeType = selectedPhotoMime,
                        data = selectedPhotoBase64!!
                    )
                } else null

                val profileBriefs = profiles.map {
                    ProfileBrief(
                        id = it.id,
                        name = it.displayNameClean,
                        targetKcal = it.targetKcal.toInt(),
                        isChild = it.isChild
                    )
                }

                val request = ParseRecipeRequest(
                    text = fullText,
                    image = imagePayload,
                    profiles = profileBriefs.ifEmpty { null },
                    userEmail = ApiClient.currentUserEmail.ifEmpty { null },
                    isPremium = ApiClient.isCurrentUserPremium
                )

                val response = withContext(Dispatchers.IO) {
                    ApiClient.service.parseRecipe(request)
                }

                val draft = response.toRecipeDraft(imagePath = selectedPhotoPath)
                isLoading = false
                onRecipeParsed(draft)
            } catch (e: Exception) {
                isLoading = false
                errorMessage = e.message ?: "Nie udało się przeanalizować przepisu"
                Toast.makeText(context, "Błąd AI: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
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
                                .background(Emerald100),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Emerald700, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Importuj przepis z AI",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate900
                            )
                            Text(
                                text = "Gemini odczyta składniki i makro do DuoDiet",
                                fontSize = 11.sp,
                                color = Slate500
                            )
                        }
                    }

                    IconButton(onClick = onDismiss, enabled = !isLoading) {
                        Icon(Icons.Filled.Close, contentDescription = "Zamknij", tint = Slate600)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Zakładki (Zdjęcie / Zrzut ekranu vs Wklej tekst)
                PrimaryTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.background,
                    contentColor = Emerald700
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Zdjęcie / Zrzut", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                        icon = { Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Wklej tekst", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                        icon = { Icon(Icons.Filled.TextFields, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Treść zakładki z przewijaniem
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (selectedTab == 0) {
                        // --- ZDJĘCIE Z KSIĄŻKI LUB ZRZUT EKRANU ---
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Slate50),
                            border = BorderStroke(1.dp, Slate200)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "Zdjęcie strony z książki lub zrzut ekranu",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Slate900
                                )
                                Text(
                                    text = "Zrób zdjęcie strony książki kucharskiej albo wybierz zrzut ekranu z telefonu (np. z Instagrama, TikToka, bloga kulinarnego).",
                                    fontSize = 11.sp,
                                    color = Slate500,
                                    lineHeight = 15.sp
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                if (selectedPhotoPath != null) {
                                    val path = selectedPhotoPath!!
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(200.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    ) {
                                        AsyncImage(
                                            model = File(path),
                                            contentDescription = "Wybrane zdjęcie",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )

                                        IconButton(
                                            onClick = {
                                                selectedPhotoPath = null
                                                selectedPhotoBase64 = null
                                            },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(8.dp)
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.65f))
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = "Usuń", tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { cameraLauncher.launch(null) },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(vertical = 14.dp)
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Icon(Icons.Filled.PhotoCamera, contentDescription = null, tint = Emerald700, modifier = Modifier.size(24.dp))
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text("Aparat", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Emerald900)
                                                Text("Książka kucharska", fontSize = 10.sp, color = Slate500)
                                            }
                                        }

                                        OutlinedButton(
                                            onClick = { galleryLauncher.launch("image/*") },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(vertical = 14.dp)
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = Teal700, modifier = Modifier.size(24.dp))
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text("Galeria", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Teal900)
                                                Text("Zrzut ekranu", fontSize = 10.sp, color = Slate500)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // --- WKLEJONY TEKST PRZEPISU ---
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Slate50),
                            border = BorderStroke(1.dp, Slate200)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Skopiowany tekst przepisu",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Slate900
                                    )

                                    TextButton(
                                        onClick = {
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            val clip = clipboard?.primaryClip?.getItemAt(0)?.text?.toString()
                                            if (!clip.isNullOrBlank()) {
                                                recipeText = clip
                                                Toast.makeText(context, "Wklejono tekst ze schowka!", Toast.LENGTH_SHORT).show()
                                            } else {
                                                Toast.makeText(context, "Schowek jest pusty", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Icon(Icons.Filled.ContentPaste, contentDescription = null, tint = Emerald700, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Wklej", fontSize = 11.sp, color = Emerald700)
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = recipeText,
                                    onValueChange = { recipeText = it },
                                    placeholder = {
                                        Text("Wklej tutaj składniki, instrukcję lub cały przepis skopiowany z internetu, notatek lub komunikatora...")
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 160.dp, max = 260.dp),
                                    minLines = 6
                                )
                            }
                        }
                    }

                    // Opcjonalne dodatkowe uwagi dla AI
                    OutlinedTextField(
                        value = userNote,
                        onValueChange = { userNote = it },
                        label = { Text("Dodatkowe uwagi dla AI (opcjonalnie)") },
                        placeholder = { Text("np. Zmniejsz ilość tłuszczu, wersja bezglutenowa, dla 2 osób") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        leadingIcon = {
                            Icon(Icons.Filled.TipsAndUpdates, contentDescription = null, tint = Emerald600)
                        }
                    )

                    // Informacja o działaniu
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Emerald50.copy(alpha = 0.6f)),
                        border = BorderStroke(1.dp, Emerald200)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Info, contentDescription = null, tint = Emerald700, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Przepis nie zostanie od razu zapisany. AI uzupełni wszystkie pola w formularzu, włączy stoper i przeliczy makroskładniki do Twojego wglądu i akceptacji.",
                                fontSize = 11.sp,
                                color = Emerald900,
                                lineHeight = 15.sp
                            )
                        }
                    }

                    // Komunikat błędu jeśli wystąpił
                    if (errorMessage != null) {
                        Text(
                            text = "Błąd: $errorMessage",
                            color = Color.Red,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Pasek stanu ładowania lub przyciski akcji
                if (isLoading) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Emerald50)
                            .border(1.dp, Emerald300, RoundedCornerShape(14.dp))
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = Emerald600, modifier = Modifier.size(32.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Gemini analizuje przepis...",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Emerald800
                        )
                        Text(
                            text = "Rozpoznawanie składników, przeliczanie makro i garnka DuoDiet",
                            fontSize = 11.sp,
                            color = Slate600
                        )
                    }
                } else {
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
                            onClick = { startAiAnalysis() },
                            modifier = Modifier.weight(1.6f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Analizuj z AI ✨", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

private fun saveImportPhotoBitmap(context: Context, bitmap: Bitmap): String? {
    return try {
        val dir = File(context.filesDir, "recipe_photos").apply { if (!exists()) mkdirs() }
        val file = File(dir, "import_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
        }
        file.absolutePath
    } catch (e: Exception) {
        null
    }
}

private fun saveImportPhotoUri(context: Context, uri: Uri): String? {
    return try {
        val dir = File(context.filesDir, "recipe_photos").apply { if (!exists()) mkdirs() }
        val file = File(dir, "import_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(file).use { output ->
                input.copyTo(output)
            }
        }
        file.absolutePath
    } catch (e: Exception) {
        null
    }
}

private fun bitmapToBase64(bitmap: Bitmap): String {
    val outputStream = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, 85, outputStream)
    val byteArray = outputStream.toByteArray()
    return Base64.encodeToString(byteArray, Base64.NO_WRAP)
}

private fun uriToBase64(context: Context, uri: Uri): Pair<String, String>? {
    return try {
        val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
        val input = context.contentResolver.openInputStream(uri) ?: return null
        val bytes = input.readBytes()
        input.close()
        val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        mime to base64
    } catch (e: Exception) {
        null
    }
}
