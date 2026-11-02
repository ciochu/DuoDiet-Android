package com.duodiet.app.domain.engine

import com.duodiet.app.data.model.CustomAddon
import com.duodiet.app.data.model.DietProfile
import com.duodiet.app.data.model.Ingredient
import com.duodiet.app.data.model.PortionInstruction
import kotlin.math.roundToInt

object PotCalculator {

    /**
     * Oblicza proporcje porcji z jednego wspólnego garnka dla wszystkich domowników
     * oraz wylicza personalne wyrównywacze makro (np. dodatek oliwy, skyra, ryżu).
     */
    fun calculatePotPortions(
        profiles: List<DietProfile>,
        ingredients: List<Ingredient>,
        mealFraction: Double = 0.35 // domyślnie obiad to ~35% dziennego zapotrzebowania
    ): List<PortionInstruction> {
        if (profiles.isEmpty() || ingredients.isEmpty()) return emptyList()

        // 1. Zsumuj bazowe makroskładniki całego garnka
        var potKcal = 0.0
        var potProtein = 0.0
        var potFat = 0.0
        var potCarbs = 0.0
        var potTotalWeightGrams = 0.0

        for (ing in ingredients) {
            potKcal += ing.kcal
            potProtein += ing.protein
            potFat += ing.fat
            potCarbs += ing.carbs
            if (ing.unit.lowercase() in listOf("g", "ml", "gram", "gramów")) {
                potTotalWeightGrams += ing.amount
            } else {
                potTotalWeightGrams += ing.amount * 100.0 // szacunek wagi
            }
        }

        // 2. Wylicz docelowe kalorie z tego posiłku dla każdego profilu
        val targetMealKcals = profiles.map { it.targetKcal * mealFraction }
        val sumTargetKcals = targetMealKcals.sum()

        // 3. Oblicz proporcję każdego domownika
        return profiles.mapIndexed { index, profile ->
            val ratio = if (sumTargetKcals > 0) targetMealKcals[index] / sumTargetKcals else (1.0 / profiles.size)
            val percentage = (ratio * 100.0 * 10.0).roundToInt() / 10.0

            val baseKcal = potKcal * ratio
            val baseProtein = potProtein * ratio
            val baseFat = potFat * ratio
            val baseCarbs = potCarbs * ratio
            val memberGramWeight = (potTotalWeightGrams * ratio).roundToInt()

            // 4. Wylicz wyrównywacze (Equalizers)
            val addons = mutableListOf<CustomAddon>()
            val targetProteinForMeal = profile.targetProtein * mealFraction
            val proteinDeficit = targetProteinForMeal - baseProtein

            if (proteinDeficit > 12.0) {
                // Brakuje białka -> dodatek skyru lub odżywki białkowej
                val skyrGrams = ((proteinDeficit / 12.0) * 100.0).roundToInt()
                addons.add(
                    CustomAddon(
                        name = "Skyr naturalny / serek proteinowy",
                        amount = skyrGrams.toDouble(),
                        unit = "g",
                        kcal = skyrGrams * 0.65,
                        protein = proteinDeficit,
                        fat = skyrGrams * 0.0,
                        carbs = skyrGrams * 0.04,
                        reason = "Wyrównanie białka (+${proteinDeficit.roundToInt()}g)"
                    )
                )
            }

            val targetFatForMeal = profile.targetFat * mealFraction
            val fatDeficit = targetFatForMeal - baseFat
            if (fatDeficit > 8.0) {
                // Brakuje zdrowych tłuszczów -> dodatek oliwy z oliwek lub pestek
                val oliveMl = (fatDeficit / 0.92).roundToInt()
                addons.add(
                    CustomAddon(
                        name = "Oliwa z oliwek na talerz",
                        amount = oliveMl.toDouble(),
                        unit = "ml",
                        kcal = oliveMl * 8.84,
                        protein = 0.0,
                        fat = fatDeficit,
                        carbs = 0.0,
                        reason = "Wyrównanie zdrowych kwasów tłuszczowych"
                    )
                )
            }

            val addedKcal = addons.sumOf { it.kcal }
            val addedProtein = addons.sumOf { it.protein }
            val addedFat = addons.sumOf { it.fat }
            val addedCarbs = addons.sumOf { it.carbs }

            PortionInstruction(
                profileId = profile.id,
                profileName = profile.name,
                percentage = percentage,
                portionGramsDesc = "Nałóż ok. ${memberGramWeight}g z garnka ($percentage%)",
                customAddons = addons,
                finalKcal = (baseKcal + addedKcal).roundToInt().toDouble(),
                finalProtein = (baseProtein + addedProtein).roundToInt().toDouble(),
                finalFat = (baseFat + addedFat).roundToInt().toDouble(),
                finalCarbs = (baseCarbs + addedCarbs).roundToInt().toDouble()
            )
        }
    }
}
