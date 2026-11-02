package com.duodiet.app.ui.utils

data class PresetRecipeImage(
    val id: String,
    val label: String,
    val emoji: String,
    val url: String,
    val tags: List<String>
)

object CulinaryImageUtils {

    val PRESET_RECIPE_IMAGES = listOf(
        PresetRecipeImage(
            id = "curry_rice",
            label = "Aromatyczne Curry z ryżem i ziołami",
            emoji = "🍛",
            url = "https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=1200&q=80",
            tags = listOf("curry", "kurkuma", "ryż", "gulasz", "chilli", "stew", "imbir", "indyjskie", "bakłażan")
        ),
        PresetRecipeImage(
            id = "chicken_bowl",
            label = "Grillowany kurczak z warzywami i kaszą",
            emoji = "🥗",
            url = "https://images.unsplash.com/photo-1543339308-43e59d6b73a6?auto=format&fit=crop&w=1200&q=80",
            tags = listOf("kurczak", "pierś z kurczaka", "chicken", "indyk", "drób", "bowl", "miska", "kasza", "komosa", "batat", "batatem", "bbq")
        ),
        PresetRecipeImage(
            id = "asian_stirfry",
            label = "Wok / stir-fry z warzywami i makaronem ryżowym",
            emoji = "🥢",
            url = "https://images.unsplash.com/photo-1512058564366-18510be2db19?auto=format&fit=crop&w=1200&q=80",
            tags = listOf("tofu", "bób", "koreańsku", "stirfry", "wok", "azjatyckie", "sojowy", "makaron ryżowy", "sezam", "warzywa na patelnię")
        ),
        PresetRecipeImage(
            id = "pasta_bolognese",
            label = "Makaron z sosem pomidorowym / bolognese",
            emoji = "🍝",
            url = "https://images.unsplash.com/photo-1621996346565-e3d5d6281774?auto=format&fit=crop&w=1200&q=80",
            tags = listOf("makaron", "pasta", "spaghetti", "bolognese", "penne", "tagliatelle", "pomidorowy", "mięso mielone")
        ),
        PresetRecipeImage(
            id = "salmon",
            label = "Pieczony Łosoś z warzywami na talerzu",
            emoji = "🐟",
            url = "https://images.unsplash.com/photo-1467003909585-2f8a72700288?auto=format&fit=crop&w=1200&q=80",
            tags = listOf("łosoś", "salmon", "ryba", "dorsz", "pstrąg", "fish", "asparagus", "szparagi")
        ),
        PresetRecipeImage(
            id = "steak_beef",
            label = "Soczysty stek wołowy / chilli con carne",
            emoji = "🥩",
            url = "https://images.unsplash.com/photo-1544025162-d76694265947?auto=format&fit=crop&w=1200&q=80",
            tags = listOf("chilli", "con carne", "wołowina", "stek", "steak", "beef", "polędwica", "rostbef", "pieczeń", "mięso")
        ),
        PresetRecipeImage(
            id = "shakshuka",
            label = "Szakszuka z jajkami i pomidorami",
            emoji = "🍳",
            url = "https://images.unsplash.com/photo-1590412200988-a436970781fa?auto=format&fit=crop&w=1200&q=80",
            tags = listOf("szakszuka", "shakshuka", "jajka", "eggs", "jajecznica", "omlet", "sadzone", "pomidory", "papryka")
        ),
        PresetRecipeImage(
            id = "soup_cream",
            label = "Aksamitna zupa krem z dyni / warzyw",
            emoji = "🍲",
            url = "https://images.unsplash.com/photo-1547592166-23ac45744acd?auto=format&fit=crop&w=1200&q=80",
            tags = listOf("zupa", "soup", "krem", "dynia", "dyniowa", "pomidorowa", "kremowa", "pestki", "marchewkowa")
        ),
        PresetRecipeImage(
            id = "pancakes",
            label = "Puszyste naleśniki z owocami i miodem",
            emoji = "🥞",
            url = "https://images.unsplash.com/photo-1528207776546-365bb710ee93?auto=format&fit=crop&w=1200&q=80",
            tags = listOf("naleśniki", "pancakes", "placuszki", "omlet na słodko", "gofry", "owoce", "jagody", "borówki")
        ),
        PresetRecipeImage(
            id = "oatmeal_berries",
            label = "Pożywna owsianka z owocami jagodowymi",
            emoji = "🥣",
            url = "https://images.unsplash.com/photo-1517673132405-a56a62b18caf?auto=format&fit=crop&w=1200&q=80",
            tags = listOf("owsianka", "oatmeal", "porridge", "jaglanka", "chia", "płatki", "jogurt", "maliny")
        ),
        PresetRecipeImage(
            id = "fresh_salad",
            label = "Świeża sałatka śródziemnomorska",
            emoji = "🥗",
            url = "https://images.unsplash.com/photo-1512621776951-a57141f2eefd?auto=format&fit=crop&w=1200&q=80",
            tags = listOf("sałatka", "salad", "sałata", "cezara", "grecka", "feta", "oliwki", "ogórek", "pomidor")
        ),
        PresetRecipeImage(
            id = "risotto",
            label = "Kremowe risotto z grzybami i parmezanem",
            emoji = "🍚",
            url = "https://images.unsplash.com/photo-1633964913295-ceb43826e7c9?auto=format&fit=crop&w=1200&q=80",
            tags = listOf("risotto", "ryż", "pieczarki", "grzyby", "parmezan", "kremowe")
        ),
        PresetRecipeImage(
            id = "tacos_wrap",
            label = "Tacos z warzywami i limonką",
            emoji = "🌮",
            url = "https://images.unsplash.com/photo-1565299585323-38d6b0865b47?auto=format&fit=crop&w=1200&q=80",
            tags = listOf("tacos", "tortilla", "wrap", "burrito", "quesadilla", "meksykańskie")
        ),
        PresetRecipeImage(
            id = "avocado_toast",
            label = "Tost z awokado i jajkiem poche",
            emoji = "🥑",
            url = "https://images.unsplash.com/photo-1525351484163-7529414344d8?auto=format&fit=crop&w=1200&q=80",
            tags = listOf("tost", "kanapka", "awokado", "avocado", "chleb", "sandwich", "jajko")
        ),
        PresetRecipeImage(
            id = "cottage_bowl",
            label = "Twaróg / serek z owocami i orzechami",
            emoji = "🥣",
            url = "https://images.unsplash.com/photo-1488477181946-6428a0291777?auto=format&fit=crop&w=1200&q=80",
            tags = listOf("twaróg", "serek", "cottage", "skyr", "jogurt", "orzechy", "miód")
        )
    )

    fun getRecipeImageUrl(
        title: String,
        category: String = "",
        ingredients: List<String> = emptyList(),
        customImageUrl: String? = null
    ): String {
        val trimmed = customImageUrl?.trim()
        if (!trimmed.isNullOrBlank() &&
            !trimmed.startsWith("data:image/svg") &&
            (trimmed.startsWith("http://") || trimmed.startsWith("https://") || trimmed.startsWith("data:image/jpeg") || trimmed.startsWith("data:image/png"))
        ) {
            return trimmed
        }

        val searchCorpus = ("$title $category " + ingredients.joinToString(" ")).lowercase()

        var bestMatch = PRESET_RECIPE_IMAGES.first()
        var maxScore = -1

        for (preset in PRESET_RECIPE_IMAGES) {
            var score = 0
            for (tag in preset.tags) {
                if (searchCorpus.contains(tag.lowercase())) {
                    score += 3
                }
            }
            if (category.equals(preset.id, ignoreCase = true)) {
                score += 2
            }
            if (score > maxScore) {
                maxScore = score
                bestMatch = preset
            }
        }

        return bestMatch.url
    }
}
