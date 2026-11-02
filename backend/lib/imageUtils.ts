/**
 * Kompresuje i przeskalowuje plik graficzny na Canvasie do lekkiego formatu JPEG Base64 Data URL.
 * Zapewnia optymalny rozmiar i natychmiastowe ładowanie w przeglądarce bez przekraczania limitów bazy.
 */
export async function compressImageFile(file: File, maxWidth = 1200, quality = 0.82): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onerror = () => reject(new Error('Nie udało się odczytać pliku graficznego.'));
    reader.onload = (e) => {
      const img = new Image();
      img.onerror = () => reject(new Error('Nie udało się załadować podglądu zdjęcia.'));
      img.onload = () => {
        try {
          const canvas = document.createElement('canvas');
          let width = img.width;
          let height = img.height;

          if (width > maxWidth) {
            height = Math.round((height * maxWidth) / width);
            width = maxWidth;
          }

          canvas.width = width;
          canvas.height = height;
          const ctx = canvas.getContext('2d');
          if (!ctx) {
            resolve(e.target?.result as string);
            return;
          }

          ctx.drawImage(img, 0, 0, width, height);
          const dataUrl = canvas.toDataURL('image/jpeg', quality);
          resolve(dataUrl);
        } catch {
          resolve(e.target?.result as string);
        }
      };
      img.src = e.target?.result as string;
    };
    reader.readAsDataURL(file);
  });
}

/**
 * Zestaw gotowych, estetycznych, fotorealistycznych zdjęć kulinarnych dań serwowanych na talerzu / w naczyniu.
 * Zapewnia wysoką rozdzielczość, naturalne oświetlenie i apetyczną prezentację potrawy.
 */
export const PRESET_RECIPE_IMAGES = [
  {
    id: 'salmon',
    label: 'Pieczony Łosoś z warzywami na talerzu',
    emoji: '🐟',
    url: 'https://images.unsplash.com/photo-1467003909585-2f8a72700288?auto=format&fit=crop&w=1200&q=80',
    tags: ['łosoś', 'salmon', 'ryba', 'dorsz', 'pstrąg', 'fish', 'asparagus', 'szparagi'],
  },
  {
    id: 'pasta_bolognese',
    label: 'Makaron z sosem pomidorowym / bolognese',
    emoji: '🍝',
    url: 'https://images.unsplash.com/photo-1621996346565-e3d5d6281774?auto=format&fit=crop&w=1200&q=80',
    tags: ['makaron', 'pasta', 'spaghetti', 'bolognese', 'penne', 'tagliatelle', 'pomidorowy', 'mięso mielone'],
  },
  {
    id: 'curry_rice',
    label: 'Aromatyczne Curry z ryżem i ziołami',
    emoji: '🍛',
    url: 'https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=1200&q=80',
    tags: ['curry', 'kurkuma', 'ryż', 'gulasz', 'chilli', 'stew', 'imbir', 'indyjskie'],
  },
  {
    id: 'chicken_bowl',
    label: 'Grillowany kurczak z warzywami i kaszą',
    emoji: '🥗',
    url: 'https://images.unsplash.com/photo-1543339308-43e59d6b73a6?auto=format&fit=crop&w=1200&q=80',
    tags: ['kurczak', 'pierś z kurczaka', 'chicken', 'indyk', 'drób', 'bowl', 'miska', 'kasza', 'komosa'],
  },
  {
    id: 'shakshuka',
    label: 'Szakszuka z jajkami i pomidorami',
    emoji: '🍳',
    url: 'https://images.unsplash.com/photo-1590412200988-a436970781fa?auto=format&fit=crop&w=1200&q=80',
    tags: ['szakszuka', 'shakshuka', 'jajka', 'eggs', 'jajecznica', 'omlet', 'sadzone', 'pomidory', 'papryka'],
  },
  {
    id: 'soup_cream',
    label: 'Aksamitna zupa krem z dyni / warzyw',
    emoji: '🍲',
    url: 'https://images.unsplash.com/photo-1547592166-23ac45744acd?auto=format&fit=crop&w=1200&q=80',
    tags: ['zupa', 'soup', 'krem', 'dynia', 'dyniowa', 'pomidorowa', 'kremowa', 'pestki', 'marchewkowa'],
  },
  {
    id: 'pancakes',
    label: 'Puszyste naleśniki z owocami i miodem',
    emoji: '🥞',
    url: 'https://images.unsplash.com/photo-1528207776546-365bb710ee93?auto=format&fit=crop&w=1200&q=80',
    tags: ['naleśniki', 'pancakes', 'placuszki', 'omlet na słodko', 'gofry', 'owoce', 'jagody', 'borówki'],
  },
  {
    id: 'oatmeal_berries',
    label: 'Pożywna owsianka z owocami jagodowymi',
    emoji: '🥣',
    url: 'https://images.unsplash.com/photo-1517673132405-a56a62b18caf?auto=format&fit=crop&w=1200&q=80',
    tags: ['owsianka', 'oatmeal', 'porridge', 'jaglanka', 'chia', 'płatki', 'jogurt', 'maliny'],
  },
  {
    id: 'fresh_salad',
    label: 'Świeża sałatka śródziemnomorska',
    emoji: '🥗',
    url: 'https://images.unsplash.com/photo-1512621776951-a57141f2eefd?auto=format&fit=crop&w=1200&q=80',
    tags: ['sałatka', 'salad', 'sałata', 'cezara', 'grecka', 'feta', 'oliwki', 'ogórek', 'pomidor'],
  },
  {
    id: 'steak_beef',
    label: 'Soczysty stek wołowy z warzywami',
    emoji: '🥩',
    url: 'https://images.unsplash.com/photo-1544025162-d76694265947?auto=format&fit=crop&w=1200&q=80',
    tags: ['stek', 'steak', 'wołowina', 'beef', 'polędwica', 'rostbef', 'pieczeń', 'mięso'],
  },
  {
    id: 'risotto',
    label: 'Kremowe risotto z grzybami i parmezanem',
    emoji: '🍚',
    url: 'https://images.unsplash.com/photo-1633964913295-ceb43826e7c9?auto=format&fit=crop&w=1200&q=80',
    tags: ['risotto', 'ryż', 'pieczarki', 'grzyby', 'parmezan', 'kremowe'],
  },
  {
    id: 'tacos_wrap',
    label: 'Tacos z warzywami i limonką',
    emoji: '🌮',
    url: 'https://images.unsplash.com/photo-1565299585323-38d6b0865b47?auto=format&fit=crop&w=1200&q=80',
    tags: ['tacos', 'tortilla', 'wrap', 'burrito', 'quesadilla', 'meksykańskie'],
  },
  {
    id: 'avocado_toast',
    label: 'Tost z awokado i jajkiem poche',
    emoji: '🥑',
    url: 'https://images.unsplash.com/photo-1525351484163-7529414344d8?auto=format&fit=crop&w=1200&q=80',
    tags: ['tost', 'kanapka', 'awokado', 'avocado', 'chleb', 'sandwich', 'jajko'],
  },
  {
    id: 'dessert_cake',
    label: 'Lekki deser z musem i owocami',
    emoji: '🍰',
    url: 'https://images.unsplash.com/photo-1578985545062-69928b1d9587?auto=format&fit=crop&w=1200&q=80',
    tags: ['deser', 'ciasto', 'sernik', 'tarta', 'tiramisu', 'czekolada', 'owoce'],
  },
  {
    id: 'white_fish',
    label: 'Pieczony dorsz / ryba z ziołami i cytryną na talerzu',
    emoji: '🐟',
    url: 'https://images.unsplash.com/photo-1519708227418-c8fd9a32b7a2?auto=format&fit=crop&w=1200&q=80',
    tags: ['dorsz', 'mintaj', 'morszczuk', 'ryba', 'halibut', 'pstrąg', 'cytryna', 'masło'],
  },
  {
    id: 'asian_stirfry',
    label: 'Wok / stir-fry z warzywami i makaronem ryżowym',
    emoji: '🥢',
    url: 'https://images.unsplash.com/photo-1512058564366-18510be2db19?auto=format&fit=crop&w=1200&q=80',
    tags: ['stirfry', 'wok', 'azjatyckie', 'sojowy', 'makaron ryżowy', 'sezam', 'warzywa na patelnię'],
  },
  {
    id: 'healthy_burger',
    label: 'Burger drobiowy / wołowy z bułką i warzywami na talerzu',
    emoji: '🍔',
    url: 'https://images.unsplash.com/photo-1568901346375-23c9450c58cd?auto=format&fit=crop&w=1200&q=80',
    tags: ['burger', 'kanapka', 'bułka', 'wołowina', 'kotlet', 'ogórek kiszony'],
  },
  {
    id: 'cottage_bowl',
    label: 'Twaróg / serek z owocami i orzechami',
    emoji: '🥣',
    url: 'https://images.unsplash.com/photo-1488477181946-6428a0291777?auto=format&fit=crop&w=1200&q=80',
    tags: ['twaróg', 'serek', 'cottage', 'skyr', 'jogurt', 'orzechy', 'miód'],
  },
];

/**
 * Dobiera autentyczne, fotorealistyczne zdjęcie dania na talerzu na podstawie tytułu, kategorii i składników.
 */
export function findPhotorealisticPlatePhoto(params: {
  title: string;
  category?: string;
  ingredients?: Array<{ name: string }>;
}): string {
  const { title = '', category = '', ingredients = [] } = params;
  const searchCorpus = `${title} ${category} ${ingredients.map((i) => i.name).join(' ')}`.toLowerCase();

  let bestMatch = PRESET_RECIPE_IMAGES[0];
  let maxScore = -1;

  for (const preset of PRESET_RECIPE_IMAGES) {
    let score = 0;
    for (const tag of preset.tags) {
      if (searchCorpus.includes(tag.toLowerCase())) {
        score += 3;
      }
    }
    if (category.toLowerCase() === preset.id) {
      score += 2;
    }
    if (score > maxScore) {
      maxScore = score;
      bestMatch = preset;
    }
  }

  return bestMatch.url;
}

export const CATEGORY_FALLBACK_IMAGES: Record<string, string> = {
  dairy_eggs: 'https://images.unsplash.com/photo-1528750997573-59b89d56f4f7?auto=format&fit=crop&w=1000&q=80',
  meat_fish: 'https://images.unsplash.com/photo-1604503468506-a8da13d82791?auto=format&fit=crop&w=1000&q=80',
  veggies_fruits: 'https://images.unsplash.com/photo-1610832958506-aa56368176cf?auto=format&fit=crop&w=1000&q=80',
  bread_bakery: 'https://images.unsplash.com/photo-1509440159596-0249088772ff?auto=format&fit=crop&w=1000&q=80',
  dry_grains: 'https://images.unsplash.com/photo-1586201375761-83865001e31c?auto=format&fit=crop&w=1000&q=80',
  canned_jars: 'https://images.unsplash.com/photo-1534483509719-3feaee7c30da?auto=format&fit=crop&w=1000&q=80',
  fats_sauces: 'https://images.unsplash.com/photo-1474979266404-7eaacbcd87c5?auto=format&fit=crop&w=1000&q=80',
  sweets_snacks: 'https://images.unsplash.com/photo-1582293041079-7814c2f12063?auto=format&fit=crop&w=1000&q=80',
  beverages: 'https://images.unsplash.com/photo-1551024709-8f23befc6f87?auto=format&fit=crop&w=1000&q=80',
  spices_seasonings: 'https://images.unsplash.com/photo-1596040033229-a9821ebd058d?auto=format&fit=crop&w=1000&q=80',
  frozen: 'https://images.unsplash.com/photo-1563729784474-d77dbb933a9e?auto=format&fit=crop&w=1000&q=80',
  other: 'https://images.unsplash.com/photo-1542838132-92c53300491e?auto=format&fit=crop&w=1000&q=80',
};

export const PRODUCT_SPECIFIC_PRESETS = [
  {
    keywords: ['łaciate', 'mleko uht', 'mleko krowie', 'mleko świeże', 'mleko'],
    url: 'https://images.unsplash.com/photo-1550583724-b2692b85b150?auto=format&fit=crop&w=1000&q=80',
  },
  {
    keywords: ['snickers', 'baton', 'czekolada', 'kinder', 'mars', 'twix'],
    url: 'https://images.unsplash.com/photo-1606313564200-e75d5e30476c?auto=format&fit=crop&w=1000&q=80',
  },
  {
    keywords: ['ketchup', 'pudliszki', 'heinz', 'sos pomidorowy'],
    url: 'https://images.unsplash.com/photo-1607623814075-e51df1bdc82f?auto=format&fit=crop&w=1000&q=80',
  },
  {
    keywords: ['majonez', 'winiary', 'kielecki', 'hellmanns'],
    url: 'https://images.unsplash.com/photo-1589301760014-d929f3979dbc?auto=format&fit=crop&w=1000&q=80',
  },
  {
    keywords: ['płatki owsiane', 'owsiane', 'kupiec', 'muesli', 'granola'],
    url: 'https://images.unsplash.com/photo-1586201375761-83865001e31c?auto=format&fit=crop&w=1000&q=80',
  },
  {
    keywords: ['coca-cola', 'coca cola', 'pepsi', 'cola', 'puszka', 'napój gazowany'],
    url: 'https://images.unsplash.com/photo-1622483767028-3f66f32aef97?auto=format&fit=crop&w=1000&q=80',
  },
  {
    keywords: ['serek wiejski', 'piątnica', 'wiejski', 'twarożek', 'twaróg'],
    url: 'https://images.unsplash.com/photo-1488477181946-6428a0291777?auto=format&fit=crop&w=1000&q=80',
  },
  {
    keywords: ['skyr', 'jogurt naturalny', 'jogurt grecki', 'kefir'],
    url: 'https://images.unsplash.com/photo-1571212515416-fef01fc43637?auto=format&fit=crop&w=1000&q=80',
  },
  {
    keywords: ['jaja', 'jajka', 'ściółkowe', 'wolny wybieg'],
    url: 'https://images.unsplash.com/photo-1516467508483-a7212febe31a?auto=format&fit=crop&w=1000&q=80',
  },
  {
    keywords: ['pierś z kurczaka', 'kurczak', 'filet z kurczaka', 'drób', 'indyk'],
    url: 'https://images.unsplash.com/photo-1604503468506-a8da13d82791?auto=format&fit=crop&w=1000&q=80',
  },
  {
    keywords: ['dorsz', 'łosoś', 'ryba', 'filet rybny', 'pstrąg', 'halibut'],
    url: 'https://images.unsplash.com/photo-1519708227418-c8fd9a32b7a2?auto=format&fit=crop&w=1000&q=80',
  },
  {
    keywords: ['kabanosy', 'kiełbasa', 'szynka', 'tarczyński', 'wędlina'],
    url: 'https://images.unsplash.com/photo-1544025162-d76694265947?auto=format&fit=crop&w=1000&q=80',
  },
  {
    keywords: ['pomidor', 'pomidory', 'malinowe', 'koktajlowe'],
    url: 'https://images.unsplash.com/photo-1546470427-227c7369a941?auto=format&fit=crop&w=1000&q=80',
  },
  {
    keywords: ['banan', 'banany'],
    url: 'https://images.unsplash.com/photo-1571771894821-ce9b6c11b08e?auto=format&fit=crop&w=1000&q=80',
  },
  {
    keywords: ['chleb', 'żytni', 'zakwas', 'pieczywo', 'bułka', 'bagietka'],
    url: 'https://images.unsplash.com/photo-1509440159596-0249088772ff?auto=format&fit=crop&w=1000&q=80',
  },
  {
    keywords: ['tortilla', 'wraps', 'placek'],
    url: 'https://images.unsplash.com/photo-1565299585323-38d6b0865b47?auto=format&fit=crop&w=1000&q=80',
  },
  {
    keywords: ['ryż', 'basmati', 'jaśminowy'],
    url: 'https://images.unsplash.com/photo-1586201375761-83865001e31c?auto=format&fit=crop&w=1000&q=80',
  },
  {
    keywords: ['tuńczyk', 'rio mare', 'konserwa'],
    url: 'https://images.unsplash.com/photo-1501595091296-3aa970afb3ff?auto=format&fit=crop&w=1000&q=80',
  },
  {
    keywords: ['passata', 'przecier pomidorowy', 'pomidory krojone'],
    url: 'https://images.unsplash.com/photo-1472476443507-c7a5948772fc?auto=format&fit=crop&w=1000&q=80',
  },
  {
    keywords: ['oliwa', 'oliwa z oliwek', 'olej rzepakowy', 'olej'],
    url: 'https://images.unsplash.com/photo-1474979266404-7eaacbcd87c5?auto=format&fit=crop&w=1000&q=80',
  },
  {
    keywords: ['awokado', 'hass'],
    url: 'https://images.unsplash.com/photo-1523049673857-eb18f1d7b578?auto=format&fit=crop&w=1000&q=80',
  },
  {
    keywords: ['jabłko', 'jabłka', 'champion'],
    url: 'https://images.unsplash.com/photo-1560806887-1e4cd0b6cbd6?auto=format&fit=crop&w=1000&q=80',
  },
  {
    keywords: ['orzechy', 'orzechy włoskie', 'migdały', 'nerkowce'],
    url: 'https://images.unsplash.com/photo-1536591375315-1b8368903277?auto=format&fit=crop&w=1000&q=80',
  },
  {
    keywords: ['ser żółty', 'gouda', 'cheddar', 'parmezan', 'mozzarella'],
    url: 'https://images.unsplash.com/photo-1486297678162-eb2a19b0a32d?auto=format&fit=crop&w=1000&q=80',
  },
  {
    keywords: ['masło', 'masło ekstra'],
    url: 'https://images.unsplash.com/photo-1589985270826-4b7bb135bc9d?auto=format&fit=crop&w=1000&q=80',
  },
  {
    keywords: ['makaron', 'spaghetti', 'penne', 'fusilli'],
    url: 'https://images.unsplash.com/photo-1551462147-ff29053bfc14?auto=format&fit=crop&w=1000&q=80',
  },
];

/**
 * Zwraca URL autentycznego zdjęcia produktu spożywczego.
 * Jeśli produkt ma własne imageUrl, używa go.
 * W przeciwnym razie dobiera precyzyjną, estetyczną fotografię na bazie nazwy, marki, tagów i kategorii.
 */
export function getProductPhotoUrl(product: {
  name?: string;
  brand?: string;
  category?: string;
  imageUrl?: string;
  tags?: string[];
}): string {
  if (product.imageUrl && product.imageUrl.trim().length > 5) {
    return product.imageUrl;
  }

  const query = `${product.name || ''} ${product.brand || ''} ${(product.tags || []).join(' ')}`.toLowerCase();

  for (const preset of PRODUCT_SPECIFIC_PRESETS) {
    for (const kw of preset.keywords) {
      if (query.includes(kw)) {
        return preset.url;
      }
    }
  }

  const catKey = product.category || 'other';
  if (CATEGORY_FALLBACK_IMAGES[catKey]) {
    return CATEGORY_FALLBACK_IMAGES[catKey];
  }

  return CATEGORY_FALLBACK_IMAGES.other;
}

