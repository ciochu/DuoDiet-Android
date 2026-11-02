package com.duodiet.app.data.repository

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.duodiet.app.DuoDietApplication
import com.duodiet.app.data.model.Household
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.coroutines.resume

class AuthRepository(private val context: Context) {

    private val tag = "AuthRepository"
    val auth: FirebaseAuth by lazy { Firebase.auth }

    val firestore: FirebaseFirestore by lazy {
        try {
            Firebase.firestore(DuoDietApplication.FIRESTORE_DATABASE_ID)
        } catch (e: Exception) {
            Log.w(tag, "Baza AI Studio niedostępna, fallback do domyślnej", e)
            Firebase.firestore
        }
    }

    private val prefs: SharedPreferences =
        context.getSharedPreferences("duodiet_prefs", Context.MODE_PRIVATE)

    private val _currentUser = MutableStateFlow<FirebaseUser?>(auth.currentUser)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser

    private val _currentHouseholdId = MutableStateFlow(
        prefs.getString("household_id", null) ?: "household_demo"
    )
    val currentHouseholdId: StateFlow<String> = _currentHouseholdId

    init {
        auth.addAuthStateListener { firebaseAuth ->
            _currentUser.value = firebaseAuth.currentUser
        }
    }

    /**
     * Webowe logowanie Google przez OAuthProvider (Chrome Custom Tabs).
     * Omija ograniczenia SHA-1 Google Play Services, korzystając z zarejestrowanego
     * i działającego już w AI Studio klienta Web OAuth (103418306246:web:...)!
     */
    suspend fun signInWithGoogleWeb(activity: Activity): Result<FirebaseUser> {
        return suspendCancellableCoroutine { continuation ->
            val provider = OAuthProvider.newBuilder("google.com")
            provider.addCustomParameter("prompt", "select_account")

            auth.startActivityForSignInWithProvider(activity, provider.build())
                .addOnSuccessListener { authResult ->
                    val user = authResult.user
                    if (user != null) {
                        _currentUser.value = user
                        CoroutineScope(Dispatchers.IO).launch {
                            syncUserHousehold(user)
                        }
                        continuation.resume(Result.success(user))
                    } else {
                        continuation.resume(Result.failure(IllegalStateException("Brak użytkownika po zalogowaniu")))
                    }
                }
                .addOnFailureListener { e ->
                    Log.e(tag, "Błąd logowania web Google: ${e.message}", e)
                    continuation.resume(Result.failure(e))
                }
        }
    }

    /**
     * Logowanie poświadczeniami Google (idToken z Google Sign-In)
     */
    suspend fun signInWithGoogle(idToken: String): Result<FirebaseUser> {
        return try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val authResult = auth.signInWithCredential(credential).await()
            val user = authResult.user ?: throw IllegalStateException("Brak użytkownika po zalogowaniu")
            _currentUser.value = user
            syncUserHousehold(user)
            Result.success(user)
        } catch (e: Exception) {
            Log.e(tag, "Błąd logowania Google: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Szybkie logowanie Firebase (Anonymous), gwarantujące request.auth != null
     * w celu natychmiastowego odblokowania odczytu z Firestore Security Rules
     */
    suspend fun signInAnonymously(): Result<FirebaseUser> {
        return try {
            val authResult = auth.signInAnonymously().await()
            val user = authResult.user ?: throw IllegalStateException("Brak użytkownika")
            _currentUser.value = user
            syncUserHousehold(user)
            Result.success(user)
        } catch (e: Exception) {
            Log.e(tag, "Błąd logowania anonimowego: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Wylogowanie
     */
    fun signOut() {
        auth.signOut()
        _currentUser.value = null
        // Nie czyścimy na siłę bazy - zostawiamy ostatni lub wracamy do demo
    }

    /**
     * Ustawienie ręcznego identyfikatora gospodarstwa (np. wpisanego z aplikacji webowej)
     */
    fun setManualHouseholdId(householdId: String) {
        val clean = householdId.trim()
        if (clean.isNotBlank()) {
            prefs.edit().putString("household_id", clean).apply()
            _currentHouseholdId.value = clean
        }
    }

    /**
     * Synchronizacja gospodarstwa domowego użytkownika z Firestore (/users/{uid})
     */
    suspend fun syncUserHousehold(user: FirebaseUser): String {
        return try {
            val userDocRef = firestore.collection("users").document(user.uid)
            val snapshot = userDocRef.get().await()

            if (snapshot.exists()) {
                val existingHhId = snapshot.getString("householdId")
                if (!existingHhId.isNullOrBlank()) {
                    setManualHouseholdId(existingHhId)
                    return existingHhId
                }
            }

            // Sprawdź czy użytkownik ma zapisany lokalny household
            val savedHhId = prefs.getString("household_id", null)
            val finalHhId = if (!savedHhId.isNullOrBlank() && savedHhId != "household_demo") {
                savedHhId
            } else {
                "hh_${user.uid.take(8)}_${UUID.randomUUID().toString().take(6)}"
            }

            // Utwórz lub zaktualizuj dokument użytkownika
            val userData = hashMapOf(
                "uid" to user.uid,
                "email" to (user.email ?: ""),
                "displayName" to (user.displayName ?: "Użytkownik DuoDiet"),
                "householdId" to finalHhId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            userDocRef.set(userData).await()

            val defaultPremiumEmails = listOf("przemyslawcioch@gmail.com", "dot.piatka@gmail.com")
            // Utwórz gospodarstwo, jeśli nie istnieje
            val hhDocRef = firestore.collection("households").document(finalHhId)
            val hhSnap = hhDocRef.get().await()
            if (!hhSnap.exists()) {
                val newHh = hashMapOf(
                    "id" to finalHhId,
                    "name" to "Plan Rodzinny (${user.displayName?.split(" ")?.firstOrNull() ?: "DuoDiet"})",
                    "ownerId" to user.uid,
                    "memberIds" to listOf(user.uid),
                    "invitedEmails" to (if (user.email != null) listOf(user.email!!.lowercase().trim()) else emptyList()),
                    "inviteCode" to "DUO-${user.uid.take(4).uppercase()}-${UUID.randomUUID().toString().take(4).uppercase()}",
                    "premiumEmails" to defaultPremiumEmails,
                    "adminEmails" to listOf("przemyslawcioch@gmail.com"),
                    "planTier" to "premium",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                hhDocRef.set(newHh).await()
            } else {
                // Upewnij się, że w bazie zapisane są uprawnienia Premium dla admina i Dot.piatka
                hhDocRef.update(
                    mapOf(
                        "premiumEmails" to defaultPremiumEmails,
                        "adminEmails" to listOf("przemyslawcioch@gmail.com"),
                        "planTier" to "premium",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            setManualHouseholdId(finalHhId)
            finalHhId
        } catch (e: Exception) {
            Log.e(tag, "Błąd synchronizacji gospodarstwa użytkownika: ${e.message}", e)
            val fallback = prefs.getString("household_id", "household_demo") ?: "household_demo"
            _currentHouseholdId.value = fallback
            fallback
        }
    }
}
