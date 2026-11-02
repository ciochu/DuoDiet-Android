import { Recipe, Ingredient, MealCategory, MacroSummary } from '../types/diet';
import { suggestCategoryForProduct } from './productTaxonomy';
import { STARTER_FOOD_PRODUCTS } from './productDatabaseService';

export interface RawJsonIngredient {
  nazwa?: string;
  name?: string;
  ilosc?: number | string;
  amount?: number | string;
  quantity?: number | string;
  jednostka?: string;
  unit?: string;
  kcal?: number;
  kalorie?: number;
  bialko?: number;
  protein?: number;
  tluszcze?: number;
  fat?: number;
  weglowodany?: number;
  carbs?: number;
  kategoria?: string;
  category?: string;
}

export interface RawJsonRecipe {
  id?: string;
  nazwa?: string;
  title?: string;
  name?: string;
  liczba_porcji?: number | string;
  servings?: number | string;
  porcje?: number | string;
  czas_przygotowania_minuty?: number | string;
  czas_przygotowania?: number | string;
  prep_time_minutes?: number | string;
  prepTime?: number | string;
  tagi?: string[];
  tags?: string[];
  makroskladniki?: {
    kalorie?: number | string;
    kcal?: number | string;
    calories?: number | string;
    bialko?: number | string;
    protein?: number | string;
    weglowodany?: number | string;
    carbs?: number | string;
    tluszcze?: number | string;
    fat?: number | string;
  };
  macros?: {
    kcal?: number | string;
    protein?: number | string;
    carbs?: number | string;
    fat?: number | string;
  };
  baseMacros?: {
    kcal?: number | string;
    protein?: number | string;
    carbs?: number | string;
    fat?: number | string;
  };
  skladniki?: (RawJsonIngredient | string)[];
  ingredients?: (RawJsonIngredient | string)[];
  kroki?: string[] | string;
  instructions?: string[] | string;
  steps?: string[] | string;
  kategoria?: string;
  category?: string;
  zdjecie?: string;
  imageUrl?: string;
}

export interface ParseResult {
  validRecipes: Recipe[];
  errors: string[];
  warnings: string[];
  rawCount: number;
}

// Clean cite annotations like [cite: 21] or [cite: 21, 22] from string
export function cleanCitations(text: string): string {
  if (!text) return '';
  return text.replace(/\s*\[cite:\s*[^\]]+\]/gi, '').trim();
}

// Determine meal category from tags, name, or explicit category
export function inferMealCategory(tags: string[], title: string, explicitCat?: string): MealCategory {
  const norm = (explicitCat || '').toLowerCase().trim();
  if (norm === 'breakfast' || norm === 'śniadanie' || norm === 'sniadanie') return 'breakfast';
  if (norm === 'lunch') return 'lunch';
  if (norm === 'dinner' || norm === 'obiad' || norm === 'kolacja') return 'dinner';
  if (norm === 'snack' || norm === 'deser' || norm === 'przekąska' || norm === 'przekaska') return 'snack';

  const combined = [...tags.map((t) => t.toLowerCase()), title.toLowerCase()].join(' ');

  if (combined.includes('śniadanie') || combined.includes('sniadanie') || combined.includes('omlet') || combined.includes('owsianka') || combined.includes('jajecznica')) {
    return 'breakfast';
  }
  if (combined.includes('deser') || combined.includes('przekąska') || combined.includes('przekaska') || combined.includes('pudding') || combined.includes('koktajl') || combined.includes('smoothie') || combined.includes('ciasto') || combined.includes('muffink')) {
    return 'snack';
  }
  if (combined.includes('lunch') || combined.includes('sałatka') || combined.includes('salatka') || combined.includes('kanapka') || combined.includes('wrap') || combined.includes('tortilla')) {
    return 'lunch';
  }
  if (combined.includes('obiad') || combined.includes('zupa') || combined.includes('gulasz') || combined.includes('curry') || combined.includes('pieczeń') || combined.includes('kolacja')) {
    return 'dinner';
  }

  return 'dinner';
}

// Extract dietary type badges from tags and ingredients
export function inferDietaryTypes(tags: string[], ingredients: { name: string }[]): string[] {
  const types = new Set<string>();
  const combinedTags = tags.map((t) => t.toLowerCase().trim());
  const allText = [...combinedTags, ...ingredients.map((i) => i.name.toLowerCase())].join(' ');

  // Vegan
  if (combinedTags.some((t) => t.includes('wegań') || t.includes('wegan') || t.includes('vegan'))) {
    types.add('vegan');
  }
  // Vegetarian
  if (combinedTags.some((t) => t.includes('wegetar') || t.includes('vege') || t.includes('vegetarian'))) {
    types.add('vegetarian');
  }
  // High protein
  if (combinedTags.some((t) => t.includes('wysokobiałkow') || t.includes('wysokobialkow') || t.includes('białkow') || t.includes('protein'))) {
    types.add('high_protein');
  }
  // Gluten free
  if (combinedTags.some((t) => t.includes('bez glutenu') || t.includes('bezgluten') || t.includes('gluten free') || t.includes('gluten-free'))) {
    types.add('gluten_free');
  }
  // Lactose free
  if (combinedTags.some((t) => t.includes('bez laktozy') || t.includes('bezlaktoz') || t.includes('lactose free'))) {
    types.add('lactose_free');
  }
  // Low carb / keto
  if (combinedTags.some((t) => t.includes('keto') || t.includes('low carb') || t.includes('low-carb') || t.includes('niskowęglowodanow'))) {
    types.add('low_carb');
  }
  // Poultry
  if (allText.includes('kurczak') || allText.includes('indyk') || allText.includes('drób') || allText.includes('drob')) {
    types.add('poultry');
  }
  // Meat
  if (allText.includes('wołowin') || allText.includes('wieprzowin') || allText.includes('mięso') || allText.includes('schab') || allText.includes('boczek')) {
    types.add('meat');
  }
  // Fish
  if (allText.includes('ryba') || allText.includes('łosoś') || allText.includes('losos') || allText.includes('dorsz') || allText.includes('tuńczyk') || allText.includes('krewetk')) {
    types.add('fish');
  }

  return Array.from(types);
}

// Infer visual theme
export function inferVisualTheme(title: string, tags: string[]): string {
  const norm = (title + ' ' + tags.join(' ')).toLowerCase();
  if (norm.includes('sałatk') || norm.includes('salatk')) return 'salad';
  if (norm.includes('pudding') || norm.includes('deser') || norm.includes('chia') || norm.includes('mango') || norm.includes('ciast')) return 'dessert';
  if (norm.includes('curry')) return 'curry';
  if (norm.includes('makaron') || norm.includes('pasta') || norm.includes('spaghetti')) return 'pasta';
  if (norm.includes('zupa') || norm.includes('krem')) return 'soup';
  if (norm.includes('ryba') || norm.includes('łosoś') || norm.includes('losos') || norm.includes('dorsz')) return 'fish';
  if (norm.includes('kurczak') || norm.includes('indyk') || norm.includes('drób')) return 'chicken';
  if (norm.includes('omlet') || norm.includes('jaj') || norm.includes('owsiank')) return 'breakfast';
  return 'dinner';
}

// Helper to look up product macros in catalog or estimate
function estimateIngredientMacros(name: string, amount: number, unit: string) {
  const normName = name.toLowerCase().trim();
  // Standardize amount in grams
  let grams = amount;
  const normUnit = (unit || 'g').toLowerCase().trim();

  if (normUnit === 'kg') grams = amount * 1000;
  else if (normUnit === 'ml') grams = amount; // approximate 1ml = 1g for liquids
  else if (normUnit === 'l') grams = amount * 1000;
  else if (normUnit === 'łyżka' || normUnit === 'lyzka') grams = amount * 15;
  else if (normUnit === 'łyżeczka' || normUnit === 'lyzeczka') grams = amount * 5;
  else if (normUnit === 'szczypta') grams = amount * 1;
  else if (normUnit === 'szt.' || normUnit === 'szt' || normUnit === 'sztuka') {
    if (normName.includes('ogórek') || normName.includes('ogorek')) grams = amount * 180;
    else if (normName.includes('jajo') || normName.includes('jajko')) grams = amount * 60;
    else if (normName.includes('jabłko') || normName.includes('jablko')) grams = amount * 180;
    else if (normName.includes('banan')) grams = amount * 120;
    else grams = amount * 100;
  }

  // Look up in STARTER_FOOD_PRODUCTS
  const matchedProduct = STARTER_FOOD_PRODUCTS.find((p) => {
    const pName = p.name.toLowerCase();
    return normName.includes(pName) || pName.includes(normName);
  });

  if (matchedProduct) {
    const ratio = grams / 100;
    return {
      kcal: Math.round(matchedProduct.kcalPer100g * ratio),
      protein: Math.round(matchedProduct.proteinPer100g * ratio * 10) / 10,
      fat: Math.round(matchedProduct.fatPer100g * ratio * 10) / 10,
      carbs: Math.round(matchedProduct.carbsPer100g * ratio * 10) / 10,
      category: matchedProduct.category,
    };
  }

  // Default fallback estimation
  const cat = suggestCategoryForProduct(name);
  if (normUnit === 'szczypta' || normName.includes('sól') || normName.includes('pieprz')) {
    return { kcal: 2, protein: 0, fat: 0, carbs: 0, category: cat };
  }

  // Generic estimation based on category
  const ratio = grams / 100;
  let kcal = Math.round(ratio * 70);
  let protein = Math.round(ratio * 2 * 10) / 10;
  let fat = Math.round(ratio * 2 * 10) / 10;
  let carbs = Math.round(ratio * 10 * 10) / 10;

  if (cat === 'meat_fish') {
    kcal = Math.round(ratio * 140);
    protein = Math.round(ratio * 22 * 10) / 10;
    fat = Math.round(ratio * 5 * 10) / 10;
    carbs = 0;
  } else if (cat === 'fats_sauces') {
    kcal = Math.round(ratio * 800);
    protein = 0;
    fat = Math.round(ratio * 90 * 10) / 10;
    carbs = 0;
  } else if (cat === 'dry_grains' || cat === 'bread_bakery') {
    kcal = Math.round(ratio * 340);
    protein = Math.round(ratio * 10 * 10) / 10;
    fat = Math.round(ratio * 3 * 10) / 10;
    carbs = Math.round(ratio * 68 * 10) / 10;
  }

  return { kcal, protein, fat, carbs, category: cat };
}

/**
 * Main parser: takes a raw JSON string and safely turns it into valid DuoDiet Recipe objects.
 */
export function parseRecipesFromJson(
  jsonText: string,
  householdId: string = 'hh_global',
  authorId: string = 'admin',
  authorName: string = 'Administrator'
): ParseResult {
  const errors: string[] = [];
  const warnings: string[] = [];
  const validRecipes: Recipe[] = [];

  let parsedData: any;
  try {
    // Clean potential UTF-8 BOM or markdown code blocks
    let cleaned = jsonText.trim();
    if (cleaned.startsWith('```json')) {
      cleaned = cleaned.replace(/^```json/, '').replace(/```$/, '').trim();
    } else if (cleaned.startsWith('```')) {
      cleaned = cleaned.replace(/^```/, '').replace(/```$/, '').trim();
    }
    parsedData = JSON.parse(cleaned);
  } catch (err: any) {
    errors.push(`Niepoprawny format składni JSON: ${err?.message || 'Błąd parsowania tekstu'}`);
    return { validRecipes: [], errors, warnings, rawCount: 0 };
  }

  // Extract recipes list from various possible JSON structures
  let rawList: any[] = [];
  if (Array.isArray(parsedData)) {
    rawList = parsedData;
  } else if (parsedData && Array.isArray(parsedData.przepisy)) {
    rawList = parsedData.przepisy;
  } else if (parsedData && Array.isArray(parsedData.recipes)) {
    rawList = parsedData.recipes;
  } else if (parsedData && typeof parsedData === 'object' && (parsedData.nazwa || parsedData.title)) {
    rawList = [parsedData];
  } else {
    errors.push('W strukturze JSON nie znaleziono listy przepisów ("przepisy" lub "recipes" lub tablicy obiektów).');
    return { validRecipes: [], errors, warnings, rawCount: 0 };
  }

  const rawCount = rawList.length;

  rawList.forEach((item, index) => {
    const itemNum = index + 1;
    if (!item || typeof item !== 'object') {
      warnings.push(`Pozycja #${itemNum} nie jest poprawnym obiektem JSON i została pominięta.`);
      return;
    }

    const title = cleanCitations(item.nazwa || item.title || item.name || '');
    if (!title) {
      warnings.push(`Pozycja #${itemNum} nie zawiera wymaganej nazwy przepisu ("nazwa" lub "title") i została pominięta.`);
      return;
    }

    // Recipe ID: use provided id or generate clean slug
    const id = (item.id && typeof item.id === 'string' && item.id.trim())
      ? item.id.trim()
      : title
          .toLowerCase()
          .replace(/[ąćęłńóśźż]/g, (c: string) => {
            const map: Record<string, string> = {
              ą: 'a', ć: 'c', ę: 'e', ł: 'l', ń: 'n', ó: 'o', ś: 's', ź: 'z', ż: 'z',
            };
            return map[c] || c;
          })
          .replace(/[^a-z0-9]+/g, '-')
          .replace(/^-+|-+$/g, '') + `-${Date.now().toString(36)}`;

    // Servings & PrepTime
    const servings = Math.max(1, Number(item.liczba_porcji || item.servings || item.porcje) || 2);
    const prepTime = Math.max(5, Number(item.czas_przygotowania_minuty || item.czas_przygotowania || item.prep_time_minutes || item.prepTime) || 25);

    // Tags
    const tags: string[] = Array.isArray(item.tagi)
      ? item.tagi.map((t: any) => cleanCitations(String(t)).trim()).filter(Boolean)
      : Array.isArray(item.tags)
      ? item.tags.map((t: any) => cleanCitations(String(t)).trim()).filter(Boolean)
      : [];

    // Macro Summary
    const rawMacros = item.makroskladniki || item.macros || item.baseMacros || {};
    const kcal = Number(rawMacros.kalorie ?? rawMacros.kcal ?? rawMacros.calories ?? 0);
    const protein = Number(rawMacros.bialko ?? rawMacros.protein ?? 0);
    const fat = Number(rawMacros.tluszcze ?? rawMacros.fat ?? 0);
    const carbs = Number(rawMacros.weglowodany ?? rawMacros.carbs ?? 0);

    const baseMacros: MacroSummary = {
      kcal: kcal > 0 ? kcal : 400,
      protein: protein >= 0 ? protein : 25,
      fat: fat >= 0 ? fat : 15,
      carbs: carbs >= 0 ? carbs : 40,
    };

    // Ingredients parsing
    const rawIngredients = item.skladniki || item.ingredients || [];
    const parsedIngredients: Ingredient[] = [];

    if (Array.isArray(rawIngredients)) {
      rawIngredients.forEach((ingItem: any, ingIdx: number) => {
        if (!ingItem) return;

        let name = '';
        let amount = 100;
        let unit = 'g';
        let ingKcal: number | undefined;
        let ingP: number | undefined;
        let ingF: number | undefined;
        let ingC: number | undefined;
        let ingCategory: any;

        if (typeof ingItem === 'string') {
          // Parse string like "150g Batat" or "Batat 150g"
          name = cleanCitations(ingItem);
          const match = name.match(/(\d+(?:[.,]\d+)?)\s*([a-zA-ZąćęłńóśźżĄĆĘŁŃÓŚŹŻ.]+)?/);
          if (match) {
            amount = parseFloat(match[1].replace(',', '.'));
            unit = match[2] || 'g';
            name = name.replace(match[0], '').trim();
          }
        } else if (typeof ingItem === 'object') {
          name = cleanCitations(ingItem.nazwa || ingItem.name || `Składnik ${ingIdx + 1}`);
          amount = Math.max(0.1, Number(ingItem.ilosc ?? ingItem.amount ?? ingItem.quantity ?? 100));
          unit = String(ingItem.jednostka || ingItem.unit || 'g').trim();
          ingKcal = ingItem.kcal ?? ingItem.kalorie;
          ingP = ingItem.bialko ?? ingItem.protein;
          ingF = ingItem.tluszcze ?? ingItem.fat;
          ingC = ingItem.weglowodany ?? ingItem.carbs;
          ingCategory = ingItem.kategoria || ingItem.category;
        }

        if (!name) return;

        const estimated = estimateIngredientMacros(name, amount, unit);

        parsedIngredients.push({
          name,
          amount,
          unit,
          kcal: typeof ingKcal === 'number' ? ingKcal : estimated.kcal,
          protein: typeof ingP === 'number' ? ingP : estimated.protein,
          fat: typeof ingF === 'number' ? ingF : estimated.fat,
          carbs: typeof ingC === 'number' ? ingC : estimated.carbs,
          category: ingCategory || estimated.category,
        });
      });
    }

    // Fallback if no ingredients
    if (parsedIngredients.length === 0) {
      warnings.push(`Przepis "${title}" nie ma zdefiniowanych składników – dodano domyślny wpis.`);
      parsedIngredients.push({
        name: 'Główny składnik dania',
        amount: 200,
        unit: 'g',
        kcal: baseMacros.kcal,
        protein: baseMacros.protein,
        fat: baseMacros.fat,
        carbs: baseMacros.carbs,
        category: 'veggies_fruits',
      });
    }

    // Steps / Instructions parsing
    let instructions: string[] = [];
    const rawSteps = item.kroki || item.instructions || item.steps;

    if (Array.isArray(rawSteps)) {
      instructions = rawSteps
        .map((step) => cleanCitations(String(step)).trim())
        .filter((step) => step.length > 0);
    } else if (typeof rawSteps === 'string') {
      instructions = rawSteps
        .split(/\r?\n+/)
        .map((line) => cleanCitations(line).replace(/^\d+[\.\)]\s*/, '').trim())
        .filter((line) => line.length > 0);
    }

    if (instructions.length === 0) {
      instructions = ['Przygotuj i połącz wszystkie składniki.', 'Dopraw do smaku i podawaj na ciepło lub na zimno.'];
    }

    // Inferences
    const category = inferMealCategory(tags, title, item.kategoria || item.category);
    const dietaryTypes = inferDietaryTypes(tags, parsedIngredients);
    const visualTheme = inferVisualTheme(title, tags);
    const potSummary = `${title} (${servings} ${servings === 1 ? 'porcja' : servings < 5 ? 'porcje' : 'porcji'}, ${prepTime} min)`;

    const recipe: Recipe = {
      id,
      householdId,
      title,
      category,
      prepTime,
      servings,
      ingredients: parsedIngredients,
      instructions,
      baseMacros,
      potSummary,
      imageUrl: item.imageUrl || item.zdjecie || null,
      visualTheme,
      authorId,
      authorName,
      isPublic: true,
      likesCount: 0,
      tags,
      dietaryTypes,
      collections: tags.length > 0 ? tags : ['Zaimportowane JSON'],
      eatenCountTotal: 0,
    };

    validRecipes.push(recipe);
  });

  return { validRecipes, errors, warnings, rawCount };
}
