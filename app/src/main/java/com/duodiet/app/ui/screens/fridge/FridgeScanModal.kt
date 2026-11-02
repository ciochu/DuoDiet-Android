package com.duodiet.app.ui.screens.fridge

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duodiet.app.data.model.DetectFridgeRequest
import com.duodiet.app.data.model.ImagePayload
import com.duodiet.app.data.remote.ApiClient
import com.duodiet.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FridgeScanModal(
    onDismiss: () -> Unit,
    onAddProductsToPantry: (List<String>) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isAnalyzing by remember { mutableStateOf(false) }
    var detectedItems by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedItems by remember { mutableStateOf<Set<String>>(emptySet()) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    fun processBitmap(bitmap: Bitmap) {
        selectedBitmap = bitmap
        isAnalyzing = true
        statusMessage = "Gemini AI analizuje zdjęcie lodówki..."

        coroutineScope.launch {
            try {
                val base64 = withContext(Dispatchers.IO) {
                    val stream = ByteArrayOutputStream()
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
                    Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
                }

                val response = ApiClient.service.detectFridge(
                    DetectFridgeRequest(
                        image = ImagePayload(mimeType = "image/jpeg", data = base64)
                    )
                )

                val items = response.allIngredients
                if (items.isNotEmpty()) {
                    detectedItems = items
                    selectedItems = items.toSet()
                    statusMessage = "Rozpoznano ${items.size} produktów ze zdjęcia!"
                } else {
                    statusMessage = "Nie udało się rozpoznać produktów. Spróbuj innego zdjęcia."
                }
            } catch (e: Exception) {
                statusMessage = "Błąd analizy: ${e.localizedMessage ?: "Problem z połączeniem"}"
            } finally {
                isAnalyzing = false
            }
        }
    }

    // Aparat (Camera thumbnail)
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            processBitmap(bitmap)
        }
    }

    // Bezpieczne uruchamianie aparatu z obsługą wyjątków
    val safeLaunchCamera: () -> Unit = {
        try {
            takePictureLauncher.launch(null)
        } catch (e: Exception) {
            statusMessage = "Nie udało się otworzyć aparatu: ${e.localizedMessage ?: "Błąd"}"
            Toast.makeText(context, "Problem z aparatem: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }

    // Obsługa uprawnień aparatu w czasie rzeczywistym
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            safeLaunchCamera()
        } else {
            statusMessage = "Aplikacja potrzebuje uprawnień do aparatu, aby zrobić zdjęcie lodówki."
            Toast.makeText(context, "Zezwól aplikacji DuoDiet na dostęp do aparatu w Ustawieniach.", Toast.LENGTH_LONG).show()
        }
    }

    // Galeria (Gallery content picker)
    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            BitmapFactory.decodeStream(stream)
                        }
                    } catch (e: Exception) {
                        null
                    }
                }
                if (bmp != null) {
                    processBitmap(bmp)
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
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
                            .clip(RoundedCornerShape(10.dp))
                            .background(Emerald50),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = Emerald600, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Skanuj Lodówkę AI", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Slate900)
                        Text("Rozpoznaj produkty ze zdjęcia", fontSize = 12.sp, color = Slate500)
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Zamknij", tint = Slate500)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Przyciski akcji: Aparat / Galeria / Demo
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val hasPermission = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasPermission) {
                            safeLaunchCamera()
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                ) {
                    Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Aparat", fontSize = 13.sp)
                }

                OutlinedButton(
                    onClick = { pickImageLauncher.launch("image/*") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Galeria", fontSize = 13.sp)
                }

                FilledTonalButton(
                    onClick = {
                        // Szybki test demo bez konieczności robienia zdjęcia
                        val sampleBmp = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
                        processBitmap(sampleBmp)
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Test", fontSize = 13.sp)
                }
            }

            // Podgląd zdjęcia
            if (selectedBitmap != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, Slate200, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = selectedBitmap!!.asImageBitmap(),
                        contentDescription = "Zrobione zdjęcie",
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Status analizy
            if (isAnalyzing) {
                Spacer(modifier = Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Emerald600)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Gemini AI analizuje zdjęcie...", fontSize = 14.sp, color = Slate700)
                }
            } else if (statusMessage != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = statusMessage!!,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (detectedItems.isNotEmpty()) Emerald700 else Slate600
                )
            }

            // Lista wykrytych składników z checkboxami
            if (detectedItems.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Zaznacz produkty do dodania do lodówki:",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Slate800,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 220.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(detectedItems) { item ->
                        val isChecked = selectedItems.contains(item)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isChecked) Emerald50 else Slate50)
                                .clickable {
                                    selectedItems = if (isChecked) {
                                        selectedItems - item
                                    } else {
                                        selectedItems + item
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    selectedItems = if (checked) selectedItems + item else selectedItems - item
                                },
                                colors = CheckboxDefaults.colors(checkedColor = Emerald600)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = item,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = Slate900
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        val toAdd = selectedItems.toList()
                        if (toAdd.isNotEmpty()) {
                            onAddProductsToPantry(toAdd)
                            Toast.makeText(context, "Dodano ${toAdd.size} produktów do lodówki!", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                    enabled = selectedItems.isNotEmpty()
                ) {
                    Icon(Icons.Filled.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Dodaj zaznaczone (${selectedItems.size}) do bazy", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
