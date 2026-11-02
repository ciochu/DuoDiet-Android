import { FoodProduct, GroceryCategory } from '../types/diet';
import { suggestCategoryForProduct, normalizeCategory } from './productTaxonomy';

/**
 * Removes Polish diacritics for resilient fuzzy comparison
 */
export function removeDiacritics(str: string): string {
  return str
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/ł/g, 'l')
    .replace(/Ł/g, 'L');
}

/**
 * Stems common Polish noun endings (plural, declension cases)
 */
function stemPolishWord(w: string): string {
  let s = removeDiacritics(w.toLowerCase().trim());
  if (s.length <= 3) return s;

  // Common endings
  const suffixes = [
    'ow', 'om', 'ami', 'ach', 'em', 'ie', 'iu', 'ego', 'emu', 'ych', 'ym', 'ej',
    'ami', 'ka', 'ki', 'ke', 'ko', 'ku', 'y', 'e', 'a', 'u', 'i', 'o'
  ];

  // Specific common substitutions for food terms
  if (s.startsWith('jaj')) return 'jaj'; // jajka, jajko, jaja -> jaj
  if (s.startsWith('kurczak') || s.startsWith('drob')) return 'kurczak';
  if (s.startsWith('piers')) return 'piers';
  if (s.startsWith('pomidor')) return 'pomidor';
  if (s.startsWith('ziemniak') || s.startsWith('kartofel')) return 'ziemniak';
  if (s.startsWith('batat')) return 'batat';
  if (s.startsWith('cebul')) return 'cebul';
  if (s.startsWith('czosnek') || s.startsWith('czosnk')) return 'czosnek';
  if (s.startsWith('marchew')) return 'marchew';
  if (s.startsWith('ogork')) return 'ogorek';
  if (s.startsWith('twarog')) return 'twarog';
  if (s.startsWith('mlek')) return 'mleko';
  if (s.startsWith('jogurt')) return 'jogurt';
  if (s.startsWith('chleb')) return 'chleb';
  if (s.startsWith('bulek') || s.startsWith('bulk')) return 'bulka';
  if (s.startsWith('losos')) return 'losos';
  if (s.startsWith('dorsz')) return 'dorsz';
  if (s.startsWith('kabanos')) return 'kabanos';
  if (s.startsWith('oliw')) return 'oliwa';
  if (s.startsWith('masl')) return 'maslo';
  if (s.startsWith('ryz')) return 'ryz';
  if (s.startsWith('kasza') || s.startsWith('kasz')) return 'kasza';
  if (s.startsWith('makaron')) return 'makaron';

  for (const suf of suffixes) {
    if (s.length > suf.length + 3 && s.endsWith(suf)) {
      return s.slice(0, -suf.length);
    }
  }

  return s;
}

/**
 * Cleans and tokenizes a product name into sorted stemmed tokens
 */
export function getStemmedTokens(name: string): string[] {
  const clean = name
    .toLowerCase()
    .replace(/[(),.\-–/\\+*]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();

  // Noise words
  const stopWords = new Set([
    'z', 'ze', 'w', 'we', 'na', 'do', 'i', 'oraz', 'lub', 'typu', 'bez', 'swiezy', 'swieza', 'swieze',
    'krojony', 'krojona', 'krojone', 'klasa', 'opakowanie', 'szt', 'g', 'kg', 'ml', 'l'
  ]);

  return clean
    .split(' ')
    .filter((w) => w.length >= 2 && !stopWords.has(removeDiacritics(w)))
    .map(stemPolishWord)
    .sort();
}

/**
 * Computes canonical similarity key:
 * e.g. "Pierś z kurczaka" -> "kurczak_piers"
 *      "Kurczak - pierś"  -> "kurczak_piers"
 *      "Jajka"            -> "jaj"
 *      "Jajko"            -> "jaj"
 */
export function getProductSimilarityKey(name: string): string {
  const tokens = getStemmedTokens(name);
  if (tokens.length === 0) return removeDiacritics(name.toLowerCase().trim().replace(/[^a-z0-9]/g, ''));
  return Array.from(new Set(tokens)).join('_');
}

/**
 * Levenshtein distance for typo tolerance
 */
export function levenshteinDistance(a: string, b: string): number {
  const m = a.length;
  const n = b.length;
  if (m === 0) return n;
  if (n === 0) return m;

  const d: number[][] = [];
  for (let i = 0; i <= m; i++) {
    d[i] = [i];
  }
  for (let j = 0; j <= n; j++) {
    d[0][j] = j;
  }

  for (let i = 1; i <= m; i++) {
    for (let j = 1; j <= n; j++) {
      const cost = a[i - 1] === b[j - 1] ? 0 : 1;
      d[i][j] = Math.min(
        d[i - 1][j] + 1, // deletion
        d[i][j - 1] + 1, // insertion
        d[i - 1][j - 1] + cost // substitution
      );
    }
  }

  return d[m][n];
}

export interface MatchResult {
  product: FoodProduct;
  score: number; // 0 to 100
  exactCanonical: boolean;
}

/**
 * Finds matching products in catalog, avoiding typos and duplicates.
 * Returns matches ordered by relevance.
 */
export function findMatchingProducts(
  query: string,
  catalog: FoodProduct[],
  maxResults: number = 8
): MatchResult[] {
  const rawQ = query.trim();
  if (!rawQ || rawQ.length < 2) return [];

  const qKey = getProductSimilarityKey(rawQ);
  const qTokens = getStemmedTokens(rawQ);
  const qNormalized = removeDiacritics(rawQ.toLowerCase());

  const results: MatchResult[] = [];

  for (const prod of catalog) {
    const prodKey = getProductSimilarityKey(prod.name);
    const prodTokens = getStemmedTokens(prod.name);
    const prodNormalized = removeDiacritics(prod.name.toLowerCase());

    // 1. Exact canonical key match (e.g. "Pierś z kurczaka" vs "Kurczak - pierś", "Jajko" vs "Jajka")
    if (qKey && prodKey && (qKey === prodKey || qKey.includes(prodKey) || prodKey.includes(qKey))) {
      const score = qKey === prodKey ? 100 : 92;
      results.push({ product: prod, score, exactCanonical: qKey === prodKey });
      continue;
    }

    // 2. Barcode match
    if (prod.barcode && prod.barcode === rawQ) {
      results.push({ product: prod, score: 100, exactCanonical: true });
      continue;
    }

    // 3. Token overlap match
    if (qTokens.length > 0 && prodTokens.length > 0) {
      const common = qTokens.filter((t) => prodTokens.some((pt) => pt === t || pt.includes(t) || t.includes(pt)));
      if (common.length > 0) {
        const overlapScore = Math.round((common.length / Math.max(qTokens.length, prodTokens.length)) * 85);
        if (overlapScore >= 45) {
          results.push({ product: prod, score: overlapScore, exactCanonical: false });
          continue;
        }
      }
    }

    // 4. Substring or prefix match
    if (prodNormalized.includes(qNormalized)) {
      results.push({ product: prod, score: 80, exactCanonical: false });
      continue;
    }
    if (qNormalized.includes(prodNormalized)) {
      results.push({ product: prod, score: 75, exactCanonical: false });
      continue;
    }

    // 5. Typo tolerance (Levenshtein) on short single-word items
    if (rawQ.length >= 4 && prod.name.length >= 4) {
      const dist = levenshteinDistance(qNormalized, prodNormalized.slice(0, qNormalized.length));
      if (dist <= 1 && qNormalized.length >= 4) {
        results.push({ product: prod, score: 70, exactCanonical: false });
        continue;
      } else if (dist <= 2 && qNormalized.length >= 7) {
        results.push({ product: prod, score: 60, exactCanonical: false });
        continue;
      }
    }
  }

  // Deduplicate by product id and sort by highest score
  const uniqueMap = new Map<string, MatchResult>();
  for (const r of results) {
    const existing = uniqueMap.get(r.product.id);
    if (!existing || existing.score < r.score) {
      uniqueMap.set(r.product.id, r);
    }
  }

  const sorted = Array.from(uniqueMap.values()).sort((a, b) => b.score - a.score);
  return sorted.slice(0, maxResults);
}

/**
 * Checks if a product with the same canonical meaning already exists in the catalog.
 * Prevents duplicates like "Jajka" and "Jajko", or "Pierś z kurczaka" and "Kurczak - pierś".
 */
export function findDuplicateInCatalog(
  name: string,
  catalog: FoodProduct[]
): FoodProduct | null {
  const clean = name.trim();
  if (!clean) return null;

  const newKey = getProductSimilarityKey(clean);
  const newNorm = removeDiacritics(clean.toLowerCase());

  for (const prod of catalog) {
    // Exact name match (case & diacritic insensitive)
    if (removeDiacritics(prod.name.toLowerCase()) === newNorm) {
      return prod;
    }

    // Canonical key match
    const existingKey = getProductSimilarityKey(prod.name);
    if (newKey && existingKey && newKey === existingKey) {
      return prod;
    }

    // Typo match (distance <= 1 on similar length)
    if (Math.abs(newNorm.length - prod.name.length) <= 1 && newNorm.length >= 5) {
      const pNorm = removeDiacritics(prod.name.toLowerCase());
      if (levenshteinDistance(newNorm, pNorm) <= 1) {
        return prod;
      }
    }
  }

  return null;
}

/**
 * Creates an intelligent default FoodProduct when adding a truly new item
 */
export function buildNewFoodProduct(
  name: string,
  category?: GroceryCategory,
  macros?: Partial<FoodProduct>
): FoodProduct {
  const trimmed = name.trim();
  const displayName = trimmed.charAt(0).toUpperCase() + trimmed.slice(1);
  const cat = normalizeCategory(category || suggestCategoryForProduct(trimmed));

  // Sensible Polish standard nutrition per 100g based on category
  let defaultKcal = 100;
  let defaultProtein = 5;
  let defaultFat = 3;
  let defaultCarbs = 12;
  let defaultServing = 100;

  switch (cat) {
    case 'meat_fish':
      defaultKcal = 120;
      defaultProtein = 22;
      defaultFat = 3;
      defaultCarbs = 0;
      defaultServing = 150;
      break;
    case 'dairy_eggs':
      defaultKcal = 85;
      defaultProtein = 10;
      defaultFat = 4;
      defaultCarbs = 4;
      defaultServing = 150;
      break;
    case 'veggies_fruits':
      defaultKcal = 35;
      defaultProtein = 1.5;
      defaultFat = 0.3;
      defaultCarbs = 7;
      defaultServing = 150;
      break;
    case 'bread_bakery':
      defaultKcal = 250;
      defaultProtein = 8;
      defaultFat = 2;
      defaultCarbs = 50;
      defaultServing = 70;
      break;
    case 'dry_grains':
      defaultKcal = 350;
      defaultProtein = 11;
      defaultFat = 2;
      defaultCarbs = 70;
      defaultServing = 80;
      break;
    case 'fats_sauces':
      defaultKcal = 700;
      defaultProtein = 0;
      defaultFat = 78;
      defaultCarbs = 2;
      defaultServing = 15;
      break;
    case 'canned_jars':
      defaultKcal = 75;
      defaultProtein = 3;
      defaultFat = 1;
      defaultCarbs = 12;
      defaultServing = 100;
      break;
    case 'frozen':
      defaultKcal = 50;
      defaultProtein = 2.5;
      defaultFat = 0.5;
      defaultCarbs = 8;
      defaultServing = 200;
      break;
    case 'sweets_snacks':
      defaultKcal = 480;
      defaultProtein = 6;
      defaultFat = 24;
      defaultCarbs = 60;
      defaultServing = 40;
      break;
  }

  const id = `prod_${Date.now().toString(36)}_${Math.random().toString(36).substring(2, 6)}`;

  return {
    id,
    name: displayName,
    category: cat,
    servingSizeGrams: macros?.servingSizeGrams || defaultServing,
    kcalPer100g: macros?.kcalPer100g ?? defaultKcal,
    proteinPer100g: macros?.proteinPer100g ?? defaultProtein,
    fatPer100g: macros?.fatPer100g ?? defaultFat,
    carbsPer100g: macros?.carbsPer100g ?? defaultCarbs,
    fiberPer100g: macros?.fiberPer100g ?? 1,
    isCustom: true,
  };
}
