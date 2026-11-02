import { GroceryCategory } from '../types/diet';

export interface CategoryDefinition {
  id: GroceryCategory;
  label: string;
  icon: string;
  storage: 'fridge' | 'pantry' | 'freezer';
  shelfLifeSummary: string;
  bgClass: string;
  textClass: string;
  borderClass: string;
  badgeClass: string;
  keywords: string[];
}

export const PRODUCT_TAXONOMY: CategoryDefinition[] = [
  {
    id: 'dairy_eggs',
    label: 'Nabiał i jaja',
    icon: '🥛',
    storage: 'fridge',
    shelfLifeSummary: 'Jaja (3–4 tyg), sery twarde (3–4 tyg), twarogi/jogurty (1–2 tyg), mleko świeże (3–4 dni), UHT (6–9 mies)',
    bgClass: 'bg-blue-50',
    textClass: 'text-blue-800',
    borderClass: 'border-blue-200',
    badgeClass: 'bg-blue-50 text-blue-800 border-blue-200',
    keywords: [
      'jaj', 'jaja', 'jajo', 'jajko', 'jajka', 'eggs', 'mleko', 'ser', 'twaróg', 'mozzarella',
      'jogurt', 'skyr', 'kefir', 'maślanka', 'śmietana', 'feta', 'ricotta', 'parmezan',
      'cheddar', 'gouda', 'edam', 'camembert', 'brie', 'serek', 'mascarpone', 'gorgonzola',
      'napój owsiany', 'napój sojowy', 'kazeina'
    ],
  },
  {
    id: 'meat_fish',
    label: 'Mięso i ryby (lodówka)',
    icon: '🥩',
    storage: 'fridge',
    shelfLifeSummary: 'Świeże ryby (1–2 dni), drób/mielone (1–2 dni), w kawałku (3–5 dni), wędliny (3–5 dni / podsuszane 2–3 tyg)',
    bgClass: 'bg-rose-50',
    textClass: 'text-rose-800',
    borderClass: 'border-rose-200',
    badgeClass: 'bg-rose-50 text-rose-800 border-rose-200',
    keywords: [
      'kurczak', 'indyk', 'pierś z kurczaka', 'filet', 'drób', 'wołowina', 'wieprzowina',
      'schab', 'polędwica', 'karkówka', 'mięso mielone', 'mielone', 'gulasz', 'stek',
      'szynka', 'wędlina', 'kabanos', 'kabanosy', 'salami', 'parówki', 'boczek',
      'ryba', 'ryby', 'dorsz', 'łosoś', 'losos', 'pstrąg', 'tuńczyk świeży', 'krewetki', 'owoce morza'
    ],
  },
  {
    id: 'veggies_fruits',
    label: 'Warzywa i owoce',
    icon: '🥦',
    storage: 'fridge',
    shelfLifeSummary: 'Owoce miękkie (2–3 dni), liściaste (5–7 dni), warzywa twarde (2–3 tyg), jabłka/cytrusy (3–4 tyg), korzeniowe (1–2 mies)',
    bgClass: 'bg-emerald-50',
    textClass: 'text-emerald-800',
    borderClass: 'border-emerald-200',
    badgeClass: 'bg-emerald-50 text-emerald-800 border-emerald-200',
    keywords: [
      'pomidor', 'pomidory', 'ogórek', 'ogórki', 'marchew', 'marchewka', 'ziemniak', 'ziemniaki',
      'cebula', 'czosnek', 'papryka', 'cukinia', 'brokuł', 'brokuly', 'kalafior', 'sałata',
      'szpinak', 'rukola', 'roszponka', 'zioła', 'szczypiorek', 'natka', 'koperek',
      'jabłko', 'jabłka', 'banan', 'banany', 'cytryna', 'pomarańcza', 'mandarynki',
      'truskawki', 'maliny', 'borówki', 'jagody', 'awokado', 'gruszka', 'pieczarki', 'grzyby'
    ],
  },
  {
    id: 'bread_bakery',
    label: 'Pieczywo i wypieki',
    icon: '🥖',
    storage: 'pantry',
    shelfLifeSummary: 'Świeży chleb i bułki (2–4 dni), pieczywo pakowane/tortille (1–2 tyg)',
    bgClass: 'bg-amber-50',
    textClass: 'text-amber-900',
    borderClass: 'border-amber-200',
    badgeClass: 'bg-amber-50 text-amber-900 border-amber-200',
    keywords: [
      'chleb', 'bułka', 'bułki', 'bagietka', 'tost', 'chleb tostowy', 'tortilla', 'tortille',
      'pita', 'pity', 'drożdżówka', 'rogal', 'rogalik', 'chałka', 'kajzerka', 'grahamka',
      'pieczywo', 'chrupkie', 'wasa'
    ],
  },
  {
    id: 'dry_grains',
    label: 'Produkty suche i sypkie (spiżarnia)',
    icon: '🌾',
    storage: 'pantry',
    shelfLifeSummary: 'Makaron, ryż, kasza, mąka, kawa (1–2 lata), płatki owsiane (6–12 mies), przyprawy (1–3 lata), orzechy (6 mies)',
    bgClass: 'bg-stone-50',
    textClass: 'text-stone-800',
    borderClass: 'border-stone-200',
    badgeClass: 'bg-stone-50 text-stone-800 border-stone-200',
    keywords: [
      'makaron', 'ryż', 'kasza', 'kasza jaglana', 'kasza gryczana', 'bulgur', 'kuskus',
      'płatki owsiane', 'owsianka', 'musli', 'granola', 'mąka', 'mąka pszenna', 'cukier', 'sól',
      'kawa', 'kawa ziarnista', 'herbata', 'orzechy', 'orzechy włoskie', 'migdały', 'nerkowce',
      'nasiona', 'chia', 'słonecznik', 'dynia', 'siemię lniane', 'soczewica', 'ciecierzyca',
      'przyprawa', 'pieprz', 'oregano', 'bazylia sucha', 'cynamon'
    ],
  },
  {
    id: 'canned_jars',
    label: 'Konserwy, słoiki i przetwory',
    icon: '🥫',
    storage: 'pantry',
    shelfLifeSummary: 'Puszki fabryczne (2–4 lata), słoiki zamknięte (1–2 lata), otwarte słoiki w lodówce (1–2 tyg)',
    bgClass: 'bg-teal-50',
    textClass: 'text-teal-800',
    borderClass: 'border-teal-200',
    badgeClass: 'bg-teal-50 text-teal-800 border-teal-200',
    keywords: [
      'puszka', 'puszki', 'słoik', 'słoiki', 'dżem', 'powidła', 'konserwa', 'tuńczyk w puszce',
      'pomidory w puszce', 'kukurydza w puszce', 'fasola w puszce', 'ciecierzyca w puszce',
      'passata', 'przecier pomidorowy', 'koncentrat', 'ogórki konserwowe', 'ogórki kiszone',
      'oliwki w słoiku', 'pesto', 'pasta'
    ],
  },
  {
    id: 'fats_sauces',
    label: 'Tłuszcze i sosy',
    icon: '🫒',
    storage: 'fridge',
    shelfLifeSummary: 'Oliwa/olej (1–2 lata), majonez/ketchup zamknięte (6–12 mies), po otwarciu (2–3 mies), masło w lodówce (3–4 tyg)',
    bgClass: 'bg-yellow-50',
    textClass: 'text-yellow-800',
    borderClass: 'border-yellow-200',
    badgeClass: 'bg-yellow-50 text-yellow-800 border-yellow-200',
    keywords: [
      'olej', 'oliwa', 'oliwa z oliwek', 'olej rzepakowy', 'olej słonecznikowy', 'olej kokosowy',
      'masło', 'masło klarowane', 'ghee', 'margaryna', 'majonez', 'ketchup', 'musztarda',
      'sos sojowy', 'sos pomidorowy', 'ocet', 'ocet balsamiczny', 'sos czosnkowy'
    ],
  },
  {
    id: 'frozen',
    label: 'Mrożonki',
    icon: '🧊',
    storage: 'freezer',
    shelfLifeSummary: 'Warzywa/owoce mrożone (8–12 mies), mięso mrożone (3–6 mies), gotowe dania mrożone (3–4 mies)',
    bgClass: 'bg-cyan-50',
    textClass: 'text-cyan-800',
    borderClass: 'border-cyan-200',
    badgeClass: 'bg-cyan-50 text-cyan-800 border-cyan-200',
    keywords: [
      'mrożony', 'mrożona', 'mrożone', 'mrożonka', 'mrożonki', 'lody', 'pizza mrożona',
      'pierogi mrożone', 'frytki', 'warzywa na patelnię', 'mieszanka warzywna mrożona',
      'mrożone maliny', 'mrożone truskawki', 'kostki lodu'
    ],
  },
  {
    id: 'sweets_snacks',
    label: 'Słodycze i przekąski',
    icon: '🍫',
    storage: 'pantry',
    shelfLifeSummary: 'Czekolada/batony (1 rok), ciastka/wafelki (6 mies), chipsy/chrupki/paluszki (3–4 mies)',
    bgClass: 'bg-purple-50',
    textClass: 'text-purple-800',
    borderClass: 'border-purple-200',
    badgeClass: 'bg-purple-50 text-purple-800 border-purple-200',
    keywords: [
      'czekolada', 'baton', 'batonik', 'ciastka', 'wafelki', 'herbatniki', 'biszkopty',
      'chipsy', 'chrupki', 'paluszki', 'krakersy', 'nachos', 'popcorn', 'cukierki',
      'żelki', 'chałwa', 'wafel', 'słodycze'
    ],
  },
];

/**
 * Normalizuje kategorię (mapuje legacy nazwy takie jak 'produce' czy 'dairy_meat')
 */
export function normalizeCategory(category?: string | null): GroceryCategory {
  if (!category) return 'veggies_fruits';
  const c = category.toLowerCase().trim();

  if (c === 'produce') return 'veggies_fruits';
  if (c === 'dairy_meat') return 'dairy_eggs';
  if (c === 'fats_spices') return 'fats_sauces';
  if (c === 'other') return 'dry_grains';

  const match = PRODUCT_TAXONOMY.find((cat) => cat.id === c);
  return match ? (match.id as GroceryCategory) : 'veggies_fruits';
}

/**
 * Zwraca definicję kategorii na podstawie ID
 */
export function getCategoryDefinition(category?: string | null): CategoryDefinition {
  const norm = normalizeCategory(category);
  return PRODUCT_TAXONOMY.find((cat) => cat.id === norm) || PRODUCT_TAXONOMY[2]; // default veggies_fruits
}

/**
 * Inteligentnie sugeruje kategorię produktu na podstawie jego nazwy
 * (używane w formularzach, skanerze paragonów, bazie produktów i lodówce)
 */
export function suggestCategoryForProduct(name: string): GroceryCategory {
  if (!name || typeof name !== 'string') return 'veggies_fruits';
  const norm = name.toLowerCase().trim();

  // Sprawdź najpierw czy produkt nie jest jawnie oznaczony jako mrożonka
  if (norm.includes('mrożon') || norm.includes('mrozon') || norm.includes('lody')) {
    return 'frozen';
  }

  // Sprawdź czy to puszka lub słoik
  if (
    norm.includes('w puszce') ||
    norm.includes('w słoiku') ||
    norm.includes('słoik') ||
    norm.includes('puszka') ||
    norm.includes('passata') ||
    norm.includes('przecier') ||
    norm.includes('dżem') ||
    norm.includes('ogórki kiszone') ||
    norm.includes('ogórki konserwowe')
  ) {
    return 'canned_jars';
  }

  // Sprawdzanie słów kluczowych w każdej kategorii według wag
  for (const group of PRODUCT_TAXONOMY) {
    for (const kw of group.keywords) {
      if (norm.includes(kw)) {
        return group.id;
      }
    }
  }

  return 'veggies_fruits';
}
