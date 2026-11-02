import { GroceryCategory, ShoppingItem } from '../types/diet';
import { suggestCategoryForProduct, normalizeCategory } from './productTaxonomy';

export type MeasurementUnit =
  | 'g'
  | 'kg'
  | 'ml'
  | 'l'
  | 'szt'
  | 'opakowanie'
  | 'łyżka'
  | 'łyżeczka'
  | 'szklanka'
  | 'ząbek'
  | 'garść'
  | 'kromka'
  | 'plaster'
  | 'puszka';

export interface UnitConversion {
  label: string; // np. "łyżka"
  baseUnit: 'g' | 'ml';
  multiplierToBase: number; // np. 15 (bo 1 łyżka to zazwyczaj 15g/ml)
  isStandard?: boolean; // flaga dla ogólnych miar (szklanka, łyżka), w odróżnieniu od specyficznych dla produktu (kromka, plaster)
}

export const MEASUREMENT_UNITS_ORDER: MeasurementUnit[] = [
  'g',
  'kg',
  'ml',
  'l',
  'szt',
  'opakowanie',
  'łyżka',
  'łyżeczka',
  'szklanka',
  'ząbek',
  'garść',
  'kromka',
  'plaster',
  'puszka',
];

export const DEFAULT_UNITS: UnitConversion[] = [
  { label: 'g', baseUnit: 'g', multiplierToBase: 1, isStandard: true },
  { label: 'kg', baseUnit: 'g', multiplierToBase: 1000, isStandard: true },
  { label: 'ml', baseUnit: 'ml', multiplierToBase: 1, isStandard: true },
  { label: 'l', baseUnit: 'ml', multiplierToBase: 1000, isStandard: true },
  { label: 'szt', baseUnit: 'g', multiplierToBase: 1, isStandard: false },
  { label: 'opakowanie', baseUnit: 'g', multiplierToBase: 1, isStandard: false },
  { label: 'łyżka', baseUnit: 'g', multiplierToBase: 15, isStandard: true },
  { label: 'łyżeczka', baseUnit: 'g', multiplierToBase: 5, isStandard: true },
  { label: 'szklanka', baseUnit: 'ml', multiplierToBase: 250, isStandard: true },
  { label: 'ząbek', baseUnit: 'g', multiplierToBase: 1, isStandard: false },
  { label: 'garść', baseUnit: 'g', multiplierToBase: 30, isStandard: true },
  { label: 'kromka', baseUnit: 'g', multiplierToBase: 1, isStandard: false },
  { label: 'plaster', baseUnit: 'g', multiplierToBase: 1, isStandard: false },
  { label: 'puszka', baseUnit: 'g', multiplierToBase: 1, isStandard: false },
];

export const DEFAULT_UNITS_MAP: Record<string, UnitConversion> = DEFAULT_UNITS.reduce(
  (acc, unit) => {
    acc[unit.label] = unit;
    return acc;
  },
  {} as Record<string, UnitConversion>
);

export type ProductWeightMatrix = Partial<Record<MeasurementUnit | string, number>>;

export interface MacrosPer100g {
  kcal: number;
  protein: number;
  fat: number;
  carbs: number;
  fiber?: number;
}

export interface CalculatedMacrosResult {
  baseWeight: number; // np. 30g lub 30ml
  baseUnit: 'g' | 'ml';
  multiplierUsed: number;
  isCustomMultiplier: boolean;
  macros: {
    kcal: number;
    protein: number;
    fat: number;
    carbs: number;
    fiber?: number;
  };
}

/**
 * Przelicza makroskładniki na wybraną miarę kuchenną (łyżka, szklanka, sztuka itd.)
 * z uwzględnieniem ewentualnej macierzy wag produktu (np. serving_quantity z Open Food Facts).
 */
export function calculateMacrosForUnit(
  macrosPer100g: MacrosPer100g,
  amount: number,
  selectedUnit: MeasurementUnit | string,
  customProductWeightMatrix?: ProductWeightMatrix
): CalculatedMacrosResult {
  const normUnit = (normalizeNutritionUnit(selectedUnit) as MeasurementUnit) || selectedUnit;
  const def = DEFAULT_UNITS_MAP[normUnit] || DEFAULT_UNITS_MAP[selectedUnit] || {
    label: selectedUnit,
    baseUnit: 'g',
    multiplierToBase: 1,
    isStandard: true,
  };

  let multiplier = def.multiplierToBase;
  let isCustom = false;

  // Sprawdź czy macierz wag nadpisuje tę jednostkę (np. serving_quantity z Open Food Facts)
  if (customProductWeightMatrix) {
    if (customProductWeightMatrix[normUnit] !== undefined && Number(customProductWeightMatrix[normUnit]) > 0) {
      multiplier = Number(customProductWeightMatrix[normUnit]);
      isCustom = true;
    } else if (customProductWeightMatrix[selectedUnit] !== undefined && Number(customProductWeightMatrix[selectedUnit]) > 0) {
      multiplier = Number(customProductWeightMatrix[selectedUnit]);
      isCustom = true;
    }
  }

  const baseWeight = roundMacro(amount * multiplier);
  const factor = baseWeight / 100;

  return {
    baseWeight,
    baseUnit: def.baseUnit,
    multiplierUsed: multiplier,
    isCustomMultiplier: isCustom,
    macros: {
      kcal: roundMacro((macrosPer100g.kcal || 0) * factor),
      protein: roundMacro((macrosPer100g.protein || 0) * factor),
      fat: roundMacro((macrosPer100g.fat || 0) * factor),
      carbs: roundMacro((macrosPer100g.carbs || 0) * factor),
      fiber: macrosPer100g.fiber !== undefined ? roundMacro(macrosPer100g.fiber * factor) : undefined,
    },
  };
}

/**
 * Ekstrahuje macierz wag porcji z produktu spożywczego (np. z Open Food Facts serving_quantity)
 */
export function extractProductWeightMatrix(product?: {
  servingSizeGrams?: number;
  serving_quantity?: number | string;
  packageWeightGrams?: number;
  customWeightMatrix?: Partial<Record<string, number>>;
  name?: string;
}): ProductWeightMatrix {
  if (!product) return {};
  const matrix: ProductWeightMatrix = { ...(product.customWeightMatrix || {}) };

  const serving = Number(product.servingSizeGrams || product.serving_quantity || 0);
  if (serving > 0) {
    if (!matrix['szt']) matrix['szt'] = serving;
    if (!matrix['porcja']) matrix['porcja'] = serving;
    const lower = (product.name || '').toLowerCase();
    if (!matrix['kromka'] && (lower.includes('chleb') || lower.includes('bułk') || lower.includes('toast'))) {
      matrix['kromka'] = serving;
    }
    if (!matrix['plaster'] && (lower.includes('ser') || lower.includes('szynk') || lower.includes('wędlin'))) {
      matrix['plaster'] = serving;
    }
  }

  const pkg = Number(product.packageWeightGrams || 0);
  if (pkg > 0) {
    if (!matrix['opakowanie']) matrix['opakowanie'] = pkg;
    if (!matrix['puszka']) matrix['puszka'] = pkg;
  }

  return matrix;
}

export interface NutritionUnitDef {
  id: string;
  label: string;
  short: string;
  type: 'weight' | 'volume' | 'count' | 'other';
  baseUnit: string;
  toBaseFactor: number;
  step: number;
}

export type FitatuUnitDef = NutritionUnitDef;

export const NUTRITION_UNITS: NutritionUnitDef[] = [
  { id: 'g', label: 'Gram (g)', short: 'g', type: 'weight', baseUnit: 'g', toBaseFactor: 1, step: 5 },
  { id: 'kg', label: 'Kilogram (kg)', short: 'kg', type: 'weight', baseUnit: 'g', toBaseFactor: 1000, step: 0.1 },
  { id: 'ml', label: 'Mililitr (ml)', short: 'ml', type: 'volume', baseUnit: 'ml', toBaseFactor: 1, step: 10 },
  { id: 'l', label: 'Litr (l)', short: 'l', type: 'volume', baseUnit: 'ml', toBaseFactor: 1000, step: 0.1 },
  { id: 'szt', label: 'Sztuka (szt)', short: 'szt', type: 'count', baseUnit: 'szt', toBaseFactor: 1, step: 1 },
  { id: 'opakowanie', label: 'Opakowanie (op)', short: 'op', type: 'count', baseUnit: 'opakowanie', toBaseFactor: 1, step: 1 },
  { id: 'łyżka', label: 'Łyżka (15 ml / g)', short: 'łyżka', type: 'volume', baseUnit: 'ml', toBaseFactor: 15, step: 0.5 },
  { id: 'łyżeczka', label: 'Łyżeczka (5 ml / g)', short: 'łyżeczka', type: 'volume', baseUnit: 'ml', toBaseFactor: 5, step: 0.5 },
  { id: 'szklanka', label: 'Szklanka (250 ml)', short: 'szkl.', type: 'volume', baseUnit: 'ml', toBaseFactor: 250, step: 0.5 },
  { id: 'garść', label: 'Garść (~30 g)', short: 'garść', type: 'weight', baseUnit: 'g', toBaseFactor: 30, step: 0.5 },
  { id: 'ząbek', label: 'Ząbek (np. czosnku)', short: 'ząbek', type: 'count', baseUnit: 'ząbek', toBaseFactor: 1, step: 1 },
  { id: 'kromka', label: 'Kromka (chleba)', short: 'kromka', type: 'count', baseUnit: 'kromka', toBaseFactor: 1, step: 1 },
  { id: 'plaster', label: 'Plaster (sera/szynki)', short: 'plaster', type: 'count', baseUnit: 'plaster', toBaseFactor: 1, step: 1 },
  { id: 'puszka', label: 'Puszka (~400 g)', short: 'puszka', type: 'count', baseUnit: 'puszka', toBaseFactor: 1, step: 1 },
  { id: 'porcja', label: 'Porcja', short: 'porcja', type: 'other', baseUnit: 'porcja', toBaseFactor: 1, step: 1 },
  { id: 'szczypta', label: 'Szczypta (~1 g)', short: 'szczypta', type: 'weight', baseUnit: 'g', toBaseFactor: 1, step: 1 },
];

export const FITATU_UNITS = NUTRITION_UNITS;

/**
 * Normalizes user/recipe raw unit string to standard unit
 */
export function normalizeNutritionUnit(rawUnit?: string): string {
  if (!rawUnit) return 'szt';
  const u = rawUnit.toLowerCase().trim().replace(/[.]/g, '');

  if (['g', 'gr', 'gram', 'gramy', 'gramów'].includes(u)) return 'g';
  if (['kg', 'kilo', 'kilogram', 'kilogramy', 'kilogramów'].includes(u)) return 'kg';
  if (['ml', 'mililitr', 'mililitry', 'mililitrów'].includes(u)) return 'ml';
  if (['l', 'litr', 'litry', 'litra', 'litrów'].includes(u)) return 'l';
  if (['szt', 'sztuka', 'sztuki', 'sztuk'].includes(u)) return 'szt';
  if (['op', 'opak', 'opakowanie', 'opakowania', 'opakowań', 'paczka', 'paczek'].includes(u)) return 'opakowanie';
  if (['łyżka', 'lyzka', 'łyżki', 'lyzki', 'łyżek', 'lyzek', 'lyz'].includes(u)) return 'łyżka';
  if (['łyżeczka', 'lyzeczka', 'łyżeczki', 'lyzeczki', 'łyżeczek', 'lyzeczek'].includes(u)) return 'łyżeczka';
  if (['szklanka', 'szklanki', 'szklanek', 'szkl'].includes(u)) return 'szklanka';
  if (['garść', 'garsc', 'garście', 'garsci', 'garści'].includes(u)) return 'garść';
  if (['ząbek', 'zabek', 'ząbki', 'zabki', 'ząbków', 'zabkow'].includes(u)) return 'ząbek';
  if (['kromka', 'kromki', 'kromek'].includes(u)) return 'kromka';
  if (['plaster', 'plastry', 'plastrów', 'plasterek', 'plasterki'].includes(u)) return 'plaster';
  if (['puszka', 'puszki', 'puszek'].includes(u)) return 'puszka';
  if (['porcja', 'porcje', 'porcji'].includes(u)) return 'porcja';
  if (['szczypta', 'szczypty'].includes(u)) return 'szczypta';

  return u;
}

export const normalizeFitatuUnit = normalizeNutritionUnit;

/**
 * Konwertuje ilość pomiędzy kompatybilnymi jednostkami wagi (g, kg, garść, szczypta)
 * lub objętości (ml, l, szklanka, łyżka, łyżeczka).
 * Jeśli jednostki są niezgodne (np. szt vs g), zwraca null.
 */
export function convertQuantity(amount: number, fromUnit: string, toUnit: string): number | null {
  const normFrom = normalizeNutritionUnit(fromUnit);
  const normTo = normalizeNutritionUnit(toUnit);
  if (normFrom === normTo) return amount;

  const weightUnits: Record<string, number> = { g: 1, kg: 1000, garść: 30, szczypta: 1 };
  if (weightUnits[normFrom] && weightUnits[normTo]) {
    const inGrams = amount * weightUnits[normFrom];
    return inGrams / weightUnits[normTo];
  }

  const volumeUnits: Record<string, number> = { ml: 1, l: 1000, szklanka: 250, łyżka: 15, łyżeczka: 5 };
  if (volumeUnits[normFrom] && volumeUnits[normTo]) {
    const inMl = amount * volumeUnits[normFrom];
    return inMl / volumeUnits[normTo];
  }

  return null;
}

/**
 * Normalizes Polish ingredient names by removing noise words, inflections, and grouping by root
 */
export function normalizePolishIngredientName(rawName: string): {
  canonicalKey: string;
  displayName: string;
  defaultCategory: GroceryCategory;
} {
  let clean = (rawName || '').toLowerCase().trim();

  // Strip leading numbering or bullet points
  clean = clean.replace(/^[\d\s.\-–*•]+/, '');

  // Strip descriptions in parenthesis like (np. bio, mrożone, klasa A)
  clean = clean.replace(/\([^)]*\)/g, ' ').replace(/\s+/g, ' ').trim();

  // Strip culinary adjectives that don't change the basic ingredient
  clean = clean
    .replace(/\b(świeży|świeża|świeże|świeżego|świeżej)\b/g, '')
    .replace(/\b(krojony|krojona|krojone|pokrojony|posiekany|posiekana|starty|starta)\b/g, '')
    .replace(/\b(ugotowany|ugotowana|ugotowane|gotowany|gotowana)\b/g, '')
    .replace(/\b(pieczony|pieczona|smażony|smażona|duszony|duszona)\b/g, '')
    .replace(/\b(bio|eko|organic|naturalny|naturalna|domowy|domowa)\b/g, '')
    .replace(/\b(duży|duża|duże|mały|mała|małe|średni|średnia|średnie)\b/g, '')
    .replace(/\b(do smażenia|do gotowania|do posypania|do podania)\b/g, '')
    .replace(/\s+/g, ' ')
    .trim();

  // Semantic canonical mapping for common ingredients
  const mappingRules: Array<{
    pattern: RegExp;
    key: string;
    display: string;
    cat: GroceryCategory;
  }> = [
    // Poultry & Meats
    {
      pattern: /(pierś|filet|polędwicz|mięso).*(kurczak|indyk|drobiow)/i,
      key: 'piers_z_kurczaka_lub_indyka',
      display: 'Pierś z piersi kurczaka / indyka',
      cat: 'meat_fish',
    },
    {
      pattern: /\bkurczak\b|\bkurczaka\b|\bpiersi z kurczaka\b/i,
      key: 'piers_z_kurczaka',
      display: 'Pierś z kurczaka',
      cat: 'meat_fish',
    },
    {
      pattern: /\bindyk\b|\bindyka\b|\bpiersi z indyka\b/i,
      key: 'piers_z_indyka',
      display: 'Pierś z indyka',
      cat: 'meat_fish',
    },
    {
      pattern: /mielon.*(indyk|kurczak|drób|wieprzow|woł)/i,
      key: 'mieso_mielone',
      display: 'Mięso mielone chude',
      cat: 'meat_fish',
    },
    {
      pattern: /\bwołowin|\bpolędwic.*woł/i,
      key: 'wolowina',
      display: 'Wołowina chuda / polędwica',
      cat: 'meat_fish',
    },
    {
      pattern: /\błosoś\b|\błososia\b/i,
      key: 'losos',
      display: 'Łosoś świeży / wędzony',
      cat: 'meat_fish',
    },
    {
      pattern: /\bdorsz\b|\bdorsza\b|\bryba\b/i,
      key: 'dorsz_ryba',
      display: 'Dorsz / ryba biała',
      cat: 'meat_fish',
    },
    {
      pattern: /\bkrewetk/i,
      key: 'krewetki',
      display: 'Krewetki',
      cat: 'meat_fish',
    },
    {
      pattern: /\btofu\b/i,
      key: 'tofu',
      display: 'Tofu naturalne / wędzone',
      cat: 'dairy_eggs',
    },

    // Dairy & Eggs
    {
      pattern: /\b(jajk|jajka|jaja|jajko|jajek)\b/i,
      key: 'jaja_kurze',
      display: 'Jaja kurze',
      cat: 'dairy_eggs',
    },
    {
      pattern: /twaróg.*(chud|półtłust)|ser.*twarog/i,
      key: 'twarog_chudy',
      display: 'Twaróg chudy / półtłusty',
      cat: 'dairy_eggs',
    },
    {
      pattern: /\btwaróg\b|\btwarogu\b/i,
      key: 'twarog',
      display: 'Twaróg',
      cat: 'dairy_eggs',
    },
    {
      pattern: /\bskyr\b/i,
      key: 'skyr_naturalny',
      display: 'Skyr naturalny',
      cat: 'dairy_eggs',
    },
    {
      pattern: /jogurt.*(greck|naturaln)|\bjogurt\b/i,
      key: 'jogurt_naturalny',
      display: 'Jogurt naturalny / grecki lekki',
      cat: 'dairy_eggs',
    },
    {
      pattern: /\bmozzarell/i,
      key: 'mozzarella',
      display: 'Mozzarella (kulka / wiórki)',
      cat: 'dairy_eggs',
    },
    {
      pattern: /ser.*(żółt|parmezan|grana|cheddar|gouda)|\bser żółty\b/i,
      key: 'ser_żółty',
      display: 'Ser żółty / twardy',
      cat: 'dairy_eggs',
    },
    {
      pattern: /\bfeta\b/i,
      key: 'ser_feta',
      display: 'Ser feta / favita',
      cat: 'dairy_eggs',
    },
    {
      pattern: /\bmlek[oa]\b/i,
      key: 'mleko',
      display: 'Mleko (krowie lub roślinne)',
      cat: 'dairy_eggs',
    },

    // Vegetables & Fruits
    {
      pattern: /\b(pomidor|pomidory|pomidorów|pomidorki)\b/i,
      key: 'pomidor',
      display: 'Pomidory',
      cat: 'veggies_fruits',
    },
    {
      pattern: /\b(cukini|cukinia|cukinie)\b/i,
      key: 'cukinia',
      display: 'Cukinia',
      cat: 'veggies_fruits',
    },
    {
      pattern: /\b(papryk|papryka|papryki|paprykę)\b/i,
      key: 'papryka',
      display: 'Papryka czerwona',
      cat: 'veggies_fruits',
    },
    {
      pattern: /\b(cebul|cebula|cebule|cebuli)\b/i,
      key: 'cebula',
      display: 'Cebula',
      cat: 'veggies_fruits',
    },
    {
      pattern: /\b(czosnek|czosnku|ząbek czosnku|ząbki czosnku)\b/i,
      key: 'czosnek',
      display: 'Czosnek',
      cat: 'veggies_fruits',
    },
    {
      pattern: /\b(ziemniak|ziemniaki|ziemniaków)\b/i,
      key: 'ziemniaki',
      display: 'Ziemniaki',
      cat: 'veggies_fruits',
    },
    {
      pattern: /\b(batat|bataty|batatów)\b/i,
      key: 'bataty',
      display: 'Bataty',
      cat: 'veggies_fruits',
    },
    {
      pattern: /\b(marchew|marchewka|marchewki|marchewek)\b/i,
      key: 'marchew',
      display: 'Marchew',
      cat: 'veggies_fruits',
    },
    {
      pattern: /\b(szpinak|szpinaku)\b/i,
      key: 'szpinak',
      display: 'Szpinak (świeży / mrożony)',
      cat: 'veggies_fruits',
    },
    {
      pattern: /\b(ogórek|ogórki|ogórków)\b/i,
      key: 'ogorek',
      display: 'Ogórki',
      cat: 'veggies_fruits',
    },
    {
      pattern: /\b(brokuł|brokuły|brokula)\b/i,
      key: 'brokul',
      display: 'Brokuł',
      cat: 'veggies_fruits',
    },
    {
      pattern: /\b(kalafior|kalafiory)\b/i,
      key: 'kalafior',
      display: 'Kalafior',
      cat: 'veggies_fruits',
    },
    {
      pattern: /\b(pieczark|pieczarki|pieczarek)\b/i,
      key: 'pieczarki',
      display: 'Pieczarki',
      cat: 'veggies_fruits',
    },
    {
      pattern: /\b(awokado)\b/i,
      key: 'awokado',
      display: 'Awokado',
      cat: 'veggies_fruits',
    },
    {
      pattern: /\b(banan|banany|bananów)\b/i,
      key: 'banan',
      display: 'Banany',
      cat: 'veggies_fruits',
    },
    {
      pattern: /\b(jabłk|jabłko|jabłka|jabłek)\b/i,
      key: 'jablko',
      display: 'Jabłka',
      cat: 'veggies_fruits',
    },
    {
      pattern: /\b(borówk|borówki|jagod|jagody|malin|maliny|truskawk|truskawki)\b/i,
      key: 'owoce_jagodowe',
      display: 'Owoce jagodowe (borówki/maliny/truskawki)',
      cat: 'veggies_fruits',
    },

    // Dry, Grains & Bakery
    {
      pattern: /\b(ryż|ryżu)\b/i,
      key: 'ryz',
      display: 'Ryż (basmati / jaśminowy / brązowy)',
      cat: 'dry_grains',
    },
    {
      pattern: /\b(makaron|makaronu)\b/i,
      key: 'makaron',
      display: 'Makaron pełnoziarnisty / durum',
      cat: 'dry_grains',
    },
    {
      pattern: /\b(kasza|kaszy)\b/i,
      key: 'kasza',
      display: 'Kasza (bulgur / gryczana / jaglana)',
      cat: 'dry_grains',
    },
    {
      pattern: /\b(płatki owsiane|owsianka)\b/i,
      key: 'platki_owsiane',
      display: 'Płatki owsiane górskie',
      cat: 'dry_grains',
    },
    {
      pattern: /\b(chleb|pieczywo|bułk|bułka)\b/i,
      key: 'pieczywo',
      display: 'Pieczywo pełnoziarniste / żytnie',
      cat: 'bread_bakery',
    },
    {
      pattern: /\b(mąka|mąki)\b/i,
      key: 'maka',
      display: 'Mąka',
      cat: 'dry_grains',
    },
    {
      pattern: /\b(passata|przecier pomidorowy|pomidory w puszce|pomidory krojone)\b/i,
      key: 'passata_pomidorowa',
      display: 'Passata / pomidory w puszce',
      cat: 'canned_jars',
    },
    {
      pattern: /\b(soczewic|ciecierzyc|fasol)\b/i,
      key: 'straczki',
      display: 'Strączki (soczewica / ciecierzyca / fasola)',
      cat: 'dry_grains',
    },

    // Fats & Spices
    {
      pattern: /\b(oliwa|oliwy|oliwa z oliwek)\b/i,
      key: 'oliwa_z_oliwek',
      display: 'Oliwa z oliwek extra virgin',
      cat: 'fats_sauces',
    },
    {
      pattern: /\b(masło|masła)\b/i,
      key: 'maslo',
      display: 'Masło ekstra 82%',
      cat: 'fats_sauces',
    },
    {
      pattern: /\b(masło orzechowe|pasta z orzechów)\b/i,
      key: 'maslo_orzechowe',
      display: 'Masło orzechowe 100%',
      cat: 'fats_sauces',
    },
    {
      pattern: /\b(orzech|orzechy|migdał|migdały|nerkowc)\b/i,
      key: 'orzechy_i_nasiona',
      display: 'Orzechy i nasiona',
      cat: 'dry_grains',
    },
    {
      pattern: /\b(olej rzepakowy|olej)\b/i,
      key: 'olej_roslinny',
      display: 'Olej roślinny / rzepakowy',
      cat: 'fats_sauces',
    },
  ];

  for (const rule of mappingRules) {
    if (rule.pattern.test(clean)) {
      return {
        canonicalKey: rule.key,
        displayName: rule.display,
        defaultCategory: rule.cat,
      };
    }
  }

  // Fallback: generic stem
  const fallbackKey = clean
    .replace(/\b(pomidory|pomidorów)\b/g, 'pomidor')
    .replace(/\b(ziemniaki|ziemniaków)\b/g, 'ziemniak')
    .replace(/\b(bataty|batatów)\b/g, 'batat')
    .replace(/\b(cebule|cebuli)\b/g, 'cebula')
    .replace(/\b(ogórki|ogórków)\b/g, 'ogórek')
    .replace(/\b(marchewki|marchewek)\b/g, 'marchew')
    .replace(/\b(jajka|jajek|jaja)\b/g, 'jajko')
    .replace(/[^a-z0-9ąćęłńóśźż]/gi, '_')
    .replace(/_+/g, '_')
    .trim();

  // Capitalize original clean name nicely
  const displayName = clean
    ? clean.charAt(0).toUpperCase() + clean.slice(1)
    : rawName.trim();

  return {
    canonicalKey: fallbackKey || clean || 'inne_skladniki',
    displayName,
    defaultCategory: suggestCategoryForProduct(clean || rawName),
  };
}

/**
 * Smart culinary summing and conversion
 * Handles g <-> kg, ml <-> l, łyżka <-> ml, etc.
 */
export function convertAndSumFitatuQuantities(
  items: Array<{ amount: number; unit: string; name?: string }>
): {
  amount: number;
  unit: string;
  formattedAmountText: string;
  breakdownText?: string;
} {
  if (items.length === 0) {
    return { amount: 0, unit: 'szt', formattedAmountText: '0 szt' };
  }

  // Normalize all units
  const normalizedList = items.map((i) => ({
    amount: Number(i.amount) || 0,
    unit: normalizeFitatuUnit(i.unit),
  }));

  // If all units are identical, simple sum!
  const firstUnit = normalizedList[0].unit;
  const allSameUnit = normalizedList.every((i) => i.unit === firstUnit);

  if (allSameUnit) {
    const total = normalizedList.reduce((s, i) => s + i.amount, 0);
    const rounded = Math.round(total * 100) / 100;

    // Smart culinary conversion:
    // If unit is 'g' and >= 1000g, format as kg or allow kg option
    if (firstUnit === 'g' && rounded >= 1000) {
      const kgVal = Math.round((rounded / 1000) * 100) / 100;
      return {
        amount: kgVal,
        unit: 'kg',
        formattedAmountText: `${kgVal} kg (${rounded} g)`,
        breakdownText: `${items.length}x w przepisach (${normalizedList.map((i) => `${i.amount}g`).join(' + ')})`,
      };
    }

    // If unit is 'ml' and >= 1000ml, format as l
    if (firstUnit === 'ml' && rounded >= 1000) {
      const lVal = Math.round((rounded / 1000) * 100) / 100;
      return {
        amount: lVal,
        unit: 'l',
        formattedAmountText: `${lVal} l (${rounded} ml)`,
        breakdownText: `${items.length}x w przepisach (${normalizedList.map((i) => `${i.amount}ml`).join(' + ')})`,
      };
    }

    return {
      amount: rounded,
      unit: firstUnit,
      formattedAmountText: `${rounded} ${firstUnit}`,
      breakdownText: items.length > 1 ? `${items.length}x (${normalizedList.map((i) => `${i.amount} ${i.unit}`).join(' + ')})` : undefined,
    };
  }

  // Check if all units belong to the weight category (g, kg, garść)
  const weightUnits = ['g', 'kg', 'garść', 'szczypta'];
  const allWeight = normalizedList.every((i) => weightUnits.includes(i.unit));

  if (allWeight) {
    let totalGrams = 0;
    for (const item of normalizedList) {
      if (item.unit === 'kg') totalGrams += item.amount * 1000;
      else if (item.unit === 'garść') totalGrams += item.amount * 30;
      else totalGrams += item.amount;
    }
    const roundedGrams = Math.round(totalGrams * 10) / 10;
    if (roundedGrams >= 1000) {
      const kgVal = Math.round((roundedGrams / 1000) * 100) / 100;
      return {
        amount: kgVal,
        unit: 'kg',
        formattedAmountText: `${kgVal} kg (${roundedGrams} g)`,
        breakdownText: `Przeliczono i zsumowano: ${normalizedList.map((i) => `${i.amount} ${i.unit}`).join(' + ')}`,
      };
    }
    return {
      amount: roundedGrams,
      unit: 'g',
      formattedAmountText: `${roundedGrams} g`,
      breakdownText: `Przeliczono i zsumowano: ${normalizedList.map((i) => `${i.amount} ${i.unit}`).join(' + ')}`,
    };
  }

  // Check if all units belong to the volume category (ml, l, łyżka, łyżeczka, szklanka)
  const volumeUnits = ['ml', 'l', 'łyżka', 'łyżeczka', 'szklanka'];
  const allVolume = normalizedList.every((i) => volumeUnits.includes(i.unit));

  if (allVolume) {
    let totalMl = 0;
    for (const item of normalizedList) {
      if (item.unit === 'l') totalMl += item.amount * 1000;
      else if (item.unit === 'szklanka') totalMl += item.amount * 250;
      else if (item.unit === 'łyżka') totalMl += item.amount * 15;
      else if (item.unit === 'łyżeczka') totalMl += item.amount * 5;
      else totalMl += item.amount;
    }
    const roundedMl = Math.round(totalMl * 10) / 10;
    if (roundedMl >= 1000) {
      const lVal = Math.round((roundedMl / 1000) * 100) / 100;
      return {
        amount: lVal,
        unit: 'l',
        formattedAmountText: `${lVal} l (${roundedMl} ml)`,
        breakdownText: `Przeliczono i zsumowano: ${normalizedList.map((i) => `${i.amount} ${i.unit}`).join(' + ')}`,
      };
    }
    return {
      amount: roundedMl,
      unit: 'ml',
      formattedAmountText: `${roundedMl} ml`,
      breakdownText: `Przeliczono i zsumowano: ${normalizedList.map((i) => `${i.amount} ${i.unit}`).join(' + ')}`,
    };
  }

  // Mixed incompatible units (e.g. 2 szt + 200g):
  // Sum by sub-unit groups and present clearly
  const unitTotals: { [u: string]: number } = {};
  for (const item of normalizedList) {
    unitTotals[item.unit] = (unitTotals[item.unit] || 0) + item.amount;
  }
  const summaryParts = Object.entries(unitTotals).map(
    ([u, val]) => `${Math.round(val * 100) / 100} ${u}`
  );

  return {
    amount: normalizedList[0].amount,
    unit: normalizedList[0].unit,
    formattedAmountText: summaryParts.join(' + '),
    breakdownText: `Różne jednostki w przepisach: ${summaryParts.join(' + ')}`,
  };
}

export interface GroupedShoppingItem {
  canonicalKey: string;
  name: string;
  category: GroceryCategory;
  totalAmount: number;
  unifiedUnit: string;
  formattedAmountText: string;
  occurrenceNote?: string;
  allChecked: boolean;
  someChecked: boolean;
  itemIds: string[];
  originalItems: ShoppingItem[];
}

/**
 * Pure rule-based grouping algorithm (Runs 100% locally WITHOUT AI)
 */
export function groupShoppingItemsFitatu(items: ShoppingItem[]): GroupedShoppingItem[] {
  const groupsMap: { [canonicalKey: string]: ShoppingItem[] } = {};

  for (const item of items) {
    const { canonicalKey } = normalizePolishIngredientName(item.name);
    if (!groupsMap[canonicalKey]) {
      groupsMap[canonicalKey] = [];
    }
    groupsMap[canonicalKey].push(item);
  }

  const result: GroupedShoppingItem[] = [];

  for (const [key, groupItems] of Object.entries(groupsMap)) {
    const { displayName, defaultCategory } = normalizePolishIngredientName(groupItems[0].name);

    // Pick best display name (prefer the cleaner canonical or user custom)
    const bestName = groupItems[0].name.length < 40 ? groupItems[0].name : displayName;
    const bestCategory = normalizeCategory(groupItems[0].category || defaultCategory);

    // Convert and sum quantities using unified rules
    const sumResult = convertAndSumFitatuQuantities(groupItems);

    const allChecked = groupItems.every((i) => i.checked);
    const someChecked = groupItems.some((i) => i.checked);

    const occurrencesCount = groupItems.reduce(
      (sum, i) => sum + (i.occurrencesCount || 1),
      0
    );

    const breakdown =
      groupItems.length > 1
        ? `${occurrencesCount}x w posiłkach (${groupItems.map((i) => `${i.amount} ${i.unit}`).join(' + ')})`
        : groupItems[0].occurrenceNote;

    result.push({
      canonicalKey: key,
      name: bestName,
      category: bestCategory,
      totalAmount: sumResult.amount,
      unifiedUnit: sumResult.unit,
      formattedAmountText: sumResult.formattedAmountText,
      occurrenceNote: breakdown,
      allChecked,
      someChecked,
      itemIds: groupItems.map((i) => i.id),
      originalItems: groupItems,
    });
  }

  return result;
}

export const groupShoppingItemsByNutrition = groupShoppingItemsFitatu;
export const convertAndSumNutritionQuantities = convertAndSumFitatuQuantities;

/**
 * Rounds macro or nutrition value to 0.1 precision (e.g. 29.000000000000004 -> 29, 21.24 -> 21.2).
 * Prevents IEEE-754 floating-point precision artifacts in UI and calculations.
 */
export function roundMacro(val: number | undefined | null): number {
  if (val === undefined || val === null || isNaN(Number(val))) return 0;
  return Math.round(Number(val) * 10) / 10;
}

/**
 * Formats macro value as string with at most 1 decimal place (rounds to 0.1).
 */
export function formatMacro(val: number | undefined | null): string {
  const rounded = roundMacro(val);
  return String(rounded);
}

/**
 * Zwraca true, jeśli jednostka lub nazwa składnika oznacza produkt niepodzielny (w sztukach, jajka itp.).
 * Np. jajka, puszki, ząbki, kromki, plastry, sztuki.
 */
export function isIndivisibleUnit(rawUnit?: string): boolean {
  if (!rawUnit) return false;
  const norm = normalizeNutritionUnit(rawUnit);
  // Jednostki ilościowe/dyskretne
  const indivisibleUnits = ['szt', 'opakowanie', 'ząbek', 'kromka', 'plaster', 'puszka'];
  return indivisibleUnits.includes(norm);
}

/**
 * Wykrywa czy składnik jest niepodzielny, sprawdzając zarówno jednostkę jak i popularne nazwy
 * (np. "jajko", "jajka", "żółtko", "awokado", "jabłko" podane w sztukach).
 */
export function isIndivisibleIngredient(name?: string, unit?: string): boolean {
  if (isIndivisibleUnit(unit)) return true;
  const cleanName = (name || '').toLowerCase().trim();
  // Jajka w każdej odmianie gramatycznej podane w nieprecyzyjnej jednostce
  const eggWords = ['jajko', 'jajka', 'jajek', 'żółtko', 'białko jaja', 'jajo'];
  const hasEgg = eggWords.some((w) => cleanName.includes(w));
  const normUnit = normalizeNutritionUnit(unit);
  if (hasEgg && (normUnit === 'szt' || !unit || normUnit === 'porcja')) {
    return true;
  }
  return false;
}

export interface ScaledIngredientResult {
  amount: number;
  unit: string;
  kcal: number;
  protein: number;
  fat: number;
  carbs: number;
  isDiscreteRounded?: boolean; // Czy składnik w sztukach został zaokrąglony do liczby całkowitej
  originalAmount: number;
}

/**
 * Skaluje pojedynczy składnik wg mnożnika wielkości potrawy (multiplier > 0).
 * Zgodnie z zasadą:
 * - Jeśli mnożnik jest całkowity (np. x2, x3, x4), składniki w sztukach są po prostu mnożone: 2 jajka * 2 = 4 jajka.
 * - Jeśli mnożnik jest ułamkowy (np. x1.5, x0.7, x1.33 lub wynikający z target kcal):
 *   * składniki ciągłe (g, ml, łyżka, garść itp.) są płynnie skalowane i zaokrąglane do sensownej precyzji (np. 1g, 0.5 łyżki).
 *   * składniki dyskretne/w sztukach (np. jajka, szt, ząbek, puszka) NIE mogą być ułamkowe! Są zaokrąglane do najbliższej liczby całkowitej (min. 1 sztuka jeśli pierwotnie była >= 1).
 * Makroskładniki (kcal, b, t, w) składnika są proporcjonalnie wyliczane na podstawie nowej, rzeczywistej ilości składnika.
 */
export function scaleIngredient(
  ing: { name: string; amount: number; unit: string; kcal?: number; protein?: number; fat?: number; carbs?: number; category?: any },
  multiplier: number
): ScaledIngredientResult {
  const origAmt = Number(ing.amount) || 0;
  const origKcal = Number(ing.kcal) || 0;
  const origP = Number(ing.protein) || 0;
  const origF = Number(ing.fat) || 0;
  const origC = Number(ing.carbs) || 0;

  if (origAmt <= 0 || multiplier <= 0) {
    return {
      amount: 0,
      unit: ing.unit || 'g',
      kcal: 0,
      protein: 0,
      fat: 0,
      carbs: 0,
      originalAmount: origAmt,
    };
  }

  const isDiscrete = isIndivisibleIngredient(ing.name, ing.unit);
  const isIntegerMultiplier = Number.isInteger(multiplier) || Math.abs(multiplier - Math.round(multiplier)) < 0.001;

  let scaledAmount: number;
  let isDiscreteRounded = false;

  if (isDiscrete) {
    if (isIntegerMultiplier) {
      // Dla x2, x3 itp. dokładnie mnożymy liczbę sztuk
      scaledAmount = Math.max(1, Math.round(origAmt * Math.round(multiplier)));
    } else {
      // Dla mnożników ułamkowych zaokrąglamy do pełnej sztuki (min 1 szt, chyba że wyjściowo było 0)
      const rawCalculated = origAmt * multiplier;
      // Zaokrąglamy matematycznie (np. 1 * 1.5 = 1.5 -> 2, 1 * 1.2 = 1.2 -> 1)
      scaledAmount = Math.max(1, Math.round(rawCalculated));
      isDiscreteRounded = true;
    }
  } else {
    // Ciągłe jednostki: g, ml, kg, łyżka itp.
    const rawCalculated = origAmt * multiplier;
    const normUnit = normalizeNutritionUnit(ing.unit);

    if (normUnit === 'g' || normUnit === 'ml') {
      // Zaokrąglenie do 1g / 1ml (lub do 5g jeśli > 100g)
      scaledAmount = rawCalculated >= 50 ? Math.round(rawCalculated) : Math.round(rawCalculated * 10) / 10;
    } else if (normUnit === 'kg' || normUnit === 'l') {
      scaledAmount = Math.round(rawCalculated * 100) / 100;
    } else if (['łyżka', 'łyżeczka', 'szklanka', 'garść'].includes(normUnit)) {
      // Zaokrąglenie do połówki (np. 1.5 łyżki, 2.5 łyżeczki)
      scaledAmount = Math.round(rawCalculated * 2) / 2;
    } else {
      scaledAmount = Math.round(rawCalculated * 10) / 10;
    }
  }

  // Obliczenie rzeczywistego stosunku do pierwotnej ilości dla makr
  const actualRatio = origAmt > 0 ? scaledAmount / origAmt : multiplier;

  return {
    amount: scaledAmount,
    unit: ing.unit || 'g',
    kcal: Math.round(origKcal * actualRatio),
    protein: roundMacro(origP * actualRatio),
    fat: roundMacro(origF * actualRatio),
    carbs: roundMacro(origC * actualRatio),
    isDiscreteRounded,
    originalAmount: origAmt,
  };
}

/**
 * Oblicza optymalny mnożnik składników, aby potrawa osiągnęła zadaną docelową liczbę kalorii (targetMaxKcal).
 * Uwzględnia ograniczenie składników w sztukach.
 */
export function calculateMultiplierForTargetKcal(
  baseIngredients: Array<{ name: string; amount: number; unit: string; kcal?: number; protein?: number; fat?: number; carbs?: number; category?: any }>,
  targetMaxKcal: number
): {
  multiplier: number;
  resultingKcal: number;
  scaledIngredients: ScaledIngredientResult[];
} {
  const currentTotalKcal = baseIngredients.reduce((s, i) => s + (Number(i.kcal) || 0), 0) || 500;
  if (targetMaxKcal <= 0 || currentTotalKcal <= 0) {
    return {
      multiplier: 1,
      resultingKcal: currentTotalKcal,
      scaledIngredients: baseIngredients.map((i) => scaleIngredient(i, 1)),
    };
  }

  // Wstępny mnożnik
  let estMultiplier = targetMaxKcal / currentTotalKcal;
  // Ogranicz do rozsądnego przedziału 0.25x - 5.0x
  estMultiplier = Math.max(0.25, Math.min(5.0, Math.round(estMultiplier * 100) / 100));

  // Iteracyjne dopasowanie z uwzględnieniem skoków w całych sztukach
  let bestMultiplier = estMultiplier;
  let bestScaled = baseIngredients.map((i) => scaleIngredient(i, bestMultiplier));
  let bestKcal = bestScaled.reduce((s, i) => s + i.kcal, 0);

  // Jeśli z powodu zaokrąglenia jajek/sztuk przekraczamy targetMaxKcal i użytkownik chce "maksymalną ilość kalorii",
  // delikatnie korygujemy w dół krokami 0.02 aż suma kcal <= targetMaxKcal (lub do 10 kroków)
  if (bestKcal > targetMaxKcal && bestMultiplier > 0.3) {
    for (let step = 0; step < 12; step++) {
      const trialMult = Math.max(0.25, Math.round((bestMultiplier - 0.02 * (step + 1)) * 100) / 100);
      const trialScaled = baseIngredients.map((i) => scaleIngredient(i, trialMult));
      const trialKcal = trialScaled.reduce((s, i) => s + i.kcal, 0);
      if (trialKcal <= targetMaxKcal || trialMult <= 0.25) {
        bestMultiplier = trialMult;
        bestScaled = trialScaled;
        bestKcal = trialKcal;
        break;
      }
    }
  }

  return {
    multiplier: Math.round(bestMultiplier * 100) / 100,
    resultingKcal: bestKcal,
    scaledIngredients: bestScaled,
  };
}


