package com.duodiet.app.data.repository

import android.util.Log
import com.duodiet.app.DuoDietApplication
import com.duodiet.app.data.model.*
import com.google.firebase.Firebase
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirestoreRepository {

    private val tag = "FirestoreRepository"

    companion object {
        private val RECIPE_EDITABLE_FIELDS = listOf(
            "id", "householdId", "title", "category", "categories", "prepTime", "servings",
            "ingredients", "instructions", "stepImages", "baseMacros", "potSummary", "imageUrl",
            "authorId", "authorName", "authorEmail", "tags", "isFavorite"
        )
    }

    // Inicjalizacja instancji Firestore (z obsługą bazy AI Studio)
    val firestore: FirebaseFirestore by lazy {
        try {
            Firebase.firestore(DuoDietApplication.FIRESTORE_DATABASE_ID)
        } catch (e: Exception) {
            Log.w(tag, "Nie udało się połączyć z dedykowaną bazą ID, używam bazy domyślnej", e)
            Firebase.firestore
        }
    }

    /**
     * Obserwowanie gospodarstwa domowego i uprawnień planu (Free vs Premium)
     */
    fun getHouseholdFlow(householdId: String): Flow<Household> = callbackFlow {
        val docRef = firestore.collection("households").document(householdId)
        val listener = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(tag, "Błąd pobierania gospodarstwa: ${error.message}")
                trySend(
                    Household(
                        id = householdId,
                        planTier = "premium",
                        premiumEmails = listOf("przemyslawcioch@gmail.com", "dot.piatka@gmail.com"),
                        adminEmails = listOf("przemyslawcioch@gmail.com")
                    )
                )
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                val hh = snapshot.toObject(Household::class.java)?.copy(id = snapshot.id)
                trySend(hh ?: Household(id = householdId))
            } else {
                trySend(
                    Household(
                        id = householdId,
                        planTier = "premium",
                        premiumEmails = listOf("przemyslawcioch@gmail.com", "dot.piatka@gmail.com"),
                        adminEmails = listOf("przemyslawcioch@gmail.com")
                    )
                )
            }
        }
        awaitClose { listener.remove() }
    }

    /**
     * Obserwowanie profilów domowników w czasie rzeczywistym
     */
    fun getProfilesFlow(householdId: String): Flow<List<DietProfile>> = callbackFlow {
        val collection = firestore.collection("households").document(householdId).collection("profiles")
        val listener = collection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(tag, "Błąd pobierania profili: ${error.message}")
                trySend(StarterData.getStarterProfiles(householdId))
                return@addSnapshotListener
            }
            if (snapshot != null && !snapshot.isEmpty) {
                val list = snapshot.documents.mapNotNull { doc ->
                    val p = doc.toObject(DietProfile::class.java)?.copy(id = doc.id)
                    if (p != null) {
                        val cleanName = p.displayNameClean
                        val isPrem = p.isPremium || p.role == "owner" ||
                                p.email?.equals("dot.piatka@gmail.com", ignoreCase = true) == true ||
                                p.email?.equals("przemyslawcioch@gmail.com", ignoreCase = true) == true ||
                                cleanName.contains("Przemek", ignoreCase = true) ||
                                cleanName.contains("Dorota", ignoreCase = true)
                        
                        // Jeśli w bazie wciąż tkwi "Rodzic / Główny" lub nie było flagi isPremium,
                        // zaktualizuj wpis w bazie w tle
                        if (p.name != cleanName || p.isPremium != isPrem) {
                            doc.reference.update(
                                mapOf(
                                    "name" to cleanName,
                                    "isPremium" to isPrem,
                                    "planTier" to if (isPrem) "premium" else p.planTier
                                )
                            )
                        }
                        
                        p.copy(
                            name = cleanName,
                            isPremium = isPrem,
                            planTier = if (isPrem) "premium" else p.planTier
                        )
                    } else null
                }
                trySend(list)
            } else {
                // Jeśli pusta baza, wyślij dane demonstracyjne
                trySend(StarterData.getStarterProfiles(householdId))
            }
        }
        awaitClose { listener.remove() }
    }

    /**
     * Obserwowanie przepisów
     */
    fun getRecipesFlow(householdId: String): Flow<List<Recipe>> = callbackFlow {
        val collection = firestore.collection("households").document(householdId).collection("recipes")
        val listener = collection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(tag, "Błąd pobierania przepisów: ${error.message}")
                trySend(StarterData.getStarterRecipes(householdId))
                return@addSnapshotListener
            }
            if (snapshot != null && !snapshot.isEmpty) {
                val list = snapshot.documents.mapNotNull { doc -> doc.toObject(Recipe::class.java)?.copy(id = doc.id) }
                trySend(list)
            } else {
                trySend(StarterData.getStarterRecipes(householdId))
            }
        }
        awaitClose { listener.remove() }
    }

    /**
     * Obserwowanie planów posiłków
     */
    fun getMealPlansFlow(householdId: String, profiles: List<DietProfile>): Flow<List<MealPlan>> = callbackFlow {
        val collection = firestore.collection("households").document(householdId).collection("mealPlans")
        val listener = collection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(tag, "Błąd pobierania planów posiłków: ${error.message}")
                trySend(listOf(StarterData.getStarterMealPlan(householdId, profiles)))
                return@addSnapshotListener
            }
            if (snapshot != null && !snapshot.isEmpty) {
                val list = snapshot.documents.mapNotNull { doc -> doc.toObject(MealPlan::class.java)?.copy(id = doc.id) }
                trySend(list)
            } else {
                trySend(listOf(StarterData.getStarterMealPlan(householdId, profiles)))
            }
        }
        awaitClose { listener.remove() }
    }

    /**
     * Obserwowanie listy zakupów
     */
    fun getShoppingListFlow(householdId: String): Flow<List<ShoppingItem>> = callbackFlow {
        val collection = firestore.collection("households").document(householdId).collection("shoppingList")
        val listener = collection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(tag, "Błąd pobierania listy zakupów: ${error.message}")
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snapshot?.documents?.mapNotNull { doc -> doc.toObject(ShoppingItem::class.java)?.copy(id = doc.id) } ?: emptyList()
            trySend(list)
        }
        awaitClose { listener.remove() }
    }

    /**
     * Obserwowanie lodówki / spiżarni
     */
    fun getPantryItemsFlow(householdId: String): Flow<List<PantryItem>> = callbackFlow {
        val collection = firestore.collection("households").document(householdId).collection("pantry")
        val listener = collection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(tag, "Błąd pobierania zapasów ze spiżarni: ${error.message}")
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snapshot?.documents?.mapNotNull { doc -> doc.toObject(PantryItem::class.java)?.copy(id = doc.id) } ?: emptyList()
            trySend(list)
        }
        awaitClose { listener.remove() }
    }

    // --- Operacje Zapis / Modyfikacja ---

    suspend fun saveProfile(householdId: String, profile: DietProfile) {
        val docId = if (profile.id.isNotBlank()) profile.id else firestore.collection("households").document(householdId).collection("profiles").document().id
        val finalProfile = profile.copy(id = docId, householdId = householdId)
        firestore.collection("households").document(householdId).collection("profiles").document(docId).set(finalProfile).await()
    }

    suspend fun deleteProfile(householdId: String, profileId: String) {
        firestore.collection("households").document(householdId).collection("profiles").document(profileId).delete().await()
    }

    suspend fun saveRecipe(householdId: String, recipe: Recipe) {
        val docId = if (recipe.id.isNotBlank()) recipe.id else firestore.collection("households").document(householdId).collection("recipes").document().id
        val finalRecipe = recipe.copy(id = docId, householdId = householdId)
        Log.d(tag, "Saving recipe to Firestore: docId=$docId, householdId=$householdId, isFavorite=${finalRecipe.isFavorite}")
        try {
            // Zapisujemy tylko pola edytowalne — oceny (ratings) i pola dodawane przez wersję WEB
            // (np. visualTheme, liczniki zjedzeń) pozostają nienaruszone.
            firestore.collection("households").document(householdId).collection("recipes").document(docId)
                .set(finalRecipe, SetOptions.mergeFields(RECIPE_EDITABLE_FIELDS)).await()
            Log.d(tag, "Successfully saved recipe docId=$docId")
        } catch (e: Exception) {
            Log.e(tag, "Failed to save recipe docId=$docId", e)
        }
    }

    suspend fun setRecipeFavorite(householdId: String, recipeId: String, isFavorite: Boolean) {
        if (recipeId.isBlank()) return
        try {
            firestore.collection("households").document(householdId).collection("recipes").document(recipeId)
                .update("isFavorite", isFavorite).await()
        } catch (e: Exception) {
            Log.e(tag, "Failed to toggle favorite for recipe $recipeId", e)
        }
    }

    sealed class RatingResult {
        data class Success(val averageRating: Double, val ratingsCount: Int) : RatingResult()
        object AlreadyRated : RatingResult()
        data class Error(val message: String) : RatingResult()
    }

    /**
     * Ocena przepisu gwiazdkami (1-5). Jeden użytkownik = jeden głos — ponowna ocena jest odrzucana.
     * Zapis w skali 1-10 (gwiazdki × 2), zgodnej z RatingWidget w wersji WEB.
     */
    suspend fun rateRecipe(householdId: String, recipeId: String, userId: String, stars: Int): RatingResult {
        if (userId.isBlank()) return RatingResult.Error("Zaloguj się, aby ocenić przepis.")
        if (recipeId.isBlank()) return RatingResult.Error("Przepis nie jest jeszcze zapisany w bazie.")
        val score = stars.coerceIn(1, 5) * 2
        val docRef = firestore.collection("households").document(householdId).collection("recipes").document(recipeId)
        return try {
            firestore.runTransaction { tx ->
                val snap = tx.get(docRef)
                @Suppress("UNCHECKED_CAST")
                val current = (snap.get("ratings") as? Map<String, Any?>)
                    ?.mapNotNull { (k, v) -> (v as? Number)?.toDouble()?.let { k to it } }
                    ?.toMap() ?: emptyMap()
                if (current.containsKey(userId)) {
                    RatingResult.AlreadyRated
                } else {
                    val updated = current + (userId to score.toDouble())
                    val avg = Math.round(updated.values.average() * 10.0) / 10.0
                    tx.update(
                        docRef,
                        mapOf(
                            "ratings.$userId" to score,
                            "averageRating" to avg,
                            "ratingsCount" to updated.size,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    RatingResult.Success(avg, updated.size)
                }
            }.await()
        } catch (e: Exception) {
            Log.e(tag, "Failed to rate recipe $recipeId", e)
            RatingResult.Error(e.message ?: "Nie udało się zapisać oceny.")
        }
    }

    /**
     * Każdy przepis musi mieć autora — przepisy bez autora (starsze / startowe)
     * przypisujemy administratorowi. Wywoływane tylko w sesji administratora.
     */
    suspend fun assignMissingRecipeAuthors(householdId: String, adminUid: String, adminName: String, adminEmail: String) {
        try {
            val snap = firestore.collection("households").document(householdId).collection("recipes").get().await()
            val missing = snap.documents.filter { (it.getString("authorId") ?: "").isBlank() }
            if (missing.isEmpty()) return
            val batch = firestore.batch()
            missing.forEach { doc ->
                batch.update(
                    doc.reference,
                    mapOf("authorId" to adminUid, "authorName" to adminName, "authorEmail" to adminEmail)
                )
            }
            batch.commit().await()
            Log.d(tag, "Przypisano autora (admin) do ${missing.size} przepisów")
        } catch (e: Exception) {
            Log.w(tag, "Nie udało się uzupełnić autorów przepisów: ${e.message}")
        }
    }

    suspend fun saveMealPlan(householdId: String, plan: MealPlan) {
        val docId = if (plan.id.isNotBlank()) plan.id else firestore.collection("households").document(householdId).collection("mealPlans").document().id
        val finalPlan = plan.copy(id = docId, householdId = householdId)
        // merge: nie kasujemy pól, które dodaje wersja WEB (visualTheme, overrides, ...)
        try {
            firestore.collection("households").document(householdId).collection("mealPlans").document(docId)
                .set(finalPlan, SetOptions.merge()).await()
        } catch (e: Exception) {
            Log.e(tag, "Nie udało się zapisać planu $docId", e)
        }
    }

    suspend fun deleteMealPlan(householdId: String, planId: String) {
        if (planId.isBlank()) return
        try {
            firestore.collection("households").document(householdId).collection("mealPlans").document(planId).delete().await()
        } catch (e: Exception) {
            Log.e(tag, "Nie udało się usunąć planu $planId", e)
        }
    }

    /** Licznik napojów domownika na wybrany dzień (null = brak wpisów). */
    fun getDrinkLogFlow(householdId: String, profileId: String, date: String): Flow<DrinkLog?> = callbackFlow {
        if (profileId.isBlank()) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }
        val docRef = firestore.collection("households").document(householdId)
            .collection("drinkLogs").document("${profileId}_$date")
        val listener = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(tag, "Błąd pobierania napojów: ${error.message}")
                trySend(null)
                return@addSnapshotListener
            }
            trySend(snapshot?.takeIf { it.exists() }?.toObject(DrinkLog::class.java)?.copy(id = snapshot.id))
        }
        awaitClose { listener.remove() }
    }

    suspend fun saveDrinkLog(householdId: String, log: DrinkLog) {
        val id = "${log.profileId}_${log.date}"
        try {
            firestore.collection("households").document(householdId).collection("drinkLogs").document(id)
                .set(
                    log.copy(
                        id = id,
                        householdId = householdId,
                        waterMl = log.waterMl.coerceIn(0, 20000),
                        coffeeCups = log.coffeeCups.coerceIn(0, 50),
                        teaCups = log.teaCups.coerceIn(0, 50)
                    )
                ).await()
        } catch (e: Exception) {
            Log.e(tag, "Nie udało się zapisać napojów", e)
        }
    }

    suspend fun addShoppingItem(householdId: String, item: ShoppingItem) {
        val docId = if (item.id.isNotBlank()) item.id else firestore.collection("households").document(householdId).collection("shoppingList").document().id
        firestore.collection("households").document(householdId).collection("shoppingList").document(docId).set(item.copy(id = docId, householdId = householdId)).await()
    }

    suspend fun toggleShoppingItem(
        householdId: String,
        itemId: String,
        checked: Boolean,
        checkedBy: String? = null,
        checkedById: String? = null
    ) {
        val now = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())
        val updates = mutableMapOf<String, Any?>(
            "checked" to checked,
            "checkedBy" to if (checked) checkedBy else null,
            "checkedById" to if (checked) checkedById else null,
            "checkedAt" to if (checked) now else null
        )
        firestore.collection("households").document(householdId)
            .collection("shoppingList").document(itemId)
            .update(updates).await()
    }

    suspend fun deleteShoppingItem(householdId: String, itemId: String) {
        firestore.collection("households").document(householdId).collection("shoppingList").document(itemId).delete().await()
    }

    suspend fun addPantryItem(householdId: String, item: PantryItem) {
        val docId = if (item.id.isNotBlank()) item.id else firestore.collection("households").document(householdId).collection("pantry").document().id
        firestore.collection("households").document(householdId).collection("pantry").document(docId).set(item.copy(id = docId, householdId = householdId)).await()
    }

    suspend fun deletePantryItem(householdId: String, itemId: String) {
        firestore.collection("households").document(householdId).collection("pantry").document(itemId).delete().await()
    }

    /**
     * Obserwowanie pomiarów sylwetki i wagi
     */
    fun getBodyMeasurementsFlow(householdId: String, profiles: List<DietProfile>): Flow<List<BodyMeasurement>> = callbackFlow {
        val collection = firestore.collection("households").document(householdId).collection("measurements")
        val listener = collection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(tag, "Błąd pobierania pomiarów: ${error.message}")
                trySend(StarterData.getStarterMeasurements(householdId, profiles))
                return@addSnapshotListener
            }
            if (snapshot != null && !snapshot.isEmpty) {
                val list = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(BodyMeasurement::class.java)?.copy(id = doc.id)
                }.sortedByDescending { it.date }
                trySend(list)
            } else {
                trySend(StarterData.getStarterMeasurements(householdId, profiles))
            }
        }
        awaitClose { listener.remove() }
    }

    suspend fun saveBodyMeasurement(householdId: String, measurement: BodyMeasurement) {
        val docId = if (measurement.id.isNotBlank()) measurement.id else firestore.collection("households").document(householdId).collection("measurements").document().id
        val finalMeasurement = measurement.copy(id = docId, householdId = householdId)
        firestore.collection("households").document(householdId).collection("measurements").document(docId).set(finalMeasurement).await()
    }

    suspend fun deleteBodyMeasurement(householdId: String, measurementId: String) {
        firestore.collection("households").document(householdId).collection("measurements").document(measurementId).delete().await()
    }

    /**
     * Obserwowanie harmonogramu tygodnia i poszczególnych dni
     */
    fun getWeeklyScheduleFlow(householdId: String): Flow<WeeklySchedule> = callbackFlow {
        val docRef = firestore.collection("households").document(householdId).collection("config").document("schedule")
        val listener = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(tag, "Błąd pobierania harmonogramu: ${error.message}")
                trySend(WeeklySchedule(householdId = householdId))
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                val sched = snapshot.toObject(WeeklySchedule::class.java)?.copy(id = snapshot.id, householdId = householdId)
                trySend(sched ?: WeeklySchedule(householdId = householdId))
            } else {
                trySend(WeeklySchedule(householdId = householdId))
            }
        }
        awaitClose { listener.remove() }
    }

    suspend fun saveWeeklySchedule(householdId: String, schedule: WeeklySchedule) {
        val docRef = firestore.collection("households").document(householdId).collection("config").document("schedule")
        docRef.set(schedule.copy(householdId = householdId)).await()
    }

    /**
     * Zapisuje do bazy danych Firestore uprawnienia Premium dla admina i Dot.piatka@gmail.com,
     * oraz oczyszcza nazwy ze zbędnych etykiet takich jak "Rodzic / Główny".
     */
    suspend fun syncPremiumAndSanitizeProfiles(householdId: String) {
        try {
            val hhRef = firestore.collection("households").document(householdId)
            val defaultPremiums = listOf("przemyslawcioch@gmail.com", "dot.piatka@gmail.com")
            hhRef.update(
                mapOf(
                    "premiumEmails" to defaultPremiums,
                    "adminEmails" to listOf("przemyslawcioch@gmail.com"),
                    "planTier" to "premium"
                )
            ).await()

            val profilesSnap = hhRef.collection("profiles").get().await()
            for (doc in profilesSnap.documents) {
                val p = doc.toObject(DietProfile::class.java) ?: continue
                val clean = p.displayNameClean
                val isPrem = p.isPremium || p.role == "owner" ||
                        p.email?.equals("dot.piatka@gmail.com", ignoreCase = true) == true ||
                        p.email?.equals("przemyslawcioch@gmail.com", ignoreCase = true) == true ||
                        clean.contains("Przemek", ignoreCase = true) ||
                        clean.contains("Dorota", ignoreCase = true)
                doc.reference.update(
                    mapOf(
                        "name" to clean,
                        "isPremium" to isPrem,
                        "planTier" to if (isPrem) "premium" else "free"
                    )
                ).await()
            }
            Log.d(tag, "Pomyślnie zsynchronizowano uprawnienia Premium w bazie Firestore dla $householdId")
        } catch (e: Exception) {
            Log.w(tag, "Informacja o synchronizacji bazy Firestore: ${e.message}")
        }
    }

    /**
     * Zapisuje konfigurację i klucz API Open Food Facts bezpiecznie w bazie Firestore gospodarstwa
     */
    suspend fun saveOpenFoodFactsConfig(householdId: String, config: OpenFoodFactsConfig) {
        try {
            val hhRef = firestore.collection("households").document(householdId)
            hhRef.update(
                mapOf(
                    "openFoodFacts" to mapOf(
                        "url" to config.url,
                        "fallbackUrl" to config.fallbackUrl,
                        "username" to config.username,
                        "apiKey" to config.apiKey,
                        "isConnected" to config.isConnected,
                        "purpose" to config.purpose,
                        "lastSyncFormatted" to config.lastSyncFormatted
                    )
                )
            ).await()
            Log.d(tag, "Pomyślnie zapisano konfigurację Open Food Facts w Firestore")
        } catch (e: Exception) {
            Log.w(tag, "Błąd zapisu Open Food Facts do Firestore, zapisuję do kolekcji integrations: ${e.message}")
            try {
                firestore.collection("households").document(householdId)
                    .collection("integrations").document("openfoodfacts")
                    .set(config).await()
            } catch (e2: Exception) {
                Log.w(tag, "Fallback zapisu OFF: ${e2.message}")
            }
        }
    }

    /**
     * Obserwowanie konfiguracji Open Food Facts z bazy danych
     */
    fun getOpenFoodFactsConfigFlow(householdId: String): Flow<OpenFoodFactsConfig?> = callbackFlow {
        val docRef = firestore.collection("households").document(householdId)
        val listener = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                trySend(OpenFoodFactsConfig())
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                val offMap = snapshot.get("openFoodFacts") as? Map<*, *>
                if (offMap != null) {
                    val cfg = OpenFoodFactsConfig(
                        url = (offMap["url"] as? String) ?: "https://world.openfoodfacts.net",
                        fallbackUrl = (offMap["fallbackUrl"] as? String) ?: "https://world.openfoodfacts.org",
                        username = (offMap["username"] as? String) ?: "przemyslawcioch@gmail.com",
                        apiKey = (offMap["apiKey"] as? String) ?: "",
                        isConnected = (offMap["isConnected"] as? Boolean) ?: true,
                        purpose = (offMap["purpose"] as? String) ?: "Rozpoznawanie składników, wartości odżywczych i kodów kreskowych",
                        lastSyncFormatted = (offMap["lastSyncFormatted"] as? String) ?: ""
                    )
                    trySend(cfg)
                } else {
                    trySend(OpenFoodFactsConfig())
                }
            } else {
                trySend(OpenFoodFactsConfig())
            }
        }
        awaitClose { listener.remove() }
    }
}
