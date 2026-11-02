package com.duodiet.app.data.repository

import android.content.Context
import android.util.Log
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.text.Normalizer
import java.util.concurrent.TimeUnit

/** Pozycja lokalnego indeksu — tylko kod (ID) i nazwa, aby oszczędzać dane i pamięć. */
data class OffProductRef(val code: String, val name: String)

/** Szczegóły produktu pobierane z API dopiero po wybraniu podpowiedzi. */
data class OffProductDetails(
    val code: String,
    val name: String,
    val brand: String?,
    val imageUrl: String?,
    val kcalPer100g: Double?,
    val proteinPer100g: Double?,
    val fatPer100g: Double?,
    val carbsPer100g: Double?,
    val category: String
)

/**
 * Podpowiedzi produktów z Open Food Facts (world.openfoodfacts.net).
 *
 * - Na urządzeniu przechowywany jest wyłącznie indeks {kod, nazwa} (plik JSON w filesDir).
 * - Indeks jest zasilany listą popularnych produktów w Polsce (raz na 14 dni)
 *   oraz wynikami wyszukiwań wpisywanych przez użytkownika.
 * - Wyszukiwanie zdalne prosi API tylko o pola code/product_name i jest ograniczane
 *   (limit OFF: 10 zapytań wyszukiwania na minutę).
 * - Pełne dane (marka, zdjęcie, makro na 100 g) pobierane są dopiero po wyborze produktu.
 */
class OpenFoodFactsSuggestRepository private constructor(private val context: Context) {

    companion object {
        private const val TAG = "OffSuggest"
        private const val PRIMARY_URL = "https://world.openfoodfacts.net"
        private const val FALLBACK_URL = "https://world.openfoodfacts.org"
        private const val INDEX_FILE = "off_product_index.json"
        private const val PREFS = "off_suggest_prefs"
        private const val KEY_LAST_SEED = "last_seed_ms"
        private const val SEED_INTERVAL_MS = 14L * 24 * 60 * 60 * 1000
        private const val SEED_PAGES = 5
        private const val SEED_PAGE_SIZE = 200
        private const val MAX_INDEX_SIZE = 20_000
        private const val MAX_REMOTE_SEARCHES_PER_MINUTE = 8
        private const val USER_AGENT = "DuoDiet Android/1.0"

        @Volatile private var instance: OpenFoodFactsSuggestRepository? = null

        fun get(context: Context): OpenFoodFactsSuggestRepository =
            instance ?: synchronized(this) {
                instance ?: OpenFoodFactsSuggestRepository(context.applicationContext).also { instance = it }
            }

        fun normalize(text: String): String =
            Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
                .replace(Regex("\\p{Mn}+"), "")
                .replace('ł', 'l')
                .replace(Regex("[^a-z0-9 ]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val mutex = Mutex()
    private var loaded = false
    private val index = LinkedHashMap<String, OffProductRef>()       // code -> ref
    private val normalizedNames = HashMap<String, String>()          // code -> nazwa znormalizowana
    private val searchedQueries = HashSet<String>()
    private val remoteSearchTimestamps = ArrayDeque<Long>()

    private val indexFile get() = File(context.filesDir, INDEX_FILE)
    private val prefs get() = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private suspend fun ensureLoaded() = mutex.withLock {
        if (loaded) return@withLock
        withContext(Dispatchers.IO) {
            try {
                if (indexFile.exists()) {
                    val arr = JsonParser.parseString(indexFile.readText()).asJsonArray
                    arr.forEach { el ->
                        val pair = el.asJsonArray
                        addToIndex(OffProductRef(pair[0].asString, pair[1].asString))
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Nie udało się wczytać indeksu produktów: ${e.message}")
            }
        }
        loaded = true
    }

    private fun addToIndex(ref: OffProductRef): Boolean {
        if (ref.code.isBlank() || ref.name.isBlank() || index.containsKey(ref.code)) return false
        if (index.size >= MAX_INDEX_SIZE) {
            val oldest = index.keys.first()
            index.remove(oldest)
            normalizedNames.remove(oldest)
        }
        index[ref.code] = ref
        normalizedNames[ref.code] = normalize(ref.name)
        return true
    }

    private suspend fun persist() = withContext(Dispatchers.IO) {
        try {
            val snapshot = mutex.withLock { index.values.toList() }
            val arr = JsonArray()
            snapshot.forEach { ref ->
                arr.add(JsonArray().apply { add(ref.code); add(ref.name) })
            }
            val tmp = File(context.filesDir, "$INDEX_FILE.tmp")
            tmp.writeText(arr.toString())
            tmp.renameTo(indexFile)
        } catch (e: Exception) {
            Log.w(TAG, "Nie udało się zapisać indeksu produktów: ${e.message}")
        }
    }

    /** Jednorazowe (co 14 dni) pobranie nazw i kodów popularnych produktów w Polsce. */
    suspend fun seedIfStale() {
        ensureLoaded()
        val last = prefs.getLong(KEY_LAST_SEED, 0L)
        if (System.currentTimeMillis() - last < SEED_INTERVAL_MS && index.isNotEmpty()) return
        var added = 0
        for (page in 1..SEED_PAGES) {
            val json = getJson("/api/v2/search") { url ->
                url.addQueryParameter("countries_tags_en", "poland")
                    .addQueryParameter("fields", "code,product_name,product_name_pl")
                    .addQueryParameter("sort_by", "unique_scans_n")
                    .addQueryParameter("page_size", SEED_PAGE_SIZE.toString())
                    .addQueryParameter("page", page.toString())
            } ?: break
            val refs = parseRefs(json)
            if (refs.isEmpty()) break
            mutex.withLock { refs.forEach { if (addToIndex(it)) added++ } }
        }
        if (added > 0) persist()
        prefs.edit().putLong(KEY_LAST_SEED, System.currentTimeMillis()).apply()
        Log.d(TAG, "Indeks produktów OFF: dodano $added, razem ${index.size}")
    }

    /** Natychmiastowe podpowiedzi z pamięci urządzenia. */
    suspend fun localSuggestions(query: String, limit: Int = 8): List<OffProductRef> {
        ensureLoaded()
        val q = normalize(query)
        if (q.isEmpty()) return emptyList()
        val tokens = q.split(' ')
        return mutex.withLock {
            index.values.mapNotNull { ref ->
                val name = normalizedNames[ref.code] ?: return@mapNotNull null
                val words = name.split(' ')
                if (!tokens.all { t -> words.any { it.startsWith(t) } }) return@mapNotNull null
                var score = 0
                if (name.startsWith(q)) score += 100
                if (words.firstOrNull()?.startsWith(tokens.first()) == true) score += 40
                score -= name.length / 4
                ref to score
            }
                .sortedByDescending { it.second }
                .map { it.first }
                // Ta sama nazwa różnych producentów — pokazujemy raz
                .distinctBy { normalizedNames[it.code]?.replace(" ", "") }
                .take(limit)
        }
    }

    /**
     * Wyszukiwanie w API OFF (tylko nazwy + kody). Wyniki trafiają do lokalnego indeksu.
     * Zwraca pustą listę, gdy zapytanie było już wykonane lub przekroczono limit zapytań.
     */
    suspend fun remoteSearch(query: String, pageSize: Int = 20): List<OffProductRef> {
        ensureLoaded()
        val q = normalize(query)
        if (q.length < 3) return emptyList()
        val allowed = mutex.withLock {
            if (!searchedQueries.add(q)) return@withLock false
            val now = System.currentTimeMillis()
            while (remoteSearchTimestamps.isNotEmpty() && now - remoteSearchTimestamps.first() > 60_000) {
                remoteSearchTimestamps.removeFirst()
            }
            if (remoteSearchTimestamps.size >= MAX_REMOTE_SEARCHES_PER_MINUTE) {
                searchedQueries.remove(q)
                false
            } else {
                remoteSearchTimestamps.addLast(now)
                true
            }
        }
        if (!allowed) return emptyList()

        val json = getJson("/cgi/search.pl") { url ->
            url.addQueryParameter("search_terms", query.trim())
                .addQueryParameter("search_simple", "1")
                .addQueryParameter("action", "process")
                .addQueryParameter("json", "1")
                .addQueryParameter("lc", "pl")
                .addQueryParameter("page_size", pageSize.toString())
                .addQueryParameter("fields", "code,product_name,product_name_pl")
        } ?: run {
            mutex.withLock { searchedQueries.remove(q) }
            return emptyList()
        }
        val refs = parseRefs(json)
        val added = mutex.withLock { refs.count { addToIndex(it) } }
        if (added > 0) persist()
        return refs
    }

    /** Pełne szczegóły produktu — pobierane dopiero po wybraniu podpowiedzi. */
    suspend fun fetchDetails(code: String): OffProductDetails? {
        val json = getJson("/api/v2/product/$code") { url ->
            url.addQueryParameter(
                "fields",
                "code,product_name,product_name_pl,brands,image_front_small_url,image_url,nutriments,categories_tags"
            )
        } ?: return null
        val p = json.getAsJsonObject("product") ?: return null
        val n = p.getAsJsonObject("nutriments")
        fun nut(key: String): Double? = n?.get(key)?.takeIf { !it.isJsonNull }?.let {
            runCatching { it.asDouble }.getOrNull()
        }
        val categories = p.getAsJsonArray("categories_tags")?.mapNotNull { runCatching { it.asString }.getOrNull() } ?: emptyList()
        return OffProductDetails(
            code = code,
            name = p.str("product_name_pl") ?: p.str("product_name") ?: index[code]?.name ?: code,
            brand = p.str("brands")?.split(',')?.firstOrNull()?.trim(),
            imageUrl = p.str("image_front_small_url") ?: p.str("image_url"),
            kcalPer100g = nut("energy-kcal_100g"),
            proteinPer100g = nut("proteins_100g"),
            fatPer100g = nut("fat_100g"),
            carbsPer100g = nut("carbohydrates_100g"),
            category = mapCategory(categories)
        )
    }

    private fun JsonObject.str(key: String): String? =
        get(key)?.takeIf { !it.isJsonNull }?.let { runCatching { it.asString }.getOrNull() }?.trim()?.takeIf { it.isNotEmpty() }

    private fun parseRefs(json: JsonObject): List<OffProductRef> =
        json.getAsJsonArray("products")?.mapNotNull { el ->
            val o = el.asJsonObject
            val code = o.str("code") ?: return@mapNotNull null
            val name = o.str("product_name_pl") ?: o.str("product_name") ?: return@mapNotNull null
            OffProductRef(code, name)
        } ?: emptyList()

    private suspend fun getJson(
        path: String,
        params: (okhttp3.HttpUrl.Builder) -> okhttp3.HttpUrl.Builder
    ): JsonObject? = withContext(Dispatchers.IO) {
        for (base in listOf(PRIMARY_URL, FALLBACK_URL)) {
            try {
                val url = params("$base$path".toHttpUrl().newBuilder()).build()
                val builder = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json")
                // Środowisko .net (staging) wymaga podstawowego uwierzytelnienia off:off
                if (base.contains("openfoodfacts.net")) builder.header("Authorization", "Basic b2ZmOm9mZg==")
                client.newCall(builder.build()).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string() ?: return@use
                        return@withContext JsonParser.parseString(body).asJsonObject
                    } else {
                        Log.w(TAG, "OFF $base$path -> HTTP ${resp.code}")
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "OFF $base$path niedostępne: ${e.message}")
            }
        }
        null
    }

    private fun mapCategory(tags: List<String>): String {
        val t = tags.joinToString(" ")
        return when {
            listOf("frozen").any { it in t } -> "frozen"
            listOf("dairies", "milks", "cheeses", "yogurts", "eggs").any { it in t } -> "dairy_eggs"
            listOf("meats", "fishes", "poultry", "seafood", "sausages").any { it in t } -> "meat_fish"
            listOf("fruits", "vegetables").any { it in t } -> "veggies_fruits"
            listOf("breads", "bakery", "pastries").any { it in t } -> "bread_bakery"
            listOf("canned", "jams", "pickles").any { it in t } -> "canned_jars"
            listOf("fats", "oils", "sauces", "condiments", "butters").any { it in t } -> "fats_sauces"
            listOf("snacks", "sweets", "chocolates", "confectioneries", "biscuits").any { it in t } -> "sweets_snacks"
            listOf("cereals", "pastas", "rices", "flours", "legumes", "groats").any { it in t } -> "dry_grains"
            else -> "other"
        }
    }
}
