import { doc, getDoc, updateDoc, setDoc, serverTimestamp } from 'firebase/firestore';
import { db } from './firebase';
import { Recipe, FoodProduct } from '../types/diet';

export interface RatingResult {
  score: number;
  averageRating: number;
  ratingsCount: number;
  ratings: Record<string, number>;
}

/**
 * Zwraca ocenę (1-10) oddaną przez danego użytkownika lub null jeśli jeszcze nie głosował.
 * Zapewnia zasadę: "Jeden użytkownik jeden głos".
 */
export function getUserRating(
  ratings: Record<string, number> | undefined,
  userId: string
): number | null {
  if (!ratings || !userId) return null;
  const val = ratings[userId];
  return typeof val === 'number' && val >= 1 && val <= 10 ? val : null;
}

/**
 * Oblicza średnią ocen i liczbę głosów ze słownika { [userId]: score }
 */
export function calculateAverageRating(
  ratings: Record<string, number> | undefined
): { average: number; count: number } {
  if (!ratings || typeof ratings !== 'object') {
    return { average: 0, count: 0 };
  }
  const scores = Object.values(ratings).filter((s) => typeof s === 'number' && s >= 1 && s <= 10);
  if (scores.length === 0) {
    return { average: 0, count: 0 };
  }
  const sum = scores.reduce((acc, curr) => acc + curr, 0);
  const average = Math.round((sum / scores.length) * 10) / 10;
  return { average, count: scores.length };
}

/**
 * Normalizuje klucz składnika do spójnego formatu (np. "masło klarowane" -> "maslo_klarowane")
 */
export function normalizeIngredientRatingKey(name: string): string {
  return name
    .toLowerCase()
    .trim()
    .replace(/[ąćęłńóśźż]/g, (c) => {
      const map: Record<string, string> = {
        ą: 'a',
        ć: 'c',
        ę: 'e',
        ł: 'l',
        ń: 'n',
        ó: 'o',
        ś: 's',
        ź: 'z',
        ż: 'z',
      };
      return map[c] || c;
    })
    .replace(/[^a-z0-9]+/g, '_')
    .replace(/^_+|_+$/g, '');
}

/**
 * Ocenia potrawę (przepis) w skali 1-10.
 * Jeden użytkownik ma dokładnie jeden głos (jeśli głosuje ponownie, jego ocena jest nadpisywana).
 */
export async function rateRecipe(
  householdId: string,
  recipeId: string,
  userId: string,
  score: number,
  existingRecipe?: Partial<Recipe>
): Promise<RatingResult> {
  const safeScore = Math.max(1, Math.min(10, Math.round(score)));
  if (!userId) {
    throw new Error('Musisz być zalogowany, aby ocenić potrawę.');
  }

  // Pobierz dotychczasowe oceny
  let currentRatings: Record<string, number> = existingRecipe?.ratings || {};

  // Jeśli brak w parametrach, sprawdź localStorage
  const localKey = `duodiet_recipe_ratings_${householdId}_${recipeId}`;
  try {
    const cached = localStorage.getItem(localKey);
    if (cached) {
      currentRatings = { ...JSON.parse(cached), ...currentRatings };
    }
  } catch {}

  // Przypisz głos konkretnego użytkownika (jeden użytkownik = jeden głos)
  const updatedRatings: Record<string, number> = {
    ...currentRatings,
    [userId]: safeScore,
  };

  const { average, count } = calculateAverageRating(updatedRatings);

  // Zapisz lokalnie w pamięci podręcznej przeglądarki
  try {
    localStorage.setItem(localKey, JSON.stringify(updatedRatings));
  } catch {}

  // Zapisz w bazie Firestore
  if (householdId && householdId !== 'hh_guest_demo' && recipeId) {
    try {
      const recipeRef = doc(db, 'households', householdId, 'recipes', recipeId);
      await updateDoc(recipeRef, {
        [`ratings.${userId}`]: safeScore,
        averageRating: average,
        ratingsCount: count,
        updatedAt: serverTimestamp(),
      });
    } catch (err) {
      console.warn('Ostrzeżenie przy zapisie oceny potrawy do Firestore (użyto zapisu lokalnego):', err);
    }
  }

  // Emituj zdarzenie w aplikacji, aby wszystkie komponenty zaktualizowały widok
  window.dispatchEvent(
    new CustomEvent('duodiet_recipe_rated', {
      detail: {
        recipeId,
        userId,
        score: safeScore,
        averageRating: average,
        ratingsCount: count,
        ratings: updatedRatings,
      },
    })
  );

  return {
    score: safeScore,
    averageRating: average,
    ratingsCount: count,
    ratings: updatedRatings,
  };
}

/**
 * Ocenia składnik (produkt lub element przepisu) w skali 1-10.
 * Jeden użytkownik ma dokładnie jeden głos.
 */
export async function rateIngredient(
  householdId: string,
  ingredientKeyOrId: string,
  userId: string,
  score: number,
  existingProduct?: Partial<FoodProduct>
): Promise<RatingResult> {
  const safeScore = Math.max(1, Math.min(10, Math.round(score)));
  if (!userId) {
    throw new Error('Musisz być zalogowany, aby ocenić składnik.');
  }

  const cleanKey = normalizeIngredientRatingKey(ingredientKeyOrId);
  const storageKey = `duodiet_ingredient_ratings_${householdId}_${cleanKey}`;

  let currentRatings: Record<string, number> = existingProduct?.ratings || {};
  try {
    const cached = localStorage.getItem(storageKey);
    if (cached) {
      currentRatings = { ...JSON.parse(cached), ...currentRatings };
    }
  } catch {}

  const updatedRatings: Record<string, number> = {
    ...currentRatings,
    [userId]: safeScore,
  };

  const { average, count } = calculateAverageRating(updatedRatings);

  try {
    localStorage.setItem(storageKey, JSON.stringify(updatedRatings));
  } catch {}

  // Zapis do Firestore dla produktu jeśli mamy ID
  if (householdId && householdId !== 'hh_guest_demo' && existingProduct?.id) {
    try {
      const prodRef = doc(db, 'households', householdId, 'products', existingProduct.id);
      await updateDoc(prodRef, {
        [`ratings.${userId}`]: safeScore,
        averageRating: average,
        ratingsCount: count,
        updatedAt: serverTimestamp(),
      });
    } catch (err) {
      console.warn('Ostrzeżenie zapisu oceny produktu:', err);
    }
  }

  window.dispatchEvent(
    new CustomEvent('duodiet_ingredient_rated', {
      detail: {
        ingredientKey: cleanKey,
        ingredientId: existingProduct?.id,
        userId,
        score: safeScore,
        averageRating: average,
        ratingsCount: count,
        ratings: updatedRatings,
      },
    })
  );

  return {
    score: safeScore,
    averageRating: average,
    ratingsCount: count,
    ratings: updatedRatings,
  };
}
