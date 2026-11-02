package com.duodiet.app.data.model

import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.PropertyName
import com.google.gson.annotations.SerializedName

data class Household(
    val id: String = "",
    val name: String = "",
    val ownerId: String = "",
    val memberIds: List<String> = emptyList(),
    val invitedEmails: List<String> = emptyList(),
    val inviteCode: String = "",
    val premiumEmails: List<String> = emptyList(),
    val adminEmails: List<String> = emptyList(),
    val planTier: String = "free"
) {
    val isPremiumPlan: Boolean
        get() = planTier.equals("premium", ignoreCase = true) ||
                premiumEmails.any { it.equals("przemyslawcioch@gmail.com", ignoreCase = true) || it.equals("dot.piatka@gmail.com", ignoreCase = true) }
}

data class DietProfile(
    val id: String = "",
    val householdId: String = "",
    val name: String = "",
    val role: String = "partner", // owner, partner, child, parent, other
    val email: String? = null,
    val userId: String? = null,
    val photoURL: String? = null,
    val avatarUrl: String? = null,
    val gender: String = "female", // male, female, other
    val age: Double = 30.0,
    val weight: Double = 65.0,
    val height: Double = 170.0,
    val targetKcal: Double = 2000.0,
    val targetProtein: Double = 120.0,
    val targetFat: Double = 65.0,
    val targetCarbs: Double = 230.0,
    val goal: String = "maintain", // cut, maintain, bulk
    val activityLevel: String = "moderate",
    val avatarColor: String = "emerald",
    @get:PropertyName("isChild") @set:PropertyName("isChild")
    var isChild: Boolean = false,
    @get:PropertyName("isPremium") @set:PropertyName("isPremium")
    var isPremium: Boolean = false,
    val planTier: String = "free",
    val allergies: List<String> = emptyList(),
    val notes: String? = null,
    val allowPartnerViewMeasurements: Boolean = false, // Zgoda partnera na wgląd w wagę i pomiary
    val allowPartnerEditMeasurements: Boolean = false, // Zgoda partnera na dodawanie/edycję pomiarów
    val allowPartnerViewPhotos: Boolean = false,       // Zgoda partnera na wgląd w zdjęcia sylwetki
    // Monitorowanie napojów na ekranie "Mój dzień" (każde włączane osobno)
    val trackWater: Boolean = false,
    val waterGoalMl: Int = 2000,
    val trackCoffee: Boolean = false,
    val trackTea: Boolean = false
) {
    /**
     * Oczyszczona nazwa profilu - usuwa wszelkie dopiski ról w nawiasach typu (Rodzic / Główny), (Główny) itp.
     */
    val displayNameClean: String
        get() {
            val clean = name.replace(Regex("""\s*\((?:Rodzic(?:\s*/\s*Główny)?|Główny|Partner|Partnerka|Dziecko).*?\)""", RegexOption.IGNORE_CASE), "").trim()
            return if (clean.isNotBlank()) clean else name.trim()
        }

    /**
     * Sprawdza czy dany profil ma aktywny plan Premium (oznaczany Gwiazdką ⭐)
     */
    fun hasPremium(household: Household? = null, currentEmail: String? = null): Boolean {
        if (isPremium || planTier.equals("premium", ignoreCase = true)) return true
        if (role.equals("owner", ignoreCase = true)) return true
        val checkEmails = listOfNotNull(email, currentEmail).map { it.lowercase().trim() }
        val defaultPremiumEmails = listOf("przemyslawcioch@gmail.com", "dot.piatka@gmail.com")
        if (checkEmails.any { it in defaultPremiumEmails }) return true
        if (name.contains("Przemek", ignoreCase = true) || name.contains("Dorota", ignoreCase = true)) return true
        if (household != null) {
            val hhPremiums = (household.premiumEmails + household.adminEmails).map { it.lowercase().trim() }
            if (checkEmails.any { it in hhPremiums }) return true
            if (household.isPremiumPlan) return true
        }
        return false
    }
}

data class Ingredient(
    val name: String = "",
    val amount: Double = 0.0,
    val unit: String = "g",
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val fat: Double = 0.0,
    val carbs: Double = 0.0,
    val category: String = "veggies_fruits"
)

data class MacroSummary(
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val fat: Double = 0.0,
    val carbs: Double = 0.0
)

data class CustomAddon(
    val name: String = "",
    val amount: Double = 0.0,
    val unit: String = "g",
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val fat: Double = 0.0,
    val carbs: Double = 0.0,
    val reason: String? = null
)

data class PortionInstruction(
    val profileId: String = "",
    val profileName: String = "",
    val percentage: Double = 50.0,
    val portionGramsDesc: String = "",
    val customAddons: List<CustomAddon> = emptyList(),
    val finalKcal: Double = 0.0,
    val finalProtein: Double = 0.0,
    val finalFat: Double = 0.0,
    val finalCarbs: Double = 0.0,
    // Nazwa pola jak w WEB (bez adnotacji Firestore zapisywał "eaten")
    @get:PropertyName("isEaten") @set:PropertyName("isEaten")
    var isEaten: Boolean = false,
    val eatenAt: String? = null
)

data class Recipe(
    val id: String = "",
    val householdId: String = "",
    val title: String = "",
    val category: String = "dinner", // breakfast, lunch, dinner, snack, supper, dessert
    val categories: List<String> = emptyList(), // lista wybranych kategorii posiłku
    val prepTime: Int = 30,
    val servings: Int = 2,
    val ingredients: List<Ingredient> = emptyList(),
    val instructions: List<String> = emptyList(),
    val stepImages: List<String> = emptyList(), // zdjęcia do kolejnych kroków (opcjonalne)
    val baseMacros: MacroSummary = MacroSummary(),
    val potSummary: String? = null,
    val imageUrl: String? = null, // zdjęcie główne dania
    val authorId: String = "",
    val authorName: String? = null,
    val authorEmail: String? = null,
    val tags: List<String> = emptyList(),
    // Oceny zgodne z wersją WEB: { [userId]: 1-10 }. W aplikacji 1 gwiazdka = 2 pkt.
    val ratings: Map<String, Double> = emptyMap(),
    val averageRating: Double = 0.0,
    val ratingsCount: Int = 0,
    @get:PropertyName("isFavorite") @set:PropertyName("isFavorite")
    var isFavorite: Boolean = false
) {
    /** Średnia ocena w skali 0-5 gwiazdek. */
    @get:Exclude
    val averageStars: Double
        get() = if (ratingsCount > 0 || ratings.isNotEmpty()) {
            val avg = if (averageRating > 0) averageRating else ratings.values.average()
            avg / 2.0
        } else 0.0

    /** Liczba gwiazdek (1-5) oddana przez użytkownika lub null, jeśli jeszcze nie oceniał. */
    fun userStars(userId: String?): Int? {
        if (userId.isNullOrBlank()) return null
        val score = ratings[userId] ?: return null
        return ((score + 1) / 2).toInt().coerceIn(1, 5)
    }

    /** "1 porcja", "2 porcje", "5 porcji" */
    @get:Exclude
    val servingsLabel: String
        get() {
            val n = servings
            val form = when {
                n == 1 -> "porcja"
                n % 10 in 2..4 && n % 100 !in 12..14 -> "porcje"
                else -> "porcji"
            }
            return "$n $form"
        }

    /** Admin może edytować wszystko, pozostali tylko własne przepisy. */
    fun canBeEditedBy(userId: String?, isAdmin: Boolean): Boolean =
        isAdmin || (!userId.isNullOrBlank() && authorId == userId)

    /** Autor do wyświetlenia — null gdy brak lub autorem jest administrator. */
    fun visibleAuthorName(adminEmails: List<String>): String? {
        val isAdminAuthor = authorEmail != null && adminEmails.any { it.equals(authorEmail, ignoreCase = true) }
        return if (isAdminAuthor) null else authorName?.takeIf { it.isNotBlank() }
    }

    @get:PropertyName("favorite")
    @set:PropertyName("favorite")
    var legacyFavorite: Boolean
        get() = isFavorite
        set(value) { if (value) isFavorite = true }

    val checkIsFavorite: Boolean
        get() = isFavorite
}

data class MealPlan(
    val id: String = "",
    val householdId: String = "",
    val recipeId: String? = null,
    val date: String = "", // YYYY-MM-DD
    val mealType: String = "dinner", // breakfast, lunch, dinner, snack
    val recipeTitle: String = "",
    val baseIngredients: List<Ingredient> = emptyList(),
    val portions: List<PortionInstruction> = emptyList(),
    val instructions: List<String> = emptyList(),
    val stepImages: List<String> = emptyList(),
    val potSummary: String = "",
    val imageUrl: String? = null,
    // Nazwa pola jak w WEB (bez adnotacji Firestore zapisywał "eaten")
    @get:PropertyName("isEaten") @set:PropertyName("isEaten")
    var isEaten: Boolean = false,
    val scheduledTime: String? = "13:30",
    // WEB oznacza zjedzone porcje także listą profili (CookingModeModal)
    val eatenProfileIds: List<String> = emptyList()
)

data class ShoppingItem(
    val id: String = "",
    val householdId: String = "",
    val name: String = "",
    val amount: Double = 1.0,
    val unit: String = "szt",
    val category: String = "other",
    val checked: Boolean = false,
    val addedBy: String? = null,
    val checkedBy: String? = null,
    val checkedById: String? = null,
    val checkedAt: String? = null,
    val addedById: String? = null,
    // Szczegóły pobrane z Open Food Facts po wybraniu podpowiedzi
    val barcode: String? = null,
    val brand: String? = null,
    val imageUrl: String? = null,
    val kcalPer100g: Double? = null,
    val proteinPer100g: Double? = null,
    val fatPer100g: Double? = null,
    val carbsPer100g: Double? = null
)

/** Dzienny licznik napojów domownika — dokument drinkLogs/{profileId}_{RRRR-MM-DD}. */
data class DrinkLog(
    val id: String = "",
    val householdId: String = "",
    val profileId: String = "",
    val date: String = "",
    val waterMl: Int = 0,
    val coffeeCups: Int = 0,
    val teaCups: Int = 0
)

data class FamilyShoppingNotification(
    val id: String = "",
    val itemId: String = "",
    val itemName: String = "",
    val amount: Double = 1.0,
    val unit: String = "szt",
    val checkedBy: String = "Partner",
    val timeFormatted: String = "",
    val isAdded: Boolean = false // true = partner dopisał produkt, false = partner kupił produkt
)

data class PantryItem(
    val id: String = "",
    val householdId: String = "",
    val name: String = "",
    val amount: Double = 1.0,
    val unit: String = "szt",
    val category: String = "veggies_fruits",
    val expiresAt: String? = null,
    val kcalPer100g: Double? = null,
    val proteinPer100g: Double? = null,
    val fatPer100g: Double? = null,
    val carbsPer100g: Double? = null
)

data class ReceiptItem(
    val id: String = "",
    val name: String = "",
    val price: Double = 0.0,
    val amount: Double = 1.0,
    val unit: String = "szt",
    val isFood: Boolean = true,
    val expenseCategory: String = "food_groceries",
    val groceryCategory: String? = null,
    val selectedForFridge: Boolean = true
)

data class ReceiptRecord(
    val id: String = "",
    val householdId: String = "",
    val storeName: String = "",
    val date: String = "",
    val totalAmount: Double = 0.0,
    val foodAmount: Double = 0.0,
    val nonFoodAmount: Double = 0.0,
    val items: List<ReceiptItem> = emptyList()
)

data class WeightLog(
    val id: String = "",
    val householdId: String = "",
    val profileId: String = "",
    val date: String = "",
    val weight: Double = 0.0,
    val notes: String? = null
)

data class BodyMeasurement(
    val id: String = "",
    val householdId: String = "",
    val profileId: String = "",
    val profileName: String = "",
    val date: String = "", // YYYY-MM-DD
    val weightKg: Double = 0.0,
    val waistCm: Double? = null,        // Obwód talii / pasa (cm)
    val chestCm: Double? = null,        // Klatka piersiowa (cm)
    val hipsCm: Double? = null,         // Biodra (cm)
    val bicepsCm: Double? = null,       // Ramię / biceps (cm)
    val thighCm: Double? = null,        // Udo (cm)
    val bodyFatPercent: Double? = null, // Tkanka tłuszczowa (%)
    val photoFront: String? = null,     // Ścieżka do zdjęcia sylwetki (przód)
    val photoSide: String? = null,      // Ścieżka do zdjęcia sylwetki (bok)
    val photoBack: String? = null,      // Ścieżka do zdjęcia sylwetki (tył)
    val notes: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

data class DaySchedule(
    val dayOfWeek: Int = 1, // 1=Poniedziałek ... 7=Niedziela
    val specificDate: String? = null, // YYYY-MM-DD jeśli to modyfikacja konkretnego dnia
    val breakfastTime: String = "08:00",
    val lunchTime: String = "11:30",
    val dinnerTime: String = "14:30",
    val snackTime: String = "17:30",
    val supperTime: String = "20:00",
    val hasWorkout: Boolean = false,
    val workoutTime: String = "18:00",
    val workoutType: String = "Siłowy", // Siłowy, Bieganie, Cardio, Joga, Pilates, Rower, Spacer
    val workoutDurationMin: Int = 60,
    val shoppingTime: String = "16:30",
    val notifyMeals: Boolean = true,
    val notifyWorkout: Boolean = true,
    val notifyShopping: Boolean = true
)

data class WeeklySchedule(
    val id: String = "",
    val householdId: String = "",
    val monday: DaySchedule = DaySchedule(dayOfWeek = 1, hasWorkout = true, workoutType = "Siłowy", workoutTime = "18:00"),
    val tuesday: DaySchedule = DaySchedule(dayOfWeek = 2, hasWorkout = false),
    val wednesday: DaySchedule = DaySchedule(dayOfWeek = 3, hasWorkout = true, workoutType = "Siłowy", workoutTime = "18:00"),
    val thursday: DaySchedule = DaySchedule(dayOfWeek = 4, hasWorkout = false),
    val friday: DaySchedule = DaySchedule(dayOfWeek = 5, hasWorkout = true, workoutType = "Bieganie / Cardio", workoutTime = "17:30"),
    val saturday: DaySchedule = DaySchedule(dayOfWeek = 6, hasWorkout = true, workoutType = "Trening w parze / Spacer", workoutTime = "11:00"),
    val sunday: DaySchedule = DaySchedule(dayOfWeek = 7, hasWorkout = false),
    val dateOverrides: Map<String, DaySchedule> = emptyMap()
) {
    fun getScheduleFor(dateStr: String, dayOfWeek: Int): DaySchedule {
        return dateOverrides[dateStr] ?: when (dayOfWeek) {
            1 -> monday
            2 -> tuesday
            3 -> wednesday
            4 -> thursday
            5 -> friday
            6 -> saturday
            7 -> sunday
            else -> monday
        }
    }
}

data class SyncedPlatformDetails(
    val platformName: String = "", // "Garmin Connect" | "Google Health Connect / Fit"
    val lastSyncFormatted: String = "",
    val isConnected: Boolean = false,
    val weightKg: Double? = null,
    val bodyFatPercent: Double? = null,
    val steps: Int? = null,
    val activeKcal: Int? = null,
    val heartRateBpm: Int? = null,
    val workoutDescription: String? = null,
    val rawItems: List<String> = emptyList()
)

data class OpenFoodProduct(
    val code: String? = null,
    @SerializedName("product_name")
    val productName: String? = null,
    val brands: String? = null,
    @SerializedName("image_url")
    val imageUrl: String? = null,
    val nutriments: Nutriments? = null
)

data class Nutriments(
    @SerializedName("energy-kcal_100g")
    val energyKcal: Double? = null,
    @SerializedName("proteins_100g")
    val proteins: Double? = null,
    @SerializedName("fat_100g")
    val fat: Double? = null,
    @SerializedName("carbohydrates_100g")
    val carbs: Double? = null
)

data class OpenFoodSearchResponse(
    val count: Int = 0,
    val products: List<OpenFoodProduct> = emptyList()
)

// AI DTO Requests/Responses
data class AiHealthResponse(
    val ok: Boolean = false,
    val tier: String = "",
    val activeModel: String = "",
    val latencyMs: Long = 0,
    val message: String = "",
    val hasApiKey: Boolean = false
)

data class AiChatRequest(
    val message: String,
    val history: List<Map<String, String>> = emptyList(),
    val householdContext: Map<String, Any>? = null,
    val userEmail: String? = null,
    val isPremium: Boolean = true
)

data class AiChatResponse(
    val reply: String = ""
)

data class DetectFridgeRequest(
    val image: ImagePayload,
    val userEmail: String? = null,
    val isPremium: Boolean = true
)

data class ImagePayload(
    val mimeType: String,
    val data: String // Base64
)

data class DetectFridgeResponse(
    @SerializedName("detectedIngredients")
    val detectedIngredients: List<String>? = null,
    val ingredients: List<String>? = null,
    val suggestions: List<String> = emptyList(),
    val summary: String? = null
) {
    val allIngredients: List<String>
        get() = detectedIngredients ?: ingredients ?: emptyList()
}

data class ScanReceiptRequest(
    val image: ImagePayload,
    val userEmail: String? = null,
    val isPremium: Boolean = true
)

data class ScanReceiptResponse(
    val storeName: String = "",
    val date: String = "",
    val totalAmount: Double = 0.0,
    val items: List<ReceiptItem> = emptyList()
)

data class ParseRecipeRequest(
    val text: String? = null,
    val image: ImagePayload? = null,
    val profiles: List<ProfileBrief>? = null,
    val userEmail: String? = null,
    val isPremium: Boolean = true
)

data class ProfileBrief(
    val id: String = "",
    val name: String = "",
    val targetKcal: Int = 2000,
    val isChild: Boolean = false
)

data class ParseRecipeResponse(
    val title: String? = null,
    val category: String? = null,
    val prepTime: Int? = null,
    val servings: Int? = null,
    val potSummary: String? = null,
    val visualTheme: String? = null,
    val ingredients: List<ParsedIngredientDto> = emptyList(),
    val baseMacros: MacroSummary? = null,
    val instructions: List<String> = emptyList(),
    val portions: List<PortionInstruction> = emptyList()
) {
    fun toRecipeDraft(imagePath: String? = null): Recipe {
        val cleanCat = when (category?.lowercase()) {
            "breakfast", "sniadanie", "śniadanie" -> "breakfast"
            "lunch", "obiadokolacja", "luncz" -> "lunch"
            "dinner", "obiad" -> "dinner"
            "snack", "przekąska", "podwieczorek" -> "snack"
            "supper", "kolacja" -> "supper"
            "dessert", "deser" -> "dessert"
            else -> "dinner"
        }
        return Recipe(
            title = title?.trim()?.ifEmpty { "Danie z AI" } ?: "Danie z AI",
            category = cleanCat,
            categories = listOf(cleanCat),
            prepTime = prepTime ?: 30,
            servings = servings ?: 2,
            potSummary = potSummary?.trim()?.ifEmpty { null },
            baseMacros = baseMacros ?: MacroSummary(520.0, 32.0, 16.0, 58.0),
            ingredients = ingredients.map {
                Ingredient(
                    name = it.name.trim(),
                    amount = if (it.amount <= 0.0) 1.0 else it.amount,
                    unit = it.unit.trim().ifEmpty { "g" }
                )
            },
            instructions = instructions.map { it.trim() }.filter { it.isNotBlank() },
            imageUrl = imagePath
        )
    }
}

data class ParsedIngredientDto(
    val name: String = "",
    val amount: Double = 0.0,
    val unit: String = "g",
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val fat: Double = 0.0,
    val carbs: Double = 0.0,
    val category: String = "produce"
)


// --- Modele integracji Open Food Facts & rozpoznawania składników ---

data class OpenFoodFactsConfig(
    val url: String = "https://world.openfoodfacts.net",
    val fallbackUrl: String = "https://world.openfoodfacts.org",
    val username: String = "przemyslawcioch@gmail.com",
    val apiKey: String = "",
    val isConnected: Boolean = true,
    val purpose: String = "Rozpoznawanie składników, wartości odżywczych i kodów kreskowych",
    val lastSyncFormatted: String = ""
)

data class RecognizeIngredientRequest(
    val query: String = "",
    val barcode: String? = null
)

data class RecognizeIngredientResponse(
    val success: Boolean = false,
    val count: Int = 0,
    val ingredients: List<RecognizedIngredientDto> = emptyList(),
    val source: String? = null,
    val message: String? = null
)

data class RecognizedIngredientDto(
    val name: String = "",
    val brand: String = "",
    val barcode: String = "",
    val kcalPer100g: Double = 0.0,
    val proteinPer100g: Double = 0.0,
    val fatPer100g: Double = 0.0,
    val saturatedFatPer100g: Double? = null,
    val carbsPer100g: Double = 0.0,
    val sugarsPer100g: Double? = null,
    val fiberPer100g: Double = 0.0,
    val saltPer100g: Double? = null,
    val imageUrl: String? = null,
    val ingredientsText: String? = null,
    val nutriscore: String? = null,
    val novaGroup: Int? = null
)

data class OpenFoodFactsTestResponse(
    val ok: Boolean = false,
    val provider: String = "Open Food Facts",
    val url: String = "",
    val sampleProduct: String? = null,
    val message: String = ""
)
