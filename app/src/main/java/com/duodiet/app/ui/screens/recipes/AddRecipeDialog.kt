package com.duodiet.app.ui.screens.recipes

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.duodiet.app.data.model.Ingredient
import com.duodiet.app.data.model.MacroSummary
import com.duodiet.app.data.model.Recipe
import com.duodiet.app.ui.theme.*
import java.io.File
import java.io.FileOutputStream

data class RecipeStepDraft(
    val id: String = java.util.UUID.randomUUID().toString(),
    val text: String,
    val photoPath: String? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddRecipeDialog(
    initialRecipe: Recipe? = null,
    isEditMode: Boolean = false,
    onAiImportClick: (() -> Unit)? = null,
    onSave: (Recipe) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    var title by remember(initialRecipe) { mutableStateOf(initialRecipe?.title ?: "") }
    val selectedCategories = remember(initialRecipe) {
        mutableStateListOf<String>().apply {
            if (initialRecipe != null && initialRecipe.categories.isNotEmpty()) {
                addAll(initialRecipe.categories)
            } else if (initialRecipe != null && initialRecipe.category.isNotBlank()) {
                add(initialRecipe.category)
            } else {
                add("dinner")
            }
        }
    }
    var prepTimeMinutes by remember(initialRecipe) { mutableIntStateOf(initialRecipe?.prepTime ?: 30) }
    var servingsText by remember(initialRecipe) { mutableStateOf((initialRecipe?.servings ?: 2).toString()) }
    var potSummary by remember(initialRecipe) { mutableStateOf(initialRecipe?.potSummary ?: "") }

    // Zdjęcie główne
    var mainPhotoPath by remember(initialRecipe) { mutableStateOf<String?>(initialRecipe?.imageUrl) }

    // Makroskładniki
    var kcalText by remember(initialRecipe) {
        mutableStateOf(
            initialRecipe?.baseMacros?.kcal?.takeIf { it > 0 }?.toInt()?.toString() ?: "550"
        )
    }
    var proteinText by remember(initialRecipe) {
        mutableStateOf(
            initialRecipe?.baseMacros?.protein?.takeIf { it > 0 }?.toInt()?.toString() ?: "35"
        )
    }
    var fatText by remember(initialRecipe) {
        mutableStateOf(
            initialRecipe?.baseMacros?.fat?.takeIf { it > 0 }?.toInt()?.toString() ?: "18"
        )
    }
    var carbsText by remember(initialRecipe) {
        mutableStateOf(
            initialRecipe?.baseMacros?.carbs?.takeIf { it > 0 }?.toInt()?.toString() ?: "60"
        )
    }

    // Składniki
    val ingredients = remember(initialRecipe) {
        mutableStateListOf<Ingredient>().apply {
            if (initialRecipe != null) {
                addAll(initialRecipe.ingredients)
            }
        }
    }
    var newIngName by remember { mutableStateOf("") }
    var newIngAmount by remember { mutableStateOf("") }
    var newIngUnit by remember { mutableStateOf("g") }

    // Kroki przygotowania
    val steps = remember(initialRecipe) {
        mutableStateListOf<RecipeStepDraft>().apply {
            if (initialRecipe != null) {
                initialRecipe.instructions.forEachIndexed { idx, text ->
                    val photo = initialRecipe.stepImages.getOrNull(idx)?.takeIf { it.isNotBlank() }
                    add(RecipeStepDraft(text = text, photoPath = photo))
                }
            }
        }
    }
    var newInstructionText by remember { mutableStateOf("") }
    var newInstructionPhotoPath by remember { mutableStateOf<String?>(null) }

    // Zarządzanie wyborem źródła zdjęcia (aparat, galeria, URL)
    // Target może przyjmować: "main", "new_step", "step_0", "step_1", itp.
    var activePhotoTarget by remember { mutableStateOf<String?>(null) }
    var showPhotoSourceSheet by remember { mutableStateOf(false) }
    var showUrlInputDialog by remember { mutableStateOf(false) }
    var tempUrlInput by remember { mutableStateOf("") }

    fun handlePhotoResult(path: String) {
        when {
            activePhotoTarget == "main" -> mainPhotoPath = path
            activePhotoTarget == "new_step" -> newInstructionPhotoPath = path
            activePhotoTarget?.startsWith("step_") == true -> {
                val idx = activePhotoTarget!!.removePrefix("step_").toIntOrNull()
                if (idx != null && idx in steps.indices) {
                    steps[idx] = steps[idx].copy(photoPath = path)
                }
            }
        }
        activePhotoTarget = null
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            val savedPath = saveRecipeBitmap(context, bitmap, activePhotoTarget ?: "photo")
            if (savedPath != null) {
                handlePhotoResult(savedPath)
                Toast.makeText(context, "Dodano zdjęcie!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val savedPath = saveRecipeUri(context, uri, activePhotoTarget ?: "photo")
            if (savedPath != null) {
                handlePhotoResult(savedPath)
                Toast.makeText(context, "Dodano zdjęcie z galerii!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val categoryList = listOf(
        "breakfast" to "Śniadanie",
        "lunch" to "Drugie śniadanie / Lunch",
        "dinner" to "Obiad",
        "snack" to "Przekąska / Podwieczorek",
        "supper" to "Kolacja",
        "dessert" to "Deser / Koktajl"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.94f),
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
                    Column {
                        Text(
                            text = when {
                                isEditMode -> "Edytuj przepis"
                                initialRecipe != null -> "Dostosuj i zatwierdź przepis ✨"
                                else -> "Nowy przepis"
                            },
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Slate900
                        )
                        Text(
                            text = if (isEditMode)
                                "Zmiany zobaczą wszyscy domownicy"
                            else if (initialRecipe != null)
                                "Gemini AI przygotowało wstępny projekt. Sprawdź i dostosuj przed zapisem."
                            else
                                "Wprowadź danie do wspólnego garnka DuoDiet",
                            fontSize = 12.sp,
                            color = Slate500
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (initialRecipe == null && onAiImportClick != null) {
                            FilledTonalButton(
                                onClick = {
                                    onDismiss()
                                    onAiImportClick()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Emerald50,
                                    contentColor = Emerald700
                                )
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Wypełnij z AI", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "Zamknij", tint = Slate600)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Zawartość formularza z przewijaniem
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (initialRecipe != null && !isEditMode) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Emerald50),
                            border = BorderStroke(1.dp, Emerald300)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Emerald600, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Przepis zinterpretowany przez AI ✨",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = Emerald900
                                    )
                                    Text(
                                        text = "Wszystkie pola, stoper i składniki zostały wstępnie wypełnione. Wprowadź ewentualne poprawki i kliknij 'Zapisz przepis' na dole.",
                                        fontSize = 11.sp,
                                        color = Emerald800,
                                        lineHeight = 15.sp
                                    )
                                }
                            }
                        }
                    }

                    // --- ZDJĘCIE GŁÓWNE DANIA ---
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
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Image, contentDescription = null, tint = Emerald600, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Zdjęcie główne dania", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Slate900)
                                }
                                if (mainPhotoPath != null) {
                                    TextButton(
                                        onClick = { mainPhotoPath = null },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = null, tint = Color.Red, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Usuń", color = Color.Red, fontSize = 12.sp)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            if (mainPhotoPath != null) {
                                val path = mainPhotoPath!!
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                ) {
                                    AsyncImage(
                                        model = if (path.startsWith("http") || path.startsWith("content:")) path else File(path),
                                        contentDescription = "Zdjęcie dania",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            activePhotoTarget = "main"
                                            showPhotoSourceSheet = true
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.Black.copy(alpha = 0.6f)),
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Zmień zdjęcie", color = Color.White, fontSize = 11.sp)
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(1.dp, Emerald200, RoundedCornerShape(12.dp))
                                        .background(Emerald50.copy(alpha = 0.5f))
                                        .padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(Icons.Filled.PhotoCamera, contentDescription = null, tint = Emerald600, modifier = Modifier.size(32.dp))
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Dodaj apetyczne zdjęcie gotowego posiłku",
                                        fontSize = 12.sp,
                                        color = Slate600
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                activePhotoTarget = "main"
                                                cameraLauncher.launch(null)
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Icon(Icons.Filled.PhotoCamera, contentDescription = null, tint = Emerald700, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Aparat", fontSize = 11.sp, color = Emerald800)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                activePhotoTarget = "main"
                                                galleryLauncher.launch("image/*")
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = Teal700, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Galeria", fontSize = 11.sp, color = Teal800)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                activePhotoTarget = "main"
                                                tempUrlInput = ""
                                                showUrlInputDialog = true
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Icon(Icons.Filled.Link, contentDescription = null, tint = Slate600, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Link URL", fontSize = 11.sp, color = Slate700)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Tytuł przepisu
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Tytuł przepisu *") },
                        placeholder = { Text("np. Aromatyczne curry z ciecierzycą") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        leadingIcon = {
                            Icon(Icons.Filled.Restaurant, contentDescription = null, tint = Emerald600)
                        }
                    )

                    // --- KATEGORIA POSIŁKU (LISTA WYBIERALNA Z CHECKBOXAMI) ---
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                        border = BorderStroke(1.dp, Slate200)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Checklist, contentDescription = null, tint = Emerald600, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Kategoria posiłku (zaznacz pasujące):", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Slate900)
                            }
                            Spacer(modifier = Modifier.height(8.dp))

                            // Podział na 2 kolumny, aby kategorie były czytelne i nie rozjeżdżały się
                            val half = (categoryList.size + 1) / 2
                            val col1 = categoryList.take(half)
                            val col2 = categoryList.drop(half)

                            Row(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.weight(1f)) {
                                    col1.forEach { (key, label) ->
                                        CategoryCheckboxRow(
                                            label = label,
                                            checked = selectedCategories.contains(key),
                                            onToggle = {
                                                if (selectedCategories.contains(key)) {
                                                    if (selectedCategories.size > 1) selectedCategories.remove(key)
                                                } else {
                                                    selectedCategories.add(key)
                                                }
                                            }
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    col2.forEach { (key, label) ->
                                        CategoryCheckboxRow(
                                            label = label,
                                            checked = selectedCategories.contains(key),
                                            onToggle = {
                                                if (selectedCategories.contains(key)) {
                                                    if (selectedCategories.size > 1) selectedCategories.remove(key)
                                                } else {
                                                    selectedCategories.add(key)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // --- CZAS GOTOWANIA (ALA STOPER) ---
                    CookingTimeStopwatchPicker(
                        minutes = prepTimeMinutes,
                        onMinutesChange = { prepTimeMinutes = it }
                    )

                    // Liczba porcji bazy
                    ServingsStepperCard(
                        servingsText = servingsText,
                        onServingsChange = { servingsText = it }
                    )

                    // Wskazówka do wspólnego garnka DuoDiet
                    OutlinedTextField(
                        value = potSummary,
                        onValueChange = { potSummary = it },
                        label = { Text("Wskazówka DuoDiet (Wspólny garnek)") },
                        placeholder = { Text("np. Baza dla dwojga. Dla Niego dodatkowa porcja kurczaka i ryżu, dla Niej więcej warzyw i lekki jogurt.") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 3,
                        leadingIcon = {
                            Icon(Icons.Filled.SoupKitchen, contentDescription = null, tint = Emerald700)
                        }
                    )

                    // Makroskładniki bazy
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Wartości odżywcze 1 porcji bazy:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Slate700)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedTextField(
                                    value = kcalText,
                                    onValueChange = { kcalText = it },
                                    label = { Text("Kcal") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = proteinText,
                                    onValueChange = { proteinText = it },
                                    label = { Text("B (g)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = fatText,
                                    onValueChange = { fatText = it },
                                    label = { Text("T (g)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = carbsText,
                                    onValueChange = { carbsText = it },
                                    label = { Text("W (g)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                            }
                        }
                    }

                    // --- SEKCJA SKŁADNIKÓW ---
                    Text(
                        text = "Składniki (${ingredients.size}):",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Slate900
                    )

                    ingredients.forEachIndexed { idx, ing ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Slate100)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "• ${ing.name}: ${if (ing.amount % 1.0 == 0.0) ing.amount.toInt().toString() else ing.amount} ${ing.unit}",
                                fontSize = 13.sp,
                                color = Slate800
                            )
                            IconButton(
                                onClick = { ingredients.removeAt(idx) },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Usuń", tint = Color.Red, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    // Formularz dodawania składnika
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newIngName,
                            onValueChange = { newIngName = it },
                            label = { Text("Składnik") },
                            placeholder = { Text("np. Ciecierzyca") },
                            modifier = Modifier.weight(1.8f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = newIngAmount,
                            onValueChange = { newIngAmount = it },
                            label = { Text("Ilość") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = newIngUnit,
                            onValueChange = { newIngUnit = it },
                            label = { Text("Jedn.") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        IconButton(
                            onClick = {
                                if (newIngName.isNotBlank()) {
                                    val amt = newIngAmount.toDoubleOrNull() ?: 1.0
                                    ingredients.add(
                                        Ingredient(
                                            name = newIngName.trim(),
                                            amount = amt,
                                            unit = if (newIngUnit.isNotBlank()) newIngUnit.trim() else "g"
                                        )
                                    )
                                    newIngName = ""
                                    newIngAmount = ""
                                }
                            },
                            enabled = newIngName.isNotBlank(),
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (newIngName.isNotBlank()) Emerald600 else Slate200)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Dodaj składnik", tint = Color.White)
                        }
                    }

                    // --- INSTRUKCJA PRZYGOTOWANIA ZE ZDJĘCIAMI KROKÓW ---
                    Text(
                        text = "Instrukcja przygotowania (${steps.size} kroków):",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Slate900
                    )

                    steps.forEachIndexed { idx, step ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = Slate100),
                            border = BorderStroke(1.dp, Slate200)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(modifier = Modifier.weight(1f)) {
                                        Surface(
                                            shape = CircleShape,
                                            color = Emerald100,
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "${idx + 1}",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.sp,
                                                    color = Emerald700
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = step.text,
                                            fontSize = 13.sp,
                                            color = Slate800,
                                            lineHeight = 18.sp
                                        )
                                    }

                                    IconButton(
                                        onClick = { steps.removeAt(idx) },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = "Usuń krok", tint = Color.Red, modifier = Modifier.size(16.dp))
                                    }
                                }

                                // Zdjęcie do tego kroku (jeśli dodano)
                                if (step.photoPath != null) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    val path = step.photoPath
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(130.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    ) {
                                        AsyncImage(
                                            model = if (path.startsWith("http") || path.startsWith("content:")) path else File(path),
                                            contentDescription = "Zdjęcie kroku ${idx + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        IconButton(
                                            onClick = { steps[idx] = steps[idx].copy(photoPath = null) },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.6f))
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = "Usuń zdjęcie", tint = Color.White, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                } else {
                                    // Opcjonalny przycisk dodania zdjęcia do istniejącego kroku
                                    Spacer(modifier = Modifier.height(4.dp))
                                    TextButton(
                                        onClick = {
                                            activePhotoTarget = "step_$idx"
                                            showPhotoSourceSheet = true
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                    ) {
                                        Icon(Icons.Filled.PhotoCamera, contentDescription = null, tint = Emerald700, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("+ Dodaj zdjęcie do tego kroku (opcjonalnie)", fontSize = 11.sp, color = Emerald700)
                                    }
                                }
                            }
                        }
                    }

                    // Formularz dodawania nowego kroku
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Slate50),
                        border = BorderStroke(1.dp, Emerald200)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Dodaj kolejny krok przygotowania:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Slate700)
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = newInstructionText,
                                onValueChange = { newInstructionText = it },
                                placeholder = { Text("np. Podsmaż cebulę i czosnek na oliwie...") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                                maxLines = 4
                            )

                            // Podgląd wybranego zdjęcia do kroku (jeśli zostało wybrane)
                            if (newInstructionPhotoPath != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                val path = newInstructionPhotoPath!!
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Emerald50)
                                        .padding(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        AsyncImage(
                                            model = if (path.startsWith("http") || path.startsWith("content:")) path else File(path),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Zdjęcie dołączone do kroku", fontSize = 11.sp, color = Emerald800, fontWeight = FontWeight.Medium)
                                    }
                                    IconButton(
                                        onClick = { newInstructionPhotoPath = null },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = "Usuń", tint = Color.Red, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        activePhotoTarget = "new_step"
                                        showPhotoSourceSheet = true
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Filled.PhotoCamera, contentDescription = null, tint = Emerald700, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (newInstructionPhotoPath != null) "Zmień foto" else "Foto kroku (opcjonalnie)",
                                        fontSize = 11.sp,
                                        color = Emerald800
                                    )
                                }

                                Button(
                                    onClick = {
                                        if (newInstructionText.isNotBlank()) {
                                            steps.add(
                                                RecipeStepDraft(
                                                    text = newInstructionText.trim(),
                                                    photoPath = newInstructionPhotoPath
                                                )
                                            )
                                            newInstructionText = ""
                                            newInstructionPhotoPath = null
                                        }
                                    },
                                    enabled = newInstructionText.isNotBlank(),
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Dodaj krok", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Przyciski Zapisz / Anuluj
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
                            if (title.isNotBlank()) {
                                // copy() zachowuje id, autora, ulubione i tagi edytowanego przepisu
                                val recipe = (initialRecipe ?: Recipe()).copy(
                                    title = title.trim(),
                                    category = selectedCategories.firstOrNull() ?: "dinner",
                                    categories = selectedCategories.toList(),
                                    prepTime = prepTimeMinutes,
                                    servings = servingsText.toIntOrNull() ?: 2,
                                    potSummary = if (potSummary.isNotBlank()) potSummary.trim() else null,
                                    imageUrl = mainPhotoPath?.trim()?.ifEmpty { null },
                                    baseMacros = MacroSummary(
                                        kcal = kcalText.toDoubleOrNull() ?: 0.0,
                                        protein = proteinText.toDoubleOrNull() ?: 0.0,
                                        fat = fatText.toDoubleOrNull() ?: 0.0,
                                        carbs = carbsText.toDoubleOrNull() ?: 0.0
                                    ),
                                    ingredients = ingredients.toList(),
                                    instructions = steps.map { it.text },
                                    stepImages = steps.map { it.photoPath ?: "" }
                                )
                                onSave(recipe)
                            }
                        },
                        enabled = title.isNotBlank(),
                        modifier = Modifier.weight(1.5f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Zapisz przepis", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // Modal wyboru źródła zdjęcia (Aparat / Galeria / URL)
    if (showPhotoSourceSheet) {
        AlertDialog(
            onDismissRequest = { showPhotoSourceSheet = false },
            title = {
                Text(
                    text = "Wybierz źródło zdjęcia",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                showPhotoSourceSheet = false
                                cameraLauncher.launch(null)
                            },
                        color = Slate50,
                        border = BorderStroke(1.dp, Slate200)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.PhotoCamera, contentDescription = null, tint = Emerald600)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Zrób zdjęcie aparatem", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                showPhotoSourceSheet = false
                                galleryLauncher.launch("image/*")
                            },
                        color = Slate50,
                        border = BorderStroke(1.dp, Slate200)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = Teal600)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Wybierz z galerii zdjęć", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                showPhotoSourceSheet = false
                                tempUrlInput = ""
                                showUrlInputDialog = true
                            },
                        color = Slate50,
                        border = BorderStroke(1.dp, Slate200)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Link, contentDescription = null, tint = Slate600)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Wklej link internetowy (URL)", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showPhotoSourceSheet = false }) {
                    Text("Anuluj", color = Slate600)
                }
            }
        )
    }

    // Dialog wpisywania adresu URL do zdjęcia
    if (showUrlInputDialog) {
        AlertDialog(
            onDismissRequest = { showUrlInputDialog = false },
            title = {
                Text("Wklej adres URL zdjęcia", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            },
            text = {
                Column {
                    Text("Wklej bezpośredni link (https://...) do zdjęcia potrawy lub kroku:", fontSize = 12.sp, color = Slate600)
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = tempUrlInput,
                        onValueChange = { tempUrlInput = it },
                        placeholder = { Text("https://example.com/danie.jpg") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (tempUrlInput.isNotBlank()) {
                            handlePhotoResult(tempUrlInput.trim())
                            showUrlInputDialog = false
                            Toast.makeText(context, "Zapisano link do zdjęcia!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                ) {
                    Text("Zastosuj")
                }
            },
            dismissButton = {
                TextButton(onClick = { showUrlInputDialog = false }) {
                    Text("Anuluj", color = Slate600)
                }
            }
        )
    }
}

@Composable
fun CookingTimeStopwatchPicker(
    minutes: Int,
    onMinutesChange: (Int) -> Unit
) {
    var isManualEdit by remember { mutableStateOf(false) }
    var manualText by remember(minutes) { mutableStateOf(minutes.toString()) }

    val hours = minutes / 60
    val remainingMins = minutes % 60
    val formattedTime = if (hours > 0) {
        String.format("%02d:%02d", hours, remainingMins)
    } else {
        String.format("00:%02d", minutes)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Slate900),
        border = BorderStroke(1.5.dp, Emerald500.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Koronka i zawieszka stopera
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Emerald600.copy(alpha = 0.25f))
                        .border(1.dp, Emerald400, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Timer,
                        contentDescription = "Stoper",
                        tint = Emerald400,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "CZAS GOTOWANIA (STOPER)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Emerald300,
                    letterSpacing = 1.1.sp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Główny cyfrowy wyświetlacz stopera
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0F172A))
                    .border(1.dp, Slate700, RoundedCornerShape(14.dp))
                    .padding(vertical = 10.dp, horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Przyciski odejmowania czasu (-5 min)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = {
                            val next = (minutes - 5).coerceAtLeast(1)
                            onMinutesChange(next)
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Slate800)
                    ) {
                        Text("-5", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    IconButton(
                        onClick = {
                            val next = (minutes - 1).coerceAtLeast(1)
                            onMinutesChange(next)
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Slate800)
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "-1 min", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }

                // Środek - cyfry stopera (LCD Monospace)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable { isManualEdit = !isManualEdit }
                ) {
                    if (isManualEdit) {
                        OutlinedTextField(
                            value = manualText,
                            onValueChange = {
                                manualText = it
                                it.toIntOrNull()?.let { v -> onMinutesChange(v.coerceIn(1, 999)) }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.width(90.dp),
                            textStyle = TextStyle(
                                color = Emerald400,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Emerald400,
                                unfocusedBorderColor = Emerald600
                            )
                        )
                    } else {
                        Text(
                            text = formattedTime,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Black,
                            color = Emerald400,
                            letterSpacing = 2.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = if (hours > 0) "${hours} godz. ${remainingMins} min" else "${minutes} minut",
                            fontSize = 11.sp,
                            color = Slate400,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Przyciski dodawania czasu (+1 min, +5 min)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = {
                            val next = (minutes + 1).coerceAtMost(720)
                            onMinutesChange(next)
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Slate800)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "+1 min", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                    IconButton(
                        onClick = {
                            val next = (minutes + 5).coerceAtMost(720)
                            onMinutesChange(next)
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Emerald600)
                    ) {
                        Text("+5", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Płynny suwak czasu (Slider)
            Slider(
                value = minutes.toFloat().coerceIn(1f, 180f),
                onValueChange = { onMinutesChange(it.toInt().coerceAtLeast(1)) },
                valueRange = 1f..180f,
                steps = 35, // skoki co 5 minut
                colors = SliderDefaults.colors(
                    thumbColor = Emerald400,
                    activeTrackColor = Emerald500,
                    inactiveTrackColor = Slate700
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
            )

            // Szybkie presety stopera
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf(15, 20, 30, 45, 60, 90).forEach { preset ->
                    val isSelected = minutes == preset
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onMinutesChange(preset) },
                        color = if (isSelected) Emerald600 else Slate800,
                        border = BorderStroke(1.dp, if (isSelected) Emerald400 else Slate700)
                    ) {
                        Text(
                            text = "${preset}m",
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) Color.White else Slate300,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ServingsStepperCard(
    servingsText: String,
    onServingsChange: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Slate50),
        border = BorderStroke(1.dp, Slate200)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.People, contentDescription = null, tint = Emerald600, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text("Liczba porcji bazy", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Slate900)
                    Text("Wielkość przygotowywanej bazy", fontSize = 11.sp, color = Slate500)
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        val cur = servingsText.toIntOrNull() ?: 2
                        if (cur > 1) onServingsChange((cur - 1).toString())
                    },
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Slate200)
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = "Mniej", tint = Slate800, modifier = Modifier.size(16.dp))
                }

                Text(
                    text = servingsText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Slate900,
                    modifier = Modifier.width(28.dp),
                    textAlign = TextAlign.Center
                )

                IconButton(
                    onClick = {
                        val cur = servingsText.toIntOrNull() ?: 2
                        onServingsChange((cur + 1).toString())
                    },
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Emerald600)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Więcej", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun CategoryCheckboxRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 4.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = CheckboxDefaults.colors(
                checkedColor = Emerald600,
                checkmarkColor = Color.White
            ),
            modifier = Modifier.size(32.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (checked) FontWeight.Bold else FontWeight.Normal,
            color = if (checked) Emerald900 else Slate700
        )
    }
}

private fun saveRecipeBitmap(context: Context, bitmap: Bitmap, prefix: String): String? {
    return try {
        val dir = File(context.filesDir, "recipe_photos").apply { if (!exists()) mkdirs() }
        val file = File(dir, "recipe_${prefix}_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
        }
        file.absolutePath
    } catch (e: Exception) {
        null
    }
}

private fun saveRecipeUri(context: Context, uri: Uri, prefix: String): String? {
    return try {
        val dir = File(context.filesDir, "recipe_photos").apply { if (!exists()) mkdirs() }
        val file = File(dir, "recipe_${prefix}_${System.currentTimeMillis()}.jpg")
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
