package com.duodiet.app.ui.screens.shopping

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.duodiet.app.data.model.FamilyShoppingNotification
import com.duodiet.app.data.model.ShoppingItem
import com.duodiet.app.data.repository.OffProductRef
import com.duodiet.app.data.repository.OpenFoodFactsSuggestRepository
import com.duodiet.app.ui.theme.*
import com.duodiet.app.util.ShoppingNotificationHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ShoppingListScreen(
    items: List<ShoppingItem>,
    onToggleItem: (String, Boolean, String?, String?) -> Unit,
    onAddItem: (ShoppingItem) -> Unit,
    onClearCompleted: () -> Unit,
    incomingNotification: FamilyShoppingNotification? = null,
    currentUserName: String = "Przemek",
    currentUserId: String = "",
    partnerName: String = "Dorota",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val offRepo = remember { OpenFoodFactsSuggestRepository.get(context) }

    var newItemName by remember { mutableStateOf("") }
    var suggestions by remember { mutableStateOf<List<OffProductRef>>(emptyList()) }
    var isSearchingRemote by remember { mutableStateOf(false) }
    var loadingDetailsCode by remember { mutableStateOf<String?>(null) }
    var suppressSuggestions by remember { mutableStateOf(false) }

    val checkedCount = items.count { it.checked }
    // Do kupienia na górze, kupione na dole
    val sortedItems = remember(items) { items.sortedBy { it.checked } }

    // Baner z ostatnim powiadomieniem od partnera (wykrywanie odbywa się na poziomie aplikacji)
    var activeToast by remember { mutableStateOf<FamilyShoppingNotification?>(null) }
    LaunchedEffect(incomingNotification) {
        if (incomingNotification != null) activeToast = incomingNotification
    }
    LaunchedEffect(activeToast) {
        if (activeToast != null) {
            delay(6000)
            activeToast = null
        }
    }

    // Indeks nazw produktów OFF w pamięci urządzenia (odświeżany co 14 dni)
    LaunchedEffect(Unit) { offRepo.seedIfStale() }

    // Podpowiedzi: natychmiast z pamięci urządzenia, a po chwili uzupełnione z API
    LaunchedEffect(newItemName, suppressSuggestions) {
        val query = newItemName.trim()
        if (suppressSuggestions || query.length < 2) {
            suggestions = emptyList()
            isSearchingRemote = false
            return@LaunchedEffect
        }
        val local = offRepo.localSuggestions(query)
        suggestions = local
        if (local.size >= 6 || query.length < 3) return@LaunchedEffect
        delay(500)
        isSearchingRemote = true
        try {
            val remote = offRepo.remoteSearch(query)
            if (remote.isNotEmpty()) suggestions = offRepo.localSuggestions(query)
        } finally {
            isSearchingRemote = false
        }
    }

    fun addPlain() {
        val name = newItemName.trim()
        if (name.isNotBlank()) {
            onAddItem(ShoppingItem(name = name, amount = 1.0, unit = "szt"))
            newItemName = ""
            suggestions = emptyList()
        }
    }

    fun addFromSuggestion(ref: OffProductRef) {
        suppressSuggestions = true
        loadingDetailsCode = ref.code
        scope.launch {
            val details = offRepo.fetchDetails(ref.code)
            onAddItem(
                ShoppingItem(
                    name = details?.name ?: ref.name,
                    amount = 1.0,
                    unit = "szt",
                    category = details?.category ?: "other",
                    barcode = ref.code,
                    brand = details?.brand,
                    imageUrl = details?.imageUrl,
                    kcalPer100g = details?.kcalPer100g,
                    proteinPer100g = details?.proteinPer100g,
                    fatPer100g = details?.fatPer100g,
                    carbsPer100g = details?.carbsPer100g
                )
            )
            loadingDetailsCode = null
            newItemName = ""
            suggestions = emptyList()
            suppressSuggestions = false
        }
    }

    // Podgląd powiadomienia (lokalnie, bez zmiany danych na liście)
    fun previewNotification() {
        val target = items.find { !it.checked } ?: items.firstOrNull()
        val notif = FamilyShoppingNotification(
            id = "preview_${System.currentTimeMillis()}",
            itemId = target?.id ?: "item_demo",
            itemName = target?.name ?: "Pomidory krojone bio",
            amount = target?.amount ?: 400.0,
            unit = target?.unit ?: "g",
            checkedBy = partnerName,
            timeFormatted = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        )
        activeToast = notif
        ShoppingNotificationHelper.showFamilyNotification(context, listOf(notif))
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
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Lista Zakupów",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Slate900
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = Emerald50,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    "Na żywo 🟢",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Emerald700,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "$checkedCount z ${items.size} kupione • Synchronizacja z $partnerName",
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate500
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { previewNotification() },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                Icons.Filled.NotificationsActive,
                                contentDescription = "Podgląd powiadomienia",
                                tint = Emerald600,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        if (checkedCount > 0) {
                            TextButton(
                                onClick = onClearCompleted,
                                colors = ButtonDefaults.textButtonColors(contentColor = Slate500)
                            ) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Wyczyść", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            // Baner powiadomienia o zmianie partnera
            AnimatedVisibility(
                visible = activeToast != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                val toast = activeToast
                Surface(
                    color = Color(0xFFF0FDF4),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFF86EFAC)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Text(if (toast?.isAdded == true) "📝" else "🛒", fontSize = 22.sp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    if (toast?.isAdded == true) "${toast.checkedBy} dopisał(a) do listy:"
                                    else "${toast?.checkedBy} kupił(a) właśnie w sklepie:",
                                    fontSize = 11.sp,
                                    color = Color(0xFF166534),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "${toast?.itemName} (${toast?.amount?.toInt()} ${toast?.unit})",
                                    fontSize = 13.sp,
                                    color = Color(0xFF14532D),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        IconButton(
                            onClick = { activeToast = null },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Zamknij",
                                tint = Color(0xFF166534),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Szybkie dodawanie z podpowiedziami Open Food Facts
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newItemName,
                            onValueChange = { newItemName = it },
                            placeholder = { Text("Dodaj produkt do listy...", fontSize = 14.sp) },
                            singleLine = true,
                            trailingIcon = {
                                if (isSearchingRemote || loadingDetailsCode != null) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Emerald600)
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Emerald600,
                                unfocusedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier.weight(1f)
                        )

                        Spacer(modifier = Modifier.width(6.dp))

                        IconButton(
                            onClick = { addPlain() },
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = Emerald600)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Dodaj", tint = Color.White)
                        }
                    }

                    AnimatedVisibility(visible = suggestions.isNotEmpty()) {
                        Column(modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp)) {
                            HorizontalDivider(color = Slate100)
                            Text(
                                "Podpowiedzi z Open Food Facts",
                                fontSize = 10.sp,
                                color = Slate400,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(start = 8.dp, top = 6.dp, bottom = 2.dp)
                            )
                            suggestions.forEach { ref ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(enabled = loadingDetailsCode == null) { addFromSuggestion(ref) }
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.Search, contentDescription = null, tint = Slate400, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        ref.name,
                                        fontSize = 14.sp,
                                        color = Slate800,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (loadingDetailsCode == ref.code) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Emerald600)
                                    } else {
                                        Icon(Icons.Filled.AddCircleOutline, contentDescription = "Dodaj", tint = Emerald600, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (items.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.ShoppingCart,
                            contentDescription = null,
                            modifier = Modifier.size(56.dp),
                            tint = Slate300
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Lista zakupów jest pusta",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Slate700
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Wszystkie produkty są zsynchronizowane w chmurze z $partnerName",
                            fontSize = 12.sp,
                            color = Slate400
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(sortedItems, key = { it.id }) { item ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (item.checked) Slate100 else MaterialTheme.colorScheme.surface
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = if (item.checked) 0.dp else 1.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Checkbox(
                                        checked = item.checked,
                                        onCheckedChange = { isChecked ->
                                            onToggleItem(item.id, isChecked, currentUserName, currentUserId)
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = Emerald600)
                                    )
                                    if (!item.imageUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = item.imageUrl,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = item.name,
                                            fontSize = 15.sp,
                                            fontWeight = if (item.checked) FontWeight.Normal else FontWeight.SemiBold,
                                            color = if (item.checked) Slate400 else Slate800,
                                            textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None
                                        )

                                        val details = listOfNotNull(
                                            item.brand?.takeIf { it.isNotBlank() },
                                            item.kcalPer100g?.let { "${it.toInt()} kcal/100g" }
                                        )
                                        if (details.isNotEmpty() && !item.checked) {
                                            Text(
                                                text = details.joinToString(" • "),
                                                fontSize = 11.sp,
                                                color = Slate500
                                            )
                                        }

                                        if (item.checked && !item.checkedBy.isNullOrBlank()) {
                                            Text(
                                                text = "✓ Kupił(a): ${item.checkedBy}${if (!item.checkedAt.isNullOrBlank()) " (${item.checkedAt.takeLast(8)})" else ""}",
                                                fontSize = 11.sp,
                                                color = Emerald700,
                                                fontWeight = FontWeight.Medium
                                            )
                                        } else if (!item.checked && !item.addedBy.isNullOrBlank() &&
                                            item.addedById != currentUserId &&
                                            !item.addedBy.equals(currentUserName, ignoreCase = true)
                                        ) {
                                            Text(
                                                text = "Dodał(a): ${item.addedBy}",
                                                fontSize = 11.sp,
                                                color = Slate400
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = "${item.amount.toInt()} ${item.unit}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (item.checked) Slate400 else Slate600
                                )
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(40.dp)) }
                }
            }
        }
    }
}
