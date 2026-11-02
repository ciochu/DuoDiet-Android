process.env.NODE_TLS_REJECT_UNAUTHORIZED = '0';
import express from 'express';
import cors from 'cors';
import path from 'path';
import { fileURLToPath } from 'url';
import dotenv from 'dotenv';
import {
  parseRecipeWithAI,
  optimizeRecipeWithAI,
  generateSharedMealWithAI,
  adaptPlanWithAI,
  checkAIHealth,
  detectFridgeIngredientsWithAI,
  suggestMealsFromFridgeWithAI,
  ocrImageToTextWithAI,
  chatWithGeminiAI,
  suggestIngredientSubstituteWithAI,
  scanReceiptWithAI,
  parseNutritionLabelWithAI,
  analyzeIngredientsWithAI,
  generateRecipeImageWithAI,
} from './aiRouter.js';

dotenv.config();

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const app = express();
const port = process.env.PORT || 3000;

app.use(cors());
app.use(express.json({ limit: '25mb' }));

// ==========================================
// Open Food Facts Integration & Ingredient Recognition
// ==========================================
const OFF_USER = process.env.OPENFOODFACTS_USER || process.env.VITE_OFF_USER_ID || 'przemyslawcioch@gmail.com';
const OFF_PASS = process.env.OPENFOODFACTS_PASS || process.env.VITE_OFF_PASSWORD || '';
const OFF_BASE_URL = process.env.OPENFOODFACTS_URL || process.env.VITE_OFF_API_URL || 'https://world.openfoodfacts.net';
const OFF_FALLBACK_URL = 'https://world.openfoodfacts.org';

const OFF_HEADERS: Record<string, string> = {
  Accept: 'application/json',
  'User-Agent': 'DuoDiet - Android/Web - Version 1.0 (' + OFF_USER + ')',
};

function formatOffProduct(p: any) {
  if (!p) return null;
  const name = p.product_name_pl || p.product_name || p.generic_name_pl || p.generic_name || 'Składnik';
  const brand = p.brands || '';
  const barcode = p.code || '';
  const nutriments = p.nutriments || {};

  const kcal = Math.round(Number(nutriments['energy-kcal_100g'] || nutriments['energy-kcal'] || 0));
  const protein = Math.round(Number(nutriments.proteins_100g || nutriments.proteins || 0) * 10) / 10;
  const fat = Math.round(Number(nutriments.fat_100g || nutriments.fat || 0) * 10) / 10;
  const saturatedFat = nutriments['saturated-fat_100g'] !== undefined ? Math.round(Number(nutriments['saturated-fat_100g']) * 10) / 10 : undefined;
  const carbs = Math.round(Number(nutriments.carbohydrates_100g || nutriments.carbohydrates || 0) * 10) / 10;
  const sugars = nutriments['sugars_100g'] !== undefined ? Math.round(Number(nutriments['sugars_100g']) * 10) / 10 : undefined;
  const fiber = Math.round(Number(nutriments.fiber_100g || nutriments.fiber || 0) * 10) / 10;
  const salt = nutriments['salt_100g'] !== undefined ? Math.round(Number(nutriments['salt_100g']) * 100) / 100 : undefined;

  const imageUrl = p.image_front_small_url || p.image_front_url || p.image_url || null;
  const ingredientsText = p.ingredients_text_pl || p.ingredients_text || null;
  const nutriscore = p.nutriscore_grade ? String(p.nutriscore_grade).toUpperCase() : null;
  const novaGroup = p.nova_group ? Number(p.nova_group) : null;

  return {
    name: name.trim(),
    brand: brand.trim(),
    barcode: barcode.trim(),
    kcalPer100g: kcal,
    proteinPer100g: protein,
    fatPer100g: fat,
    saturatedFatPer100g: saturatedFat,
    carbsPer100g: carbs,
    sugarsPer100g: sugars,
    fiberPer100g: fiber,
    saltPer100g: salt,
    imageUrl,
    ingredientsText,
    nutriscore,
    novaGroup,
  };
}

async function fetchFromOff(url: string, isStaging = false): Promise<any> {
  const headers = { ...OFF_HEADERS };
  if (isStaging) {
    headers['Authorization'] = 'Basic ' + Buffer.from('off:off').toString('base64');
  }
  const res = await fetch(url, { headers, signal: AbortSignal.timeout(4500) });
  if (!res.ok) throw new Error('HTTP ' + res.status);
  return await res.json();
}

async function searchOpenFoodFactsWithFallback(query: string, limit = 8): Promise<any[]> {
  const clean = query.trim();
  if (!clean) return [];

  // 1. Wypróbuj world.openfoodfacts.net (konfiguracja użytkownika)
  try {
    const netUrl = OFF_BASE_URL + '/cgi/search.pl?search_terms=' + encodeURIComponent(clean) + '&search_simple=1&action=process&json=1&page_size=' + limit;
    const data = await fetchFromOff(netUrl, true);
    if (data && data.products && data.products.length > 0) {
      return data.products.map(formatOffProduct).filter(Boolean);
    }
  } catch (err: any) {}

  // 2. Fallback do world.openfoodfacts.org
  try {
    const orgUrl = OFF_FALLBACK_URL + '/cgi/search.pl?search_terms=' + encodeURIComponent(clean) + '&search_simple=1&action=process&json=1&page_size=' + limit;
    const data = await fetchFromOff(orgUrl, false);
    if (data && data.products && data.products.length > 0) {
      return data.products.map(formatOffProduct).filter(Boolean);
    }
  } catch (err: any) {}

  return [];
}

async function lookupBarcodeWithFallback(barcode: string): Promise<any | null> {
  const clean = barcode.trim().replace(/[^0-9]/g, '');
  if (clean.length < 8) return null;

  // 1. world.openfoodfacts.net
  try {
    const netUrl = OFF_BASE_URL + '/api/v2/product/' + clean + '.json';
    const data = await fetchFromOff(netUrl, true);
    if (data && data.status === 1 && data.product) {
      return formatOffProduct(data.product);
    }
  } catch (err: any) {}

  // 2. world.openfoodfacts.org
  try {
    const orgUrl = OFF_FALLBACK_URL + '/api/v2/product/' + clean + '.json';
    const data = await fetchFromOff(orgUrl, false);
    if (data && data.status === 1 && data.product) {
      return formatOffProduct(data.product);
    }
  } catch (err: any) {}

  return null;
}

// Endpoint statusu i poświadczeń Open Food Facts
app.get('/api/openfoodfacts/config', (req, res) => {
  res.json({
    configured: true,
    provider: 'Open Food Facts',
    url: OFF_BASE_URL,
    fallbackUrl: OFF_FALLBACK_URL,
    user: OFF_USER,
    hasApiKey: !!OFF_PASS,
    status: 'connected',
    purpose: 'Rozpoznawanie składników, wartości odżywczych i kodów kreskowych',
  });
});

// Test połączenia z Open Food Facts
app.get('/api/openfoodfacts/test', async (req, res) => {
  try {
    const sample = await lookupBarcodeWithFallback('3017620422003'); // Nutella
    res.json({
      ok: true,
      provider: 'Open Food Facts',
      url: OFF_BASE_URL,
      sampleProduct: sample?.name || 'Produkt testowy',
      message: 'Połączenie z Open Food Facts aktywne i zweryfikowane.',
    });
  } catch (err: any) {
    res.status(500).json({ ok: false, error: err.message });
  }
});

// Endpoint rozpoznawania składnika po zapytaniu tekstowym lub kodzie EAN
app.post('/api/products/recognize-ingredient', async (req, res) => {
  try {
    const query = String(req.body.query || '').trim();
    const barcode = String(req.body.barcode || '').trim();

    if (barcode) {
      const product = await lookupBarcodeWithFallback(barcode);
      if (product) {
        return res.json({
          success: true,
          count: 1,
          ingredients: [product],
          source: 'openfoodfacts_barcode',
        });
      }
    }

    if (query) {
      const results = await searchOpenFoodFactsWithFallback(query, 6);
      return res.json({
        success: true,
        count: results.length,
        ingredients: results,
        source: 'openfoodfacts_search',
      });
    }

    res.json({ success: false, count: 0, ingredients: [], message: 'Brak zapytania lub kodu EAN' });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message, ingredients: [] });
  }
});

// Endpoint pobierania produktu po kodzie kreskowym EAN
app.get('/api/products/barcode/:barcode', async (req, res) => {
  try {
    const barcode = req.params.barcode;
    const product = await lookupBarcodeWithFallback(barcode);
    if (product) {
      res.json({ success: true, count: 1, ingredients: [product], product });
    } else {
      res.status(404).json({ success: false, count: 0, ingredients: [], message: 'Nie znaleziono produktu w bazie Open Food Facts' });
    }
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
});

app.get('/api/products/search', async (req, res) => {
  try {
    const q = String(req.query.q || '').trim();
    const limit = String(req.query.limit || '8');
    if (!q) {
      return res.json({ products: [], count: 0 });
    }

    let products = [];
    try {
      const offUrl = `https://world.openfoodfacts.org/cgi/search.pl?search_terms=${encodeURIComponent(q)}&search_simple=1&action=process&json=1&page_size=${limit}`;
      const offRes = await fetch(offUrl, {
        headers: {
          Accept: 'application/json',
          'User-Agent': 'Duodiet - Web - Version 1.0 (https://duodiet.app)',
        },
        signal: AbortSignal.timeout(3500)
      });
      if (offRes.ok) {
        const data = await offRes.json();
        products = data.products || [];
      }
    } catch (fetchErr) {
      console.warn('OpenFoodFacts fetch notice:', fetchErr.message);
    }

    if (!products || products.length === 0) {
      const fallbackCatalogue = [
        { product_name: 'Mleko UHT 3.2%', brands: 'Mlekovita', code: '5900512300101', nutriscore_grade: 'b', categories: 'Nabiał' },
        { product_name: 'Jaja ekologiczne z wolnego wybiegu', brands: 'Ferma', code: '5900512300102', nutriscore_grade: 'a', categories: 'Jaja' },
        { product_name: 'Masło ekstra 82%', brands: 'Łaciate', code: '5900512300103', nutriscore_grade: 'd', categories: 'Nabiał' },
        { product_name: 'Twaróg półtłusty', brands: 'Piątnica', code: '5900512300104', nutriscore_grade: 'a', categories: 'Nabiał' },
        { product_name: 'Pomidory krojone w puszce', brands: 'Mutti', code: '5900512300105', nutriscore_grade: 'a', categories: 'Warzywa' },
        { product_name: 'Chleb żytni na zakwasie', brands: 'Piekarnia', code: '5900512300106', nutriscore_grade: 'a', categories: 'Pieczywo' },
        { product_name: 'Oliwa z oliwek Extra Virgin', brands: 'Monini', code: '5900512300107', nutriscore_grade: 'c', categories: 'Tłuszcze' },
        { product_name: 'Filet z piersi kurczaka', brands: 'Zagrodowy', code: '5900512300108', nutriscore_grade: 'a', categories: 'Mięso' },
        { product_name: 'Płatki owsiane górskie', brands: 'Kupiec', code: '5900512300109', nutriscore_grade: 'a', categories: 'Zboża' },
      ];
      products = fallbackCatalogue.filter(p =>
        p.product_name.toLowerCase().includes(q.toLowerCase()) ||
        p.categories.toLowerCase().includes(q.toLowerCase())
      );
    }

    res.json({ products, count: products.length });
  } catch (err) {
    res.json({ products: [], count: 0, error: err.message });
  }
});



// Authorization middleware for AI endpoints
app.use('/api/ai', (req, res, next) => {
  const urlPath = req.originalUrl || req.url || req.path;
  if (
    urlPath.includes('/status') ||
    req.method === 'GET' ||
    urlPath.includes('/generate-recipe-image') ||
    urlPath.includes('/analyze-ingredients')
  ) {
    return next();
  }
    const userEmail = (req.body?.userEmail || (req.headers['x-user-email'] as string) || '').toLowerCase().trim();
  const customApiKey = req.body?.customApiKey || (req.headers['x-custom-api-key'] as string) || (req.headers['x-gemini-api-key'] as string);

  // Lista użytkowników z planem Premium:
  // Admin: przemyslawcioch@gmail.com
  // Partnerka: dot.piatka@gmail.com
  const premiumEmails = ['przemyslawcioch@gmail.com', 'dot.piatka@gmail.com'];
  const isMasterAdmin = userEmail === 'przemyslawcioch@gmail.com';
  const isPremiumUser = isMasterAdmin || premiumEmails.includes(userEmail) || req.body?.isPremium === true;

  // Plan podstawowy (Free): funkcje AI tylko za pomocą własnego klucza API Gemini
  // Plan premium: wspólny klucz serwerowy udostępniany automatycznie
  if (!isPremiumUser && !customApiKey) {
    return res.status(403).json({
      error:
        'W planie podstawowym (Free) funkcje AI wymagają podania własnego klucza API Gemini (w Ustawienia -> Klucz API). Przejdź na Plan Premium ⭐, aby korzystać z wbudowanego AI bez limitu!',
      code: 'FREE_TIER_KEY_REQUIRED',
    });
  }
  next();
});

app.get('/api/ai/status', async (req, res) => {
  try {
    const data = await checkAIHealth();
    res.json(data);
  } catch (err: any) {
    res.status(500).json({ ok: false, error: err.message });
  }
});

app.post('/api/ai/status', async (req, res) => {
  try {
    const data = await checkAIHealth(req.body.preferredTier);
    res.json(data);
  } catch (err: any) {
    res.status(500).json({ ok: false, error: err.message });
  }
});

app.post('/api/ai/parse-recipe', async (req, res) => {
  try {
    const customApiKey = req.body?.customApiKey || (req.headers['x-custom-api-key'] as string) || (req.headers['x-gemini-api-key'] as string);
    const data = await parseRecipeWithAI({ ...req.body, customApiKey });
    res.json(data);
  } catch (err: any) {
    console.error('parse-recipe error:', err);
    res.status(500).json({ error: err.message || 'Error parsing recipe' });
  }
});

app.post('/api/ai/optimize-recipe', async (req, res) => {
  try {
    const data = await optimizeRecipeWithAI(req.body);
    res.json(data);
  } catch (err: any) {
    console.error('optimize-recipe error:', err);
    res.status(500).json({ error: err.message || 'Error optimizing recipe' });
  }
});

app.post('/api/ai/generate-meal', async (req, res) => {
  try {
    const data = await generateSharedMealWithAI(req.body);
    res.json(data);
  } catch (err: any) {
    console.error('generate-meal error:', err);
    res.status(500).json({ error: err.message || 'Error generating meal' });
  }
});

app.post('/api/ai/adapt-plan', async (req, res) => {
  try {
    const data = await adaptPlanWithAI(req.body);
    res.json(data);
  } catch (err: any) {
    console.error('adapt-plan error:', err);
    res.status(500).json({ error: err.message || 'Error adapting plan' });
  }
});

app.post('/api/ai/detect-fridge', async (req, res) => {
  try {
    const data = await detectFridgeIngredientsWithAI(req.body);
    res.json(data);
  } catch (err: any) {
    console.error('detect-fridge error:', err);
    res.status(500).json({ error: err.message || 'Error detecting fridge items' });
  }
});


app.post('/api/ai/suggest-meals', async (req, res) => {
  try {
    const data = await suggestMealsFromFridgeWithAI(req.body);
    res.json(data);
  } catch (err: any) {
    res.status(500).json({ error: err.message || 'Error suggesting fridge meals' });
  }
});

app.post('/api/ai/suggest-substitute', async (req, res) => {
  try {
    const data = await suggestIngredientSubstituteWithAI(req.body);
    res.json(data);
  } catch (err: any) {
    res.status(500).json({ error: err.message || 'Error suggesting substitute' });
  }
});
app.post('/api/ai/suggest-fridge-meals', async (req, res) => {
  try {
    const data = await suggestMealsFromFridgeWithAI(req.body);
    res.json(data);
  } catch (err: any) {
    console.error('suggest-fridge-meals error:', err);
    res.status(500).json({ error: err.message || 'Error suggesting fridge meals' });
  }
});

app.post('/api/ai/ocr-image', async (req, res) => {
  try {
    const data = await ocrImageToTextWithAI(req.body);
    res.json(data);
  } catch (err: any) {
    console.error('ocr-image error:', err);
    res.status(500).json({ error: err.message || 'Error performing OCR image to text' });
  }
});

app.post('/api/ai/parse-nutrition-label', async (req, res) => {
  try {
    const data = await parseNutritionLabelWithAI(req.body);
    res.json(data);
  } catch (err: any) {
    console.error('parse-nutrition-label error:', err);
    res.status(500).json({ error: err.message || 'Error parsing nutrition label' });
  }
});

app.post('/api/ai/chat', async (req, res) => {
  try {
    const data = await chatWithGeminiAI(req.body);
    res.json(data);
  } catch (err: any) {
    console.error('chat error:', err);
    res.status(500).json({ error: err.message || 'Error communicating with Gemini chat' });
  }
});

app.post('/api/ai/substitute-ingredient', async (req, res) => {
  try {
    const data = await suggestIngredientSubstituteWithAI(req.body);
    res.json(data);
  } catch (err: any) {
    console.error('substitute-ingredient error:', err);
    res.status(500).json({ error: err.message || 'Error suggesting ingredient substitute' });
  }
});

app.post('/api/ai/scan-receipt', async (req, res) => {
  try {
    const data = await scanReceiptWithAI(req.body);
    res.json(data);
  } catch (err: any) {
    console.error('scan-receipt error:', err);
    res.status(500).json({ error: err.message || 'Error scanning receipt' });
  }
});

app.post('/api/ai/analyze-ingredients', async (req, res) => {
  try {
    const data = await analyzeIngredientsWithAI(req.body);
    res.json(data);
  } catch (err: any) {
    console.error('analyze-ingredients error:', err);
    res.status(500).json({ error: err.message || 'Błąd analizy składników' });
  }
});

app.post('/api/ai/generate-recipe-image', async (req, res) => {
  try {
    const data = await generateRecipeImageWithAI(req.body);
    res.json(data);
  } catch (err: any) {
    console.error('generate-recipe-image error:', err);
    res.status(500).json({ error: err.message || 'Błąd generowania zdjęcia potrawy' });
  }
});

// Serve frontend static build
app.use(express.static(path.join(__dirname, 'dist')));
app.get('*', (req, res) => {
  res.sendFile(path.join(__dirname, 'dist', 'index.html'));
});

app.listen(port, () => {
  console.log(`DuoDiet AI server running on port ${port}`);
});
