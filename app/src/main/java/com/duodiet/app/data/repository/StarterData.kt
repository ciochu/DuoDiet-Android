package com.duodiet.app.data.repository

import com.duodiet.app.data.model.*
import com.duodiet.app.domain.engine.PotCalculator

object StarterData {

    fun getStarterProfiles(householdId: String): List<DietProfile> {
        return listOf(
            DietProfile(
                id = "profile_przemek",
                householdId = householdId,
                name = "Przemek",
                email = "przemyslawcioch@gmail.com",
                role = "owner",
                isPremium = true,
                planTier = "premium",
                gender = "male",
                age = 32.0,
                weight = 84.5,
                height = 184.0,
                targetKcal = 2800.0,
                targetProtein = 175.0,
                targetFat = 85.0,
                targetCarbs = 330.0,
                goal = "bulk",
                activityLevel = "Trening siłowy 4x w tyg + 8k kroków",
                avatarColor = "emerald",
                allowPartnerViewMeasurements = true,
                allowPartnerEditMeasurements = true,
                allowPartnerViewPhotos = true
            ),
            DietProfile(
                id = "profile_dorota",
                householdId = householdId,
                name = "Dorota",
                email = "dot.piatka@gmail.com",
                role = "partner",
                isPremium = true,
                planTier = "premium",
                gender = "female",
                age = 29.0,
                weight = 63.2,
                height = 168.0,
                targetKcal = 1800.0,
                targetProtein = 120.0,
                targetFat = 55.0,
                targetCarbs = 205.0,
                goal = "cut",
                activityLevel = "Pilates 3x w tyg + praca biurowa",
                avatarColor = "teal",
                allowPartnerViewMeasurements = true,
                allowPartnerEditMeasurements = true,
                allowPartnerViewPhotos = true
            )
        )
    }

    fun getStarterRecipes(householdId: String): List<Recipe> {
        return listOf(
            Recipe(
                id = "recipe_chilli_con_carne",
                householdId = householdId,
                title = "Aromatyczne Chilli con Carne w Jednym Garnku",
                category = "dinner",
                prepTime = 35,
                servings = 2,
                ingredients = listOf(
                    Ingredient(name = "Mielona wołowina 10%", amount = 400.0, unit = "g", kcal = 680.0, protein = 84.0, fat = 38.0, carbs = 0.0, category = "meat_fish"),
                    Ingredient(name = "Czerwona fasola (odsączona)", amount = 240.0, unit = "g", kcal = 240.0, protein = 18.0, fat = 2.0, carbs = 36.0, category = "canned_jars"),
                    Ingredient(name = "Pomidory krojone w puszce", amount = 400.0, unit = "g", kcal = 96.0, protein = 4.8, fat = 0.8, carbs = 16.0, category = "canned_jars"),
                    Ingredient(name = "Cebula czerwona i czosnek", amount = 150.0, unit = "g", kcal = 60.0, protein = 2.0, fat = 0.4, carbs = 12.0, category = "veggies_fruits"),
                    Ingredient(name = "Oliwa z oliwek", amount = 15.0, unit = "ml", kcal = 132.0, protein = 0.0, fat = 15.0, carbs = 0.0, category = "fats_sauces")
                ),
                instructions = listOf(
                    "Podsmaż posiekaną cebulę i czosnek na oliwie w dużym garnku.",
                    "Dodaj mieloną wołowinę i smaż do zrumienienia.",
                    "Wlej pomidory z puszki, dodaj przyprawy (kmin rzymski, chilli, wędzona papryka) i duś 20 minut.",
                    "Na koniec dodaj przepłukaną fasolę i gotuj jeszcze 5 minut."
                ),
                baseMacros = MacroSummary(kcal = 1208.0, protein = 108.8, fat = 56.2, carbs = 64.0),
                potSummary = "Cały garnek: 1208 kcal, 109g białka, 56g tłuszczu, 64g węglowodanów",
                tags = listOf("Wysokobiałkowe", "Jednogarnkowe", "Szybki obiad")
            ),
            Recipe(
                id = "recipe_curry_kurczak",
                householdId = householdId,
                title = "Kremowe Curry z Kurczakiem i Warzywami",
                category = "dinner",
                prepTime = 25,
                servings = 2,
                ingredients = listOf(
                    Ingredient(name = "Pierś z kurczaka", amount = 450.0, unit = "g", kcal = 450.0, protein = 96.0, fat = 6.0, carbs = 0.0, category = "meat_fish"),
                    Ingredient(name = "Mleczko kokosowe light", amount = 200.0, unit = "ml", kcal = 140.0, protein = 2.0, fat = 12.0, carbs = 4.0, category = "fats_sauces"),
                    Ingredient(name = "Mieszanka warzyw (cukinia, papryka)", amount = 300.0, unit = "g", kcal = 90.0, protein = 4.0, fat = 0.6, carbs = 16.0, category = "veggies_fruits"),
                    Ingredient(name = "Pasta curry i imbir", amount = 30.0, unit = "g", kcal = 45.0, protein = 1.0, fat = 2.0, carbs = 6.0, category = "fats_sauces")
                ),
                instructions = listOf(
                    "Podgrzej pastę curry na dnie garnka.",
                    "Dodaj pokrojoną w kostkę pierś z kurczaka i smaż 5 minut.",
                    "Wrzuć warzywa, zalej mleczkiem kokosowym i duś na małym ogniu 12 minut."
                ),
                baseMacros = MacroSummary(kcal = 725.0, protein = 103.0, fat = 20.6, carbs = 26.0),
                potSummary = "Cały garnek: 725 kcal, 103g białka, 21g tłuszczu, 26g węglowodanów",
                tags = listOf("Keto friendly", "Bez glutenu", "Jednogarnkowe")
            )
        )
    }

    fun getStarterMealPlan(householdId: String, profiles: List<DietProfile>): MealPlan {
        val recipe = getStarterRecipes(householdId).first()
        val portions = PotCalculator.calculatePotPortions(profiles, recipe.ingredients)
        return MealPlan(
            id = "plan_today",
            householdId = householdId,
            recipeId = recipe.id,
            date = "2026-11-01",
            mealType = "dinner",
            recipeTitle = recipe.title,
            baseIngredients = recipe.ingredients,
            portions = portions,
            instructions = recipe.instructions,
            potSummary = recipe.potSummary ?: "",
            scheduledTime = "14:00"
        )
    }

    fun getStarterMeasurements(householdId: String, profiles: List<DietProfile>): List<BodyMeasurement> {
        val pId = profiles.firstOrNull()?.id ?: "profile_przemek"
        val pName = profiles.firstOrNull()?.name ?: "Przemek"
        return listOf(
            BodyMeasurement(
                id = "meas_starter_1",
                householdId = householdId,
                profileId = pId,
                profileName = pName,
                date = "2026-10-02",
                weightKg = 87.2,
                waistCm = 89.0,
                chestCm = 106.0,
                hipsCm = 101.0,
                bicepsCm = 37.5,
                thighCm = 60.0,
                bodyFatPercent = 19.5,
                notes = "Początek diety w parze DuoDiet. Pomiar na czczo po przebudzeniu."
            ),
            BodyMeasurement(
                id = "meas_starter_2",
                householdId = householdId,
                profileId = pId,
                profileName = pName,
                date = "2026-11-02",
                weightKg = 84.5,
                waistCm = 84.5,
                chestCm = 105.0,
                hipsCm = 98.0,
                bicepsCm = 38.0,
                thighCm = 58.5,
                bodyFatPercent = 16.8,
                notes = "Miesiąc wspólnych posiłków! Obwód pasa spadł o 4.5 cm, siła bez zmian."
            )
        )
    }
}
