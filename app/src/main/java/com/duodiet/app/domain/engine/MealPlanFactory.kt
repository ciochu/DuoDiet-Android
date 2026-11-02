package com.duodiet.app.domain.engine

import com.duodiet.app.data.model.DietProfile
import com.duodiet.app.data.model.MealPlan
import com.duodiet.app.data.model.PortionInstruction
import com.duodiet.app.data.model.Recipe

/** Pory posiłków zgodne z harmonogramem dnia (DaySchedule). */
enum class MealSlot(val key: String, val label: String, val emoji: String) {
    BREAKFAST("breakfast", "Śniadanie", "🍳"),
    LUNCH("lunch", "II śniadanie", "🥪"),
    DINNER("dinner", "Obiad", "🍲"),
    SNACK("snack", "Podwieczorek", "🍎"),
    SUPPER("supper", "Kolacja", "🥗");

    companion object {
        fun fromKey(key: String?): MealSlot? = entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
    }
}

object MealPlanFactory {

    /**
     * Tworzy plan posiłku z przepisu — porcje dzielone proporcjonalnie do dziennego celu kcal domowników.
     */
    fun fromRecipe(
        recipe: Recipe,
        householdId: String,
        date: String,
        mealType: String,
        time: String,
        profiles: List<DietProfile>
    ): MealPlan {
        val totalKcal = profiles.sumOf { it.targetKcal }.takeIf { it > 0 } ?: 2000.0
        val portions = profiles.map { p ->
            val pct = if (profiles.size > 1) (p.targetKcal / totalKcal) * 100.0 else 100.0
            val portionGrams = (recipe.servings * 250.0 * (pct / 100.0)).toInt()
            PortionInstruction(
                profileId = p.id,
                profileName = p.displayNameClean,
                percentage = pct,
                portionGramsDesc = "$portionGrams g z garnka",
                finalKcal = recipe.baseMacros.kcal * pct / 100.0,
                finalProtein = recipe.baseMacros.protein * pct / 100.0,
                finalFat = recipe.baseMacros.fat * pct / 100.0,
                finalCarbs = recipe.baseMacros.carbs * pct / 100.0
            )
        }
        return MealPlan(
            householdId = householdId,
            recipeId = recipe.id.ifBlank { null },
            date = date,
            mealType = mealType,
            recipeTitle = recipe.title,
            baseIngredients = recipe.ingredients,
            instructions = recipe.instructions,
            stepImages = recipe.stepImages,
            potSummary = recipe.potSummary ?: "Wspólny garnek: ${recipe.title}",
            imageUrl = recipe.imageUrl,
            scheduledTime = time,
            portions = portions
        )
    }
}
