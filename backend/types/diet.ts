export type MealCategory = 'breakfast' | 'lunch' | 'dinner' | 'snack';

/**
 * Zunifikowana taksonomia kategorii produktów spożywczych (spójna w całej aplikacji:
 * lodówka, baza produktów, przepisy, lista zakupów, paragon, terminy ważności).
 */
export type GroceryCategory =
  | 'dairy_eggs'      // Nabiał i jaja
  | 'meat_fish'       // Mięso i ryby (przechowywane w lodówce)
  | 'veggies_fruits'  // Warzywa i owoce
  | 'bread_bakery'    // Pieczywo i wypieki
  | 'dry_grains'      // Produkty suche i sypkie (spiżarnia)
  | 'canned_jars'     // Konserwy, słoiki i przetwory (fabrycznie zamknięte)
  | 'fats_sauces'     // Tłuszcze i sosy
  | 'frozen'          // Mrożonki
  | 'sweets_snacks'   // Słodycze i przekąski
  // Aliasty kompatybilności wstecznej
  | 'produce'
  | 'dairy_meat'
  | 'fats_spices'
  | 'other';

export type DietGoal = 'cut' | 'maintain' | 'bulk';

export interface FoodProduct {
  id: string;
  name: string;
  brand?: string;
  barcode?: string; // Kod kreskowy EAN-13, EAN-8, UPC
  category: GroceryCategory;
  servingSizeGrams?: number;
  kcalPer100g: number;
  proteinPer100g: number;
  animalProteinPer100g?: number; // Białko zwierzęce
  plantProteinPer100g?: number;  // Białko roślinne
  fatPer100g: number;
  saturatedFatPer100g?: number;  // Kwasy tłuszczowe nasycone
  monounsaturatedFatPer100g?: number; // Jednonienasycone
  polyunsaturatedFatPer100g?: number; // Wielonienasycone
  carbsPer100g: number;
  netCarbsPer100g?: number;      // Węglowodany netto
  sugarsPer100g?: number;        // Cukry
  cholesterolPer100g?: number;   // Cholesterol (mg)
  fiberPer100g?: number;         // Błonnik
  saltPer100g?: number;          // Sól (g)
  imageUrl?: string;             // Zoptymalizowane zdjęcie produktu 1200x1200px (kwadrat)
  nutritionLabelImageUrl?: string; // Zdjęcie etykiety wartości odżywczych/składu
  ingredients?: string;          // Lista składników
  allergens?: string[];          // Alergeny
  tags?: string[];               // Tagi (np. wysokobiałkowe, wegańskie, bezcukrowe)
  ingredientAnalysis?: IngredientAnalysis; // Analiza zdrowotna AI (Zdrowe Zakupy)
  ratings?: Record<string, number>; // Oceny użytkowników 1-10 { [userId]: score } (jeden użytkownik jeden głos)
  averageRating?: number; // Średnia ocena w skali 1-10
  ratingsCount?: number; // Łączna liczba oddanych ocen
  householdId?: string;
  isCustom?: boolean;
  notes?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface DietProfile {
  id: string;
  householdId: string;
  name: string;
  role?: 'owner' | 'partner' | 'child' | 'parent' | 'other';
  email?: string;
  userId?: string;
  photoURL?: string;
  avatarUrl?: string;
  gender: 'male' | 'female' | 'other';
  age: number;
  weight: number;
  height: number;
  targetKcal: number;
  targetProtein: number;
  targetFat: number;
  targetCarbs: number;
  goal: DietGoal;
  activityLevel: string;
  avatarColor: string;
  isChild?: boolean;
  allergies?: string[];
  notes?: string;
  // Privacy settings between partners
  hideWeightFromPartner?: boolean;
  hideMeasurementsFromPartner?: boolean;
  hideWeightLogsFromPartner?: boolean;
  hideCaloriesFromPartner?: boolean;
}

export type Profile = DietProfile;

export const MASTER_ADMIN_EMAIL = 'przemyslawcioch@gmail.com';

export interface Household {
  id: string;
  name: string;
  ownerId: string;
  memberIds: string[];
  invitedEmails?: string[];
  inviteCode: string;
  premiumEmails?: string[]; // List of user emails who have been granted Premium AI access
  adminEmails?: string[];   // List of delegated admin emails
  createdAt?: any;
  updatedAt?: any;
}

export interface Ingredient {
  name: string;
  amount: number;
  unit: string;
  kcal: number;
  protein: number;
  fat: number;
  carbs: number;
  category: GroceryCategory;
  ratings?: Record<string, number>; // Oceny składnika 1-10 (jeden użytkownik jeden głos)
  averageRating?: number; // Średnia 1-10
  ratingsCount?: number;
}

export interface MacroSummary {
  kcal: number;
  protein: number;
  fat: number;
  carbs: number;
}

export interface CustomAddon {
  name: string;
  amount: number;
  unit: string;
  kcal: number;
  protein: number;
  fat: number;
  carbs: number;
  reason?: string;
}

export interface PortionInstruction {
  profileId: string;
  profileName: string;
  percentage: number;
  portionGramsDesc: string;
  customAddons: CustomAddon[];
  finalKcal: number;
  finalProtein: number;
  finalFat: number;
  finalCarbs: number;
  isEaten?: boolean;
  eatenAt?: string | null;
}

export interface RecipeCollection {
  id: string;
  householdId: string;
  name: string;
  icon?: string;
  color?: string;
  description?: string;
  createdAt?: any;
}

export interface Recipe {
  id: string;
  householdId: string;
  title: string;
  category: MealCategory;
  prepTime: number;
  servings: number;
  ingredients: Ingredient[];
  instructions: string[];
  stepImages?: (string | null)[]; // Opcjonalne zdjęcia do poszczególnych kroków przygotowania
  baseMacros: MacroSummary;
  potSummary?: string;
  imageUrl?: string | null;
  imageSource?: 'user' | 'ai' | null; // Flaga: czy zdjęcie wgrane przez użytkownika, czy wygenerowane przez AI
  visualTheme?: string | null;
  authorId: string;
  authorName?: string;
  isPublic?: boolean;
  likesCount?: number;
  ratings?: Record<string, number>; // Oceny użytkowników 1-10: { [userId]: score } (jeden użytkownik jeden głos)
  averageRating?: number; // Średnia ocen w skali 1-10 (np. 8.5)
  ratingsCount?: number; // Łączna liczba oddanych głosów
  tags?: string[];
  isFavorite?: boolean;
  dietaryTypes?: string[]; // np. 'vegan', 'vegetarian', 'high_protein', 'lactose_free', 'gluten_free', 'low_carb', 'meat', 'fish'
  collections?: string[]; // IDs or names of custom collections (e.g. 'Weekly Favorites', 'Quick Dinners')
  // Statistics on recipe consumption
  eatenCountTotal?: number; // Łączna liczba przygotowań i zjedzeń dania w rodzinie
  eatenCountPerProfile?: Record<string, number>; // Ile razy dana osoba zjadła ten przepis { [profileId]: count }
  globalEatenCount?: number; // Globalna liczba zjedzeń przez wszystkich użytkowników (np. 84 razy)
  createdAt?: any;
  updatedAt?: any;
}

export interface MealPlan {
  id: string;
  householdId: string;
  recipeId?: string; // Identyfikator powiązanego przepisu
  date: string; // YYYY-MM-DD
  mealType: MealCategory;
  recipeTitle: string;
  baseIngredients: Ingredient[];
  portions: PortionInstruction[];
  instructions: string[];
  stepImages?: (string | null)[];
  potSummary: string;
  imageUrl?: string | null;
  visualTheme?: string | null;
  overrides?: Record<string, string>; // klucz to profileId, wartość to alternatywny recipeId
  portionRatios?: Record<string, number>; // proporcje porcji w garnku { [profileId]: percentage 0-100 }
  isEaten?: boolean;
  eatenAt?: string | null;
  eatenProfileIds?: string[];
  ingredientsDeductedFromFridge?: boolean; // Składniki zdjęte z lodówki po pierwszym zjedzeniu
  scheduledTime?: string; // np. "13:30" - godzina powiadomienia i posiłku
  notificationSent?: boolean;
  createdAt?: any;
}

export interface ShoppingItem {
  id: string;
  householdId: string;
  name: string;
  amount: number;
  unit: string;
  category: GroceryCategory;
  checked: boolean;
  occurrencesCount?: number;
  occurrenceNote?: string;
  addedBy?: string;
  checkedBy?: string; // Display name of family member who checked the item
  checkedById?: string; // UID of user who checked it
  checkedAt?: any; // Timestamp when checked
  createdAt?: any;
}

export interface WeightLog {
  id: string;
  householdId: string;
  profileId: string;
  date: string; // YYYY-MM-DD
  weight: number;
  notes?: string;
  createdAt?: any;
}

export interface Substitution {
  originalIngredient: string;
  replacementIngredient: string;
  reason: string;
  kcalDifference: number;
  proteinDifference: number;
}

export interface OptimizationResult {
  summary: string;
  deltaKcal: number;
  deltaProtein: number;
  deltaFat: number;
  deltaCarbs: number;
  substitutions: Substitution[];
  updatedIngredients: Ingredient[];
  newBaseMacros: MacroSummary;
}

export interface AdaptationResult {
  trendAnalysis: string;
  weeklyChangeKg: number;
  isPlateau: boolean;
  isTooFast: boolean;
  suggestedAdjustmentKcal: number;
  newTargetKcal: number;
  newMacros: {
    protein: number;
    fat: number;
    carbs: number;
  };
  rationalePoints: string[];
}

export type ExpenseCategory =
  | 'food_groceries'    // Żywność i napoje
  | 'cleaning_home'     // Chemia gospodarcza i sprzątanie
  | 'cosmetics_hygiene' // Kosmetyki i higiena osobista
  | 'pharmacy_health'   // Leki, witaminy i apteka
  | 'pets'              // Karma i akcesoria dla zwierząt
  | 'home_appliances'   // Drobne AGD, tekstylia i dom
  | 'other';            // Inne wydatki niespożywcze

export interface ReceiptItem {
  id: string;
  name: string;
  price: number; // PLN
  amount: number;
  unit: string;
  isFood: boolean;
  expenseCategory: ExpenseCategory;
  groceryCategory?: GroceryCategory; // produce, dairy_meat, dry_grains, fats_spices, other
  estimatedDaysFresh?: number; // szacowana liczba dni przydatności w lodówce
  expirationDate?: string; // YYYY-MM-DD wyliczona data przydatności do spożycia
  selectedForFridge?: boolean;
}

export interface ReceiptRecord {
  id: string;
  householdId: string;
  storeName: string; // np. Biedronka, Lidl, Dino, Rossmann, Carrefour
  date: string; // YYYY-MM-DD
  totalAmount: number; // PLN
  foodAmount: number; // PLN na żywność
  nonFoodAmount: number; // PLN na niespożywcze (chemia, higiena, inne)
  items: ReceiptItem[];
  imageUrl?: string;
  notes?: string;
  scannedBy?: string;
  createdAt?: any;
}

export interface PantryItem {
  id: string;
  householdId: string;
  name: string;
  amount: number;
  unit: string;
  category: GroceryCategory;
  addedFromReceiptId?: string;
  expiresAt?: string; // YYYY-MM-DD
  barcode?: string;
  brand?: string;
  imageUrl?: string;
  kcalPer100g?: number;
  proteinPer100g?: number;
  fatPer100g?: number;
  saturatedFatPer100g?: number;
  carbsPer100g?: number;
  sugarsPer100g?: number;
  fiberPer100g?: number;
  saltPer100g?: number;
  ingredients?: string;
  allergens?: string[];
  tags?: string[];
  nutriScore?: string;
  createdAt?: any;
}

export interface IngredientAnalysis {
  healthScore: number; // Ocena w skali 1-10 (gdzie 10 to najzdrowszy)
  additives: Array<{
    name: string; // np. "E250", "Aspartam", "Syrop glukozowo-fruktozowy"
    riskLevel: 'LOW' | 'MEDIUM' | 'HIGH'; // Do sterowania kolorami w UI
    description: string; // Zwięzłe wyjaśnienie wpływu na zdrowie (max 10 słów)
  }>;
  keyBenefits: string[]; // np. ["Brak cukru dodanego", "Wysoka zawartość błonnika"]
  warnings: string[]; // np. ["Zawiera tłuszcze utwardzone", "Wysoki indeks glikemiczny"]
  summary: string; // Jedno, krótkie zdanie podsumowujące produkt
}

