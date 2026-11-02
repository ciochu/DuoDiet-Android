import {
  collection,
  doc,
  setDoc,
  getDoc,
  updateDoc,
  deleteDoc,
  onSnapshot,
  query,
  where,
  getDocs,
  serverTimestamp,
  writeBatch,
  runTransaction,
} from 'firebase/firestore';
import { db, auth, handleFirestoreError, OperationType, FirebaseUser } from './firebase';
import {
  DietProfile,
  Household,
  Recipe,
  RecipeCollection,
  MealPlan,
  ShoppingItem,
  WeightLog,
  ReceiptRecord,
  PantryItem,
  GroceryCategory,
  Ingredient,
} from '../types/diet';
import {
  normalizePolishIngredientName,
  normalizeFitatuUnit,
  convertAndSumFitatuQuantities,
  convertQuantity,
} from './nutritionUnits';
import {
  getStarterProfiles,
  getStarterRecipes,
  defaultRecipes,
  getStarterMealPlan,
  getStarterShoppingItems,
  getStarterWeightLogs,
  getStarterPantryItems,
} from './starterData';
import { generateSecureFamilyInviteCode } from './googleWorkspace';

/**
 * Recursively cleans objects for Firestore by removing undefined properties.
 * Firestore strictly forbids 'undefined' in any field.
 */
export function cleanFirestoreData<T>(data: T): T {
  if (data === undefined) {
    return undefined as any;
  }
  if (data === null || typeof data !== 'object') {
    return data;
  }
  if (data instanceof Date) {
    return data;
  }
  // Preserve Firestore FieldValues (such as serverTimestamp())
  if (
    '_methodName' in (data as any) ||
    (data as any).constructor?.name?.includes('FieldValue') ||
    '_delegate' in (data as any)
  ) {
    return data;
  }
  if (Array.isArray(data)) {
    return data
      .filter((item) => item !== undefined)
      .map((item) => cleanFirestoreData(item)) as any;
  }
  const cleaned: Record<string, any> = {};
  for (const [key, value] of Object.entries(data)) {
    if (value !== undefined) {
      cleaned[key] = cleanFirestoreData(value);
    }
  }
  return cleaned as T;
}

export function generateInviteCode(): string {
  return generateSecureFamilyInviteCode();
}

export async function getOrCreateUserHousehold(user: FirebaseUser): Promise<{ household: Household; isNew: boolean }> {
  const userDocRef = doc(db, 'users', user.uid);
  let userDocSnap;
  try {
    userDocSnap = await getDoc(userDocRef);
  } catch (err) {
    handleFirestoreError(err, OperationType.GET, `users/${user.uid}`);
    throw err;
  }

  if (userDocSnap && userDocSnap.exists()) {
    const data = userDocSnap.data();
    const householdId = data?.householdId;
    if (householdId) {
      try {
        const hhRef = doc(db, 'households', householdId);
        const hhSnap = await getDoc(hhRef);
        if (hhSnap.exists()) {
          return { household: { id: hhSnap.id, ...hhSnap.data() } as Household, isNew: false };
        }
      } catch (err) {
        handleFirestoreError(err, OperationType.GET, `households/${householdId}`);
        throw err;
      }
    }
  }

  // Check if this user's email was invited to an existing household
  if (user.email) {
    try {
      const cleanEmail = user.email.toLowerCase().trim();
      const hhColl = collection(db, 'households');
      const q = query(hhColl, where('invitedEmails', 'array-contains', cleanEmail));
      const snap = await getDocs(q);
      if (!snap.empty) {
        const invitedHhDoc = snap.docs[0];
        const hhData = invitedHhDoc.data() as Household;
        const householdId = invitedHhDoc.id;

        const updatedMembers = Array.from(new Set([...(hhData.memberIds || []), user.uid]));
        await updateDoc(doc(db, 'households', householdId), {
          memberIds: updatedMembers,
          updatedAt: serverTimestamp(),
        });

        await setDoc(userDocRef, {
          uid: user.uid,
          email: user.email,
          displayName: user.displayName || user.email.split('@')[0],
          householdId,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        });

        return { household: { ...hhData, id: householdId, memberIds: updatedMembers }, isNew: false };
      }
    } catch (inviteCheckErr) {
      // Querying invites might be disallowed for non-members without matching rule; gracefully fallback
      console.warn('Checking household invites info:', inviteCheckErr);
    }
  }

  // Create new household for user
  const newHouseholdId = `hh_${user.uid.substring(0, 8)}_${Date.now().toString(36)}`;
  const inviteCode = generateInviteCode();
  const newHousehold: Household = {
    id: newHouseholdId,
    name: `Plan Rodzinny (${user.displayName?.split(' ')[0] || 'DuoDiet'})`,
    ownerId: user.uid,
    memberIds: [user.uid],
    invitedEmails: user.email ? [user.email.toLowerCase().trim()] : [],
    inviteCode,
  };

  // 1. Save household document
  const hhDocRef = doc(db, 'households', newHouseholdId);
  try {
    await setDoc(hhDocRef, {
      ...newHousehold,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
  } catch (err) {
    handleFirestoreError(err, OperationType.CREATE, `households/${newHouseholdId}`);
    throw err;
  }

  // 2. Save user document
  try {
    await setDoc(userDocRef, {
      uid: user.uid,
      email: user.email || '',
      displayName: user.displayName || 'Użytkownik',
      householdId: newHouseholdId,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
  } catch (err) {
    handleFirestoreError(err, OperationType.WRITE, `users/${user.uid}`);
    throw err;
  }

  // 3. Seed starter data for instant smooth experience
  try {
    const starterProfiles = getStarterProfiles(newHouseholdId);
    for (const p of starterProfiles) {
      await setDoc(doc(db, 'households', newHouseholdId, 'profiles', p.id), p);
    }

    const starterRecipes = getStarterRecipes(newHouseholdId, user.uid);
    for (const r of starterRecipes) {
      await setDoc(doc(db, 'households', newHouseholdId, 'recipes', r.id), r);
    }

    const starterPlan = getStarterMealPlan(newHouseholdId);
    if (starterPlan) {
      await setDoc(doc(db, 'households', newHouseholdId, 'mealPlans', starterPlan.id), starterPlan);
    }

    const starterShopping = getStarterShoppingItems(newHouseholdId);
    for (const item of starterShopping) {
      await setDoc(doc(db, 'households', newHouseholdId, 'shoppingList', item.id), item);
    }

    const starterWeights = getStarterWeightLogs(newHouseholdId);
    for (const w of starterWeights) {
      await setDoc(doc(db, 'households', newHouseholdId, 'weightLogs', w.id), w);
    }
  } catch (seedErr) {
    console.warn('Seeding initial household data warning:', seedErr);
  }

  return { household: newHousehold, isNew: true };
}

export async function joinHouseholdByCode(user: FirebaseUser, inviteCode: string): Promise<Household> {
  const cleanCode = inviteCode.trim().toUpperCase();
  const rawCode = cleanCode.replace(/[^A-Z0-9]/g, '');
  const householdsRef = collection(db, 'households');
  
  try {
    const snap = await getDocs(householdsRef);
    const targetHhDoc = snap.docs.find((d) => {
      const code = (d.data().inviteCode || '').toString().trim().toUpperCase();
      return code === cleanCode || code.replace(/[^A-Z0-9]/g, '') === rawCode;
    });

    if (!targetHhDoc) {
      throw new Error(`Nie znaleziono planu domowego z kodem "${cleanCode}". Sprawdź kod u partnera.`);
    }

    const hhData = targetHhDoc.data() as Household;
    const householdId = targetHhDoc.id;

    if (!hhData.memberIds.includes(user.uid)) {
      const updatedMembers = [...hhData.memberIds, user.uid];
      await updateDoc(doc(db, 'households', householdId), {
        memberIds: updatedMembers,
        updatedAt: serverTimestamp(),
      });
    }

    // Update user pointer
    await setDoc(
      doc(db, 'users', user.uid),
      {
        uid: user.uid,
        email: user.email || '',
        displayName: user.displayName || 'Użytkownik',
        householdId,
        updatedAt: serverTimestamp(),
      },
      { merge: true }
    );

    return { ...hhData, id: householdId };
  } catch (err) {
    handleFirestoreError(err, OperationType.UPDATE, `households`);
    throw err;
  }
}

export async function regenerateHouseholdInviteCode(householdId: string): Promise<string> {
  const newCode = generateInviteCode();
  const path = `households/${householdId}`;
  try {
    await updateDoc(doc(db, 'households', householdId), {
      inviteCode: newCode,
      inviteCodeUpdatedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    return newCode;
  } catch (err) {
    handleFirestoreError(err, OperationType.UPDATE, path);
    throw err;
  }
}

export async function inviteEmailToHousehold(householdId: string, email: string): Promise<void> {
  const cleanEmail = email.toLowerCase().trim();
  const hhRef = doc(db, 'households', householdId);
  try {
    const snap = await getDoc(hhRef);
    if (!snap.exists()) throw new Error('Nie znaleziono planu domowego.');
    const data = snap.data() as Household;
    const currentInvites = data.invitedEmails || [];
    if (!currentInvites.includes(cleanEmail)) {
      await updateDoc(hhRef, {
        invitedEmails: [...currentInvites, cleanEmail],
        updatedAt: serverTimestamp(),
      });
    }
  } catch (err) {
    handleFirestoreError(err, OperationType.UPDATE, `households/${householdId}`);
    throw err;
  }
}

export function subscribeHousehold(householdId: string, callback: (h: Household | null) => void) {
  const path = `households/${householdId}`;
  return onSnapshot(
    doc(db, 'households', householdId),
    (snap) => {
      if (snap.exists()) {
        callback({ id: snap.id, ...snap.data() } as Household);
      } else {
        callback(null);
      }
    },
    (err) => handleFirestoreError(err, OperationType.GET, path)
  );
}

export function subscribeProfiles(householdId: string, callback: (profiles: DietProfile[]) => void) {
  if (householdId === 'hh_guest_demo') {
    const loadGuest = () => {
      try {
        const stored = localStorage.getItem('duodiet_profiles_guest');
        if (stored) return JSON.parse(stored);
      } catch (e) {}
      return getStarterProfiles(householdId);
    };
    callback(loadGuest());
    const handler = () => callback(loadGuest());
    window.addEventListener('duodiet_profiles_updated', handler);
    return () => window.removeEventListener('duodiet_profiles_updated', handler);
  }

  const path = `households/${householdId}/profiles`;
  return onSnapshot(
    collection(db, 'households', householdId, 'profiles'),
    (snap) => {
      const list = snap.docs.map((d) => ({ id: d.id, ...d.data() } as DietProfile));
      callback(list);
    },
    (err) => handleFirestoreError(err, OperationType.LIST, path)
  );
}

export async function saveProfile(householdId: string, profile: DietProfile): Promise<void> {
  if (householdId === 'hh_guest_demo') {
    try {
      const stored = localStorage.getItem('duodiet_profiles_guest');
      let profs: DietProfile[] = stored ? JSON.parse(stored) : getStarterProfiles(householdId);
      const exists = profs.some((p) => p.id === profile.id);
      if (exists) {
        profs = profs.map((p) => (p.id === profile.id ? profile : p));
      } else {
        profs.push(profile);
      }
      localStorage.setItem('duodiet_profiles_guest', JSON.stringify(profs));
      window.dispatchEvent(new CustomEvent('duodiet_profiles_updated', { detail: profs }));
    } catch (e) {
      console.warn('Error saving guest profile:', e);
    }
    return;
  }

  const path = `households/${householdId}/profiles/${profile.id}`;
  try {
    const rawData = {
      ...profile,
      householdId,
      updatedAt: serverTimestamp(),
    };
    const cleaned = cleanFirestoreData(rawData);
    await setDoc(doc(db, 'households', householdId, 'profiles', profile.id), cleaned, { merge: true });

    // Synchronize renamed profile across any existing meal plans (portions and instructions)
    try {
      const plansColl = collection(db, 'households', householdId, 'mealPlans');
      const snap = await getDocs(plansColl);

      // Fetch all household profiles to determine positions (e.g. 1st = owner/Przemek, 2nd = partner/Dorota)
      const profsSnap = await getDocs(collection(db, 'households', householdId, 'profiles'));
      const allProfiles = profsSnap.docs.map((d) => ({ id: d.id, ...d.data() } as DietProfile));
      const pIndex = allProfiles.findIndex((p) => p.id === profile.id);

      for (const planDoc of snap.docs) {
        const plan = planDoc.data() as MealPlan;
        if (plan.portions && plan.portions.length > 0) {
          let modified = false;
          const updatedPortions = plan.portions.map((port, idx) => {
            const isMatch =
              port.profileId === profile.id ||
              (profile.role === 'partner' && (port.profileId === 'profile_b' || port.profileName.includes('Anna') || port.profileName.includes('Profil B'))) ||
              (profile.role === 'owner' && (port.profileId === 'profile_a' || port.profileName.includes('Przemek') || port.profileName.includes('Profil A'))) ||
              (profile.role === 'child' && (port.profileId.includes('child') || port.profileName.toLowerCase().includes('dzieck'))) ||
              (idx === pIndex && pIndex !== -1);

            if (isMatch && (port.profileName !== profile.name || port.profileId !== profile.id)) {
              modified = true;
              return {
                ...port,
                profileId: profile.id,
                profileName: profile.name,
              };
            }
            return port;
          });

          // Replace old demo name occurrences in instructions (Anna -> Dorota, etc.)
          let updatedInstructions = plan.instructions || [];
          if (profile.role === 'partner' || pIndex === 1) {
            updatedInstructions = updatedInstructions.map((instr) =>
              instr
                .replace(/Anny \(Profil B\)/g, `${profile.name}`)
                .replace(/Anna \(Profil B\)/g, `${profile.name}`)
                .replace(/talerz Anny/gi, `talerz ${profile.name}`)
                .replace(/talerz Ania/gi, `talerz ${profile.name}`)
                .replace(/dla Anny/gi, `dla ${profile.name}`)
                .replace(/dla Ani/gi, `dla ${profile.name}`)
            );
            modified = true;
          }

          if (modified) {
            await updateDoc(doc(db, 'households', householdId, 'mealPlans', planDoc.id), {
              portions: updatedPortions,
              instructions: updatedInstructions,
              updatedAt: serverTimestamp(),
            });
          }
        }
      }
    } catch (syncErr) {
      console.warn('Syncing updated profile to meal plans warning:', syncErr);
    }
  } catch (err) {
    handleFirestoreError(err, OperationType.WRITE, path);
    throw err;
  }
}

export async function deleteProfile(householdId: string, profileId: string): Promise<void> {
  if (householdId === 'hh_guest_demo') {
    try {
      const stored = localStorage.getItem('duodiet_profiles_guest');
      let profs: DietProfile[] = stored ? JSON.parse(stored) : getStarterProfiles(householdId);
      profs = profs.filter((p) => p.id !== profileId);
      localStorage.setItem('duodiet_profiles_guest', JSON.stringify(profs));
      window.dispatchEvent(new CustomEvent('duodiet_profiles_updated', { detail: profs }));
    } catch (e) {}
    return;
  }
  const path = `households/${householdId}/profiles/${profileId}`;
  try {
    await deleteDoc(doc(db, 'households', householdId, 'profiles', profileId));
  } catch (err) {
    handleFirestoreError(err, OperationType.DELETE, path);
    throw err;
  }
}

export function subscribeRecipes(householdId: string, callback: (recipes: Recipe[]) => void) {
  if (householdId === 'hh_guest_demo') {
    const loadGuest = () => {
      try {
        const stored = localStorage.getItem('duodiet_recipes_guest');
        if (stored) return JSON.parse(stored);
      } catch (e) {}
      return defaultRecipes;
    };
    callback(loadGuest());
    const handler = () => callback(loadGuest());
    window.addEventListener('duodiet_recipes_updated', handler);
    return () => window.removeEventListener('duodiet_recipes_updated', handler);
  }

  const path = `households/${householdId}/recipes`;
  return onSnapshot(
    collection(db, 'households', householdId, 'recipes'),
    (snap) => {
      const list = snap.docs.map((d) => ({ id: d.id, ...d.data() } as Recipe));
      callback(list);
    },
    (err) => handleFirestoreError(err, OperationType.LIST, path)
  );
}

export async function saveRecipe(householdId: string, recipe: Recipe): Promise<void> {
  const path = `households/${householdId}/recipes/${recipe.id}`;
  const recipeData = cleanFirestoreData({
    ...recipe,
    imageUrl: recipe.imageUrl ?? null,
    visualTheme: recipe.visualTheme ?? null,
    householdId,
    updatedAt: serverTimestamp(),
  });

  try {
    // 1. Zawsze aktualizuj lokalną pamięć podręczną (natychmiastowe działanie offline / demo)
    try {
      const stored = localStorage.getItem('duodiet_recipes_guest');
      const list: Recipe[] = stored ? JSON.parse(stored) : [...defaultRecipes];
      const idx = list.findIndex((r) => r.id === recipe.id);
      if (idx >= 0) list[idx] = recipe;
      else list.push(recipe);
      localStorage.setItem('duodiet_recipes_guest', JSON.stringify(list));
      window.dispatchEvent(new CustomEvent('duodiet_recipes_updated'));
    } catch (e) {
      console.warn('Lokalny zapis przepisu:', e);
    }

    // 2. Zapis w domowych przepisach w Firestore
    if (householdId !== 'hh_guest_demo') {
      await setDoc(doc(db, 'households', householdId, 'recipes', recipe.id), recipeData);
    }

    // 3. Zapis w osobnej ogólnej bazie danych "przepisy" (/recipes/{recipeId})
    if (auth.currentUser) {
      const globalRecipeRef = doc(db, 'recipes', recipe.id);
      await setDoc(
        globalRecipeRef,
        cleanFirestoreData({
          ...recipeData,
          authorId: recipe.authorId || auth.currentUser.uid,
          authorName: recipe.authorName || auth.currentUser.displayName || 'Użytkownik DuoDiet',
          isPublic: recipe.isPublic ?? true, // Domyślnie upubliczniony lub wg flagi
          likesCount: recipe.likesCount || 0,
        }),
        { merge: true }
      );
    }
  } catch (err) {
    console.warn('Firestore saveRecipe notice:', err);
  }
}

export async function bulkSaveRecipes(
  householdId: string,
  recipes: Recipe[]
): Promise<{ successCount: number; failedCount: number; errors: string[] }> {
  let successCount = 0;
  let failedCount = 0;
  const errors: string[] = [];

  if (householdId === 'hh_guest_demo') {
    try {
      const stored = localStorage.getItem('duodiet_recipes_guest');
      const list: Recipe[] = stored ? JSON.parse(stored) : [...defaultRecipes];
      const map = new Map<string, Recipe>();
      list.forEach((r) => map.set(r.id, r));
      recipes.forEach((r) => map.set(r.id, { ...r, householdId }));
      const updatedList = Array.from(map.values());
      localStorage.setItem('duodiet_recipes_guest', JSON.stringify(updatedList));
      window.dispatchEvent(new CustomEvent('duodiet_recipes_updated'));
      return { successCount: recipes.length, failedCount: 0, errors: [] };
    } catch (err: any) {
      return { successCount: 0, failedCount: recipes.length, errors: [err?.message || 'Błąd zapisu'] };
    }
  }

  for (const recipe of recipes) {
    try {
      await saveRecipe(householdId, recipe);
      successCount++;
    } catch (err: any) {
      failedCount++;
      errors.push(`Błąd przy "${recipe.title}": ${err?.message || 'Nieznany błąd zapisu'}`);
    }
  }

  return { successCount, failedCount, errors };
}

export async function deleteRecipe(householdId: string, recipeId: string): Promise<void> {
  const path = `households/${householdId}/recipes/${recipeId}`;
  try {
    if (householdId !== 'hh_guest_demo') {
      await deleteDoc(doc(db, 'households', householdId, 'recipes', recipeId));
    }
    if (auth.currentUser) {
      await deleteDoc(doc(db, 'recipes', recipeId)).catch(() => {});
    }
  } catch (err) {
    handleFirestoreError(err, OperationType.DELETE, path);
    throw err;
  }
}

// Subskrypcja publicznej bazy przepisów społeczności
export function subscribePublicRecipes(callback: (recipes: Recipe[]) => void) {
  const q = query(collection(db, 'recipes'), where('isPublic', '==', true));
  return onSnapshot(
    q,
    (snap) => {
      const list = snap.docs.map((d) => ({ id: d.id, ...d.data() } as Recipe));
      callback(list);
    },
    (err) => {
      console.warn('Błąd odczytu bazy publicznych przepisów, fallback do pustej listy:', err);
      callback([]);
    }
  );
}

// Zmiana statusu publiczny / prywatny dla przepisu
export async function toggleRecipePublicStatus(
  householdId: string,
  recipe: Recipe,
  isPublic: boolean
): Promise<void> {
  const updatedRecipe = { ...recipe, isPublic };
  await saveRecipe(householdId, updatedRecipe);
  if (auth.currentUser) {
    await updateDoc(doc(db, 'recipes', recipe.id), {
      isPublic,
      updatedAt: serverTimestamp(),
    }).catch(() => {});
  }
}

// Polubienie przepisu w bazie publicznej
export async function likePublicRecipe(recipeId: string, currentLikes: number): Promise<void> {
  try {
    await updateDoc(doc(db, 'recipes', recipeId), {
      likesCount: (currentLikes || 0) + 1,
      updatedAt: serverTimestamp(),
    });
  } catch (err) {
    console.warn('Nie udało się polubić przepisu:', err);
  }
}

// Skopiowanie przepisu z bazy publicznej do własnego gospodarstwa
export async function copyPublicRecipeToHousehold(
  householdId: string,
  publicRecipe: Recipe
): Promise<Recipe> {
  const newId = `recipe_${Date.now().toString(36)}_${Math.random().toString(36).substring(2, 6)}`;
  const cloned: Recipe = {
    ...publicRecipe,
    id: newId,
    householdId,
    isPublic: false,
    authorId: auth.currentUser?.uid || 'guest',
    createdAt: new Date().toISOString(),
  };
  await saveRecipe(householdId, cloned);
  return cloned;
}

export async function toggleRecipeFavorite(
  householdId: string,
  recipe: Recipe,
  isFavorite: boolean
): Promise<Recipe> {
  const currentLikes = typeof recipe.likesCount === 'number'
    ? recipe.likesCount
    : (Number(recipe.globalEatenCount) || 0);

  const nextLikesCount = isFavorite
    ? currentLikes + 1
    : Math.max(0, currentLikes - 1);

  const updated: Recipe = {
    ...recipe,
    isFavorite,
    likesCount: nextLikesCount,
    updatedAt: new Date().toISOString(),
  };
  await saveRecipe(householdId, updated);
  return updated;
}

export function subscribeMealPlans(householdId: string, callback: (plans: MealPlan[]) => void) {
  const path = `households/${householdId}/mealPlans`;
  return onSnapshot(
    collection(db, 'households', householdId, 'mealPlans'),
    (snap) => {
      const list = snap.docs.map((d) => ({ id: d.id, ...d.data() } as MealPlan));
      list.sort((a, b) => (b.date > a.date ? 1 : -1));
      callback(list);
    },
    (err) => handleFirestoreError(err, OperationType.LIST, path)
  );
}

export async function saveMealPlan(householdId: string, plan: MealPlan): Promise<void> {
  const path = `households/${householdId}/mealPlans/${plan.id}`;
  try {
    const rawData = {
      ...plan,
      imageUrl: plan.imageUrl ?? null,
      visualTheme: plan.visualTheme ?? null,
      householdId,
      updatedAt: serverTimestamp(),
    };
    await setDoc(
      doc(db, 'households', householdId, 'mealPlans', plan.id),
      cleanFirestoreData(rawData)
    );
  } catch (err) {
    handleFirestoreError(err, OperationType.WRITE, path);
    throw err;
  }
}

export async function toggleMealPlanEaten(
  householdId: string,
  planId: string,
  isEaten: boolean,
  planObj?: MealPlan
): Promise<void> {
  const path = `households/${householdId}/mealPlans/${planId}`;
  try {
    let baseIngredients = planObj?.baseIngredients;
    let didDeduct = planObj?.ingredientsDeductedFromFridge;

    if (isEaten && !didDeduct) {
      if (!baseIngredients && householdId && householdId !== 'hh_guest_demo') {
        const snap = await getDoc(doc(db, 'households', householdId, 'mealPlans', planId));
        if (snap.exists()) {
          const d = snap.data() as MealPlan;
          baseIngredients = d.baseIngredients;
          didDeduct = d.ingredientsDeductedFromFridge;
        }
      }
      if (!didDeduct && baseIngredients && baseIngredients.length > 0) {
        await deductPantryIngredientsForMeal(householdId, baseIngredients);
      }
    }

    if (!householdId || householdId === 'hh_guest_demo') {
      try {
        const raw = localStorage.getItem('duodiet_mealplans_guest_demo');
        if (raw) {
          const list: MealPlan[] = JSON.parse(raw);
          const idx = list.findIndex((p) => p.id === planId);
          if (idx >= 0) {
            list[idx].isEaten = isEaten;
            list[idx].eatenAt = isEaten ? new Date().toISOString() : null;
            if (isEaten) list[idx].ingredientsDeductedFromFridge = true;
            localStorage.setItem('duodiet_mealplans_guest_demo', JSON.stringify(list));
            window.dispatchEvent(new Event('duodiet_mealplans_updated'));
          }
        }
      } catch {}
      return;
    }

    await updateDoc(doc(db, 'households', householdId, 'mealPlans', planId), {
      isEaten,
      eatenAt: isEaten ? new Date().toISOString() : null,
      ingredientsDeductedFromFridge: isEaten ? true : didDeduct,
      updatedAt: serverTimestamp(),
    });
  } catch (err) {
    handleFirestoreError(err, OperationType.UPDATE, path);
    throw err;
  }
}

export async function updateMealPlanScheduledTime(
  householdId: string,
  planId: string,
  scheduledTime: string
): Promise<void> {
  const path = `households/${householdId}/mealPlans/${planId}`;
  try {
    await updateDoc(doc(db, 'households', householdId, 'mealPlans', planId), {
      scheduledTime,
      updatedAt: serverTimestamp(),
    });
  } catch (err) {
    handleFirestoreError(err, OperationType.UPDATE, path);
    throw err;
  }
}

export async function deductPantryIngredientsForMeal(
  householdId: string,
  ingredients: Ingredient[]
): Promise<string[]> {
  if (!householdId || householdId === 'hh_guest_demo') {
    const deductedNames: string[] = [];
    try {
      const raw = localStorage.getItem('duodiet_pantry_guest_demo');
      const pantryDocs: PantryItem[] = raw ? JSON.parse(raw) : getStarterPantryItems('hh_guest_demo');
      for (const ing of ingredients || []) {
        const ingNorm = (ing.name || '').toLowerCase().trim();
        if (!ingNorm) continue;
        const match = pantryDocs.find((p) => {
          const pNorm = (p.name || '').toLowerCase().trim();
          return pNorm === ingNorm || pNorm.includes(ingNorm) || ingNorm.includes(pNorm);
        });
        if (match) {
          deductedNames.push(match.name);
          const ingAmt = Number(ing.amount) || 0;
          const currentPantryAmt = Number(match.amount) || 0;
          if (currentPantryAmt > ingAmt && ingAmt > 0) {
            match.amount = Math.max(0, currentPantryAmt - ingAmt);
          } else {
            const idx = pantryDocs.indexOf(match);
            if (idx >= 0) pantryDocs.splice(idx, 1);
          }
        }
      }
      localStorage.setItem('duodiet_pantry_guest_demo', JSON.stringify(pantryDocs));
      window.dispatchEvent(new Event('duodiet_pantry_updated'));
    } catch {
      // ignore
    }
    return deductedNames.length > 0 ? deductedNames : (ingredients || []).map((i) => i.name);
  }
  const deductedNames: string[] = [];
  try {
    const pantrySnap = await getDocs(collection(db, 'households', householdId, 'pantry'));
    if (pantrySnap.empty) return deductedNames;
    const pantryDocs = pantrySnap.docs.map((d) => ({ id: d.id, ...d.data() } as PantryItem));

    for (const ing of ingredients || []) {
      const ingNorm = (ing.name || '').toLowerCase().trim();
      if (!ingNorm) continue;

      const match = pantryDocs.find((p) => {
        const pNorm = (p.name || '').toLowerCase().trim();
        return (
          pNorm === ingNorm ||
          pNorm.includes(ingNorm) ||
          ingNorm.includes(pNorm) ||
          normalizeIngredientKey(p.name).split('__')[0] === normalizeIngredientKey(ing.name).split('__')[0]
        );
      });

      if (match) {
        deductedNames.push(match.name);
        const ingAmt = Number(ing.amount) || 0;
        const currentPantryAmt = Number(match.amount) || 0;

        if (currentPantryAmt > ingAmt && ingAmt > 0) {
          const newAmt = Math.max(0, currentPantryAmt - ingAmt);
          await updateDoc(doc(db, 'households', householdId, 'pantry', match.id), {
            amount: newAmt,
            updatedAt: serverTimestamp(),
          });
          match.amount = newAmt;
        } else {
          await deleteDoc(doc(db, 'households', householdId, 'pantry', match.id));
          const idx = pantryDocs.indexOf(match);
          if (idx >= 0) pantryDocs.splice(idx, 1);
        }
      }
    }
  } catch (err) {
    console.warn('Błąd podczas zdejmowania składników z lodówki:', err);
  }
  return deductedNames;
}

export interface ConsumedDeductionResult {
  pantryId: string;
  name: string;
  deductedAmount: number;
  remainingAmount: number;
  unit: string;
}

export interface MarkMealConsumedResponse {
  success: boolean;
  mealPlan: MealPlan | null;
  deductedItems: ConsumedDeductionResult[];
}

/**
 * Automatyczne odejmowanie ze spiżarki:
 * Oznacza posiłek jako zjedzony, przelicza zużyte gramatury składników na podstawie
 * proporcji przypisanych do domowników (portionsRecord) i automatycznie odpisuje te wartości
 * z odpowiednich produktów w kolekcji spiżarki (Pantry/Fridge) przy użyciu transakcji/writeBatch Firestore.
 * Zapewnia spójność danych i zabezpiecza przed wartościami ujemnymi (ustawia 0).
 */
export async function markMealAsConsumed(
  mealIdOrHouseholdId: string,
  portionsRecordOrMealId?: Record<string, number> | string,
  maybePortionsRecord?: Record<string, number>
): Promise<MarkMealConsumedResponse> {
  let householdId = '';
  let mealId = '';
  let portionsRecord: Record<string, number> | undefined;

  if (typeof portionsRecordOrMealId === 'string') {
    householdId = mealIdOrHouseholdId;
    mealId = portionsRecordOrMealId;
    portionsRecord = maybePortionsRecord;
  } else {
    mealId = mealIdOrHouseholdId;
    portionsRecord = portionsRecordOrMealId;
    householdId =
      (typeof window !== 'undefined' && localStorage.getItem('duodiet_active_household_id')) ||
      '';
  }

  if (!householdId) {
    if (auth.currentUser?.uid) {
      householdId = `hh_${auth.currentUser.uid.substring(0, 8)}`;
    } else {
      householdId = 'hh_guest_demo';
    }
  }

  const deductedItems: ConsumedDeductionResult[] = [];

  try {
    let mealPlan: MealPlan | null = null;
    let planDocRef: any = null;

    if (householdId !== 'hh_guest_demo') {
      planDocRef = doc(db, 'households', householdId, 'mealPlans', mealId);
      const planSnap = await getDoc(planDocRef);
      if (planSnap.exists()) {
        mealPlan = { id: planSnap.id, ...(planSnap.data() as Record<string, unknown>) } as unknown as MealPlan;
      }
    }

    if (!mealPlan) {
      try {
        const raw = localStorage.getItem('duodiet_mealplans_guest_demo');
        if (raw) {
          const list: MealPlan[] = JSON.parse(raw);
          mealPlan = list.find((p) => p.id === mealId) || null;
        }
      } catch {}
    }

    if (!mealPlan) {
      console.warn(`markMealAsConsumed: Nie znaleziono planu posiłku o ID "${mealId}"`);
      return { success: false, mealPlan: null, deductedItems: [] };
    }

    // 1. Oblicz współczynnik zjedzenia z garnka na podstawie przypisanych porcji domowników
    let fraction = 1.0;
    const consumedProfileIds: string[] = [];

    if (portionsRecord && Object.keys(portionsRecord).length > 0) {
      let sum = 0;
      for (const [profId, val] of Object.entries(portionsRecord)) {
        const numVal = Number(val) || 0;
        if (numVal > 0) {
          sum += numVal;
          consumedProfileIds.push(profId);
        }
      }
      if (sum > 0) {
        fraction = sum <= 1.0 ? sum : Math.min(1.0, sum / 100);
      }
    } else if (mealPlan.portions && mealPlan.portions.length > 0) {
      fraction = 1.0;
      consumedProfileIds.push(...mealPlan.portions.map((p) => p.profileId));
    }

    // 2. Składniki do odliczenia: baza dania * fraction + customAddons zjedzonych profili
    const ingredientsToDeduct: Array<{ name: string; amount: number; unit: string }> = [];

    for (const ing of mealPlan.baseIngredients || []) {
      const scaledAmt = Math.round((Number(ing.amount) || 0) * fraction * 10) / 10;
      if (scaledAmt > 0) {
        ingredientsToDeduct.push({
          name: ing.name,
          amount: scaledAmt,
          unit: ing.unit || 'g',
        });
      }
    }

    for (const port of mealPlan.portions || []) {
      if (consumedProfileIds.length === 0 || consumedProfileIds.includes(port.profileId)) {
        for (const addon of port.customAddons || []) {
          const addAmt = Number(addon.amount) || 0;
          if (addAmt > 0) {
            ingredientsToDeduct.push({
              name: addon.name,
              amount: addAmt,
              unit: addon.unit || 'g',
            });
          }
        }
      }
    }

    // 3. Pobierz aktualne zapasy ze spiżarki/lodówki
    let pantryItems: PantryItem[] = [];
    if (householdId !== 'hh_guest_demo') {
      const pantrySnap = await getDocs(collection(db, 'households', householdId, 'pantry'));
      pantryItems = pantrySnap.docs.map((d) => ({ id: d.id, ...d.data() } as PantryItem));
    } else {
      try {
        const rawPantry = localStorage.getItem('duodiet_pantry_guest_demo');
        pantryItems = rawPantry ? JSON.parse(rawPantry) : getStarterPantryItems('hh_guest_demo');
      } catch {
        pantryItems = [];
      }
    }

    // 4. Dopasuj składniki i oblicz nową gramaturę
    const pantryUpdates: Array<{
      id: string;
      newAmount: number;
      name: string;
      deducted: number;
      unit: string;
    }> = [];

    for (const ing of ingredientsToDeduct) {
      const ingNameNorm = (ing.name || '').toLowerCase().trim();
      const ingCanonical = normalizePolishIngredientName(ing.name).canonicalKey;

      const match = pantryItems.find((p) => {
        const pNorm = (p.name || '').toLowerCase().trim();
        const pCanonical = normalizePolishIngredientName(p.name).canonicalKey;
        return (
          pNorm === ingNameNorm ||
          (pCanonical && pCanonical === ingCanonical) ||
          pNorm.includes(ingNameNorm) ||
          ingNameNorm.includes(pNorm)
        );
      });

      if (match) {
        const currentStock = Math.max(0, Number(match.amount) || 0);
        const convertedDeductAmt = convertQuantity(ing.amount, ing.unit, match.unit) ?? ing.amount;

        // Przypadek brzegowy: stan nie może spaść poniżej 0
        const newAmt = Math.max(0, Math.round((currentStock - convertedDeductAmt) * 10) / 10);

        match.amount = newAmt; // Zapobiegaj podwójnemu odliczaniu dla tego samego obiektu w pamięci
        pantryUpdates.push({
          id: match.id,
          newAmount: newAmt,
          name: match.name,
          deducted: convertedDeductAmt,
          unit: match.unit,
        });

        deductedItems.push({
          pantryId: match.id,
          name: match.name,
          deductedAmount: convertedDeductAmt,
          remainingAmount: newAmt,
          unit: match.unit,
        });
      }
    }

    // 5. Zapis atomowy przez writeBatch Firestore
    if (householdId !== 'hh_guest_demo' && planDocRef) {
      const batch = writeBatch(db);

      for (const upd of pantryUpdates) {
        const pRef = doc(db, 'households', householdId, 'pantry', upd.id);
        batch.update(pRef, {
          amount: upd.newAmount,
          updatedAt: serverTimestamp(),
        });
      }

      const updatedPortions = (mealPlan.portions || []).map((port) => {
        const wasConsumed = consumedProfileIds.includes(port.profileId);
        return {
          ...port,
          isEaten: wasConsumed ? true : Boolean(port.isEaten),
          eatenAt: wasConsumed ? new Date().toISOString() : port.eatenAt || null,
        };
      });

      const updatedEatenProfiles = Array.from(
        new Set([...(mealPlan.eatenProfileIds || []), ...consumedProfileIds])
      );

      batch.update(
        planDocRef,
        cleanFirestoreData({
          isEaten: true,
          eatenAt: new Date().toISOString(),
          ingredientsDeductedFromFridge: true,
          eatenProfileIds: updatedEatenProfiles,
          portions: updatedPortions,
          updatedAt: serverTimestamp(),
        })
      );

      await batch.commit();
    } else {
      // LocalStorage dla trybu demo/gość
      try {
        localStorage.setItem('duodiet_pantry_guest_demo', JSON.stringify(pantryItems));
        window.dispatchEvent(new Event('duodiet_pantry_updated'));

        const raw = localStorage.getItem('duodiet_mealplans_guest_demo');
        if (raw) {
          const list: MealPlan[] = JSON.parse(raw);
          const idx = list.findIndex((p) => p.id === mealPlan.id);
          if (idx >= 0) {
            list[idx].isEaten = true;
            list[idx].eatenAt = new Date().toISOString();
            list[idx].ingredientsDeductedFromFridge = true;
            list[idx].eatenProfileIds = Array.from(
              new Set([...(list[idx].eatenProfileIds || []), ...consumedProfileIds])
            );
            localStorage.setItem('duodiet_mealplans_guest_demo', JSON.stringify(list));
            window.dispatchEvent(new Event('duodiet_mealplans_updated'));
          }
        }
      } catch {}
    }

    // Zarejestruj statystyki zjedzenia
    await recordRecipeEaten(householdId, mealPlan.recipeTitle, consumedProfileIds[0]);

    return {
      success: true,
      mealPlan: {
        ...mealPlan,
        isEaten: true,
        ingredientsDeductedFromFridge: true,
      },
      deductedItems,
    };
  } catch (err) {
    console.error('Błąd podczas markMealAsConsumed:', err);
    return { success: false, mealPlan: null, deductedItems: [] };
  }
}

export async function recordRecipeEaten(
  householdId: string,
  recipeTitleOrId: string,
  profileId?: string
): Promise<void> {
  if (!recipeTitleOrId || !householdId) return;

  // Record in localStorage for offline/demo statistics
  try {
    const localStatsKey = `duodiet_recipe_stats_${recipeTitleOrId}`;
    const prev = JSON.parse(localStorage.getItem(localStatsKey) || '{}');
    const total = (prev.eatenCountTotal || 0) + 1;
    const global = (prev.globalEatenCount || 68) + 1;
    const perProf = { ...(prev.eatenCountPerProfile || {}) };
    if (profileId) {
      perProf[profileId] = (perProf[profileId] || 0) + 1;
    }
    localStorage.setItem(
      localStatsKey,
      JSON.stringify({
        eatenCountTotal: total,
        globalEatenCount: global,
        eatenCountPerProfile: perProf,
      })
    );
  } catch {
    // ignore
  }
  try {
    if (householdId !== 'hh_guest_demo') {
      const recsColl = collection(db, 'households', householdId, 'recipes');
      const snap = await getDocs(recsColl);
      let targetRecipeDoc: Recipe | null = null;
      let targetDocId: string | null = null;

      for (const d of snap.docs) {
        const r = d.data() as Recipe;
        if (
          d.id === recipeTitleOrId ||
          r.title?.toLowerCase().trim() === recipeTitleOrId.toLowerCase().trim()
        ) {
          targetRecipeDoc = { ...r, id: d.id };
          targetDocId = d.id;
          break;
        }
      }

      if (targetRecipeDoc && targetDocId) {
        const currentTotal = Number(targetRecipeDoc.eatenCountTotal) || 0;
        const currentGlobal = Number(targetRecipeDoc.globalEatenCount) || (currentTotal * 12 + 25);
        const currentPerProf = { ...(targetRecipeDoc.eatenCountPerProfile || {}) };
        if (profileId) {
          currentPerProf[profileId] = (Number(currentPerProf[profileId]) || 0) + 1;
        }

        const updatedStats = {
          eatenCountTotal: currentTotal + 1,
          globalEatenCount: currentGlobal + 1,
          eatenCountPerProfile: currentPerProf,
          updatedAt: serverTimestamp(),
        };

        await updateDoc(
          doc(db, 'households', householdId, 'recipes', targetDocId),
          cleanFirestoreData(updatedStats)
        );

        try {
          await updateDoc(doc(db, 'recipes', targetDocId), {
            globalEatenCount: currentGlobal + 1,
            updatedAt: serverTimestamp(),
          });
        } catch {
          // ignore
        }
      }
    }
  } catch (err) {
    console.warn('Błąd aktualizacji statystyk zjedzenia przepisu:', err);
  }
}

export async function toggleProfilePortionEaten(
  householdId: string,
  plan: MealPlan,
  profileId: string,
  targetState?: boolean
): Promise<void> {
  const path = `households/${householdId}/mealPlans/${plan.id}`;
  try {
    const currentEatenIds = new Set(plan.eatenProfileIds || []);
    plan.portions?.forEach((port) => {
      if (port.isEaten) currentEatenIds.add(port.profileId);
    });
    if (plan.isEaten && currentEatenIds.size === 0) {
      plan.portions?.forEach((port) => currentEatenIds.add(port.profileId));
    }

    const nextState = targetState !== undefined ? targetState : !currentEatenIds.has(profileId);

    if (nextState) {
      currentEatenIds.add(profileId);
    } else {
      currentEatenIds.delete(profileId);
    }

    const updatedEatenProfileIds = Array.from(currentEatenIds);
    const updatedPortions = (plan.portions || []).map((port) => {
      if (port.profileId === profileId) {
        return {
          ...port,
          isEaten: nextState,
          eatenAt: nextState ? new Date().toISOString() : null,
        };
      }
      return {
        ...port,
        isEaten: currentEatenIds.has(port.profileId),
      };
    });

    const allEaten =
      updatedPortions.length > 0 &&
      updatedPortions.every((p) => currentEatenIds.has(p.profileId));

    // DEDUCT FROM FRIDGE ON FIRST PORTION EATEN:
    // If one family member eats the dish, ingredients disappear from our fridge!
    // Before anyone eats, do NOT deduct them.
    let didDeductFridge = Boolean(plan.ingredientsDeductedFromFridge);
    if (nextState && !didDeductFridge && (plan.baseIngredients || []).length > 0) {
      await deductPantryIngredientsForMeal(householdId, plan.baseIngredients);
      didDeductFridge = true;
    }

    // Record consumption statistics if meal is eaten
    if (nextState) {
      await recordRecipeEaten(householdId, plan.recipeTitle, profileId);
    }

    if (!householdId || householdId === 'hh_guest_demo') {
      try {
        const raw = localStorage.getItem('duodiet_mealplans_guest_demo');
        const list: MealPlan[] = raw ? JSON.parse(raw) : [plan];
        const idx = list.findIndex((p) => p.id === plan.id);
        const updated = {
          ...plan,
          portions: updatedPortions,
          eatenProfileIds: updatedEatenProfileIds,
          isEaten: allEaten,
          ingredientsDeductedFromFridge: didDeductFridge,
          eatenAt: allEaten ? new Date().toISOString() : nextState ? new Date().toISOString() : null,
        };
        if (idx >= 0) list[idx] = updated;
        else list.push(updated);
        localStorage.setItem('duodiet_mealplans_guest_demo', JSON.stringify(list));
        window.dispatchEvent(new Event('duodiet_mealplans_updated'));
      } catch {}
      return;
    }

    await updateDoc(
      doc(db, 'households', householdId, 'mealPlans', plan.id),
      cleanFirestoreData({
        portions: updatedPortions,
        eatenProfileIds: updatedEatenProfileIds,
        isEaten: allEaten,
        ingredientsDeductedFromFridge: didDeductFridge,
        eatenAt: allEaten ? new Date().toISOString() : (nextState ? new Date().toISOString() : null),
        updatedAt: serverTimestamp(),
      })
    );
  } catch (err) {
    handleFirestoreError(err, OperationType.UPDATE, path);
    throw err;
  }
}

export async function deleteMealPlan(householdId: string, planId: string): Promise<void> {
  const path = `households/${householdId}/mealPlans/${planId}`;
  try {
    await deleteDoc(doc(db, 'households', householdId, 'mealPlans', planId));
  } catch (err) {
    handleFirestoreError(err, OperationType.DELETE, path);
    throw err;
  }
}

export function subscribeShoppingList(householdId: string, callback: (items: ShoppingItem[]) => void) {
  const path = `households/${householdId}/shoppingList`;
  return onSnapshot(
    collection(db, 'households', householdId, 'shoppingList'),
    (snap) => {
      const list = snap.docs.map((d) => ({ id: d.id, ...d.data() } as ShoppingItem));
      callback(list);
    },
    (err) => handleFirestoreError(err, OperationType.LIST, path)
  );
}

export async function addShoppingItem(householdId: string, item: Omit<ShoppingItem, 'id' | 'householdId'>): Promise<void> {
  const id = `item_${Date.now().toString(36)}_${Math.random().toString(36).substring(2, 6)}`;
  const path = `households/${householdId}/shoppingList/${id}`;
  try {
    await setDoc(doc(db, 'households', householdId, 'shoppingList', id), {
      id,
      ...item,
      householdId,
      createdAt: serverTimestamp(),
    });
  } catch (err) {
    handleFirestoreError(err, OperationType.WRITE, path);
    throw err;
  }
}

export async function toggleShoppingItem(
  householdId: string,
  itemId: string,
  checked: boolean,
  checkedBy?: string,
  checkedById?: string
): Promise<void> {
  const path = `households/${householdId}/shoppingList/${itemId}`;
  try {
    const updateData: any = {
      checked,
      updatedAt: serverTimestamp(),
    };
    if (checked) {
      updateData.checkedBy = checkedBy || auth.currentUser?.displayName || 'Członek Rodziny';
      updateData.checkedById = checkedById || auth.currentUser?.uid || 'user';
      updateData.checkedAt = new Date().toISOString();
    } else {
      updateData.checkedBy = null;
      updateData.checkedById = null;
      updateData.checkedAt = null;
    }
    await updateDoc(doc(db, 'households', householdId, 'shoppingList', itemId), updateData);
  } catch (err) {
    handleFirestoreError(err, OperationType.UPDATE, path);
    throw err;
  }
}

export async function updateShoppingItem(
  householdId: string,
  itemId: string,
  updates: Partial<ShoppingItem>
): Promise<void> {
  const path = `households/${householdId}/shoppingList/${itemId}`;
  try {
    await updateDoc(doc(db, 'households', householdId, 'shoppingList', itemId), {
      ...updates,
      updatedAt: serverTimestamp(),
    });
  } catch (err) {
    handleFirestoreError(err, OperationType.UPDATE, path);
    throw err;
  }
}

// --- Recipe Collections ---
export function subscribeRecipeCollections(
  householdId: string,
  callback: (collections: RecipeCollection[]) => void
) {
  if (householdId === 'hh_guest_demo') {
    callback([
      { id: 'col_fav', householdId, name: 'Weekly Favorites', icon: '⭐', color: '#f59e0b', description: 'Ulubione potrawy tygodnia' },
      { id: 'col_quick', householdId, name: 'Quick Dinners', icon: '⚡', color: '#10b981', description: 'Szybkie obiady do 20 minut' },
    ]);
    return () => {};
  }
  const path = `households/${householdId}/recipeCollections`;
  return onSnapshot(
    collection(db, 'households', householdId, 'recipeCollections'),
    (snap) => {
      const list = snap.docs.map((d) => ({ id: d.id, ...d.data() } as RecipeCollection));
      // If empty on first load, provide starter collections
      if (list.length === 0) {
        callback([
          { id: 'col_fav', householdId, name: 'Weekly Favorites', icon: '⭐', color: '#f59e0b', description: 'Ulubione potrawy tygodnia' },
          { id: 'col_quick', householdId, name: 'Quick Dinners', icon: '⚡', color: '#10b981', description: 'Szybkie obiady do 20 minut' },
        ]);
      } else {
        callback(list);
      }
    },
    (err) => handleFirestoreError(err, OperationType.LIST, path)
  );
}

export async function saveRecipeCollection(
  householdId: string,
  col: Partial<RecipeCollection> & { name: string }
): Promise<void> {
  const colId = col.id || `col_${Date.now().toString(36)}`;
  const path = `households/${householdId}/recipeCollections/${colId}`;
  try {
    if (householdId !== 'hh_guest_demo') {
      await setDoc(doc(db, 'households', householdId, 'recipeCollections', colId), {
        ...col,
        id: colId,
        householdId,
        updatedAt: serverTimestamp(),
      });
    }
  } catch (err) {
    handleFirestoreError(err, OperationType.WRITE, path);
    throw err;
  }
}

export async function deleteRecipeCollection(householdId: string, colId: string): Promise<void> {
  const path = `households/${householdId}/recipeCollections/${colId}`;
  try {
    if (householdId !== 'hh_guest_demo') {
      await deleteDoc(doc(db, 'households', householdId, 'recipeCollections', colId));
    }
  } catch (err) {
    handleFirestoreError(err, OperationType.DELETE, path);
    throw err;
  }
}

export async function toggleRecipeCollection(
  householdId: string,
  recipe: Recipe,
  collectionName: string
): Promise<Recipe> {
  const currentCollections = recipe.collections || [];
  const exists = currentCollections.includes(collectionName);
  const updatedCollections = exists
    ? currentCollections.filter((c) => c !== collectionName)
    : [...currentCollections, collectionName];

  const updatedRecipe: Recipe = {
    ...recipe,
    collections: updatedCollections,
  };

  await saveRecipe(householdId, updatedRecipe);
  return updatedRecipe;
}

export async function deleteShoppingItem(householdId: string, itemId: string): Promise<void> {
  const path = `households/${householdId}/shoppingList/${itemId}`;
  try {
    await deleteDoc(doc(db, 'households', householdId, 'shoppingList', itemId));
  } catch (err) {
    handleFirestoreError(err, OperationType.DELETE, path);
    throw err;
  }
}

export async function clearCheckedShoppingItems(householdId: string, itemIds: string[]): Promise<void> {
  for (const id of itemIds) {
    await deleteShoppingItem(householdId, id);
  }
}

export function normalizeIngredientKey(name: string, unit?: string): string {
  const { canonicalKey } = normalizePolishIngredientName(name);
  const normUnit = normalizeFitatuUnit(unit);
  let unitGroup = normUnit;
  if (['g', 'kg', 'garść', 'szczypta'].includes(normUnit)) unitGroup = 'mass';
  else if (['ml', 'l', 'szklanka', 'łyżka', 'łyżeczka'].includes(normUnit)) unitGroup = 'vol';
  return `${canonicalKey}__${unitGroup}`;
}

export interface CalculatedShortageItem {
  key: string;
  name: string;
  category: GroceryCategory;
  unit: string;
  requiredAmount: number;
  inPantryAmount: number;
  missingAmount: number;
  occurrences: number;
  recipeTitles: string[];
  isFullyInStock: boolean;
}

/**
 * Inteligentne obliczanie braków (Pantry-Aware):
 * Sumuje wszystkie składniki z zaplanowanych posiłków, a następnie odejmuje od nich
 * stan aktualnie znajdujący się w spiżarce/lodówce (uwzględniając przeliczniki jednostek).
 * Zwraca listę produktów, wyróżniając te, których fizycznie brakuje, wraz z wyliczoną brakującą gramaturą.
 */
export function calculateShoppingShortagesFromPlans(
  mealPlans: MealPlan[],
  pantryItems: PantryItem[]
): CalculatedShortageItem[] {
  // 1. Zsumuj zapotrzebowanie ze wszystkich posiłków
  const aggregatedMap: Record<
    string,
    {
      name: string;
      category: GroceryCategory;
      unit: string;
      totalRequired: number;
      occurrences: number;
      recipeTitles: Set<string>;
    }
  > = {};

  for (const plan of mealPlans) {
    // Baza dania
    for (const ing of plan.baseIngredients || []) {
      const key = normalizeIngredientKey(ing.name, ing.unit);
      const ingAmt = Number(ing.amount) || 0;

      if (!aggregatedMap[key]) {
        aggregatedMap[key] = {
          name: ing.name,
          category: ing.category || normalizePolishIngredientName(ing.name).defaultCategory || 'produce',
          unit: normalizeFitatuUnit(ing.unit) || 'g',
          totalRequired: 0,
          occurrences: 0,
          recipeTitles: new Set(),
        };
      }
      aggregatedMap[key].totalRequired += ingAmt;
      aggregatedMap[key].occurrences += 1;
      if (plan.recipeTitle) aggregatedMap[key].recipeTitles.add(plan.recipeTitle);
    }

    // Custom addons z porcji
    for (const portion of plan.portions || []) {
      for (const addon of portion.customAddons || []) {
        const key = normalizeIngredientKey(addon.name, addon.unit);
        const addAmt = Number(addon.amount) || 0;

        if (!aggregatedMap[key]) {
          aggregatedMap[key] = {
            name: addon.name,
            category: 'other',
            unit: normalizeFitatuUnit(addon.unit) || 'g',
            totalRequired: 0,
            occurrences: 0,
            recipeTitles: new Set(),
          };
        }
        aggregatedMap[key].totalRequired += addAmt;
        aggregatedMap[key].occurrences += 1;
        if (plan.recipeTitle) aggregatedMap[key].recipeTitles.add(plan.recipeTitle);
      }
    }
  }

  // 2. Skonfrontuj każde zapotrzebowanie ze stanem magazynowym spiżarki (pantryItems)
  const results: CalculatedShortageItem[] = [];

  for (const [key, req] of Object.entries(aggregatedMap)) {
    const reqCanonical = normalizePolishIngredientName(req.name).canonicalKey;
    const reqNormName = req.name.toLowerCase().trim();

    let totalInPantryForReq = 0;

    for (const p of pantryItems || []) {
      const pCanonical = normalizePolishIngredientName(p.name).canonicalKey;
      const pNormName = p.name.toLowerCase().trim();

      const isMatch =
        (pCanonical && pCanonical === reqCanonical) ||
        pNormName === reqNormName ||
        pNormName.includes(reqNormName) ||
        reqNormName.includes(pNormName);

      if (isMatch) {
        const pStock = Math.max(0, Number(p.amount) || 0);
        const convertedStock = convertQuantity(pStock, p.unit, req.unit);
        if (convertedStock !== null) {
          totalInPantryForReq += convertedStock;
        } else if (normalizeFitatuUnit(p.unit) === normalizeFitatuUnit(req.unit)) {
          totalInPantryForReq += pStock;
        }
      }
    }

    const roundedRequired = Math.round(req.totalRequired * 10) / 10;
    const roundedInPantry = Math.round(totalInPantryForReq * 10) / 10;
    const missing = Math.max(0, Math.round((roundedRequired - roundedInPantry) * 10) / 10);

    results.push({
      key,
      name: req.name,
      category: req.category,
      unit: req.unit,
      requiredAmount: roundedRequired,
      inPantryAmount: roundedInPantry,
      missingAmount: missing,
      occurrences: req.occurrences,
      recipeTitles: Array.from(req.recipeTitles),
      isFullyInStock: missing <= 0,
    });
  }

  // Sortuj: najpierw brakujące pozycje, alfabetycznie
  results.sort((a, b) => {
    if (a.missingAmount > 0 && b.missingAmount === 0) return -1;
    if (a.missingAmount === 0 && b.missingAmount > 0) return 1;
    return a.name.localeCompare(b.name);
  });

  return results;
}

/**
 * Dodaje wyliczone braki ze spiżarki do Listy Zakupów w Firestore / LocalStorage
 */
export async function aggregateShortagesToShoppingList(
  householdId: string,
  shortages: CalculatedShortageItem[]
): Promise<number> {
  const onlyMissing = shortages.filter((s) => s.missingAmount > 0);
  if (onlyMissing.length === 0) return 0;

  let existingItems: ShoppingItem[] = [];
  if (householdId !== 'hh_guest_demo') {
    try {
      const snap = await getDocs(collection(db, 'households', householdId, 'shoppingList'));
      existingItems = snap.docs.map((d) => ({ id: d.id, ...d.data() } as ShoppingItem));
    } catch (e) {
      console.warn('Błąd pobierania listy zakupów:', e);
    }
  }

  let count = 0;

  for (const s of onlyMissing) {
    const existing = existingItems.find(
      (ex) =>
        !ex.checked &&
        (normalizePolishIngredientName(ex.name).canonicalKey === normalizePolishIngredientName(s.name).canonicalKey ||
          ex.name.toLowerCase().trim() === s.name.toLowerCase().trim())
    );

    const note =
      s.inPantryAmount > 0
        ? `Brak w spiżarce: potrzeba ${s.requiredAmount} ${s.unit}, w domu jest ${s.inPantryAmount} ${s.unit} (brak: ${s.missingAmount} ${s.unit})`
        : `Zapotrzebowanie na ${s.occurrences}x dań: ${s.recipeTitles.join(', ')}`;

    if (existing && householdId !== 'hh_guest_demo') {
      const totalAmount = Math.round((Number(existing.amount || 0) + s.missingAmount) * 10) / 10;
      await updateDoc(doc(db, 'households', householdId, 'shoppingList', existing.id), {
        amount: totalAmount,
        occurrenceNote: note,
        updatedAt: serverTimestamp(),
      });
      count++;
    } else {
      await addShoppingItem(householdId, {
        name: s.name,
        amount: s.missingAmount,
        unit: s.unit,
        category: s.category,
        checked: false,
        occurrencesCount: s.occurrences,
        occurrenceNote: note,
      });
      count++;
    }
  }

  return count;
}

export async function aggregateMealPlansToShoppingList(
  householdId: string,
  mealPlans: MealPlan[]
): Promise<number> {
  const aggregatedMap: {
    [key: string]: {
      name: string;
      amount: number;
      unit: string;
      category: GroceryCategory;
      occurrences: number;
      amountsList: number[];
    };
  } = {};

  for (const plan of mealPlans) {
    // Add base ingredients
    for (const ing of plan.baseIngredients || []) {
      const key = normalizeIngredientKey(ing.name, ing.unit);
      const ingAmt = Number(ing.amount) || 0;
      if (!aggregatedMap[key]) {
        aggregatedMap[key] = {
          name: ing.name,
          amount: 0,
          unit: ing.unit,
          category: ing.category || 'produce',
          occurrences: 0,
          amountsList: [],
        };
      }
      aggregatedMap[key].amount += ingAmt;
      aggregatedMap[key].occurrences += 1;
      aggregatedMap[key].amountsList.push(ingAmt);
    }

    // Add custom addons from portions (wyrównywacze)
    for (const portion of plan.portions || []) {
      for (const addon of portion.customAddons || []) {
        const key = normalizeIngredientKey(addon.name, addon.unit);
        const addAmt = Number(addon.amount) || 0;
        if (!aggregatedMap[key]) {
          aggregatedMap[key] = {
            name: addon.name,
            amount: 0,
            unit: addon.unit,
            category: 'other',
            occurrences: 0,
            amountsList: [],
          };
        }
        aggregatedMap[key].amount += addAmt;
        aggregatedMap[key].occurrences += 1;
        aggregatedMap[key].amountsList.push(addAmt);
      }
    }
  }

  // Fetch existing shopping list items for this household to merge weights and update counts
  let existingItems: ShoppingItem[] = [];
  if (householdId !== 'hh_guest_demo') {
    try {
      const snap = await getDocs(collection(db, 'households', householdId, 'shoppingList'));
      existingItems = snap.docs.map((d) => ({ id: d.id, ...d.data() } as ShoppingItem));
    } catch (e) {
      console.warn('Nie udało się pobrać istniejącej listy zakupów do agregacji:', e);
    }
  }

  const itemsToAdd = Object.values(aggregatedMap);
  let count = 0;

  for (const it of itemsToAdd) {
    const itKey = normalizeIngredientKey(it.name, it.unit);
    // Sprawdź czy składnik już jest na liście zakupów
    const existing = existingItems.find(
      (ex) => normalizeIngredientKey(ex.name, ex.unit) === itKey && !ex.checked
    );

    const occurrencesCount = it.occurrences;
    const occurrenceNote =
      occurrencesCount > 1
        ? `${occurrencesCount}x w posiłkach (${it.amountsList.join(' + ')} ${it.unit})`
        : undefined;

    if (existing && householdId !== 'hh_guest_demo') {
      // Zsumuj wagę z istniejącą pozycją!
      const totalAmount = Math.round((existing.amount + it.amount) * 10) / 10;
      const totalOccurrences = (existing.occurrencesCount || 1) + occurrencesCount;
      const note = `${totalOccurrences}x (${existing.amount} + ${it.amount} ${it.unit})`;

      await updateDoc(doc(db, 'households', householdId, 'shoppingList', existing.id), {
        amount: totalAmount,
        occurrencesCount: totalOccurrences,
        occurrenceNote: note,
        updatedAt: serverTimestamp(),
      });
    } else {
      // Dodaj nową, zagregowaną pozycję
      await addShoppingItem(householdId, {
        name: it.name,
        amount: Math.round(it.amount * 10) / 10,
        unit: it.unit,
        category: it.category,
        checked: false,
        occurrencesCount,
        occurrenceNote,
      });
    }
    count++;
  }

  return count;
}

export async function deduplicateAndMergeShoppingList(householdId: string): Promise<number> {
  if (householdId === 'hh_guest_demo') return 0;
  const path = `households/${householdId}/shoppingList`;
  try {
    const snap = await getDocs(collection(db, 'households', householdId, 'shoppingList'));
    const items = snap.docs.map((d) => ({ id: d.id, ...d.data() } as ShoppingItem));

    // Grupuj po znormalizowanym kluczu kulinarnym (składnik + kompatybilny typ jednostki)
    const groups: { [key: string]: ShoppingItem[] } = {};
    for (const item of items) {
      const checkState = item.checked ? 'checked' : 'active';
      const key = `${normalizeIngredientKey(item.name, item.unit)}__${checkState}`;
      if (!groups[key]) groups[key] = [];
      groups[key].push(item);
    }

    let mergedCount = 0;
    for (const group of Object.values(groups)) {
      if (group.length > 1) {
        const first = group[0];
        const duplicates = group.slice(1);

        const { amount: sumAmount, unit: sumUnit, formattedAmountText, breakdownText } =
          convertAndSumFitatuQuantities(group);
        const totalOccurrences = group.reduce((sum, i) => sum + (i.occurrencesCount || 1), 0);
        const { displayName } = normalizePolishIngredientName(first.name);

        const bestName = first.name.length < 35 ? first.name : displayName;

        await updateDoc(doc(db, 'households', householdId, 'shoppingList', first.id), {
          name: bestName,
          amount: sumAmount,
          unit: sumUnit,
          occurrencesCount: totalOccurrences,
          occurrenceNote: breakdownText || `${totalOccurrences}x (zsumowano: ${formattedAmountText})`,
          updatedAt: serverTimestamp(),
        });

        // Usuń duplikaty
        for (const dup of duplicates) {
          await deleteDoc(doc(db, 'households', householdId, 'shoppingList', dup.id));
        }

        mergedCount += duplicates.length;
      }
    }

    return mergedCount;
  } catch (err) {
    handleFirestoreError(err, OperationType.UPDATE, path);
    throw err;
  }
}

export function subscribeWeightLogs(householdId: string, callback: (logs: WeightLog[]) => void) {
  const path = `households/${householdId}/weightLogs`;
  return onSnapshot(
    collection(db, 'households', householdId, 'weightLogs'),
    (snap) => {
      const list = snap.docs.map((d) => ({ id: d.id, ...d.data() } as WeightLog));
      list.sort((a, b) => (a.date > b.date ? 1 : -1));
      callback(list);
    },
    (err) => handleFirestoreError(err, OperationType.LIST, path)
  );
}

export async function addWeightLog(householdId: string, log: Omit<WeightLog, 'id' | 'householdId'>): Promise<void> {
  const id = `w_${log.profileId}_${log.date.replace(/[^0-9]/g, '')}_${Date.now().toString(36)}`;
  const path = `households/${householdId}/weightLogs/${id}`;
  try {
    await setDoc(doc(db, 'households', householdId, 'weightLogs', id), {
      id,
      ...log,
      householdId,
      createdAt: serverTimestamp(),
    });
  } catch (err) {
    handleFirestoreError(err, OperationType.WRITE, path);
    throw err;
  }
}

export async function deleteWeightLog(householdId: string, logId: string): Promise<void> {
  const path = `households/${householdId}/weightLogs/${logId}`;
  try {
    await deleteDoc(doc(db, 'households', householdId, 'weightLogs', logId));
  } catch (err) {
    handleFirestoreError(err, OperationType.DELETE, path);
    throw err;
  }
}

// ----------------------------------------------------
// RECEIPT RECORDS & EXPENSES
// ----------------------------------------------------

export function subscribeReceipts(householdId: string, callback: (receipts: ReceiptRecord[]) => void) {
  const path = `households/${householdId}/receipts`;
  return onSnapshot(
    collection(db, 'households', householdId, 'receipts'),
    (snap) => {
      const list = snap.docs.map((d) => ({ id: d.id, ...d.data() } as ReceiptRecord));
      list.sort((a, b) => (b.date > a.date ? 1 : -1));
      callback(list);
    },
    (err) => handleFirestoreError(err, OperationType.LIST, path)
  );
}

export async function saveReceipt(householdId: string, receipt: ReceiptRecord): Promise<void> {
  const path = `households/${householdId}/receipts/${receipt.id}`;
  try {
    await setDoc(doc(db, 'households', householdId, 'receipts', receipt.id), {
      ...receipt,
      householdId,
      updatedAt: serverTimestamp(),
    });
  } catch (err) {
    handleFirestoreError(err, OperationType.WRITE, path);
    throw err;
  }
}

export async function deleteReceipt(householdId: string, receiptId: string): Promise<void> {
  const path = `households/${householdId}/receipts/${receiptId}`;
  try {
    await deleteDoc(doc(db, 'households', householdId, 'receipts', receiptId));
  } catch (err) {
    handleFirestoreError(err, OperationType.DELETE, path);
    throw err;
  }
}

// ----------------------------------------------------
// PANTRY / FRIDGE INVENTORY
// ----------------------------------------------------

export function subscribePantryItems(householdId: string, callback: (items: PantryItem[]) => void) {
  if (!householdId || householdId === 'hh_guest_demo') {
    const loadDemo = () => {
      try {
        const raw = localStorage.getItem('duodiet_pantry_guest_demo');
        let list: PantryItem[] = raw ? JSON.parse(raw) : getStarterPantryItems('hh_guest_demo');
        if (!raw) {
          localStorage.setItem('duodiet_pantry_guest_demo', JSON.stringify(list));
        }
        callback(list);
      } catch {
        callback(getStarterPantryItems('hh_guest_demo'));
      }
    };
    loadDemo();
    const handler = () => loadDemo();
    window.addEventListener('duodiet_pantry_updated', handler);
    return () => window.removeEventListener('duodiet_pantry_updated', handler);
  }

  const path = `households/${householdId}/pantry`;
  return onSnapshot(
    collection(db, 'households', householdId, 'pantry'),
    (snap) => {
      const list = snap.docs.map((d) => ({ id: d.id, ...d.data() } as PantryItem));
      list.sort((a, b) => (a.name.localeCompare(b.name)));
      callback(list);
    },
    (err) => handleFirestoreError(err, OperationType.LIST, path)
  );
}

export async function savePantryItem(householdId: string, item: PantryItem): Promise<void> {
  if (!householdId || householdId === 'hh_guest_demo') {
    try {
      const raw = localStorage.getItem('duodiet_pantry_guest_demo');
      let list: PantryItem[] = raw ? JSON.parse(raw) : getStarterPantryItems('hh_guest_demo');
      const idx = list.findIndex((p) => p.id === item.id);
      if (idx >= 0) {
        list[idx] = item;
      } else {
        list.push(item);
      }
      localStorage.setItem('duodiet_pantry_guest_demo', JSON.stringify(list));
      window.dispatchEvent(new Event('duodiet_pantry_updated'));
    } catch {
      // ignore
    }
    return;
  }

  const path = `households/${householdId}/pantry/${item.id}`;
  try {
    await setDoc(doc(db, 'households', householdId, 'pantry', item.id), {
      ...item,
      householdId,
      updatedAt: serverTimestamp(),
    });
  } catch (err) {
    handleFirestoreError(err, OperationType.WRITE, path);
    throw err;
  }
}

export async function batchAddPantryItems(householdId: string, items: Omit<PantryItem, 'id' | 'householdId'>[]): Promise<number> {
  let count = 0;
  for (const item of items) {
    const id = `pantry_${Date.now().toString(36)}_${Math.random().toString(36).substring(2, 6)}`;
    await savePantryItem(householdId, {
      ...item,
      id,
      householdId,
      createdAt: serverTimestamp(),
    });
    count++;
  }
  return count;
}

export async function deletePantryItem(householdId: string, itemId: string): Promise<void> {
  if (!householdId || householdId === 'hh_guest_demo') {
    try {
      const raw = localStorage.getItem('duodiet_pantry_guest_demo');
      let list: PantryItem[] = raw ? JSON.parse(raw) : getStarterPantryItems('hh_guest_demo');
      list = list.filter((p) => p.id !== itemId);
      localStorage.setItem('duodiet_pantry_guest_demo', JSON.stringify(list));
      window.dispatchEvent(new Event('duodiet_pantry_updated'));
    } catch {
      // ignore
    }
    return;
  }

  const path = `households/${householdId}/pantry/${itemId}`;
  try {
    await deleteDoc(doc(db, 'households', householdId, 'pantry', itemId));
  } catch (err) {
    handleFirestoreError(err, OperationType.DELETE, path);
    throw err;
  }
}
