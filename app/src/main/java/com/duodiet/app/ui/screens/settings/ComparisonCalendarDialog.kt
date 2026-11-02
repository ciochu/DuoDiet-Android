package com.duodiet.app.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.duodiet.app.data.model.BodyMeasurement
import com.duodiet.app.ui.theme.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun ComparisonCalendarDialog(
    measurements: List<BodyMeasurement>,
    initialBeforeDate: String,
    initialAfterDate: String,
    initialFocusTarget: String = "before", // "before" or "after"
    onDismiss: () -> Unit,
    onConfirmDates: (String, String) -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
    val monthTitleFormat = remember { SimpleDateFormat("LLLL yyyy", Locale("pl", "PL")) }

    // Dostępne wpisy zmapowane wg daty (RRRR-MM-DD)
    val measurementsByDate = remember(measurements) {
        measurements.associateBy { it.date }
    }
    val sortedDates = remember(measurements) {
        measurements.map { it.date }.sorted()
    }

    var selectedBeforeDate by remember {
        mutableStateOf(if (initialBeforeDate.isNotBlank()) initialBeforeDate else sortedDates.firstOrNull() ?: "")
    }
    var selectedAfterDate by remember {
        mutableStateOf(if (initialAfterDate.isNotBlank()) initialAfterDate else sortedDates.lastOrNull() ?: "")
    }

    // Wybór celu kliknięcia: true = wybieramy PRZED, false = wybieramy PO
    var isSelectingBefore by remember {
        mutableStateOf(initialFocusTarget == "before")
    }

    // Miesiąc w kalendarzu (początkowo miesiąc daty początkowej lub końcowej)
    val displayCalendar = remember {
        Calendar.getInstance().apply {
            val dateToUse = if (initialFocusTarget == "before" && initialBeforeDate.isNotBlank()) {
                try { dateFormat.parse(initialBeforeDate) } catch (e: Exception) { null }
            } else if (initialAfterDate.isNotBlank()) {
                try { dateFormat.parse(initialAfterDate) } catch (e: Exception) { null }
            } else null

            if (dateToUse != null) {
                time = dateToUse
            }
            set(Calendar.DAY_OF_MONTH, 1)
        }
    }

    var currentYearMonth by remember {
        mutableStateOf(displayCalendar.time)
    }

    fun changeMonth(delta: Int) {
        displayCalendar.time = currentYearMonth
        displayCalendar.add(Calendar.MONTH, delta)
        displayCalendar.set(Calendar.DAY_OF_MONTH, 1)
        currentYearMonth = displayCalendar.time
    }

    // Obliczenie dni w bieżącym miesiącu
    val daysInMonth = remember(currentYearMonth) {
        val cal = Calendar.getInstance().apply {
            time = currentYearMonth
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        // 1=Niedziela, 2=Poniedziałek ...
        val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        // Przeliczenie na poniedziałek = 0, niedziela = 6
        val offset = (firstDayOfWeek + 5) % 7
        val daysList = mutableListOf<String?>()
        for (i in 0 until offset) {
            daysList.add(null)
        }
        for (day in 1..maxDay) {
            cal.set(Calendar.DAY_OF_MONTH, day)
            daysList.add(dateFormat.format(cal.time))
        }
        daysList
    }

    val beforeMeas = measurementsByDate[selectedBeforeDate]
    val afterMeas = measurementsByDate[selectedAfterDate]
    val weightDiff = if (beforeMeas != null && afterMeas != null) afterMeas.weightKg - beforeMeas.weightKg else null

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.92f),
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
                                .background(Emerald50),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = Emerald600, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Kalendarz Pomiarów & Sylwetki",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Slate900
                            )
                            Text(
                                text = "Wskaż dni z historii do zestawienia",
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

                // Kafle wyboru celu (PRZED vs PO)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Kafel PRZED
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelectingBefore) Slate800 else Slate100,
                        border = BorderStroke(1.dp, if (isSelectingBefore) Emerald600 else Slate200),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { isSelectingBefore = true }
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "1. PRZED (Początek)",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelectingBefore) Emerald300 else Slate600
                                )
                                if (isSelectingBefore) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(Icons.Filled.Edit, contentDescription = null, tint = Emerald300, modifier = Modifier.size(11.dp))
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (selectedBeforeDate.isNotBlank()) selectedBeforeDate else "Wybierz datę",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelectingBefore) Color.White else Slate900
                            )
                            if (beforeMeas != null) {
                                Text(
                                    text = "${beforeMeas.weightKg} kg${if (beforeMeas.waistCm != null) " • Pas: ${beforeMeas.waistCm} cm" else ""}",
                                    fontSize = 10.sp,
                                    color = if (isSelectingBefore) Slate300 else Slate500
                                )
                            }
                        }
                    }

                    // Kafel PO
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (!isSelectingBefore) Emerald700 else Emerald50,
                        border = BorderStroke(1.dp, if (!isSelectingBefore) Emerald800 else Emerald200),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { isSelectingBefore = false }
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "2. PO (Aktualny)",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (!isSelectingBefore) Emerald100 else Emerald700
                                )
                                if (!isSelectingBefore) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(Icons.Filled.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (selectedAfterDate.isNotBlank()) selectedAfterDate else "Wybierz datę",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (!isSelectingBefore) Color.White else Emerald900
                            )
                            if (afterMeas != null) {
                                Text(
                                    text = "${afterMeas.weightKg} kg${if (afterMeas.waistCm != null) " • Pas: ${afterMeas.waistCm} cm" else ""}",
                                    fontSize = 10.sp,
                                    color = if (!isSelectingBefore) Emerald100 else Emerald700
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Podpowiedź aktualnego trybu
                Surface(
                    color = if (isSelectingBefore) Slate100 else Emerald50,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.TouchApp,
                            contentDescription = null,
                            tint = if (isSelectingBefore) Slate700 else Emerald700,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isSelectingBefore)
                                "Kliknij podświetlony dzień w kalendarzu, aby ustawić datę PRZED"
                            else
                                "Kliknij podświetlony dzień w kalendarzu, aby ustawić datę PO",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isSelectingBefore) Slate800 else Emerald900
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Kalendarz Miesięczny
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, Slate200)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        // Pasek nawigacji miesiąca
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { changeMonth(-1) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Filled.ChevronLeft, contentDescription = "Poprzedni miesiąc", tint = Slate700)
                            }

                            Text(
                                text = monthTitleFormat.format(currentYearMonth).replaceFirstChar { it.uppercase() },
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = Slate900
                            )

                            IconButton(onClick = { changeMonth(1) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Filled.ChevronRight, contentDescription = "Następny miesiąc", tint = Slate700)
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Nagłówek dni tygodnia (Pn ... Nd)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            listOf("Pn", "Wt", "Śr", "Cz", "Pt", "So", "Nd").forEach { dayName ->
                                Text(
                                    text = dayName,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Slate500,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Siatka dni miesiąca (wiersze po 7 dni)
                        val weeks = remember(daysInMonth) {
                            daysInMonth.chunked(7)
                        }

                        weeks.forEach { week ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceAround
                            ) {
                                week.forEach { dateStr ->
                                    if (dateStr == null) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    } else {
                                        val dayNumber = dateStr.takeLast(2).toIntOrNull()?.toString() ?: ""
                                        val meas = measurementsByDate[dateStr]
                                        val hasEntry = meas != null
                                        val isBefore = dateStr == selectedBeforeDate
                                        val isAfter = dateStr == selectedAfterDate

                                        val cellColor = when {
                                            isBefore -> Slate800
                                            isAfter -> Emerald600
                                            hasEntry -> Emerald50
                                            else -> Color.Transparent
                                        }

                                        val textColor = when {
                                            isBefore || isAfter -> Color.White
                                            hasEntry -> Emerald800
                                            else -> Slate400
                                        }

                                        val border = when {
                                            isBefore -> BorderStroke(1.5.dp, Emerald300)
                                            isAfter -> BorderStroke(1.5.dp, Emerald800)
                                            hasEntry -> BorderStroke(1.dp, Emerald300)
                                            else -> null
                                        }

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(38.dp)
                                                .padding(2.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(cellColor)
                                                .then(if (border != null) Modifier.border(border, RoundedCornerShape(8.dp)) else Modifier)
                                                .clickable(enabled = hasEntry) {
                                                    if (hasEntry) {
                                                        if (isSelectingBefore) {
                                                            selectedBeforeDate = dateStr
                                                            // Po wybraniu daty przed, przełącz na wybór daty po
                                                            isSelectingBefore = false
                                                        } else {
                                                            selectedAfterDate = dateStr
                                                        }
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = dayNumber,
                                                    fontSize = 11.sp,
                                                    fontWeight = if (hasEntry) FontWeight.Bold else FontWeight.Normal,
                                                    color = textColor
                                                )
                                                if (isBefore) {
                                                    Text("PRZED", fontSize = 7.sp, fontWeight = FontWeight.Bold, color = Emerald300)
                                                } else if (isAfter) {
                                                    Text("PO", fontSize = 7.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                                } else if (hasEntry) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(4.dp)
                                                            .clip(CircleShape)
                                                            .background(Emerald600)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                // Dopełnienie do 7 jeśli ostatni tydzień jest krótszy
                                for (k in week.size until 7) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Szybkie presety
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedBeforeDate == sortedDates.firstOrNull() && selectedAfterDate == sortedDates.lastOrNull(),
                        onClick = {
                            if (sortedDates.isNotEmpty()) {
                                selectedBeforeDate = sortedDates.first()
                                selectedAfterDate = sortedDates.last()
                            }
                        },
                        label = { Text("Początek vs Dzisiaj", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Emerald600,
                            selectedLabelColor = Color.White
                        )
                    )

                    if (sortedDates.size > 2) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                selectedBeforeDate = sortedDates[sortedDates.size - 2]
                                selectedAfterDate = sortedDates.last()
                            },
                            label = { Text("Ostatni vs Poprzedni", fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Emerald600,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Lista historycznych pomiarów z szybkimi przyciskami [Ustaw PRZED] / [Ustaw PO]
                Text(
                    text = "Dostępne wpisy z pomiarami (${measurements.size}):",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Slate700
                )
                Spacer(modifier = Modifier.height(6.dp))

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(measurements.sortedByDescending { it.date }) { meas ->
                        val isB = meas.date == selectedBeforeDate
                        val isA = meas.date == selectedAfterDate
                        val hasPhotos = meas.photoFront != null || meas.photoSide != null || meas.photoBack != null

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = when {
                                isB -> Slate100
                                isA -> Emerald50
                                else -> MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isB -> Slate800
                                    isA -> Emerald600
                                    else -> Slate200
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(if (hasPhotos) Teal50 else Slate100),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (hasPhotos) Icons.Filled.PhotoCamera else Icons.Filled.Speed,
                                            contentDescription = null,
                                            tint = if (hasPhotos) Teal600 else Slate600,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(meas.date, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Slate900)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("• ${meas.weightKg} kg", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = Emerald700)
                                        }
                                        val subDetails = mutableListOf<String>()
                                        if (meas.waistCm != null) subDetails.add("Pas: ${meas.waistCm}cm")
                                        if (meas.bodyFatPercent != null) subDetails.add("Tłuszcz: ${meas.bodyFatPercent}%")
                                        if (hasPhotos) subDetails.add("Zdjęcia sylwetki ✓")

                                        val cleanMeasProfile = meas.profileName.replace(Regex("""\s*\((?:Rodzic(?:\s*/\s*Główny)?|Główny|Partner|Partnerka|Dziecko).*?\)""", RegexOption.IGNORE_CASE), "").trim()
                                        Text(
                                            text = subDetails.joinToString(" • ").ifEmpty { cleanMeasProfile },
                                            fontSize = 10.sp,
                                            color = Slate500
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = { selectedBeforeDate = meas.date },
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = if (isB) Slate800 else Color.Transparent,
                                            contentColor = if (isB) Color.White else Slate700
                                        ),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.height(28.dp)
                                    ) {
                                        Text("PRZED", fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    }

                                    Button(
                                        onClick = { selectedAfterDate = meas.date },
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isA) Emerald700 else Emerald600,
                                            contentColor = Color.White
                                        ),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.height(28.dp)
                                    ) {
                                        Text("PO", fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Podsumowanie i przyciski zatwierdzenia
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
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
                            if (selectedBeforeDate.isNotBlank() && selectedAfterDate.isNotBlank()) {
                                onConfirmDates(selectedBeforeDate, selectedAfterDate)
                                onDismiss()
                            }
                        },
                        enabled = selectedBeforeDate.isNotBlank() && selectedAfterDate.isNotBlank(),
                        modifier = Modifier.weight(1.5f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Zastosuj porównanie", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
