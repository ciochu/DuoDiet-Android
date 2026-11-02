/**
 * DuoDiet AI - Food Shelf Life & Expiration Rules
 * 
 * Automatycznie wylicza termin przydatności do spożycia produktów spożywczych
 * na podstawie nazwy artykułu oraz kategorii przechowywania zgodnie z wytycznymi użytkownika.
 */

export interface ShelfLifeRuleResult {
  categoryGroup: string;
  subCategoryName: string;
  days: number;
  shelfLifeDescription: string;
  recommendedStorage: 'fridge' | 'pantry' | 'freezer';
}

export interface ShelfLifeCategoryPreset {
  id: string;
  groupName: string;
  icon: string;
  items: Array<{
    name: string;
    days: number;
    description: string;
    keywords: string[];
    storage: 'fridge' | 'pantry' | 'freezer';
  }>;
}

export const SHELF_LIFE_CATEGORIES: ShelfLifeCategoryPreset[] = [
  {
    id: 'dairy_eggs',
    groupName: 'Nabiał i jaja',
    icon: '🥛',
    items: [
      {
        name: 'Jaja',
        days: 24, // 3–4 tygodnie
        description: '3–4 tygodnie w lodówce',
        keywords: ['jaj', 'jaja', 'jajo', 'jajko', 'jajka', 'eggs'],
        storage: 'fridge',
      },
      {
        name: 'Sery twarde (żółte, parmezan)',
        days: 25, // 3–4 tygodnie
        description: '3–4 tygodnie w lodówce',
        keywords: ['ser żółty', 'parmezan', 'parmigiano', 'cheddar', 'gouda', 'edam', 'grana padano', 'ser twardy', 'ser tylżycki'],
        storage: 'fridge',
      },
      {
        name: 'Sery miękkie i jogurty',
        days: 10, // 1–2 tygodnie
        description: '1–2 tygodnie w lodówce (twaróg, mozzarella, jogurty, skyr)',
        keywords: [
          'twaróg', 'mozzarella', 'jogurt', 'skyr', 'kefir', 'maślanka', 'feta', 'ricotta',
          'camembert', 'brie', 'serek wiejski', 'mascarpone', 'gorgonzola', 'serek'
        ],
        storage: 'fridge',
      },
      {
        name: 'Mleko świeże (po otwarciu)',
        days: 4, // 3–4 dni
        description: '3–4 dni w lodówce po otwarciu',
        keywords: ['mleko świeże', 'mleko pasteryzowane', 'mleko bio', 'mleko owsiane świeże'],
        storage: 'fridge',
      },
      {
        name: 'Mleko UHT (fabrycznie zamknięte)',
        days: 210, // 6–9 miesięcy (~7 miesięcy)
        description: '6–9 miesięcy (zamknięte)',
        keywords: ['mleko uht', 'mleko karton', 'uht', 'napój sojowy uht', 'napój owsiany uht'],
        storage: 'pantry',
      },
    ],
  },
  {
    id: 'meat_fish',
    groupName: 'Mięso i ryby (lodówka)',
    icon: '🥩',
    items: [
      {
        name: 'Świeże ryby i owoce morza',
        days: 2, // 1–2 dni
        description: '1–2 dni w lodówce',
        keywords: ['ryba', 'ryby', 'dorsz', 'łosoś', 'losos', 'pstrąg', 'krewetki', 'małże', 'tuńczyk świeży', 'owoce morza', 'filet z ryby'],
        storage: 'fridge',
      },
      {
        name: 'Mięso mielone i surowy drób',
        days: 2, // 1–2 dni
        description: '1–2 dni w lodówce',
        keywords: [
          'mięso mielone', 'mielone', 'drób', 'kurczak', 'indyk', 'pierś z kurczaka',
          'filet z kurczaka', 'udka z kurczaka', 'skrzydełka', 'podudzia', 'filet z indyka'
        ],
        storage: 'fridge',
      },
      {
        name: 'Mięso w kawałku (wieprzowina, wołowina)',
        days: 4, // 3–5 dni
        description: '3–5 dni w lodówce',
        keywords: [
          'wieprzowina', 'wołowina', 'schab', 'polędwica wołowa', 'polędwiczki', 'karkówka',
          'antrykot', 'rostbef', 'łopatka', 'stek', 'gulasz wołowy', 'gulasz wieprzowy'
        ],
        storage: 'fridge',
      },
      {
        name: 'Wędliny krojone',
        days: 4, // 3–5 dni
        description: '3–5 dni w lodówce',
        keywords: ['szynka', 'polędwica sopocka', 'wędlina', 'mortadela', 'plastry szynki', 'szynka z indyka', 'szynka wieprzowa'],
        storage: 'fridge',
      },
      {
        name: 'Wędliny podsuszane (kabanosy, salami)',
        days: 18, // 2–3 tygodnie
        description: '2–3 tygodnie w lodówce',
        keywords: ['kabanos', 'kabanosy', 'salami', 'sucha krakowska', 'żywiecka', 'chorizo', 'parówki'],
        storage: 'fridge',
      },
    ],
  },
  {
    id: 'veggies_fruits',
    groupName: 'Warzywa i owoce',
    icon: '🥦',
    items: [
      {
        name: 'Owoce miękkie',
        days: 3, // 2–3 dni
        description: '2–3 dni w lodówce (truskawki, maliny, jagody, borówki)',
        keywords: ['truskawki', 'truskawka', 'maliny', 'malina', 'jagody', 'borówki', 'jeżyny', 'czereśnie', 'wiśnie', 'awokado dojrzałe'],
        storage: 'fridge',
      },
      {
        name: 'Warzywa liściaste i zioła',
        days: 6, // 5–7 dni
        description: '5–7 dni w lodówce (sałata, szpinak, zioła, rukola)',
        keywords: [
          'sałata', 'szpinak', 'rukola', 'roszponka', 'zioła', 'szczypiorek', 'natka pietruszki',
          'koperek', 'bazylia', 'kolendra', 'jarmuż', 'liście'
        ],
        storage: 'fridge',
      },
      {
        name: 'Warzywa twarde w lodówce',
        days: 18, // 2–3 tygodnie
        description: '2–3 tygodnie w lodówce (marchew, brokuł, papryka)',
        keywords: [
          'marchew', 'marchewka', 'brokuł', 'papryka', 'kalafior', 'cukinia', 'ogórek',
          'rzodkiewka', 'kapusta', 'seler naciowy', 'por', 'pomidory', 'pomidor'
        ],
        storage: 'fridge',
      },
      {
        name: 'Jabłka, gruszki i cytrusy',
        days: 25, // 3–4 tygodnie
        description: '3–4 tygodnie w chłodnym miejscu',
        keywords: ['jabłka', 'jabłko', 'gruszki', 'gruszka', 'pomarańcze', 'cytryna', 'cytryny', 'mandarynki', 'grejpfrut', 'limonka'],
        storage: 'pantry',
      },
      {
        name: 'Warzywa korzeniowe w temp. pokojowej',
        days: 45, // 1–2 miesiące
        description: '1–2 miesiące w spiżarni (ziemniaki, cebula, czosnek)',
        keywords: ['ziemniaki', 'ziemniak', 'cebula', 'czosnek', 'bataty', 'batat', 'szalotka', 'buraki'],
        storage: 'pantry',
      },
    ],
  },
  {
    id: 'bakery',
    groupName: 'Pieczywo i wypieki',
    icon: '🍞',
    items: [
      {
        name: 'Świeży chleb i bułki z piekarni',
        days: 3, // 2–4 dni
        description: '2–4 dni w chlebaku',
        keywords: ['chleb świeży', 'chleb', 'bułka', 'bułki', 'bagietka', 'chałka', 'rogalik', 'grahamka', 'kajzerka'],
        storage: 'pantry',
      },
      {
        name: 'Pieczywo pakowane',
        days: 10, // 1–2 tygodnie
        description: '1–2 tygodnie (chleb tostowy, tortille, pity)',
        keywords: ['chleb tostowy', 'tortilla', 'tortille', 'pita', 'pity', 'chrupkie', 'wasa', 'pieczywo chrupkie'],
        storage: 'pantry',
      },
    ],
  },
  {
    id: 'dry_goods',
    groupName: 'Produkty suche i sypkie (spiżarnia)',
    icon: '🌾',
    items: [
      {
        name: 'Makaron, ryż, kasza, strączki suche',
        days: 540, // 1–2 lata
        description: '1–2 lata w szczelnym pojemniku',
        keywords: [
          'makaron', 'ryż', 'kasza', 'kasza gryczana', 'kasza jaglana', 'pęczak', 'bulgur',
          'kuskus', 'ciecierzyca', 'soczewica', 'fasola sucha', 'groch'
        ],
        storage: 'pantry',
      },
      {
        name: 'Mąka, cukier, sól',
        days: 730, // 2 lata
        description: '1–2 lata (w suchym miejscu bezterminowo)',
        keywords: ['mąka', 'mąka pszenna', 'mąka żytnia', 'cukier', 'sól', 'skrobia', 'mąka orkiszowa'],
        storage: 'pantry',
      },
      {
        name: 'Kawa ziarnista, mielona i herbata',
        days: 540, // 1–2 lata
        description: '1–2 lata',
        keywords: ['kawa', 'kawa ziarnista', 'kawa mielona', 'herbata', 'herbata czarna', 'herbata zielona', 'espresso'],
        storage: 'pantry',
      },
      {
        name: 'Płatki śniadaniowe, owsianka, musli',
        days: 270, // 6–12 miesięcy (~9 miesięcy)
        description: '6–12 miesięcy',
        keywords: ['płatki owsiane', 'owsianka', 'musli', 'granola', 'płatki kukurydziane', 'płatki jaglane', 'płatki'],
        storage: 'pantry',
      },
      {
        name: 'Przyprawy suche',
        days: 730, // 1–3 lata (2 lata)
        description: '1–3 lata w suchym miejscu',
        keywords: ['przyprawa', 'pieprz', 'oregano', 'majeranek', 'papryka słodka', 'curry', 'cynamon', 'kurkuma', 'zioła prowansalskie'],
        storage: 'pantry',
      },
      {
        name: 'Orzechy i nasiona',
        days: 180, // 6 miesięcy
        description: '6 miesięcy w chłodnym i ciemnym miejscu',
        keywords: [
          'orzechy', 'orzechy włoskie', 'nerkowce', 'migdały', 'orzechy laskowe',
          'pestki dyni', 'słonecznik', 'nasiona chia', 'siemię lniane', 'sezam'
        ],
        storage: 'pantry',
      },
    ],
  },
  {
    id: 'canned_jars',
    groupName: 'Konserwy, słoiki i przetwory',
    icon: '🥫',
    items: [
      {
        name: 'Puszki (fabrycznie zamknięte)',
        days: 1000, // 2–4 lata (~3 lata)
        description: '2–4 lata',
        keywords: [
          'puszka', 'puszce', 'kukurydza w puszce', 'tuńczyk w puszce', 'fasola w puszce',
          'pomidory krojone', 'pomidory w puszce', 'groszek w puszce', 'sardynki'
        ],
        storage: 'pantry',
      },
      {
        name: 'Słoiki (zamknięte przetwory)',
        days: 540, // 1–2 lata
        description: '1–2 lata',
        keywords: ['dżem', 'powidła', 'passata', 'sos pomidorowy', 'ogórki konserwowe', 'ogórki kiszone', 'pesto', 'oliwki'],
        storage: 'pantry',
      },
      {
        name: 'Otwarte słoiki (w lodówce)',
        days: 10, // 1–2 tygodnie
        description: '1–2 tygodnie w lodówce po otwarciu',
        keywords: ['otwarty słoik', 'po otwarciu'],
        storage: 'fridge',
      },
    ],
  },
  {
    id: 'fats_sauces',
    groupName: 'Tłuszcze i sosy',
    icon: '🫒',
    items: [
      {
        name: 'Olej i oliwa z oliwek',
        days: 540, // 1–2 lata
        description: '1–2 lata w ciemnym miejscu',
        keywords: ['olej rzepakowy', 'olej słonecznikowy', 'oliwa', 'oliwa z oliwek', 'olej kokosowy', 'olej'],
        storage: 'pantry',
      },
      {
        name: 'Majonez, ketchup, musztarda (zamknięte)',
        days: 270, // 6–12 miesięcy
        description: '6–12 miesięcy (zamknięte)',
        keywords: ['ketchup zamknięty', 'musztarda zamknięta', 'majonez zamknięty'],
        storage: 'pantry',
      },
      {
        name: 'Majonez, ketchup, musztarda (po otwarciu w lodówce)',
        days: 75, // 2–3 miesiące
        description: '2–3 miesiące po otwarciu w lodówce',
        keywords: ['ketchup', 'musztarda', 'majonez', 'sos czosnkowy', 'sos bbq'],
        storage: 'fridge',
      },
      {
        name: 'Masło (w lodówce)',
        days: 25, // 3–4 tygodnie
        description: '3–4 tygodnie w lodówce',
        keywords: ['masło', 'maslo', 'osełka', 'masło klarowane', 'margaryna'],
        storage: 'fridge',
      },
    ],
  },
  {
    id: 'frozen',
    groupName: 'Mrożonki',
    icon: '❄️',
    items: [
      {
        name: 'Warzywa i owoce mrożone',
        days: 300, // 8–12 miesięcy
        description: '8–12 miesięcy w zamrażalniku',
        keywords: ['mrożone warzywa', 'mrożone owoce', 'truskawki mrożone', 'mieszanka warzywna', 'szpinak mrożony', 'mrożonki'],
        storage: 'freezer',
      },
      {
        name: 'Mrożone mięso i ryby',
        days: 135, // 3–6 miesięcy
        description: '3–6 miesięcy w zamrażalniku',
        keywords: ['mrożone mięso', 'mrożony kurczak', 'mrożona ryba', 'drób mrożony'],
        storage: 'freezer',
      },
      {
        name: 'Gotowe dania mrożone',
        days: 105, // 3–4 miesiące
        description: '3–4 miesiące w zamrażalniku (pizza, pierogi)',
        keywords: ['pizza mrożona', 'pierogi mrożone', 'frytki mrożone', 'nuggetsy mrożone'],
        storage: 'freezer',
      },
    ],
  },
  {
    id: 'sweets_snacks',
    groupName: 'Słodycze i przekąski',
    icon: '🍫',
    items: [
      {
        name: 'Czekolada i batony',
        days: 365, // 1 rok
        description: '1 rok w suchym i chłodnym miejscu',
        keywords: ['czekolada', 'baton', 'batonik', 'kakao', 'cukierki'],
        storage: 'pantry',
      },
      {
        name: 'Ciastka i wafelki (zamknięte)',
        days: 180, // 6 miesięcy
        description: '6 miesięcy (zamknięte)',
        keywords: ['ciastka', 'wafelki', 'herbatniki', 'biszkopty', 'pierniki'],
        storage: 'pantry',
      },
      {
        name: 'Chipsy, chrupki, paluszki (zamknięte)',
        days: 105, // 3–4 miesiące
        description: '3–4 miesiące (zamknięte)',
        keywords: ['chipsy', 'chrupki', 'paluszki', 'krakersy', 'nachos', 'popcorn'],
        storage: 'pantry',
      },
    ],
  },
];

/**
 * Automatycznie wyznacza sugerowaną liczbę dni przydatności
 * oraz opis reguły na podstawie nazwy artykułu.
 */
export function calculateShelfLifeDays(name: string, categoryHint?: string): ShelfLifeRuleResult {
  const norm = (name || '').toLowerCase().trim();

  // Sprawdzanie bezpośrednich słów kluczowych ze wszystkich reguł
  for (const group of SHELF_LIFE_CATEGORIES) {
    for (const item of group.items) {
      if (item.keywords.some((kw) => norm.includes(kw))) {
        return {
          categoryGroup: group.groupName,
          subCategoryName: item.name,
          days: item.days,
          shelfLifeDescription: item.description,
          recommendedStorage: item.storage,
        };
      }
    }
  }

  // Domyślne wartości na podstawie kategorii z ujednoliconej taksonomii DuoDiet AI
  if (categoryHint === 'dairy_eggs' || categoryHint === 'dairy_meat') {
    return {
      categoryGroup: 'Nabiał i jaja',
      subCategoryName: 'Nabiał / jaja',
      days: 21,
      shelfLifeDescription: 'Domyślnie 2–3 tygodnie w lodówce',
      recommendedStorage: 'fridge',
    };
  }

  if (categoryHint === 'meat_fish') {
    return {
      categoryGroup: 'Mięso i ryby (lodówka)',
      subCategoryName: 'Świeże mięso / ryby',
      days: 3,
      shelfLifeDescription: 'Domyślnie 2–4 dni w lodówce',
      recommendedStorage: 'fridge',
    };
  }

  if (categoryHint === 'veggies_fruits' || categoryHint === 'produce') {
    return {
      categoryGroup: 'Warzywa i owoce',
      subCategoryName: 'Świeże warzywa / owoce',
      days: 14,
      shelfLifeDescription: 'Domyślnie ok. 2 tygodnie',
      recommendedStorage: 'fridge',
    };
  }

  if (categoryHint === 'bread_bakery') {
    return {
      categoryGroup: 'Pieczywo i wypieki',
      subCategoryName: 'Pieczywo',
      days: 4,
      shelfLifeDescription: 'Domyślnie 3–4 dni (lub 1–2 tyg dla pakowanego)',
      recommendedStorage: 'pantry',
    };
  }

  if (categoryHint === 'dry_grains') {
    return {
      categoryGroup: 'Produkty suche i sypkie (spiżarnia)',
      subCategoryName: 'Produkty sypkie',
      days: 365,
      shelfLifeDescription: 'Domyślnie 1 rok w spiżarni',
      recommendedStorage: 'pantry',
    };
  }

  if (categoryHint === 'canned_jars') {
    return {
      categoryGroup: 'Konserwy, słoiki i przetwory',
      subCategoryName: 'Przetwory w słoiku / puszce',
      days: 730,
      shelfLifeDescription: 'Domyślnie 1–2 lata (zamknięte)',
      recommendedStorage: 'pantry',
    };
  }

  if (categoryHint === 'fats_sauces' || categoryHint === 'fats_spices') {
    return {
      categoryGroup: 'Tłuszcze i sosy',
      subCategoryName: 'Tłuszcze i sosy',
      days: 180,
      shelfLifeDescription: 'Domyślnie 6 miesięcy',
      recommendedStorage: 'fridge',
    };
  }

  if (categoryHint === 'frozen') {
    return {
      categoryGroup: 'Mrożonki',
      subCategoryName: 'Mrożonki',
      days: 270,
      shelfLifeDescription: 'Domyślnie 6–9 miesięcy w zamrażalniku',
      recommendedStorage: 'freezer',
    };
  }

  if (categoryHint === 'sweets_snacks') {
    return {
      categoryGroup: 'Słodycze i przekąski',
      subCategoryName: 'Słodycze / przekąski',
      days: 180,
      shelfLifeDescription: 'Domyślnie 3–6 miesięcy',
      recommendedStorage: 'pantry',
    };
  }

  // Domyślna wartość ogólna (14 dni)
  return {
    categoryGroup: 'Ogólne produkty spożywcze',
    subCategoryName: 'Standardowa żywność',
    days: 14,
    shelfLifeDescription: 'Domyślnie 14 dni',
    recommendedStorage: 'fridge',
  };
}

/**
 * Oblicza dokładną datę ważności w formacie YYYY-MM-DD
 */
export function calculateExpiresAtDate(name: string, categoryHint?: string, baseDate = new Date()): string {
  const { days } = calculateShelfLifeDays(name, categoryHint);
  const target = new Date(baseDate.getTime());
  target.setDate(target.getDate() + days);
  return target.toISOString().split('T')[0];
}

/**
 * Zwraca status świeżości produktu na podstawie podanej daty expiresAt
 */
export function getFreshnessStatus(expiresAtStr?: string): {
  status: 'fresh' | 'warning' | 'expired';
  daysLeft: number;
  label: string;
  badgeClass: string;
} {
  if (!expiresAtStr) {
    return {
      status: 'fresh',
      daysLeft: 999,
      label: 'Brak daty',
      badgeClass: 'bg-slate-100 text-slate-600 border-slate-200',
    };
  }

  const [y, m, d] = expiresAtStr.split('-').map(Number);
  const targetDate = new Date(y, m - 1, d);
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  targetDate.setHours(0, 0, 0, 0);

  const diffMs = targetDate.getTime() - today.getTime();
  const daysLeft = Math.round(diffMs / (1000 * 60 * 60 * 24));

  if (daysLeft < 0) {
    return {
      status: 'expired',
      daysLeft,
      label: `Przeterminowane (${Math.abs(daysLeft)} dni temu)`,
      badgeClass: 'bg-rose-50 text-rose-800 border-rose-300 font-bold',
    };
  }

  if (daysLeft <= 3) {
    return {
      status: 'warning',
      daysLeft,
      label: daysLeft === 0 ? 'Wygasa dzisiaj!' : `Kończy się za ${daysLeft} ${daysLeft === 1 ? 'dzień' : 'dni'}`,
      badgeClass: 'bg-amber-50 text-amber-900 border-amber-300 font-bold animate-pulse',
    };
  }

  if (daysLeft <= 7) {
    return {
      status: 'warning',
      daysLeft,
      label: `Pozostało ${daysLeft} dni`,
      badgeClass: 'bg-yellow-50 text-yellow-900 border-yellow-200 font-semibold',
    };
  }

  return {
    status: 'fresh',
    daysLeft,
    label: `Świeże (${daysLeft} dni)`,
    badgeClass: 'bg-emerald-50 text-emerald-800 border-emerald-200 font-semibold',
  };
}
