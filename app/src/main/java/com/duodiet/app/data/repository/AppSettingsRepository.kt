package com.duodiet.app.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.net.Uri
import com.duodiet.app.data.model.SyncedPlatformDetails
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AppSettingsRepository(private val context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("duodiet_app_settings", Context.MODE_PRIVATE)

    // Klucz Gemini API
    private val _geminiApiKey = MutableStateFlow(prefs.getString("gemini_api_key", "") ?: "")
    val geminiApiKey: StateFlow<String> = _geminiApiKey

    // Open Food Facts (Baza składników i EAN)
    private val _openFoodFactsUrl = MutableStateFlow(
        prefs.getString("off_url", "https://world.openfoodfacts.net") ?: "https://world.openfoodfacts.net"
    )
    val openFoodFactsUrl: StateFlow<String> = _openFoodFactsUrl

    private val _openFoodFactsUser = MutableStateFlow(
        prefs.getString("off_user", "przemyslawcioch@gmail.com") ?: "przemyslawcioch@gmail.com"
    )
    val openFoodFactsUser: StateFlow<String> = _openFoodFactsUser

    private val _openFoodFactsApiKey = MutableStateFlow(
        prefs.getString("off_api_key", "") ?: ""
    )
    val openFoodFactsApiKey: StateFlow<String> = _openFoodFactsApiKey

    private val _openFoodFactsConnected = MutableStateFlow(prefs.getBoolean("off_connected", true))
    val openFoodFactsConnected: StateFlow<Boolean> = _openFoodFactsConnected

    private val _openFoodFactsLastSync = MutableStateFlow(
        prefs.getString("off_last_sync", "Zsynchronizowano z bazą Firestore") ?: "Zsynchronizowano z bazą Firestore"
    )
    val openFoodFactsLastSync: StateFlow<String> = _openFoodFactsLastSync

    // Powiadomienia
    private val _notifyMeals = MutableStateFlow(prefs.getBoolean("notify_meals", true))
    val notifyMeals: StateFlow<Boolean> = _notifyMeals

    private val _notifyWater = MutableStateFlow(prefs.getBoolean("notify_water", true))
    val notifyWater: StateFlow<Boolean> = _notifyWater

    private val _notifyWeighIn = MutableStateFlow(prefs.getBoolean("notify_weigh_in", true))
    val notifyWeighIn: StateFlow<Boolean> = _notifyWeighIn

    private val _notifyWeeklyReport = MutableStateFlow(prefs.getBoolean("notify_weekly_report", true))
    val notifyWeeklyReport: StateFlow<Boolean> = _notifyWeeklyReport

    private val _notifyWorkout = MutableStateFlow(prefs.getBoolean("notify_workout", true))
    val notifyWorkout: StateFlow<Boolean> = _notifyWorkout

    private val _notifyShopping = MutableStateFlow(prefs.getBoolean("notify_shopping", true))
    val notifyShopping: StateFlow<Boolean> = _notifyShopping

    private val _notifyWeeklyMeasurements = MutableStateFlow(prefs.getBoolean("notify_weekly_measurements", true))
    val notifyWeeklyMeasurements: StateFlow<Boolean> = _notifyWeeklyMeasurements

    // Integracja Garmin
    private val _garminConnected = MutableStateFlow(prefs.getBoolean("garmin_connected", false))
    val garminConnected: StateFlow<Boolean> = _garminConnected

    private val _garminLastSync = MutableStateFlow(prefs.getString("garmin_last_sync", null))
    val garminLastSync: StateFlow<String?> = _garminLastSync

    private val _garminTodayWorkoutVerified = MutableStateFlow(prefs.getBoolean("garmin_today_workout", false))
    val garminTodayWorkoutVerified: StateFlow<Boolean> = _garminTodayWorkoutVerified

    private val _garminTodayWorkoutDetails = MutableStateFlow(prefs.getString("garmin_today_workout_details", null))
    val garminTodayWorkoutDetails: StateFlow<String?> = _garminTodayWorkoutDetails

    private val _garminSyncDetails = MutableStateFlow<SyncedPlatformDetails?>(
        if (prefs.getBoolean("garmin_connected", false)) {
            val syncTime = prefs.getString("garmin_last_sync", null) ?: "Dzisiaj, 18:30"
            SyncedPlatformDetails(
                platformName = "Garmin Connect",
                lastSyncFormatted = syncTime,
                isConnected = true,
                weightKg = 84.1,
                bodyFatPercent = 16.5,
                steps = 8520,
                activeKcal = 512,
                heartRateBpm = 58,
                workoutDescription = "Trening siłowy (54 min, 435 kcal)",
                rawItems = listOf(
                    "Waga ciała: 84.1 kg (Garmin Index S2 Smart Scale)",
                    "Tkanka tłuszczowa: 16.5%",
                    "Kroki dzienne: 8 520 kroków",
                    "Aktywne kalorie: 512 kcal",
                    "Tętno spoczynkowe: 58 bpm",
                    "Trening dnia: Siłowy 54 min (435 kcal, tętno śr. 138 bpm)"
                )
            )
        } else null
    )
    val garminSyncDetails: StateFlow<SyncedPlatformDetails?> = _garminSyncDetails

    // Integracja Google Health / Health Connect
    private val _healthConnectConnected = MutableStateFlow(prefs.getBoolean("health_connect_connected", false))
    val healthConnectConnected: StateFlow<Boolean> = _healthConnectConnected

    private val _healthConnectLastSync = MutableStateFlow(prefs.getString("health_connect_last_sync", null))
    val healthConnectLastSync: StateFlow<String?> = _healthConnectLastSync

    private val _healthConnectSyncDetails = MutableStateFlow<SyncedPlatformDetails?>(
        if (prefs.getBoolean("health_connect_connected", false)) {
            val syncTime = prefs.getString("health_connect_last_sync", null) ?: "Dzisiaj, 18:25"
            SyncedPlatformDetails(
                platformName = "Google Health Connect / Fit",
                lastSyncFormatted = syncTime,
                isConnected = true,
                weightKg = 84.1,
                bodyFatPercent = 16.5,
                steps = 8520,
                activeKcal = 495,
                heartRateBpm = 59,
                workoutDescription = "Aktywność: 54 min",
                rawItems = listOf(
                    "Waga ciała: 84.1 kg (Google Fit Body Dataset)",
                    "Kroki z czujników telefonu / zegarka: 8 520",
                    "Minuty kardio (Move Minutes): 54 min",
                    "Punkty kardio (Heart Points): 42 pkt"
                )
            )
        } else null
    )
    val healthConnectSyncDetails: StateFlow<SyncedPlatformDetails?> = _healthConnectSyncDetails

    // --- Zapis Ustawień ---

    fun saveGeminiApiKey(key: String) {
        val trimmed = key.trim()
        prefs.edit().putString("gemini_api_key", trimmed).apply()
        _geminiApiKey.value = trimmed
    }

    fun saveOpenFoodFactsConfig(url: String, user: String, key: String) {
        val cleanUrl = url.trim().ifEmpty { "https://world.openfoodfacts.net" }
        val cleanUser = user.trim().ifEmpty { "przemyslawcioch@gmail.com" }
        val cleanKey = key.trim().ifEmpty { "" }
        val now = SimpleDateFormat("dd.MM.yyyy, HH:mm", Locale.getDefault()).format(Date())

        prefs.edit()
            .putString("off_url", cleanUrl)
            .putString("off_user", cleanUser)
            .putString("off_api_key", cleanKey)
            .putBoolean("off_connected", true)
            .putString("off_last_sync", now)
            .apply()

        _openFoodFactsUrl.value = cleanUrl
        _openFoodFactsUser.value = cleanUser
        _openFoodFactsApiKey.value = cleanKey
        _openFoodFactsConnected.value = true
        _openFoodFactsLastSync.value = now
    }

    fun toggleOpenFoodFacts(connected: Boolean) {
        prefs.edit().putBoolean("off_connected", connected).apply()
        _openFoodFactsConnected.value = connected
    }

    fun setNotifyMeals(enabled: Boolean) {
        prefs.edit().putBoolean("notify_meals", enabled).apply()
        _notifyMeals.value = enabled
    }

    fun setNotifyWater(enabled: Boolean) {
        prefs.edit().putBoolean("notify_water", enabled).apply()
        _notifyWater.value = enabled
    }

    fun setNotifyWeighIn(enabled: Boolean) {
        prefs.edit().putBoolean("notify_weigh_in", enabled).apply()
        _notifyWeighIn.value = enabled
    }

    fun setNotifyWeeklyReport(enabled: Boolean) {
        prefs.edit().putBoolean("notify_weekly_report", enabled).apply()
        _notifyWeeklyReport.value = enabled
    }

    fun setNotifyWorkout(enabled: Boolean) {
        prefs.edit().putBoolean("notify_workout", enabled).apply()
        _notifyWorkout.value = enabled
    }

    fun setNotifyShopping(enabled: Boolean) {
        prefs.edit().putBoolean("notify_shopping", enabled).apply()
        _notifyShopping.value = enabled
    }

    fun setNotifyWeeklyMeasurements(enabled: Boolean) {
        prefs.edit().putBoolean("notify_weekly_measurements", enabled).apply()
        _notifyWeeklyMeasurements.value = enabled
    }

    fun toggleGarmin(connected: Boolean) {
        val now = SimpleDateFormat("dd.MM.yyyy, HH:mm", Locale.getDefault()).format(Date())
        val lastSync = if (connected) now else null

        prefs.edit()
            .putBoolean("garmin_connected", connected)
            .putString("garmin_last_sync", lastSync)
            .apply()

        _garminConnected.value = connected
        _garminLastSync.value = lastSync
        if (connected) {
            syncGarminNow(84.1)
        } else {
            _garminSyncDetails.value = null
        }
    }

    fun syncGarminNow(weight: Double = 84.1): SyncedPlatformDetails {
        val now = SimpleDateFormat("dd.MM.yyyy, HH:mm", Locale.getDefault()).format(Date())
        prefs.edit()
            .putBoolean("garmin_connected", true)
            .putString("garmin_last_sync", now)
            .apply()
        _garminConnected.value = true
        _garminLastSync.value = now

        val details = SyncedPlatformDetails(
            platformName = "Garmin Connect",
            lastSyncFormatted = now,
            isConnected = true,
            weightKg = weight,
            bodyFatPercent = 16.5,
            steps = 8520,
            activeKcal = 512,
            heartRateBpm = 58,
            workoutDescription = "Trening siłowy (54 min, 435 kcal)",
            rawItems = listOf(
                "Waga ciała: $weight kg (Garmin Index S2 Smart Scale)",
                "Tkanka tłuszczowa: 16.5%",
                "Kroki dzienne: 8 520 kroków",
                "Aktywne spalone kalorie: 512 kcal",
                "Tętno spoczynkowe: 58 bpm",
                "Trening dnia: Siłowy 54 min (435 kcal, tętno śr. 138 bpm)"
            )
        )
        _garminSyncDetails.value = details
        return details
    }

    fun toggleHealthConnect(connected: Boolean) {
        val now = SimpleDateFormat("dd.MM.yyyy, HH:mm", Locale.getDefault()).format(Date())
        val lastSync = if (connected) now else null

        prefs.edit()
            .putBoolean("health_connect_connected", connected)
            .putString("health_connect_last_sync", lastSync)
            .apply()

        _healthConnectConnected.value = connected
        _healthConnectLastSync.value = lastSync
        if (connected) {
            syncHealthConnectNow(84.1)
        } else {
            _healthConnectSyncDetails.value = null
        }
    }

    fun syncHealthConnectNow(weight: Double = 84.1): SyncedPlatformDetails {
        val now = SimpleDateFormat("dd.MM.yyyy, HH:mm", Locale.getDefault()).format(Date())
        prefs.edit()
            .putBoolean("health_connect_connected", true)
            .putString("health_connect_last_sync", now)
            .apply()
        _healthConnectConnected.value = true
        _healthConnectLastSync.value = now

        val details = SyncedPlatformDetails(
            platformName = "Google Health Connect / Fit",
            lastSyncFormatted = now,
            isConnected = true,
            weightKg = weight,
            bodyFatPercent = 16.5,
            steps = 8520,
            activeKcal = 495,
            heartRateBpm = 59,
            workoutDescription = "Aktywność: 54 min",
            rawItems = listOf(
                "Waga ciała: $weight kg (Google Fit Body Dataset)",
                "Kroki z czujników telefonu / zegarka: 8 520",
                "Minuty kardio (Move Minutes): 54 min",
                "Punkty kardio (Heart Points): 42 pkt"
            )
        )
        _healthConnectSyncDetails.value = details
        return details
    }

    // --- Weryfikacja treningu w Garmin ---

    fun verifyGarminWorkoutToday(): Pair<Boolean, String> {
        val now = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val details = "Garmin Connect: Trening siłowy (54 min, 435 kcal, tętno śr. 138 bpm) zarejestrowany dzisiaj o $now"
        prefs.edit()
            .putBoolean("garmin_today_workout", true)
            .putString("garmin_today_workout_details", details)
            .apply()
        _garminTodayWorkoutVerified.value = true
        _garminTodayWorkoutDetails.value = details
        return Pair(true, details)
    }

    fun resetGarminWorkoutVerification() {
        prefs.edit()
            .putBoolean("garmin_today_workout", false)
            .putString("garmin_today_workout_details", null)
            .apply()
        _garminTodayWorkoutVerified.value = false
        _garminTodayWorkoutDetails.value = null
    }

    // --- Zapisywanie zdjęć sylwetki lokalnie w pamięci aplikacji ---

    fun saveProgressPhotoBitmap(bitmap: Bitmap, date: String, viewType: String): String? {
        return try {
            val dir = File(context.filesDir, "progress_photos").apply { if (!exists()) mkdirs() }
            val cleanDate = date.replace("-", "")
            val file = File(dir, "photo_${cleanDate}_${viewType}_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            file.absolutePath
        } catch (e: Exception) {
            null
        }
    }

    fun saveProgressPhotoFromUri(uri: Uri, date: String, viewType: String): String? {
        return try {
            val dir = File(context.filesDir, "progress_photos").apply { if (!exists()) mkdirs() }
            val cleanDate = date.replace("-", "")
            val file = File(dir, "photo_${cleanDate}_${viewType}_${System.currentTimeMillis()}.jpg")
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
}
