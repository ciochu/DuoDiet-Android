package com.duodiet.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.duodiet.app.data.model.*
import com.duodiet.app.data.repository.AppSettingsRepository
import com.duodiet.app.data.repository.AuthRepository
import com.duodiet.app.data.repository.FirestoreRepository
import com.duodiet.app.data.repository.StarterData
import com.duodiet.app.ui.components.AccountModal
import com.duodiet.app.ui.navigation.Screen
import com.duodiet.app.ui.screens.chat.GeminiChatSheet
import com.duodiet.app.ui.screens.cooking.CookingModeScreen
import com.duodiet.app.domain.engine.MealPlanFactory
import com.duodiet.app.ui.screens.fridge.AddPantryItemDialog
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import com.duodiet.app.util.ShoppingNotificationHelper
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import com.duodiet.app.ui.screens.fridge.FridgePantryScreen
import com.duodiet.app.ui.screens.fridge.FridgeScanModal
import com.duodiet.app.ui.screens.planner.PlannerScreen
import com.duodiet.app.ui.screens.profiles.ProfileEditDialog
import com.duodiet.app.ui.screens.profiles.ProfilesScreen
import com.duodiet.app.ui.screens.recipes.AddRecipeDialog
import com.duodiet.app.ui.screens.recipes.AiRecipeImportDialog
import com.duodiet.app.ui.screens.recipes.RecipeDetailSheet
import com.duodiet.app.ui.screens.recipes.RecipesBookScreen
import com.duodiet.app.ui.screens.settings.SettingsAndProgressSheet
import com.duodiet.app.ui.screens.shopping.ShoppingListScreen
import com.duodiet.app.ui.theme.*
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val repository = FirestoreRepository()
    private lateinit var authRepository: AuthRepository
    private val openShoppingRequest = mutableStateOf(false)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(ShoppingNotificationHelper.EXTRA_OPEN_SHOPPING, false)) {
            openShoppingRequest.value = true
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        authRepository = AuthRepository(applicationContext)
        openShoppingRequest.value = intent?.getBooleanExtra(ShoppingNotificationHelper.EXTRA_OPEN_SHOPPING, false) == true

        val pending = authRepository.auth.pendingAuthResult
        if (pending != null) {
            pending.addOnSuccessListener { authResult ->
                val user = authResult.user
                if (user != null) {
                    lifecycleScope.launch {
                        authRepository.syncUserHousehold(user)
                    }
                }
            }
        }

        setContent {
            DuoDietTheme {
                MainAppContent(repository, authRepository, openShoppingRequest)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppContent(
    repository: FirestoreRepository,
    authRepository: AuthRepository,
    openShoppingRequest: MutableState<Boolean> = mutableStateOf(false)
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Stan uwierzytelnienia i gospodarstwa domowego
    val currentUser by authRepository.currentUser.collectAsState()
    val householdId by authRepository.currentHouseholdId.collectAsState()

    // Real-time flows z Cloud Firestore.
    // Flow są zapamiętywane (remember), aby nasłuchiwacze Firestore nie były
    // odpinane i podpinane ponownie przy każdej rekompozycji ekranu.
    val householdFlow = remember(householdId) { repository.getHouseholdFlow(householdId) }
    val household by householdFlow.collectAsState(
        initial = Household(
            id = householdId,
            planTier = "premium",
            premiumEmails = listOf("przemyslawcioch@gmail.com", "dot.piatka@gmail.com")
        )
    )
    val profilesFlow = remember(householdId) { repository.getProfilesFlow(householdId) }
    val profiles by profilesFlow.collectAsState(initial = StarterData.getStarterProfiles(householdId))
    val recipesFlow = remember(householdId) { repository.getRecipesFlow(householdId) }
    val recipes by recipesFlow.collectAsState(initial = StarterData.getStarterRecipes(householdId))
    val mealPlansFlow = remember(householdId, profiles) { repository.getMealPlansFlow(householdId, profiles) }
    val mealPlans by mealPlansFlow.collectAsState(initial = listOf(StarterData.getStarterMealPlan(householdId, profiles)))
    // Lista zakupów: para (householdId, lista) — null dopóki nie przyjdzie pierwszy snapshot
    val shoppingFlow = remember(householdId) {
        repository.getShoppingListFlow(householdId).map<List<ShoppingItem>, Pair<String, List<ShoppingItem>>?> { householdId to it }
    }
    val shoppingState by shoppingFlow.collectAsState(initial = null)
    val shoppingItems = shoppingState?.takeIf { it.first == householdId }?.second ?: emptyList()
    val pantryFlow = remember(householdId) { repository.getPantryItemsFlow(householdId) }
    val pantryItems by pantryFlow.collectAsState(initial = emptyList())
    val measurementsFlow = remember(householdId, profiles) { repository.getBodyMeasurementsFlow(householdId, profiles) }
    val measurements by measurementsFlow.collectAsState(initial = StarterData.getStarterMeasurements(householdId, profiles))
    val scheduleFlow = remember(householdId) { repository.getWeeklyScheduleFlow(householdId) }
    val weeklySchedule by scheduleFlow.collectAsState(initial = WeeklySchedule(householdId = householdId))

    // Uprawnienia administratora (edycja wszystkich przepisów)
    val adminEmails = remember(household.adminEmails) {
        (household.adminEmails + "przemyslawcioch@gmail.com").map { it.lowercase().trim() }.distinct()
    }
    val currentEmail = currentUser?.email?.lowercase()?.trim()
    val currentUid = currentUser?.uid
    // Te same zasady co w WEB (authPermissions.ts) i w firestore.rules
    val isAdmin = (currentEmail != null && currentEmail in adminEmails) ||
        (currentUid != null && household.ownerId == currentUid)

    // Mój profil: po e-mailu, po UID, a w ostateczności profil właściciela gospodarstwa
    val myProfile = profiles.find { it.email != null && it.email.equals(currentUser?.email, ignoreCase = true) }
        ?: profiles.find { !it.userId.isNullOrBlank() && it.userId == currentUid }
        ?: profiles.find { it.role == "owner" && household.ownerId.isNotBlank() && household.ownerId == currentUid }
        ?: profiles.find { p -> currentUser?.displayName?.let { dn -> p.displayNameClean.take(4).equals(dn.take(4), ignoreCase = true) } == true }
    val myProfileName = myProfile?.displayNameClean
        ?: currentUser?.displayName?.split(" ")?.firstOrNull()
        ?: "Przemek"
    val partnerProfileName = profiles.firstOrNull { it.id != myProfile?.id && !it.isChild && it.displayNameClean != myProfileName }
        ?.displayNameClean
        ?: "Partner"

    // Każdy przepis musi mieć autora — w sesji admina uzupełniamy brakujących autorów
    LaunchedEffect(isAdmin, householdId, currentUid) {
        if (isAdmin && currentUid != null) {
            repository.assignMissingRecipeAuthors(householdId, currentUid, myProfileName, currentEmail ?: "")
        }
    }

    // Uprawnienie do powiadomień (Android 13+)
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* wynik obsługuje system — przy odmowie zostaje baner w aplikacji */ }
    LaunchedEffect(Unit) {
        ShoppingNotificationHelper.initNotificationChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !ShoppingNotificationHelper.hasPermission(context)) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Obserwator wspólnej listy zakupów — działa na każdej zakładce (i w tle, dopóki
    // proces aplikacji żyje). Wykrywa produkty kupione lub dopisane przez innego domownika.
    var incomingShoppingNotification by remember { mutableStateOf<FamilyShoppingNotification?>(null) }
    val latestUid by rememberUpdatedState(currentUid)
    val latestMyName by rememberUpdatedState(myProfileName)
    val latestPartnerName by rememberUpdatedState(partnerProfileName)
    LaunchedEffect(householdId) {
        var previous: Map<String, ShoppingItem>? = null
        snapshotFlow { shoppingState }
            .filterNotNull()
            .filter { it.first == householdId }
            .collect { (_, list) ->
                val prev = previous
                previous = list.associateBy { it.id }
                if (prev == null) return@collect // pierwszy snapshot = stan bazowy, bez powiadomień

                fun isSelf(byId: String?, byName: String?): Boolean =
                    (!byId.isNullOrBlank() && byId == latestUid) ||
                        (byId.isNullOrBlank() && byName?.equals(latestMyName, ignoreCase = true) == true)

                val time = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
                val events = mutableListOf<FamilyShoppingNotification>()
                for (curr in list) {
                    val old = prev[curr.id]
                    if (old == null) {
                        if (!curr.checked && !curr.addedBy.isNullOrBlank() && !isSelf(curr.addedById, curr.addedBy)) {
                            events += FamilyShoppingNotification(
                                id = "add_${curr.id}", itemId = curr.id, itemName = curr.name,
                                amount = curr.amount, unit = curr.unit,
                                checkedBy = curr.addedBy ?: latestPartnerName, timeFormatted = time, isAdded = true
                            )
                        }
                    } else if (!old.checked && curr.checked && !isSelf(curr.checkedById, curr.checkedBy)) {
                        events += FamilyShoppingNotification(
                            id = "buy_${curr.id}", itemId = curr.id, itemName = curr.name,
                            amount = curr.amount, unit = curr.unit,
                            checkedBy = curr.checkedBy ?: latestPartnerName,
                            timeFormatted = curr.checkedAt?.takeLast(8)?.take(5) ?: time
                        )
                    }
                }
                if (events.isNotEmpty()) {
                    incomingShoppingNotification = events.first()
                    ShoppingNotificationHelper.showFamilyNotification(context, events)
                }
            }
    }

    // Automatyczna synchronizacja uprawnień Premium i oczyszczenie ról w bazie danych Firestore
    LaunchedEffect(householdId) {
        repository.syncPremiumAndSanitizeProfiles(householdId)
    }

    LaunchedEffect(currentUser, household, profiles) {
        val email = currentUser?.email ?: ""
        com.duodiet.app.data.remote.ApiClient.currentUserEmail = email
        val isPrem = household.isPremiumPlan ||
                profiles.any { it.hasPremium(household, email) } ||
                email.equals("przemyslawcioch@gmail.com", ignoreCase = true) ||
                email.equals("dot.piatka@gmail.com", ignoreCase = true)
        com.duodiet.app.data.remote.ApiClient.isCurrentUserPremium = isPrem
    }

    val settingsRepo = remember { AppSettingsRepository(context) }
    val geminiApiKey by settingsRepo.geminiApiKey.collectAsState()
    LaunchedEffect(geminiApiKey) {
        com.duodiet.app.data.remote.ApiClient.customApiKey = geminiApiKey
    }

    // Zakładka przetrwa obrót ekranu i odtworzenie aktywności
    val bottomScreens = remember { listOf(Screen.Planner, Screen.Recipes, Screen.Fridge, Screen.Shopping, Screen.Profiles) }
    var currentRoute by rememberSaveable { mutableStateOf(Screen.Planner.route) }
    val currentScreen: Screen = bottomScreens.firstOrNull { it.route == currentRoute } ?: Screen.Planner
    val navigateTo: (Screen) -> Unit = { currentRoute = it.route }
    var showAddPantryDialog by remember { mutableStateOf(false) }

    // Wstecz z innej zakładki wraca do Planera zamiast zamykać aplikację
    BackHandler(enabled = currentScreen != Screen.Planner) { navigateTo(Screen.Planner) }
    var showChatSheet by remember { mutableStateOf(false) }
    var showAccountModal by remember { mutableStateOf(false) }
    var showFridgeScanModal by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var settingsInitialTab by remember { mutableIntStateOf(0) }
    var chatInitialPrompt by remember { mutableStateOf("") }
    var selectedRecipe by remember { mutableStateOf<Recipe?>(null) }
    var editingProfile by remember { mutableStateOf<DietProfile?>(null) }
    var showAddRecipeDialog by remember { mutableStateOf(false) }
    var showAiRecipeImportDialog by remember { mutableStateOf(false) }
    var pendingRecipeDraft by remember { mutableStateOf<Recipe?>(null) }
    var editingRecipe by remember { mutableStateOf<Recipe?>(null) }
    var cookingRecipeId by remember { mutableStateOf<String?>(null) }
    var cookingRecipeFallback by remember { mutableStateOf<Recipe?>(null) }
    var cookingMealPlan by remember { mutableStateOf<MealPlan?>(null) }

    // Otwórz listę zakupów po kliknięciu powiadomienia
    LaunchedEffect(openShoppingRequest.value) {
        if (openShoppingRequest.value) {
            navigateTo(Screen.Shopping)
            openShoppingRequest.value = false
        }
    }

    // Zawsze pokazujemy najświeższą wersję przepisu (oceny/ulubione aktualizują się na żywo)
    val liveSelectedRecipe = selectedRecipe?.let { sel -> recipes.find { it.id == sel.id && sel.id.isNotBlank() } ?: sel }
    val cookingRecipe = cookingRecipeId?.let { id -> recipes.find { it.id == id } } ?: cookingRecipeFallback

    val rateRecipe: (Recipe, Int) -> Unit = { r, stars ->
        val uid = currentUid
        if (uid == null) {
            Toast.makeText(context, "Zaloguj się, aby ocenić przepis", Toast.LENGTH_SHORT).show()
        } else {
            coroutineScope.launch {
                when (val res = repository.rateRecipe(householdId, r.id, uid, stars)) {
                    is FirestoreRepository.RatingResult.Success ->
                        Toast.makeText(context, "Dziękujemy za ocenę: $stars ★", Toast.LENGTH_SHORT).show()
                    FirestoreRepository.RatingResult.AlreadyRated ->
                        Toast.makeText(context, "Ten przepis został już przez Ciebie oceniony", Toast.LENGTH_SHORT).show()
                    is FirestoreRepository.RatingResult.Error ->
                        Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val toggleFavorite: (Recipe) -> Unit = { r ->
        coroutineScope.launch { repository.setRecipeFavorite(householdId, r.id, !r.checkIsFavorite) }
    }

    val addIngredientsToShopping: (List<Ingredient>) -> Unit = { ingredients ->
        coroutineScope.launch {
            ingredients.forEach { ing ->
                repository.addShoppingItem(
                    householdId,
                    ShoppingItem(
                        name = ing.name, amount = ing.amount, unit = ing.unit,
                        addedBy = myProfileName, addedById = currentUid
                    )
                )
            }
        }
    }

    val planRecipe: (Recipe, String, String, String) -> Unit = { r, date, mealType, time ->
        coroutineScope.launch {
            repository.saveMealPlan(householdId, MealPlanFactory.fromRecipe(r, householdId, date, mealType, time, profiles))
            Toast.makeText(context, "Zaplanowano: ${r.title}", Toast.LENGTH_SHORT).show()
        }
    }

    // Oznaczenie porcji domownika jako zjedzonej / niezjedzonej
    val toggleEaten: (MealPlan, String) -> Unit = { plan, profileId ->
        if (plan.id.isBlank()) {
            Toast.makeText(context, "To przykładowy plan — zaplanuj własne danie", Toast.LENGTH_SHORT).show()
        } else {
            val now = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
            // Gdy plan był oznaczony jako zjedzony w całości, rozbijamy to na porcje
            val base = if (plan.isEaten) plan.portions.map { it.copy(isEaten = true) } else plan.portions
            val portions = base.map {
                if (it.profileId == profileId) {
                    val eaten = !it.isEaten
                    it.copy(isEaten = eaten, eatenAt = if (eaten) now else null)
                } else it
            }
            val nowEaten = portions.find { it.profileId == profileId }?.isEaten
                ?: (profileId !in plan.eatenProfileIds)
            val eatenIds = if (nowEaten) (plan.eatenProfileIds + profileId).distinct() else plan.eatenProfileIds - profileId
            val updated = plan.copy(
                portions = portions,
                eatenProfileIds = eatenIds,
                isEaten = portions.isNotEmpty() && portions.all { it.isEaten }
            )
            coroutineScope.launch { repository.saveMealPlan(householdId, updated) }
        }
    }

    // Konfiguracja Google Sign-In z Web Client ID z firebase-applet-config
    val gso = remember {
        GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken("103418306246-j11c96pvcadh0gsq765hj6rj1cl56qdp.apps.googleusercontent.com")
            .requestEmail()
            .build()
    }
    val googleSignInClient = remember { GoogleSignIn.getClient(context, gso) }

    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            val idToken = account.idToken
            if (idToken != null) {
                coroutineScope.launch {
                    val res = authRepository.signInWithGoogle(idToken)
                    if (res.isSuccess) {
                        Toast.makeText(context, "Zalogowano z Google! Baza zsynchronizowana.", Toast.LENGTH_SHORT).show()
                        showAccountModal = false
                    } else {
                        Toast.makeText(context, "Błąd logowania: ${res.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                    }
                }
            } else {
                Toast.makeText(context, "Brak tokenu Google", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "Google sign-in exception", e)
            Toast.makeText(context, "Google Sign-In: ${e.localizedMessage ?: "Błąd połączenia"}", Toast.LENGTH_LONG).show()
        }
    }

    Scaffold(
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Logo & App Name
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { navigateTo(Screen.Planner) }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Emerald600),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SoupKitchen,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "DuoDiet",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = Slate900
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = Emerald100
                                ) {
                                    Text(
                                        text = "AI",
                                        color = Emerald700,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (currentUser != null) (currentUser?.displayName ?: "Zalogowano") else "Tryb lokalny",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (currentUser != null) Emerald600 else Slate500
                            )
                        }
                    }

                    // Przycisk Profilu / Logowania z Google
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (currentUser != null && !currentUser!!.isAnonymous) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Slate50,
                                border = ButtonDefaults.outlinedButtonBorder(),
                                modifier = Modifier.clickable { showAccountModal = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (currentUser!!.photoUrl != null) {
                                        AsyncImage(
                                            model = currentUser!!.photoUrl,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(Emerald600),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = (currentUser!!.displayName ?: "U").take(1).uppercase(),
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = (currentUser!!.displayName?.split(" ")?.firstOrNull() ?: "Konto"),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Slate800
                                    )
                                }
                            }
                        } else {
                            FilledTonalButton(
                                onClick = { showAccountModal = true },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Emerald50,
                                    contentColor = Emerald700
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AccountCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Zaloguj Google",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        // Przycisk Ustawień i Pomiarów
                        IconButton(
                            onClick = {
                                settingsInitialTab = 0
                                showSettingsSheet = true
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = "Ustawienia i Postępy",
                                tint = Slate700,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                val uncheckedCount = shoppingItems.count { !it.checked }
                bottomScreens.forEach { screen ->
                    val isSelected = currentScreen == screen
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { navigateTo(screen) },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (screen == Screen.Shopping && uncheckedCount > 0) {
                                        Badge(containerColor = Emerald600) { Text(if (uncheckedCount > 99) "99+" else "$uncheckedCount") }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (isSelected) screen.selectedIcon else screen.unselectedIcon,
                                    contentDescription = screen.title
                                )
                            }
                        },
                        label = { Text(screen.title) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Emerald600,
                            selectedTextColor = Emerald600,
                            indicatorColor = Emerald600.copy(alpha = 0.12f)
                        )
                    )
                }
            }
        },
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Kontekstowy przycisk [+] zależny od aktualnej zakładki
                if (currentScreen == Screen.Recipes) {
                    FloatingActionButton(
                        onClick = {
                            pendingRecipeDraft = null
                            showAddRecipeDialog = true
                        },
                        containerColor = Teal600,
                        contentColor = Color.White,
                        shape = CircleShape,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Dodaj przepis",
                            modifier = Modifier.size(24.dp)
                        )
                    }
                } else if (currentScreen == Screen.Fridge) {
                    FloatingActionButton(
                        onClick = { showAddPantryDialog = true },
                        containerColor = Teal600,
                        contentColor = Color.White,
                        shape = CircleShape,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Dodaj produkt",
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                // Główny przycisk Asystenta Gemini AI
                FloatingActionButton(
                    onClick = {
                        chatInitialPrompt = ""
                        showChatSheet = true
                    },
                    containerColor = Emerald600,
                    contentColor = Color.White,
                    shape = CircleShape,
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = "Asystent Gemini AI",
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    ) { innerPadding ->
        val renderPlanner: @Composable () -> Unit = {
            PlannerScreen(
                profiles = profiles,
                myProfileId = myProfile?.id,
                recipes = recipes,
                weeklySchedule = weeklySchedule,
                mealPlans = mealPlans,
                pantryItems = pantryItems,
                settingsRepo = settingsRepo,
                drinkLogFlow = { profileId, date -> repository.getDrinkLogFlow(householdId, profileId, date) },
                onSaveDrinkLog = { log -> coroutineScope.launch { repository.saveDrinkLog(householdId, log) } },
                onUpdateProfile = { p -> coroutineScope.launch { repository.saveProfile(householdId, p) } },
                onPlanRecipe = { r, date, slot, time -> planRecipe(r, date, slot, time) },
                onToggleEaten = { plan, profileId -> toggleEaten(plan, profileId) },
                onDeletePlan = { plan -> coroutineScope.launch { repository.deleteMealPlan(householdId, plan.id) } },
                onOpenRecipe = { r -> selectedRecipe = r },
                onStartCooking = { plan -> cookingMealPlan = plan },
                onOpenAiChat = { prompt ->
                    chatInitialPrompt = prompt
                    showChatSheet = true
                },
                onSaveDayOverride = { dateStr, daySchedule ->
                    coroutineScope.launch {
                        val newOverrides = weeklySchedule.dateOverrides.toMutableMap()
                        newOverrides[dateStr] = daySchedule
                        val updated = weeklySchedule.copy(dateOverrides = newOverrides)
                        repository.saveWeeklySchedule(householdId, updated)
                    }
                },
                onSaveWeeklyTemplate = { newWeekly ->
                    coroutineScope.launch {
                        repository.saveWeeklySchedule(householdId, newWeekly)
                    }
                },
                onAddMissingToShoppingList = { missingNames ->
                    coroutineScope.launch {
                        missingNames.forEach { name ->
                            repository.addShoppingItem(
                                householdId,
                                ShoppingItem(
                                    name = name, amount = 1.0, unit = "szt", category = "other",
                                    addedBy = myProfileName, addedById = currentUid
                                )
                            )
                        }
                    }
                }
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentScreen) {
                Screen.Planner -> {
                    renderPlanner()
                }
                Screen.Recipes -> {
                    RecipesBookScreen(
                        recipes = recipes,
                        onSelectRecipe = { recipe -> selectedRecipe = recipe },
                        onAddRecipeClick = {
                            pendingRecipeDraft = null
                            showAddRecipeDialog = true
                        },
                        onAiImportClick = {
                            showAiRecipeImportDialog = true
                        },
                        onToggleFavorite = toggleFavorite,
                        authorLabelFor = { r -> r.visibleAuthorName(adminEmails) }
                    )
                }
                Screen.Fridge -> {
                    FridgePantryScreen(
                        items = pantryItems,
                        onScanFridgeClick = {
                            showFridgeScanModal = true
                        },
                        onSuggestMealsClick = {
                            val itemsList = pantryItems.joinToString(", ") { "${it.name} (${it.amount.toInt()} ${it.unit})" }
                            chatInitialPrompt = if (itemsList.isNotBlank()) {
                                "Zaproponuj 3 szybkie i zdrowe posiłki w jednym garnku z produktów, które mam w lodówce: $itemsList."
                            } else {
                                "Zaproponuj 3 szybkie i zdrowe posiłki w jednym garnku z produktów, które warto kupić."
                            }
                            showChatSheet = true
                        },
                        onAddItemClick = { showAddPantryDialog = true },
                        onDeleteItem = { id ->
                            coroutineScope.launch { repository.deletePantryItem(householdId, id) }
                        }
                    )
                }
                Screen.Shopping -> {
                    ShoppingListScreen(
                        items = shoppingItems,
                        incomingNotification = incomingShoppingNotification,
                        currentUserName = myProfileName,
                        currentUserId = currentUid ?: "user_me",
                        partnerName = partnerProfileName,
                        onToggleItem = { id, checked, checkedBy, checkedById ->
                            coroutineScope.launch {
                                repository.toggleShoppingItem(householdId, id, checked, checkedBy, checkedById)
                            }
                        },
                        onAddItem = { draft ->
                            coroutineScope.launch {
                                repository.addShoppingItem(
                                    householdId,
                                    draft.copy(addedBy = myProfileName, addedById = currentUid)
                                )
                            }
                        },
                        onClearCompleted = {
                            coroutineScope.launch {
                                shoppingItems.filter { it.checked }.forEach {
                                    repository.deleteShoppingItem(householdId, it.id)
                                }
                            }
                        }
                    )
                }
                Screen.Profiles -> {
                    ProfilesScreen(
                        profiles = profiles,
                        inviteCode = householdId,
                        household = household,
                        currentUserEmail = currentUser?.email,
                        onAddProfileClick = {
                            editingProfile = DietProfile(
                                householdId = householdId,
                                name = "",
                                gender = "female",
                                age = 30.0,
                                weight = 65.0,
                                height = 170.0,
                                targetKcal = 2000.0,
                                targetProtein = 120.0,
                                targetFat = 65.0,
                                targetCarbs = 230.0,
                                goal = "maintain",
                                activityLevel = "moderate"
                            )
                        },
                        onEditProfile = { profile ->
                            editingProfile = profile
                        },
                        onOpenSettings = { initialTab ->
                            settingsInitialTab = initialTab
                            showSettingsSheet = true
                        }
                    )
                }
                else -> {
                    renderPlanner()
                }
            }
        }

        if (showAddPantryDialog) {
            AddPantryItemDialog(
                onAdd = { item ->
                    coroutineScope.launch { repository.addPantryItem(householdId, item) }
                    showAddPantryDialog = false
                },
                onDismiss = { showAddPantryDialog = false }
            )
        }

        // Asystent AI Sheet
        if (showChatSheet) {
            GeminiChatSheet(
                initialPrompt = chatInitialPrompt,
                onDismiss = { showChatSheet = false }
            )
        }

        // Skaner AI Lodówki / Zdjęć
        if (showFridgeScanModal) {
            FridgeScanModal(
                onDismiss = { showFridgeScanModal = false },
                onAddProductsToPantry = { products ->
                    coroutineScope.launch {
                        products.forEach { prodName ->
                            val cat = when {
                                prodName.contains("jaj", ignoreCase = true) || prodName.contains("mlek", ignoreCase = true) || prodName.contains("ser", ignoreCase = true) || prodName.contains("jogurt", ignoreCase = true) -> "dairy_eggs"
                                prodName.contains("kurczak", ignoreCase = true) || prodName.contains("wołowin", ignoreCase = true) || prodName.contains("mięs", ignoreCase = true) -> "meat_fish"
                                prodName.contains("ryż", ignoreCase = true) || prodName.contains("makaron", ignoreCase = true) || prodName.contains("kasz", ignoreCase = true) -> "grains_pasta"
                                prodName.contains("oliw", ignoreCase = true) || prodName.contains("olej", ignoreCase = true) || prodName.contains("masł", ignoreCase = true) -> "fats_sauces"
                                else -> "veggies_fruits"
                            }
                            repository.addPantryItem(
                                householdId = householdId,
                                item = PantryItem(
                                    name = prodName,
                                    amount = 1.0,
                                    unit = "szt",
                                    category = cat
                                )
                            )
                        }
                    }
                }
            )
        }

        // Modal Zarządzania Kontem & Gospodarstwem Domowym
        if (showAccountModal) {
            AccountModal(
                currentUser = currentUser,
                currentHouseholdId = householdId,
                onSignInGoogleClick = {
                    val act = context as? Activity
                    if (act != null) {
                        coroutineScope.launch {
                            Toast.makeText(context, "Logowanie z Google...", Toast.LENGTH_SHORT).show()
                            val res = authRepository.signInWithGoogleWeb(act)
                            if (res.isSuccess) {
                                Toast.makeText(context, "Zalogowano pomyślnie z Google!", Toast.LENGTH_SHORT).show()
                                showAccountModal = false
                            } else {
                                Log.w("MainActivity", "Web OAuth nie powiodło się, próbuję Play Services", res.exceptionOrNull())
                                googleSignInLauncher.launch(googleSignInClient.signInIntent)
                            }
                        }
                    } else {
                        googleSignInLauncher.launch(googleSignInClient.signInIntent)
                    }
                },
                onSignInAnonymousClick = {
                    coroutineScope.launch {
                        val res = authRepository.signInAnonymously()
                        if (res.isSuccess) {
                            Toast.makeText(context, "Połączono w sesji z Firestore!", Toast.LENGTH_SHORT).show()
                            showAccountModal = false
                        } else {
                            Toast.makeText(context, "Błąd: ${res.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                },
                onSignOutClick = {
                    authRepository.signOut()
                    Toast.makeText(context, "Wylogowano", Toast.LENGTH_SHORT).show()
                },
                onConnectHouseholdId = { newHhId ->
                    authRepository.setManualHouseholdId(newHhId)
                    if (currentUser != null) {
                        coroutineScope.launch {
                            authRepository.syncUserHousehold(currentUser!!)
                        }
                    }
                },
                onDismiss = { showAccountModal = false },
                onOpenSettings = { initialTab ->
                    showAccountModal = false
                    settingsInitialTab = initialTab
                    showSettingsSheet = true
                }
            )
        }

        // Sheet Ustawień, API, Powiadomień i Pomiarów Postępów
        if (showSettingsSheet) {
            SettingsAndProgressSheet(
                householdId = householdId,
                profiles = profiles,
                measurements = measurements,
                settingsRepo = settingsRepo,
                household = household,
                currentUserEmail = currentUser?.email,
                onSaveMeasurement = { meas ->
                    coroutineScope.launch {
                        repository.saveBodyMeasurement(householdId, meas)
                        val profileToUpdate = profiles.firstOrNull { it.id == meas.profileId } ?: profiles.firstOrNull()
                        if (profileToUpdate != null && meas.weightKg > 0.0) {
                            repository.saveProfile(householdId, profileToUpdate.copy(weight = meas.weightKg))
                        }
                    }
                },
                onDeleteMeasurement = { id ->
                    coroutineScope.launch {
                        repository.deleteBodyMeasurement(householdId, id)
                    }
                },
                onDismiss = { showSettingsSheet = false },
                initialTab = settingsInitialTab,
                onUpdateProfile = { updated ->
                    coroutineScope.launch {
                        repository.saveProfile(householdId, updated)
                    }
                }
            )
        }

        // Szczegóły wybranego przepisu
        liveSelectedRecipe?.let { recipe ->
            RecipeDetailSheet(
                recipe = recipe,
                onDismiss = { selectedRecipe = null },
                onToggleFavorite = toggleFavorite,
                authorLabel = recipe.visibleAuthorName(adminEmails),
                canEdit = recipe.canBeEditedBy(currentUid, isAdmin),
                onEdit = { r ->
                    editingRecipe = r
                    selectedRecipe = null
                },
                currentUserId = currentUid,
                onRate = rateRecipe,
                onStartCooking = { r ->
                    cookingRecipeId = r.id.takeIf { it.isNotBlank() }
                    cookingRecipeFallback = r
                    selectedRecipe = null
                },
                onAddToMealPlan = { r, date, mealType, time -> planRecipe(r, date, mealType, time) },
                onCookWithAi = { prompt ->
                    chatInitialPrompt = prompt
                    showChatSheet = true
                },
                onAddIngredientsToShopping = { r ->
                    addIngredientsToShopping(r.ingredients)
                    Toast.makeText(context, "Dodano składniki do listy zakupów!", Toast.LENGTH_SHORT).show()
                }
            )
        }

        // Tryb gotowania (z przepisu lub z planera)
        if (cookingRecipe != null || cookingMealPlan != null) {
            val plan = cookingMealPlan
            CookingModeScreen(
                recipe = cookingRecipe ?: plan?.recipeId?.let { id -> recipes.find { it.id == id } },
                mealPlan = plan,
                profiles = profiles,
                currentUserId = currentUid,
                onDismiss = {
                    cookingRecipeId = null
                    cookingRecipeFallback = null
                    cookingMealPlan = null
                },
                onRate = rateRecipe,
                onAddToShopping = addIngredientsToShopping,
                onSaveLiveChanges = if (plan != null && plan.id.isNotBlank()) { ingredients, portions ->
                    coroutineScope.launch {
                        repository.saveMealPlan(householdId, plan.copy(baseIngredients = ingredients, portions = portions))
                    }
                } else null,
                onFinish = { portions ->
                    if (plan != null && plan.id.isNotBlank()) {
                        val now = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
                        coroutineScope.launch {
                            repository.saveMealPlan(
                                householdId,
                                plan.copy(isEaten = true, portions = portions.map { it.copy(isEaten = true, eatenAt = now) })
                            )
                        }
                    }
                }
            )
        }

        // Modal importu przepisu z AI (ze zdjęcia książki, zrzutu ekranu lub tekstu)
        if (showAiRecipeImportDialog) {
            AiRecipeImportDialog(
                profiles = profiles,
                onRecipeParsed = { draft ->
                    pendingRecipeDraft = draft
                    showAiRecipeImportDialog = false
                    showAddRecipeDialog = true
                },
                onDismiss = { showAiRecipeImportDialog = false }
            )
        }

        // Dialog dodawania/edycji przepisu (z pre-fill z AI, stoperem i polami do edycji przed zapisem)
        if (showAddRecipeDialog) {
            AddRecipeDialog(
                initialRecipe = pendingRecipeDraft,
                onAiImportClick = {
                    showAddRecipeDialog = false
                    showAiRecipeImportDialog = true
                },
                onSave = { newRecipe ->
                    // Każdy nowy przepis ma autora — zalogowanego użytkownika
                    val withAuthor = newRecipe.copy(
                        id = "",
                        authorId = currentUid ?: "",
                        authorName = myProfileName,
                        authorEmail = currentUser?.email
                    )
                    coroutineScope.launch {
                        repository.saveRecipe(householdId, withAuthor)
                        Toast.makeText(context, "Zapisano przepis: ${newRecipe.title}!", Toast.LENGTH_SHORT).show()
                        pendingRecipeDraft = null
                        showAddRecipeDialog = false
                    }
                },
                onDismiss = {
                    pendingRecipeDraft = null
                    showAddRecipeDialog = false
                }
            )
        }

        // Edycja istniejącego przepisu (admin: wszystkie, pozostali: tylko własne)
        editingRecipe?.let { original ->
            AddRecipeDialog(
                initialRecipe = original,
                isEditMode = true,
                onSave = { updated ->
                    if (!original.canBeEditedBy(currentUid, isAdmin)) {
                        Toast.makeText(context, "Możesz edytować tylko własne przepisy", Toast.LENGTH_LONG).show()
                        editingRecipe = null
                        return@AddRecipeDialog
                    }
                    // Id i autor pozostają bez zmian, nawet gdy edytuje administrator
                    val toSave = updated.copy(
                        id = original.id,
                        authorId = original.authorId.ifBlank { currentUid ?: "" },
                        authorName = original.authorName ?: myProfileName,
                        authorEmail = original.authorEmail ?: currentUser?.email
                    )
                    coroutineScope.launch {
                        repository.saveRecipe(householdId, toSave)
                        Toast.makeText(context, "Zaktualizowano przepis: ${toSave.title}", Toast.LENGTH_SHORT).show()
                        editingRecipe = null
                        selectedRecipe = toSave
                    }
                },
                onDismiss = { editingRecipe = null }
            )
        }

        // Dialog edycji/dodawania profilu domownika
        editingProfile?.let { profile ->
            ProfileEditDialog(
                profile = profile,
                household = household,
                currentUserEmail = currentUser?.email,
                onSave = { updated ->
                    coroutineScope.launch {
                        repository.saveProfile(householdId, updated)
                        Toast.makeText(context, "Zapisano profil ${updated.displayNameClean}!", Toast.LENGTH_SHORT).show()
                        editingProfile = null
                    }
                },
                onDelete = { toDelete ->
                    coroutineScope.launch {
                        repository.deleteProfile(householdId, toDelete.id)
                        Toast.makeText(context, "Usunięto profil ${toDelete.displayNameClean}", Toast.LENGTH_SHORT).show()
                        editingProfile = null
                    }
                },
                onDismiss = { editingProfile = null }
            )
        }
    }
}
