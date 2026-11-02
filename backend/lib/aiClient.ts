import {
  Recipe,
  OptimizationResult,
  AdaptationResult,
  DietProfile,
  MASTER_ADMIN_EMAIL,
  IngredientAnalysis,
} from '../types/diet';
import { auth } from './firebase';
import { getLocalGrantedPremiumEmails } from './authPermissions';
import { getProductEvaluationPrompt } from './productPromptService';
import { findPhotorealisticPlatePhoto } from './imageUtils';

export interface AIHealthStatus {
  ok: boolean;
  tier: string;
  activeModel: string;
  latencyMs: number;
  message: string;
  hasApiKey: boolean;
}

export function getPreferredAITier(): 'standard' | 'pro' {
  return 'standard';
}

export function setPreferredAITier(_tier: 'standard' | 'pro') {
  // Always lock to standard tier
}

function getAuthAIContext() {
  const user = auth.currentUser;
  const userEmail = (user?.email || '').toLowerCase().trim();
  const isMasterAdmin = userEmail === MASTER_ADMIN_EMAIL.toLowerCase();
  const isLocalGranted = getLocalGrantedPremiumEmails().includes(userEmail);
  return {
    userId: user?.uid,
    userEmail: user?.email,
    isPremium: isMasterAdmin || isLocalGranted,
  };
}

export async function checkAIHealthClient(preferredTier?: 'standard' | 'pro'): Promise<AIHealthStatus> {
  const tier = preferredTier || getPreferredAITier();
  const response = await fetch('/api/ai/status', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ preferredTier: tier }),
  });

  if (!response.ok) {
    const errData = await response.json().catch(() => ({}));
    return {
      ok: false,
      tier: 'Błąd połączenia',
      activeModel: 'none',
      latencyMs: 0,
      message: errData.error || 'Nie można połączyć się z silnikiem AI.',
      hasApiKey: false,
    };
  }

  return response.json();
}

export async function parseRecipeWithAIClient(params: {
  text?: string;
  image?: { mimeType: string; data: string };
  profiles?: DietProfile[];
  modelTier?: 'standard' | 'pro';
}): Promise<Partial<Recipe> & { portions: any[]; potSummary?: string }> {
  const payload = {
    ...getAuthAIContext(),
    ...params,
    modelTier: params.modelTier || getPreferredAITier(),
  };
  const response = await fetch('/api/ai/parse-recipe', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  });

  if (!response.ok) {
    const errData = await response.json().catch(() => ({}));
    throw new Error(errData.error || `Błąd (${response.status}) podczas analizy przepisu.`);
  }

  return response.json();
}

export async function optimizeRecipeWithAIClient(params: {
  recipe: Partial<Recipe>;
  goalType: 'cut_calories' | 'boost_protein' | 'fiber_health' | 'budget';
  intensity?: 'moderate' | 'aggressive';
  modelTier?: 'standard' | 'pro';
}): Promise<OptimizationResult> {
  const payload = {
    ...getAuthAIContext(),
    ...params,
    modelTier: params.modelTier || getPreferredAITier(),
  };
  const response = await fetch('/api/ai/optimize-recipe', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  });

  if (!response.ok) {
    const errData = await response.json().catch(() => ({}));
    throw new Error(errData.error || `Błąd (${response.status}) podczas optymalizacji.`);
  }

  return response.json();
}

export async function generateSharedMealWithAIClient(params: {
  mealType: string;
  profiles: DietProfile[];
  dietStyle?: string;
  availableIngredients?: string;
  maxPrepTime?: number;
  modelTier?: 'standard' | 'pro';
}): Promise<Partial<Recipe> & { portions: any[]; potSummary?: string }> {
  const payload = {
    ...getAuthAIContext(),
    ...params,
    modelTier: params.modelTier || getPreferredAITier(),
  };
  const response = await fetch('/api/ai/generate-meal', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  });

  if (!response.ok) {
    const errData = await response.json().catch(() => ({}));
    throw new Error(errData.error || `Błąd (${response.status}) podczas generowania posiłku.`);
  }

  return response.json();
}

export async function adaptPlanWithAIClient(params: {
  profile: { name: string; targetKcal: number; goal: string; weight: number };
  weightLogs: Array<{ date: string; weight: number; notes?: string }>;
  modelTier?: 'standard' | 'pro';
}): Promise<AdaptationResult> {
  const payload = {
    ...getAuthAIContext(),
    ...params,
    modelTier: params.modelTier || getPreferredAITier(),
  };
  const response = await fetch('/api/ai/adapt-plan', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  });

  if (!response.ok) {
    const errData = await response.json().catch(() => ({}));
    throw new Error(errData.error || `Błąd (${response.status}) podczas adaptacji planu.`);
  }

  return response.json();
}

export interface FridgeDetectionResult {
  detectedIngredients: string[];
  categories: {
    produce: string[];
    dairy_meat: string[];
    dry_grains: string[];
    fats_spices: string[];
    other?: string[];
  };
  summary: string;
}

export async function detectFridgeIngredientsWithAIClient(params: {
  image?: { mimeType: string; data: string };
  text?: string;
  modelTier?: 'standard' | 'pro';
}): Promise<FridgeDetectionResult> {
  const payload = {
    ...getAuthAIContext(),
    ...params,
    modelTier: params.modelTier || getPreferredAITier(),
  };
  const response = await fetch('/api/ai/detect-fridge', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  });

  if (!response.ok) {
    const errData = await response.json().catch(() => ({}));
    throw new Error(errData.error || `Błąd (${response.status}) podczas wykrywania składników.`);
  }

  return response.json();
}

export interface FridgeMealSuggestion {
  title: string;
  category: string;
  prepTime: number;
  matchScore: number;
  potSummary: string;
  visualTheme: string;
  usedIngredients: string[];
  missingIngredients: string[];
  ingredients: Array<{
    name: string;
    amount: number;
    unit: string;
    kcal: number;
    protein: number;
    fat: number;
    carbs: number;
    category: string;
    fromFridge?: boolean;
  }>;
  baseMacros: {
    kcal: number;
    protein: number;
    fat: number;
    carbs: number;
  };
  instructions: string[];
  portions: Array<{
    profileId: string;
    profileName: string;
    percentage: number;
    portionGramsDesc: string;
    customAddons?: Array<{
      name: string;
      amount: number;
      unit: string;
      kcal: number;
      protein: number;
      fat: number;
      carbs: number;
      reason?: string;
    }>;
    finalKcal: number;
    finalProtein: number;
    finalFat: number;
    finalCarbs: number;
  }>;
}

export async function suggestMealsFromFridgeWithAIClient(params: {
  ingredients: string[];
  profiles: DietProfile[];
  mealType?: string;
  maxPrepTime?: number;
  additionalWants?: string;
  modelTier?: 'standard' | 'pro';
}): Promise<{ suggestions: FridgeMealSuggestion[] }> {
  const payload = {
    ...getAuthAIContext(),
    ...params,
    modelTier: params.modelTier || getPreferredAITier(),
  };
  const response = await fetch('/api/ai/suggest-fridge-meals', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  });

  if (!response.ok) {
    const errData = await response.json().catch(() => ({}));
    throw new Error(errData.error || `Błąd (${response.status}) podczas generowania propozycji.`);
  }

  return response.json();
}

export interface OCRResultClient {
  rawText: string;
  title: string;
  detectedType: 'recipe' | 'nutrition_label' | 'receipt' | 'menu' | 'handwritten' | 'general';
  summary: string;
  extractedItems: Array<{
    name: string;
    amount?: number;
    unit?: string;
    kcal?: number;
    protein?: number;
    fat?: number;
    carbs?: number;
    category?: string;
  }>;
  nutritionFacts?: {
    servingSize?: string;
    kcalPer100g?: number;
    protein?: number;
    fat?: number;
    saturatedFat?: number;
    carbs?: number;
    sugars?: number;
    fiber?: number;
    salt?: number;
  };
  actionableSuggestions: string[];
}

export async function ocrImageToTextClient(params: {
  image: { mimeType: string; data: string };
  customPrompt?: string;
  modelTier?: 'standard' | 'pro';
}): Promise<OCRResultClient> {
  const payload = {
    ...getAuthAIContext(),
    ...params,
    modelTier: params.modelTier || getPreferredAITier(),
  };
  const response = await fetch('/api/ai/ocr-image', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  });

  if (!response.ok) {
    const errData = await response.json().catch(() => ({}));
    throw new Error(errData.error || `Błąd (${response.status}) podczas rozpoznawania tekstu z obrazu.`);
  }

  return response.json();
}

export interface ChatMessage {
  id: string;
  role: 'user' | 'model';
  text: string;
  image?: { mimeType: string; data: string };
  timestamp: string;
}

export async function chatWithGeminiClient(params: {
  messages: Array<{
    role: 'user' | 'model';
    text: string;
    image?: { mimeType: string; data: string };
  }>;
  systemInstruction?: string;
  modelTier?: 'standard' | 'pro';
}): Promise<{ reply: string }> {
  const payload = {
    ...getAuthAIContext(),
    ...params,
    modelTier: params.modelTier || getPreferredAITier(),
  };
  const response = await fetch('/api/ai/chat', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  });

  if (!response.ok) {
    const errData = await response.json().catch(() => ({}));
    throw new Error(errData.error || `Błąd (${response.status}) podczas rozmowy z AI.`);
  }

  return response.json();
}

export interface IngredientSubstituteClient {
  name: string;
  amount: number;
  unit: string;
  culinaryRole: string;
  macroImpact: string;
  storeTip: string;
  confidence: 'ideal' | 'good' | 'emergency';
}

export interface SubstituteResponseClient {
  originalItem: string;
  originalAmount: number;
  originalUnit: string;
  substitutes: IngredientSubstituteClient[];
  advice: string;
}

export async function suggestSubstituteClient(params: {
  itemName: string;
  amount?: number;
  unit?: string;
  category?: string;
  recipeContext?: string;
  storeName?: string;
  dietaryNote?: string;
  modelTier?: 'standard' | 'pro';
}): Promise<SubstituteResponseClient> {
  const payload = {
    ...getAuthAIContext(),
    ...params,
    modelTier: params.modelTier || getPreferredAITier(),
  };
  const response = await fetch('/api/ai/substitute-ingredient', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  });

  if (!response.ok) {
    const errData = await response.json().catch(() => ({}));
    throw new Error(errData.error || `Błąd (${response.status}) podczas pobierania propozycji zamienników.`);
  }

  return response.json();
}

export interface ScannedReceiptResponseClient {
  storeName: string;
  date: string;
  totalAmount: number;
  foodAmount: number;
  nonFoodAmount: number;
  notes?: string;
  items: Array<{
    name: string;
    price: number;
    amount: number;
    unit: string;
    isFood: boolean;
    category?: string; // zidentyfikowana kategoria z productTaxonomy.ts
    groceryCategory?: string;
    expenseCategory:
      | 'food_groceries'
      | 'cleaning_home'
      | 'cosmetics_hygiene'
      | 'pharmacy_health'
      | 'pets'
      | 'home_appliances'
      | 'other';
    expirationDate?: string;
    estimatedDaysFresh?: number;
  }>;
}

export async function scanReceiptWithAIClient(params: {
  imageBase64?: string;
  mimeType?: string;
  userNotes?: string;
  modelTier?: 'standard' | 'pro';
}): Promise<ScannedReceiptResponseClient> {
  const payload = {
    ...getAuthAIContext(),
    ...params,
    modelTier: params.modelTier || getPreferredAITier(),
  };

  const response = await fetch('/api/ai/scan-receipt', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  });

  if (!response.ok) {
    const errData = await response.json().catch(() => ({}));
    throw new Error(errData.error || `Błąd (${response.status}) podczas skanowania paragonu.`);
  }

  return response.json();
}

export interface ParsedNutritionLabelClient {
  name?: string;
  brand?: string;
  category?: string;
  servingSizeGrams?: number;
  kcalPer100g?: number;
  proteinPer100g?: number;
  animalProteinPer100g?: number;
  plantProteinPer100g?: number;
  fatPer100g?: number;
  saturatedFatPer100g?: number;
  monounsaturatedFatPer100g?: number;
  polyunsaturatedFatPer100g?: number;
  carbsPer100g?: number;
  netCarbsPer100g?: number;
  sugarsPer100g?: number;
  fiberPer100g?: number;
  cholesterolPer100g?: number;
  saltPer100g?: number;
  barcode?: string;
  ingredients?: string;
  allergens?: string[];
  tags?: string[];
  confidenceSummary?: string;
}

export async function parseNutritionLabelWithAIClient(params: {
  image: { mimeType: string; data: string };
  hintName?: string;
  modelTier?: 'standard' | 'pro';
}): Promise<ParsedNutritionLabelClient> {
  const payload = {
    ...getAuthAIContext(),
    ...params,
    modelTier: params.modelTier || getPreferredAITier(),
  };

  const response = await fetch('/api/ai/parse-nutrition-label', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  });

  if (!response.ok) {
    const errData = await response.json().catch(() => ({}));
    throw new Error(errData.error || `Błąd (${response.status}) podczas analizy etykiety wartości odżywczych.`);
  }

  return response.json();
}

/**
 * Heurystyczna analiza składników w przypadku braku połączenia lub błędu API Gemini
 */
function fallbackHeuristicIngredientAnalysis(text: string): IngredientAnalysis {
  const lower = text.toLowerCase();
  const additives: IngredientAnalysis['additives'] = [];
  const warnings: string[] = [];
  const keyBenefits: string[] = [];
  let score = 6; // Zrównoważona bazowa ocena neutralna

  // Rygorystyczna analiza cukrów prostych i słodyczy (np. baton Snickers, batony, słodzone napoje)
  if (lower.includes('cukier') || lower.includes('syrop glukoz') || lower.includes('syrop fruktoz') || lower.includes('glukozowo-fruktozowy') || lower.includes('maltodekstryn')) {
    additives.push({
      name: 'Cukier dodany / Syrop glukozowy (HFCS)',
      riskLevel: 'HIGH',
      description: 'Cukry proste sprzyjające otyłości, stłuszczeniu wątroby i skokom cukru.',
    });
    score -= 3.5;
    warnings.push('Dominacja cukrów prostych i syropów - produkt ultra-przetworzony (NOVA 4)');
  }

  // Tłuszcze utwardzone i palmowe
  if (lower.includes('utwardzon') || lower.includes('uwodornion') || lower.includes('tłuszcz palmowy') || lower.includes('olej palmowy')) {
    additives.push({
      name: 'Tłuszcz palmowy / utwardzony',
      riskLevel: 'HIGH',
      description: 'Nasycone kwasy tłuszczowe i tłuszcze trans szkodliwe dla układu krążenia.',
    });
    score -= 2.5;
    warnings.push('Zawiera tłuszcz palmowy lub tłuszcze utwardzone');
  }

  // Analiza dodatków HIGH risk
  if (lower.includes('e250') || lower.includes('azotyn sodu')) {
    additives.push({
      name: 'E250 (Azotyn sodu)',
      riskLevel: 'HIGH',
      description: 'Konserwant wędlin, tworzy rakotwórcze nitrozoaminy.',
    });
    score -= 2.5;
    warnings.push('Zawiera azotyn sodu (E250) powiązany z ryzykiem nowotworów');
  }
  if (lower.includes('e621') || lower.includes('glutaminian sodu')) {
    additives.push({
      name: 'E621 (Glutaminian monosodowy)',
      riskLevel: 'MEDIUM',
      description: 'Wzmacniacz smaku, może wywoływać nadpobudliwość.',
    });
    score -= 1.5;
    warnings.push('Wzmacniacz smaku E621 maskujący jakość surowca');
  }
  if (lower.includes('aspartam') || lower.includes('e951')) {
    additives.push({
      name: 'Aspartam (E951)',
      riskLevel: 'HIGH',
      description: 'Sztuczny słodzik sklasyfikowany jako potencjalnie rakotwórczy.',
    });
    score -= 2;
    warnings.push('Sztuczny słodzik Aspartam');
  }
  if (lower.includes('sukraloza') || lower.includes('acesulfam') || lower.includes('e950')) {
    additives.push({
      name: 'Acesulfam K / Sukraloza',
      riskLevel: 'MEDIUM',
      description: 'Słodziki sztuczne, mogą zaburzać mikrobiom jelitowy.',
    });
    score -= 1;
  }
  if (lower.includes('e150d') || lower.includes('karmel amoniakalno')) {
    additives.push({
      name: 'Karmel amoniakalno-siarczynowy (E150d)',
      riskLevel: 'HIGH',
      description: 'Barwnik mogący zawierać toksyczne zanieczyszczenia 4-MEI.',
    });
    score -= 2;
  }
  if (lower.includes('karagen') || lower.includes('e407')) {
    additives.push({
      name: 'Karagen (E407)',
      riskLevel: 'MEDIUM',
      description: 'Zagęszczacz mogący podrażniać przewód pokarmowy.',
    });
    score -= 1;
  }
  if (lower.includes('lecytyna') || lower.includes('e322')) {
    additives.push({
      name: 'Lecytyna (E322)',
      riskLevel: 'LOW',
      description: 'Naturalny emulgator rzepakowy lub sojowy.',
    });
  }
  if (lower.includes('kwas cytrynowy') || lower.includes('e330')) {
    additives.push({
      name: 'Kwas cytrynowy (E330)',
      riskLevel: 'LOW',
      description: 'Bezpieczny regulator kwasowości i przeciwutleniacz.',
    });
  }
  if (lower.includes('pektyna') || lower.includes('e440')) {
    additives.push({
      name: 'Pektyna (E440)',
      riskLevel: 'LOW',
      description: 'Naturalny błonnik owocowy o działaniu żelującym.',
    });
  }

  // Korzyści dla naturalnych surowców
  if (!lower.includes('cukier') && !lower.includes('syrop')) {
    keyBenefits.push('Brak dodanego cukru w składzie');
    score += 1.5;
  }
  if (lower.includes('płatki owsiane') || lower.includes('orzechy') || lower.includes('migdał') || lower.includes('chia') || lower.includes('siemię')) {
    keyBenefits.push('Bogactwo zdrowych kwasów tłuszczowych i minerałów');
    score += 2;
  }
  if (lower.includes('błonnik') || lower.includes('pełnoziarnist') || lower.includes('razow')) {
    keyBenefits.push('Dobre źródło błonnika pokarmowego');
    score += 1;
  }
  if (additives.filter((a) => a.riskLevel === 'HIGH').length === 0) {
    keyBenefits.push('Brak wysoce szkodliwych konserwantów');
  }
  if (text.split(',').length <= 4 && text.length < 80) {
    keyBenefits.push('Krótka, czysta etykieta (Clean Label)');
    score += 1;
  }

  const finalScore = Math.max(1, Math.min(10, Math.round(score)));
  let summary = 'Produkt o umiarkowanym profilu odżywczym.';
  if (finalScore >= 8) summary = 'Produkt o bardzo dobrym, naturalnym składzie, wysoce zalecany dla zdrowia.';
  else if (finalScore <= 3) summary = 'Produkt ultra-przetworzony (NOVA 4) z dominacją cukru i tłuszczów nasyconych. Zdecydowanie odradzany w codziennej diecie.';
  else if (finalScore <= 5) summary = 'Produkt wysoko przetworzony z niekorzystnymi dodatkami, zalecane duże ograniczenie.';

  return {
    healthScore: finalScore,
    additives,
    keyBenefits: keyBenefits.length > 0 ? keyBenefits : ['Produkt spełnia podstawowe normy żywieniowe'],
    warnings: warnings.length > 0 ? warnings : ['Brak krytycznych ostrzeżeń zdrowotnych'],
    summary,
  };
}

/**
 * Analizuje tekstowy skład produktu spożywczego za pomocą Gemini API ("Zdrowe Zakupy")
 * Zwraca ustrukturyzowany JSON z oceną 1-10, dodatkami 'E' z poziomami ryzyka (LOW, MEDIUM, HIGH),
 * korzyściami, ostrzeżeniami i zwięzłym podsumowaniem.
 */
export async function analyzeIngredients(ingredientsText: string): Promise<IngredientAnalysis> {
  if (!ingredientsText || !ingredientsText.trim()) {
    return {
      healthScore: 5,
      additives: [],
      keyBenefits: ['Brak informacji o składzie'],
      warnings: ['Nie podano listy składników'],
      summary: 'Podaj skład produktu, aby uruchomić analizę Zdrowe Zakupy.',
    };
  }

  try {
    const payload = {
      ...getAuthAIContext(),
      ingredientsText: ingredientsText.trim(),
      customPrompt: getProductEvaluationPrompt(),
    };

    const response = await fetch('/api/ai/analyze-ingredients', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });

    if (!response.ok) {
      const errData = await response.json().catch(() => ({}));
      console.warn('API error in analyzeIngredients, falling back to local heuristic:', errData);
      return fallbackHeuristicIngredientAnalysis(ingredientsText);
    }

    const data = await response.json();

    // Weryfikacja struktury JSON z API
    if (typeof data.healthScore !== 'number' || !Array.isArray(data.additives)) {
      console.warn('Invalid JSON shape returned from Gemini, falling back to heuristic:', data);
      return fallbackHeuristicIngredientAnalysis(ingredientsText);
    }

    return {
      healthScore: Math.max(1, Math.min(10, Math.round(Number(data.healthScore) || 5))),
      additives: (data.additives || []).map((a: any) => ({
        name: String(a.name || ''),
        riskLevel: ['LOW', 'MEDIUM', 'HIGH'].includes(String(a.riskLevel).toUpperCase())
          ? (String(a.riskLevel).toUpperCase() as 'LOW' | 'MEDIUM' | 'HIGH')
          : 'MEDIUM',
        description: String(a.description || ''),
      })),
      keyBenefits: Array.isArray(data.keyBenefits) ? data.keyBenefits.map(String) : [],
      warnings: Array.isArray(data.warnings) ? data.warnings.map(String) : [],
      summary: String(data.summary || 'Analiza składu została przeprowadzona pomyślnie.'),
    };
  } catch (err) {
    console.warn('Network error or rate limit in analyzeIngredients, using heuristic analysis:', err);
    return fallbackHeuristicIngredientAnalysis(ingredientsText);
  }
}

/**
 * Generuje fotorealistyczne zdjęcie potrawy na podstawie przepisu przy użyciu silnika AI.
 * Działa tylko wtedy, gdy zdjęcie nie jest wgrane przez użytkownika.
 */
export async function generateRecipeImageWithAIClient(params: {
  title: string;
  category?: string;
  description?: string;
  potSummary?: string;
  ingredients?: Array<{ name: string; amount?: number; unit?: string }>;
  instructions?: string[];
}): Promise<{ imageUrl: string; promptUsed?: string }> {
  const payload = {
    ...getAuthAIContext(),
    ...params,
  };

  try {
    const response = await fetch('/api/ai/generate-recipe-image', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });

    if (!response.ok) {
      const err = await response.json().catch(() => ({}));
      console.warn('API error in generateRecipeImage:', err);
      return {
        imageUrl: findPhotorealisticPlatePhoto({
          title: params.title,
          category: params.category,
          ingredients: params.ingredients,
        }),
      };
    }

    const data = await response.json();
    return {
      imageUrl: data.imageUrl || findPhotorealisticPlatePhoto({
        title: params.title,
        category: params.category,
        ingredients: params.ingredients,
      }),
      promptUsed: data.promptUsed,
    };
  } catch (err) {
    console.warn('Network error in generateRecipeImage:', err);
    return {
      imageUrl: findPhotorealisticPlatePhoto({
        title: params.title,
        category: params.category,
        ingredients: params.ingredients,
      }),
    };
  }
}



