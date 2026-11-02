import { FoodProduct, GroceryCategory } from '../types/diet';
import { suggestCategoryForProduct, normalizeCategory } from './productTaxonomy';
import { findDuplicateInCatalog, buildNewFoodProduct } from './productMatcher';
import { getProductPhotoUrl } from './imageUtils';
import {
  collection,
  doc,
  setDoc,
  deleteDoc,
  onSnapshot,
} from 'firebase/firestore';
import { db, handleFirestoreError, OperationType } from './firebase';

export const STARTER_FOOD_PRODUCTS: FoodProduct[] = [
  // --- 1. Mleko Łaciate UHT 3,2% (1 l) ---
  {
    id: 'prod_laciate_32_1l',
    name: 'Mleko Łaciate UHT 3,2% (1 l)',
    brand: 'Łaciate (Mlekpol)',
    barcode: '5900820000011',
    category: 'dairy_eggs',
    servingSizeGrams: 250,
    kcalPer100g: 60,
    proteinPer100g: 3.3,
    animalProteinPer100g: 3.3,
    plantProteinPer100g: 0.0,
    fatPer100g: 3.2,
    saturatedFatPer100g: 2.0,
    carbsPer100g: 4.7,
    netCarbsPer100g: 4.7,
    sugarsPer100g: 4.7,
    fiberPer100g: 0.0,
    tags: ['nabiał', 'mleko', 'uht', 'białko'],
    ingredients: 'Mleko krowie 3,2% tłuszczu, sterylizowane UHT.',
    allergens: ['mleko (w tym laktoza)'],
    isCustom: false,
  },
  // --- 2. Baton Snickers (50 g) ---
  {
    id: 'prod_snickers_50g',
    name: 'Baton Snickers (50 g)',
    brand: 'Mars',
    barcode: '5000159461122',
    category: 'sweets_snacks',
    servingSizeGrams: 50,
    kcalPer100g: 481,
    proteinPer100g: 8.6,
    fatPer100g: 22.5,
    saturatedFatPer100g: 7.9,
    carbsPer100g: 60.5,
    sugarsPer100g: 51.8,
    tags: ['słodycze', 'przekąski', 'orzechy', 'czekolada'],
    ingredients: 'Cukier, syrop glukozowy, orzeszki ziemne, odtłuszczone mleko w proszku, tłuszcz kakaowy, miazga kakaowa, olej słonecznikowy, laktoza.',
    allergens: ['orzeszki ziemne', 'mleko', 'soja'],
    isCustom: false,
  },
  // --- 3. Ketchup łagodny Pudliszki (480 g) ---
  {
    id: 'prod_ketchup_pudliszki_480g',
    name: 'Ketchup łagodny Pudliszki (480 g)',
    brand: 'Pudliszki',
    barcode: '5901588040117',
    category: 'fats_sauces',
    servingSizeGrams: 20,
    kcalPer100g: 153,
    proteinPer100g: 1.5,
    animalProteinPer100g: 0.0,
    plantProteinPer100g: 1.5,
    fatPer100g: 0.1,
    saturatedFatPer100g: 0.1,
    carbsPer100g: 35.0,
    netCarbsPer100g: 35.0,
    sugarsPer100g: 35.0,
    cholesterolPer100g: 0.0,
    tags: ['sosy', 'pomidory', 'przyprawy', 'wegańskie'],
    ingredients: 'Przecier pomidorowy (198 g pomidorów na 100 g ketchupu), cukier, ocet spirytusowy, sól, aromaty naturalne.',
    allergens: [],
    isCustom: false,
  },
  // --- 4. Majonez Dekoracyjny Winiary (400 ml) ---
  {
    id: 'prod_majonez_winiary_400ml',
    name: 'Majonez Dekoracyjny Winiary (400 ml)',
    brand: 'Winiary',
    barcode: '5900437012351',
    category: 'fats_sauces',
    servingSizeGrams: 15,
    kcalPer100g: 704,
    proteinPer100g: 1.5,
    animalProteinPer100g: 1.5,
    plantProteinPer100g: 0.0,
    fatPer100g: 76.3,
    saturatedFatPer100g: 5.3,
    carbsPer100g: 3.2,
    netCarbsPer100g: 3.2,
    sugarsPer100g: 2.3,
    fiberPer100g: 0.0,
    tags: ['sosy', 'tłuszcze', 'majonez', 'jaja'],
    ingredients: 'Olej rzepakowy rafinowany, żółtko jaja 6,0%, ocet, musztarda, cukier, sól, przyprawy, przeciwutleniacz (E385).',
    allergens: ['jaja', 'gorczyca'],
    isCustom: false,
  },
  // --- 5. Płatki owsiane górskie Kupiec (500 g) ---
  {
    id: 'prod_platki_owsiane_kupiec_500g',
    name: 'Płatki owsiane górskie Kupiec (500 g)',
    brand: 'Kupiec',
    barcode: '5904013054178',
    category: 'dry_grains',
    servingSizeGrams: 50,
    kcalPer100g: 376,
    proteinPer100g: 11.9,
    animalProteinPer100g: 0.0,
    plantProteinPer100g: 11.9,
    fatPer100g: 7.2,
    saturatedFatPer100g: 1.3,
    carbsPer100g: 62.4,
    netCarbsPer100g: 55.5,
    sugarsPer100g: 0.9,
    cholesterolPer100g: 0.0,
    fiberPer100g: 6.9,
    tags: ['śniadanie', 'zboża', 'błonnik', 'wegańskie', 'fit'],
    ingredients: '100% płatki owsiane górskie.',
    allergens: ['owies (gluten)'],
    isCustom: false,
  },
  // --- 6. Coca-Cola (Puszka 330 ml) ---
  {
    id: 'prod_coca_cola_330ml',
    name: 'Coca-Cola (Puszka 330 ml)',
    brand: 'The Coca-Cola Company',
    barcode: '5449000000996',
    category: 'sweets_snacks',
    servingSizeGrams: 330,
    kcalPer100g: 42,
    proteinPer100g: 0.0,
    animalProteinPer100g: 0.0,
    plantProteinPer100g: 0.0,
    fatPer100g: 0.0,
    saturatedFatPer100g: 0.0,
    monounsaturatedFatPer100g: 0.0,
    polyunsaturatedFatPer100g: 0.0,
    carbsPer100g: 10.6,
    netCarbsPer100g: 10.6,
    sugarsPer100g: 10.6,
    cholesterolPer100g: 0.0,
    fiberPer100g: 0.0,
    tags: ['napoje', 'gazowane', 'kofeina'],
    ingredients: 'Woda, cukier, dwutlenek węgla, barwnik E150d, kwas: kwas fosforowy, naturalne aromaty w tym kofeina.',
    allergens: [],
    isCustom: false,
  },
  {
    id: 'prod_piatnica_serek',
    name: 'Serek Wiejski naturalny',
    brand: 'Piątnica',
    barcode: '5900531000010',
    category: 'dairy_eggs',
    servingSizeGrams: 200,
    kcalPer100g: 97,
    proteinPer100g: 11,
    fatPer100g: 5,
    carbsPer100g: 2,
    fiberPer100g: 0,
    isCustom: false,
  },
  {
    id: 'prod_skyr_naturalny',
    name: 'Skyr jogurt typu islandzkiego naturalny',
    brand: 'Piątnica',
    barcode: '5900531002205',
    category: 'dairy_eggs',
    servingSizeGrams: 150,
    kcalPer100g: 65,
    proteinPer100g: 12,
    fatPer100g: 0,
    carbsPer100g: 4.1,
    fiberPer100g: 0,
    isCustom: false,
  },
  {
    id: 'prod_jaja_m',
    name: 'Jaja kurze z chowu ściółkowego klasa M',
    brand: 'Farma',
    barcode: '5901234567890',
    category: 'dairy_eggs',
    servingSizeGrams: 55,
    kcalPer100g: 143,
    proteinPer100g: 12.6,
    fatPer100g: 9.5,
    carbsPer100g: 0.7,
    fiberPer100g: 0,
    isCustom: false,
  },
  {
    id: 'prod_mleko_laciate_2',
    name: 'Mleko UHT 2,0%',
    brand: 'Łaciate',
    barcode: '5900820000014',
    category: 'dairy_eggs',
    servingSizeGrams: 250,
    kcalPer100g: 51,
    proteinPer100g: 3.4,
    fatPer100g: 2.0,
    carbsPer100g: 4.8,
    fiberPer100g: 0,
    isCustom: false,
  },
  {
    id: 'prod_piers_kurczaka',
    name: 'Filet z piersi kurczaka bez skóry',
    brand: 'Dolina Drobiu',
    barcode: '5902000001001',
    category: 'meat_fish',
    servingSizeGrams: 200,
    kcalPer100g: 110,
    proteinPer100g: 22,
    fatPer100g: 2.5,
    carbsPer100g: 0,
    fiberPer100g: 0,
    isCustom: false,
  },
  {
    id: 'prod_dorsz_filet',
    name: 'Dorsz atlantycki świeży filet',
    brand: 'Targ Rybny',
    barcode: '5902000002008',
    category: 'meat_fish',
    servingSizeGrams: 150,
    kcalPer100g: 82,
    proteinPer100g: 18,
    fatPer100g: 0.7,
    carbsPer100g: 0,
    fiberPer100g: 0,
    isCustom: false,
  },
  {
    id: 'prod_kabanosy_exclusive',
    name: 'Kabanosy Exclusive Wieprzowe',
    brand: 'Tarczyński',
    barcode: '5902890001015',
    category: 'meat_fish',
    servingSizeGrams: 50,
    kcalPer100g: 490,
    proteinPer100g: 29,
    fatPer100g: 41,
    carbsPer100g: 1.8,
    fiberPer100g: 0,
    isCustom: false,
  },
  {
    id: 'prod_pomidory_malinowe',
    name: 'Pomidory malinowe',
    brand: 'Polskie Warzywa',
    barcode: '5903000001011',
    category: 'veggies_fruits',
    servingSizeGrams: 150,
    kcalPer100g: 18,
    proteinPer100g: 0.9,
    fatPer100g: 0.2,
    carbsPer100g: 3.9,
    fiberPer100g: 1.2,
    isCustom: false,
  },
  {
    id: 'prod_banany',
    name: 'Banany świeże Premium',
    brand: 'Bio',
    barcode: '5903000002025',
    category: 'veggies_fruits',
    servingSizeGrams: 120,
    kcalPer100g: 89,
    proteinPer100g: 1.1,
    fatPer100g: 0.3,
    carbsPer100g: 23,
    fiberPer100g: 2.6,
    isCustom: false,
  },
  {
    id: 'prod_chleb_zytni',
    name: 'Chleb 100% żytni na zakwasie',
    brand: 'Piekarnia Tradycyjna',
    barcode: '5904000001018',
    category: 'bread_bakery',
    servingSizeGrams: 70,
    kcalPer100g: 225,
    proteinPer100g: 6.2,
    fatPer100g: 1.5,
    carbsPer100g: 46,
    fiberPer100g: 6.5,
    isCustom: false,
  },
  {
    id: 'prod_tortilla_pelnoziarnista',
    name: 'Tortilla pełnoziarnista wraps',
    brand: 'Mission',
    barcode: '5904000002022',
    category: 'bread_bakery',
    servingSizeGrams: 62,
    kcalPer100g: 290,
    proteinPer100g: 8.5,
    fatPer100g: 6.8,
    carbsPer100g: 48,
    fiberPer100g: 5.2,
    isCustom: false,
  },
  {
    id: 'prod_ryz_basmati',
    name: 'Ryż Basmati biały',
    brand: 'Sonko',
    barcode: '5900600001013',
    category: 'dry_grains',
    servingSizeGrams: 100,
    kcalPer100g: 355,
    proteinPer100g: 8.8,
    fatPer100g: 0.6,
    carbsPer100g: 78,
    fiberPer100g: 1.5,
    isCustom: false,
  },
  {
    id: 'prod_platki_owsiane',
    name: 'Płatki owsiane górskie',
    brand: 'Kupiec',
    barcode: '5900600002027',
    category: 'dry_grains',
    servingSizeGrams: 50,
    kcalPer100g: 366,
    proteinPer100g: 13.5,
    fatPer100g: 7.0,
    carbsPer100g: 58,
    fiberPer100g: 10,
    isCustom: false,
  },
  {
    id: 'prod_tunczyk_puszka',
    name: 'Tuńczyk w kawałkach w sosie własnym',
    brand: 'Rio Mare',
    barcode: '5900700001016',
    category: 'canned_jars',
    servingSizeGrams: 80,
    kcalPer100g: 101,
    proteinPer100g: 24,
    fatPer100g: 0.6,
    carbsPer100g: 0,
    fiberPer100g: 0,
    isCustom: false,
  },
  {
    id: 'prod_passata_pomidorowa',
    name: 'Passata pomidorowa klasyczna',
    brand: 'Mutti',
    barcode: '8005110000115',
    category: 'canned_jars',
    servingSizeGrams: 200,
    kcalPer100g: 36,
    proteinPer100g: 1.6,
    fatPer100g: 0.2,
    carbsPer100g: 5.1,
    fiberPer100g: 1.2,
    isCustom: false,
  },
  {
    id: 'prod_oliwa_monini',
    name: 'Oliwa z oliwek Extra Vergine Classico',
    brand: 'Monini',
    barcode: '8005510000012',
    category: 'fats_sauces',
    servingSizeGrams: 15,
    kcalPer100g: 824,
    proteinPer100g: 0,
    fatPer100g: 91.6,
    carbsPer100g: 0,
    fiberPer100g: 0,
    isCustom: false,
  },
  {
    id: 'prod_maslo_ekstra',
    name: 'Masło ekstra 82% tłuszczu',
    brand: 'Łaciate',
    barcode: '5900820000120',
    category: 'fats_sauces',
    servingSizeGrams: 10,
    kcalPer100g: 748,
    proteinPer100g: 0.7,
    fatPer100g: 82.5,
    carbsPer100g: 0.7,
    fiberPer100g: 0,
    isCustom: false,
  },
  {
    id: 'prod_warzywa_patelnia',
    name: 'Warzywa na patelnię klasyczne mrożone',
    brand: 'Hortex',
    barcode: '5900900001019',
    category: 'frozen',
    servingSizeGrams: 250,
    kcalPer100g: 45,
    proteinPer100g: 2.2,
    fatPer100g: 0.5,
    carbsPer100g: 6.8,
    fiberPer100g: 2.8,
    isCustom: false,
  },
  {
    id: 'prod_czekolada_gorzka',
    name: 'Czekolada Gorzka 70%',
    brand: 'E.Wedel',
    barcode: '5900100001012',
    category: 'sweets_snacks',
    servingSizeGrams: 25,
    kcalPer100g: 558,
    proteinPer100g: 9.8,
    fatPer100g: 39,
    carbsPer100g: 35,
    fiberPer100g: 11,
    isCustom: false,
  },
];

/**
 * Szuka produktu po kodzie kreskowym EAN w bazie OpenFoodFacts (darmowe publiczne API)
 */
export async function lookupOpenFoodFacts(barcode: string): Promise<Partial<FoodProduct> | null> {
  const cleanBarcode = barcode.trim().replace(/[^0-9]/g, '');
  if (cleanBarcode.length < 8) return null;

  try {
    const url = `https://world.openfoodfacts.org/api/v2/product/${cleanBarcode}.json`;
    const res = await fetch(url, { headers: { Accept: 'application/json' } });
    if (!res.ok) return null;

    const data = await res.json();
    if (data.status !== 1 || !data.product) return null;

    const p = data.product;
    const name = p.product_name_pl || p.product_name || 'Produkt ze skanu';
    const brand = p.brands || '';
    const nutriments = p.nutriments || {};

    const kcal = Math.round(
      Number(nutriments['energy-kcal_100g'] || nutriments['energy-kcal'] || 0)
    );
    const protein = Math.round(Number(nutriments.proteins_100g || nutriments.proteins || 0) * 10) / 10;
    const fat = Math.round(Number(nutriments.fat_100g || nutriments.fat || 0) * 10) / 10;
    const saturatedFat = nutriments['saturated-fat_100g'] !== undefined
      ? Math.round(Number(nutriments['saturated-fat_100g']) * 10) / 10
      : undefined;
    const carbs = Math.round(Number(nutriments.carbohydrates_100g || nutriments.carbohydrates || 0) * 10) / 10;
    const sugars = nutriments['sugars_100g'] !== undefined
      ? Math.round(Number(nutriments['sugars_100g']) * 10) / 10
      : undefined;
    const fiber = Math.round(Number(nutriments.fiber_100g || nutriments.fiber || 0) * 10) / 10;
    const netCarbs = fiber > 0 ? Math.max(0, Math.round((carbs - fiber) * 10) / 10) : carbs;
    const servingSize = Number(p.serving_quantity) || (p.product_quantity ? Number(p.product_quantity) : undefined) || 100;

    const category = suggestCategoryForProduct(`${name} ${brand}`);

    const imageUrl =
      p.image_front_url ||
      p.image_url ||
      p.image_front_small_url ||
      p.selected_images?.front?.display?.pl ||
      p.selected_images?.front?.small?.pl ||
      p.image_small_url ||
      undefined;

    const ingredients = p.ingredients_text_pl || p.ingredients_text || undefined;
    const allergens = Array.isArray(p.allergens_tags)
      ? p.allergens_tags.map((a: string) => a.replace(/^[a-z]+:/, '').replace(/_/g, ' '))
      : p.allergens ? [String(p.allergens)] : [];
    const salt = nutriments['salt_100g'] !== undefined
      ? Math.round(Number(nutriments['salt_100g']) * 100) / 100
      : undefined;

    return {
      name,
      brand,
      barcode: cleanBarcode,
      category,
      kcalPer100g: kcal,
      proteinPer100g: protein,
      fatPer100g: fat,
      saturatedFatPer100g: saturatedFat,
      carbsPer100g: carbs,
      netCarbsPer100g: netCarbs,
      sugarsPer100g: sugars,
      fiberPer100g: fiber,
      saltPer100g: salt,
      imageUrl,
      ingredients,
      allergens,
      servingSizeGrams: servingSize,
      isCustom: false,
    };
  } catch (err) {
    console.warn('OpenFoodFacts lookup failed:', err);
    return null;
  }
}

/**
 * Wyszukuje produkty w publicznej bazie Open Food Facts (OFF) po nazwie produktu.
 * Pobiera wartości odżywcze oraz oficjalne zdjęcie produktu.
 */
export async function searchOpenFoodFacts(query: string, limit = 8): Promise<FoodProduct[]> {
  const clean = query.trim();
  if (clean.length < 2) return [];

  try {
    const offUrl = `https://world.openfoodfacts.org/cgi/search.pl?search_terms=${encodeURIComponent(clean)}&search_simple=1&action=process&json=1&page_size=${limit}`;
    const headers: Record<string, string> = {
      Accept: 'application/json',
      'User-Agent': 'Duodiet - Web - Version 1.0 (https://duodiet.app)',
    };

    let res: Response;
    try {
      res = await fetch(`/api/products/search?q=${encodeURIComponent(clean)}&limit=${limit}`);
      if (!res.ok) throw new Error('Proxy fallback');
    } catch {
      res = await fetch(offUrl, { headers });
    }

    if (!res.ok) return [];
    const data = await res.json();
    const productsRaw: any[] = data.products || [];

    const results: FoodProduct[] = [];
    for (const p of productsRaw) {
      const name = p.product_name_pl || p.product_name || p.generic_name_pl || p.generic_name;
      if (!name || !name.trim()) continue;

      const brand = p.brands || '';
      const barcode = p.code || '';
      const nutriments = p.nutriments || {};

      const kcal = Math.round(
        Number(nutriments['energy-kcal_100g'] || nutriments['energy-kcal'] || 0)
      );
      const protein = Math.round(Number(nutriments.proteins_100g || nutriments.proteins || 0) * 10) / 10;
      const fat = Math.round(Number(nutriments.fat_100g || nutriments.fat || 0) * 10) / 10;
      const saturatedFat = nutriments['saturated-fat_100g'] !== undefined
        ? Math.round(Number(nutriments['saturated-fat_100g']) * 10) / 10
        : undefined;
      const carbs = Math.round(Number(nutriments.carbohydrates_100g || nutriments.carbohydrates || 0) * 10) / 10;
      const sugars = nutriments['sugars_100g'] !== undefined
        ? Math.round(Number(nutriments['sugars_100g']) * 10) / 10
        : undefined;
      const fiber = Math.round(Number(nutriments.fiber_100g || nutriments.fiber || 0) * 10) / 10;
      const salt = nutriments['salt_100g'] !== undefined
        ? Math.round(Number(nutriments['salt_100g']) * 100) / 100
        : undefined;

      const imageUrl =
        p.image_front_small_url ||
        p.image_front_url ||
        p.image_url ||
        p.image_small_url ||
        p.selected_images?.front?.small?.pl ||
        p.selected_images?.front?.display?.pl ||
        undefined;

      const ingredients = p.ingredients_text_pl || p.ingredients_text || undefined;
      const allergens = Array.isArray(p.allergens_tags)
        ? p.allergens_tags.map((a: string) => a.replace(/^[a-z]+:/, '').replace(/_/g, ' '))
        : p.allergens ? [String(p.allergens)] : [];

      const category = suggestCategoryForProduct(`${name} ${brand}`);

      results.push({
        id: `off_${barcode || Math.random().toString(36).substring(2, 9)}`,
        name: name.trim(),
        brand: brand.trim(),
        barcode: barcode.trim(),
        category,
        servingSizeGrams: Number(p.serving_quantity) || 100,
        kcalPer100g: kcal,
        proteinPer100g: protein,
        fatPer100g: fat,
        saturatedFatPer100g: saturatedFat,
        carbsPer100g: carbs,
        sugarsPer100g: sugars,
        fiberPer100g: fiber,
        saltPer100g: salt,
        imageUrl,
        ingredients,
        allergens,
        isCustom: false,
      });
    }

    return results;
  } catch (err) {
    console.warn('OpenFoodFacts search error:', err);
    return [];
  }
}

/**
 * Zapisuje produkt w bazie Open Food Facts (OFF).
 * Poświadczenia pobierane wyłącznie ze zmiennych środowiskowych (import.meta.env).
 * Payload pakowany w obiekt FormData i wysyłany metodą POST.
 * Nagłówek User-Agent identyfikuje aplikację Duodiet zgodnie z wymogami OFF.
 */
export async function saveProductToOFF(
  ean: string,
  name: string,
  ingredients: string
): Promise<Response> {
  const userId = import.meta.env.VITE_OFF_USER_ID;
  const password = import.meta.env.VITE_OFF_PASSWORD;
  const apiUrl = import.meta.env.VITE_OFF_API_URL || 'https://world.openfoodfacts.net';

  const formData = new FormData();
  if (userId) {
    formData.append('user_id', userId);
  }
  if (password) {
    formData.append('password', password);
  }
  formData.append('code', ean);
  formData.append('ean', ean);
  formData.append('product_name', name);
  formData.append('name', name);
  formData.append('ingredients_text', ingredients);
  formData.append('ingredients', ingredients);

  const response = await fetch(apiUrl, {
    method: 'POST',
    body: formData,
    headers: {
      'User-Agent': 'Duodiet - Web - Version 1.0 (https://duodiet.app)',
    },
  });

  return response;
}

/**
 * Subskrybuje bazę produktów dla gospodarstwa domowego
 */
export function subscribeFoodProducts(
  householdId: string,
  callback: (products: FoodProduct[]) => void
) {
  const enrichProducts = (prods: FoodProduct[]): FoodProduct[] => {
    return prods.map((p) => ({
      ...p,
      imageUrl: p.imageUrl && p.imageUrl.trim().length > 5 ? p.imageUrl : getProductPhotoUrl(p),
    }));
  };

  if (!householdId || householdId === 'hh_guest_demo') {
    const loadDemo = () => {
      try {
        const raw = localStorage.getItem('duodiet_custom_products');
        const custom: FoodProduct[] = raw ? JSON.parse(raw) : [];
        const merged = [...STARTER_FOOD_PRODUCTS, ...custom];
        callback(enrichProducts(merged));
      } catch {
        callback(enrichProducts(STARTER_FOOD_PRODUCTS));
      }
    };
    loadDemo();
    const handler = () => loadDemo();
    window.addEventListener('duodiet_products_updated', handler);
    return () => window.removeEventListener('duodiet_products_updated', handler);
  }

  const path = `households/${householdId}/products`;
  return onSnapshot(
    collection(db, 'households', householdId, 'products'),
    (snap) => {
      const dbProducts = snap.docs.map((d) => ({ id: d.id, ...d.data() } as FoodProduct));
      // Połącz produkty domyślne z zapisanymi w chmurze
      const mergedMap = new Map<string, FoodProduct>();
      for (const p of STARTER_FOOD_PRODUCTS) mergedMap.set(p.id, p);
      for (const p of dbProducts) mergedMap.set(p.id, p);
      const list = enrichProducts(Array.from(mergedMap.values()));
      list.sort((a, b) => a.name.localeCompare(b.name, 'pl'));
      callback(list);
    },
    (err) => handleFirestoreError(err, OperationType.LIST, path)
  );
}

/**
 * Zapisuje produkt w bazie danych produktów
 */
export async function saveFoodProduct(householdId: string, product: FoodProduct): Promise<void> {
  const cleanCat = normalizeCategory(product.category);
  const toSave: FoodProduct = {
    ...product,
    category: cleanCat,
    householdId,
    updatedAt: new Date().toISOString(),
  };

  if (!householdId || householdId === 'hh_guest_demo') {
    try {
      const raw = localStorage.getItem('duodiet_custom_products');
      let custom: FoodProduct[] = raw ? JSON.parse(raw) : [];
      const idx = custom.findIndex((p) => p.id === product.id);
      if (idx >= 0) {
        custom[idx] = toSave;
      } else {
        custom.push(toSave);
      }
      localStorage.setItem('duodiet_custom_products', JSON.stringify(custom));
      window.dispatchEvent(new Event('duodiet_products_updated'));
    } catch (e) {
      console.warn('Demo product save error:', e);
    }
    return;
  }

  const path = `households/${householdId}/products/${product.id}`;
  try {
    await setDoc(doc(db, 'households', householdId, 'products', product.id), toSave);
  } catch (err) {
    handleFirestoreError(err, OperationType.WRITE, path);
    throw err;
  }
}

/**
 * Usuwa produkt z bazy
 */
export async function deleteFoodProduct(householdId: string, productId: string): Promise<void> {
  if (!householdId || householdId === 'hh_guest_demo') {
    try {
      const raw = localStorage.getItem('duodiet_custom_products');
      if (raw) {
        let custom: FoodProduct[] = JSON.parse(raw);
        custom = custom.filter((p) => p.id !== productId);
        localStorage.setItem('duodiet_custom_products', JSON.stringify(custom));
        window.dispatchEvent(new Event('duodiet_products_updated'));
      }
    } catch {}
    return;
  }

  const path = `households/${householdId}/products/${productId}`;
  try {
    await deleteDoc(doc(db, 'households', householdId, 'products', productId));
  } catch (err) {
    handleFirestoreError(err, OperationType.DELETE, path);
    throw err;
  }
}

/**
 * Automatycznie rejestruje produkt w Bazie Produktów jeśli jest nowy.
 * Zapobiega duplikatom i literówkom (np. Jajka vs Jajko, Pierś z kurczaka vs Kurczak - pierś).
 * Zwraca istniejący lub nowo utworzony FoodProduct.
 */
export async function registerProductIfNew(
  householdId: string,
  productName: string,
  category?: GroceryCategory,
  existingCatalog: FoodProduct[] = [],
  partialMacros?: Partial<FoodProduct>
): Promise<{ product: FoodProduct; isNew: boolean }> {
  const clean = productName.trim();
  if (!clean) {
    throw new Error('Nazwa produktu nie może być pusta');
  }

  // 1. Sprawdź duplikat semantyczny i literówki
  const duplicate = findDuplicateInCatalog(clean, existingCatalog);
  if (duplicate) {
    return { product: duplicate, isNew: false };
  }

  // 2. Utwórz nowy produkt z automatycznym makro i kategorią
  const newProd = buildNewFoodProduct(clean, category, partialMacros);

  // 3. Zapisz w bazie produktów gospodarstwa domowego (lub pamięci demo)
  await saveFoodProduct(householdId, newProd);

  return { product: newProd, isNew: true };
}

